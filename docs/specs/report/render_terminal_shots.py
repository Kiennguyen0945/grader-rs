#!/usr/bin/env python3
"""Render live terminal captures into print-ready white-background vector SVG + 300 DPI PNG."""
from pathlib import Path
import re
import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.patches import FancyBboxPatch, Circle, Rectangle

plt.rcParams["svg.fonttype"] = "path"
plt.rcParams["font.family"] = "DejaVu Sans Mono"

OUT_DIR = Path("/home/kien/grader-rs/docs/specs/report/screenshots")
OUT_DIR.mkdir(parents=True, exist_ok=True)


def emulate_terminal_lines(raw_text: str) -> list[str]:
    """Simulate carriage return (\r) and expand tabs cleanly."""
    lines = []
    for raw_line in raw_text.split("\n"):
        if "\r" in raw_line:
            raw_line = raw_line.split("\r")[-1]
        lines.append(raw_line.replace("\t", "    ").rstrip())
    while lines and not lines[-1]:
        lines.pop()
    return lines


def format_rabbitmq_table(lines: list[str]) -> list[str]:
    """Align tab-separated rabbitmqctl list_queues output neatly."""
    out = []
    for ln in lines:
        if ln.startswith("name") and "messages_ready" in ln:
            out.append(f"{'name':<24} {'ready':>5} {'unacked':>7} {'consumers':>9}")
            out.append("-" * 49)
        elif ln.startswith("submission."):
            parts = ln.split()
            if len(parts) == 4:
                out.append(f"{parts[0]:<24} {parts[1]:>5} {parts[2]:>7} {parts[3]:>9}")
            else:
                out.append(ln)
        else:
            out.append(ln)
    return out


def draw_terminal_window(ax, x0, y0, w, h, title, lines, font_size=8.2, line_step=0.22):
    """Draw a crisp white-background terminal pane with light gray header and subtle border."""
    # Outer white box with thin slate border
    box = FancyBboxPatch(
        (x0, y0), w, h,
        boxstyle="round,pad=0.0,rounding_size=0.08",
        facecolor="#FFFFFF", edgecolor="#64748B", linewidth=0.9, zorder=2
    )
    ax.add_patch(box)

    # Header bar
    hdr_h = 0.34
    hdr = FancyBboxPatch(
        (x0, y0 + h - hdr_h), w, hdr_h,
        boxstyle="round,pad=0.0,rounding_size=0.08",
        facecolor="#F1F5F9", edgecolor="#64748B", linewidth=0.9, zorder=3
    )
    ax.add_patch(hdr)
    # Square off bottom corners of header
    hdr_fill = Rectangle(
        (x0 + 0.01, y0 + h - hdr_h), w - 0.02, 0.12,
        facecolor="#F1F5F9", edgecolor="none", zorder=3.5
    )
    ax.add_patch(hdr_fill)
    ax.plot([x0, x0 + w], [y0 + h - hdr_h, y0 + h - hdr_h], color="#94A3B8", linewidth=0.7, zorder=4)

    # Subtle monochrome window dots (print-safe)
    for idx, col in enumerate(["#94A3B8", "#CBD5E1", "#CBD5E1"]):
        c = Circle((x0 + 0.22 + idx * 0.18, y0 + h - hdr_h / 2), 0.055,
                   facecolor=col, edgecolor="#64748B", linewidth=0.4, zorder=5)
        ax.add_patch(c)

    # Window title
    ax.text(
        x0 + w / 2, y0 + h - hdr_h / 2, title,
        ha="center", va="center", fontsize=font_size + 0.3,
        fontweight="bold", color="#334155", family="DejaVu Sans Mono", zorder=5
    )

    # Render lines
    y = y0 + h - hdr_h - 0.20
    pad_x = 0.16
    for ln in lines:
        color = "#1E293B"
        weight = "normal"

        if ln.startswith("$ "):
            color = "#0F172A"
            weight = "bold"
        elif ln.startswith("====") or ln.startswith("----"):
            color = "#64748B"
        elif "SECURITY AUDIT SUMMARY:" in ln or "GRADER-RS — LIVE" in ln:
            color = "#0F172A"
            weight = "bold"
        elif re.match(r"^\[\d+/8\]", ln):
            color = "#0F172A"
            weight = "bold"
        elif "BLOCKED / SAFE" in ln or "[ SAFE ]" in ln:
            color = "#166534"
            weight = "bold"
        elif "Running" in ln or "QUEUED" in ln:
            color = "#1E293B"
        elif ln.startswith("NAME ") or ln.startswith("name "):
            color = "#334155"
            weight = "bold"

        # Draw highlight for status keywords without cluttering
        ax.text(
            x0 + pad_x, y, ln,
            ha="left", va="top", fontsize=font_size,
            fontweight=weight, color=color, family="DejaVu Sans Mono", zorder=5
        )
        y -= line_step


def render_fig3_3():
    with open("/tmp/live_capture/burst_k8s.txt", "r", encoding="utf-8", newline="") as f:
        raw = f.read().replace("\r\n", "\n")
    all_lines = emulate_terminal_lines(raw)

    # Split into left pane (burst_submit + rabbitmqctl) and right pane (kubectl pods + jobs)
    k8s_idx = next(i for i, l in enumerate(all_lines) if l.startswith("$ kubectl get pods"))
    left_raw = all_lines[:k8s_idx]
    while left_raw and not left_raw[-1]:
        left_raw.pop()
    # Shorten long docker exec command line cleanly with shell line continuation
    left_clean = []
    for ln in left_raw:
        if ln.startswith("$ docker exec grader-rs-grader-rabbitmq-1"):
            left_clean.append("$ docker exec grader-rs-grader-rabbitmq-1 \\")
            left_clean.append("    rabbitmqctl list_queues name messages_ready \\")
            left_clean.append("    messages_unacknowledged consumers")
        elif ln.startswith("Done! Watch"):
            left_clean.append("Done! 10/10 submissions accepted (QUEUED).")
        else:
            left_clean.append(ln)
    left_lines = format_rabbitmq_table(left_clean)
    right_lines = all_lines[k8s_idx:]

    max_rows = max(len(left_lines), len(right_lines))
    line_step = 0.215
    pane_h = 0.34 + 0.26 + max_rows * line_step
    left_w = 5.95
    right_w = 5.15
    gap = 0.18
    total_w = left_w + gap + right_w + 0.16
    total_h = pane_h + 0.16

    fig, ax = plt.subplots(figsize=(total_w, total_h), dpi=300)
    fig.patch.set_facecolor("#FFFFFF")
    ax.set_facecolor("#FFFFFF")
    ax.set_xlim(0, total_w)
    ax.set_ylim(0, total_h)
    ax.axis("off")

    draw_terminal_window(
        ax, 0.08, 0.08, left_w, pane_h,
        "bash — burst_submit.py & RabbitMQ Queue",
        left_lines, font_size=7.9, line_step=line_step
    )
    draw_terminal_window(
        ax, 0.08 + left_w + gap, 0.08, right_w, pane_h,
        "bash — Kubernetes Pods & Jobs (namespace: grader)",
        right_lines, font_size=7.9, line_step=line_step
    )

    plt.subplots_adjust(left=0, right=1, top=1, bottom=0)
    svg_path = OUT_DIR / "fig3_3_burst_k8s_rabbitmq.svg"
    png_path = OUT_DIR / "fig3_3_burst_k8s_rabbitmq.png"
    fig.savefig(svg_path, format="svg", facecolor="#FFFFFF")
    fig.savefig(png_path, format="png", dpi=300, facecolor="#FFFFFF")
    plt.close(fig)
    print(f"Saved {svg_path.name} & {png_path.name} ({total_w:.2f}x{total_h:.2f} in)")


def render_fig3_4_and_3_5():
    with open("/tmp/live_capture/security_demo.txt", "r", encoding="utf-8", newline="") as f:
        raw = f.read().replace("\r\n", "\n")
    lines = ["$ python3 docs/seed/security_demo.py --no-color"] + emulate_terminal_lines(raw)

    # Collapse tab spacing in CapEff/NoNewPrivs and trim lines > 90 chars softly
    cleaned = []
    for ln in lines:
        ln = re.sub(r"CapEff:\s+", "CapEff: ", ln)
        ln = re.sub(r"NoNewPrivs:\s+", "NoNewPrivs: ", ln)
        if len(ln) > 90:
            ln = ln[:87] + "..."
        cleaned.append(ln)

    # Split cleanly right before [5/8]
    split_idx = next(i for i, l in enumerate(cleaned) if l.startswith("[5/8]"))
    part1 = cleaned[:split_idx]
    while part1 and not part1[-1]:
        part1.pop()
    part2 = cleaned[split_idx:]

    def save_pane(pane_lines, title, stem):
        line_step = 0.215
        pane_h = 0.36 + 0.24 + len(pane_lines) * line_step
        pane_w = 8.95
        total_w = pane_w + 0.16
        total_h = pane_h + 0.16

        fig, ax = plt.subplots(figsize=(total_w, total_h), dpi=300)
        fig.patch.set_facecolor("#FFFFFF")
        ax.set_facecolor("#FFFFFF")
        ax.set_xlim(0, total_w)
        ax.set_ylim(0, total_h)
        ax.axis("off")

        draw_terminal_window(
            ax, 0.08, 0.08, pane_w, pane_h,
            title, pane_lines, font_size=8.4, line_step=line_step
        )

        plt.subplots_adjust(left=0, right=1, top=1, bottom=0)
        svg_path = OUT_DIR / f"{stem}.svg"
        png_path = OUT_DIR / f"{stem}.png"
        fig.savefig(svg_path, format="svg", facecolor="#FFFFFF")
        fig.savefig(png_path, format="png", dpi=300, facecolor="#FFFFFF")
        plt.close(fig)
        print(f"Saved {svg_path.name} & {png_path.name} ({total_w:.2f}x{total_h:.2f} in)")

    save_pane(
        part1,
        "bash — security_demo.py --no-color (Part 1/2: Scenarios 1-4)",
        "fig3_4_security_demo_part1",
    )
    save_pane(
        part2,
        "bash — security_demo.py --no-color (Part 2/2: Scenarios 5-8 & Summary)",
        "fig3_5_security_demo_part2",
    )


if __name__ == "__main__":
    render_fig3_3()
    render_fig3_4_and_3_5()

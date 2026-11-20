#!/usr/bin/env python3
"""
Generate print-ready, vertical/portrait-optimized vector SVG + 300 DPI PNG diagrams
with generous padding and ZERO text overflow or line crossings.
"""

import os
import subprocess
import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
from matplotlib.patches import Ellipse, FancyBboxPatch, Circle, FancyArrowPatch

OUT_DIR = "/home/kien/grader-rs/docs/specs/report/diagrams"
os.makedirs(OUT_DIR, exist_ok=True)

plt.rcParams["font.family"] = "DejaVu Sans"
plt.rcParams["svg.fonttype"] = "path"  # Infinite-res vector outlines -> zero font drift in Word & LibreOffice!


def save_both(fig, stem):
    fig.savefig(os.path.join(OUT_DIR, f"{stem}.svg"), format="svg", facecolor="white", bbox_inches="tight", pad_inches=0.14)
    fig.savefig(os.path.join(OUT_DIR, f"{stem}.png"), dpi=300, facecolor="white", bbox_inches="tight", pad_inches=0.14)
    plt.close(fig)


def draw_box(ax, x, y, w, h, title, lines, fc="#FFFFFF", ec="#1E293B", hdr_fc="#F1F5F9",
             title_size=9.4, body_size=8.3, align="left", lw=1.3):
    box = FancyBboxPatch((x, y), w, h, boxstyle="round,pad=0.02,rounding_size=0.08",
                         facecolor=fc, edgecolor=ec, linewidth=lw)
    ax.add_patch(box)
    if title:
        hdr_h = min(0.40, h * 0.32) if lines else h
        hdr = FancyBboxPatch((x, y + h - hdr_h), w, hdr_h, boxstyle="round,pad=0.02,rounding_size=0.06",
                             facecolor=hdr_fc, edgecolor=ec, linewidth=0.9)
        ax.add_patch(hdr)
        ax.text(x + w / 2, y + h - hdr_h / 2, title, ha="center", va="center",
                fontsize=title_size, fontweight="bold", color="#0F172A")
        body_y = y + (h - hdr_h) / 2
    else:
        body_y = y + h / 2
    if lines:
        txt = "\n".join(lines)
        tx = x + w / 2 if align == "center" else x + 0.14
        ax.text(tx, body_y, txt, ha=align, va="center",
                fontsize=body_size, color="#1E293B", linespacing=1.38)


def draw_arrow(ax, x1, y1, x2, y2, label="", color="#1E293B", bidirectional=False,
               rad=0.0, label_offset=(0, 0), ls="-", lw=1.45, fontsize=8.1):
    style = "<|-|>" if bidirectional else "-|>"
    arr = FancyArrowPatch((x1, y1), (x2, y2), arrowstyle=style, mutation_scale=13,
                          linewidth=lw, linestyle=ls, color=color,
                          connectionstyle=f"arc3,rad={rad}")
    ax.add_patch(arr)
    if label:
        mx = (x1 + x2) / 2 + label_offset[0]
        my = (y1 + y2) / 2 + label_offset[1]
        ax.text(mx, my, label, ha="center", va="center", fontsize=fontsize, color="#0F172A",
                bbox=dict(boxstyle="round,pad=0.18", facecolor="white", edgecolor="#CBD5E1", lw=0.7))


# ==============================================================================
# 1. Hình 1.1: Single-Container vs Kubernetes Orchestration (Portrait)
# ==============================================================================
def draw_single_vs_k8s():
    fig, ax = plt.subplots(figsize=(9.8, 10.2), dpi=300)
    ax.set_xlim(0, 9.8)
    ax.set_ylim(0, 10.2)
    ax.axis("off")

    ax.text(4.9, 9.92, "SO SÁNH KIẾN TRÚC: ĐƠN CONTAINER VÀ ĐIỀU PHỐI KUBERNETES",
            ha="center", va="center", fontsize=11.5, fontweight="bold", color="#0F172A")

    # ---- TOP HALF: BEFORE ----
    top = FancyBboxPatch((0.20, 5.45), 9.40, 4.15, boxstyle="round,pad=0.02,rounding_size=0.10",
                         facecolor="#FFF7F7", edgecolor="#B91C1C", linewidth=1.4)
    ax.add_patch(top)
    ax.text(4.9, 9.36, "Trước: Mô hình đơn container (Single-Container grader-worker)",
            ha="center", va="center", fontsize=10.2, fontweight="bold", color="#991B1B")

    draw_box(ax, 0.45, 7.80, 2.05, 1.22, "RabbitMQ", ["submission.queue"], "#FEF3C7", "#B45309", "#FDE68A", 9.3, 8.4, "center")
    draw_box(ax, 0.45, 6.45, 2.05, 1.15, "PostgreSQL", ["grader DB"], "#E0E7FF", "#3730A3", "#C7D2FE", 9.3, 8.4, "center")

    sc = FancyBboxPatch((3.10, 6.45), 6.25, 2.60, boxstyle="round,pad=0.02,rounding_size=0.08",
                        facecolor="#FEE2E2", edgecolor="#DC2626", linewidth=1.25, linestyle="--")
    ax.add_patch(sc)
    ax.text(6.22, 8.83, "Cùng một Docker Container: grader-worker", ha="center", va="center",
            fontsize=9.2, fontweight="bold", color="#991B1B")

    draw_box(ax, 3.30, 6.72, 2.45, 1.80, "Spring Boot Consumer", [
        "Logic chấm bài", "& Kết nối DB / MQ"
    ], "#FFFFFF", "#475569", "#F1F5F9", 8.9, 8.3, "center")
    draw_box(ax, 6.35, 6.72, 2.80, 1.80, "Mã nguồn sinh viên", [
        "exec() cục bộ trong container",
        "• Dùng chung RAM / CPU / FS",
        "• Chạm được mạng DB / MQ"
    ], "#FECACA", "#B91C1C", "#FCA5A5", 8.9, 8.0)

    draw_box(ax, 0.45, 5.62, 8.90, 0.68, None, [
        "Hạn chế: Bán kính ảnh hưởng lớn; OOM hoặc Fork bomb làm sập worker;\n"
        "không áp đặt được NetworkPolicy hay Read-Only RootFS riêng cho từng bài nộp."
    ], "#FFFFFF", "#DC2626", "#FFFFFF", 8.3, 8.1, "center")

    draw_arrow(ax, 2.50, 8.30, 3.30, 7.95, "Consume", label_offset=(-0.02, 0.28), fontsize=8.0)
    draw_arrow(ax, 2.50, 7.05, 3.30, 7.35, "DB", bidirectional=True, label_offset=(0.0, -0.26), fontsize=8.0)
    draw_arrow(ax, 5.75, 7.62, 6.35, 7.62, "exec()", label_offset=(0, 0.25), fontsize=8.0)

    # ---- BOTTOM HALF: AFTER ----
    bot = FancyBboxPatch((0.20, 0.25), 9.40, 4.90, boxstyle="round,pad=0.02,rounding_size=0.10",
                         facecolor="#F0FDF4", edgecolor="#15803D", linewidth=1.4)
    ax.add_patch(bot)
    ax.text(4.9, 4.90, "Sau: Điều phối Kubernetes (grader-worker + Ephemeral grader-runner Pods)",
            ha="center", va="center", fontsize=10.2, fontweight="bold", color="#166534")

    draw_box(ax, 0.45, 3.25, 2.00, 1.25, "RabbitMQ 4", ["submission.queue", "& DLQ"], "#FEF3C7", "#B45309", "#FDE68A", 9.3, 8.3, "center")
    draw_box(ax, 0.45, 1.50, 2.00, 1.25, "PostgreSQL 16", ["grader DB"], "#E0E7FF", "#3730A3", "#C7D2FE", 9.3, 8.3, "center")

    draw_box(ax, 3.05, 1.95, 2.35, 2.25, "grader-worker", [
        "(Orchestrator)",
        "• 8 Consumer Threads",
        "• Không chạy mã SV",
        "• Điều phối K8s Job"
    ], "#F3E8FF", "#7E22CE", "#E9D5FF", 9.3, 8.3)

    k8s = FancyBboxPatch((6.10, 1.48), 3.25, 3.12, boxstyle="round,pad=0.02,rounding_size=0.08",
                         facecolor="#ECFDF5", edgecolor="#15803D", linewidth=1.25, linestyle="--")
    ax.add_patch(k8s)
    ax.text(7.72, 4.40, "Cụm K8s (kind + Calico CNI)", ha="center", va="center",
            fontsize=9.0, fontweight="bold", color="#166534")

    draw_box(ax, 6.32, 3.40, 2.81, 0.76, None, ["Runner Pod #1 (Bài nộp A)", "512Mi | DENY NET | RO-FS"], "#DCFCE7", "#15803D", "#DCFCE7", 8.3, 8.1, "center")
    draw_box(ax, 6.32, 2.52, 2.81, 0.76, None, ["Runner Pod #2 (Bài nộp B)", "512Mi | DENY NET | RO-FS"], "#DCFCE7", "#15803D", "#DCFCE7", 8.3, 8.1, "center")
    draw_box(ax, 6.32, 1.64, 2.81, 0.76, None, ["Runner Pod #N (Bài nộp N)", "512Mi | DENY NET | RO-FS"], "#DCFCE7", "#15803D", "#DCFCE7", 8.3, 8.1, "center")

    draw_box(ax, 0.45, 0.42, 8.90, 0.84, None, [
        "Ưu điểm: Cô lập tuyệt đối từng bài nộp (không có quyền mạng DB/MQ); áp trần cứng CPU/RAM/Disk/NetworkPolicy;\n"
        "Pod bị kill sẽ tự động phục hồi qua RabbitMQ Retry (tối đa 3 lần) & Dead-Letter Queue."
    ], "#FFFFFF", "#15803D", "#FFFFFF", 8.3, 8.1, "center")

    draw_arrow(ax, 2.45, 3.78, 3.05, 3.45, "8T", label_offset=(0, 0.25), fontsize=8.0)
    draw_arrow(ax, 2.45, 2.18, 3.05, 2.55, "JPA", bidirectional=True, label_offset=(0, -0.25), fontsize=8.0)
    draw_arrow(ax, 5.40, 3.50, 6.32, 3.78, "Job 1", label_offset=(-0.05, 0.22), fontsize=8.0)
    draw_arrow(ax, 5.40, 3.00, 6.32, 2.90, "Job 2", label_offset=(-0.05, 0.18), fontsize=8.0)
    draw_arrow(ax, 5.40, 2.45, 6.32, 2.02, "Job N", label_offset=(-0.05, -0.22), fontsize=8.0)

    save_both(fig, "04_single_container_vs_k8s")


# ==============================================================================
# 2. Hình 2.3: 5-Tier System Architecture (Portrait, Zero Crossing / Overflow!)
# ==============================================================================
def draw_system_architecture_portrait():
    fig, ax = plt.subplots(figsize=(10.2, 12.2), dpi=300)
    ax.set_xlim(0, 10.2)
    ax.set_ylim(0, 12.2)
    ax.axis("off")

    ax.text(5.1, 11.92, "KIẾN TRÚC TỔNG THỂ 5 TẦNG HỆ THỐNG AUTO-GRADER (GRADER-RS)",
            ha="center", va="center", fontsize=12.0, fontweight="bold", color="#0F172A")

    # Tier 1: Client Tier
    t1 = FancyBboxPatch((0.25, 10.10), 9.70, 1.50, boxstyle="round,pad=0.02,rounding_size=0.08",
                        facecolor="#F8FAFC", edgecolor="#64748B", linewidth=1.25, linestyle="--")
    ax.add_patch(t1)
    ax.text(0.48, 11.40, "1. Client Tier", ha="left", va="center", fontsize=9.4, fontweight="bold", color="#334155")
    draw_box(ax, 0.50, 10.25, 9.20, 0.96, "Web Frontend (React 19 + TypeScript 5.7 + Vite 6 + Nginx)", [
        "Student Workspace (15 Views)  |  Lecturer CRUD, Leaderboard & CSV Export  |  Real-Time Verdict UI"
    ], "#DBEAFE", "#2563EB", "#BFDBFE", 9.4, 8.5, "center")

    # Tier 2: Application Tier
    t2 = FancyBboxPatch((0.25, 7.75), 9.70, 1.72, boxstyle="round,pad=0.02,rounding_size=0.08",
                        facecolor="#F0FDF4", edgecolor="#16A34A", linewidth=1.25, linestyle="--")
    ax.add_patch(t2)
    ax.text(0.48, 9.28, "2. Application Tier", ha="left", va="center", fontsize=9.4, fontweight="bold", color="#15803D")
    draw_box(ax, 0.50, 7.90, 9.20, 1.18, "grader-backend (Spring Boot 4.1.1 / Java 21)", [
        "• REST API + Stateless JWT Auth & RBAC (ADMIN / LECTURER / STUDENT)  |  STOMP WebSocket (/ws)",
        "• SubmissionProducer (đẩy bài nộp vào hàng đợi)  |  SubmissionStatusConsumer (đẩy kết quả về UI)"
    ], "#DCFCE7", "#16A34A", "#BBF7D0", 9.4, 8.4)

    # Tier 3: Messaging & Data Tier
    t3 = FancyBboxPatch((0.25, 5.15), 9.70, 1.98, boxstyle="round,pad=0.02,rounding_size=0.08",
                        facecolor="#FFFBEB", edgecolor="#D97706", linewidth=1.25, linestyle="--")
    ax.add_patch(t3)
    ax.text(5.10, 6.94, "3. Messaging & Data Tier", ha="center", va="center", fontsize=9.4, fontweight="bold", color="#B45309")
    draw_box(ax, 0.50, 5.32, 4.35, 1.40, "RabbitMQ 4 (Message Broker)", [
        "• submission.queue (hàng đợi chấm bài)",
        "• submission.dlx → submission.dlq (DLQ)",
        "• submission.status.queue (sự kiện WS)"
    ], "#FEF3C7", "#D97706", "#FDE68A", 9.3, 8.4)
    draw_box(ax, 5.35, 5.32, 4.35, 1.40, "PostgreSQL 16 (grader DB)", [
        "• Users, Courses, CourseUsers",
        "• Assignments & Public / Hidden Tests",
        "• Submissions, GradingRuns & Results"
    ], "#E0E7FF", "#4F46E5", "#C7D2FE", 9.3, 8.4)

    # Tier 4: Worker Tier
    t4 = FancyBboxPatch((0.25, 2.85), 9.70, 1.68, boxstyle="round,pad=0.02,rounding_size=0.08",
                        facecolor="#FAF5FF", edgecolor="#9333EA", linewidth=1.25, linestyle="--")
    ax.add_patch(t4)
    ax.text(5.10, 4.34, "4. Worker Tier", ha="center", va="center", fontsize=9.4, fontweight="bold", color="#7E22CE")
    draw_box(ax, 0.50, 3.00, 9.20, 1.12, "grader-worker (Spring Boot 4.1.1 / Java 21 + Fabric8 K8s Client 8.0)", [
        "• 8 Consumer Threads (prefetch=8)  |  SubmissionConsumer (Retry 3x & DLQ)  |  GradingService",
        "• KubernetesJobService (tạo NetworkPolicy, ConfigMap, K8s Job)  |  SubmissionStatusProducer"
    ], "#F3E8FF", "#9333EA", "#E9D5FF", 9.4, 8.4)

    # Tier 5: Execution Tier
    t5 = FancyBboxPatch((0.25, 0.22), 9.70, 2.00, boxstyle="round,pad=0.02,rounding_size=0.08",
                        facecolor="#FEF2F2", edgecolor="#DC2626", linewidth=1.25, linestyle="--")
    ax.add_patch(t5)
    ax.text(5.10, 2.04, "5. Execution Tier — Kubernetes (kind + Calico CNI, namespace: grader)",
            ha="center", va="center", fontsize=9.3, fontweight="bold", color="#B91C1C")
    draw_box(ax, 0.48, 0.38, 2.85, 1.42, "ConfigMap Input", [
        "grading-{sub}-{run}-input",
        "• Chứa request.json",
        "• Mount /input (ReadOnly)"
    ], "#FFEDD5", "#EA580C", "#FED7AA", 9.1, 8.2)
    draw_box(ax, 3.60, 0.38, 3.10, 1.42, "Ephemeral K8s Job & Pod", [
        "grader-runner:dev (Java/Py)",
        "• Non-Root / RO RootFS",
        "• 512Mi RAM / 1 CPU / 30s"
    ], "#FECACA", "#DC2626", "#FCA5A5", 9.1, 8.2)
    draw_box(ax, 6.95, 0.38, 2.77, 1.42, "Calico NetworkPolicy", [
        "deny-all-grader-traffic",
        "• Ingress: DENY ALL",
        "• Egress: DENY ALL"
    ], "#FEE2E2", "#991B1B", "#FECACA", 9.1, 8.2)

    # Clean vertical arrows anchored to outer boundaries so ZERO arrows cross tier titles!
    draw_arrow(ax, 5.10, 10.10, 5.10, 9.47, "REST API (JWT) & STOMP WebSocket (/ws)", bidirectional=True, fontsize=8.3)
    draw_arrow(ax, 2.68, 7.75, 2.68, 7.13, "Publish jobs & consume status", bidirectional=True, fontsize=8.1)
    draw_arrow(ax, 7.52, 7.75, 7.52, 7.13, "JPA / JDBC (CRUD & Runs)", bidirectional=True, fontsize=8.1)
    draw_arrow(ax, 2.68, 5.15, 2.68, 4.53, "Consume (8 threads) & status", bidirectional=True, fontsize=8.1)
    draw_arrow(ax, 7.52, 5.15, 7.52, 4.53, "Load tests & save verdicts", bidirectional=True, fontsize=8.1)

    draw_arrow(ax, 1.90, 2.85, 1.90, 2.22, "1. Create ConfigMap", fontsize=8.0)
    draw_arrow(ax, 5.15, 2.85, 5.15, 2.22, "2. Create Job & read stdout", fontsize=8.0)
    draw_arrow(ax, 8.34, 2.85, 8.34, 2.22, "Apply @PostConstruct", fontsize=8.0)

    save_both(fig, "01_system_architecture")


# ==============================================================================
# 3. Hình 2.4: UML Sequence Diagram WITHOUT Bottom Footbox!
# ==============================================================================
def draw_sequence_no_footbox():
    fig, ax = plt.subplots(figsize=(11.4, 12.0), dpi=300)
    ax.set_xlim(0, 11.4)
    ax.set_ylim(0, 12.0)
    ax.axis("off")

    ax.text(5.7, 11.72, "LUỒNG DỮ LIỆU NỘP BÀI VÀ CHẤM ĐIỂM THỜI GIAN THỰC (END-TO-END)",
            ha="center", va="center", fontsize=12.0, fontweight="bold", color="#0F172A")

    parts = [
        ("Student UI\n(React + STOMP)", 1.10, "#DBEAFE", "#2563EB"),
        ("Backend API\n(Spring Boot)",  3.05, "#DCFCE7", "#16A34A"),
        ("PostgreSQL 16\n(grader DB)",   4.95, "#E0E7FF", "#4F46E5"),
        ("RabbitMQ 4\n(Queues)",         6.75, "#FEF3C7", "#D97706"),
        ("Grader Worker\n(8 Threads)",   8.55, "#F3E8FF", "#9333EA"),
        ("K8s Cluster\n(Job + Pod)",    10.35, "#FECACA", "#DC2626"),
    ]

    top_y = 10.72
    bot_y = 0.25  # Lifelines terminate cleanly — NO bottom participant footboxes!

    for label, x, fc, ec in parts:
        box = FancyBboxPatch((x - 0.80, top_y), 1.60, 0.68, boxstyle="round,pad=0.02,rounding_size=0.06",
                             facecolor=fc, edgecolor=ec, linewidth=1.3)
        ax.add_patch(box)
        ax.text(x, top_y + 0.34, label, ha="center", va="center", fontsize=8.5, fontweight="bold", color="#0F172A")
        ax.plot([x, x], [top_y, bot_y], color="#64748B", lw=1.1, linestyle="--", zorder=1)

    xs = [p[1] for p in parts]

    def draw_group(y_top, y_bot, x_left, x_right, title):
        g = FancyBboxPatch((x_left, y_bot), x_right - x_left, y_top - y_bot,
                           boxstyle="round,pad=0.01,rounding_size=0.04",
                           facecolor="none", edgecolor="#94A3B8", linewidth=1.1, zorder=2)
        ax.add_patch(g)
        tw = min(len(title) * 0.115 + 0.45, x_right - x_left - 0.15)
        tab = FancyBboxPatch((x_left, y_top - 0.32), tw, 0.32,
                             boxstyle="round,pad=0.01,rounding_size=0.03",
                             facecolor="#F1F5F9", edgecolor="#94A3B8", linewidth=1.0, zorder=3)
        ax.add_patch(tab)
        ax.text(x_left + 0.12, y_top - 0.16, title, ha="left", va="center",
                fontsize=8.5, fontweight="bold", color="#1E293B", zorder=4)

    def msg(y, i_from, i_to, label, dashed=False):
        x1, x2 = xs[i_from], xs[i_to]
        ls = "--" if dashed else "-"
        arr = FancyArrowPatch((x1, y), (x2, y), arrowstyle="-|>", mutation_scale=13,
                              linewidth=1.35, linestyle=ls, color="#1E293B", zorder=5)
        ax.add_patch(arr)
        mx = (x1 + x2) / 2
        ax.text(mx, y + 0.11, label, ha="center", va="bottom", fontsize=7.9, color="#0F172A",
                bbox=dict(boxstyle="square,pad=0.04", facecolor="white", edgecolor="none", alpha=0.92), zorder=6)

    # Group 1: Submit & Enqueue
    draw_group(10.42, 7.95, 0.18, 7.55, "1. Submit & Enqueue")
    msg(9.80, 0, 1, "POST /assignments/{id}/submissions")
    msg(9.35, 1, 2, "Lưu Submission & GradingRun (QUEUED)")
    msg(8.90, 1, 3, "Publish {submissionId, gradingRunId} → submission.queue")
    msg(8.48, 1, 0, "202 Accepted (QUEUED)", dashed=True)
    msg(8.08, 0, 1, "STOMP CONNECT (JWT) & SUBSCRIBE")

    # Group 2: Consume & Notify RUNNING
    draw_group(7.68, 5.45, 0.18, 9.35, "2. Consume & Notify RUNNING")
    msg(7.10, 3, 4, "Deliver (Unacked, prefetch=8)")
    msg(6.65, 4, 2, "Tải GradingRun & TestCases; cập nhật RUNNING")
    msg(6.22, 4, 3, "Publish {RUNNING} → status.queue")
    msg(5.85, 3, 1, "SubmissionStatusConsumer nhận sự kiện")
    msg(5.56, 1, 0, "WS Push (RUNNING)", dashed=True)

    # Group 3: Isolated K8s Execution
    draw_group(5.18, 2.78, 7.70, 11.22, "3. Isolated K8s Execution")
    msg(4.60, 4, 5, "Dọn Job/ConfigMap cũ")
    msg(4.18, 4, 5, "Tạo ConfigMap + K8s Job")
    self_x = xs[5]
    ax.plot([self_x, self_x + 0.42, self_x + 0.42, self_x], [3.86, 3.86, 3.52, 3.52], color="#1E293B", lw=1.3, zorder=5)
    ax.add_patch(FancyArrowPatch((self_x + 0.18, 3.52), (self_x, 3.52), arrowstyle="-|>", mutation_scale=12, lw=1.3, color="#1E293B", zorder=5))
    ax.text(self_x - 0.10, 3.69, "Chạy grader-runner Pod\n(Java 21 / Python 3)", ha="right", va="center",
            fontsize=7.8, color="#0F172A",
            bbox=dict(boxstyle="round,pad=0.14", facecolor="#FFF5F5", edgecolor="#FCA5A5", lw=0.7), zorder=6)
    msg(3.20, 4, 5, "Đọc stdout JSON")
    msg(2.88, 4, 5, "Xóa Job & ConfigMap")

    # Group 4: Persist Verdict & Real-Time Push
    draw_group(2.52, 0.45, 0.18, 9.35, "4. Persist Verdict & Real-Time Push")
    msg(1.96, 4, 2, "Lưu SubmissionTest, điểm số & Verdict cuối cùng")
    msg(1.56, 4, 3, "Publish {status, grade} → status.queue")
    msg(1.18, 4, 3, "ACK message (submission.queue)", dashed=True)
    msg(0.86, 3, 1, "SubmissionStatusConsumer nhận kết quả")
    msg(0.56, 1, 0, "WS Push (Verdict & Score)", dashed=True)

    save_both(fig, "02_submission_data_flow")


# ==============================================================================
# 4a. Hình 2.5: 4-Layer Defense-in-Depth Sandbox on K8s (Generous Width!)
# ==============================================================================
def draw_sandbox_4layers():
    fig, ax = plt.subplots(figsize=(10.6, 6.8), dpi=300)
    ax.set_xlim(0, 10.6)
    ax.set_ylim(0, 6.8)
    ax.axis("off")

    ax.text(5.3, 6.52, "MÔ HÌNH PHÒNG THỦ CHIỀU SÂU 4 LỚP CHO MÃ NGUỒN SINH VIÊN",
            ha="center", va="center", fontsize=11.8, fontweight="bold", color="#0F172A")

    ns_box = FancyBboxPatch((0.20, 0.20), 10.20, 6.02, boxstyle="round,pad=0.02,rounding_size=0.08",
                            facecolor="#FAFAFA", edgecolor="#334155", linewidth=1.4)
    ax.add_patch(ns_box)
    ax.text(5.3, 5.96, "Kubernetes Namespace: grader  (kind + Calico CNI)", ha="center", va="center",
            fontsize=10.2, fontweight="bold", color="#0F172A")

    # Layer 1
    l1 = FancyBboxPatch((0.45, 4.78), 9.70, 0.92, boxstyle="round,pad=0.02,rounding_size=0.06",
                        facecolor="#FEE2E2", edgecolor="#DC2626", linewidth=1.3)
    ax.add_patch(l1)
    ax.text(5.3, 5.44, "Lớp 1 — Cách ly mạng (Calico NetworkPolicy: deny-all-grader-traffic)",
            ha="center", va="center", fontsize=9.8, fontweight="bold", color="#991B1B")
    ax.text(5.3, 5.04, "podSelector: role=student-grader  |  PolicyTypes: Ingress & Egress = DENY ALL (chặn Internet, CoreDNS, DB, MQ)",
            ha="center", va="center", fontsize=8.4, color="#7F1D1D")

    # Layer 2
    l2 = FancyBboxPatch((0.45, 3.70), 9.70, 0.88, boxstyle="round,pad=0.02,rounding_size=0.06",
                        facecolor="#FFEDD5", edgecolor="#EA580C", linewidth=1.3)
    ax.add_patch(l2)
    ax.text(5.3, 4.33, "Lớp 2 — Giới hạn vòng đời Kubernetes Job",
            ha="center", va="center", fontsize=9.8, fontweight="bold", color="#9A3412")
    ax.text(5.3, 3.94, "backoffLimit: 0   |   activeDeadlineSeconds: 30s   |   ttlSecondsAfterFinished: 300s   |   Dọn dẹp chủ động trong finally",
            ha="center", va="center", fontsize=8.4, color="#7C2D12")

    # Layer 3
    l3 = FancyBboxPatch((0.45, 0.42), 9.70, 3.08, boxstyle="round,pad=0.02,rounding_size=0.06",
                        facecolor="#FEFCE8", edgecolor="#CA8A04", linewidth=1.3)
    ax.add_patch(l3)
    ax.text(5.3, 3.24, "Lớp 3 — Pod SecurityContext (restartPolicy: Never)",
            ha="center", va="center", fontsize=9.8, fontweight="bold", color="#854D0E")
    ax.text(5.3, 2.90, "Cô lập danh tính người dùng:  runAsNonRoot: true   |   UID: 1000   |   GID: 1000   |   fsGroup: 1000",
            ha="center", va="center", fontsize=8.6, color="#713F12")

    # Layer 4
    l4 = FancyBboxPatch((0.72, 0.62), 9.16, 2.04, boxstyle="round,pad=0.02,rounding_size=0.06",
                        facecolor="#FFFFFF", edgecolor="#16A34A", linewidth=1.3)
    ax.add_patch(l4)
    ax.text(5.3, 2.42, "Lớp 4 — Container: grader-runner:dev (Java 21 + Python 3 + GNU time)",
            ha="center", va="center", fontsize=9.5, fontweight="bold", color="#166534")

    draw_box(ax, 0.94, 0.78, 2.78, 1.38, "Tăng cường Kernel & FS", [
        "• readOnlyRootFilesystem: true",
        "• allowPrivilegeEscalation: false",
        "• capabilities.drop: [ALL]"
    ], "#DCFCE7", "#16A34A", "#BBF7D0", 8.8, 8.0)

    draw_box(ax, 3.91, 0.78, 2.78, 1.38, "Hạn mức CPU / RAM / Disk", [
        "• CPU: 500m req / 1000m limit",
        "• RAM: 512Mi (OOM → MLE)",
        "• Ephemeral Storage: 100Mi"
    ], "#DBEAFE", "#2563EB", "#BFDBFE", 8.8, 8.0)

    draw_box(ax, 6.88, 0.78, 2.78, 1.38, "Phân vùng gắn kết", [
        "• /input → ConfigMap (RO)",
        "• /tmp → emptyDir (≤ 50Mi)",
        "• Không có kết nối DB / MQ"
    ], "#E0E7FF", "#4F46E5", "#C7D2FE", 8.8, 8.0)

    save_both(fig, "03a_sandbox_security")


# ==============================================================================
# 4b. Hình 2.6: Pod-Kill Recovery & RabbitMQ Retry / DLQ Pipeline
# ==============================================================================
def draw_pod_kill_recovery():
    fig, ax = plt.subplots(figsize=(10.6, 6.2), dpi=300)
    ax.set_xlim(0, 10.6)
    ax.set_ylim(0, 6.2)
    ax.axis("off")

    ax.text(5.3, 5.92, "LUỒNG XỬ LÝ NGOẠI LỆ VÀ PHỤC HỒI LỖI POD-KILL (RETRY & DLQ)",
            ha="center", va="center", fontsize=11.6, fontweight="bold", color="#0F172A")

    draw_box(ax, 0.25, 4.45, 2.00, 1.02, "RabbitMQ 4", ["submission.queue"], "#FEF3C7", "#D97706", "#FDE68A", 9.2, 8.5, "center")
    draw_box(ax, 2.75, 4.45, 2.25, 1.02, "1. Nhận thông điệp", ["Worker (8 threads)", "Message Unacked"], "#F3E8FF", "#9333EA", "#E9D5FF", 9.2, 8.4, "center")
    draw_box(ax, 5.50, 4.45, 2.30, 1.02, "2. Dọn dẹp lũy đẳng", ["Xóa Job & ConfigMap", "tồn dư (nếu có)"], "#E0E7FF", "#4F46E5", "#C7D2FE", 9.2, 8.4, "center")
    draw_box(ax, 8.30, 4.45, 2.05, 1.02, "3. Thực thi K8s Job", ["Tạo Pod mới", "Chờ Complete/Failed"], "#DBEAFE", "#2563EB", "#BFDBFE", 9.2, 8.4, "center")

    draw_arrow(ax, 2.25, 4.96, 2.75, 4.96)
    draw_arrow(ax, 5.00, 4.96, 5.50, 4.96)
    draw_arrow(ax, 7.80, 4.96, 8.30, 4.96)

    draw_box(ax, 0.45, 2.15, 4.65, 1.48, "Pod bị Kill / Lỗi hạ tầng (RuntimeException)", [
        "• Giữ nguyên trạng thái GradingRun = RUNNING",
        "• Spring AMQP Retry (tối đa 3 lần, cách nhau 2s)",
        "• Dọn sạch Job cũ và khởi tạo lại Pod mới sạch sẽ"
    ], "#FEF9C3", "#CA8A04", "#FEF08A", 9.0, 8.4)

    draw_box(ax, 5.55, 2.15, 4.80, 1.48, "Kết luận bình thường / GradingException", [
        "• AC, WA, CE, TLE, MLE (OOM), RE, OLE",
        "• Lưu kết quả vào PostgreSQL và đẩy WebSocket",
        "• Gửi tín hiệu ACK thông điệp (không retry)"
    ], "#DCFCE7", "#16A34A", "#BBF7D0", 9.0, 8.4)

    draw_box(ax, 0.95, 0.28, 8.70, 1.25, "Cạn 3 lần thử lại → Dead-Letter Queue (submission.dlx → submission.dlq)", [
        "• handleDeadLetter() cập nhật Submission.status = SYSTEM_ERROR và GradingRun.status = FAILED",
        "• Ghi nhận thời điểm finished_at và đẩy thông báo SYSTEM_ERROR lên giao diện qua WebSocket"
    ], "#FEE2E2", "#DC2626", "#FECACA", 9.1, 8.4)

    draw_arrow(ax, 8.75, 4.45, 4.25, 3.63, "Pod killed / Lỗi K8s", label_offset=(-0.05, 0.14), fontsize=8.2)
    draw_arrow(ax, 9.45, 4.45, 8.20, 3.63, "Complete / OOM / Timeout", label_offset=(0.25, 0.08), fontsize=8.2)
    draw_arrow(ax, 2.80, 3.63, 6.20, 4.45, "Thử lại (≤ 3 lần)", color="#CA8A04", rad=-0.10, label_offset=(-0.35, 0.14), fontsize=8.2)
    draw_arrow(ax, 2.80, 2.15, 2.80, 1.53, "Sau 3 lần lỗi", label_offset=(0.88, 0.0), fontsize=8.2)

    save_both(fig, "03b_pod_kill_recovery")


# ==============================================================================
# 5 & 6. Use Case Diagrams (Hình 2.1 & Hình 2.2)
# ==============================================================================
def draw_actor(ax, x, y, label, scale=1.0):
    head_r = 0.14 * scale
    ax.add_patch(Circle((x, y + 0.36 * scale), head_r, facecolor="white", edgecolor="#0F172A", linewidth=1.6))
    ax.plot([x, x], [y + 0.22 * scale, y - 0.18 * scale], color="#0F172A", lw=1.6)
    ax.plot([x - 0.24 * scale, x + 0.24 * scale], [y + 0.08 * scale, y + 0.08 * scale], color="#0F172A", lw=1.6)
    ax.plot([x, x - 0.18 * scale], [y - 0.18 * scale, y - 0.50 * scale], color="#0F172A", lw=1.6)
    ax.plot([x, x + 0.18 * scale], [y - 0.18 * scale, y - 0.50 * scale], color="#0F172A", lw=1.6)
    ax.text(x, y - 0.68 * scale, label, ha="center", va="top", fontsize=9.5, fontweight="bold", color="#0F172A")


def draw_usecase(ax, x, y, w, h, label):
    ell = Ellipse((x, y), w, h, facecolor="#F8FAFC", edgecolor="#1E293B", linewidth=1.2)
    ax.add_patch(ell)
    ax.text(x, y, label, ha="center", va="center", fontsize=9.2, color="#0F172A")


def draw_usecase_overview():
    fig, ax = plt.subplots(figsize=(9.8, 8.2), dpi=300)
    ax.set_xlim(-0.5, 9.5)
    ax.set_ylim(0, 8.2)
    ax.axis("off")

    pkg = FancyBboxPatch((3.3, 0.25), 6.0, 7.70, boxstyle="round,pad=0.02,rounding_size=0.06",
                         facecolor="white", edgecolor="#1E293B", linewidth=1.4)
    ax.add_patch(pkg)
    ax.text(6.30, 7.68, "Grader-RS System", ha="center", va="center", fontsize=11.5, fontweight="bold", color="#0F172A")

    actors = {
        "user": (1.35, 6.75, "AuthenticatedUser"),
        "std":  (1.35, 4.95, "Student"),
        "lec":  (1.35, 2.75, "Lecturer"),
        "adm":  (1.35, 0.90, "Admin"),
    }
    for key, (x, y, lbl) in actors.items():
        draw_actor(ax, x, y, lbl, scale=0.78)

    for child, rad in (("std", -0.22), ("lec", -0.26), ("adm", -0.30)):
        cx, cy, _ = actors[child]
        arr = FancyArrowPatch((cx - 0.55, cy + 0.08), (0.68, 6.65),
                              arrowstyle="-|>", mutation_scale=12, lw=1.05,
                              color="#475569", connectionstyle=f"arc3,rad={rad}")
        ax.add_patch(arr)

    ucs = [
        (6.30, 7.15, 4.3, 0.42, "Login", "user"),
        (6.30, 6.62, 4.3, 0.42, "Logout", "user"),
        (6.30, 6.09, 4.3, 0.42, "ChangePassword", "user"),
        (6.30, 5.32, 4.3, 0.42, "SubmitSourceCode", "std"),
        (6.30, 4.78, 4.3, 0.42, "ViewOwnSubmissionResults", "std"),
        (6.30, 4.02, 4.3, 0.42, "ManageCourses", "lec"),
        (6.30, 3.50, 4.3, 0.42, "ManageAssignments", "lec"),
        (6.30, 2.98, 4.3, 0.42, "ManageTestCases", "lec"),
        (6.30, 2.46, 4.3, 0.42, "ReviewStudentSubmissions", "lec"),
        (6.30, 1.94, 4.3, 0.42, "ExportCourseResults", "lec"),
        (6.30, 1.42, 4.3, 0.42, "ViewCourseLeaderboard", "lec"),
        (6.30, 0.72, 4.5, 0.44, "ManageUsersAndPermissions", "adm"),
    ]
    for ux, uy, uw, uh, ulbl, akey in ucs:
        draw_usecase(ax, ux, uy, uw, uh, ulbl)
        ax_x, ax_y, _ = actors[akey]
        ax.plot([ax_x + 0.30, ux - uw / 2], [ax_y + 0.05, uy], color="#334155", lw=1.0)

    save_both(fig, "usecase_overview")


def draw_usecase_course():
    fig, ax = plt.subplots(figsize=(9.2, 4.8), dpi=300)
    ax.set_xlim(0, 9.2)
    ax.set_ylim(0, 4.8)
    ax.axis("off")

    pkg = FancyBboxPatch((2.6, 0.30), 6.25, 4.20, boxstyle="round,pad=0.02,rounding_size=0.06",
                         facecolor="white", edgecolor="#1E293B", linewidth=1.4)
    ax.add_patch(pkg)
    ax.text(5.725, 4.22, "Course & Assignment Management", ha="center", va="center",
            fontsize=11.0, fontweight="bold", color="#0F172A")

    draw_actor(ax, 1.05, 2.40, "Lecturer", scale=0.95)

    ucs = [
        (5.72, 3.68, 4.2, 0.46, "ManageCourses"),
        (5.72, 3.08, 4.2, 0.46, "ManageCourseMembership"),
        (5.72, 2.48, 4.2, 0.46, "ManageAssignments"),
        (5.72, 1.88, 4.2, 0.46, "ManageTestCases"),
        (5.72, 1.28, 4.2, 0.46, "ViewCourseLeaderboard"),
        (5.72, 0.68, 4.2, 0.46, "ExportCourseResults"),
    ]
    for ux, uy, uw, uh, ulbl in ucs:
        draw_usecase(ax, ux, uy, uw, uh, ulbl)
        ax.plot([1.42, ux - uw / 2], [2.45, uy], color="#334155", lw=1.05)

    save_both(fig, "usecase_course_and_assignment")


# ==============================================================================
# 7. Database ERD (Hình 2.7)
# ==============================================================================
def draw_database_erd():
    dot_src = r'''
digraph ERD {
  graph [rankdir=TB, splines=ortho, nodesep=0.55, ranksep=0.58, bgcolor=white, fontname="DejaVu Sans", pad=0.18];
  node [shape=plaintext, fontname="DejaVu Sans", fontsize=10];
  edge [fontname="DejaVu Sans", fontsize=9, color="#1E293B", penwidth=1.1, arrowhead=none];

  User [label=<
    <TABLE BORDER="1" CELLBORDER="0" CELLSPACING="0" CELLPADDING="4" COLOR="#1E293B" BGCOLOR="white">
      <TR><TD BGCOLOR="#F1F5F9" ALIGN="CENTER" BORDER="1" SIDES="B"><B>User (users)</B></TD></TR>
      <TR><TD ALIGN="LEFT">+ id : Long (PK)</TD></TR>
      <TR><TD ALIGN="LEFT">+ role : String (STUDENT/LECTURER/ADMIN)</TD></TR>
      <TR><TD ALIGN="LEFT">+ username : String (UQ)</TD></TR>
      <TR><TD ALIGN="LEFT">+ password_hash : String</TD></TR>
      <TR><TD ALIGN="LEFT">+ status : String (ACTIVE/INACTIVE/LOCKED)</TD></TR>
    </TABLE>
  >];

  CourseUser [label=<
    <TABLE BORDER="1" CELLBORDER="0" CELLSPACING="0" CELLPADDING="4" COLOR="#1E293B" BGCOLOR="white">
      <TR><TD BGCOLOR="#F1F5F9" ALIGN="CENTER" BORDER="1" SIDES="B"><B>CourseUser (course_users)</B></TD></TR>
      <TR><TD ALIGN="LEFT">+ id : Long (PK)</TD></TR>
      <TR><TD ALIGN="LEFT">+ user_id : Long (FK)</TD></TR>
      <TR><TD ALIGN="LEFT">+ course_id : Long (FK)</TD></TR>
      <TR><TD ALIGN="LEFT"><I>UQ (course_id, user_id)</I></TD></TR>
    </TABLE>
  >];

  Course [label=<
    <TABLE BORDER="1" CELLBORDER="0" CELLSPACING="0" CELLPADDING="4" COLOR="#1E293B" BGCOLOR="white">
      <TR><TD BGCOLOR="#F1F5F9" ALIGN="CENTER" BORDER="1" SIDES="B"><B>Course (courses)</B></TD></TR>
      <TR><TD ALIGN="LEFT">+ id : Long (PK)</TD></TR>
      <TR><TD ALIGN="LEFT">+ code : String (UQ)</TD></TR>
      <TR><TD ALIGN="LEFT">+ course_name : String</TD></TR>
      <TR><TD ALIGN="LEFT">+ description : Text</TD></TR>
    </TABLE>
  >];

  Assignment [label=<
    <TABLE BORDER="1" CELLBORDER="0" CELLSPACING="0" CELLPADDING="4" COLOR="#1E293B" BGCOLOR="white">
      <TR><TD BGCOLOR="#F1F5F9" ALIGN="CENTER" BORDER="1" SIDES="B"><B>Assignment (assignments)</B></TD></TR>
      <TR><TD ALIGN="LEFT">+ id : Long (PK)</TD></TR>
      <TR><TD ALIGN="LEFT">+ course_id : Long (FK)</TD></TR>
      <TR><TD ALIGN="LEFT">+ created_by_user_id : Long (FK)</TD></TR>
      <TR><TD ALIGN="LEFT">+ code : String</TD></TR>
      <TR><TD ALIGN="LEFT">+ title : String</TD></TR>
      <TR><TD ALIGN="LEFT">+ opening_time / closing_time : DateTime</TD></TR>
      <TR><TD ALIGN="LEFT">+ submission_limit : Int</TD></TR>
      <TR><TD ALIGN="LEFT">+ allowed_languages : List (JAVA, PYTHON)</TD></TR>
      <TR><TD ALIGN="LEFT">+ assignment_status : DRAFT/PUBLISHED/CLOSED</TD></TR>
    </TABLE>
  >];

  Submission [label=<
    <TABLE BORDER="1" CELLBORDER="0" CELLSPACING="0" CELLPADDING="4" COLOR="#1E293B" BGCOLOR="white">
      <TR><TD BGCOLOR="#F1F5F9" ALIGN="CENTER" BORDER="1" SIDES="B"><B>Submission (submissions)</B></TD></TR>
      <TR><TD ALIGN="LEFT">+ id : Long (PK)</TD></TR>
      <TR><TD ALIGN="LEFT">+ assignment_id : Long (FK)</TD></TR>
      <TR><TD ALIGN="LEFT">+ user_id : Long (FK)</TD></TR>
      <TR><TD ALIGN="LEFT">+ source_code : Text</TD></TR>
      <TR><TD ALIGN="LEFT">+ programming_language : String</TD></TR>
      <TR><TD ALIGN="LEFT">+ status : String (QUEUED..SYSTEM_ERROR)</TD></TR>
      <TR><TD ALIGN="LEFT">+ grade : Decimal</TD></TR>
      <TR><TD ALIGN="LEFT">+ attempt_number : Int</TD></TR>
    </TABLE>
  >];

  Test [label=<
    <TABLE BORDER="1" CELLBORDER="0" CELLSPACING="0" CELLPADDING="4" COLOR="#1E293B" BGCOLOR="white">
      <TR><TD BGCOLOR="#F1F5F9" ALIGN="CENTER" BORDER="1" SIDES="B"><B>Test (tests)</B></TD></TR>
      <TR><TD ALIGN="LEFT">+ id : Long (PK)</TD></TR>
      <TR><TD ALIGN="LEFT">+ assignment_id : Long (FK)</TD></TR>
      <TR><TD ALIGN="LEFT">+ name : String</TD></TR>
      <TR><TD ALIGN="LEFT">+ input / expected_output : Text</TD></TR>
      <TR><TD ALIGN="LEFT">+ is_public : Boolean</TD></TR>
      <TR><TD ALIGN="LEFT">+ display_order : Int</TD></TR>
      <TR><TD ALIGN="LEFT">+ time_limit_ms : Long</TD></TR>
      <TR><TD ALIGN="LEFT">+ memory_limit_kib : Long</TD></TR>
    </TABLE>
  >];

  GradingRun [label=<
    <TABLE BORDER="1" CELLBORDER="0" CELLSPACING="0" CELLPADDING="4" COLOR="#1E293B" BGCOLOR="white">
      <TR><TD BGCOLOR="#F1F5F9" ALIGN="CENTER" BORDER="1" SIDES="B"><B>GradingRun (grading_runs)</B></TD></TR>
      <TR><TD ALIGN="LEFT">+ id : Long (PK)</TD></TR>
      <TR><TD ALIGN="LEFT">+ submission_id : Long (FK)</TD></TR>
      <TR><TD ALIGN="LEFT">+ triggered_by_user_id : Long (FK)</TD></TR>
      <TR><TD ALIGN="LEFT">+ reason : Text</TD></TR>
      <TR><TD ALIGN="LEFT">+ status : QUEUED/RUNNING/COMPLETED/FAILED</TD></TR>
      <TR><TD ALIGN="LEFT">+ grade : Decimal</TD></TR>
      <TR><TD ALIGN="LEFT">+ created_at / started_at / finished_at : DateTime</TD></TR>
    </TABLE>
  >];

  SubmissionTest [label=<
    <TABLE BORDER="1" CELLBORDER="0" CELLSPACING="0" CELLPADDING="4" COLOR="#1E293B" BGCOLOR="white">
      <TR><TD BGCOLOR="#F1F5F9" ALIGN="CENTER" BORDER="1" SIDES="B"><B>SubmissionTest (submission_tests)</B></TD></TR>
      <TR><TD ALIGN="LEFT">+ id : Long (PK)</TD></TR>
      <TR><TD ALIGN="LEFT">+ grading_run_id : Long (FK)</TD></TR>
      <TR><TD ALIGN="LEFT">+ test_id : Long (FK)</TD></TR>
      <TR><TD ALIGN="LEFT">+ status : String</TD></TR>
      <TR><TD ALIGN="LEFT">+ actual_output : Text</TD></TR>
      <TR><TD ALIGN="LEFT">+ memory_used_kib : Long</TD></TR>
      <TR><TD ALIGN="LEFT">+ execution_time_ms : Long</TD></TR>
    </TABLE>
  >];

  { rank=same; User; CourseUser; Course; }
  { rank=same; Submission; Test; }
  { rank=same; GradingRun; SubmissionTest; }

  User -> CourseUser [taillabel="1 ", headlabel=" 0..*", weight=10];
  CourseUser -> Course [taillabel="0..* ", headlabel=" 1", weight=10];
  Course -> Assignment [taillabel="1 ", headlabel=" 0..*"];
  User -> Assignment [taillabel="1 ", headlabel=" 0..*"];
  User -> Submission [taillabel="1 ", headlabel=" 0..*"];
  Assignment -> Submission [taillabel="1 ", headlabel=" 0..*"];
  Assignment -> Test [taillabel="1 ", headlabel=" 0..*"];
  Submission -> GradingRun [taillabel="1 ", headlabel=" 0..*"];
  GradingRun -> SubmissionTest [taillabel="1 ", headlabel=" 0..*"];
  Test -> SubmissionTest [taillabel="1 ", headlabel=" 0..*"];
}
'''
    dot_path = os.path.join(OUT_DIR, "database.dot")
    with open(dot_path, "w", encoding="utf-8") as f:
        f.write(dot_src)
    subprocess.run(["dot", "-Tsvg", dot_path, "-o", os.path.join(OUT_DIR, "database.svg")], check=True)
    subprocess.run(["dot", "-Tpng", "-Gdpi=260", dot_path, "-o", os.path.join(OUT_DIR, "database.png")], check=True)
    os.remove(dot_path)


if __name__ == "__main__":
    draw_single_vs_k8s()
    draw_system_architecture_portrait()
    draw_sequence_no_footbox()
    draw_sandbox_4layers()
    draw_pod_kill_recovery()
    draw_usecase_overview()
    draw_usecase_course()
    draw_database_erd()
    print("Regenerated ALL 8 polished vector SVG & PNG diagrams in", OUT_DIR)

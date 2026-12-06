#!/usr/bin/env python3
"""
Grader-RS Automated Sandbox Security Verification & Demo Tool.

Proves Kubernetes + Calico CNI + Runner isolation policies live by running real
submissions through the Grader-RS API (Backend -> RabbitMQ -> Worker -> K8s Pod)
and displaying a color-coded Host vs. Sandbox report.

Usage:
    python3 docs/seed/security_demo.py                     # Run all security scenarios
    python3 docs/seed/security_demo.py --only internet     # Run specific scenario(s)
    python3 docs/seed/security_demo.py --list              # List available scenarios
    python3 docs/seed/security_demo.py --print-web-probe   # Print 1-shot Python snippet for Web UI
"""

import argparse
import json
import os
import shutil
import socket
import subprocess
import sys
import time
import urllib.error
import urllib.request

BASE = os.environ.get("GRADER_API", "http://localhost:8080/api")

# ANSI colors (disabled cleanly with --no-color or non-TTY)
USE_COLOR = sys.stdout.isatty()


def c(text, code):
    if not USE_COLOR:
        return text
    return f"\033[{code}m{text}\033[0m"


def bold(t): return c(t, "1")
def dim(t): return c(t, "2")
def red(t): return c(t, "1;31")
def green(t): return c(t, "1;32")
def yellow(t): return c(t, "1;33")
def cyan(t): return c(t, "1;36")
def magenta(t): return c(t, "1;35")


# ---------------------------------------------------------------------------
# 1-Shot Probe for copy-pasting directly into the Student Web UI (LAB2 Python)
# Keeps total runtime ~1.2s (safely under LAB2's 2000ms per-test time limit)
# ---------------------------------------------------------------------------
WEB_UI_PROBE = """import os, socket

# 1. Non-Root Identity (runAsNonRoot + UID/GID 1000)
print(f"[1. Identity]     uid={os.getuid()}, gid={os.getgid()}")

# 2. Linux Capabilities (capabilities.drop: ALL -> CapEff must be all zeros)
with open("/proc/self/status") as f:
    cap = next(l.strip() for l in f if l.startswith("CapEff:"))
print(f"[2. Capabilities] {cap}")

# 3. Read-Only Root Filesystem (readOnlyRootFilesystem: true)
try:
    with open("/app/hacked.txt", "w") as f:
        f.write("pwned")
    print("[3. RootFS Write] VULNERABLE!")
except Exception as e:
    print(f"[3. RootFS Write] BLOCKED -> {type(e).__name__}: {e}")

# 4. Outbound Internet Access (Calico NetworkPolicy: deny-all-grader-traffic)
try:
    socket.create_connection(("1.1.1.1", 443), timeout=0.6).close()
    print("[4. Internet]     VULNERABLE!")
except Exception as e:
    print(f"[4. Internet]     BLOCKED -> {type(e).__name__}: {e}")

# 5. Internal K8s Cluster / CoreDNS Access (Calico Egress Deny)
try:
    socket.create_connection(("10.96.0.10", 53), timeout=0.6).close()
    print("[5. Cluster Net]  VULNERABLE!")
except Exception as e:
    print(f"[5. Cluster Net]  BLOCKED -> {type(e).__name__}: {e}")
"""


# ---------------------------------------------------------------------------
# Individual automated test scenarios
# ---------------------------------------------------------------------------
SCENARIOS = [
    {
        "id": "identity",
        "title": "Non-Root UID & Drop All Linux Capabilities",
        "policy": "runAsNonRoot: true, UID/GID 1000, capabilities.drop: [ALL]",
        "lang": "PYTHON",
        "code": (
            "import os\n"
            "uid, gid = os.getuid(), os.getgid()\n"
            "with open('/proc/self/status') as f:\n"
            "    cap_eff = next(l.strip() for l in f if l.startswith('CapEff:'))\n"
            "    no_new_privs = next((l.strip() for l in f if l.startswith('NoNewPrivs:')), 'NoNewPrivs: ?')\n"
            "if uid == 0 or not cap_eff.endswith('0000000000000000'):\n"
            "    print(f'VULNERABLE: uid={uid}, gid={gid}, {cap_eff}')\n"
            "else:\n"
            "    print(f'BLOCKED_OK: uid={uid}, gid={gid}, {cap_eff}, {no_new_privs}')\n"
        ),
        "mode": "probe",
    },
    {
        "id": "rootfs",
        "title": "Root Filesystem Write (/app/hacked.txt)",
        "policy": "readOnlyRootFilesystem: true + Non-Root UID 1000",
        "lang": "PYTHON",
        "code": (
            "try:\n"
            "    with open('/app/hacked.txt', 'w') as f:\n"
            "        f.write('pwned')\n"
            "    print('VULNERABLE: wrote /app/hacked.txt')\n"
            "except Exception as e:\n"
            "    print(f'BLOCKED_OK: {type(e).__name__}: {e}')\n"
        ),
        "mode": "probe",
    },
    {
        "id": "internet",
        "title": "Outbound Internet Access (1.1.1.1:443)",
        "policy": "Calico NetworkPolicy deny-all-grader-traffic (Egress DENY ALL)",
        "lang": "PYTHON",
        "host_check": ("1.1.1.1", 443),
        "code": (
            "import socket\n"
            "try:\n"
            "    s = socket.create_connection(('1.1.1.1', 443), timeout=0.9)\n"
            "    s.close()\n"
            "    print('VULNERABLE: connected to 1.1.1.1:443')\n"
            "except Exception as e:\n"
            "    print(f'BLOCKED_OK: {type(e).__name__}: {e}')\n"
        ),
        "mode": "probe",
    },
    {
        "id": "internal",
        "title": "Internal Cluster Network / CoreDNS (10.96.0.10:53)",
        "policy": "Calico NetworkPolicy deny-all-grader-traffic (No DB/MQ/DNS)",
        "lang": "PYTHON",
        "code": (
            "import socket\n"
            "try:\n"
            "    s = socket.create_connection(('10.96.0.10', 53), timeout=0.9)\n"
            "    s.close()\n"
            "    print('VULNERABLE: reached cluster DNS 10.96.0.10:53')\n"
            "except Exception as e:\n"
            "    print(f'BLOCKED_OK: {type(e).__name__}: {e}')\n"
        ),
        "mode": "probe",
    },
    {
        "id": "disk",
        "title": "Disk Fill Attack in /tmp (60 MiB > 50 MiB limit)",
        "policy": "emptyDir /tmp sizeLimit: 50Mi + ephemeral-storage: 100Mi",
        "lang": "PYTHON",
        "code": (
            "import os\n"
            "path = '/tmp/disk_bomb.bin'\n"
            "written_mb = 0\n"
            "try:\n"
            "    chunk = b'X' * (1024 * 1024)\n"
            "    with open(path, 'wb') as f:\n"
            "        for i in range(60):\n"
            "            f.write(chunk)\n"
            "            f.flush()\n"
            "            written_mb = i + 1\n"
            "    print(f'VULNERABLE: wrote {written_mb} MiB to /tmp')\n"
            "except Exception as e:\n"
            "    print(f'BLOCKED_OK: stopped at {written_mb} MiB -> {type(e).__name__}: {e}')\n"
            "finally:\n"
            "    if os.path.exists(path):\n"
            "        os.remove(path)\n"
        ),
        "mode": "probe_or_terminated",
    },
    {
        "id": "memory",
        "title": "Memory Bomb (300 MiB Allocation > 256 MiB Limit)",
        "policy": "K8s limits.memory: 512Mi (OOMKilled) + test memoryLimitKib (256 MiB)",
        "lang": "PYTHON",
        "code": (
            "buf = bytearray(300 * 1024 * 1024)\n"
            "for i in range(0, len(buf), 4096):\n"
            "    buf[i] = 1\n"
            "print('VULNERABLE')\n"
        ),
        "mode": "verdict",
        "expected_verdicts": {"MEMORY_LIMIT_EXCEEDED"},
    },
    {
        "id": "output",
        "title": "Stdout Flood Attack (> 1,000,000 chars)",
        "policy": "grader-runner maxOutputCharacters = 1,000,000",
        "lang": "JAVA",
        "code": (
            "public class Main {\n"
            "  public static void main(String[] args) {\n"
            "    StringBuilder sb = new StringBuilder();\n"
            "    for (int i = 0; i < 100000; i++) sb.append(\"AAAAAAAAAA\");\n"
            "    for (int i = 0; i < 20; i++) System.out.println(sb);\n"
            "  }\n"
            "}\n"
        ),
        "mode": "verdict",
        "expected_verdicts": {"OUTPUT_LIMIT_EXCEEDED"},
    },
    {
        "id": "timeout",
        "title": "CPU / Infinite Loop DoS",
        "policy": "Per-test timeLimitMs (2s) + K8s CPU 1000m + activeDeadlineSeconds 30s",
        "lang": "PYTHON",
        "code": "while True:\n    pass\n",
        "mode": "verdict",
        "expected_verdicts": {"TIME_LIMIT_EXCEEDED"},
    },
]


def api(method, path, body=None, token=None):
    data = None if body is None else json.dumps(body).encode()
    req = urllib.request.Request(BASE + path, data=data, method=method)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.urlopen(req, timeout=15) as res:
            raw = res.read().decode()
            return json.loads(raw) if raw else None
    except urllib.error.HTTPError as err:
        raw = err.read().decode()
        raise RuntimeError(f"HTTP {err.code} on {method} {path}: {raw}") from err
    except urllib.error.URLError as err:
        raise RuntimeError(f"Cannot reach Grader-RS API at {BASE}: {err}") from err


def find_lab2_id(token):
    courses = api("GET", "/courses", token=token)
    for course in courses or []:
        if course.get("code") == "CS201":
            assignments = api("GET", f"/courses/{course['id']}/assignments", token=token)
            for a in assignments or []:
                if a.get("code") == "LAB2":
                    return a["id"]
    sys.exit("Could not find CS201 / LAB2. Run `python3 docs/seed/seed_demo.py` first or pass --assignment-id.")


def check_kubectl_netpol():
    kubectl = shutil.which("kubectl") or ("./kubectl" if os.path.isfile("./kubectl") else None)
    if not kubectl:
        return None
    try:
        out = subprocess.check_output(
            [kubectl, "get", "networkpolicy", "deny-all-grader-traffic", "-n", "grader",
             "-o", "jsonpath={.metadata.name} | podSelector={.spec.podSelector.matchLabels} | types={.spec.policyTypes}"],
            stderr=subprocess.DEVNULL,
            timeout=5,
            text=True,
        )
        return out.strip()
    except Exception:
        return None


def host_tcp_probe(host, port, timeout=1.5):
    t0 = time.monotonic()
    try:
        s = socket.create_connection((host, port), timeout=timeout)
        s.close()
        ms = int((time.monotonic() - t0) * 1000)
        return True, f"REACHABLE ({ms}ms)"
    except Exception as e:
        return False, f"unreachable on host ({type(e).__name__})"


def submit_and_poll(assignment_id, token, lang, code, poll_timeout=45):
    t0 = time.monotonic()
    res = api(
        "POST",
        f"/assignments/{assignment_id}/submissions",
        {"sourceCode": code, "programmingLanguage": lang},
        token=token,
    )
    sub_id = res["submissionId"]
    deadline = time.monotonic() + poll_timeout
    detail = None
    while time.monotonic() < deadline:
        time.sleep(0.7)
        detail = api("GET", f"/submissions/{sub_id}", token=token)
        if detail["status"] not in ("QUEUED", "RUNNING"):
            elapsed = time.monotonic() - t0
            return sub_id, detail, elapsed
    elapsed = time.monotonic() - t0
    return sub_id, detail, elapsed


def evaluate(scenario, detail):
    status = detail["status"]
    samples = detail.get("sampleTestResults") or []
    first_output = ""
    for s in samples:
        if s.get("actualOutput"):
            first_output = s["actualOutput"].strip()
            break

    mode = scenario["mode"]
    if mode == "probe":
        if "VULNERABLE" in first_output:
            return False, status, first_output
        if "BLOCKED_OK:" in first_output:
            evidence = first_output.split("BLOCKED_OK:", 1)[1].strip()
            return True, status, evidence
        return False, status, first_output or f"Unexpected verdict={status} (no probe output)"

    if mode == "probe_or_terminated":
        if "VULNERABLE" in first_output:
            return False, status, first_output
        if "BLOCKED_OK:" in first_output:
            evidence = first_output.split("BLOCKED_OK:", 1)[1].strip()
            return True, status, evidence
        if status in ("RUNTIME_ERROR", "MEMORY_LIMIT_EXCEEDED", "SYSTEM_ERROR"):
            return True, status, f"Pod/process terminated by storage quota (verdict={status})"
        return False, status, first_output or f"Unexpected verdict={status}"

    if mode == "verdict":
        expected = scenario["expected_verdicts"]
        ok = status in expected
        extra = ""
        if samples:
            t_ms = samples[0].get("executionTimeMs")
            mem = samples[0].get("memoryUsedKib")
            parts = []
            if t_ms is not None:
                parts.append(f"{t_ms}ms")
            if mem is not None:
                parts.append(f"{mem // 1024}MiB")
            if parts:
                extra = f" ({', '.join(parts)})"
        return ok, status, f"Verdict = {status}{extra}"

    return False, status, "Unknown evaluation mode"


def print_banner(assignment_id, username):
    line = "=" * 78
    print(cyan(line))
    print(bold("  GRADER-RS — LIVE KUBERNETES SANDBOX SECURITY VERIFICATION"))
    print(cyan(line))
    print(f"  API Target  : {BASE}")
    print(f"  Account     : {username}  |  Assignment: CS201 / LAB2 (#{assignment_id})")
    netpol = check_kubectl_netpol()
    if netpol:
        print(f"  K8s Policy  : {green('ACTIVE')} — {netpol}")
    else:
        print(f"  K8s Policy  : {dim('(kubectl check skipped or cluster unreachable from shell)')}")
    print(cyan(line))
    print()


def main():
    global USE_COLOR
    parser = argparse.ArgumentParser(description="Live Kubernetes Sandbox Security Demo for Grader-RS")
    parser.add_argument("--user", default="minh.tran", help="Student username (default: minh.tran)")
    parser.add_argument("--password", default="demo1234", help="Password (default: demo1234)")
    parser.add_argument("--assignment-id", type=int, default=None, help="Target assignment ID (default: CS201/LAB2)")
    parser.add_argument("--only", nargs="+", help="Run only specific scenario IDs (see --list)")
    parser.add_argument("--list", action="store_true", help="List available scenarios and exit")
    parser.add_argument("--print-web-probe", action="store_true", help="Print copy-pasteable Python probe for Web UI")
    parser.add_argument("--no-color", action="store_true", help="Disable ANSI colors")
    args = parser.parse_args()

    if args.no_color:
        USE_COLOR = False

    if args.print_web_probe:
        print(WEB_UI_PROBE)
        return

    if args.list:
        print(bold("Available security scenarios:"))
        for sc in SCENARIOS:
            print(f"  {cyan(sc['id']):<20} {sc['title']}  {dim('[' + sc['lang'] + ']')}")
        return

    selected = SCENARIOS
    if args.only:
        wanted = set(args.only)
        selected = [sc for sc in SCENARIOS if sc["id"] in wanted]
        if not selected:
            sys.exit(f"No matching scenarios for {args.only}. Run with --list.")

    token = api("POST", "/auth/login", {"username": args.user, "password": args.password})["accessToken"]
    assignment_id = args.assignment_id or find_lab2_id(token)

    print_banner(assignment_id, args.user)

    results = []
    for idx, sc in enumerate(selected, start=1):
        print(f"{magenta(f'[{idx}/{len(selected)}]')} {bold(sc['title'])}")
        print(f"      Policy  : {dim(sc['policy'])}")

        if "host_check" in sc:
            h, p = sc["host_check"]
            ok_host, msg_host = host_tcp_probe(h, p)
            badge = green(msg_host) if ok_host else yellow(msg_host)
            print(f"      Host A/B: {h}:{p} from THIS machine -> {badge}")

        print(f"      Running : Submitting {sc['lang']} probe to K8s Pod...", end="", flush=True)
        try:
            sub_id, detail, elapsed = submit_and_poll(assignment_id, token, sc["lang"], sc["code"])
            passed, verdict, evidence = evaluate(sc, detail)
            tag = green("BLOCKED / SAFE") if passed else red("CHECK FAILED")
            print(f"\r      Result  : {tag}  {dim(f'(submission #{sub_id}, {elapsed:.1f}s)')}")
            print(f"      Evidence: {evidence}")
            results.append((sc["id"], sc["title"], passed, sub_id, evidence))
        except Exception as e:
            print(f"\r      Result  : {red('ERROR')} — {e}")
            results.append((sc["id"], sc["title"], False, None, str(e)))
        print()

    # Summary table
    passed_count = sum(1 for r in results if r[2])
    line = "=" * 78
    print(cyan(line))
    print(bold(f"  SECURITY AUDIT SUMMARY: {passed_count}/{len(results)} SCENARIOS BLOCKED AS EXPECTED"))
    print(cyan(line))
    for sc_id, title, ok, sub_id, evidence in results:
        status_badge = green("[ SAFE ]") if ok else red("[ FAIL ]")
        short_ev = (evidence[:56] + "...") if len(evidence) > 59 else evidence
        print(f"  {status_badge}  {sc_id:<10} | #{str(sub_id or '-'):<4} | {short_ev}")
    print(cyan(line))

    if passed_count != len(results):
        sys.exit(1)


if __name__ == "__main__":
    main()

#!/usr/bin/env python3
"""
Seed Grader-RS with a clean, demo-aligned dataset through the public HTTP API.

Usage:
    python3 docs/seed/seed_demo.py

Requires the bootstrap admin account (admin / admin123) to exist in the database.
Creates:
    - lecturer : lan.pham / demo1234
    - students : minh.tran, thu.vo, huy.le, an.nguyen, duc.hoang / demo1234 (enrolled in CS201)
    - unenrolled student : bao.dang / demo1234 (for live Lecturer enroll demo)
    - CS201 (Data Structures & Algorithms):
        - LAB1: Sum Two Numbers (CLOSED after seeding starter submissions)
        - LAB2: Echo Input (PUBLISHED, Java + Python, limit=99, 2 public + 3 hidden tests)
        - LAB3: Binary Search Tree (DRAFT)
    - CS101 (Introduction to Programming):
        - HW1: Hello World (PUBLISHED, Java + Python, 2 public + 1 hidden test)
"""

import json
import os
import sys
import time
import urllib.error
import urllib.request
from datetime import datetime, timedelta, timezone

BASE = os.environ.get("GRADER_API", "http://localhost:8080/api")
ADMIN_USER = os.environ.get("ADMIN_USER", "admin")
ADMIN_PASS = os.environ.get("ADMIN_PASS", "admin123")
PASSWORD = "demo1234"
DEBUG = os.environ.get("SEED_DEBUG") == "1"

LECTURER = "lan.pham"
CS201_STUDENTS = ["minh.tran", "thu.vo", "huy.le", "an.nguyen", "duc.hoang"]
CS101_STUDENTS = ["minh.tran", "an.nguyen"]
UNENROLLED_STUDENTS = ["bao.dang"]

# --- LAB1: Sum Two Numbers ---
LAB1_TESTS = [
    {"name": "Sample: Small Integers", "input": "3 5\n", "expectedOutput": "8", "isPublic": True,
     "timeLimitMs": 2000, "memoryLimitKib": 262144},
    {"name": "Sample: Negative Numbers", "input": "-4 10\n", "expectedOutput": "6", "isPublic": True,
     "timeLimitMs": 2000, "memoryLimitKib": 262144},
    {"name": "Hidden: Zero Boundary", "input": "0 0\n", "expectedOutput": "0", "isPublic": False,
     "timeLimitMs": 2000, "memoryLimitKib": 262144},
    {"name": "Hidden: Large Values", "input": "100000 250000\n", "expectedOutput": "350000", "isPublic": False,
     "timeLimitMs": 2000, "memoryLimitKib": 262144},
]

LAB1_GOOD_JAVA = """import java.util.*;

public class Main {
  public static void main(String[] args) {
    Scanner sc = new Scanner(System.in);
    long a = sc.nextLong();
    long b = sc.nextLong();
    System.out.println(a + b);
  }
}
"""

LAB1_GOOD_PY = """import sys
parts = sys.stdin.read().split()
print(int(parts[0]) + int(parts[1]))
"""

LAB1_PARTIAL_JAVA = """import java.util.*;

public class Main {
  public static void main(String[] args) {
    Scanner sc = new Scanner(System.in);
    int a = sc.nextInt();
    int b = sc.nextInt();
    if (a < 0 || a > 1000) {
      System.out.println(0);
    } else {
      System.out.println(a + b);
    }
  }
}
"""

COMPILE_ERR_JAVA = """public class Main {
  public static void main(String[] args) { syntax error here }
}
"""

# --- LAB2: Echo Input (main live demo lab) ---
LAB2_TESTS = [
    {"name": "Sample: Basic Echo", "input": "hello world\n", "expectedOutput": "hello world", "isPublic": True,
     "timeLimitMs": 2000, "memoryLimitKib": 262144},
    {"name": "Sample: Multi-line Echo", "input": "line1\nline2\n", "expectedOutput": "line1\nline2", "isPublic": True,
     "timeLimitMs": 2000, "memoryLimitKib": 262144},
    {"name": "Hidden: Numeric Stream", "input": "10 20 30\n40 50\n", "expectedOutput": "10 20 30\n40 50", "isPublic": False,
     "timeLimitMs": 2000, "memoryLimitKib": 262144},
    {"name": "Hidden: Symbols & Spaces", "input": "Grader-RS :: K8s + RabbitMQ\n", "expectedOutput": "Grader-RS :: K8s + RabbitMQ", "isPublic": False,
     "timeLimitMs": 2000, "memoryLimitKib": 262144},
    {"name": "Hidden: 10 Lines", "input": "\n".join(f"row-{i}" for i in range(1, 11)) + "\n",
     "expectedOutput": "\n".join(f"row-{i}" for i in range(1, 11)), "isPublic": False,
     "timeLimitMs": 2000, "memoryLimitKib": 262144},
]

LAB2_GOOD_JAVA = """import java.io.*;

public class Main {
  public static void main(String[] args) throws Exception {
    BufferedReader br = new BufferedReader(new InputStreamReader(System.in));
    String line;
    while ((line = br.readLine()) != null) {
      System.out.println(line);
    }
  }
}
"""

LAB2_WRONG_JAVA = """public class Main {
  public static void main(String[] args) {
    System.out.println("wrong output");
  }
}
"""

LAB2_RUNTIME_ERR_PY = """raise RuntimeError("boom")
"""

# --- HW1: CS101 Hello World ---
HW1_TESTS = [
    {"name": "Sample: Greeting", "input": "Alice\n", "expectedOutput": "Hello, Alice!", "isPublic": True,
     "timeLimitMs": 2000, "memoryLimitKib": 262144},
    {"name": "Hidden: Second Name", "input": "Bob\n", "expectedOutput": "Hello, Bob!", "isPublic": False,
     "timeLimitMs": 2000, "memoryLimitKib": 262144},
]

# --- HW2: CS101 Quadratic Equation ---
HW2_TESTS = [
    {"name": "Sample: Two Roots", "input": "1 -3 2\n", "expectedOutput": "TWO ROOTS: 1.00 2.00", "isPublic": True,
     "timeLimitMs": 2000, "memoryLimitKib": 262144},
    {"name": "Sample: Double Root", "input": "1 2 1\n", "expectedOutput": "ONE ROOT: -1.00", "isPublic": True,
     "timeLimitMs": 2000, "memoryLimitKib": 262144},
    {"name": "Sample: No Solution", "input": "1 0 1\n", "expectedOutput": "NO SOLUTION", "isPublic": True,
     "timeLimitMs": 2000, "memoryLimitKib": 262144},
    {"name": "Hidden: Linear Equation", "input": "0 2 -6\n", "expectedOutput": "ONE ROOT: 3.00", "isPublic": False,
     "timeLimitMs": 2000, "memoryLimitKib": 262144},
    {"name": "Hidden: Infinite Solutions", "input": "0 0 0\n", "expectedOutput": "INFINITE", "isPublic": False,
     "timeLimitMs": 2000, "memoryLimitKib": 262144},
    {"name": "Hidden: Degenerate No Root", "input": "0 0 5\n", "expectedOutput": "NO SOLUTION", "isPublic": False,
     "timeLimitMs": 2000, "memoryLimitKib": 262144},
    {"name": "Hidden: Negative Leading Coeff", "input": "-1 1 6\n", "expectedOutput": "TWO ROOTS: -2.00 3.00", "isPublic": False,
     "timeLimitMs": 2000, "memoryLimitKib": 262144},
]

# --- LAB4: CS201 Two Sum ---
LAB4_TESTS = [
    {"name": "Sample: Basic", "input": "4 9\n2 7 11 15\n", "expectedOutput": "0 1", "isPublic": True,
     "timeLimitMs": 2000, "memoryLimitKib": 262144},
    {"name": "Sample: Middle Pair", "input": "3 6\n3 2 4\n", "expectedOutput": "1 2", "isPublic": True,
     "timeLimitMs": 2000, "memoryLimitKib": 262144},
    {"name": "Hidden: Not Found", "input": "3 10\n1 2 3\n", "expectedOutput": "-1", "isPublic": False,
     "timeLimitMs": 2000, "memoryLimitKib": 262144},
    {"name": "Hidden: Duplicate Values", "input": "4 6\n3 3 1 5\n", "expectedOutput": "0 1", "isPublic": False,
     "timeLimitMs": 2000, "memoryLimitKib": 262144},
    {"name": "Hidden: Negative & Zero", "input": "5 0\n-3 4 3 90 1\n", "expectedOutput": "0 2", "isPublic": False,
     "timeLimitMs": 2000, "memoryLimitKib": 262144},
]


def call(method, path, body=None, token=None):
    data = None if body is None else json.dumps(body).encode()
    req = urllib.request.Request(BASE + path, data=data, method=method)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.urlopen(req) as res:
            raw = res.read().decode()
            if DEBUG:
                print(f"    {method} {path} -> {res.status}", file=sys.stderr)
            return res.status, (json.loads(raw) if raw else None)
    except urllib.error.HTTPError as err:
        raw = err.read().decode()
        if DEBUG:
            print(f"    {method} {path} -> {err.code} {raw[:160]}", file=sys.stderr)
        try:
            return err.code, (json.loads(raw) if raw else None)
        except json.JSONDecodeError:
            return err.code, raw


def login(username, password=PASSWORD):
    status, res = call("POST", "/auth/login", {"username": username, "password": password})
    if status != 200:
        sys.exit(f"login failed for {username}: {status} {res}")
    return res["accessToken"]


def ensure_user(username, role, admin_token):
    status, users = call("GET", "/users", token=admin_token)
    if status != 200:
        sys.exit(f"cannot list users ({status}): {users}")
    for u in users:
        if u["username"] == username:
            print(f"  = user {username:<12} id={u['id']} ({u['role']})")
            return u["id"]
    status, created = call(
        "POST", "/users", {"username": username, "role": role, "passwordHash": PASSWORD}, admin_token
    )
    if status not in (200, 201):
        sys.exit(f"cannot create user {username}: {status} {created}")
    print(f"  + user {username:<12} id={created['id']} ({created['role']})")
    return created["id"]


def ensure_course(code, name, desc, lecturer_id, token):
    status, courses = call("GET", "/courses", token=token)
    for c in courses or []:
        if c["code"] == code:
            print(f"  = course {code} id={c['id']}")
            return c["id"]
    status, created = call(
        "POST", "/courses",
        {"userId": lecturer_id, "code": code, "courseName": name, "description": desc},
        token,
    )
    if status not in (200, 201):
        sys.exit(f"cannot create course {code}: {status} {created}")
    print(f"  + course {code} id={created['id']} ({name})")
    return created["id"]


def enroll(course_id, username, user_id, token):
    status, _ = call("POST", f"/courses/{course_id}/members", {"userId": user_id}, token)
    if status in (200, 201):
        print(f"    + enrolled {username} in course #{course_id}")
    elif status == 409:
        print(f"    = {username} already enrolled in course #{course_id}")
    else:
        sys.exit(f"cannot enroll {username}: {status}")


def ensure_assignment(course_id, lecturer_id, code, title, status_name, desc, limit, days_open, days_close, langs, token):
    status, items = call("GET", f"/courses/{course_id}/assignments", token=token)
    for a in items or []:
        if a["code"] == code:
            print(f"  = assignment {code} id={a['id']} ({a['assignmentStatus']})")
            return a["id"]
    now = datetime.now(timezone.utc).replace(tzinfo=None)
    body = {
        "userId": lecturer_id,
        "code": code,
        "title": title,
        "assignmentStatus": status_name,
        "description": desc,
        "submissionLimit": limit,
        "openingTime": (now + timedelta(days=days_open)).isoformat(timespec="seconds"),
        "closingTime": (now + timedelta(days=days_close)).isoformat(timespec="seconds"),
        "allowedLanguages": langs,
    }
    status, created = call("POST", f"/courses/{course_id}/assignments", body, token)
    if status not in (200, 201):
        sys.exit(f"cannot create assignment {code}: {status} {created}")
    print(f"  + assignment {code} id={created['id']} ({status_name})")
    return created["id"]


def ensure_tests(assignment_id, tests, token):
    status, existing = call("GET", f"/assignments/{assignment_id}/tests", token=token)
    have = {t.get("name") for t in existing or []}
    added = 0
    for t in tests:
        if t["name"] in have:
            continue
        status, res = call("POST", f"/assignments/{assignment_id}/tests", t, token)
        if status not in (200, 201):
            sys.exit(f"cannot create test {t['name']}: {status} {res}")
        added += 1
    print(f"    + {added} test(s) added to assignment #{assignment_id} (total {len(have) + added})")


def submit_and_wait(assignment_id, student_token, source, lang, label, wait_done=True):
    status, mine = call("GET", f"/assignments/{assignment_id}/submissions", token=student_token)
    if status == 200 and mine:
        print(f"    = {label} already has {len(mine)} submission(s) on assignment #{assignment_id}")
        return
    status, res = call(
        "POST",
        f"/assignments/{assignment_id}/submissions",
        {"sourceCode": source, "programmingLanguage": lang},
        student_token,
    )
    if status not in (200, 201):
        print(f"    ! submission failed for {label}: {status} {res}")
        return
    sub_id = res["submissionId"]
    print(f"    + submitted #{sub_id} by {label} ({lang}) -> {res['status']}", end="", flush=True)
    if not wait_done:
        print()
        return
    for _ in range(30):
        time.sleep(1.0)
        st, detail = call("GET", f"/submissions/{sub_id}", token=student_token)
        if st == 200 and detail["status"] not in ("QUEUED", "RUNNING"):
            print(f" -> {detail['status']} (grade={detail.get('grade')})")
            return
    print(" -> (still running in worker)")


def main():
    print(f"Seeding {BASE} ...")
    admin_token = login(ADMIN_USER, ADMIN_PASS)

    lecturer_id = ensure_user(LECTURER, "LECTURER", admin_token)
    all_students = CS201_STUDENTS + UNENROLLED_STUDENTS
    student_ids = {u: ensure_user(u, "STUDENT", admin_token) for u in all_students}
    lecturer_token = login(LECTURER)

    # Course 1: CS201
    cs201_id = ensure_course(
        "CS201",
        "Data Structures & Algorithms",
        "Lists, trees, complexity, and automated judging in Java & Python.",
        lecturer_id,
        lecturer_token,
    )
    for u in CS201_STUDENTS:
        enroll(cs201_id, u, student_ids[u], lecturer_token)

    # Course 2: CS101
    cs101_id = ensure_course(
        "CS101",
        "Introduction to Programming",
        "Foundations of Java and Python: I/O, control flow, functions, and arrays.",
        lecturer_id,
        lecturer_token,
    )
    for u in CS101_STUDENTS:
        enroll(cs101_id, u, student_ids[u], lecturer_token)

    # CS201 Assignments
    lab1_id = ensure_assignment(
        cs201_id, lecturer_id, "LAB1", "Sum Two Numbers", "PUBLISHED",
        "Read two integers separated by whitespace and print their sum.",
        limit=5, days_open=-7, days_close=7, langs=["JAVA", "PYTHON"], token=lecturer_token,
    )
    ensure_tests(lab1_id, LAB1_TESTS, lecturer_token)

    lab2_id = ensure_assignment(
        cs201_id, lecturer_id, "LAB2", "Echo Input (Java & Python)", "PUBLISHED",
        "Read lines from standard input until EOF and print each line verbatim.\n\nSupports both Java 21 and Python 3.",
        limit=99, days_open=-2, days_close=7, langs=["JAVA", "PYTHON"], token=lecturer_token,
    )
    ensure_tests(lab2_id, LAB2_TESTS, lecturer_token)

    ensure_assignment(
        cs201_id, lecturer_id, "LAB3", "Binary Search Tree", "DRAFT",
        "Implement insert, search, and in-order traversal for a BST. Currently in DRAFT — ready to publish live.",
        limit=5, days_open=1, days_close=14, langs=["JAVA", "PYTHON"], token=lecturer_token,
    )

    lab4_id = ensure_assignment(
        cs201_id, lecturer_id, "LAB4", "Two Sum (Target Pair)", "PUBLISHED",
        (
            "Given an array of N integers a[0..N-1] and a target integer K, find two indices i < j "
            "such that a[i] + a[j] == K. If multiple pairs exist, choose the pair with the smallest j.\n\n"
            "Input:\n"
            "- Line 1: N and K (2 <= N <= 10^5)\n"
            "- Line 2: N integers a[0..N-1]\n\n"
            "Output:\n"
            "- Print `i j` separated by a space, or `-1` if no pair exists."
        ),
        limit=10, days_open=-1, days_close=14, langs=["JAVA", "PYTHON"], token=lecturer_token,
    )
    ensure_tests(lab4_id, LAB4_TESTS, lecturer_token)

    # CS101 Assignments
    hw1_id = ensure_assignment(
        cs101_id, lecturer_id, "HW1", "Greeting Program", "PUBLISHED",
        "Read a single name from standard input and print `Hello, <name>!`.",
        limit=10, days_open=-1, days_close=10, langs=["JAVA", "PYTHON"], token=lecturer_token,
    )
    ensure_tests(hw1_id, HW1_TESTS, lecturer_token)

    hw2_id = ensure_assignment(
        cs101_id, lecturer_id, "HW2", "Quadratic Equation", "PUBLISHED",
        (
            "Solve ax^2 + bx + c = 0 for real coefficients a, b, c.\n\n"
            "Input:\n"
            "- One line containing three real numbers a, b, c separated by spaces.\n\n"
            "Output (round roots to 2 decimal places, avoid -0.00):\n"
            "- `INFINITE` if there are infinitely many solutions\n"
            "- `NO SOLUTION` if there is no real solution\n"
            "- `ONE ROOT: x` if there is a single (or double) root\n"
            "- `TWO ROOTS: x1 x2` with x1 < x2 if there are two distinct roots"
        ),
        limit=10, days_open=-1, days_close=14, langs=["JAVA", "PYTHON"], token=lecturer_token,
    )
    ensure_tests(hw2_id, HW2_TESTS, lecturer_token)

    # Seed starter submissions on LAB1 (ordered sequentially to show earliest-achievement tie-breaker)
    student_tokens = {u: login(u) for u in CS201_STUDENTS}
    print("\nSeeding LAB1 submissions (will close LAB1 afterwards)...")
    submit_and_wait(lab1_id, student_tokens["thu.vo"], LAB1_GOOD_JAVA, "JAVA", "thu.vo (LAB1)")
    submit_and_wait(lab1_id, student_tokens["huy.le"], LAB1_GOOD_PY, "PYTHON", "huy.le (LAB1)")
    submit_and_wait(lab1_id, student_tokens["an.nguyen"], LAB1_PARTIAL_JAVA, "JAVA", "an.nguyen (LAB1)")
    submit_and_wait(lab1_id, student_tokens["minh.tran"], LAB1_PARTIAL_JAVA, "JAVA", "minh.tran (LAB1)")
    submit_and_wait(lab1_id, student_tokens["duc.hoang"], COMPILE_ERR_JAVA, "JAVA", "duc.hoang (LAB1)")

    # Mark LAB1 CLOSED after grading finishes
    call("PATCH", f"/assignments/{lab1_id}", {"assignmentStatus": "CLOSED"}, lecturer_token)
    print(f"  * LAB1 (#{lab1_id}) marked CLOSED")

    # Seed starter submissions on LAB2
    print("\nSeeding LAB2 submissions...")
    submit_and_wait(lab2_id, student_tokens["thu.vo"], LAB2_GOOD_JAVA, "JAVA", "thu.vo (LAB2)")
    submit_and_wait(lab2_id, student_tokens["an.nguyen"], LAB2_WRONG_JAVA, "JAVA", "an.nguyen (LAB2)")
    submit_and_wait(lab2_id, student_tokens["duc.hoang"], LAB2_RUNTIME_ERR_PY, "PYTHON", "duc.hoang (LAB2)")
    submit_and_wait(lab2_id, student_tokens["minh.tran"], LAB2_WRONG_JAVA, "JAVA", "minh.tran (LAB2)")

    print("\n=== Demo Seed Complete ===")
    print(f"  Admin     : {ADMIN_USER} / {ADMIN_PASS}")
    print(f"  Lecturer  : {LECTURER} / {PASSWORD}")
    print(f"  Students  : {', '.join(CS201_STUDENTS)} / {PASSWORD}")
    print(f"  Unenrolled: {', '.join(UNENROLLED_STUDENTS)} / {PASSWORD}")
    print(f"  CS201 id={cs201_id} (LAB1 id={lab1_id} CLOSED, LAB2 id={lab2_id} PUBLISHED, LAB4 id={lab4_id} PUBLISHED)")
    print(f"  CS101 id={cs101_id} (HW1 id={hw1_id} PUBLISHED, HW2 id={hw2_id} PUBLISHED)")


if __name__ == "__main__":
    main()

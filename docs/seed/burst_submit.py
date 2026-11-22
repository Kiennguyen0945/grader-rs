#!/usr/bin/env python3
"""
Fire N simultaneous submissions to demonstrate RabbitMQ (8 worker threads) + K8s parallel pods.

Usage:
    python3 docs/seed/burst_submit.py                 # 10 concurrent Java submissions to LAB2
    python3 docs/seed/burst_submit.py --count 10 --delay-ms 3000
"""

import argparse
import concurrent.futures
import json
import os
import sys
import urllib.request

BASE = os.environ.get("GRADER_API", "http://localhost:8080/api")


def api(method, path, body=None, token=None):
    data = None if body is None else json.dumps(body).encode()
    req = urllib.request.Request(BASE + path, data=data, method=method)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    with urllib.request.urlopen(req) as res:
        return json.loads(res.read().decode())


def find_lab2_id(token):
    courses = api("GET", "/courses", token=token)
    for c in courses:
        if c["code"] == "CS201":
            for a in api("GET", f"/courses/{c['id']}/assignments", token=token):
                if a["code"] == "LAB2":
                    return a["id"]
    sys.exit("Could not find CS201 / LAB2. Run docs/seed/seed_demo.py first.")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--user", default="minh.tran")
    parser.add_argument("--password", default="demo1234")
    parser.add_argument("--assignment-id", type=int, default=None)
    parser.add_argument("--count", type=int, default=10)
    parser.add_argument("--delay-ms", type=int, default=0, help="Optional sleep inside Main to keep K8s pods visible")
    args = parser.parse_args()

    token = api("POST", "/auth/login", {"username": args.user, "password": args.password})["accessToken"]
    assignment_id = args.assignment_id or find_lab2_id(token)

    sleep_line = f"    Thread.sleep({args.delay_ms});\n" if args.delay_ms > 0 else ""
    source = (
        "import java.io.*;\n"
        "public class Main {\n"
        "  public static void main(String[] args) throws Exception {\n"
        f"{sleep_line}"
        "    BufferedReader br = new BufferedReader(new InputStreamReader(System.in));\n"
        "    String line;\n"
        "    while ((line = br.readLine()) != null) System.out.println(line);\n"
        "  }\n"
        "}\n"
    )

    def send_one(idx):
        res = api(
            "POST",
            f"/assignments/{assignment_id}/submissions",
            {"sourceCode": source, "programmingLanguage": "JAVA"},
            token=token,
        )
        return idx, res["submissionId"], res["attemptNumber"], res["status"]

    print(f"Firing {args.count} concurrent submissions to assignment #{assignment_id} as {args.user}...")
    with concurrent.futures.ThreadPoolExecutor(max_workers=args.count) as pool:
        futures = [pool.submit(send_one, i + 1) for i in range(args.count)]
        for f in concurrent.futures.as_completed(futures):
            idx, sub_id, att, st = f.result()
            print(f"  [{idx:02d}] submissionId={sub_id} attempt=#{att} -> {st}")
    print("Done! Watch `kubectl get pods -n grader -w` and RabbitMQ UI (:15672).")


if __name__ == "__main__":
    main()

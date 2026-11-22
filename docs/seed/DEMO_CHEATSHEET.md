# Grader-RS Demo Cheatsheet

## 1. Accounts

| Role | Username | Password |
| :--- | :--- | :--- |
| **Admin** | `admin` | `admin123` |
| **Lecturer** | `lan.pham` | `demo1234` |
| **Student (Primary Demo)** | `minh.tran` | `demo1234` |
| **Classmates** | `thu.vo`, `huy.le`, `an.nguyen`, `duc.hoang` | `demo1234` |
| **Unenrolled Student** | `bao.dang` | `demo1234` |

- **CSV Roster File for Lecturer Enroll Demo:** `docs/seed/demo_roster.csv` (`bao.dang` existing + `linh.doan`, `nam.pham` auto-created).

---

## 2. All 7 Verdict Snippets (for `CS201 / LAB2: Echo Input`)

### `ACCEPTED` (Java)
```java
import java.io.*;
public class Main {
  public static void main(String[] args) throws Exception {
    BufferedReader br = new BufferedReader(new InputStreamReader(System.in));
    String line;
    while ((line = br.readLine()) != null) System.out.println(line);
  }
}
```

### `ACCEPTED` (Python 3)
```python
import sys
for line in sys.stdin:
    print(line, end="")
```

### `WRONG_ANSWER` (Java)
```java
public class Main {
  public static void main(String[] args) {
    System.out.println("wrong answer");
  }
}
```

### `COMPILE_ERROR` (Java)
```java
public class Main {
  public static void main(String[] args) {
    int x = "not an int";
  }
}
```

### `TIME_LIMIT_EXCEEDED` (Java)
```java
public class Main {
  public static void main(String[] args) throws Exception {
    Thread.sleep(20000);
    System.out.println("done");
  }
}
```

### `MEMORY_LIMIT_EXCEEDED` (Java)
```java
public class Main {
  public static void main(String[] args) {
    byte[][] junk = new byte[1024][];
    for (int i = 0; i < junk.length; i++) junk[i] = new byte[1024 * 1024];
  }
}
```

### `RUNTIME_ERROR` (Java)
```java
public class Main {
  public static void main(String[] args) {
    int x = 1 / 0;
    System.out.println(x);
  }
}
```

### `OUTPUT_LIMIT_EXCEEDED` (Java)
```java
public class Main {
  public static void main(String[] args) {
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < 100000; i++) sb.append("AAAAAAAAAA");
    for (int i = 0; i < 20; i++) System.out.println(sb);
  }
}
```

---

## 3. Concurrency Burst (10 Simultaneous Submissions)
```bash
# Terminal 1: watch K8s Jobs & Pods
kubectl get pods -n grader -w

# Terminal 2: fire 10 simultaneous submissions
python3 docs/seed/burst_submit.py --count 10
```

---

## 4. Pod-Kill Fault Tolerance Demo
1. Submit the `TIME_LIMIT_EXCEEDED` or a 10s-sleep Java solution (`Thread.sleep(10000)` + echo).
2. Immediately delete the running pod:
   ```bash
   kubectl delete pod -n grader -l role=student-grader --force --grace-period=0
   ```
3. Watch `grader-worker` catch the failure, retry via Spring AMQP, clean up the old Job/ConfigMap, spawn a fresh replacement Pod, and push the result over WebSocket!

---

## 5. Malicious Code Sandbox Demo

### Outbound Internet Access (Blocked by Calico `deny-all-grader-traffic` NetworkPolicy)
```python
import urllib.request
print(urllib.request.urlopen("https://example.com", timeout=3).read()[:100])
```

### Root Filesystem Write (Blocked by `readOnlyRootFilesystem: true` + non-root UID 1000)
```python
with open("/app/hacked.txt", "w") as f:
    f.write("pwned")
```

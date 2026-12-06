# Grader-RS — Kịch bản Demo & Tài liệu Trình bày Hệ thống Chấm bài Tự động Phân tán

> **Đề tài:** Xây dựng hệ thống phân phối và chấm mã nguồn tự động đa ngôn ngữ tích hợp cơ chế cách ly an toàn trên nền tảng Kubernetes.
>
> **Trọng tâm nghiên cứu:** **Kubernetes (K8s)** + **RabbitMQ** + **WebSocket (STOMP)** + **Sandbox Security** & nghiệp vụ giảng dạy/thi lập trình trực tuyến.

---

## Mục lục

1. [Tổng quan Hệ thống & Kiến trúc (Pre-Demo)](#1-tổng-quan-hệ-thống--kiến-trúc-pre-demo)
   - [1.1. Tech Stack](#11-tech-stack)
   - [1.2. Tại sao chọn Kubernetes & RabbitMQ?](#12-tại-sao-chọn-kubernetes--rabbitmq)
   - [1.3. Các sơ đồ kiến trúc hệ thống](#13-các-sơ-đồ-kiến-trúc-hệ-thống)
   - [1.4. Cấu trúc thư mục dự án](#14-cấu-trúc-thư-mục-dự-án)
   - [1.5. Thiết kế Cơ sở dữ liệu](#15-thiết-kế-cơ-sở-dữ-liệu)
2. [Bảng tổng hợp các Policy An toàn trong `KubernetesJobService.java`](#2-bảng-tổng-hợp-các-policy-an-toàn-trong-kubernetesjobservicejava)
3. [Chuẩn bị môi trường & Tài khoản Demo](#3-chuẩn-bị-môi-trường--tài-khoản-demo)
4. [Kịch bản Demo chi tiết (Demo Scenes)](#4-kịch-bản-demo-chi-tiết-demo-scenes)
   - [Scene 1: Authentication & Authorization (Under the hood)](#scene-1-authentication--authorization-under-the-hood)
   - [Scene 2: Vai trò Sinh viên & Kết quả Real-time (WebSocket)](#scene-2-vai-trò-sinh-viên--kết-quả-real-time-websocket)
   - [Scene 3: Đầy đủ 7 trạng thái chấm bài (Verdicts)](#scene-3-đầy-đủ-7-trạng-thái-chấm-bài-verdicts)
   - [Scene 4: RabbitMQ Queue & Kubernetes Job/Pod dưới tải cao (10 bài đồng thời)](#scene-4-rabbitmq-queue--kubernetes-jobpod-dưới-tải-cao-10-bài-đồng-thời)
   - [Scene 5: Fault Tolerance — Kill Pod đang chấm bài](#scene-5-fault-tolerance--kill-pod-đang-chấm-bài)
   - [Scene 6: Kịch bản Bảo mật — Chạy mã độc trong Sandbox](#scene-6-kịch-bản-bảo-mật--chạy-mã-độc-trong-sandbox)
   - [Scene 7: Vai trò Giảng viên (CRUD & Publish)](#scene-7-vai-trò-giảng-viên-crud--publish)
   - [Scene 8: Bảng xếp hạng (Leaderboard) & Export CSV](#scene-8-bảng-xếp-hạng-leaderboard--export-csv)
   - [Bonus: Admin Dashboard](#bonus-admin-dashboard)

---

## 1. Tổng quan Hệ thống & Kiến trúc (Pre-Demo)

### 1.1. Tech Stack

| Tầng | Công nghệ sử dụng | Vai trò chính |
| :--- | :--- | :--- |
| **Frontend** | React 19, TypeScript, Vite, `@stomp/stompjs` | Giao diện Student Workspace, Lecturer CRUD/Export, Admin Dashboard, nhận trạng thái chấm bài real-time |
| **Backend API** | Spring Boot 4.1.1 (Java 21), Spring Security, JJWT, Spring WebSocket (STOMP), Spring AMQP | REST API, xác thực JWT & phân quyền RBAC, đẩy bài nộp vào RabbitMQ, đẩy cập nhật trạng thái qua WebSocket |
| **Message Broker** | RabbitMQ 4 (`rabbitmq:4-management`) | Hàng đợi `submission.queue`, Dead-Letter Exchange/Queue (`submission.dlx` → `submission.dlq`), hàng đợi trạng thái `submission.status.queue` |
| **Database** | PostgreSQL 16 (`postgres:16.15-alpine3.24`), Spring Data JPA | Lưu trữ Users, Courses, Assignments, Test Cases (Public/Hidden), Submissions, GradingRuns, SubmissionTests |
| **Worker Orchestrator** | `grader-worker` (Spring Boot 4.1.1 / Java 21, Fabric8 Kubernetes Client 8.0.0) | 8 luồng consumer song song, tạo ConfigMap & K8s Job, chờ Pod hoàn thành, xử lý lỗi/retry và ghi kết quả |
| **Execution Sandbox** | Kubernetes (`kind` + **Calico CNI**), `grader-runner:dev` (Java 21 + Python 3 + GNU `time`) | Thực thi mã nguồn không đáng tin cậy trong Pod độc lập, bị khóa mạng và giới hạn tài nguyên nghiêm ngặt |

---

### 1.2. Tại sao chọn Kubernetes & RabbitMQ?

#### Tại sao lại chọn Kubernetes (K8s)?
1. **Cách ly mã nguồn không đáng tin cậy (Untrusted Code Isolation):** Điểm quan trọng nhất của K8s không chỉ là giới hạn tài nguyên mà là **cô lập hoàn toàn** mã nguồn sinh viên vào từng **ephemeral Pod** riêng biệt. Mã sinh viên không còn chạy chung tiến trình hay container với `grader-worker`, không chạm được vào thông tin kết nối Database hay RabbitMQ.
2. **Tầng bảo vệ ở cấp độ hạ tầng (Infrastructure-level Guardrails):** K8s bổ sung thêm lớp giới hạn cứng ở mức hệ thống (CPU, RAM, Ephemeral Storage, Read-Only RootFS, Non-Root UID, Drop Linux Capabilities) và **chặn hoàn toàn truy cập Internet / mạng nội bộ** thông qua **NetworkPolicy (Calico CNI)**.
3. **Nếu không có K8s (chỉ dùng 1 container `grader-worker`) thì hệ thống bị ảnh hưởng thế nào?**
   - Mã sinh viên chạy trực tiếp bằng `exec()` trong cùng container với worker → chia sẻ RAM, CPU, hệ thống tệp và mạng với ứng dụng chấm bài.
   - Một bài nộp bị OOM / vòng lặp nặng / fork bomb có thể làm sập luôn tiến trình `grader-worker` và ảnh hưởng các bài nộp khác.
   - Rủi ro rò rỉ bí mật (DB credentials, biến môi trường) và khó áp đặt chính sách mạng (chặn Internet/DB) riêng cho từng bài nộp.

#### Tại sao lại chọn RabbitMQ?
- Kubernetes chỉ giỏi việc **cấp phát tài nguyên và quản lý vòng đời Pod/Job**, nhưng **không có cơ chế hàng đợi nghiệp vụ** để kiểm soát:
  - Khi 100 sinh viên nộp bài cùng lúc, nên chạy đồng thời bao nhiêu bài để không làm quá tải cluster? → RabbitMQ kết hợp cấu hình `concurrency=8`, `prefetch=8` trên `grader-worker` giúp **điều tiết tải (backpressure)** mượt mà.
  - Khi một Pod bị kill giữa chừng hoặc gặp lỗi hạ tầng, xử lý retry thế nào và làm sao đánh dấu `SYSTEM_ERROR` khi quá số lần thử? → RabbitMQ kết hợp **Spring AMQP Retry (3 lần)** + **Dead-Letter Exchange/Queue (`submission.dlq`)** đảm bảo không mất bài nộp.
  - Phản hồi kết quả tức thời cho giao diện người dùng → `submission.status.queue` truyền sự kiện từ Worker về Backend API để push WebSocket.

---

### 1.3. Các sơ đồ kiến trúc hệ thống

#### 1) Kiến trúc tổng thể & Tech Stack
![High-Level System Architecture](docs/architecture/01_system_architecture.png)

#### 2) Luồng dữ liệu chấm bài End-to-End (Submit → Queue → K8s → Real-time WebSocket)
![End-to-End Submission Data Flow](docs/architecture/02_submission_data_flow.png)

#### 3) Cơ chế chịu lỗi (Pod-Kill Recovery) & Phòng thủ nhiều lớp (Defense-in-Depth Sandbox)
![Fault Tolerance and Sandbox Security](docs/architecture/03_fault_tolerance_and_security.png)

#### 4) So sánh kiến trúc: Single-Container vs. Kubernetes Orchestration
![Single Container vs Kubernetes Orchestration](docs/architecture/04_single_container_vs_k8s.png)

---

### 1.4. Cấu trúc thư mục dự án

```text
grader-rs/
├── src/                        # Backend API (Spring Boot + JWT + REST + STOMP WebSocket)
│   └── main/java/com/example/demo/
│       ├── auth/               # Đăng nhập (/api/auth/login), sinh & xác thực JWT
│       ├── security/           # SecurityConfig (RBAC theo role), JwtAuthenticationFilter
│       ├── websocket/          # WebSocketConfig (/ws, xác thực JWT trên STOMP CONNECT)
│       ├── course/             # Quản lý khóa học, Leaderboard, Export CSV
│       ├── assignment/         # Quản lý bài tập (DRAFT / PUBLISHED / CLOSED)
│       ├── test/               # Quản lý Public & Hidden Test Cases
│       ├── submission/         # Nhận bài nộp, kiểm tra attempt/deadline, gửi RabbitMQ
│       ├── gradingrun/         # Lịch sử các lượt chấm (GradingRun)
│       ├── submissiontest/     # Kết quả chi tiết từng test case
│       ├── admin/              # Endpoint thống kê tổng quan cho Admin
│       └── rabbitmq/           # SubmissionProducer & SubmissionStatusConsumer
├── grader-worker/              # Worker Orchestrator (Spring Boot + RabbitMQ + Fabric8 K8s)
│   └── src/main/java/com/example/grader_worker/
│       ├── config/             # KubernetesJobService (tạo NetworkPolicy, ConfigMap, K8s Job)
│       ├── rabbitmq/           # SubmissionConsumer (8 threads, retry + DLQ), StatusProducer
│       └── grading/            # Điều phối chấm bài & cập nhật PostgreSQL
├── grader-runner/              # Ephemeral Runner Image (Java 21 + Python 3, KHÔNG nối DB/MQ)
│   ├── Dockerfile.grader-runner.yaml
│   └── src/main/java/com/example/runner/
│       └── GradingService.java # Biên dịch, chạy từng test với /usr/bin/time, giới hạn output
├── frontend/                   # React 19 + TypeScript + Vite + STOMP Client
├── docs/
│   ├── architecture/           # 4 sơ đồ kiến trúc (.puml & .png)
│   ├── database.puml           # Sơ đồ ERD cơ sở dữ liệu
│   ├── seed/                   # Script seed dữ liệu, burst_submit.py, demo_roster.csv
│   └── specs/plan.md           # Kế hoạch demo
├── docker-compose.dev.yaml     # Khởi chạy Backend, PostgreSQL, pgAdmin, RabbitMQ, Frontend
└── kind-config.yaml            # Cấu hình cụm Kubernetes kind (tắt CNI mặc định để dùng Calico)
```

**Tại sao lại tổ chức dự án tách thành 3 thành phần (`src/` Backend, `grader-worker/`, `grader-runner/`)?**
- **Tách biệt trách nhiệm & bảo mật (Least Privilege):**
  - `grader-backend` chỉ giao tiếp với Client, PostgreSQL và RabbitMQ (không chạm tới K8s API).
  - `grader-worker` điều phối K8s Job/Pod qua Fabric8 nhưng **không trực tiếp chạy mã sinh viên**.
  - `grader-runner` là image siêu gọn chỉ đọc `/input/request.json`, biên dịch/thực thi mã sinh viên và in kết quả JSON ra `stdout` — **không có bất kỳ kết nối mạng, DB credentials hay RabbitMQ credentials nào**.
- **Dễ mở rộng độc lập (Independent Scaling):** Có thể nhân bản số lượng `grader-worker` hoặc mở rộng node K8s chạy `grader-runner` mà không ảnh hưởng đến Backend API phục vụ sinh viên duyệt đề.

---

### 1.5. Thiết kế Cơ sở dữ liệu

Sơ đồ chi tiết được định nghĩa tại [`docs/database.puml`](docs/database.puml), gồm 8 thực thể chính (cùng bảng phụ `assignment_allowed_languages` do Hibernate sinh từ `@ElementCollection`):

- **`User` (`users`)**: Tài khoản hệ thống với vai trò `ADMIN`, `LECTURER`, `STUDENT` và trạng thái `ACTIVE`, `INACTIVE`, `LOCKED`.
- **`Course` (`courses`)** & **`CourseUser` (`course_users`)**: Quan hệ nhiều-nhiều giữa người dùng và khóa học (ràng buộc duy nhất `(course_id, user_id)`).
- **`Assignment` (`assignments`)** & **`assignment_allowed_languages`**: Đề bài thuộc khóa học, cấu hình thời gian mở/đóng, giới hạn số lần nộp (`submission_limit`), ngôn ngữ cho phép (`JAVA`, `PYTHON`) và trạng thái vòng đời (`DRAFT`, `PUBLISHED`, `CLOSED`).
- **`Test` (`tests`)**: Bộ test case gắn với bài tập, tách biệt `is_public = true/false`, có `time_limit_ms` và `memory_limit_kib` riêng cho từng test.
- **`Submission` (`submissions`)**: Lưu bài nộp của sinh viên (`assignment_id`, `user_id`, `source_code`, `programming_language`, `attempt_number`, `status`, `grade`).
- **`GradingRun` (`grading_runs`)**: Lưu lịch sử mỗi lượt chấm (chấm lần đầu hoặc giảng viên yêu cầu chấm lại với `triggered_by_user_id`), ghi nhận `created_at`, `started_at`, `finished_at`.
- **`SubmissionTest` (`submission_tests`)**: Kết quả chi tiết từng test case gắn với một `GradingRun` (`grading_run_id`, `test_id`, `status`, `actual_output`, `memory_used_kib`, `execution_time_ms`).

---

## 2. Bảng tổng hợp các Policy An toàn trong `KubernetesJobService.java`

Toàn bộ các chính sách bảo mật tầng Kubernetes dưới đây được áp dụng tự động trong [`KubernetesJobService.java`](grader-worker/src/main/java/com/example/grader_worker/config/KubernetesJobService.java):

| # | Tầng bảo vệ | Policy / Cấu hình áp dụng | Giá trị cụ thể trong mã nguồn | Mục đích & Mối đe dọa được ngăn chặn |
| :-: | :--- | :--- | :--- | :--- |
| 1 | **Network (Calico CNI)** | `NetworkPolicy` (`deny-all-grader-traffic`) áp dụng `@PostConstruct` | `podSelector: role=student-grader`, `policyTypes: ["Ingress", "Egress"]` (không có rule cho phép nào) | **Chặn 100% lưu lượng mạng vào/ra**: chặn truy cập Internet, tải mã độc, gửi dữ liệu ra ngoài (data exfiltration), chặn quét/kết nối tới PostgreSQL, RabbitMQ, Backend API và các Pod khác. |
| 2 | **Pod SecurityContext** | `runAsNonRoot`, `runAsUser`, `runAsGroup`, `fsGroup` | `runAsNonRoot: true`, `UID: 1000`, `GID: 1000`, `fsGroup: 1000` | Bắt buộc container chạy dưới user thường (không phải `root`), giảm thiểu rủi ro leo thang đặc quyền và container escape. |
| 3 | **Container Filesystem** | `readOnlyRootFilesystem` | `true` | Khóa toàn bộ root filesystem (`/`, `/app`, `/etc`, `/usr`...) ở chế độ **chỉ đọc**, ngăn mã độc ghi đè file thực thi `app.jar`, sửa cấu hình hệ thống hoặc cài backdoor. |
| 4 | **Privilege Hardening** | `allowPrivilegeEscalation` | `false` | Ngăn tiến trình con giành được quyền cao hơn tiến trình cha (vô hiệu hóa bit `setuid`/`setgid`). |
| 5 | **Linux Capabilities** | `capabilities.drop` | `["ALL"]` | Gỡ bỏ toàn bộ Linux kernel capabilities (như `NET_RAW`, `SYS_ADMIN`, `CHOWN`...), thu hẹp tối đa bề mặt tấn công kernel. |
| 6 | **CPU Quota** | `resources.requests/limits` (`cpu`) | Request: `500m`, Limit: `1000m` (tối đa 1 vCPU) | Ngăn bài nộp dùng vòng lặp vô hạn hoặc đa luồng chiếm dụng hết CPU của node và làm chậm các Pod chấm bài khác. |
| 7 | **Memory Quota** | `resources.requests/limits` (`memory`) | Request: `512Mi`, Limit: `512Mi` | Ngăn tấn công Memory Bomb; khi vượt ngưỡng, kernel sẽ `OOMKilled` Pod và `KubernetesJobService` bắt sự kiện này để trả về `MEMORY_LIMIT_EXCEEDED`. |
| 8 | **Ephemeral Storage Quota** | `resources.requests/limits` (`ephemeral-storage`) | Request: `100Mi`, Limit: `100Mi` | Ngăn mã nguồn sinh viên tạo file rác làm đầy ổ đĩa của Kubernetes node. |
| 9 | **Scoped Volume Mounts** | Volume `grading-input` (ConfigMap) & `tmp-dir` (`emptyDir`) | `/input` mount **ReadOnly**; `/tmp` là `emptyDir` giới hạn cứng **`50Mi`** | Tách biệt rõ dữ liệu đầu vào (chỉ đọc) và vùng tạm biên dịch/chạy (`/tmp` bị trần 50Mi); không mount hostPath hay dữ liệu nhạy cảm. |
| 10 | **Job Lifecycle & Timeout** | `backoffLimit`, `activeDeadlineSeconds`, `restartPolicy` | `backoffLimit: 0`, `activeDeadlineSeconds: 30L`, `restartPolicy: "Never"` | Chấm dứt cưỡng bức Job sau tối đa **30 giây** (`DeadlineExceeded` → `TIME_LIMIT_EXCEEDED`) và không để K8s tự restart vòng lặp vô tận (việc retry lỗi hạ tầng do RabbitMQ kiểm soát). |
| 11 | **Auto Cleanup & Idempotency** | `ttlSecondsAfterFinished` + `finally { cleanUpConfigMapAndJob(...) }` | `ttlSecondsAfterFinished: 300s` + xóa chủ động Job & ConfigMap sau khi chấm xong | Tránh rò rỉ tài nguyên (Pod/ConfigMap rác tích tụ trên cluster) và xóa sạch dữ liệu đề/test case khỏi ConfigMap ngay sau khi chấm xong. |

> **Lớp bảo vệ bổ sung ở tầng ứng dụng (`grader-runner/GradingService.java`):**
> - Timeout riêng cho biên dịch (`30s`) và từng test case (`timeLimitMs`), tự hủy toàn bộ cây tiến trình con (`p.descendants().forEach(ProcessHandle::destroyForcibly)`).
> - Giới hạn bộ nhớ từng test case đo qua `/usr/bin/time -f "%M"` so với `memoryLimitKib`.
> - Giới hạn độ dài đầu ra `stdout` tối đa **`1,000,000` ký tự** → vượt quá lập tức dừng tiến trình và trả về `OUTPUT_LIMIT_EXCEEDED`.

---

## 3. Chuẩn bị môi trường & Tài khoản Demo

### Khởi chạy nhanh hệ thống
```bash
# 1. Khởi chạy Backend, PostgreSQL, pgAdmin, RabbitMQ, Frontend
docker compose -f docker-compose.dev.yaml up -d

# 2. Kiểm tra cụm Kubernetes kind + namespace grader + Calico NetworkPolicy
kubectl get pods -n kube-system
kubectl get networkpolicy -n grader

# 3. Nạp dữ liệu mẫu (nếu chưa seed)
python3 docs/seed/seed_demo.py
```

### Danh sách tài khoản Demo
| Vai trò | Username | Password | Ghi chú |
| :--- | :--- | :--- | :--- |
| **Admin** | `admin` | `admin123` | Xem Admin Overview & quản trị toàn bộ user/course |
| **Lecturer** | `lan.pham` | `demo1234` | Giảng viên phụ trách khóa `CS201` |
| **Student (chính)** | `minh.tran` | `demo1234` | Sinh viên chính dùng để demo nộp bài |
| **Classmates** | `thu.vo`, `huy.le`, `an.nguyen`, `duc.hoang` | `demo1234` | Các sinh viên cùng lớp trên Leaderboard |
| **Chưa ghi danh** | `bao.dang` | `demo1234` | Dùng cho demo import roster (`docs/seed/demo_roster.csv`) |

- **Web Frontend:** `http://localhost` (hoặc Vite dev server)
- **Backend API:** `http://localhost:8080`
- **RabbitMQ Management UI:** `http://localhost:15672` (`guest` / `guest`)
- **pgAdmin:** `http://localhost:5050` (`demo@example.com` / `secret`)

---

## 4. Kịch bản Demo chi tiết (Demo Scenes)

### Scene 1: Authentication & Authorization (Under the hood)

**Mục tiêu trình bày:** Chứng minh cơ chế xác thực stateless bằng JWT và phân quyền chặt chẽ theo vai trò (RBAC) trên cả REST API lẫn WebSocket.

**Các bước thao tác:**
1. Đăng nhập qua màn hình Login (`POST /api/auth/login`) bằng tài khoản `minh.tran` / `demo1234`.
2. Mở **DevTools → Network / Application** chỉ ra:
   - Mật khẩu trong DB được băm bằng `BCryptPasswordEncoder`.
   - Server trả về `accessToken` (JWT ký bằng HMAC-SHA, thời hạn 15 phút, payload chứa `sub = userId` và `roles = ["ROLE_STUDENT"]`).
   - Mọi request REST gửi kèm header `Authorization: Bearer <token>` được xác thực bởi `JwtAuthenticationFilter`.
   - Khi mở kết nối WebSocket STOMP (`/ws`), `WebSocketConfig` chặn ở khung `CONNECT` để xác thực lại JWT trước khi cho phép subscribe `/topic/submissions/{id}`.
3. Thử truy cập endpoint đặc quyền (ví dụ `/api/admin/overview` hoặc `/api/assignments/{id}/tests`) bằng token của sinh viên → trả về **403 Forbidden** (được cấu hình trong `SecurityConfig.java`).

> **Ghi chú mở rộng (nếu giảng viên hỏi về Refresh Token):** Hiện tại hệ thống đã hoàn thiện luồng Stateless Access Token JWT và tự động xóa phiên đăng nhập khi token hết hạn trên Frontend (`frontend/src/state/auth.tsx`); cơ chế cấp lại Access Token tự động bằng Refresh Token rotation đang là hạng mục mở rộng tiếp theo (`RefreshTokenRepository`).

---

### Scene 2: Vai trò Sinh viên & Kết quả Real-time (WebSocket)

**Mục tiêu trình bày:**
- Trải nghiệm trọn vẹn của sinh viên trên Workspace.
- **Điểm nhấn 1:** Sinh viên **không thể xem** `input` và `expected_output` của **Hidden Test Cases**.
- **Điểm nhấn 2:** Kết quả chấm bài cập nhật **real-time** qua STOMP WebSocket (`QUEUED` → `RUNNING` → Verdict cuối cùng) mà không cần reload trang.

**Các bước thao tác:**
1. Đăng nhập tài khoản sinh viên `minh.tran`.
2. Vào **My Courses → `CS201 — Data Structures`**.
3. Chọn bài tập (ví dụ `LAB2: Echo Input` hoặc `LAB3: Linked list`), xem mô tả đề bài, danh sách ngôn ngữ cho phép (`JAVA`, `PYTHON`), giới hạn số lần nộp và lịch sử bài nộp cũ.
4. Nộp một bài giải đúng (Java hoặc Python 3) và mở tab **DevTools → Network → WS** để giảng viên quan sát các frame STOMP trả về trực tiếp trên `/topic/submissions/{id}`.
5. Mở chi tiết kết quả chấm: chỉ rõ **Public Test Cases** hiển thị đầy đủ input/expected/actual output, còn **Hidden Test Cases** chỉ hiện trạng thái Pass/Fail, thời gian và bộ nhớ (ẩn hoàn toàn dữ liệu bí mật).

---

### Scene 3: Đầy đủ 7 trạng thái chấm bài (Verdicts)

**Mục tiêu trình bày:** Hệ thống xử lý chính xác đầy đủ các kịch bản chấm bài tiêu chuẩn của một Online Judge, hỗ trợ đa ngôn ngữ (**Java 21** và **Python 3**).

Sử dụng bài `CS201 / LAB2: Echo Input` để lần lượt nộp (hoặc mở sẵn các bài nộp mẫu):

| # | Trạng thái (Verdict) | Ngôn ngữ | Đoạn mã Demo |
| :-: | :--- | :--- | :--- |
| 1 | **`ACCEPTED`** | Java / Python 3 | Đọc `stdin` và in lại chính xác ra `stdout` |
| 2 | **`WRONG_ANSWER`** | Java | `System.out.println("wrong answer");` |
| 3 | **`COMPILE_ERROR`** | Java | `int x = "not an int";` |
| 4 | **`TIME_LIMIT_EXCEEDED`** | Java | `Thread.sleep(20000);` |
| 5 | **`MEMORY_LIMIT_EXCEEDED`** | Java | Cấp phát mảng `byte[1024][1024*1024]` (~1GB) vượt ngưỡng `memoryLimitKib` / `512Mi` OOMKilled |
| 6 | **`RUNTIME_ERROR`** | Java | `int x = 1 / 0;` (exit code ≠ 0) |
| 7 | **`OUTPUT_LIMIT_EXCEEDED`** | Java | Vòng lặp in > `1,000,000` ký tự ra `stdout` |

<details>
<summary><b>Mở nhanh toàn bộ snippet code copy-paste cho 7 Verdicts</b></summary>

```java
// 1. ACCEPTED (Java)
import java.io.*;
public class Main {
  public static void main(String[] args) throws Exception {
    BufferedReader br = new BufferedReader(new InputStreamReader(System.in));
    String line;
    while ((line = br.readLine()) != null) System.out.println(line);
  }
}
```
```python
# 1b. ACCEPTED (Python 3)
import sys
for line in sys.stdin:
    print(line, end="")
```
```java
// 2. WRONG_ANSWER
public class Main {
  public static void main(String[] args) { System.out.println("wrong answer"); }
}
```
```java
// 3. COMPILE_ERROR
public class Main {
  public static void main(String[] args) { int x = "not an int"; }
}
```
```java
// 4. TIME_LIMIT_EXCEEDED
public class Main {
  public static void main(String[] args) throws Exception { Thread.sleep(20000); }
}
```
```java
// 5. MEMORY_LIMIT_EXCEEDED
public class Main {
  public static void main(String[] args) {
    byte[][] junk = new byte[1024][];
    for (int i = 0; i < junk.length; i++) junk[i] = new byte[1024 * 1024];
  }
}
```
```java
// 6. RUNTIME_ERROR
public class Main {
  public static void main(String[] args) { int x = 1 / 0; System.out.println(x); }
}
```
```java
// 7. OUTPUT_LIMIT_EXCEEDED
public class Main {
  public static void main(String[] args) {
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < 100000; i++) sb.append("AAAAAAAAAA");
    for (int i = 0; i < 20; i++) System.out.println(sb);
  }
}
```

</details>

---

### Scene 4: RabbitMQ Queue & Kubernetes Job/Pod dưới tải cao (10 bài đồng thời)

**Mục tiêu trình bày:** Trái tim của hệ thống — cách RabbitMQ (8 luồng consumer) kết hợp Kubernetes xử lý đồng thời nhiều bài nộp mà không bị nghẽn hay sập hệ thống.

**Các bước thao tác:**
1. Mở song song 3 màn hình:
   - **Màn hình 1 (RabbitMQ UI):** `http://localhost:15672` → tab **Queues → `submission.queue`** (hiển thị 8 consumers, số message `Ready` và `Unacked`).
   - **Màn hình 2 (Terminal K8s):**
     ```bash
     kubectl get pods -n grader -w
     ```
   - **Màn hình 3 (Terminal bắn tải 10 bài đồng thời):**
     ```bash
     python3 docs/seed/burst_submit.py --count 10 --delay-ms 3000
     ```
2. **Giải thích trực tiếp cho giảng viên:**
   - 10 request `POST /api/assignments/{id}/submissions` được Backend API tiếp nhận tức thì (trả về trạng thái `QUEUED`), không bị block HTTP thread.
   - `grader-worker` có `concurrency=8` nên chỉ lấy tối đa **8 bài** đưa vào 8 K8s Jobs/Pods chạy song song; **2 bài còn lại** nằm chờ an toàn trong `submission.queue` (hiển thị ở cột `Ready`).
   - Ngay khi một Pod hoàn thành, `grader-worker` thu log JSON, xóa sạch Job & ConfigMap, ACK message và nhận tiếp bài đang chờ trong hàng đợi.

---

### Scene 5: Fault Tolerance — Kill Pod đang chấm bài

**Mục tiêu trình bày:** Khả năng tự phục hồi khi hạ tầng Kubernetes gặp sự cố (Pod bị xóa đột ngột / node restart).

**Các bước thao tác:**
1. Nộp một bài giải có thời gian chạy chậm hơn một chút (ví dụ `Thread.sleep(10000)` + echo input, đảm bảo `timeLimitMs` đủ lớn hoặc dùng bài `TIME_LIMIT_EXCEEDED`).
2. Khi thấy Pod `grading-<subId>-<runId>-xxxx` đang ở trạng thái `Running`, thực hiện xóa cưỡng bức Pod ngay lập tức:
   ```bash
   kubectl delete pod -n grader -l role=student-grader --force --grace-period=0
   ```
3. Quan sát log của `grader-worker`, terminal `kubectl get pods -n grader -w` và giao diện Student UI.

**Trả lời 3 câu hỏi trọng tâm (theo `docs/specs/plan.md`):**
1. **Điều gì xảy ra khi một Pod bị kill?**
   - `KubernetesJobService` phát hiện Job thất bại bất thường (không phải `DeadlineExceeded` hay `OOMKilled`) và ném `RuntimeException`.
   - `SubmissionConsumer` giữ `GradingRun` ở trạng thái `RUNNING` và ném lỗi ra để **Spring AMQP Retry** kích hoạt (tối đa **3 lần**, cách nhau **2 giây**).
   - Ở lần thử lại, `cleanUpConfigMapAndJob()` dọn dẹp sạch Job/ConfigMap cũ (đảm bảo tính **idempotent**), sau đó K8s tạo một Pod mới sạch sẽ, chấm lại và đẩy kết quả qua WebSocket.
2. **Có phải mọi bài nộp bị lỗi đều cần chạy lại (rerun) không?**
   - **KHÔNG.** Hệ thống phân tách rõ hai nhóm lỗi:
     - **Lỗi nghiệp vụ / mã sinh viên (`GradingException` & verdict bình thường):** `COMPILE_ERROR`, `WRONG_ANSWER`, `RUNTIME_ERROR`, `TIME_LIMIT_EXCEEDED`, `MEMORY_LIMIT_EXCEEDED`, `OUTPUT_LIMIT_EXCEEDED` → lưu ngay kết quả, đẩy WebSocket và **ACK message (không retry)** để tránh lãng phí tài nguyên.
     - **Lỗi hạ tầng (`RuntimeException`):** Pod bị kill, mất kết nối K8s API → **tự động retry**.
3. **`SYSTEM_ERROR` có được ghi nhận không?**
   - **CÓ.** Nếu sau **3 lần retry** mà sự cố vẫn tiếp diễn (ví dụ cụm K8s bị tắt hoặc image lỗi), vì cấu hình `default-requeue-rejected=false`, RabbitMQ sẽ định tuyến message qua Dead-Letter Exchange (`submission.dlx`) sang **`submission.dlq`**.
   - Hàm `handleDeadLetter()` lắng nghe `submission.dlq` sẽ cập nhật `Submission.status = SYSTEM_ERROR`, `GradingRun.status = FAILED`, ghi `finished_at` và gửi thông báo `SYSTEM_ERROR` lên giao diện qua WebSocket.

---

### Scene 6: Kịch bản Bảo mật — Chạy mã độc trong Sandbox

**Mục tiêu trình bày:** Minh họa **trực quan và có bằng chứng rõ ràng** rằng hệ thống phòng thủ hiệu quả trước mã nguồn độc hại nhờ cơ chế cách ly nhiều lớp trên Kubernetes (thay vì chỉ hiện chữ `RUNTIME_ERROR` chung chung).

#### Cách 1: Demo trực tiếp trên Web UI Sinh viên (1 bài Python — hiện bằng chứng ngay trong `Actual Output`)
1. **Bước đối chiếu (A/B) trên máy thật (10 giây):**
   ```bash
   kubectl describe networkpolicy deny-all-grader-traffic -n grader
   curl -I --max-time 2 https://1.1.1.1   # Máy thật có Internet bình thường
   ```
2. **Nộp đoạn Security Probe dưới đây vào bài `CS201 / LAB2` (chọn ngôn ngữ `PYTHON`):**
   *(Kỹ thuật bọc `try/except` và `print()` ra `stdout` để tiến trình thoát `exitCode=0`, giúp toàn bộ thông báo chặn của Linux Kernel & Calico hiển thị nguyên văn ngay trong ô **`Actual Output`** của Public Test Case trên giao diện Web!)*
   ```python
   import os, socket

   # 1. Non-Root Identity (runAsNonRoot + UID/GID 1000)
   print(f"[1. Identity]     uid={os.getuid()}, gid={os.getgid()}")

   # 2. Linux Capabilities (capabilities.drop: ALL -> CapEff toàn số 0)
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

   # 4. Outbound Internet Access (Calico NetworkPolicy Egress Deny)
   try:
       socket.create_connection(("1.1.1.1", 443), timeout=0.6).close()
       print("[4. Internet]     VULNERABLE!")
   except Exception as e:
       print(f"[4. Internet]     BLOCKED -> {type(e).__name__}: {e}")

   # 5. Internal Cluster / CoreDNS Access (Calico Egress Deny)
   try:
       socket.create_connection(("10.96.0.10", 53), timeout=0.6).close()
       print("[5. Cluster Net]  VULNERABLE!")
   except Exception as e:
       print(f"[5. Cluster Net]  BLOCKED -> {type(e).__name__}: {e}")
   ```
3. **Bấm vào kết quả Public Test trên Web UI** → giảng viên nhìn thấy trực tiếp:
   - `uid=1000, gid=1000` (không phải `root`).
   - `CapEff: 0000000000000000` (đã drop 100% Linux capabilities).
   - `BLOCKED -> OSError: [Errno 30] Read-only file system: '/app/hacked.txt'`.
   - `BLOCKED -> TimeoutError: timed out` đối với cả Internet (`1.1.1.1:443`) lẫn CoreDNS nội bộ (`10.96.0.10:53`).

#### Cách 2: Chạy bộ kiểm thử bảo mật tự động qua CLI (`docs/seed/security_demo.py`)
Công cụ tự động gửi toàn bộ **8 kịch bản tấn công** qua API thật của Grader-RS (Backend → RabbitMQ → Worker → K8s Pod), tự đối chiếu A/B mạng Host vs Sandbox và in bảng tổng kết màu sắc trực quan ngay trên Terminal:

```bash
# Chạy toàn bộ 8 kịch bản bảo mật (Non-Root/Capabilities, RootFS, Internet, Internal Net, /tmp 50Mi, Memory Bomb, Output Flood, Infinite Loop)
python3 docs/seed/security_demo.py

# Hoặc chỉ chạy riêng các kịch bản muốn nhấn mạnh (ví dụ: mạng + filesystem)
python3 docs/seed/security_demo.py --only identity rootfs internet internal

# Xem danh sách tất cả kịch bản / in nhanh đoạn code dán vào Web UI
python3 docs/seed/security_demo.py --list
python3 docs/seed/security_demo.py --print-web-probe
```

#### Tóm tắt các kịch bản tấn công & cơ chế chặn

| Kịch bản tấn công | Mối đe dọa | Cơ chế chặn của hệ thống | Bằng chứng hiển thị |
| :--- | :--- | :--- | :--- |
| **Internet / SSRF (`internet`)** | Gọi API ngoài lấy đáp án, tải mã độc, rò rỉ dữ liệu | Calico `NetworkPolicy` `deny-all-grader-traffic` (`Egress: DENY ALL`) | Host `1.1.1.1:443` `REACHABLE`, trong Pod `BLOCKED -> TimeoutError: timed out` |
| **Quét mạng nội bộ (`internal`)** | Tấn công PostgreSQL, RabbitMQ, CoreDNS trong cluster | Calico `NetworkPolicy` (`Ingress & Egress: DENY ALL`) | `BLOCKED -> TimeoutError: timed out` tới `10.96.0.10:53` |
| **Ghi RootFS (`rootfs`)** | Ghi đè `/app/app.jar`, sửa `/etc`, cài backdoor | `readOnlyRootFilesystem: true` + Non-Root `UID 1000` | `OSError: [Errno 30] Read-only file system` |
| **Leo thang đặc quyền (`identity`)** | Dùng `root` hoặc Linux capabilities để escape container | `runAsNonRoot: true`, `allowPrivilegeEscalation: false`, `capabilities.drop: [ALL]` | `uid=1000`, `CapEff: 0000000000000000`, `NoNewPrivs: 1` |
| **Disk Fill `/tmp` (`disk`)** | Ghi file rác làm đầy ổ đĩa K8s node | `emptyDir.sizeLimit: 50Mi` + `ephemeral-storage: 100Mi` | Dừng ở ~50 MiB (`No space left on device`) hoặc Pod bị chấm dứt |
| **Memory Bomb (`memory`)** | Cấp phát > 512MB RAM làm sập worker | K8s `limits.memory: 512Mi` (`OOMKilled`) + `memoryLimitKib` | Verdict `MEMORY_LIMIT_EXCEEDED` |
| **Output Flood (`output`)** | In hàng chục MB ra `stdout` gây tràn log/DB | `grader-runner` ngắt tiến trình khi vượt `1,000,000` ký tự | Verdict `OUTPUT_LIMIT_EXCEEDED` |
| **Infinite Loop (`timeout`)** | Treo CPU vô hạn | `timeLimitMs` + K8s `limits.cpu: 1000m` + `activeDeadlineSeconds: 30s` | Verdict `TIME_LIMIT_EXCEEDED` |

> **Đánh giá trung thực về giới hạn bảo mật (Honest Engineering Note):**
> Hệ thống hiện tại đạt mức **an toàn tương đối tốt (Defense-in-Depth)** ở quy mô nghiên cứu và giảng dạy, nhưng **chưa khẳng định "bảo mật hạ tầng tuyệt đối"** vì các container vẫn chia sẻ chung Linux kernel của host. Để triển khai production quy mô lớn cần kiểm thử pentest sâu hơn và bổ sung thêm các lớp bảo vệ chuyên sâu như:
> - `automountServiceAccountToken: false` (ngăn Pod đọc K8s API token mặc định).
> - `seccompProfile: RuntimeDefault` (lọc syscall nguy hiểm ở mức kernel).
> - Giới hạn số tiến trình (`podPidsLimit` chống fork bomb ở cấp kubelet/CRI).
> - Sandboxed container runtime cô lập kernel thực sự như **gVisor** hoặc **Kata Containers**.

---

### Scene 7: Vai trò Giảng viên (CRUD & Publish)

**Mục tiêu trình bày:** Quy trình tạo lập và vận hành môn học đầy đủ cho giảng viên.

**Các bước thao tác (đăng nhập `lan.pham` / `demo1234`):**
1. **Tạo khóa học mới** (hoặc thao tác trên khóa `CS201`).
2. **Ghi danh sinh viên:** Thêm trực tiếp hoặc demo tính năng **Import CSV Roster** bằng file [`docs/seed/demo_roster.csv`](docs/seed/demo_roster.csv) (tự động ghi danh `bao.dang` đã có và tự tạo mới tài khoản `linh.doan`, `nam.pham`).
3. **Tạo bài tập mới** (trạng thái mặc định `DRAFT` — cấu hình tên, mô tả, thời gian mở/đóng, số lần nộp tối đa, ngôn ngữ `JAVA` / `PYTHON`).
4. **Thêm Test Cases:** Thêm cả Public Test Case (hiển thị cho sinh viên debug) và Hidden Test Case (ẩn khi chấm), thiết lập `timeLimitMs` và `memoryLimitKib`.
5. **Publish bài tập** (`DRAFT` → `PUBLISHED`).
6. Chuyển sang cửa sổ sinh viên → xác nhận sinh viên nhìn thấy bài tập mới ngay lập tức và có thể nộp bài.

---

### Scene 8: Bảng xếp hạng (Leaderboard) & Export CSV

**Mục tiêu trình bày:** Tính năng tổng hợp điểm và xuất báo cáo phục vụ đánh giá học phần.

**Các bước thao tác:**
1. Trên màn hình khóa học `CS201`, mở tab **Leaderboard** (`GET /api/courses/{courseId}/leaderboard`):
   - Xem bảng xếp hạng tổng hợp điểm cao nhất của toàn lớp trên các bài tập đã publish.
   - Lọc bảng xếp hạng theo từng bài tập cụ thể (`?assignmentId=...`).
2. Nhấn **Export Course Results (CSV)** (`GET /api/courses/{courseId}/results/export`):
   - Tải về file `.csv` tổng hợp điểm cao nhất của tất cả sinh viên đã ghi danh trên toàn bộ các bài tập trong khóa học.
   - Mở file CSV kiểm tra trực tiếp trước giảng viên.

---

### Bonus: Admin Dashboard

Nếu còn thời gian, đăng nhập tài khoản `admin` / `admin123` để giới thiệu:
- Màn hình **Admin Overview** (`/api/admin/overview`, `/api/admin/courses`): thống kê toàn hệ thống (tổng số người dùng, khóa học, bài nộp, tình trạng phân bố).
- Quản lý tài khoản (khóa/mở khóa trạng thái `ACTIVE` / `LOCKED`, import danh sách người dùng).

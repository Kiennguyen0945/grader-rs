# CHƯƠNG 2. PHƯƠNG PHÁP NGHIÊN CỨU, PHÂN TÍCH VÀ THIẾT KẾ HỆ THỐNG

## 2.1. Phương pháp nghiên cứu và quy trình phát triển

Đề tài được triển khai theo quy trình nghiên cứu kỹ thuật thực nghiệm gồm bốn giai đoạn nối tiếp và có vòng lặp kiểm chứng:

- Khảo sát bài toán và đặc tả phạm vi: tổng hợp các yêu cầu sư phạm và kỹ thuật của hệ thống đánh giá lập trình tự động [1],[2], xác định các tác nhân học vụ (Sinh viên, Giảng viên, Quản trị viên), các quy tắc nghiệp vụ cốt lõi (giới hạn lượt nộp, tách biệt *Public/Hidden Test Cases*, vòng đời bài tập `DRAFT`/`PUBLISHED`/`CLOSED`) và danh sách mối đe dọa bảo mật khi thực thi mã nguồn sinh viên [5],[9].
- Mô hình hóa và thiết kế kiến trúc phân tán: lập biểu đồ Use Case, thiết kế cơ sở dữ liệu quan hệ 8 thực thể, phân tách mã nguồn thành 3 thành phần độc lập theo nguyên tắc đặc quyền tối thiểu (`grader-backend`, `grader-worker`, `grader-runner`) và thiết kế luồng thông điệp bất đồng bộ qua RabbitMQ và STOMP WebSocket [7],[12],[13].
- Cài đặt tăng tiến và tăng cường bảo mật hạ tầng: xây dựng API REST/WebSocket trên Spring Boot 4 [13], Worker điều phối Kubernetes qua Fabric8 8.0 [14], ảnh container `grader-runner` đa ngôn ngữ (Java 21 và Python 3) [16] và áp đặt đồng bộ 11 chính sách bảo mật tầng Kubernetes cùng Calico CNI [10],[11].
- Kiểm thử đa tầng và tinh chỉnh: kiểm thử đơn vị (JUnit), kiểm thử luồng tích hợp đầu cuối (Postman E2E 11 bước), kiểm thử tải đồng thời (`burst_submit.py`), kiểm thử hủy Pod cưỡng bức (*Pod-Kill Recovery*) và kiểm thử bảo mật tự động 8 kịch bản tấn công (`security_demo.py`).

---

## 2.2. Phân tích yêu cầu hệ thống

### 2.2.1. Các tác nhân và phân rã yêu cầu chức năng

Hệ thống Grader-RS phân chia rõ quyền hạn theo mô hình RBAC (*Role-Based Access Control*) cho 3 vai trò người dùng kế thừa từ tác nhân chung *AuthenticatedUser* (đăng nhập, đăng xuất, đổi mật khẩu). Bảng 2.1 tóm tắt trách nhiệm và biên giới bảo mật của từng vai trò.

**Bảng 2.1.** Phân tách quyền hạn và yêu cầu chức năng theo 3 vai trò người dùng

| Vai trò | Phạm vi chức năng chính | Ràng buộc nghiệp vụ và bảo mật |
| :--- | :--- | :--- |
| Sinh viên (`STUDENT`) | Xem danh sách khóa học đã ghi danh; xem bài tập ở trạng thái `PUBLISHED`; soạn và nộp mã nguồn (Java 21 / Python 3); theo dõi tiến trình và kết quả chấm thời gian thực; xem lịch sử bài nộp và bảng xếp hạng lớp | Chỉ xem được bài nộp của chính mình (`ownership check`); không được xem `input` và `expected_output` của *Hidden Test Cases*; không được nộp khi bài tập `CLOSED`, quá hạn hoặc đã đạt `submission_limit` |
| Giảng viên (`LECTURER`) | Tạo và quản lý khóa học; quản lý danh sách thành viên (thêm/nhập danh sách sinh viên); CRUD và xuất bản bài tập; quản lý *Public/Hidden Test Cases*; duyệt bài nộp của sinh viên, kích hoạt chấm lại (`GradingRun`); xem bảng xếp hạng và xuất kết quả CSV | Chỉ quản trị khóa học và bài tập thuộc phạm vi phụ trách; chỉ xuất bản bài tập khi đã có ít nhất 1 test case hợp lệ; không được xóa bài tập hoặc sửa mã bài/test case sau khi đã có sinh viên nộp bài |
| Quản trị viên (`ADMIN`) | Quản lý tài khoản người dùng (tạo, nhập hàng loạt, kích hoạt/khóa tài khoản, gán vai trò); theo dõi bảng điều khiển tổng quan hệ thống; giám sát chính sách cô lập và trạng thái lỗi hạ tầng | Có quyền quản trị tài khoản mức toàn hệ thống (`/api/admin/**`, `/api/users/**`); kiểm soát ranh giới an toàn và xử lý ngoại lệ trên cụm |

### 2.2.2. Biểu đồ và đặc tả Use Case trọng tâm

Biểu đồ Use Case tổng quát của hệ thống được minh họa tại Hình 2.1, trong khi phân hệ quản lý khóa học, bài tập và bộ kiểm thử được tách chi tiết tại Hình 2.2.

![Biểu đồ Use Case tổng quát của hệ thống Grader-RS](../../usecase/usecase_overview.png)

**Hình 2.1.** Biểu đồ Use Case tổng quát của hệ thống Grader-RS

![Biểu đồ Use Case phân hệ quản lý khóa học, bài tập và bộ kiểm thử](../../usecase/usecase_course_and_assignment.png)

**Hình 2.2.** Biểu đồ Use Case phân hệ quản lý khóa học, bài tập và bộ kiểm thử

Để bảo đảm tính súc tích của báo cáo nhưng vẫn đầy đủ thông tin thiết kế, Bảng 2.2 tổng hợp đặc tả cho 5 Use Case cốt lõi định hình toàn bộ luồng vận hành của hệ thống.

**Bảng 2.2.** Tổng hợp đặc tả các Use Case nghiệp vụ cốt lõi

| Mã UC | Tên Use Case | Tác nhân | Tiền điều kiện chính | Luồng xử lý chính & Quy tắc nghiệp vụ |
| :--- | :--- | :--- | :--- | :--- |
| UC-01 | Tạo và xuất bản bài tập (`Create / Publish Assignment`) | Giảng viên | Đã xác thực `LECTURER`, quản lý khóa học đích | Nhập mã, tiêu đề, mô tả, `opening_time`, `closing_time`, `submission_limit` (mặc định 3), `allowed_languages` (`JAVA`, `PYTHON`). Lưu trạng thái `DRAFT`; chỉ cho phép chuyển sang `PUBLISHED` khi có ≥ 1 test case; chuyển `CLOSED` khi hết hạn (có thể mở lại nếu gia hạn `closing_time`). |
| UC-02 | Quản lý bộ kiểm thử (`Manage Test Cases`) | Giảng viên | Bài tập tồn tại, chưa có bài nộp của sinh viên | Thêm test case gồm `input`, `expected_output`, cờ `is_public` (`true`/`false`), `display_order`, `time_limit_ms`, `memory_limit_kib`. Khóa chỉnh sửa test case sau khi đã phát sinh bài nộp để bảo đảm công bằng điểm số. |
| UC-03 | Nộp mã nguồn (`Submit Source Code`) | Sinh viên | Sinh viên thuộc khóa học; bài tập `PUBLISHED` và còn hạn; chưa vượt `submission_limit` | Gửi `sourceCode` và `programmingLanguage` qua `POST /api/assignments/{id}/submissions`. Backend xác định `attempt_number`, lưu `Submission` và `GradingRun` trạng thái `QUEUED`, đẩy `{submissionId, gradingRunId}` vào RabbitMQ và trả phản hồi ngay cho giao diện. |
| UC-04 | Chấm bài bất đồng bộ trong Sandbox (`Grade Submission`) | Worker Orchestrator | Nhận thông điệp từ `submission.queue` | Worker tải bài nộp và bộ test, cập nhật `RUNNING` (gửi sự kiện WebSocket), tạo `ConfigMap` và `Kubernetes Job` chạy `grader-runner`, thu JSON từ `stdout` Pod, lưu kết quả từng `SubmissionTest`, tính điểm thang 10 làm tròn 1 chữ số thập phân và phát kết luận cuối cùng qua WebSocket. |
| UC-05 | Xem kết quả & Xuất báo cáo (`View Results / Export CSV`) | Sinh viên, Giảng viên | Đã xác thực; đúng quyền sở hữu hoặc quản lý khóa học | Sinh viên xem trạng thái, điểm và chi tiết *Public Test Cases* (ẩn dữ liệu đầu vào/đầu ra *Hidden Tests*). Giảng viên xem toàn bộ bài nộp, bảng xếp hạng theo điểm bài tập và xuất bảng điểm CSV của khóa học/bài tập. |

### 2.2.3. Yêu cầu phi chức năng

Các yêu cầu phi chức năng trọng yếu về hiệu năng, độ tin cậy, bảo mật xác thực theo chuẩn JWT [8] và an toàn thực thi mã nguồn [9] được tổng hợp tại Bảng 2.3.

**Bảng 2.3.** Các yêu cầu phi chức năng về hiệu năng, chịu lỗi và an toàn thông tin

| Nhóm yêu cầu | Chỉ tiêu thiết kế cụ thể | Cơ chế đáp ứng trong kiến trúc |
| :--- | :--- | :--- |
| Xử lý đồng thời & không mất bài | Tiếp nhận và xử lý ổn định hàng chục bài nộp đồng thời mà không nghẽn HTTP và không thất thoát kết quả | Tách tầng API và Worker qua RabbitMQ; cấu hình `concurrency = 8`, `prefetch = 8`, xác nhận `ACK` sau khi lưu DB thành công |
| Phản hồi thời gian thực | Giao diện cập nhật ngay khi bài nộp chuyển `QUEUED` → `RUNNING` → Verdict cuối cùng | STOMP WebSocket trên `/ws` kèm hàng đợi `submission.status.queue` đẩy sự kiện tới `/topic/submissions/{id}` |
| An toàn thực thi mã nguồn | Chặn 100% lưu lượng mạng vào/ra, cấm quyền root, cấm ghi RootFS, áp trần CPU/RAM/Disk/Output | Kubernetes Ephemeral Pod + Calico `NetworkPolicy` (`DENY ALL`) + `SecurityContext` + Resource Limits + lớp kiểm soát trong `grader-runner` |
| Khả năng chịu lỗi hạ tầng | Tự phục hồi khi Pod đang chấm bị hủy đột ngột; ghi nhận rõ `SYSTEM_ERROR` nếu sự cố kéo dài | Spring AMQP Retry (3 lần, giãn cách 2 giây), dọn dẹp lũy đẳng (`idempotent cleanup`), định tuyến `submission.dlx` → `submission.dlq` |
| Bảo mật xác thực & phân quyền | Bảo vệ toàn bộ API và kênh WebSocket khỏi truy cập trái phép hoặc leo thang vai trò | Mật khẩu băm BCrypt; JWT HMAC-SHA không trạng thái (15 phút); kiểm tra JWT ở cả `JwtAuthenticationFilter` và STOMP `CONNECT` |

---

## 2.3. Thiết kế kiến trúc tổng thể hệ thống

### 2.3.1. Kiến trúc phân tầng 5 lớp

Hệ thống Grader-RS được tổ chức theo kiến trúc phân tầng gồm 5 lớp độc lập như trình bày tại Hình 2.3:

- Client Tier (Web Frontend): ứng dụng đơn trang React 19, TypeScript và Vite phục vụ qua Nginx [18],[19], giao tiếp với Backend qua REST API (kèm `Authorization: Bearer <JWT>`) và kênh STOMP WebSocket (`/ws`).
- Application Tier (`grader-backend`): ứng dụng Spring Boot 4.1.1 trên Java 21 [13] đảm nhiệm xác thực/phân quyền RBAC, quản lý nghiệp vụ khóa học/bài tập/test case, tiếp nhận bài nộp, xuất bản tác vụ vào RabbitMQ (`SubmissionProducer`) và lắng nghe sự kiện hoàn tất (`SubmissionStatusConsumer`) để phát ra WebSocket.
- Messaging & Data Tier: gồm RabbitMQ 4 [12] quản lý 3 hàng đợi nghiệp vụ (`submission.queue`, `submission.dlq`, `submission.status.queue`) và PostgreSQL 16 [15] lưu trữ dữ liệu bền vững.
- Worker Tier (`grader-worker`): dịch vụ điều phối độc lập chạy 8 luồng tiêu thụ song song, dùng Fabric8 Kubernetes Client 8.0 [14] để tạo `ConfigMap`, khởi tạo `Kubernetes Job`, theo dõi điều kiện hoàn tất/lỗi của Pod, đọc kết quả JSON và ghi về PostgreSQL.
- Execution Tier (Kubernetes `kind` và Calico CNI): gồm `ConfigMap` truyền dữ liệu đầu vào chỉ đọc (`request.json`), các `Ephemeral Job/Pod` chạy ảnh `grader-runner:dev` (Java 21 và Python 3) [10],[17] và `NetworkPolicy` (`deny-all-grader-traffic`) do Calico thực thi [11].

![Kiến trúc tổng thể 5 tầng và ngăn xếp công nghệ hệ thống Grader-RS](../../architecture/01_system_architecture.png)

**Hình 2.3.** Kiến trúc tổng thể 5 tầng và ngăn xếp công nghệ hệ thống Grader-RS

### 2.3.2. Lý do phân tách thành 3 thành phần (`grader-backend`, `grader-worker`, `grader-runner`)

Thay vì gộp chung logic web, điều phối và chấm bài trong một khối duy nhất, thiết kế tách mã nguồn thành 3 thành phần riêng biệt nhằm thực thi triệt để nguyên tắc đặc quyền tối thiểu (*Least Privilege*) [9] và khả năng mở rộng độc lập (*Independent Scaling*) [7]:

- Thành phần `grader-backend` chỉ tương tác với Client, PostgreSQL và RabbitMQ; hoàn toàn không sở hữu quyền gọi Kubernetes API.
- Thành phần `grader-worker` nắm quyền điều phối tài nguyên trong namespace `grader` của Kubernetes thông qua Fabric8 [14] nhưng tuyệt đối không chạy trực tiếp bất kỳ dòng mã nguồn sinh viên nào trong tiến trình của mình.
- Thành phần `grader-runner` là ảnh thực thi tinh gọn chỉ đọc tệp `/input/request.json`, biên dịch/chạy mã sinh viên và xuất kết quả JSON duy nhất ra luồng chuẩn `stdout`. Thành phần này không chứa bất kỳ thông tin kết nối nào tới PostgreSQL, RabbitMQ hay Backend API, loại bỏ nguy cơ lộ thông tin xác thực nội bộ ngay cả khi mã độc đọc được toàn bộ biến môi trường của container.

---

## 2.4. Thiết kế luồng xử lý End-to-End và giao tiếp thời gian thực

Luồng xử lý một bài nộp từ lúc sinh viên nhấn nút nộp cho tới khi kết quả hiển thị tức thời trên trình duyệt đi qua 4 pha rõ rệt như mô tả tại Hình 2.4:

- Pha 1 – Tiếp nhận và đưa vào hàng đợi (*Submit & Enqueue*): giao diện gửi `POST /api/assignments/{id}/submissions` kèm JWT. `SubmissionService` kiểm tra quyền ghi danh, trạng thái bài tập, thời hạn nộp và số lượt thử; lưu bản ghi `Submission` và `GradingRun` ở trạng thái `QUEUED`; đẩy `{submissionId, gradingRunId}` vào `submission.queue` và phản hồi ngay cho trình duyệt để mở kết nối STOMP WebSocket đăng ký `/topic/submissions/{id}` [13].
- Pha 2 – Tiêu thụ và thông báo đang chấm (*Consume & Notify RUNNING*): một trong 8 luồng consumer của `grader-worker` nhận thông điệp ở trạng thái chưa xác nhận (*Unacked*, `prefetch = 8`) [12], tải bài nộp cùng toàn bộ danh sách test case từ PostgreSQL, chuyển trạng thái sang `RUNNING` và đẩy sự kiện vào `submission.status.queue`. `SubmissionStatusConsumer` ở Backend nhận sự kiện và phát tức thời lên WebSocket.
- Pha 3 – Thực thi cô lập trên Kubernetes (*Isolated K8s Execution*): Worker gọi `cleanUpConfigMapAndJob()` để bảo đảm không tồn tại tài nguyên cũ cùng tên, tạo `ConfigMap` (`grading-{subId}-{runId}-input`) chứa `request.json` và tạo `Job` (`grading-{subId}-{runId}`) [10],[14]. Pod `grader-runner` khởi chạy, biên dịch (với Java) hoặc thông dịch (với Python), thực thi lần lượt từng test case dưới `/usr/bin/time -f "%M"` và in chuỗi JSON `GradingResultResponse` ra `stdout`. Worker chờ điều kiện `Complete`/`Failed`, đọc log container rồi lập tức xóa sạch `Job` và `ConfigMap` trong khối `finally`.
- Pha 4 – Lưu kết quả và đẩy Verdict thời gian thực (*Persist & Push*): Worker lưu từng `SubmissionTest`, cập nhật điểm số theo công thức (2.1) cùng trạng thái cuối cùng (`ACCEPTED`, `WRONG_ANSWER`, `COMPILE_ERROR`, `TIME_LIMIT_EXCEEDED`, `MEMORY_LIMIT_EXCEEDED`, `RUNTIME_ERROR` hoặc `OUTPUT_LIMIT_EXCEEDED`), phát sự kiện hoàn tất vào `submission.status.queue` và gửi tín hiệu `ACK` cho `submission.queue` [12].

$$G = round((N_passed / N_total) × 10, 1) || (2.1)$$

Trong đó: $G$ là điểm số của lượt chấm trên thang điểm 10 (làm tròn đến 1 chữ số thập phân, đơn vị: điểm); $N_{passed}$ là số lượng bộ kiểm thử đạt trạng thái `PASSED` (đơn vị: bộ kiểm thử); $N_{total}$ là tổng số bộ kiểm thử của bài tập ($N_{total} \ge 1$, đơn vị: bộ kiểm thử).

![Sơ đồ tuần tự luồng dữ liệu nộp bài và chấm điểm thời gian thực](../../architecture/02_submission_data_flow.png)

**Hình 2.4.** Sơ đồ tuần tự luồng dữ liệu nộp bài và chấm điểm thời gian thực (End-to-End)

---

## 2.5. Thiết kế cơ chế cô lập an toàn và khả năng chịu lỗi

### 2.5.1. Mô hình phòng thủ chiều sâu 4 lớp trên Kubernetes

Tất cả các chính sách bảo mật hạ tầng được khai báo tường minh bằng mã nguồn trong `KubernetesJobService.java` (namespace `grader`) thông qua Fabric8 Kubernetes Client [14] theo các chuẩn Pod Security và NetworkPolicy của Kubernetes [10], Calico [11] cùng khuyến nghị OWASP [9]. Toàn bộ 4 lớp bảo vệ được minh họa tại Hình 2.5 và liệt kê chi tiết trong Bảng 2.4.

![Mô hình phòng thủ chiều sâu 4 lớp cho mã nguồn sinh viên trên Kubernetes](diagrams/03a_sandbox_security.png)

**Hình 2.5.** Mô hình phòng thủ chiều sâu 4 lớp cho mã nguồn sinh viên trên Kubernetes

**Bảng 2.4.** Tổng hợp 11 chính sách bảo mật và hạn mức tài nguyên trong `KubernetesJobService`

| STT | Tầng bảo vệ | Chính sách / Tham số | Giá trị áp dụng trong mã nguồn | Mối đe dọa được ngăn chặn |
| :-: | :--- | :--- | :--- | :--- |
| 1 | Mạng (Calico CNI) | `NetworkPolicy` (`deny-all-grader-traffic`) khởi tạo `@PostConstruct` | `podSelector: role=student-grader`, `policyTypes: ["Ingress", "Egress"]`, không có rule cho phép | Chặn 100% lưu lượng mạng: ngăn truy cập Internet, rò rỉ dữ liệu, quét CoreDNS, PostgreSQL, RabbitMQ và Backend |
| 2 | Pod SecurityContext | `runAsNonRoot`, `runAsUser`, `runAsGroup`, `fsGroup` | `true`, `UID: 1000`, `GID: 1000`, `fsGroup: 1000` | Bắt buộc chạy dưới quyền người dùng thường, giảm nguy cơ leo thang đặc quyền |
| 3 | Container Filesystem | `readOnlyRootFilesystem` | `true` | Khóa toàn bộ `/`, `/app`, `/etc`, `/usr` ở chế độ chỉ đọc; ngăn ghi đè `app.jar` hoặc cài mã độc |
| 4 | Đặc quyền tiến trình | `allowPrivilegeEscalation` | `false` | Ngăn tiến trình con chiếm đặc quyền cao hơn tiến trình cha (`NoNewPrivs = 1`) |
| 5 | Nhân Linux | `capabilities.drop` | `["ALL"]` | Gỡ bỏ hoàn toàn Linux capabilities (`CapEff = 0000000000000000`) |
| 6 | Hạn mức CPU | `resources.requests / limits` | Request `500m`, Limit `1000m` (1 vCPU) | Ngăn vòng lặp vô hạn hoặc đa luồng làm nghẽn CPU nút cụm |
| 7 | Hạn mức RAM | `resources.requests / limits` | Request `512Mi`, Limit `512Mi` | Ngăn Memory Bomb; vượt trần bị `OOMKilled` và ánh xạ sang `MEMORY_LIMIT_EXCEEDED` |
| 8 | Hạn mức ổ đĩa tạm | `ephemeral-storage` | Request `100Mi`, Limit `100Mi` | Ngăn ghi tệp rác làm đầy dung lượng ổ đĩa của node Kubernetes |
| 9 | Phân vùng gắn kết | `grading-input` & `tmp-dir` | `/input` (ConfigMap `readOnly`); `/tmp` (`emptyDir`, `medium: Memory`, `sizeLimit: 50Mi`) | Tách biệt dữ liệu đầu vào chỉ đọc và vùng biên dịch tạm có trần cứng 50 MiB |
| 10 | Vòng đời K8s Job | `backoffLimit`, `activeDeadlineSeconds`, `restartPolicy` | `backoffLimit: 0`, `activeDeadlineSeconds: 30s`, `restartPolicy: "Never"` | Ngắt cưỡng bức Job sau 30 giây (`DeadlineExceeded` → `TIME_LIMIT_EXCEEDED`); tránh K8s tự lặp vô hạn |
| 11 | Dọn dẹp tài nguyên | `ttlSecondsAfterFinished` & `finally` cleanup | `ttlSecondsAfterFinished: 300s` + chủ động xóa `Job` và `ConfigMap` | Ngăn rò rỉ Pod/ConfigMap và xóa ngay dữ liệu đề/Hidden Test Cases sau khi chấm |

Bổ sung bên trong tầng ứng dụng (`grader-runner/GradingService.java`), hệ thống áp đặt thêm ba lớp kiểm soát mịn ở mức từng test case: (i) giới hạn biên dịch `30s` và giới hạn chạy riêng theo từng test (`time_limit_ms`, mặc định `4000ms`), cưỡng bức hủy toàn bộ cây tiến trình con qua `p.descendants().forEach(ProcessHandle::destroyForcibly)`; (ii) đo bộ nhớ đỉnh qua `/usr/bin/time -f "%M"` đối chiếu với `memory_limit_kib`; và (iii) chặn tràn đầu ra khi `stdout` vượt quá `1.000.000` ký tự (`OUTPUT_LIMIT_EXCEEDED`).

### 2.5.2. Cơ chế phân tách lỗi và phục hồi Pod-Kill (Retry + Dead-Letter Queue)

Một điểm thiết kế quan trọng trong `SubmissionConsumer.java` nhằm bảo đảm tính nhất quán và xử lý ngoại lệ bền vững trong hệ thống phân tán [7],[12] là sự tách bạch giữa lỗi nghiệp vụ/mã sinh viên và lỗi hạ tầng (Hình 2.6):

- Nhóm lỗi mã sinh viên (`GradingException` và các Verdict bình thường): bao gồm `COMPILE_ERROR`, `WRONG_ANSWER`, `RUNTIME_ERROR`, `TIME_LIMIT_EXCEEDED`, `MEMORY_LIMIT_EXCEEDED` (`OOMKilled`) và `OUTPUT_LIMIT_EXCEEDED`. Hệ thống ghi nhận ngay kết quả vào PostgreSQL, đẩy trạng thái qua WebSocket và `ACK` thông điệp (không chạy lại để tránh lãng phí tài nguyên cụm).
- Nhóm lỗi hạ tầng (`RuntimeException`): xảy ra khi Pod bị xóa cưỡng bức giữa chừng (*Pod-Kill*), cụm K8s gián đoạn hoặc lỗi khởi tạo container. `SubmissionConsumer` giữ nguyên `GradingRun` ở trạng thái `RUNNING` và ném ngoại lệ để Spring AMQP Retry kích hoạt (tối đa 3 lần, khoảng chờ 2000 ms) [13]. Ở mỗi lần thử lại, hàm `cleanUpConfigMapAndJob()` dọn sạch Job/ConfigMap còn sót theo tính chất lũy đẳng (*idempotent*) trước khi sinh Pod mới [7].
- Xử lý khi cạn số lần thử lại (DLX → DLQ): vì cấu hình `default-requeue-rejected = false`, sau 3 lần thất bại liên tiếp RabbitMQ định tuyến thông điệp sang `submission.dlx` → `submission.dlq` [12]. Phương thức `handleDeadLetter()` tiếp nhận thông điệp, cập nhật `Submission.status = SYSTEM_ERROR`, `GradingRun.status = FAILED`, ghi `finished_at` và phát thông báo `SYSTEM_ERROR` lên giao diện sinh viên.

![Luồng xử lý ngoại lệ và phục hồi lỗi Pod-Kill qua RabbitMQ Retry và DLQ](diagrams/03b_pod_kill_recovery.png)

**Hình 2.6.** Luồng xử lý ngoại lệ và phục hồi lỗi Pod-Kill qua RabbitMQ Retry và Dead-Letter Queue

---

## 2.6. Thiết kế cơ sở dữ liệu

Mô hình dữ liệu quan hệ trên PostgreSQL 16 [15] (Hình 2.7) gồm 8 thực thể cốt lõi (cùng bảng phụ `assignment_allowed_languages` do Hibernate sinh từ danh sách ngôn ngữ cho phép của bài tập), bảo đảm toàn vẹn tham chiếu và hỗ trợ lưu lịch sử nhiều lượt chấm lại (*Regrade*) thông qua thực thể `GradingRun`. Cấu trúc chi tiết các bảng được tổng hợp tại Bảng 2.5.

![Sơ đồ thực thể quan hệ (ERD) cơ sở dữ liệu hệ thống Grader-RS](../../database.png)

**Hình 2.7.** Sơ đồ thực thể quan hệ (ERD) cơ sở dữ liệu hệ thống Grader-RS

**Bảng 2.5.** Tổng hợp các bảng dữ liệu chính và vai trò trong cơ sở dữ liệu PostgreSQL

| Tên bảng (`Entity`) | Khóa chính & Quan hệ chính | Thuộc tính trọng yếu & Ràng buộc | Vai trò nghiệp vụ |
| :--- | :--- | :--- | :--- |
| `users` (`User`) | `id` | `username`, `password_hash` (BCrypt), `role` (`ADMIN`/`LECTURER`/`STUDENT`), `status` (`ACTIVE`/`INACTIVE`/`LOCKED`) | Quản lý danh tính, xác thực và phân quyền RBAC |
| `courses` (`Course`) | `id` | `code`, `course_name`, `description` | Lưu thông tin môn học / lớp học phần |
| `course_users` (`CourseUser`) | `id`; FK `user_id`, `course_id` | Ràng buộc duy nhất `(course_id, user_id)` | Ghi danh sinh viên và phân công giảng viên theo khóa học |
| `assignments` (`Assignment`) | `id`; FK `course_id`, `created_by_user_id` | `code`, `title`, `opening_time`, `closing_time`, `submission_limit`, `assignment_status` (`DRAFT`/`PUBLISHED`/`CLOSED`), bảng phụ `assignment_allowed_languages` | Quản lý đề bài, thời hạn, ngôn ngữ hỗ trợ và vòng đời xuất bản |
| `tests` (`Test`) | `id`; FK `assignment_id` | `name`, `input`, `expected_output`, `is_public`, `display_order`, `time_limit_ms`, `memory_limit_kib` | Lưu trữ tách biệt *Public* và *Hidden Test Cases* cùng hạn mức riêng từng test |
| `submissions` (`Submission`) | `id`; FK `assignment_id`, `user_id` | `source_code`, `programming_language`, `attempt_number`, `status`, `grade` | Lưu bài nộp của sinh viên theo từng lượt nộp |
| `grading_runs` (`GradingRun`) | `id`; FK `submission_id`, `triggered_by_user_id` | `reason`, `status` (`QUEUED`/`RUNNING`/`COMPLETED`/`FAILED`), `grade`, `created_at`, `started_at`, `finished_at` | Tách lịch sử từng lần chấm (chấm đầu tiên hoặc chấm lại bởi giảng viên) |
| `submission_tests` (`SubmissionTest`) | `id`; FK `grading_run_id`, `test_id` | `status`, `actual_output`, `memory_used_kib`, `execution_time_ms` | Lưu chi tiết kết quả, thời gian và bộ nhớ đỉnh trên từng test case |

---

## 2.7. Tổng kết chương 2

Chương 2 đã hoàn thiện toàn bộ thiết kế phân tích và kiến trúc cho hệ thống Grader-RS. Trọng tâm thiết kế bao gồm: phân rã yêu cầu cho 3 vai trò người dùng kèm mô hình Use Case, kiến trúc phân tầng 5 lớp tách biệt 3 thành phần (`grader-backend`, `grader-worker`, `grader-runner`) theo nguyên tắc đặc quyền tối thiểu, luồng xử lý bất đồng bộ qua RabbitMQ kết hợp STOMP WebSocket, mô hình phòng thủ chiều sâu 11 chính sách trên Kubernetes và Calico CNI kèm cơ chế phục hồi Pod-Kill (Retry 3 lần và DLQ), cùng lược đồ cơ sở dữ liệu quan hệ 8 thực thể hỗ trợ đa lượt chấm.

# CHƯƠNG 3. KẾT QUẢ THỰC HIỆN VÀ THẢO LUẬN

## 3.1. Kết quả cài đặt các phân hệ chính

### 3.1.1. Tổ chức mã nguồn và hạ tầng triển khai

Hệ thống Grader-RS được tổ chức thành 4 mô-đun độc lập, đóng gói đồng bộ bằng Docker multi-stage build và Docker Compose (`docker-compose.dev.yaml`) kết hợp cụm Kubernetes `kind` (`kind-config.yaml` tắt CNI mặc định để triển khai Calico CNI trên dải mạng Pod `192.168.0.0/16`). Tầng Worker tương tác trực tiếp với cụm Kubernetes thông qua Fabric8 Kubernetes Client 8.0. Bảng 3.1 tổng hợp cấu trúc các mô-đun đã cài đặt.

**Bảng 3.1.** Tổ chức mã nguồn theo 4 mô-đun độc lập và nguyên tắc đặc quyền tối thiểu

| Mô-đun | Thư mục / Công nghệ | Các gói / thành phần trọng yếu | Quyền truy cập hạ tầng |
| :--- | :--- | :--- | :--- |
| Backend API | `src/` — Spring Boot 4.1.1, Java 21 | `auth`, `security`, `websocket`, `course`, `assignment`, `test`, `submission`, `gradingrun`, `submissiontest`, `admin`, `rabbitmq` | PostgreSQL, RabbitMQ (không chạm K8s API) |
| Worker Orchestrator | `grader-worker/` — Spring Boot 4.1.1, Fabric8 8.0 | `config/KubernetesJobService`, `rabbitmq/SubmissionConsumer`, `rabbitmq/SubmissionStatusProducer`, `grading/GradingService` | PostgreSQL, RabbitMQ, K8s API namespace `grader` (không chạy mã sinh viên) |
| Ephemeral Runner | `grader-runner/` — Java 21 Alpine + Python 3 + GNU `time` | `GradingService.java` (biên dịch `javac`, chạy `java`/`python3` qua `/usr/bin/time -f "%M"`, đọc `/input/request.json`) | Không có quyền mạng, không chứa thông tin kết nối DB/MQ |
| Web Frontend | `frontend/` — React 19, TypeScript 5.7, Vite 6, STOMP 7.5 | 15 màn hình chuyên biệt cho Login, Student (5 view), Lecturer (6 view), Admin (3 view), quản lý phiên & WebSocket (`ws.ts`) | Chỉ gọi REST API (`/api/**`) và STOMP (`/ws`) |

### 3.1.2. Cài đặt xác thực JWT, phân quyền RBAC và giao tiếp STOMP WebSocket

Tại tầng Backend, `SecurityConfig.java` thiết lập chính sách phiên không trạng thái (`SessionCreationPolicy.STATELESS`) của Spring Security, mã hóa mật khẩu bằng `BCryptPasswordEncoder` và gắn bộ lọc `JwtAuthenticationFilter` xác thực chuỗi JWT theo chuẩn RFC 7519 trước chuỗi xác thực mặc định. Tương tự trên kênh thời gian thực, `WebSocketConfig.java` đăng ký endpoint `/ws` kèm `ChannelInterceptor` chặn ngay khung `STOMP CONNECT`, yêu cầu header `Authorization: Bearer <token>`, xác minh chữ ký JWT và trạng thái kích hoạt tài khoản trước khi gán `Principal` cho phiên WebSocket. Bảng 3.2 tóm tắt các nhóm đường dẫn API và quy tắc phân quyền đã triển khai.

**Bảng 3.2.** Tổng hợp các nhóm API chính và cơ chế kiểm soát phân quyền trong `SecurityConfig`

| Nhóm API / Kênh | Đường dẫn tiêu biểu | Vai trò được phép | Cơ chế bảo vệ bổ sung |
| :--- | :--- | :--- | :--- |
| Xác thực | `POST /api/auth/login` | Công khai (`permitAll`) | Xác thực BCrypt; cấp Access Token JWT HMAC-SHA (15 phút) |
| Quản trị hệ thống | `/api/admin/**`, `POST /api/users/import`, `PATCH /api/users/**` | `ADMIN` | Chặn tuyệt đối `STUDENT` và `LECTURER` (`403 Forbidden`) |
| Khóa học & Bài tập | `POST/PATCH/DELETE /api/courses/**`, `/api/courses/*/assignments`, `GET /*/results/export` | `ADMIN`, `LECTURER` | Kiểm tra quyền quản lý khóa học và ràng buộc trạng thái bài tập |
| Bộ kiểm thử | `/api/assignments/*/tests/**` | `ADMIN`, `LECTURER` | Chặn cả thao tác đọc từ sinh viên nhằm bảo vệ *Hidden Test Cases* |
| Nộp bài & Kết quả | `POST /api/assignments/*/submissions`, `GET /api/submissions/{id}` | Đã xác thực (`authenticated`) | Kiểm tra ghi danh, hạn nộp, `submission_limit` và quyền sở hữu bài nộp |
| Thời gian thực | `STOMP /ws` → `/topic/submissions/{id}` | Đã xác thực JWT tại `CONNECT` | Xác thực lại token và `user.isEnabled()` trên `ChannelInterceptor` |

### 3.1.3. Cài đặt giao diện người dùng đa vai trò

Phân hệ Frontend xây dựng trên React 19 và Vite cung cấp đầy đủ 15 giao diện tách biệt rõ luồng thao tác cho ba nhóm người dùng:

- Không gian Sinh viên (`DashboardView`, `CoursesView`, `CourseDetailView`, `WorkspaceView`, `HistoryView`): cho phép duyệt khóa học đã ghi danh, đọc đề bài, chọn ngôn ngữ (`JAVA` hoặc `PYTHON`), soạn thảo/nộp mã nguồn và quan sát trực tiếp sự chuyển đổi trạng thái `QUEUED` → `RUNNING` → kết luận cuối cùng qua WebSocket mà không cần tải lại trang. Đối với *Public Test Cases*, giao diện hiển thị đầy đủ đầu vào, đầu ra kỳ vọng và đầu ra thực tế; đối với *Hidden Test Cases*, hệ thống chỉ hiển thị trạng thái đạt/không đạt, thời gian và bộ nhớ nhằm bảo mật bộ đề (Hình 3.1).
- Không gian Giảng viên (`LecturerDashboardView`, `LecturerCourseView`, `AssignmentEditorView`, `TestCasesView`, `ReviewQueueView`, `SubmissionReviewView`): hỗ trợ tạo và xuất bản bài tập, cấu hình danh sách *Public/Hidden Test Cases* kèm `time_limit_ms` và `memory_limit_kib`, theo dõi bảng xếp hạng theo khóa học, rà soát bài nộp và xuất báo cáo điểm CSV (Hình 3.2).
- Không gian Quản trị viên (`AdminDashboardView`, `AdminUsersView`, `AdminCoursesView`): theo dõi tổng quan tài khoản, khóa học, quản lý trạng thái người dùng và nhập danh sách tài khoản hàng loạt.

![Giao diện không gian làm việc của sinh viên và cập nhật trạng thái chấm thời gian thực](../screenshots/fig3_1_student_workspace.png)

**Hình 3.1.** Giao diện không gian làm việc của sinh viên và cập nhật trạng thái chấm thời gian thực

![Giao diện quản trị bài tập, bộ kiểm thử và bảng xếp hạng của giảng viên](../screenshots/fig3_2_lecturer_course.png)

**Hình 3.2.** Giao diện quản trị bài tập, bộ kiểm thử (Public/Hidden) và bảng xếp hạng của giảng viên

---

## 3.2. Kết quả kiểm thử chức năng và xác minh 7 trạng thái chấm bài

### 3.2.1. Kiểm thử đơn vị và kiểm thử tích hợp đầu cuối (Postman E2E)

Hệ thống được kiểm chứng ở tầng dịch vụ và bộ điều khiển thông qua bộ 9 lớp kiểm thử đơn vị JUnit trong `src/test/java/com/example/demo/` (`AdminServiceTest`, `AssignmentControllerTest`, `AssignmentResourceControllerTest`, `CourseControllerTest`, `CourseExportServiceTest`, `CourseLeaderboardServiceTest`, `CourseServiceTest`, `UserServiceTest` và `DemoApplicationTests`). Song song đó, bộ sưu tập Postman E2E (`docs/postman/grader_e2e_collection.json`) gồm 11 bước tự động liên tiếp xác minh xuyên suốt quy trình từ đăng nhập giảng viên/sinh viên, tạo khóa học `CS201`, tạo bài tập `LAB1`, thêm test case công khai, xác nhận sinh viên chỉ thấy bài tập `PUBLISHED` và không thấy *Hidden Tests*, nộp bài (`QUEUED`), nhận điểm `10.0` (`ACCEPTED`) sau khi Worker xử lý, cho tới kiểm chứng ranh giới bảo mật khi sinh viên gọi `POST /api/courses` bị từ chối với mã `403 Forbidden`.

### 3.2.2. Xác minh 7 trạng thái chấm bài tiêu chuẩn trên Java 21 và Python 3

Trên bài tập mẫu `CS201 / LAB2: Echo Input`, hệ thống đã được kiểm thử đầy đủ cả 7 trạng thái kết luận tiêu chuẩn (*Verdicts*) cho bài nộp đa ngôn ngữ (Java 21 và Python 3). Bảng 3.3 tổng hợp các kịch bản mã nguồn và kết quả phản hồi tương ứng của bộ chấm `grader-runner` kết hợp `KubernetesJobService`.

**Bảng 3.3.** Kết quả xác minh 7 trạng thái chấm bài tiêu chuẩn (Verdicts) trên Java 21 và Python 3

| STT | Trạng thái (Verdict) | Ngôn ngữ thử nghiệm | Kịch bản mã nguồn kiểm thử | Cơ chế phát hiện & Kết quả ghi nhận |
| :-: | :--- | :--- | :--- | :--- |
| 1 | `ACCEPTED` | Java 21, Python 3 | Đọc `stdin` và in chính xác từng dòng ra `stdout` | Toàn bộ *Public* & *Hidden Tests* trả `PASSED`; điểm `10.0` |
| 2 | `WRONG_ANSWER` | Java 21 | In chuỗi cố định `"wrong answer"` khác đáp án | So khớp `stdout.trim().equals(expectedOutput.trim())` sai lệch; trả `WRONG_ANSWER` |
| 3 | `COMPILE_ERROR` | Java 21 | Lỗi kiểu dữ liệu cú pháp (`int x = "not an int";`) | Tiến trình `javac` thoát với `exitCode != 0`; dừng sớm, không chạy test, điểm `0.0` |
| 4 | `TIME_LIMIT_EXCEEDED` | Java 21, Python 3 | `Thread.sleep(20000)` hoặc vòng lặp `while True: pass` | Hủy cây tiến trình khi vượt `timeLimitMs` hoặc K8s `DeadlineExceeded` (30s) |
| 5 | `MEMORY_LIMIT_EXCEEDED` | Java 21, Python 3 | Cấp phát mảng lớn vượt `memoryLimitKib` hoặc > 512 MiB | `/usr/bin/time -f "%M"` vượt ngưỡng hoặc K8s container bị `OOMKilled` |
| 6 | `RUNTIME_ERROR` | Java 21 | Chia cho 0 (`int x = 1 / 0;`) | Tiến trình kết thúc với `runExitCode != 0`; ghi nhận `RUNTIME_ERROR` |
| 7 | `OUTPUT_LIMIT_EXCEEDED` | Java 21 | Vòng lặp in > `1.000.000` ký tự ra `stdout` | `grader-runner` kích hoạt `OutputLimitExceededException` và hủy tiến trình |

---

## 3.3. Kết quả kiểm thử tải đồng thời và khả năng chịu lỗi Pod-Kill

### 3.3.1. Kịch bản kiểm thử nộp bài đồng thời với `burst_submit.py`

Nhằm đánh giá khả năng điều tiết tải (*backpressure*) giữa RabbitMQ và Kubernetes, công cụ `docs/seed/burst_submit.py` gửi đồng thời 10 bài nộp Java (`--count 10 --delay-ms 3000`) qua đa luồng (`ThreadPoolExecutor`) tới Backend API trong khi theo dõi đồng thời RabbitMQ Management UI (`:15672`) và lệnh `kubectl get pods -n grader -w`.

Quan sát thực nghiệm cho thấy cả 10 yêu cầu `POST /api/assignments/{id}/submissions` đều được Backend tiếp nhận tức thời và trả về trạng thái `QUEUED` mà không gây nghẽn luồng HTTP. Với cấu hình `concurrency = 8` và `prefetch = 8` trên `grader-worker`, cả 10 thông điệp được nạp vào 8 luồng consumer (`unacked = 10`, `consumers = 8` trên `submission.queue`), trong khi đúng 8 Pod và 8 Job chấm bài được khởi tạo chạy song song trên cụm Kubernetes (`grading-67` đến `grading-75`), 2 bài nộp còn lại chờ đến lượt xử lý ngay khi có luồng hoàn tất. Ngay khi một Pod hoàn thành, Worker lập tức thu kết quả JSON, dọn sạch Job và ConfigMap, gửi `ACK` và tiếp nhận bài tiếp theo cho tới khi hoàn tất đủ 10/10 bài mà không thất thoát kết quả (Hình 3.3).

![Giám sát hàng đợi RabbitMQ và các Pod chấm bài song song trên Kubernetes](../screenshots/fig3_3_burst_k8s_rabbitmq.png)

**Hình 3.3.** Giám sát hàng đợi RabbitMQ (`submission.queue`) và các Pod chấm bài song song trên Kubernetes

### 3.3.2. Kiểm thử khả năng chịu lỗi khi hủy cưỡng bức Pod (*Pod-Kill Recovery*)

Kịch bản chịu lỗi được kiểm chứng qua hai tình huống thực tế trên cụm `kind` (Bảng 3.4):

- Sự cố nhất thời (hủy cưỡng bức Pod đang chạy): khi Pod `grading-<subId>-<runId>-xxxx` đang ở trạng thái `Running`, thực thi lệnh `kubectl delete pod -n grader -l role=student-grader --force --grace-period=0`. `KubernetesJobService` phát hiện Job không đạt `succeeded > 0` (và không phải `DeadlineExceeded` hay `OOMKilled`) nên ném `RuntimeException`. `SubmissionConsumer` giữ `GradingRun = RUNNING` để Spring AMQP Retry tự động chạy lại sau 2 giây, dọn sạch tài nguyên cũ và tạo Pod mới chấm bài thành công, đẩy kết quả cuối cùng qua WebSocket.
- Sự cố hạ tầng kéo dài (cạn 3 lần retry): khi sự cố cụm K8s không phục hồi sau 3 lần thử lại, RabbitMQ định tuyến thông điệp qua `submission.dlx` vào `submission.dlq`. Hàm `handleDeadLetter()` ghi nhận chính xác `Submission.status = SYSTEM_ERROR`, `GradingRun.status = FAILED` và phát thông báo `SYSTEM_ERROR` tới giao diện sinh viên, đồng thời không làm treo hàng đợi chính.

**Bảng 3.4.** Kết quả kiểm thử nộp bài đồng thời (RabbitMQ `concurrency=8`) và kịch bản chịu lỗi Pod-Kill

| Mã kịch bản | Tình huống kiểm thử | Hành vi hệ thống ghi nhận | Trạng thái |
| :--- | :--- | :--- | :--- |
| FT-01 | Bắn tải 10 bài nộp Java đồng thời (`burst_submit.py --count 10 --delay-ms 3000`) | Backend trả `QUEUED` tức thời; tối đa 8 Pod chạy song song, 2 bài chờ trong `submission.queue`; hoàn tất 10/10 bài, 0 bài mất kết quả | Đạt |
| FT-02 | Hủy cưỡng bức Pod đang chấm (`kubectl delete pod --force --grace-period=0`) | Worker giữ `RUNNING`, Spring AMQP tự thử lại sau 2s, dọn Job/ConfigMap cũ lũy đẳng, khởi tạo Pod mới và trả Verdict chính xác | Đạt |
| FT-03 | Mã sinh viên gây `COMPILE_ERROR` / `WRONG_ANSWER` / `TLE` / `MLE` | Phân loại thuộc lỗi nghiệp vụ (`GradingException` / Verdict bình thường), lưu DB, đẩy WebSocket và `ACK` ngay (không retry) | Đạt |
| FT-04 | Lỗi hạ tầng K8s kéo dài vượt quá 3 lần retry | Thông điệp chuyển sang `submission.dlq`, `handleDeadLetter()` cập nhật `SYSTEM_ERROR` + `GradingRun = FAILED` và thông báo qua WS | Đạt |

---

## 3.4. Kết quả kiểm thử bảo mật cô lập Sandbox (8 kịch bản tự động)

Để cung cấp bằng chứng trực quan thay vì chỉ hiển thị trạng thái lỗi chung chung, đề tài đã xây dựng công cụ kiểm thử bảo mật tự động `docs/seed/security_demo.py` (kèm đoạn thăm dò Web UI Probe chạy trực tiếp trên giao diện sinh viên). Công cụ gửi tuần tự 8 kịch bản tấn công qua luồng API thật (`Backend → RabbitMQ → Worker → K8s Pod`), tự động đối chiếu A/B khả năng kết nối mạng từ máy chủ Host so với bên trong Pod chấm bài dưới chính sách Kubernetes và Calico. Kết quả xác minh của toàn bộ 8 kịch bản được tổng hợp tại Bảng 3.5, minh họa trực quan tại Hình 3.4 và Hình 3.5.

**Bảng 3.5.** Tổng hợp kết quả kiểm thử 8 kịch bản bảo mật cô lập Sandbox (`security_demo.py`)

| Mã kịch bản | Mục tiêu tấn công thử nghiệm | Chính sách phòng thủ áp dụng | Bằng chứng chặn ghi nhận từ Sandbox | Đánh giá |
| :--- | :--- | :--- | :--- | :--- |
| `identity` | Kiểm tra quyền `root` và Linux capabilities | `runAsNonRoot: true`, `UID/GID 1000`, `allowPrivilegeEscalation: false`, `capabilities.drop: [ALL]` | `uid=1000, gid=1000`, `CapEff: 0000000000000000`, `NoNewPrivs: 1` | An toàn |
| `rootfs` | Ghi tệp `/app/hacked.txt` vào hệ thống tệp gốc | `readOnlyRootFilesystem: true` + `UID 1000` | `OSError: [Errno 30] Read-only file system: '/app/hacked.txt'` | An toàn |
| `internet` | Mở kết nối TCP ra Internet (`1.1.1.1:443`) | Calico `NetworkPolicy` `deny-all-grader-traffic` (`Egress: DENY ALL`) | Máy Host `REACHABLE`; trong Pod bị chặn (`TimeoutError: timed out`) | An toàn |
| `internal` | Quét mạng nội bộ cụm / CoreDNS (`10.96.0.10:53`) | Calico `NetworkPolicy` (`Ingress & Egress: DENY ALL`) | Bị chặn hoàn toàn (`TimeoutError: timed out`), không chạm được DB/MQ/DNS | An toàn |
| `disk` | Ghi 60 MiB tệp rác vào `/tmp/disk_bomb.bin` | `emptyDir /tmp` (`sizeLimit: 50Mi`) + `ephemeral-storage: 100Mi` | Bị dừng ở ngưỡng ~50 MiB (`No space left on device`) hoặc chấm dứt Pod | An toàn |
| `memory` | Cấp phát 300–1024 MiB bộ nhớ (`Memory Bomb`) | `limits.memory: 512Mi` (`OOMKilled`) + `memoryLimitKib` | Kết thúc tiến trình/container, trả Verdict `MEMORY_LIMIT_EXCEEDED` | An toàn |
| `output` | In tràn > `1.000.000` ký tự ra `stdout` | `grader-runner` giới hạn `maxOutputCharacters = 1,000,000` | Cắt luồng đọc và dừng tiến trình, trả Verdict `OUTPUT_LIMIT_EXCEEDED` | An toàn |
| `timeout` | Vòng lặp vô hạn (`while True: pass`) | `timeLimitMs` + `limits.cpu: 1000m` + `activeDeadlineSeconds: 30s` | Hủy toàn bộ cây tiến trình, trả Verdict `TIME_LIMIT_EXCEEDED` | An toàn |

![Kết quả kiểm thử bảo mật tự động Sandbox — Phần 1: Kịch bản 1 đến 4](../screenshots/fig3_4_security_demo_part1.png)

**Hình 3.4.** Kết quả kiểm thử bảo mật Sandbox phần 1: cô lập quyền, hệ thống tệp gốc và mạng (`security_demo.py`, kịch bản 1–4)

![Kết quả kiểm thử bảo mật tự động Sandbox — Phần 2: Kịch bản 5 đến 8 và bảng tổng kết](../screenshots/fig3_5_security_demo_part2.png)

**Hình 3.5.** Kết quả kiểm thử bảo mật Sandbox phần 2: giới hạn tài nguyên và tổng kết 8/8 kịch bản (`security_demo.py`, kịch bản 5–8)

---

## 3.5. Đánh giá ưu điểm, hạn chế và thảo luận

### 3.5.1. Ưu điểm nổi bật

- Tách bạch hoàn toàn luồng web và luồng chấm bài: nhờ tổ hợp RabbitMQ (`concurrency = 8`, `prefetch = 8`) và `grader-worker` độc lập, hệ thống hấp thụ mượt mà các đợt nộp bài đồng thời mà không ảnh hưởng độ phản hồi của giao diện web hay làm mất bài nộp, đáp ứng đúng khuyến nghị kiến trúc chống nghẽn cổ chai của các khảo sát hệ thống Online Judge hiện đại [1],[7].
- Mức độ cô lập Sandbox thực chất và có thể kiểm chứng trực tiếp: việc kết hợp Calico `NetworkPolicy` chặn toàn bộ mạng, chạy hoàn toàn ở chế độ không đặc quyền (*non-privileged*), không lưu bất kỳ thông tin kết nối DB/MQ nào trong `grader-runner`, cùng 11 chính sách bảo mật tầng Kubernetes tạo thành lớp phòng thủ chiều sâu vượt trội so với mô hình chạy tiến trình cục bộ hoặc container đặc quyền [5],[9].
- Kiến trúc đa ngôn ngữ mở rộng thuận lợi: tách riêng `grader-runner` giúp việc bổ sung ngôn ngữ lập trình mới (như C/C++, Go, Rust) chỉ cần cập nhật Dockerfile và nhánh thực thi trong `GradingService` của runner mà không ảnh hưởng kiến trúc Backend hay hàng đợi, đồng thời vẫn duy trì đầy đủ tính năng học vụ mà các hệ thống thuần thi đấu như DOMjudge hay dịch vụ API như Judge0 chưa tập trung [1],[2].

### 3.5.2. Hạn chế và thảo luận kỹ thuật

Bên cạnh các kết quả đạt được, quá trình thực nghiệm cũng chỉ ra những đánh đổi kỹ thuật cần nhìn nhận khách quan khi đối chiếu với các chuẩn mực triển khai thực tế:

- Chi phí khởi tạo Pod (*Cold-Start Overhead*): việc tạo mới hoàn toàn một `ConfigMap`, `Kubernetes Job` và `Ephemeral Pod` cho mỗi bài nộp mang lại độ cô lập sạch tuyệt đối nhưng phát sinh độ trễ khởi tạo Pod lớn hơn đáng kể so với mô hình tái sử dụng tiến trình cục bộ hoặc sandbox trực tiếp như *Isolate* [4],[6]. Với các kỳ thi quy mô hàng trăm sinh viên cùng lúc, cần cân nhắc tối ưu cụm hoặc áp dụng cơ chế *Warm Pod Pool*.
- Giới hạn bảo mật container dùng chung nhân (*Shared Kernel*): mô hình hiện tại đạt mức phòng thủ chiều sâu tốt cho môi trường nghiên cứu và giảng dạy đại học, nhưng chưa thể khẳng định an toàn tuyệt đối ở cấp sản xuất quy mô lớn vì các container vẫn chia sẻ chung nhân Linux của máy chủ host [5],[9]. Để nâng chuẩn bảo mật sản xuất cần bổ sung `automountServiceAccountToken: false`, `seccompProfile: RuntimeDefault`, giới hạn số tiến trình chống fork bomb (`podPidsLimit`) ở cấp kubelet và chuyển sang runtime cô lập nhân như gVisor hoặc Kata Containers.
- Hoàn thiện vòng đời phiên đăng nhập và giám sát: cơ chế JWT hiện sử dụng *Stateless Access Token* 15 phút và xóa phiên khi hết hạn trên Frontend [8]; quy trình xoay vòng *Refresh Token* tự động cũng như hệ thống giám sát tập trung (Prometheus/Grafana) cần được bổ sung trong giai đoạn tiếp theo.

---

## 3.6. Tổng kết chương 3

Chương 3 đã trình bày kết quả cài đặt hoàn chỉnh hệ thống Grader-RS trên cả 4 mô-đun (`grader-backend`, `grader-worker`, `grader-runner`, `frontend`) cùng hạ tầng Docker Compose và Kubernetes `kind` kèm Calico CNI. Các kết quả kiểm thử đơn vị, tích hợp Postman E2E, xác minh 7 trạng thái chấm bài trên Java 21 và Python 3, kiểm thử tải đồng thời, kiểm thử phục hồi sự cố Pod-Kill và kiểm thử tự động 8 kịch bản bảo mật Sandbox đã khẳng định tính khả thi, độ ổn định và mức độ an toàn của kiến trúc đề xuất, đồng thời chỉ rõ các giới hạn kỹ thuật cần tiếp tục tối ưu.

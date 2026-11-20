# CHƯƠNG 1. CƠ SỞ LÝ THUYẾT VÀ PHẠM VI NGHIÊN CỨU

## 1.1. Tổng quan về hệ thống chấm điểm mã nguồn tự động và nghiên cứu liên quan

### 1.1.1. Khái niệm và thách thức kỹ thuật của hệ thống chấm bài tự động

Hệ thống chấm điểm mã nguồn tự động (*Automated Source Code Grading System* hay *Online Judge*) là phần mềm tiếp nhận mã nguồn do người học nộp thông qua giao diện web hoặc giao diện lập trình ứng dụng (API), sau đó tự động biên dịch (đối với ngôn ngữ biên dịch như Java, C/C++) hoặc thông dịch (đối với Python), thực thi chương trình lần lượt với tập bộ kiểm thử (*Test Cases*) đầu vào/đầu ra định sẵn và đối chiếu kết quả để kết luận trạng thái (*Verdict*) cùng điểm số cuối cùng [1],[2].

Trong bối cảnh giáo dục đại học, hệ thống Auto-Grader phục vụ đồng thời hai mục đích: hỗ trợ luyện tập thường xuyên (cung cấp phản hồi nhanh thông qua *Public Test Cases* để sinh viên tự gỡ lỗi) và hỗ trợ đánh giá khách quan trong các bài thực hành, bài thi lập trình (thông qua *Hidden Test Cases* được giữ bí mật nhằm ngăn gian lận hoặc lập trình cứng theo dữ liệu mẫu) [2],[3]. Khác với các ứng dụng web quản lý thông tin thông thường chỉ xử lý thao tác đọc/ghi dữ liệu có cấu trúc, một hệ thống chấm bài tự động phải đối mặt với ba thách thức kỹ thuật đặc thù:

- Tính bất định và nguy cơ mất an toàn của mã nguồn đầu vào: hệ thống buộc phải thực thi mã nguồn do người dùng bên ngoài cung cấp. Mã nguồn này luôn được xem là không đáng tin cậy (*untrusted code*) vì có thể gây ra vòng lặp vô hạn (*Infinite Loop*), tiêu thụ toàn bộ bộ nhớ (*Memory Bomb*), tạo lượng đầu ra khổng lồ (*Output Flood*), ghi đầy đĩa (*Disk Fill*), truy cập tệp nhạy cảm hoặc mở kết nối mạng tới cơ sở dữ liệu nội bộ và Internet [4],[5],[9].
- Tính đột biến của lưu lượng nộp bài (*Bursty Workload*): nhu cầu chấm bài không phân bố đều theo thời gian mà thường tập trung đột biến trước thời điểm đóng bài tập hoặc trong giờ thi trực tuyến. Việc biên dịch và chạy hàng chục bộ kiểm thử tiêu tốn nhiều CPU và thời gian chờ, do đó nếu thực hiện trực tiếp trong luồng xử lý HTTP sẽ nhanh chóng làm cạn kiệt luồng của máy chủ web và gây lỗi quá thời gian chờ (*Timeout*) [1],[7].
- Yêu cầu đo đạc chính xác và minh bạch trạng thái: hệ thống cần phân loại rạch ròi giữa lỗi thuật toán của sinh viên (`WRONG_ANSWER`, `COMPILE_ERROR`, `RUNTIME_ERROR`, `TIME_LIMIT_EXCEEDED`, `MEMORY_LIMIT_EXCEEDED`, `OUTPUT_LIMIT_EXCEEDED`) với lỗi hạ tầng (`SYSTEM_ERROR`), đồng thời đo được thời gian thực thi và bộ nhớ đỉnh cho từng bộ kiểm thử [1],[2].

### 1.1.2. Lược khảo các nghiên cứu và hệ thống liên quan

Bài toán chấm điểm lập trình tự động đã được cộng đồng nghiên cứu giáo dục khoa học máy tính và lập trình thi đấu quan tâm rộng rãi trong hơn hai thập kỷ qua. Ihantola và cộng sự [3] thực hiện khảo sát có hệ thống về các nền tảng đánh giá bài tập lập trình tự động trong giáo dục đại học, chỉ ra rằng khả năng cô lập môi trường thực thi (*sandboxing*), mở rộng đa ngôn ngữ và tách bạch bộ kiểm thử công khai/ẩn là những yếu tố quyết định tính bền vững của hệ thống khi triển khai cho lớp học đông sinh viên. Mở rộng hướng khảo sát này, Wąsik và cộng sự [1] phân loại kiến trúc các hệ thống Online Judge hiện đại theo vòng đời xử lý bài nộp, nhấn mạnh tầm quan trọng của cơ chế hàng đợi bất đồng bộ để tách tầng giao tiếp người dùng khỏi tầng biên dịch – chấm điểm. Gần đây hơn, tổng quan của Paiva và cộng sự [2] khẳng định xu hướng chuyển dịch từ các trình chấm cài đặt cứng trên máy chủ đơn lẻ sang kiến trúc dựa trên container hóa và điều phối đám mây nhằm tăng tính di động, chuẩn hóa môi trường chạy và đơn giản hóa việc mở rộng quy mô.

Về bài toán cô lập mã nguồn không đáng tin cậy, Mareš và Blackham [4] đã giới thiệu công cụ *Isolate* — bộ sandbox sử dụng trực tiếp Linux namespaces và control groups (cgroups) nhằm áp đặt giới hạn chặt về thời gian CPU, bộ nhớ, tiến trình con và quyền truy cập hệ thống tệp trong các kỳ thi tin học quốc tế. Tuy nhiên, như Sultan và cộng sự [5] phân tích trong nghiên cứu tổng quan về bảo mật container, việc chỉ dựa vào cơ chế cô lập mức tiến trình hoặc container đơn lẻ mà thiếu các lớp phòng thủ bổ sung (như chính sách mạng mặc định chặn, hệ thống tệp gốc chỉ đọc, gỡ bỏ Linux capabilities và tách biệt đặc quyền quản trị) vẫn để lại bề mặt tấn công đáng kể đối với hạ tầng máy chủ. Ở góc độ điều phối phân tán, Burns và cộng sự [6] đã chứng minh mô hình điều phối container khai báo (*declarative orchestration*) trên Kubernetes giúp chuẩn hóa vòng đời tài nguyên, tự động cô lập lỗi và mở rộng đàn hồi cho các tác vụ ngắn hạn (*batch/ephemeral jobs*).

Trên thực tế triển khai, nhiều hệ thống mã nguồn mở tiêu biểu đã được ứng dụng rộng rãi nhưng vẫn tồn tại những giới hạn nhất định khi áp dụng trực tiếp vào bối cảnh giảng dạy học phần đại học. DOMjudge và DMOJ nổi bật trong lập trình thi đấu (ICPC/OI) nhờ sử dụng sandbox cấp nhân Linux (`cgroups`/seccomp) có độ trễ thấp, song việc triển khai phân tán đòi hỏi cấu hình máy chủ chấm (`judgehost`) thủ công, ít tích hợp sẵn quy trình quản lý lớp học – khóa học – xuất điểm theo vai trò học vụ [1]. Judge0 cung cấp REST API chấm mã đa ngôn ngữ dựa trên `Isolate` bên trong Docker container nhưng thường yêu cầu chạy container ở chế độ đặc quyền (`privileged: true`) để tạo nested namespaces, làm tăng rủi ro bảo mật nếu kẻ tấn công thoát khỏi sandbox, đồng thời không cung cấp sẵn giao diện quản lý học vụ hoàn chỉnh [5]. Bảng 1.1 tổng hợp so sánh các hệ thống tiêu biểu trên và định vị khoảng trống thiết kế mà Grader-RS hướng tới giải quyết.

**Bảng 1.1.** So sánh một số hệ thống chấm điểm mã nguồn tự động tiêu biểu và đề xuất của đề tài

| Tiêu chí so sánh | DOMjudge | Judge0 (CE) | DMOJ | Grader-RS (Đề tài đề xuất) |
| :--- | :--- | :--- | :--- | :--- |
| Mục tiêu ứng dụng chính | Thi lập trình ICPC/OI | Dịch vụ REST API chấm mã nhúng | Cộng đồng luyện thi & kỳ thi | Giảng dạy, thực hành & kiểm tra học phần đại học |
| Cơ chế cô lập thực thi | `cgroups` + `chroot` trên máy chủ chấm | `Isolate` trong container (thường cần `privileged`) | `cptbox` (ptrace / seccomp) trên judge node | Kubernetes Ephemeral Job + `SecurityContext` + Calico `DENY ALL` (không cần `privileged`) |
| Điều phối & mở rộng tác vụ | Polling từ các máy `judgehost` | Redis + Sidekiq worker nội bộ | Kết nối TCP trực tiếp tới judge server | RabbitMQ (AMQP, Retry + DLQ) + Kubernetes API (Fabric8) |
| Phản hồi thời gian thực | Polling / tải lại định kỳ | Polling / Webhook | WebSocket | STOMP WebSocket đẩy từng pha `QUEUED` → `RUNNING` → Verdict |
| Quản lý học vụ (Khóa học, RBAC, CSV) | Hạn chế (tập trung kỳ thi) | - | Hạn chế | Đầy đủ 3 vai trò (`ADMIN`, `LECTURER`, `STUDENT`), tách Public/Hidden, xuất CSV |

*Chú thích: Dấu “-” biểu thị hệ thống không cung cấp trực tiếp tính năng tương ứng ở cấu hình chuẩn (cần phát triển ứng dụng ngoài tích hợp qua API).*

Từ đối chiếu tại Bảng 1.1 có thể thấy khoảng trống rõ ràng cho một nền tảng chấm bài học vụ kết hợp đồng thời ba yếu tố: (i) quản trị khóa học và kiểm thử Public/Hidden đầy đủ cho bậc đại học; (ii) tách lớp phân phối tác vụ chịu lỗi qua hàng đợi AMQP và cập nhật trạng thái tức thời qua STOMP WebSocket; và (iii) cô lập thực thi mã nguồn hoàn toàn không đặc quyền (*non-privileged*) bằng Kubernetes Ephemeral Pod kết hợp Calico NetworkPolicy theo chuẩn phòng thủ chiều sâu.

---

## 1.2. Kiến trúc phân tán, hàng đợi bất đồng bộ và giao tiếp thời gian thực

### 1.2.1. Tách lớp xử lý bằng hàng đợi thông điệp (Message Queue) và giao thức AMQP

Để giải quyết bài toán nghẽn tải khi nhiều bài nộp đến cùng lúc, mô hình kiến trúc hướng sự kiện bất đồng bộ (*Asynchronous Event-Driven Architecture*) sử dụng hàng đợi thông điệp (*Message Broker*) như RabbitMQ là giải pháp phù hợp trong thiết kế hệ thống dữ liệu cường độ cao [7]. Giao thức AMQP (*Advanced Message Queuing Protocol*) định nghĩa cơ chế định tuyến linh hoạt qua các thành phần *Exchange*, *Queue* và *Binding*, mang lại ba đặc tính quan trọng cho hệ thống chấm bài [12]:

- Điều tiết tải (*Load Leveling & Backpressure*): tầng ứng dụng web (*Producer*) chỉ cần lưu bài nộp vào cơ sở dữ liệu với trạng thái `QUEUED`, đẩy một thông điệp gọn nhẹ (`submissionId`, `gradingRunId`) vào hàng đợi và trả phản hồi ngay cho người dùng. Phía tiêu thụ (*Consumer / Worker*) sử dụng tham số `prefetch` và số luồng xử lý đồng thời cố định (`concurrency`) để chỉ lấy số lượng bài vừa đủ năng lực cụm thực thi; các bài nộp dư thừa được giữ an toàn trong hàng đợi chờ đến lượt [12].
- Độ tin cậy nhờ xác nhận thông điệp (*Consumer Acknowledgement*): thông điệp chỉ được xóa khỏi hàng đợi sau khi Worker hoàn tất chấm bài và lưu kết quả thành công. Nếu Worker gặp sự cố giữa chừng trước khi gửi tín hiệu xác nhận (`ACK`), thông điệp không bị thất thoát [12].
- Cơ chế thử lại (*Retry*) và hàng đợi thư chết (*Dead-Letter Exchange / Queue – DLX/DLQ*): khi gặp lỗi hạ tầng nhất thời (như Pod chấm bài bị hủy đột ngột hoặc gián đoạn kết nối API cụm), lớp tiêu thụ có thể tự động thử lại theo số lần định sẵn. Nếu vượt quá ngưỡng thử lại và cấu hình không tự động đưa lại về đầu hàng đợi (`default-requeue-rejected = false`), RabbitMQ sẽ chuyển thông điệp sang *Dead-Letter Queue* để xử lý hậu kiểm (chuyển trạng thái sang `SYSTEM_ERROR`) mà không gây vòng lặp lỗi vô hạn làm tắc hàng đợi chính [7],[12].

### 1.2.2. Giao tiếp hai chiều thời gian thực với WebSocket và STOMP

Vì quá trình chấm bài diễn ra bất đồng bộ ở tầng nền, nếu trình duyệt sử dụng cơ chế hỏi định kỳ (*HTTP Polling*) sẽ tạo ra nhiều yêu cầu dư thừa khi có đông sinh viên theo dõi kết quả. WebSocket thiết lập kết nối TCP song công bền vững giữa trình duyệt và máy chủ, trong khi STOMP (*Simple Text Oriented Messaging Protocol*) cung cấp ngữ nghĩa xuất bản/đăng ký (*Publish/Subscribe*) theo chủ đề (*Topic*, ví dụ `/topic/submissions/{id}`) được tích hợp sẵn trong Spring WebSocket [13]. Khi Worker cập nhật trạng thái từ `QUEUED` sang `RUNNING` và kết luận cuối cùng, sự kiện được chuyển ngược về Backend qua hàng đợi trạng thái và đẩy tức thời tới đúng trình duyệt đang theo dõi.

---

## 1.3. Cơ chế cô lập tiến trình trên Container và nền tảng Kubernetes

### 1.3.1. Hạn chế của mô hình chạy cục bộ trong một Container duy nhất

Ở các nguyên mẫu đơn giản, mã nguồn sinh viên thường được biên dịch và chạy trực tiếp qua tiến trình con (`ProcessBuilder` / `exec()`) ngay bên trong container của dịch vụ `grader-worker` [16]. Cách tiếp cận này tiềm ẩn bán kính ảnh hưởng (*blast radius*) rất lớn: tiến trình chấm bài chia sẻ chung không gian bộ nhớ, CPU, hệ thống tệp và đặc biệt là ngăn xếp mạng với ứng dụng worker [5]. Một bài nộp gây tràn bộ nhớ hoặc mở kết nối tới chuỗi kết nối cơ sở dữ liệu/RabbitMQ có thể làm gián đoạn toàn bộ dịch vụ chấm bài hoặc làm lộ thông tin nhạy cảm [9]. Sự khác biệt giữa mô hình đơn container và mô hình điều phối cô lập trên Kubernetes được minh họa tại Hình 1.1.

![So sánh kiến trúc đơn container và điều phối Kubernetes](../../architecture/04_single_container_vs_k8s.png)

**Hình 1.1.** So sánh kiến trúc thực thi đơn container (`Single-Container`) và điều phối Kubernetes

### 1.3.2. Cô lập nhiều lớp bằng Kubernetes Job, Pod Security và Calico NetworkPolicy

Kubernetes cung cấp nền tảng điều phối container chuẩn công nghiệp dựa trên hai cơ chế nền tảng của nhân Linux là Namespaces (cô lập góc nhìn về PID, mạng, mount, IPC, UTS) và cgroups (áp đặt hạn mức cứng về CPU, bộ nhớ và lưu trữ) [5],[6],[10],[16]. Đối với bài toán chấm bài tự động, tài nguyên Kubernetes Job kết hợp Ephemeral Pod đặc biệt phù hợp vì mỗi bài nộp được chạy trong một Pod sinh ra dùng một lần rồi hủy sạch sau khi hoàn tất [10].

Để thu hẹp tối đa bề mặt tấn công theo khuyến nghị phòng thủ chiều sâu (*Defense-in-Depth*) của OWASP cho khối lượng công việc không đáng tin cậy [5],[9], Kubernetes cho phép kết hợp đồng thời các cơ chế kiểm soát cấp hạ tầng [10]:

- Kiểm soát danh tính và đặc quyền (*Pod & Container SecurityContext*): bắt buộc thực thi dưới người dùng không có quyền quản trị (`runAsNonRoot: true`, `UID/GID 1000`), khóa leo thang đặc quyền (`allowPrivilegeEscalation: false`), gỡ bỏ toàn bộ năng lực nhân Linux (`capabilities.drop: ["ALL"]`) và gắn hệ thống tệp gốc ở chế độ chỉ đọc (`readOnlyRootFilesystem: true`) [9],[10].
- Hạn mức tài nguyên cứng (*Resource Quotas & Limits*): quy định `limits.cpu`, `limits.memory`, `limits.ephemeral-storage`, giới hạn dung lượng thư mục tạm `emptyDir` và giới hạn thời gian sống tối đa của Job (`activeDeadlineSeconds`). Khi container vượt trần bộ nhớ, nhân Linux kích hoạt `OOMKilled` để chấm dứt ngay lập tức mà không ảnh hưởng đến các Pod khác trên cùng nút [10].
- Cô lập mạng tuyệt đối bằng Calico CNI và `NetworkPolicy`: ở cấu hình mặc định, các Pod trong cụm Kubernetes có thể giao tiếp tự do với nhau và truy cập ra ngoài. Khi triển khai cụm kèm plugin mạng Calico CNI [11], tài nguyên `NetworkPolicy` với danh sách `policyTypes: ["Ingress", "Egress"]` và không khai báo luật cho phép nào sẽ áp đặt chính sách chặn mặc định toàn bộ lưu lượng vào/ra (`DENY ALL`) cho các Pod mang nhãn chấm bài (`role=student-grader`), ngăn triệt để việc truy cập Internet, CoreDNS nội bộ, PostgreSQL hay RabbitMQ [10],[11].

Các hướng tiếp cận cô lập mã nguồn không đáng tin cậy phổ biến hiện nay được so sánh chi tiết tại Bảng 1.2.

**Bảng 1.2.** So sánh các hướng tiếp cận cô lập mã nguồn không đáng tin cậy

| Tiêu chí đánh giá | Chạy tiến trình con trong `grader-worker` | Container Docker rời rạc (`docker exec`) | Kubernetes Ephemeral Job + Calico CNI (Đề tài chọn) | Máy ảo riêng / MicroVM (Kata, Firecracker) |
| :--- | :--- | :--- | :--- | :--- |
| Cô lập mạng theo từng bài nộp | Không | Hạn chế, cấu hình thủ công | Tốt (`NetworkPolicy` DENY ALL tự động) | Rất tốt |
| Hạn mức CPU / RAM / Disk | Khó kiểm soát chặt ở mức tiến trình | Có (qua cgroups Docker) | Tốt, chuẩn hóa khai báo & bắt sự kiện `OOMKilled` | Rất tốt |
| Cô lập nhân hệ điều hành (Kernel) | Dùng chung nhân host | Dùng chung nhân host | Dùng chung nhân host (có thể nâng cấp gVisor/Kata) | Tách nhân hoàn toàn |
| Bán kính ảnh hưởng khi gặp mã độc | Rất cao (lộ DB/MQ, sập worker) | Trung bình | Thấp (Pod không chứa thông tin kết nối DB/MQ) | Rất thấp |
| Độ phức tạp triển khai & độ trễ | Rất thấp | Trung bình | Hợp lý, hỗ trợ mở rộng đa nút tiêu chuẩn | Cao, đòi hỏi phần cứng ảo hóa lồng nhau |

---

## 1.4. Các công nghệ nền tảng sử dụng trong đề tài

Hệ thống Grader-RS được xây dựng từ các công nghệ mã nguồn mở hiện đại gồm Spring Boot 4 [13], Fabric8 Kubernetes Java Client [14], PostgreSQL 16 [15], RabbitMQ 4 [12], Docker [16], Kubernetes cùng Calico CNI [10],[11] và React 19 [18] kết hợp công cụ đóng gói Vite 6 [19]. Chi tiết ngăn xếp công nghệ được tổng hợp trong Bảng 1.3.

**Bảng 1.3.** Tổng hợp ngăn xếp công nghệ và phiên bản sử dụng trong hệ thống Grader-RS

| Tầng hệ thống | Công nghệ / Thư viện | Phiên bản áp dụng | Vai trò chính |
| :--- | :--- | :--- | :--- |
| Giao diện người dùng (Frontend) | React, TypeScript, Vite, `@stomp/stompjs`, Nginx | React 19.0, TS 5.7, Vite 6.0, STOMP 7.5 | Ứng dụng SPA phục vụ Sinh viên, Giảng viên, Quản trị viên; nhận kết quả chấm thời gian thực |
| Dịch vụ API (Backend) | Spring Boot, Java, Spring Security, JJWT, Spring WebSocket, Spring AMQP, Spring Data JPA | Spring Boot 4.1.1, Java 21, JJWT 0.12.6 | Cung cấp REST API, xác thực JWT không trạng thái, phân quyền RBAC, đẩy tác vụ sang RabbitMQ và push WebSocket |
| Hàng đợi thông điệp | RabbitMQ (`rabbitmq:4-management`) | RabbitMQ 4 | Quản lý hàng đợi `submission.queue`, `submission.dlq` (DLX) và `submission.status.queue` |
| Cơ sở dữ liệu | PostgreSQL (`postgres:16.15-alpine3.24`) | PostgreSQL 16 | Lưu trữ bền vững 8 thực thể nghiệp vụ và bảng ngôn ngữ cho phép |
| Điều phối chấm bài (Worker) | Spring Boot, Java, Fabric8 Kubernetes Client | Spring Boot 4.1.1, Java 21, Fabric8 8.0.0 | Tiêu thụ 8 luồng song song, áp dụng `NetworkPolicy`, tạo `ConfigMap` & `K8s Job`, xử lý retry/DLQ |
| Môi trường thực thi (Sandbox) | Kubernetes (`kind`), Calico CNI, Docker (`eclipse-temurin:21-jdk-alpine`, Python 3, GNU `time`) | K8s `kind`, Java 21, Python 3 | Biên dịch, chạy từng test case, đo thời gian & bộ nhớ đỉnh (`/usr/bin/time -f "%M"`) trong Pod cô lập hoàn toàn |

---

## 1.5. Đối tượng, phạm vi và giới hạn nghiên cứu

### 1.5.1. Đối tượng nghiên cứu

Đối tượng nghiên cứu của đề tài là kiến trúc phân phối bài nộp bất đồng bộ, cơ chế điều phối tác vụ trên cụm Kubernetes thông qua Fabric8 Kubernetes Client [14], các chính sách bảo mật cô lập môi trường thực thi mã nguồn sinh viên và quy trình đồng bộ trạng thái chấm bài theo thời gian thực.

### 1.5.2. Phạm vi nghiên cứu

- Phạm vi nghiệp vụ: phục vụ đầy đủ 3 vai trò người dùng trong môi trường giảng dạy lập trình đại học gồm Sinh viên (`STUDENT`), Giảng viên (`LECTURER`) và Quản trị viên (`ADMIN`). Hệ thống hỗ trợ quản lý khóa học, phân công thành viên (bao gồm nhập danh sách sinh viên), vòng đời bài tập (`DRAFT` → `PUBLISHED` → `CLOSED`), tách biệt *Public* và *Hidden Test Cases*, giới hạn số lượt nộp, chấm lại bài (*Regrade* thông qua `GradingRun`), bảng xếp hạng khóa học và xuất bảng điểm CSV.
- Phạm vi ngôn ngữ lập trình: hệ thống hỗ trợ kiến trúc đa ngôn ngữ và đã cài đặt hoàn chỉnh hai ngôn ngữ phổ biến nhất trong giảng dạy là Java 21 (biên dịch bằng `javac`, thực thi trên máy ảo Java – JVM) và Python 3 (thông dịch bằng `python3`), với kiến trúc `grader-runner` cho phép mở rộng thêm ngôn ngữ mới mà không cần sửa đổi tầng Backend hay Worker.
- Phạm vi hạ tầng và kiểm thử: triển khai đồng bộ Backend, PostgreSQL, RabbitMQ, Frontend qua Docker Compose [16] kết hợp cụm Kubernetes `kind` tắt CNI mặc định để tích hợp Calico CNI [11],[17]. Trọng tâm kiểm chứng gồm: 7 trạng thái chấm bài tiêu chuẩn, tải đồng thời với 8 luồng tiêu thụ song song, phục hồi sự cố hủy Pod (*Pod-Kill Recovery*) và 8 kịch bản kiểm thử bảo mật Sandbox tự động.

### 1.5.3. Giới hạn của đề tài

Nhằm tập trung nguồn lực vào chiều sâu kiến trúc phân tán và cô lập an toàn trong khuôn khổ Đồ án Công nghệ Thông tin 4, hệ thống đặt ra một số giới hạn rõ ràng:

- Cụm Kubernetes thử nghiệm chạy trên môi trường `kind` cục bộ [17] thay vì cụm sản xuất đa máy chủ vật lý (*multi-node bare-metal/cloud*); chưa tích hợp tự động co giãn số lượng Worker theo độ dài hàng đợi (KEDA).
- Môi trường Sandbox đạt mức phòng thủ chiều sâu ở cấp độ container/Kubernetes nhưng các container vẫn dùng chung nhân Linux của máy chủ host; chưa triển khai runtime cô lập nhân chuyên biệt như gVisor hoặc Kata Containers và chưa cấu hình bộ lọc syscall `seccompProfile` tùy chỉnh hoặc giới hạn `podPidsLimit` ở cấp kubelet [5],[9].
- Cơ chế xác thực hiện hoàn thiện *Stateless Access Token JWT* [8]; quy trình xoay vòng *Refresh Token* tự động và phát hiện đạo văn mã nguồn (*Plagiarism Detection*) được xếp vào hướng phát triển tiếp theo cho đồ án tốt nghiệp.

---

## 1.6. Tổng kết chương 1

Chương 1 đã trình bày tổng quan về bài toán chấm điểm mã nguồn tự động, lược khảo các công trình nghiên cứu và hệ thống tiêu biểu (DOMjudge, Judge0, DMOJ) nhằm làm rõ khoảng trống thiết kế cũng như các thách thức về lưu lượng đột biến và an toàn thực thi mã nguồn không đáng tin cậy. Trên cơ sở so sánh các hướng tiếp cận cô lập tiến trình, chương đã luận giải việc lựa chọn tổ hợp RabbitMQ, STOMP WebSocket và cụm Kubernetes tích hợp Calico CNI làm nền tảng kỹ thuật cho hệ thống Grader-RS, đồng thời xác định tường minh ngăn xếp công nghệ, phạm vi và giới hạn nghiên cứu của đề tài.

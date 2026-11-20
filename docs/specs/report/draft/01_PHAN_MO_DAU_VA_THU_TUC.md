# PHẦN MỞ ĐẦU VÀ CÁC TRANG THỦ TỤC BÁO CÁO ĐỒ ÁN 4

---

## TRANG BÌA CHÍNH

TRƯỜNG ĐẠI HỌC KỸ THUẬT – CÔNG NGHỆ CẦN THƠ
**KHOA CÔNG NGHỆ THÔNG TIN**

*(Logo CTUT 3,5 cm × 3,5 cm)*

**ĐỒ ÁN CÔNG NGHỆ THÔNG TIN 4**
**Ngành: Công nghệ thông tin**

**XÂY DỰNG HỆ THỐNG PHÂN PHỐI VÀ CHẤM ĐIỂM MÃ NGUỒN TỰ ĐỘNG ĐA NGÔN NGỮ, TÍCH HỢP CƠ CHẾ CÔ LẬP AN TOÀN TRÊN NỀN TẢNG KUBERNETES**

**NGUYỄN TRUNG KIÊN**

**Cần Thơ, năm 2026**

---

## TRANG BÌA PHỤ

TRƯỜNG ĐẠI HỌC KỸ THUẬT – CÔNG NGHỆ CẦN THƠ
**KHOA CÔNG NGHỆ THÔNG TIN**

*(Logo CTUT 3,5 cm × 3,5 cm)*

**ĐỒ ÁN CÔNG NGHỆ THÔNG TIN 4**
**Ngành: Công nghệ thông tin**

**XÂY DỰNG HỆ THỐNG PHÂN PHỐI VÀ CHẤM ĐIỂM MÃ NGUỒN TỰ ĐỘNG ĐA NGÔN NGỮ, TÍCH HỢP CƠ CHẾ CÔ LẬP AN TOÀN TRÊN NỀN TẢNG KUBERNETES**

| Cán bộ hướng dẫn: | Sinh viên thực hiện: |
| :--- | :--- |
| **ThS. NGUYỄN VĂN CHÍ** | **NGUYỄN TRUNG KIÊN** |
| | **MSSV: CNTT2311018** |

**Cần Thơ, năm 2026**

---

## NHẬN XÉT CỦA GIẢNG VIÊN HƯỚNG DẪN

- Tên đề tài: Xây dựng hệ thống phân phối và chấm điểm mã nguồn tự động đa ngôn ngữ, tích hợp cơ chế cô lập an toàn trên nền tảng Kubernetes.
- Sinh viên thực hiện: Nguyễn Trung Kiên — MSSV: CNTT2311018.
- Giảng viên hướng dẫn: ThS. Nguyễn Văn Chí.

---

## NHẬN XÉT CỦA CÁN BỘ PHẢN BIỆN

- Tên đề tài: Xây dựng hệ thống phân phối và chấm điểm mã nguồn tự động đa ngôn ngữ, tích hợp cơ chế cô lập an toàn trên nền tảng Kubernetes.
- Sinh viên thực hiện: Nguyễn Trung Kiên — MSSV: CNTT2311018.
- Cán bộ phản biện: ……………………………………………………

---

## LỜI CAM ĐOAN

Tôi xin cam đoan rằng đồ án *"Xây dựng hệ thống phân phối và chấm điểm mã nguồn tự động đa ngôn ngữ, tích hợp cơ chế cô lập an toàn trên nền tảng Kubernetes"* là kết quả nghiên cứu, thiết kế, cài đặt và thực nghiệm do tôi trực tiếp thực hiện dưới sự hướng dẫn khoa học của Thạc sĩ Nguyễn Văn Chí.

Các nội dung phân tích kiến trúc, mã nguồn ứng dụng (`grader-backend`, `grader-worker`, `grader-runner`, `frontend`), cấu hình triển khai Kubernetes/Calico, bộ kiểm thử tự động và các đánh giá trình bày trong báo cáo đều phản ánh trung thực phiên bản hệ thống đã được xây dựng. Những kiến thức nền tảng, bài báo khoa học, thư viện và công cụ mã nguồn mở sử dụng trong đề tài đều được trích dẫn đầy đủ và rõ ràng trong phần Tài liệu tham khảo.

Tôi xin chịu hoàn toàn trách nhiệm trước Khoa Công nghệ Thông tin và Trường Đại học Kỹ thuật – Công nghệ Cần Thơ về tính trung thực, tính nhất quán và nguồn gốc của toàn bộ nội dung báo cáo này.

*Cần Thơ, ngày …… tháng …… năm 2026*
**Sinh viên thực hiện**
*(Ký và ghi rõ họ tên)*

**Nguyễn Trung Kiên**

---

## LỜI CẢM ƠN

Trong suốt quá trình học tập và thực hiện Đồ án Công nghệ Thông tin 4, tôi đã nhận được sự quan tâm, tạo điều kiện từ Ban Giám hiệu Trường Đại học Kỹ thuật – Công nghệ Cần Thơ và quý thầy cô Khoa Công nghệ Thông tin. Môi trường học thuật nghiêm túc cùng nền tảng kiến thức chuyên ngành được truyền đạt qua các học phần là cơ sở quan trọng giúp tôi tiếp cận và giải quyết bài toán hệ thống phân tán trong đề tài này.

Tôi xin bày tỏ lòng biết ơn sâu sắc đến Thạc sĩ Nguyễn Văn Chí — giảng viên hướng dẫn đã tận tình định hướng mục tiêu nghiên cứu, góp ý chuyên môn sâu sắc về kiến trúc hệ thống, cơ chế điều phối hàng đợi và các tiêu chuẩn an toàn khi thực thi mã nguồn không đáng tin cậy trên Kubernetes.

Tôi cũng xin chân thành cảm ơn gia đình và bạn bè đã luôn động viên, hỗ trợ và chia sẻ kinh nghiệm thực tiễn trong suốt thời gian thực hiện đồ án.

Xin trân trọng cảm ơn!

---

## TÓM LƯỢC

Trong đào tạo ngành Công nghệ Thông tin, việc chấm bài lập trình thủ công tốn nhiều công sức, thiếu tính tức thời và khó bảo đảm nhất quán khi quy mô lớp học lớn. Tuy nhiên, việc xây dựng một hệ thống chấm điểm mã nguồn tự động (Auto-Grader / Online Judge) tin cậy phải đồng thời giải quyết hai thách thức cốt lõi: điều tiết lưu lượng nộp bài đột biến vào các khung giờ cao điểm và cô lập an toàn mã nguồn không đáng tin cậy do người học gửi lên nhằm ngăn chặn tấn công mạng, chiếm quyền hệ thống hoặc cạn kiệt tài nguyên máy chủ.

Đề tài *"Xây dựng hệ thống phân phối và chấm điểm mã nguồn tự động đa ngôn ngữ, tích hợp cơ chế cô lập an toàn trên nền tảng Kubernetes"* nghiên cứu, thiết kế và cài đặt nguyên mẫu hệ thống phân tán Grader-RS gồm 4 mô-đun độc lập theo nguyên tắc đặc quyền tối thiểu (`frontend`, `grader-backend`, `grader-worker`, `grader-runner`). Hệ thống tách biệt hoàn toàn tầng ứng dụng web (Spring Boot 4, React 19) khỏi tầng điều phối chấm bài thông qua hàng đợi thông điệp RabbitMQ (8 luồng tiêu thụ song song, tự động thử lại 3 lần kèm hàng đợi lỗi Dead-Letter Queue) và cập nhật kết quả thời gian thực về trình duyệt qua STOMP WebSocket. Ở tầng thực thi, mỗi lượt chấm bài được khởi tạo trong một Kubernetes Job và Ephemeral Pod độc lập hỗ trợ đa ngôn ngữ (Java 21 và Python 3), áp đặt đồng bộ 11 chính sách bảo vệ gồm chặn tuyệt đối mạng vào/ra bằng Calico NetworkPolicy (`DENY ALL`), chạy dưới người dùng không đặc quyền (`UID/GID 1000`), hệ thống tệp gốc chỉ đọc (`readOnlyRootFilesystem`), gỡ bỏ toàn bộ Linux capabilities và giới hạn cứng CPU, RAM, dung lượng đĩa tạm.

Kết quả kiểm thử thực nghiệm xác minh hệ thống vận hành ổn định trọn vẹn nghiệp vụ cho 3 vai trò (`ADMIN`, `LECTURER`, `STUDENT`), nhận diện chính xác cả 7 trạng thái chấm bài tiêu chuẩn (`Verdicts`), xử lý đồng thời 10 bài nộp không mất dữ liệu, tự động phục hồi khi Pod đang chấm bị hủy cưỡng bức (*Pod-Kill Recovery*) và ngăn chặn thành công 8/8 kịch bản tấn công bảo mật Sandbox tự động.

**Từ khóa:** Chấm điểm mã nguồn tự động, Kubernetes, Calico NetworkPolicy, cô lập Sandbox, hàng đợi thông điệp RabbitMQ, STOMP WebSocket.

---

## DANH MỤC CÁC TỪ VIẾT TẮT VÀ THUẬT NGỮ

| Từ viết tắt / Thuật ngữ | Tên đầy đủ | Ý nghĩa trong báo cáo |
| :--- | :--- | :--- |
| AMQP | Advanced Message Queuing Protocol | Giao thức hàng đợi thông điệp bất đồng bộ được triển khai trên RabbitMQ |
| API | Application Programming Interface | Giao diện lập trình ứng dụng trao đổi dữ liệu REST giữa Frontend và Backend |
| CNI | Container Network Interface | Plugin mạng container (Calico) thực thi chính sách `NetworkPolicy` trên Kubernetes |
| CSV | Comma-Separated Values | Định dạng tệp bảng tính dùng cho chức năng xuất kết quả điểm khóa học/bài tập |
| DLX / DLQ | Dead-Letter Exchange / Queue | Cơ chế định tuyến và hàng đợi chứa thông điệp chấm bài thất bại sau khi hết số lần thử lại |
| E2E | End-to-End | Kiểm thử tích hợp xuyên suốt toàn bộ quy trình từ giao diện/API tới hạ tầng chấm bài |
| ERD | Entity-Relationship Diagram | Sơ đồ thực thể quan hệ mô tả cấu trúc cơ sở dữ liệu PostgreSQL |
| JPA | Jakarta Persistence API | Chuẩn ánh xạ đối tượng – quan hệ (ORM) sử dụng trong Spring Data JPA |
| JSON | JavaScript Object Notation | Định dạng dữ liệu có cấu trúc nhẹ dùng trao đổi giữa API, ConfigMap và `grader-runner` |
| JVM | Java Virtual Machine | Máy ảo Java dùng để thực thi mã nguồn bài nộp ngôn ngữ Java 21 |
| JWT | JSON Web Token | Chuỗi mã hóa có chữ ký dùng cho xác thực không trạng thái (stateless) và phân quyền |
| K8s | Kubernetes | Nền tảng điều phối container dùng để tạo và cô lập các Pod chấm bài tạm thời |
| kind | Kubernetes in Docker | Công cụ triển khai cụm Kubernetes cục bộ phục vụ phát triển và kiểm thử |
| MLE / TLE / OLE | Memory / Time / Output Limit Exceeded | Các trạng thái chấm bài khi vượt giới hạn bộ nhớ, thời gian hoặc độ dài đầu ra |
| OOM | Out Of Memory | Cơ chế nhân Linux kết thúc container (`OOMKilled`) khi sử dụng vượt trần bộ nhớ |
| RBAC | Role-Based Access Control | Kiểm soát truy cập theo vai trò (`ADMIN`, `LECTURER`, `STUDENT`) |
| REST | Representational State Transfer | Kiến trúc thiết kế dịch vụ web phi trạng thái qua giao thức HTTP |
| SPA | Single-Page Application | Ứng dụng web đơn trang xây dựng bằng React 19, TypeScript và Vite |
| STOMP | Simple Text Oriented Messaging Protocol | Giao thức truyền thông điệp hướng văn bản qua WebSocket cập nhật trạng thái thời gian thực |
| Verdict | Grading Verdict | Trạng thái kết luận cuối cùng của một bài nộp hoặc một bộ kiểm thử |

---

## LỜI MỞ ĐẦU

### 1. LÝ DO CHỌN ĐỀ TÀI

Trong đào tạo ngành Công nghệ Thông tin và Kỹ thuật Phần mềm tại các trường đại học, thực hành lập trình và kiểm tra đánh giá trực tuyến giữ vai trò then chốt trong việc rèn luyện tư duy thuật toán và kỹ năng giải quyết vấn đề cho sinh viên [2]. Tuy nhiên, quy trình chấm bài lập trình thủ công tốn nhiều công sức của giảng viên, khó duy trì sự nhất quán khi số lượng sinh viên đông và không thể cung cấp phản hồi tức thời cho người học [1],[3].

Nhằm tự động hóa công tác đánh giá, nhiều hệ thống chấm bài tự động (*Auto-Grader* / *Online Judge*) đã được phát triển [1],[2]. Dẫu vậy, việc vận hành một hệ thống chấm bài trực tuyến trong môi trường học đường thực tế đặt ra hai bài toán kỹ thuật trọng yếu. Thứ nhất là bài toán nghẽn tải đồng thời: vào các mốc thời gian gần hạn nộp bài hoặc trong các kỳ thi thực hành, hàng chục đến hàng trăm bài nộp gửi lên cùng lúc có thể nhanh chóng làm bão hòa luồng xử lý của máy chủ web nếu việc biên dịch và chấm điểm diễn ra đồng bộ [7]. Thứ hai là bài toán an toàn thực thi mã nguồn không đáng tin cậy (*untrusted code execution*): mã nguồn do người học nộp có thể vô tình hoặc cố ý chứa vòng lặp vô hạn, tràn bộ nhớ, ghi đè tệp hệ thống, rò rỉ biến môi trường kết nối cơ sở dữ liệu hoặc mở kết nối mạng ra ngoài [4],[5],[9]. Nếu mã nguồn này chạy trực tiếp trong cùng tiến trình hoặc cùng container với ứng dụng chấm bài, một sự cố đơn lẻ đủ khả năng làm sập toàn bộ dịch vụ hoặc gây tổn hại hạ tầng.

Từ thực tiễn đó, đề tài *"Xây dựng hệ thống phân phối và chấm điểm mã nguồn tự động đa ngôn ngữ, tích hợp cơ chế cô lập an toàn trên nền tảng Kubernetes"* được thực hiện nhằm nghiên cứu và xây dựng một kiến trúc chấm bài phân tán hoàn chỉnh (Grader-RS), tách biệt tầng ứng dụng web khỏi tầng điều phối hàng đợi (RabbitMQ) [12] và tầng thực thi cô lập trên Kubernetes kèm Calico CNI [6],[10],[11], đồng thời hỗ trợ phản hồi kết quả thời gian thực qua WebSocket (STOMP) [13].

### 2. MỤC TIÊU NGHIÊN CỨU

#### 2.1. Mục tiêu tổng quát

Nghiên cứu, thiết kế và xây dựng nguyên mẫu hệ thống phân phối và chấm điểm mã nguồn tự động đa ngôn ngữ có kiến trúc phân tán, khả năng điều tiết tải đồng thời ổn định, tự phục hồi trước sự cố hạ tầng và tích hợp cơ chế cô lập an toàn nhiều lớp trên nền tảng Kubernetes nhằm phục vụ giảng dạy, thực hành và kiểm tra lập trình tại bậc đại học.

#### 2.2. Mục tiêu cụ thể

- Xây dựng phân hệ nghiệp vụ học vụ đầy đủ cho 3 vai trò (`ADMIN`, `LECTURER`, `STUDENT`): hỗ trợ quản lý người dùng, khóa học, bài tập theo vòng đời (`DRAFT`, `PUBLISHED`, `CLOSED`), tách biệt bộ kiểm thử công khai (*Public Test Cases*) và bộ kiểm thử ẩn (*Hidden Test Cases*), bảng xếp hạng lớp học và xuất báo cáo điểm CSV.
- Thiết kế cơ chế phân phối bài nộp bất đồng bộ và cập nhật thời gian thực: tích hợp hàng đợi thông điệp RabbitMQ với nhiều luồng tiêu thụ song song (`concurrency = 8`), cơ chế tự động thử lại (*Retry*) kèm hàng đợi lỗi (*Dead-Letter Queue*) để xử lý sự cố hạ tầng không làm mất bài nộp, kết hợp STOMP WebSocket đẩy trạng thái chấm bài trực tiếp về trình duyệt.
- Tích hợp môi trường thực thi cô lập an toàn nhiều lớp trên Kubernetes: triển khai mỗi lượt chấm bài trong một `Kubernetes Job` và `Ephemeral Pod` độc lập (`grader-runner` hỗ trợ Java 21 và Python 3), áp dụng đồng bộ chính sách chặn hoàn toàn mạng vào/ra (`Calico NetworkPolicy`), quyền không phải root (`runAsNonRoot`), hệ thống tệp gốc chỉ đọc (`readOnlyRootFilesystem`), gỡ bỏ toàn bộ Linux capabilities và giới hạn cứng CPU, RAM, dung lượng lưu trữ tạm thời.
- Kiểm thử và đánh giá toàn diện: xác minh 7 trạng thái chấm bài tiêu chuẩn, kiểm thử tải đồng thời, kiểm thử chịu lỗi khi hủy cưỡng bức Pod (*Pod-Kill Recovery*) và kiểm thử tự động 8 kịch bản tấn công bảo mật Sandbox.

### 3. ĐỐI TƯỢNG, PHẠM VI VÀ PHƯƠNG PHÁP NGHIÊN CỨU

Đối tượng nghiên cứu của đề tài là kiến trúc phân phối bài nộp bất đồng bộ, cơ chế điều phối tác vụ trên cụm Kubernetes thông qua Fabric8 Kubernetes Client, các chính sách bảo mật cô lập môi trường thực thi mã nguồn sinh viên và quy trình đồng bộ trạng thái chấm bài theo thời gian thực.

Đề tài tập trung triển khai nguyên mẫu hoàn chỉnh phục vụ 3 vai trò người dùng học vụ, hỗ trợ kiến trúc chấm đa ngôn ngữ (cài đặt đầy đủ Java 21 và Python 3) trên hạ tầng Docker Compose kết hợp cụm Kubernetes `kind` tích hợp Calico CNI. Quá trình nghiên cứu áp dụng phương pháp nghiên cứu tài liệu và khảo sát các hệ thống Online Judge tiêu biểu kết hợp phương pháp kỹ thuật thực nghiệm tăng tiến: phân tích thiết kế, cài đặt mô-đun hóa và kiểm chứng định lượng trên các kịch bản chức năng, hiệu năng đồng thời, chịu lỗi và tấn công bảo mật Sandbox (chi tiết đối tượng, phạm vi và phương pháp được trình bày sâu tại Chương 1 và Chương 2).

### 4. CẤU TRÚC CỦA BÁO CÁO

Ngoài phần mở đầu, kết luận và danh mục tài liệu tham khảo, nội dung chính của báo cáo được tổ chức thành 4 chương:

- **Chương 1. Cơ sở lý thuyết và phạm vi nghiên cứu:** trình bày tổng quan về hệ thống chấm điểm mã nguồn tự động, lược khảo các nghiên cứu và hệ thống liên quan, cơ sở lý thuyết về hàng đợi bất đồng bộ (AMQP/RabbitMQ), giao tiếp thời gian thực (STOMP WebSocket), cô lập nhiều lớp trên Kubernetes và Calico CNI, cùng ngăn xếp công nghệ, phạm vi và giới hạn đề tài.
- **Chương 2. Phương pháp nghiên cứu, phân tích và thiết kế hệ thống:** mô tả quy trình thực hiện, đặc tả yêu cầu chức năng và phi chức năng, biểu đồ Use Case, kiến trúc phân tầng 5 lớp tách biệt 3 thành phần, luồng dữ liệu End-to-End, mô hình phòng thủ chiều sâu 11 chính sách, cơ chế phục hồi Pod-Kill và lược đồ cơ sở dữ liệu PostgreSQL.
- **Chương 3. Kết quả thực hiện và thảo luận:** trình bày kết quả cài đặt các mô-đun hệ thống và giao diện người dùng, kết quả kiểm thử đơn vị/tích hợp, xác minh 7 trạng thái chấm bài, kiểm thử tải đồng thời, kiểm thử phục hồi lỗi Pod-Kill, kiểm thử bảo mật 8 kịch bản Sandbox và thảo luận ưu điểm, hạn chế kỹ thuật.
- **Chương 4. Kết luận và đề xuất:** tổng kết các kết quả đạt được so với mục tiêu đề ra và đề xuất các hướng cải tiến, mở rộng cho giai đoạn phát triển tiếp theo.

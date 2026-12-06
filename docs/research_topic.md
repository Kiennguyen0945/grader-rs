Building a multilingual automated source code distribution and grading system, integrated with secure isolation mechanisms on the Kubernetes platform.

Research and develop a distributed, highly scalable Auto-Grader application system to support teaching, practice, and online programming exams at universities. The system must thoroughly address congestion issues when a large number of submissions arrive simultaneously, while ensuring absolute infrastructure security through mechanisms that isolate malicious source code.

Requirements:

    Exam and assignment management: Instructors can create assignments, configure open/close times, limit the number of submissions, and set specific resource constraints for each task.

    Test Case management: The system allows uploading of Test Case sets (Input/Output). It supports separation between public Test Cases (visible to students for debugging) and hidden Test Cases (used for final grading).

    Submission interface & real-time results: Students can submit source code directly via the browser.

    Leaderboard & reporting: Automatically generates a class-wide grade summary and supports periodic data export for course evaluation record-keeping.

Technology stack:

    Backend: Spring Boot 3.x

    Kubernetes: Using Fabric8 Kubernetes Client or the Official Java Client for Kubernetes

    Message Queue: RabbitMQ (with Spring AMQP) or Apache Kafka (with Spring Kafka)

    Database: PostgreSQL with Spring Data JPA

    Real-time communication:


Xây dựng hệ thống phân phối và chấm điểm mã nguồn tự động đa ngôn ngữ, tích hợp cơ chế cô lập an toàn trên nền tảng Kubernetes.
Tìm hiểu và phát triển hệ thống ứng dụng chấm điểm mã nguồn tự động (Auto-Grader) phân tán, có khả năng mở rộng cao, phục vụ công tác giảng dạy, thực hành và thi lập trình trực tuyến tại trường đại học. Hệ thống phải giải quyết triệt để bài toán tắc nghẽn khi có lượng lớn bài nộp vào cùng một thời điểm, đồng thời đảm bảo an toàn tuyệt đối cho cơ sở hạ tầng thông qua các cơ chế cô lập mã nguồn độc hại.  
Yêu cầu:  
- Quản lý kỳ thi và bài tập: Giảng viên có thể tạo bài tập, cấu hình thời gian mở/đóng, giới hạn số lần nộp bài, và thiết lập các giới hạn tài nguyên cụ thể cho từng bài.  
- Quản lý Test Case: Hệ thống cho phép tải lên bộ Test Case (Input/Output). Hỗ trợ phân tách giữa Test Case công khai (sinh viên nhìn thấy để debug) và Test Case ẩn (dùng để chấm điểm cuối cùng).  
- Giao diện nộp bài & Kết quả Real-time: Sinh viên có thể nộp mã nguồn trực tiếp qua trình duyệt.  
- Bảng xếp hạng & Báo cáo: Tự động sinh bảng điểm tổng hợp cho toàn lớp, hỗ trợ xuất báo cáo dữ liệu định kỳ để phục vụ lưu trữ hồ sơ đánh giá học phần.  
Công nghệ:  
- Backend: Spring Boot 3.x  
- Kubernetes: Sử dụng thư viện Fabric8 Kubernetes Client hoặc Official Java Client for Kubernetes.  
- Quản lý hàng đợi (Message Queue): Sử dụng RabbitMQ (với Spring AMQP) hoặc Apache Kafka (với Spring Kafka).  
- Cơ sở dữ liệu: PostgreSQL kết hợp với Spring Data JPA  
- Giao tiếp Real-time: Tích hợp Spring WebSockets (hỗ trợ giao thức STOMP)
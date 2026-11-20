# CHƯƠNG 4. KẾT LUẬN VÀ ĐỀ XUẤT

## 4.1. Kết luận

Đồ án Công nghệ Thông tin 4 với đề tài **"Xây dựng hệ thống phân phối và chấm điểm mã nguồn tự động đa ngôn ngữ, tích hợp cơ chế cô lập an toàn trên nền tảng Kubernetes"** đã hoàn thành đầy đủ các mục tiêu nghiên cứu và phạm vi kỹ thuật đề ra. Hệ thống Grader-RS đã được thiết kế, cài đặt và kiểm chứng xuyên suốt từ giao diện người dùng đến tầng điều phối hàng đợi và hạ tầng cô lập container. Các kết quả cốt lõi đạt được bao gồm:

- **Hoàn thiện kiến trúc phân tán tách lớp và mở rộng linh hoạt:** Phân tách thành công hệ thống thành 4 mô-đun độc lập (`frontend`, `grader-backend`, `grader-worker`, `grader-runner`) tuân thủ nguyên tắc đặc quyền tối thiểu. Hàng đợi RabbitMQ (`concurrency = 8`, `prefetch = 8`) giúp tách biệt hoàn toàn luồng tiếp nhận bài nộp khỏi luồng biên dịch/chạy mã, hấp thụ tốt các đợt nộp bài đồng thời mà không gây nghẽn API và không thất thoát kết quả.
- **Đáp ứng trọn vẹn nghiệp vụ giảng dạy và phản hồi thời gian thực:** Xây dựng đầy đủ 15 giao diện cho 3 vai trò (`ADMIN`, `LECTURER`, `STUDENT`) với xác thực JWT không trạng thái, phân quyền RBAC trên cả REST API và STOMP WebSocket (`/ws`). Hệ thống quản lý trọn vẹn vòng đời bài tập (`DRAFT`/`PUBLISHED`/`CLOSED`), tách biệt bảo mật giữa *Public* và *Hidden Test Cases*, hỗ trợ chấm bài đa ngôn ngữ (**Java 21** và **Python 3**) với đầy đủ **7 trạng thái Verdict tiêu chuẩn**, bảng xếp hạng khóa học và xuất bảng điểm CSV.
- **Xây dựng môi trường cô lập an toàn nhiều lớp trên Kubernetes:** Tích hợp thành công Fabric8 Kubernetes Client 8.0 để khởi tạo `Ephemeral Job/Pod` cho từng lượt chấm bài trên cụm `kind` + Calico CNI, áp đặt tự động 11 chính sách bảo vệ hạ tầng (`NetworkPolicy DENY ALL`, `runAsNonRoot` UID 1000, `readOnlyRootFilesystem`, `allowPrivilegeEscalation: false`, `capabilities.drop: [ALL]`, hạn mức CPU/RAM/Disk và dọn dẹp tài nguyên tức thời). Bộ kiểm thử tự động `security_demo.py` đã xác minh hệ thống chặn thành công **8/8 kịch bản tấn công Sandbox** tiêu biểu.
- **Đảm bảo độ tin cậy và tự phục hồi trước sự cố hạ tầng:** Phân tách rạch ròi lỗi nghiệp vụ (ACK ngay, không lãng phí tài nguyên) và lỗi hạ tầng (tự động thử lại 3 lần qua Spring AMQP kèm dọn dẹp lũy đẳng). Kịch bản hủy cưỡng bức Pod (*Pod-Kill*) được phục hồi tự động, trong khi các sự cố kéo dài được chuyển gọn sang *Dead-Letter Queue* (`submission.dlq`) để ghi nhận chính xác `SYSTEM_ERROR` và thông báo qua WebSocket.

---

## 4.2. Đề xuất và hướng phát triển

Trên cơ sở nền tảng kiến trúc đã kiểm chứng ở Đồ án 4 và các giới hạn kỹ thuật đã phân tích tại Chương 3, đề tài đề xuất năm hướng phát triển trọng tâm nhằm hướng tới triển khai thực tế quy mô toàn trường trong đồ án tốt nghiệp sắp tới:

1. **Nâng cấp cô lập mức nhân hệ điều hành và tăng cường bảo mật Pod:** Bổ sung cấu hình `automountServiceAccountToken: false`, `seccompProfile: RuntimeDefault`, giới hạn số tiến trình (`podPidsLimit`) ở mức kubelet và tích hợp runtime cô lập nhân chuyên biệt như **gVisor** hoặc **Kata Containers** nhằm triệt tiêu hoàn toàn rủi ro dùng chung Linux kernel giữa container chấm bài và máy chủ host.
2. **Tối ưu độ trễ khởi tạo Sandbox và tự động co giãn cụm Worker:** Nghiên cứu cơ chế *Warm Pod Pool* để giảm chi phí khởi tạo Pod cho các kỳ thi đông sinh viên, đồng thời tích hợp **KEDA** (*Kubernetes Event-driven Autoscaling*) tự động tăng/giảm số bản sao `grader-worker` theo độ dài hàng đợi `submission.queue` kết hợp giám sát tập trung bằng Prometheus và Grafana.
3. **Mở rộng danh mục ngôn ngữ lập trình và hỗ trợ kiểm thử nâng cao:** Bổ sung bộ trình biên dịch chuẩn hóa trong `grader-runner` cho **C/C++ (GCC/G++)**, **Go**, **Rust** và **JavaScript (Node.js)**; hỗ trợ thêm bộ chấm tùy biến (*Custom Checker*) cho các bài toán có nhiều đáp án đúng.
4. **Hoàn thiện bảo mật phiên người dùng và phát hiện đạo văn mã nguồn:** Triển khai đầy đủ cơ chế xoay vòng *Refresh Token* (`RefreshTokenRepository`) và thu hồi phiên đăng xuất phía máy chủ; tích hợp công cụ so sánh độ tương đồng cây cú pháp trừu tượng (AST / MOSS) hỗ trợ giảng viên phát hiện gian lận mã nguồn.
5. **Triển khai tự động hóa CI/CD trên cụm Kubernetes đa nút:** Xây dựng pipeline kiểm thử tự động (JUnit, Postman E2E, `security_demo.py`), đóng gói ảnh container và triển khai bằng Helm Chart trên cụm Kubernetes đa nút thực tế có cân bằng tải và chứng chỉ TLS/HTTPS.

---

# TÀI LIỆU THAM KHẢO

[1] Kubernetes Authors (2026). *Kubernetes Documentation – Jobs, Pod Security Standards, Resource Management and Network Policies*. Truy cập tại: https://kubernetes.io/docs/

[2] Tigera, Inc. (2026). *Project Calico Documentation – Enforce Kubernetes NetworkPolicy*. Truy cập tại: https://docs.tigera.io/calico/

[3] Broadcom Inc. (2026). *RabbitMQ 4 Documentation – Reliability Guide, Consumer Acknowledgements, Prefetch and Dead Letter Exchanges*. Truy cập tại: https://www.rabbitmq.com/docs/

[4] VMware / Broadcom (2026). *Spring Boot 4, Spring Security, Spring AMQP and Spring WebSocket (STOMP) Reference Documentation*. Truy cập tại: https://docs.spring.io/spring-boot/

[5] Fabric8 Kubernetes Client Contributors (2026). *Fabric8 Kubernetes Java Client Documentation (v8.0)*. Truy cập tại: https://github.com/fabric8io/kubernetes-client

[6] PostgreSQL Global Development Group (2026). *PostgreSQL 16 Official Documentation*. Truy cập tại: https://www.postgresql.org/docs/16/

[7] Docker, Inc. (2026). *Docker Documentation – Multi-stage Builds, Docker Compose and Container Isolation*. Truy cập tại: https://docs.docker.com/

[8] Kubernetes SIGs (2026). *kind (Kubernetes IN Docker) – Configuration and Disabling Default CNI*. Truy cập tại: https://kind.sigs.k8s.io/docs/

[9] Meta Open Source (2026). *React 19 Documentation* & *Vite Build Tool Guide*. Truy cập tại: https://react.dev/ và https://vite.dev/

[10] OWASP Foundation (2025). *Docker & Kubernetes Security Cheat Sheet – Defense-in-Depth for Untrusted Workloads*. Truy cập tại: https://cheatsheetseries.owasp.org/

[11] Auth0 / IETF (2015). *RFC 7519 – JSON Web Token (JWT)*. Internet Engineering Task Force. Truy cập tại: https://datatracker.ietf.org/doc/html/rfc7519

[12] Kleppmann, M. (2017). *Designing Data-Intensive Applications: The Big Ideas Behind Reliable, Scalable, and Maintainable Systems*. O'Reilly Media.

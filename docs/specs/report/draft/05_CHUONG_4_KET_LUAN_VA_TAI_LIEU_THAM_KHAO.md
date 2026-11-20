# CHƯƠNG 4. KẾT LUẬN VÀ ĐỀ XUẤT

## 4.1. Kết luận

Đồ án Công nghệ Thông tin 4 với đề tài "Xây dựng hệ thống phân phối và chấm điểm mã nguồn tự động đa ngôn ngữ, tích hợp cơ chế cô lập an toàn trên nền tảng Kubernetes" đã hoàn thành đầy đủ các mục tiêu nghiên cứu và phạm vi kỹ thuật đề ra. Hệ thống Grader-RS đã được thiết kế, cài đặt và kiểm chứng xuyên suốt từ giao diện người dùng đến tầng điều phối hàng đợi và hạ tầng cô lập container. Các kết quả cốt lõi đạt được bao gồm:

- Hoàn thiện kiến trúc phân tán tách lớp và mở rộng linh hoạt: phân tách thành công hệ thống thành 4 mô-đun độc lập (`frontend`, `grader-backend`, `grader-worker`, `grader-runner`) tuân thủ nguyên tắc đặc quyền tối thiểu. Hàng đợi RabbitMQ (`concurrency = 8`, `prefetch = 8`) giúp tách biệt hoàn toàn luồng tiếp nhận bài nộp khỏi luồng biên dịch/chạy mã, hấp thụ tốt các đợt nộp bài đồng thời mà không gây nghẽn API và không thất thoát kết quả.
- Đáp ứng trọn vẹn nghiệp vụ giảng dạy và phản hồi thời gian thực: xây dựng đầy đủ 15 giao diện cho 3 vai trò (`ADMIN`, `LECTURER`, `STUDENT`) với xác thực JWT không trạng thái, phân quyền RBAC trên cả REST API và STOMP WebSocket (`/ws`). Hệ thống quản lý trọn vẹn vòng đời bài tập (`DRAFT`/`PUBLISHED`/`CLOSED`), tách biệt bảo mật giữa *Public* và *Hidden Test Cases*, hỗ trợ chấm bài đa ngôn ngữ (Java 21 và Python 3) với đầy đủ 7 trạng thái Verdict tiêu chuẩn, bảng xếp hạng khóa học và xuất bảng điểm CSV.
- Xây dựng môi trường cô lập an toàn nhiều lớp trên Kubernetes: tích hợp thành công Fabric8 Kubernetes Client 8.0 để khởi tạo `Ephemeral Job/Pod` cho từng lượt chấm bài trên cụm `kind` kèm Calico CNI, áp đặt tự động 11 chính sách bảo vệ hạ tầng (`NetworkPolicy DENY ALL`, `runAsNonRoot` UID 1000, `readOnlyRootFilesystem`, `allowPrivilegeEscalation: false`, `capabilities.drop: [ALL]`, hạn mức CPU/RAM/Disk và dọn dẹp tài nguyên tức thời). Bộ kiểm thử tự động `security_demo.py` đã xác minh hệ thống chặn thành công 8/8 kịch bản tấn công Sandbox tiêu biểu.
- Đảm bảo độ tin cậy và tự phục hồi trước sự cố hạ tầng: phân tách rạch ròi lỗi nghiệp vụ (ACK ngay, không lãng phí tài nguyên) và lỗi hạ tầng (tự động thử lại 3 lần qua Spring AMQP kèm dọn dẹp lũy đẳng). Kịch bản hủy cưỡng bức Pod (*Pod-Kill*) được phục hồi tự động, trong khi các sự cố kéo dài được chuyển gọn sang *Dead-Letter Queue* (`submission.dlq`) để ghi nhận chính xác `SYSTEM_ERROR` và thông báo qua WebSocket.

---

## 4.2. Đề xuất và hướng phát triển

Trên cơ sở nền tảng kiến trúc đã kiểm chứng ở Đồ án 4 và các giới hạn kỹ thuật đã phân tích tại Chương 3, đề tài đề xuất năm hướng phát triển trọng tâm nhằm hướng tới triển khai thực tế quy mô toàn trường trong đồ án tốt nghiệp sắp tới:

- Nâng cấp cô lập mức nhân hệ điều hành và tăng cường bảo mật Pod: bổ sung cấu hình `automountServiceAccountToken: false`, `seccompProfile: RuntimeDefault`, giới hạn số tiến trình (`podPidsLimit`) ở mức kubelet và tích hợp runtime cô lập nhân chuyên biệt như gVisor hoặc Kata Containers nhằm triệt tiêu rủi ro dùng chung Linux kernel giữa container chấm bài và máy chủ host.
- Tối ưu độ trễ khởi tạo Sandbox và tự động co giãn cụm Worker: nghiên cứu cơ chế *Warm Pod Pool* để giảm chi phí khởi tạo Pod cho các kỳ thi đông sinh viên, đồng thời tích hợp KEDA (*Kubernetes Event-driven Autoscaling*) tự động tăng/giảm số bản sao `grader-worker` theo độ dài hàng đợi `submission.queue` kết hợp giám sát tập trung bằng Prometheus và Grafana.
- Mở rộng danh mục ngôn ngữ lập trình và hỗ trợ kiểm thử nâng cao: bổ sung bộ trình biên dịch chuẩn hóa trong `grader-runner` cho C/C++ (GCC/G++), Go, Rust và JavaScript (Node.js); hỗ trợ thêm bộ chấm tùy biến (*Custom Checker*) cho các bài toán có nhiều đáp án đúng.
- Hoàn thiện bảo mật phiên người dùng và phát hiện đạo văn mã nguồn: triển khai đầy đủ cơ chế xoay vòng *Refresh Token* (`RefreshTokenRepository`) và thu hồi phiên đăng xuất phía máy chủ; tích hợp công cụ so sánh độ tương đồng cây cú pháp trừu tượng (AST / MOSS) hỗ trợ giảng viên phát hiện gian lận mã nguồn.
- Triển khai tự động hóa CI/CD trên cụm Kubernetes đa nút: xây dựng pipeline kiểm thử tự động (JUnit, Postman E2E, `security_demo.py`), đóng gói ảnh container và triển khai bằng Helm Chart trên cụm Kubernetes đa nút thực tế có cân bằng tải và chứng chỉ TLS/HTTPS.

---

# TÀI LIỆU THAM KHẢO

[1] Wąsik S. *et al.* (2018), A Survey on Online Judge Systems and Their Applications. *ACM Computing Surveys*, 51(1), tr. 1-34.

[2] Paiva J.C. *et al.* (2022), Automated Assessment in Computer Science Education: A State-of-the-Art Review. *ACM Transactions on Computing Education*, 22(3), tr. 1-40.

[3] Ihantola P. *et al.* (2010). Review of recent systems for automatic assessment of programming assignments. *Proceedings of the 10th Koli Calling International Conference on Computing Education Research*, Koli, Phần Lan, 28–31/10/2010, ACM, tr. 86-93.

[4] Mareš M., Blackham B. (2012), A New Contest Sandbox. *Olympiads in Informatics*, 6, tr. 100-109.

[5] Sultan S. *et al.* (2019), Container Security: Issues, Challenges, and the Road Ahead. *IEEE Access*, 7, tr. 52976-52996.

[6] Burns B. *et al.* (2016), Borg, Omega, and Kubernetes. *Communications of the ACM*, 59(5), tr. 50-57.

[7] Kleppmann M. (2017). *Designing Data-Intensive Applications: The Big Ideas Behind Reliable, Scalable, and Maintainable Systems*, O'Reilly Media, Sebastopol.

[8] Jones M. *et al.* (2015). JSON Web Token (JWT) – RFC 7519, <https://datatracker.ietf.org/doc/html/rfc7519>, truy cập ngày 20/11/2026.

[9] OWASP Foundation (2025). Docker & Kubernetes Security Cheat Sheet – Defense-in-Depth for Untrusted Workloads, <https://cheatsheetseries.owasp.org/>, truy cập ngày 20/11/2026.

[10] Kubernetes Authors (2026). Kubernetes Documentation – Jobs, Pod Security Standards, Resource Management and Network Policies, <https://kubernetes.io/docs/>, truy cập ngày 20/11/2026.

[11] Tigera, Inc. (2026). Project Calico Documentation – Enforce Kubernetes NetworkPolicy, <https://docs.tigera.io/calico/>, truy cập ngày 20/11/2026.

[12] Broadcom Inc. (2026). RabbitMQ 4 Documentation – Reliability Guide, Consumer Acknowledgements, Prefetch and Dead Letter Exchanges, <https://www.rabbitmq.com/docs/>, truy cập ngày 20/11/2026.

[13] Broadcom Inc. (2026). Spring Boot 4, Spring Security, Spring AMQP and Spring WebSocket (STOMP) Reference Documentation, <https://docs.spring.io/spring-boot/>, truy cập ngày 20/11/2026.

[14] Fabric8 Kubernetes Client Contributors (2026). Fabric8 Kubernetes Java Client Documentation (v8.0), <https://github.com/fabric8io/kubernetes-client>, truy cập ngày 20/11/2026.

[15] PostgreSQL Global Development Group (2026). PostgreSQL 16 Official Documentation, <https://www.postgresql.org/docs/16/>, truy cập ngày 20/11/2026.

[16] Docker, Inc. (2026). Docker Documentation – Multi-stage Builds, Docker Compose and Container Isolation, <https://docs.docker.com/>, truy cập ngày 20/11/2026.

[17] Kubernetes SIGs (2026). kind (Kubernetes IN Docker) – Configuration and Disabling Default CNI, <https://kind.sigs.k8s.io/docs/>, truy cập ngày 20/11/2026.

[18] Meta Open Source (2026). React 19 Official Documentation, <https://react.dev/>, truy cập ngày 20/11/2026.

[19] Vite Contributors (2026). Vite 6 Build Tool Official Guide, <https://vite.dev/>, truy cập ngày 20/11/2026.

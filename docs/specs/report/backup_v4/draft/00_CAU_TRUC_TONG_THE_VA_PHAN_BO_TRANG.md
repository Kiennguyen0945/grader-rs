# CẤU TRÚC TỔNG THỂ VÀ PHÂN BỔ SỐ TRANG BÁO CÁO ĐỒ ÁN 4

- **Tên đề tài:** Xây dựng hệ thống phân phối và chấm điểm mã nguồn tự động đa ngôn ngữ, tích hợp cơ chế cô lập an toàn trên nền tảng Kubernetes.
- **Học phần:** Đồ án Công nghệ Thông tin 4.
- **Sinh viên thực hiện:** Nguyễn Trung Kiên — MSSV: CNTT2311018.
- **Cán bộ hướng dẫn:** ThS. Nguyễn Văn Chí.
- **Định mức tối đa bắt buộc:** **Dưới 60 trang** (tính toàn bộ tài liệu gồm bìa, thủ tục, mục lục, danh mục, 4 chương chính, kết luận và tài liệu tham khảo).
- **Mục tiêu thiết kế:** **50 – 54 trang** (dư biên an toàn 6 – 10 trang khi dàn trang sang `.docx` khổ A4, cỡ chữ 13pt Times New Roman, giãn dòng 1.5).

---

## 1. Bảng phân bổ số trang tổng thể (< 60 trang)

| TT | Phần / Chương | Tệp Markdown tương ứng | Số hình | Số bảng | Dự kiến trang |
| :-: | :--- | :--- | :-: | :-: | :-: |
| 0 | Trang bìa chính & Trang bìa phụ (không đánh số) | `01_PHAN_MO_DAU_VA_THU_TUC.md` | 0 | 0 | 2 |
| 1 | Lời cam đoan, Lời cảm ơn, Phiếu nhận xét GVHD & GVPB | `01_PHAN_MO_DAU_VA_THU_TUC.md` | 0 | 0 | 4 |
| 2 | Mục lục, Danh mục hình vẽ, Danh mục bảng, Danh mục từ viết tắt | `01_PHAN_MO_DAU_VA_THU_TUC.md` | 0 | 1 | 4 |
| 3 | Lời mở đầu (Lý do chọn đề tài, Mục tiêu tổng quát & cụ thể) | `01_PHAN_MO_DAU_VA_THU_TUC.md` | 0 | 0 | 1–2 |
| 4 | **Chương 1. Cơ sở lý thuyết và phạm vi nghiên cứu** | `02_CHUONG_1_CO_SO_LY_THUYET_VA_PHAM_VI.md` | 1 | 2 | 7–8 |
| 5 | **Chương 2. Phương pháp nghiên cứu, phân tích và thiết kế hệ thống** | `03_CHUONG_2_PHUONG_PHAP_PHAN_TICH_VA_THIET_KE.md` | 6 | 5 | 14–15 |
| 6 | **Chương 3. Kết quả thực hiện và thảo luận** | `04_CHUONG_3_KET_QUA_THUC_HIEN_VA_THAO_LUAN.md` | 4 | 5 | 12–13 |
| 7 | **Chương 4. Kết luận và đề xuất** | `05_CHUONG_4_KET_LUAN_VA_TAI_LIEU_THAM_KHAO.md` | 0 | 0 | 2–3 |
| 8 | **Tài liệu tham khảo** | `05_CHUONG_4_KET_LUAN_VA_TAI_LIEU_THAM_KHAO.md` | 0 | 0 | 2 |
| | **TỔNG CỘNG DỰ KIẾN** | **5 tệp nội dung hoàn chỉnh** | **11** | **13** | **48 – 53 trang** |

---

## 2. Quy chuẩn trình bày khi chuyển sang `.docx` (theo `report_instruction.md`)

1. **Khổ giấy & Kiểu chữ:** Khổ A4, phông Times New Roman cỡ 13pt, giãn dòng 1.5, căn đều hai bên (`Justify`), thụt đầu dòng 1.27 cm.
2. **Bảng biểu:** Bảng nền trắng hoàn toàn (**không tô màu nền** cho dòng tiêu đề hay dòng xen kẽ), kẻ khung đơn sắc gọn gàng; lặp dòng tiêu đề khi ngắt trang.
3. **Chú thích (Caption):**
   - **Chú thích bảng:** Đặt **phía trên** bảng, căn giữa, chỉ tô đậm phần nhãn **`Bảng X.Y.`** (ví dụ: **Bảng 2.1.** Đặc tả yêu cầu chức năng theo vai trò).
   - **Chú thích hình:** Đặt **phía dưới** hình, căn giữa, chỉ tô đậm phần nhãn **`Hình X.Y.`** (ví dụ: **Hình 2.1.** Kiến trúc tổng thể 5 tầng của hệ thống Grader-RS).
4. **Chất lượng hình ảnh:** Toàn bộ sơ đồ kiến trúc, sơ đồ Use Case và sơ đồ CSDL (`.puml`) được xuất sang định dạng **SVG** (hoặc SVG kèm fallback PNG 300 DPI) để bảo đảm độ sắc nét tối đa khi in ấn.
5. **Mục lục & Danh mục tự động:** Giữ cơ chế trường động Word (`TOC`, `TOF`, `TOT`, `SEQ`) để cập nhật số trang chính xác.

---

## 3. Danh mục Hình vẽ dự kiến (11 hình)

| Ký hiệu | Tên hình | Nguồn tài nguyên / Ghi chú xuất SVG |
| :--- | :--- | :--- |
| **Hình 1.1.** | So sánh kiến trúc thực thi đơn container (`Single-Container`) và điều phối Kubernetes | Xuất SVG từ `docs/architecture/04_single_container_vs_k8s.puml` |
| **Hình 2.1.** | Biểu đồ Use Case tổng quát của hệ thống Grader-RS | Xuất SVG từ `docs/usecase/usecase_overview.puml` |
| **Hình 2.2.** | Biểu đồ Use Case phân hệ quản lý khóa học, bài tập và bộ kiểm thử | Xuất SVG từ `docs/usecase/usecase_course_and_assignment.puml` |
| **Hình 2.3.** | Kiến trúc tổng thể 5 tầng và ngăn xếp công nghệ hệ thống Grader-RS | Xuất SVG từ `docs/architecture/01_system_architecture.puml` |
| **Hình 2.4.** | Sơ đồ tuần tự luồng dữ liệu nộp bài và chấm điểm thời gian thực (End-to-End) | Xuất SVG từ `docs/architecture/02_submission_data_flow.puml` |
| **Hình 2.5.** | Mô hình phòng thủ chiều sâu 4 lớp trên Kubernetes và luồng phục hồi lỗi Pod-Kill | Xuất SVG từ `docs/architecture/03_fault_tolerance_and_security.puml` |
| **Hình 2.6.** | Sơ đồ thực thể quan hệ (ERD) cơ sở dữ liệu hệ thống Grader-RS | Xuất SVG từ `docs/database.puml` |
| **Hình 3.1.** | Giao diện không gian làm việc của sinh viên và cập nhật trạng thái chấm thời gian thực | Ảnh chụp màn hình `WorkspaceView` (khi chạy hệ thống) |
| **Hình 3.2.** | Giao diện quản trị bài tập, bộ kiểm thử (Public/Hidden) và bảng xếp hạng của giảng viên | Ảnh chụp màn hình `TestCasesView` / `LecturerCourseView` |
| **Hình 3.3.** | Giám sát hàng đợi RabbitMQ (`submission.queue`) và các Pod chấm bài song song trên Kubernetes | Ảnh chụp màn hình RabbitMQ UI + `kubectl get pods -n grader -w` khi chạy `burst_submit.py` |
| **Hình 3.4.** | Kết quả kiểm thử bảo mật tự động 8 kịch bản tấn công Sandbox (`security_demo.py`) | Ảnh chụp kết quả chạy `python3 docs/seed/security_demo.py` hoặc bảng đối chiếu Web UI Probe |

---

## 4. Danh mục Bảng biểu dự kiến (13 bảng)

| Ký hiệu | Tên bảng | Vị trí |
| :--- | :--- | :--- |
| **Bảng 0.1.** | Danh mục từ viết tắt và thuật ngữ | Phần mở đầu |
| **Bảng 1.1.** | So sánh các hướng tiếp cận cô lập mã nguồn không đáng tin cậy | Chương 1 |
| **Bảng 1.2.** | Tổng hợp ngăn xếp công nghệ và phiên bản sử dụng trong hệ thống Grader-RS | Chương 1 |
| **Bảng 2.1.** | Phân tách quyền hạn và yêu cầu chức năng theo 3 vai trò người dùng | Chương 2 |
| **Bảng 2.2.** | Tổng hợp đặc tả các Use Case nghiệp vụ cốt lõi | Chương 2 |
| **Bảng 2.3.** | Các yêu cầu phi chức năng về hiệu năng, chịu lỗi và an toàn thông tin | Chương 2 |
| **Bảng 2.4.** | Tổng hợp 11 chính sách bảo mật và hạn mức tài nguyên trong `KubernetesJobService` | Chương 2 |
| **Bảng 2.5.** | Tổng hợp các bảng dữ liệu chính và vai trò trong cơ sở dữ liệu PostgreSQL | Chương 2 |
| **Bảng 3.1.** | Tổ chức mã nguồn theo 4 mô-đun độc lập và nguyên tắc đặc quyền tối thiểu | Chương 3 |
| **Bảng 3.2.** | Tổng hợp các nhóm API chính và cơ chế kiểm soát phân quyền trong `SecurityConfig` | Chương 3 |
| **Bảng 3.3.** | Kết quả xác minh 7 trạng thái chấm bài tiêu chuẩn (Verdicts) trên Java 21 và Python 3 | Chương 3 |
| **Bảng 3.4.** | Kết quả kiểm thử nộp bài đồng thời (RabbitMQ `concurrency=8`) và kịch bản chịu lỗi Pod-Kill | Chương 3 |
| **Bảng 3.5.** | Tổng hợp kết quả kiểm thử 8 kịch bản bảo mật cô lập Sandbox (`security_demo.py`) | Chương 3 |

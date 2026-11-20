# ĐỐI CHIẾU BÁO CÁO ĐỒ ÁN 4 VỚI QUY ĐỊNH CTUT (QĐ 345/2025) VÀ KẾ HOẠCH CHỈNH SỬA

- **Tài liệu chuẩn đối chiếu:** `docs/specs/report/HUONG_DAN_VIET_BAO_CAO_CTUT_QD345.md` *(trích từ `phu-luc-i-ii-iii-Huongdanviet_baocao.docx` — QĐ 345/QĐ-ĐHKTCN ngày 08/04/2025)*.
- **Báo cáo hiện tại được kiểm tra:** `docs/specs/report/BaoCao_DoAn4_NguyenTrungKien.docx` *(52 trang tổng thể, biên dịch từ `draft/01..05*.md` qua `build_report.py`)*.
- **Ràng buộc riêng của Đồ án 4 (`report_instruction.md`):** Tổng số trang bắt buộc **dưới 60 trang** (`< 60`), bảng nền trắng không tô màu để in sắc nét, ưu tiên vector SVG cho sơ đồ kỹ thuật.

---

## PHẦN 1. BẢNG SO SÁNH CHI TIẾT (HIỆN TRẠNG vs. QUY ĐỊNH QĐ 345/2025)

### 1.1. Định dạng trang, chữ và giãn cách

| Hạng mục | Quy định CTUT (QĐ 345/2025) | Hiện trạng `BaoCao_DoAn4` | Đánh giá |
| :--- | :--- | :--- | :---: |
| Khổ giấy & Font | A4 (210×297 mm), Times New Roman 13 pt | A4 (`11906×16838`), Times New Roman 13 pt | **Đạt** |
| Lề Trái / Phải | Trái 3 cm / Phải 2 cm | Trái 3,0 cm (`1701`) / Phải 2,0 cm (`1134`) | **Đạt** |
| Lề Trên / Dưới | **Trên 2 cm / Dưới 2 cm** | Trên 2,5 cm (`1417`) / Dưới 2,5 cm (`1417`) | **Cần sửa** |
| Header / Footer | **1 cm / 1 cm** | 1,25 cm (`709`) / 1,25 cm (`709`) | **Cần sửa** |
| Giãn dòng (Line spacing) | **1.2** (`288`) | 1.5 (`360`) | **Cần sửa** |
| Cách đoạn (Before / After) | **Before 6 pt / After 6 pt** (`120 / 120`) | Before 0 pt / After 5 pt (`0 / 100`) | **Cần sửa** |
| Thụt đầu dòng (Indent) | **1,0 cm** (`567` twips) | 1,27 cm (`720` twips) | **Cần sửa** |

### 1.2. Đánh số trang và Cấu trúc phần mở đầu

| Hạng mục | Quy định CTUT (QĐ 345/2025) | Hiện trạng `BaoCao_DoAn4` | Đánh giá |
| :--- | :--- | :--- | :---: |
| Vị trí số trang | Giữa, phía trên (Top-Center) | Giữa, phía trên (`header2.xml`) | **Đạt** |
| Kiểu đánh số trang | Mục mở đầu (Lời cảm ơn, Mục lục, các Danh mục): **La Mã (`i, ii, iii...`)**; Nội dung chính (Lời mở đầu → TLTK): **Ả Rập (`1, 2, 3...`)** | Phần 2 (Lời cam đoan → Nhận xét) không đánh số; Phần 3 đánh số **Ả Rập từ `1` ngay tại Mục lục** → Lời mở đầu bắt đầu ở trang `6` | **Cần sửa** |
| Trang bìa chính (`BM 2.1`) | Tên đề tài **16–22 pt**; Họ tên SV & `Cần Thơ, năm…` **14 pt** đậm; Logo **3,5×3,5 cm**; không có MSSV ở bìa chính | Tên đề tài `15.5 pt`; Họ tên SV & `Cần Thơ, năm 2026` `13 pt`; có dòng `MSSV` ở bìa chính; Logo `3,5×3,5 cm` | **Cần sửa** |
| Trang bìa phụ (`BM 2.2`) | Có dòng **`Ngành: ...` (14 pt đậm)**; Logo **3,5×3,5 cm**; Tên đề tài **16–22 pt**; CBHD/SVTH & `Cần Thơ, năm…` **14 pt** | **Thiếu dòng `Ngành: Công nghệ thông tin`**; Logo `3,3×3,3 cm`; Tên đề tài `15.5 pt`; CBHD/SVTH & `Cần Thơ, năm 2026` `13 pt` | **Cần sửa** |
| Trang xác nhận (`BM 2.3`) vs. Phiếu nhận xét | Sau bìa phụ là `Trang xác nhận của CBHD và Ban chấm (BM 2.3)` | Đang dùng 2 trang `Nhận xét GVHD` và `Nhận xét CBPB` (mẫu Đồ án 3 cũ) | **Cần thống nhất** *(xem Mục 2)* |
| Mục `Tóm lược (Tóm tắt)` | Bắt buộc có, đặt trước `Mục lục` | **Chưa có** | **Thiếu** |
| Thứ tự Danh mục Hình & Bảng | Từ viết tắt → **Danh mục hình vẽ** → **Danh mục bảng biểu** | Từ viết tắt → **Danh mục bảng** → **Danh mục hình vẽ** *(bị ngược thứ tự & thiếu chữ "biểu")* | **Cần sửa** |
| Nội dung `LỜI MỞ ĐẦU` | Lý do chọn đề tài, Mục tiêu, **Đối tượng & phạm vi**, **Phương pháp (tóm lược)**, **Cấu trúc báo cáo** | Chỉ có Lý do & Mục tiêu *(Đối tượng/Phạm vi nằm ở mục 1.5, Phương pháp ở 2.1, **chưa có Cấu trúc báo cáo**)* | **Cần bổ sung** |

### 1.3. Đề mục, Bảng biểu, Hình vẽ và Viết tắt

| Hạng mục | Quy định CTUT (QĐ 345/2025) | Hiện trạng `BaoCao_DoAn4` | Đánh giá |
| :--- | :--- | :--- | :---: |
| Lỗi cấp Heading ở `LỜI MỞ ĐẦU` | `2.1`, `2.2` phải là cấp con của `2.` | **Lỗi trong `build_report.py` dòng 1093**: `re.sub` lồng nhau khiến `2.1.` và `2.2.` bị gán `Heading2` (`TOC2`) ngang hàng với `2.` | **Lỗi cần sửa** |
| Định dạng Đề mục (`Bảng 1.1`) | Tên chương: 14 pt HOA Đậm Giữa; Cấp 1 (`1.`, `2.`): **13 pt HOA Đậm Đều**; Cấp 2 (`1.1.`): 13 pt thường Đậm **Đều**; Cấp 3 (`1.1.1.`): 13 pt thường Đậm Nghiêng **Đều** | Tên chương đúng; Cấp 1 trong Lời mở đầu đang chữ thường + căn trái; Cấp 2 & Cấp 3 đang căn **trái** (chưa căn đều) | **Cần sửa** |
| Quy tắc >= 2 tiểu mục/nhóm | Mỗi nhóm mục con phải có ít nhất 2 mục | Toàn bộ Chương 1–4 đều có >= 2 tiểu mục ở mọi nhánh | **Đạt** |
| Tên bảng & Tên hình (`Bảng 1.1`) | **Tên bảng:** 13 pt, thường, **đậm cả dòng, căn trái**, phía trên.<br>**Tên hình:** 13 pt, thường, **đậm cả dòng, căn giữa**, phía dưới. | **Tên bảng:** 12 pt, căn giữa, chỉ đậm `Bảng X.Y.`.<br>**Tên hình:** 12 pt, căn giữa, chỉ đậm `Hình X.Y.`, nghiêng phần tên. *(theo `report_instruction.md` cũ)* | **Xung đột quy định** *(cần chọn)* |
| Kiểu kẻ bảng (`1.2.3`) | **Bảng 3 dòng** (bỏ đường kẻ đứng, trừ khi quá nhiều cột nhỏ); ô trống điền `-` căn giữa | Bảng nền trắng (tốt cho in ấn) nhưng kẻ lưới đầy đủ cả đường dọc `insideV` và 2 biên trái/phải | **Cần thống nhất** *(xem Mục 2)* |
| Dẫn chiếu Bảng/Hình | Bắt buộc ghi rõ số hiệu (`Bảng 1.1`, `Hình 2.3`), cấm viết "bảng dưới đây / hình sau" | 100% dẫn chiếu tường minh, **0 lỗi** dẫn chiếu mơ hồ | **Đạt** |
| Hình vẽ in đen trắng | Đồ thị/bản vẽ rõ nét khi in mực đen | Sơ đồ SVG nền trắng tốt; riêng `fig3_3`, `fig3_4`, `fig3_5` (ảnh terminal) có nền tối cần kiểm tra độ dễ đọc khi in B&W | **Nên rà soát** |
| Danh mục từ viết tắt | Xếp thứ tự ABC, viết đầy đủ ở lần xuất hiện đầu | Đã xếp đúng thứ tự ABC (`AMQP` → `Verdict`); nên bổ sung vài từ lặp nhiều (`REST`, `JSON`, `JVM`, `E2E`) | **Gần đạt** |

### 1.4. Trích dẫn, Tài liệu tham khảo và Nội dung học thuật (theo `1.3` & `BM 3.2`)

| Hạng mục | Quy định CTUT (QĐ 345/2025) | Hiện trạng `BaoCao_DoAn4` | Đánh giá |
| :--- | :--- | :--- | :---: |
| Cú pháp trích dẫn nhiều tài liệu | Cách nhau bằng dấu phẩy, **KHÔNG khoảng trắng**: `[1],[2]`, `[3],[4],[12]` | **14 chỗ có khoảng trắng** (`[1], [2]`, `[3], [12]`, `[3], [4], [12]`…) xuyên suốt các chương | **Lỗi cần sửa** |
| Vị trí cấm trích dẫn (`1.3.2.2`) | **KHÔNG trích dẫn** ở Kết quả nghiên cứu, Kết luận, Kiến nghị (Đề xuất) | - `Chương 4 (4.2 Đề xuất)` đang trích `[10]`, `[11]`.<br>- `Chương 3 (3.1–3.4 Kết quả)` đang trích 9 tài liệu (`[1]`–`[5]`, `[7]`–`[9]`, `[11]`). | **Vi phạm — Cần sửa** |
| Đối chiếu 1–1 trích dẫn | Mọi `[1]..[N]` phải được trích trong bài và ngược lại | Đủ 12/12 tài liệu được trích dẫn | **Đạt** *(phải kiểm lại sau khi gỡ ở Ch.3 & Ch.4)* |
| Định dạng TLTK Internet (`1.3.3.6`) | `Tác giả, năm. Tên tài liệu, <đường dẫn>, thời gian truy cập.` + lùi dòng **1 cm** (`567`), cỡ chữ **13 pt** | - Thiếu **thời gian truy cập** ở toàn bộ `[1]`–`[11]`.<br>- Không dùng `<URL>`, cỡ chữ `12.5 pt`, hanging `0.95 cm`.<br>- Mục `[9]` đang gộp 2 nguồn (`React` và `Vite`) thành 1 mục. | **Cần sửa** |
| Tính đa dạng nguồn TLTK (`1.3.3.6` & `BM 3.2`) | **Hạn chế nguồn Internet**; ưu tiên bài báo khoa học, sách chuyên khảo; đa dạng & cập nhật | **11/12 tài liệu (91,7%) là nguồn Internet**, chỉ có 1 sách (`[12]`), **0 bài báo khoa học** | **Điểm yếu lớn** |
| Lược khảo nghiên cứu liên quan (`Chương 1` & `BM 3.2`) | Chương 1 có mục **tình hình nghiên cứu / công trình liên quan trong và ngoài nước** (tiêu chí 3 chiếm **1,0 điểm**) | Chương 1 chưa có mục lược khảo các hệ thống/nghiên cứu Online Judge & cô lập Sandbox liên quan (DOMjudge, Judge0, DMOJ, bài báo học thuật…) | **Nên bổ sung** |
| Độ dài trang & tương tác giãn dòng | ĐATN/KLTN: nội dung chính **>= 40 trang**; Đồ án 4 (`report_instruction.md`): tổng **< 60 trang** | Hiện 52 trang (nội dung chính 41 trang ở giãn dòng 1.5). **Cảnh báo:** đổi sang giãn dòng `1.2` + lề trên/dưới `2 cm` sẽ làm nội dung chính co xuống còn **~33–35 trang** (tổng ~45 trang) | **Cần tính toán kỹ** |

---

## PHẦN 2. CÁC ĐIỂM XUNG ĐỘT CẦN XÁC NHẬN TRƯỚC KHI SỬA

Vì `phu-luc-i-ii-iii-Huongdanviet_baocao.docx` là quy định chung cho **ĐATN/KLTN**, còn quyển hiện tại là **Đồ án CNTT 4** (kèm yêu cầu riêng tại `report_instruction.md`), có **4 điểm cần thống nhất lựa chọn** trước khi tiến hành chỉnh sửa:

1. **Định dạng Tên bảng & Tên hình:**
   - *Phương án A (Chuẩn QĐ 345/2025):* Cỡ **13 pt**, đậm toàn bộ tên; Tên bảng **căn trái** phía trên; Tên hình **căn giữa** phía dưới (chữ đứng, không nghiêng).
   - *Phương án B (Theo `report_instruction.md` cũ):* Cỡ 12 pt, căn giữa cả bảng và hình, chỉ đậm `Bảng X.Y.` / `Hình X.Y.`.
   - *Khuyến nghị:* Chọn **Phương án A** để tuyệt đối tuân thủ QĐ 345/2025 của CTUT.
2. **Kiểu kẻ bảng:**
   - *Phương án A (Chuẩn 3 dòng — QĐ 345/2025):* Nền trắng, chỉ kẻ 3 đường ngang (đỉnh bảng, dưới dòng tiêu đề, đáy bảng), bỏ toàn bộ đường kẻ đứng (chỉ giữ kẻ dọc mỏng cho bảng 5 cột dày dữ liệu nếu cần).
   - *Phương án B:* Giữ bảng nền trắng kẻ full khung lưới như hiện tại.
   - *Khuyến nghị:* Chọn **Phương án A** (vừa đúng quy định QĐ 345/2025, vừa in trắng đen cực kỳ đẹp và học thuật).
3. **Trang xác nhận (`BM 2.3`) vs. Phiếu nhận xét GVHD & CBPB:**
   - *Phương án A (Phù hợp Đồ án 4):* Giữ 2 trang `Nhận xét GVHD` và `Nhận xét CBPB` (không cần `BM 2.3` Ban chấm 3 thành viên của ĐATN), giữ tên học phần `ĐỒ ÁN CÔNG NGHỆ THÔNG TIN 4`.
   - *Phương án B (Chuẩn đầy đủ ĐATN):* Thay hoặc bổ sung `Trang xác nhận của CBHD và Ban chấm (BM 2.3)` ngay sau Bìa phụ.
4. **Mục tiêu số trang sau khi đổi giãn dòng `1.5 → 1.2`:**
   - *Phương án A (Khuyến nghị):* Áp dụng đúng giãn dòng `1.2` + lề `2 cm`, **đồng thời bổ sung** mục Lược khảo nghiên cứu liên quan (Chương 1), Tóm lược, và bổ sung 4–6 bài báo khoa học vào TLTK → nội dung chính đạt **~38–42 trang**, tổng tài liệu **~49–54 trang** (vừa đáp ứng gần/đạt chuẩn 40 trang nội dung chính, vừa chắc chắn `< 60 trang`!).
   - *Phương án B:* Chỉ chỉnh định dạng + sửa lỗi, không viết thêm nội dung → tổng tài liệu rút gọn còn khoảng **44–46 trang** (nhanh, gọn, dưới 60 trang).

---

## PHẦN 3. KẾ HOẠCH CHỈNH SỬA CHI TIẾT THEO 5 GIAI ĐOẠN

> **Nguyên tắc thực hiện (theo skill `ctut-academic-docx-report`):** Mọi nội dung chữ chỉnh trong `docs/specs/report/draft/01..05*.md`; mọi quy tắc dàn trang/OOXML chỉnh trong `docs/specs/report/build_report.py`; tuyệt đối sao lưu sang `backup_v4/` trước khi sửa.

### Giai đoạn 1: Sao lưu phiên bản hiện tại
- Sao chép `BaoCao_DoAn4_NguyenTrungKien.docx`, `build_report.py`, `draft/` vào thư mục `docs/specs/report/backup_v4/`.

### Giai đoạn 2: Chỉnh sửa cấu trúc và nội dung Markdown (`draft/*.md`)
1. **`draft/01_PHAN_MO_DAU_VA_THU_TUC.md`**:
   - Thêm mục **`## TÓM LƯỢC`** (1 trang ngắn gọn ~250–300 từ: bối cảnh, giải pháp kiến trúc Grader-RS, kết quả kiểm thử 7 Verdicts / tải đồng thời / 8 kịch bản bảo mật Sandbox, từ khóa).
   - Chuẩn hóa **`## TRANG BÌA PHỤ`**: thêm dòng `**Ngành: Công nghệ thông tin**`.
   - Chuẩn hóa **`## DANH MỤC TỪ VIẾT TẮT VÀ THUẬT NGỮ`**: rà soát bổ sung các chữ viết tắt chuyên ngành lặp nhiều (`E2E`, `JSON`, `JVM`, `REST`) đúng thứ tự ABC; đảm bảo lần xuất hiện đầu trong bài đều viết đầy đủ + `(viết tắt)`.
   - Bổ sung vào **`## LỜI MỞ ĐẦU`**:
     - `### 1. LÝ DO CHỌN ĐỀ TÀI` (chuyển thành IN HOA đúng chuẩn cấp 1).
     - `### 2. MỤC TIÊU NGHIÊN CỨU` (với `#### 2.1.` và `#### 2.2.`).
     - `### 3. ĐỐI TƯỢNG, PHẠM VI VÀ PHƯƠNG PHÁP NGHIÊN CỨU` (tóm lược ngắn gọn, dẫn chiếu chi tiết sang Chương 1 & Chương 2).
     - `### 4. CẤU TRÚC CỦA BÁO CÁO` (tóm tắt ngắn gọn nội dung 4 chương).
   - Sửa trích dẫn `[1], [2]` → `[1],[2]`.

2. **`draft/02_CHUONG_1_CO_SO_LY_THUYET_VA_PHAM_VI.md`**:
   - *(Nếu chọn bổ sung theo BM 3.2)* Thêm tiểu mục **`1.1.2. Lược khảo các hệ thống và nghiên cứu liên quan`** (phân tích DOMjudge, Judge0/Isolate, DMOJ và 4–6 công trình nghiên cứu khoa học về Online Judge & cô lập container/Kubernetes, kèm bảng so sánh khoảng trống nghiên cứu dẫn tới Grader-RS).
   - Đảm bảo toàn bộ trích dẫn đa nguồn viết liền không khoảng trắng: `[1],[2]`, `[3],[12]`, `[1],[7]`, `[1],[10]`, `[2],[8]`.
   - Chuyển các trích dẫn nền tảng công cụ (`[4]`, `[5]`, `[6]`, `[7]`, `[8]`, `[9]`, `[11]`) xuất hiện đầy đủ ở Chương 1 & Chương 2 để không bị hụt đối chiếu 1–1 khi gỡ khỏi phần Kết quả Chương 3.

3. **`draft/03_CHUONG_2_PHUONG_PHAP_PHAN_TICH_VA_THIET_KE.md`**:
   - Chuẩn hóa toàn bộ trích dẫn đa nguồn sang dạng không khoảng trắng (`[3],[4],[12]`, `[1],[2]`, `[1],[8]`, `[1],[5]`, `[3],[12]`).
   - Kiểm tra công thức tính điểm ở mục `2.4` (`Math.round(...)`): nếu trình bày thành phương trình toán học độc lập thì đánh số `(2.1)` căn lề phải và chú thích biến rõ ràng theo mục `1.2.3`.

4. **`draft/04_CHUONG_3_KET_QUA_THUC_HIEN_VA_THAO_LUAN.md`**:
   - **Gỡ bỏ trích dẫn TLTK ở các mục trình bày Kết quả (`3.1`, `3.2`, `3.3`, `3.4`)** theo đúng nguyên tắc `1.3.2.2` (*không dùng TLTK trong phần Kết quả nghiên cứu*).
   - Chỉ giữ (hoặc bổ sung đối chiếu học thuật) các trích dẫn ở mục **`3.5. Đánh giá ưu điểm, hạn chế và thảo luận`** (vì quy định cho phép trích dẫn trong phần Bàn luận/Thảo luận).

5. **`draft/05_CHUONG_4_KET_LUAN_VA_TAI_LIEU_THAM_KHAO.md`**:
   - **Gỡ bỏ `[10]` và `[11]`** trong mục `4.2. Đề xuất và hướng phát triển` (quy định cấm trích dẫn ở Kết luận & Kiến nghị).
   - **Chuẩn hóa lại toàn bộ Danh mục `TÀI LIỆU THAM KHẢO`**:
     - Tách mục `[9]` thành 2 mục riêng (`React 19` và `Vite`).
     - Chuẩn hóa toàn bộ nguồn Internet theo mẫu `1.3.3.6`: `Tác giả/Tổ chức (Năm). Tên tài liệu, <URL>, truy cập ngày DD/MM/YYYY.`
     - Bổ sung **4–6 bài báo khoa học / sách chuyên ngành** (được trích dẫn thực tế trong mục Lược khảo Chương 1 & Thảo luận Chương 3) theo đúng quy cách Vancouver của mục `1.3.3.1` – `1.3.3.5` để nâng tỷ lệ tài liệu học thuật và ghi điểm tối đa tiêu chí `BM 3.2`.
     - Sắp xếp lại số thứ tự `[1]..[N]` khớp 100% với thứ tự hoặc số hiệu trích dẫn trong bài.

### Giai đoạn 3: Cập nhật bộ biên dịch OOXML (`build_report.py`)
1. **Canh lề, giãn dòng và đoạn văn**:
   - `pgMar`: `top="1134"` (2 cm), `bottom="1134"` (2 cm), `left="1701"` (3 cm), `right="1134"` (2 cm), `header="567"` (1 cm), `footer="567"` (1 cm).
   - Body paragraph: `size_pt=13`, `line=288` (1.2), `space_before=120` (6 pt), `space_after=120` (6 pt), `first_line=567` (1.0 cm), `align="both"`.
   - Bullet items: `line=288`, `space_before=60`, `space_after=60`, `left_indent=567`, `hanging=284`.
2. **Sửa Trang bìa chính (`BM 2.1`) và Trang bìa phụ (`BM 2.2`)**:
   - Tăng cỡ chữ `<TÊN ĐỀ TÀI>` lên **`16 pt`** (hoặc `17 pt`), đậm; tăng Họ tên SV, bảng CBHD/SVTH và `Cần Thơ, năm 2026` lên **`14 pt`**.
   - Bìa phụ: bổ sung dòng **`Ngành: Công nghệ thông tin`** (`14 pt`, đậm), chỉnh Logo lên đúng **`3.5 × 3.5 cm`**.
   - Bìa chính: tùy chọn bỏ hoặc giữ `MSSV` theo quyết định của người dùng.
3. **Cấu trúc lại 4 Section phân trang chuẩn La Mã & Ả Rập (`1.2.1.3`)**:
   - **Section 1 (Không đánh số, khung bìa xanh):** Bìa chính, Bìa phụ.
   - **Section 2 (Không đánh số, không khung):** Lời cam đoan, *(Trang xác nhận BM 2.3 hoặc Phiếu nhận xét GVHD/CBPB)*.
   - **Section 3 (Số La Mã thường `lowerRoman`, bắt đầu từ `i`, Top-Center):** Lời cảm ơn → **Tóm lược** → Mục lục → Danh mục từ viết tắt và thuật ngữ → **Danh mục hình vẽ** → **Danh mục bảng biểu**.
   - **Section 4 (Số Ả Rập `decimal`, bắt đầu từ `1`, Top-Center):** Lời mở đầu → Chương 1 → Chương 2 → Chương 3 → Chương 4 → Tài liệu tham khảo.
   - *(Cập nhật hàm `measure_pages()` để đo chính xác số trang La Mã cho các mục mở đầu nếu cần đưa vào Mục lục, và số trang Ả Rập bắt đầu từ `1` tại `LỜI MỞ ĐẦU`!)*.
4. **Sửa lỗi cấp Heading và định dạng Đề mục (`Bảng 1.1`)**:
   - Sửa lỗi regex dòng 1093 của `LỜI MỞ ĐẦU`: chuyển `### ` → `## ` và `#### ` → `### ` bằng một bước `re.sub` duy nhất (không chạy lồng nhau) để `2.1`, `2.2` đúng cấp `Heading3` (`TOC3`).
   - Căn `align="both"` cho Heading cấp 2 và cấp 3; định dạng tiểu mục cấp 1 của Lời mở đầu là **13 pt, IN HOA, đậm, căn đều**.
5. **Cập nhật Bảng biểu, Caption và TLTK**:
   - Chuyển `add_white_table()` sang **bảng 3 dòng chuẩn học thuật** (bỏ `left`, `right`, `insideV`, giữ `top`, `bottom` và đường kẻ dưới hàng tiêu đề `tblHeader`; tùy chọn giữ `insideV` nhẹ cho bảng 5 cột nhiều chữ nếu người dùng muốn).
   - Cập nhật `add_caption()` theo lựa chọn Phương án A hoặc B ở Phần 2.
   - Cập nhật danh mục TLTK: `size_pt=13`, `line=288`, `left_indent=567`, `hanging=567` (đúng 1,0 cm).

### Giai đoạn 4: Kiểm tra hình ảnh & chất lượng in đen trắng
- Rà soát độ tương phản khi in trắng đen của các ảnh chụp màn hình terminal (`fig3_3`, `fig3_4`, `fig3_5` trong `render_terminal_shots.py`): cân nhắc xuất phiên bản nền sáng chữ đen sắc nét để đạt chuẩn *"vẽ sạch đẹp bằng mực đen, sao chụp được"* của mục `1.2.3`.
- Đảm bảo toàn bộ sơ đồ kỹ thuật vẫn giữ nhúng vector SVG gốc (`asvg:svgBlip`) kèm PNG fallback.

### Giai đoạn 5: Biên dịch 2-pass và Kiểm định tự động + trực quan
1. Chạy `python3 docs/specs/report/build_report.py` (2–3 pass đến khi bảng trang ổn định 100%).
2. Kiểm tra tự động:
   - Tổng số trang `< 60` (và kiểm tra số trang nội dung chính).
   - Đối chiếu 1–1 toàn bộ `[1]..[N]`, xác nhận **0 trích dẫn** ở Kết quả Chương 3 và Chương 4, **0 trích dẫn** có khoảng trắng kiểu `[1], [2]`.
   - Kiểm tra `0` trang trắng dư, `0` ký tự Markdown sót (`` ` ``, `*`), đủ số lượng `svgBlip`.
3. Xuất PDF → PNG (`pdftoppm`) và kiểm tra trực quan: Bìa chính/phụ, đánh số trang La Mã (`i, ii...`) → Ả Rập (`1, 2...`), Mục lục (đã sửa lỗi cấp `2.1/2.2`), thứ tự Danh mục Hình → Bảng, bảng 3 dòng, trích dẫn và TLTK.

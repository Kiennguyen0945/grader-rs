---
name: ctut-academic-docx-report
description: >-
  Workflow and technical runbook for authoring, editing, and compiling
  Vietnamese university (CTUT QĐ 345/2025 standard) thesis and project reports
  from modular Markdown drafts into print-ready .docx documents with native
  vector SVG diagrams, white-background terminal captures, dynamic Word
  TOC/LOF/LOT fields, Vancouver citation verification, and strict page-budget
  enforcement. Use whenever the user asks to write, edit, format, capture
  screenshots for, or rebuild an academic .docx report or technical thesis.
---

# Academic DOCX Report Authoring & Compilation (CTUT QĐ 345/2025 Standard)

This skill captures the end-to-end procedure, official **CTUT QĐ 345/QĐ-ĐHKTCN (08/04/2025)** formatting/citation rules, print-ready terminal screenshot workflow, and hard-won OOXML/SVG pitfalls for producing Vietnamese academic `.docx` reports from modular Markdown sources.

For the full official regulation summary (forms `BM 2.1`–`BM 2.3`, `BM 3.2` grading rubric, and reference format examples), see [references/ctut_qd345_2025.md](./references/ctut_qd345_2025.md).

---

## 1. Workflow Architecture (Content vs. Layout Separation)

1. **Backup before revisions**: Before modifying an existing compiled report, scripts, or drafts, copy the current `.docx`, scripts, `draft/*.md`, and `diagrams/` into a versioned folder (e.g., `backup_v1/`, `backup_v2/`).
2. **Keep prose in modular Markdown, never hardcoded in Python**:
   - Store content in numbered files under `draft/` (`00_` master plan + page budget, `01_` front matter, `02_`–`05_` chapters & references).
   - Use a single compiler script (`build_report.py`) to parse Markdown into OOXML `.docx`, `gen_diagrams.py` for vector architecture diagrams, and `render_terminal_shots.py` for print-ready terminal captures.
   - Ground every technical claim, class name, endpoint, policy, and test result strictly in the actual repository source code and live runs; mark missing runtime screenshots with explicit `[CHÈN ẢNH CHỤP MÀN HÌNH ...]` placeholders instead of fabricating data.
3. **Plan and enforce page budget upfront**:
   - Estimate ~340 Vietnamese words/page + ~0.55 page/figure + ~0.35 page/table + fixed front-matter pages.
   - CTUT ĐATN/KLTN requires **>= 40 main pages** (excluding appendices), and **appendices must not be thicker than the main content**. If a course (e.g., Đồ án 4) sets a hard ceiling (e.g., `< 60` pages), enforce `assert total_pages < 60` directly inside `build_report.py`.

---

## 2. CTUT QĐ 345/2025 Formatting, Structure & Citation Rules

### Document Structure & Pagination
- **Mandatory order (ĐATN/KLTN)**: Trang bìa chính (`BM 2.1`, xanh dương) → Trang bìa phụ (`BM 2.2`, giấy trắng) → Trang xác nhận CBHD & Ban chấm (`BM 2.3`) → Lời cam đoan → Lời cảm ơn → Phiếu đánh giá doanh nghiệp (nếu có) → Tóm lược (Tóm tắt) → Mục lục → Danh mục từ viết tắt (xếp **ABC**) → **Danh mục hình vẽ** *(trước Danh mục bảng biểu)* → **Danh mục bảng biểu** → Lời mở đầu → Các chương nội dung (1–4) → Tài liệu tham khảo → Phụ lục (nếu có).
- **Page numbering (`§1.2.1.3`)**: Placed **Top-Center** (`Giữa, phía trên`):
  - **Covers & confirmation/oath**: No page number.
  - **Lowercase Roman (`i, ii, iii, ...`)**: Front matter (Lời cảm ơn, Mục lục, Danh mục từ viết tắt, Danh mục hình vẽ, Danh mục bảng biểu) and Phụ lục.
  - **Arabic (`1, 2, 3, ...`)**: Main content (starting from Lời mở đầu / Chapter 1) through Tài liệu tham khảo.

### Page Setup, Typography & Headings (`§1.2.1` – `§1.2.2`)
- **Page setup (A4, single-sided)**: `w="11906" h="16838"` twips; margins **Left `3 cm`** (`1701`), **Right `2 cm`** (`1134`), **Top `2 cm`** (`1134`), **Bottom `2 cm`** (`1134`), **Header/Footer `1 cm`** (`567`); printable width `9071` twips (`16.0 cm`).
- **Body text**: `Times New Roman`, **13 pt** (`sz="26"`), **1.2 line spacing** (`line="288"`), **Before 6 pt / After 6 pt** (`120`/`120`), justified (`jc="both"`), **first-line indent `1 cm`** (`567` twips). *(If a specific course template mandates 1.5 line spacing, honor the course requirement).*
- **Heading hierarchy**: Max 4 digits (`1.1.1.`); **minimum 2 sub-items rule** (never create `1.1.1` without `1.1.2`):
  - **TÊN CHƯƠNG**: 14 pt, UPPERCASE, Bold, Center.
  - **TIỂU MỤC CẤP 1** (`1.`, `2.`): 13 pt, UPPERCASE, Bold, Justify.
  - **Tiểu mục cấp 2** (`1.1.`, `1.2.`): 13 pt, regular case, Bold, Justify.
  - ***Tiểu mục cấp 3*** (`1.1.1.`): 13 pt, regular case, Bold-Italic, Justify.
- **Restrained bolding & clean inline prose**: Do **not** overuse bold inside body paragraphs or at the start of every bullet item. Use light hyphen bullets (`-   `) with hanging indent. Strip all Markdown backticks (`` `KubernetesJobService` `` → plain `Times New Roman` text) and parse nested `**bold (*italic*)**` recursively while ignoring wildcards (`/**`, `/*`, `0..*`).

### Tables, Figures, Equations & Abbreviations (`§1.2.3` – `§1.2.4`)
- **Pure white 3-line tables (`Bảng 3 dòng`)**:
  - **Zero background color/shading** (shaded fills degrade in B&W printing).
  - Prefer **3-line academic borders** (top of table, bottom of header row, bottom of table; omit vertical column dividers unless dense columns require them). Use `<w:tblHeader/>` and `<w:cantSplit/>` on rows. Fill missing data cells with centered `-` explained in the table note.
  - Compute proportional column widths with minimum `>= 1250` twips for non-index columns so words never wrap mid-word.
- **Captions & explicit cross-references**:
  - **Table caption**: **Above** table, **Left-aligned**, 13 pt Bold (`Bảng X.Y.`); table note 11 pt Italic Left below table.
  - **Figure caption**: **Below** figure, **Centered**, 13 pt Bold (`Hình X.Y.`); figure note 11 pt Italic Centered below figure.
  - Always cite explicitly by number (`Bảng 1.1`, `(xem Hình 2.3)`); **never** write vague phrases like `"trong bảng dưới đây"` or `"trong đồ thị sau"`.
- **Equations & Abbreviations**: Number equations right-aligned in parentheses `(5.1)`; expand every abbreviation on first use and sort `DANH MỤC TỪ VIẾT TẮT` alphabetically (`ABC`).

### Vancouver Citations & Reference List (`§1.3`)
- **Allowed vs. forbidden sections (`§1.3.2.2`)**:
  - **ALLOWED**: Đặt vấn đề (Lời mở đầu), Tổng quan, Phương pháp nghiên cứu, Bàn luận.
  - **FORBIDDEN**: **Giả thiết nghiên cứu, Kết quả nghiên cứu, Kết luận, Kiến nghị (Đề xuất)**.
- **Multiple-citation syntax**: Adjacent brackets in ascending order separated by a comma with **NO space**: **`[19],[25],[41]`** (never `[19], [25]`).
- **1-to-1 coverage & formatting**: Every `[1]..[N]` in `TÀI LIỆU THAM KHẢO` must be cited in body text and vice versa. List `[1]`, `[2]`, … continuously without splitting Vietnamese/foreign sources; **hanging indent `1 cm`** (`567` twips); omit academic titles (`TS.`, `PGS.`).

### Cover & Confirmation Forms (`BM 2.1`, `BM 2.2`, `BM 2.3`)
- Blue border frame (`#0033CC`), CTUT Logo **`3.5 × 3.5 cm`** centered.
- `BM 2.1` (Bìa chính): School 14 pt regular, Khoa 14 pt bold, Course title 16 pt bold, Ngành 14 pt bold, Topic 16–22 pt UPPERCASE bold, Student Name 14 pt UPPERCASE bold (**no MSSV**), `Cần Thơ, năm …` 14 pt bold.
- `BM 2.2` (Bìa phụ): Same layout + 2-column block (Left: `Cán bộ hướng dẫn:` / bold title+name; Right: `Sinh viên thực hiện:` / bold name / bold `MSSV: …`).

---

## 3. Diagrams, SVG Embedding & Print-Ready Terminal Captures

### Technical Diagrams & Native Word SVG (`asvg:svgBlip`)
1. **Portrait-first A4 layout**: Redesign wide horizontal "strip" diagrams vertically so they fill printable width (`~15.6 cm`) and height (`up to 18.2 cm`) with print-legible text; split overcrowded composites into focused figures.
2. **UML Sequence Diagrams**: **Never render bottom participant footboxes** (`hide footbox` in PlantUML or omit bottom boxes in custom scripts); lifelines must terminate naturally.
3. **Native Word SVG Embedding**: Register `<Default Extension="svg" ContentType="image/svg+xml"/>` in `[Content_Types].xml` and embed PNG fallback + `<asvg:svgBlip>` inside `<a:blip><a:extLst><a:ext uri="{96DAC541-7B7A-43D3-8B79-37D633B846F1}">...`.
4. **Critical Matplotlib SVG Font Gotcha**: **Always set `plt.rcParams["svg.fonttype"] = "path"`** (never `"none"`). Word and LibreOffice ignore Matplotlib's CSS shorthand `font:` on `<text>` and fall back to oversized serif fonts that overflow boxes.

### Print-Ready Terminal Screenshots (Live Output Rendering)
- **Never embed dark-background full-screen terminal screenshots**: black backgrounds waste toner, look muddy in B&W print, and waste space with empty margins.
- **Capture real live stdout first**: run live commands with `--no-color` (never fabricate output) and save raw stdout to `/tmp/live_capture/*.txt`.
- **Render clean white-background vector frames (`render_terminal_shots.py`)**:
  - White body (`#FFFFFF`), light slate titlebar (`#F1F5F9`), crisp thin border (`#64748B`), dark charcoal text (`#1E293B`), muted green status highlights (`#166534`) for `[ SAFE ]` / `BLOCKED / SAFE`.
  - Export both `.svg` (`svg.fonttype = "path"`) and 300 DPI `.png` so `build_report.py` embeds native `asvg:svgBlip`.
- **Preserve terminal `\r` overwrites**: read captured logs with `open(..., newline="")` and keep only text after the last `\r` on each line so transient progress lines (`Running : ...`) do not leak into the rendered image.
- **Keep terminal titlebars ASCII/English**: `DejaVu Sans Mono` lacks Vietnamese diacritics (`ầ`, `ả`, `ổ`, `ế`) and renders missing-glyph boxes; place Vietnamese descriptions in the figure caption below, not the monospace window titlebar.
- **Split tall terminal logs for print legibility**:
  - Never cram `> 40–45` lines into a single tall vertical terminal window (height capping shrinks the width and makes text tiny on A4).
  - Split long logs into **two landscape halves** (~25–30 lines, ~88–92 cols each — e.g., Scenarios 1–4 as `Hình 3.4` and Scenarios 5–8 + Summary as `Hình 3.5`) or a **compact 2-column split** (e.g., `burst_submit` + `rabbitmqctl` on left, `kubectl pods` + `jobs` on right) so every terminal figure spans the **full printable A4 width (`15.6 cm`)** at crisp ~9.5–10 pt print scale.

---

## 4. OOXML Layout & Dynamic Field Pitfalls

- **Flush Dotted Comment Lines (`Phiếu nhận xét`)**: Never repeat literal `"." * N` characters (jagged right edge). Use a right-aligned dot-leader tab stop (`<w:tab w:val="right" w:leader="dot" w:pos="9071"/>`) with a single `<w:tab/>` run per line.
- **Avoiding Blank Overflow Pages**: After full-page tables, omit trailing empty spacer paragraphs (`trailing_space=False`) and use `<w:pageBreakBefore/>` on the following heading.
- **Cross-Viewer `SEQ` Captions**: Avoid `STYLEREF 1 \s` when LibreOffice compatibility is required (LibreOffice expands it to the full heading text). Use static chapter prefix + `SEQ` field with `\r 1` on the first item of each chapter.
- **Dynamic TOC/LOT/LOF & Two-Pass Sync**:
  - Wrap pre-populated dot-leader entries (`HYPERLINK`, `PAGEREF`) inside real Word `TOC \o "1-3" \h \z \u`, `TOC \h \z \c "Bảng"`, and `TOC \h \z \c "Hình"` fields; set `<w:updateFields w:val="true"/>` in `word/settings.xml`.
  - Pass 1: Build `.docx` → convert via `HOME=/tmp libreoffice -env:UserInstallation=file:///tmp/lo_profile --headless --convert-to pdf` → extract pages with `pdftotext`, stripping end-of-line hyphenation (`re.sub(r"\s*[-–—]\s*", "", s)`) and advancing `cur_min_p` monotonically.
  - Pass 2: Rebuild with exact page numbers and assert `page_map` stability.

---

## 5. Mandatory Verification Checklist

Run both automated and visual checks before delivering any `.docx`:

1. **Automated OOXML & Content Audit**:
   - Confirm `total_pages` satisfies the course page budget and Pass 2 `page_map == Pass 1 page_map` with zero missing bookmarks.
   - Verify `xml.count("svgBlip")` equals the count of embedded vector diagrams + vector terminal frames.
   - Verify 1-to-1 Vancouver citation coverage (`[1]..[N]`), adjacent multi-citation syntax (`[1],[2]`), and **zero citations** inside Kết luận / Kiến nghị / pure Kết quả.
   - Verify zero stray backticks (`` ` ``), unparsed Markdown asterisks (`*`), or `[CHÈN ẢNH ...]` placeholders in `<w:t>` nodes.
   - Confirm zero Matplotlib `Glyph ... missing from current font` warnings when generating diagrams or terminal frames.
   - Inspect smallest rendered PNG file sizes (`ls -S -r -l`) to catch accidental blank or 1-line overflow pages.
2. **Visual Verification (`pdftoppm -png`)**:
   - Inspect rendered PDF pages for: cover borders & `3.5 × 3.5 cm` logo, flush dotted lines, Roman/Arabic top-center page numbers, TOC/LOF/LOT alignment, white tables without mid-word wrapping, restrained bolding, **every embedded SVG diagram**, and **every white-background terminal frame** (legible text size, full width, crisp borders, zero clipping).

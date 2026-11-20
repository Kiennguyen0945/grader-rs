#!/usr/bin/env python3
r"""
Compile the 5 Markdown draft files in docs/specs/report/draft/ into the complete
CTUT-formatted Word report (.docx) strictly compliant with CTUT Decision 345/QD-DHKTCN
(08/04/2025) and under the 60-page hard ceiling.

Usage:
    python3 docs/specs/report/build_report.py

Features (per QĐ 345/QĐ-ĐHKTCN 2025 & user confirmation):
- A4 (210x297mm), margins L 3.0cm / R 2.0cm / T 2.0cm / B 2.0cm / Header 1.0cm / Footer 1.0cm.
- Times New Roman 13pt, line spacing 1.2 (288), spacing Before/After 6pt (120/120),
  first-line indent 1.0cm (567 twips), justified.
- 4-Section pagination:
  * Section 1 (no page num, double blue border): Outer cover (BM 2.1) & Inner cover (BM 2.2)
  * Section 2 (no page num, no border): Review sheets (GVHD & CBPB) & Lời cam đoan
  * Section 3 (lowerRoman i, ii, iii..., top-center): Lời cảm ơn, Tóm lược, Mục lục,
    Danh mục các từ viết tắt và thuật ngữ, Danh mục hình vẽ, Danh mục bảng biểu
  * Section 4 (decimal 1, 2, 3..., top-center): Lời mở đầu, Chương 1–4, Tài liệu tham khảo
- Three-line pure-white academic tables (QĐ 345/2025 §1.2.3): top border, header bottom border,
  bottom border; no vertical borders; empty cells rendered as centered '-'; 11pt italic table notes.
- Captions per QĐ 345/2025 Table 1.1:
  * Table caption ABOVE table, LEFT aligned, 13pt upright BOLD whole line.
  * Figure caption BELOW figure, CENTER aligned, 13pt upright BOLD whole line.
- Native Word SVG embedding (asvg:svgBlip + PNG fallback) for crisp vector technical diagrams.
- Real Word dynamic fields: TOC \o "1-3", TOC \c "Hình", TOC \c "Bảng", SEQ, PAGE,
  settings.xml updateFields=true, plus multi-pass LibreOffice exact Roman + Arabic page sync.
- Enforces hard page limit: total_pages < 60.
"""

import os
import re
import subprocess
import zipfile
from PIL import Image
from lxml import etree

REPORT_DIR = "/home/kien/grader-rs/docs/specs/report"
DRAFT_DIR = os.path.join(REPORT_DIR, "draft")
DIAGRAMS_DIR = os.path.join(REPORT_DIR, "diagrams")
OUT_DOCX = os.path.join(REPORT_DIR, "BaoCao_DoAn4_NguyenTrungKien.docx")

W_NS = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
R_NS = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
WP_NS = "http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing"
A_NS = "http://schemas.openxmlformats.org/drawingml/2006/main"
PIC_NS = "http://schemas.openxmlformats.org/drawingml/2006/picture"
ASVG_NS = "http://schemas.microsoft.com/office/drawing/2016/SVG/main"
XML_NS = "http://www.w3.org/XML/1998/namespace"
REL_NS = "http://schemas.openxmlformats.org/package/2006/relationships"
CT_NS = "http://schemas.openxmlformats.org/package/2006/content-types"

NSMAP = {"w": W_NS, "r": R_NS, "wp": WP_NS, "a": A_NS, "pic": PIC_NS}
NS_LUT = {"w": W_NS, "r": R_NS, "wp": WP_NS, "a": A_NS, "pic": PIC_NS, "asvg": ASVG_NS, "xml": XML_NS}

TEXT_WIDTH_TWIPS = 9071  # A4 210mm - 30mm left - 20mm right = 160mm = 9071 twips


def qn(prefix, tag):
    return f"{{{NS_LUT[prefix]}}}{tag}"


def el(prefix, tag, attrib=None, text=None, nsmap=None):
    attrs = {}
    if attrib:
        for k, v in attrib.items():
            if ":" in k:
                p, t = k.split(":", 1)
                attrs[qn(p, t)] = str(v)
            else:
                attrs[k] = str(v)
    node = etree.Element(qn(prefix, tag), attrs, nsmap=nsmap)
    if text is not None:
        node.text = text
    return node


def sub(parent, prefix, tag, attrib=None, text=None, nsmap=None):
    node = el(prefix, tag, attrib, text, nsmap=nsmap)
    parent.append(node)
    return node


def to_roman(n):
    vals = [
        (1000, "m"), (900, "cm"), (500, "d"), (400, "cd"),
        (100, "c"), (90, "xc"), (50, "l"), (40, "xl"),
        (10, "x"), (9, "ix"), (5, "v"), (4, "iv"), (1, "i")
    ]
    out = []
    for v, s in vals:
        while n >= v:
            out.append(s)
            n -= v
    return "".join(out)


def parse_math_runs(expr, base_bold=False):
    """
    Converts simple inline LaTeX-like expressions (e.g. N_{passed}, N_{total} \\ge 1, G)
    into (text, bold, italic, vert_align) tuples with zero stray $ or \\ characters.
    """
    s = expr.replace(r"\ge", "≥").replace(r"\le", "≤").replace(r"\times", "×")
    runs = []
    i = 0
    n = len(s)
    while i < n:
        # Subscript with braces: X_{abc}
        m_sub_b = re.match(r"([A-Za-z])_\{([^}]+)\}", s[i:])
        if m_sub_b:
            runs.append((m_sub_b.group(1), base_bold, True, None))
            runs.append((m_sub_b.group(2), base_bold, True, "subscript"))
            i += m_sub_b.end()
            continue
        # Subscript without braces: X_abc
        m_sub = re.match(r"([A-Za-z])_([A-Za-z0-9]+)", s[i:])
        if m_sub:
            runs.append((m_sub.group(1), base_bold, True, None))
            runs.append((m_sub.group(2), base_bold, True, "subscript"))
            i += m_sub.end()
            continue
        # Function words like round(...)
        m_fn = re.match(r"(round|min|max|avg)\b", s[i:])
        if m_fn:
            runs.append((m_fn.group(1), base_bold, False, None))
            i += m_fn.end()
            continue
        # Single variable letter
        if s[i].isalpha():
            runs.append((s[i], base_bold, True, None))
            i += 1
            continue
        # Numbers, operators, spaces, parentheses
        j = i + 1
        while j < n and not s[j].isalpha():
            j += 1
        runs.append((s[i:j], base_bold, False, None))
        i = j
    return runs


def parse_inline_runs(text, bold=False, italic=False):
    """
    Recursive inline Markdown parser supporting nested **bold (*italic*)**,
    *italic*, `code` (backticks stripped cleanly to plain Times New Roman),
    and $math$ inline math.
    Returns list of (plain_text, bold, italic, vert_align).
    """
    runs = []
    i = 0
    n = len(text)
    buf = []

    def flush():
        if buf:
            runs.append(("".join(buf), bold, italic, None))
            buf.clear()

    while i < n:
        # 1. Inline code: `...`
        if text[i] == "`":
            end = text.find("`", i + 1)
            if end != -1:
                flush()
                runs.append((text[i + 1:end], bold, italic, None))
                i = end + 1
                continue
        # 2. Inline math: $...$
        if text[i] == "$" and (i + 1 < n and text[i + 1] != "$"):
            end = text.find("$", i + 1)
            if end != -1:
                flush()
                runs.extend(parse_math_runs(text[i + 1:end], base_bold=bold))
                i = end + 1
                continue
        # 3. Bold: **...** (can contain nested *italic* or `code`!)
        if text[i:i + 2] == "**":
            prev_ch = text[i - 1] if i > 0 else " "
            if prev_ch != "/":
                end = text.find("**", i + 2)
                if end != -1 and (end == i + 2 or text[end - 1] != "/"):
                    flush()
                    runs.extend(parse_inline_runs(text[i + 2:end], bold=True, italic=italic))
                    i = end + 2
                    continue
        # 4. Italic: *...* (not preceded by / or ..; allow closing after single '.' such as *et al.*)
        if text[i] == "*" and (i == 0 or text[i - 1] != "/") and (i < 2 or text[i - 2:i] != "..") and (i + 1 < n and text[i + 1] not in (" ", "*")):
            end = text.find("*", i + 1)
            if end != -1 and end > i + 1 and text[end - 1] not in (" ", "/") and (end < 2 or text[end - 2:end] != ".."):
                flush()
                runs.extend(parse_inline_runs(text[i + 1:end], bold=bold, italic=True))
                i = end + 1
                continue
        buf.append(text[i])
        i += 1
    flush()
    return [(t, b, it, va) for (t, b, it, va) in runs if t]


def strip_md(text):
    return "".join(t for t, _, _, _ in parse_inline_runs(text)).strip()


class ReportDocxBuilder:
    def __init__(self):
        self.doc = etree.Element(qn("w", "document"), nsmap=NSMAP)
        self.body = sub(self.doc, "w", "body")
        self.media = []  # (rid, fname, bytes)
        self.next_rid = 10
        self.next_docpr_id = 1
        self.next_bm_id = 1
        self.toc_entries = []  # (level, text, bm, is_roman)
        self.fig_entries = []  # (full_label, bm)
        self.tbl_entries = []  # (full_label, bm)

    def register_media(self, path):
        rid = f"rId{self.next_rid}"
        self.next_rid += 1
        ext = os.path.splitext(path)[1].lower().lstrip(".")
        if ext == "jpg":
            ext = "jpeg"
        fname = f"media_{len(self.media) + 1}.{ext}"
        with open(path, "rb") as f:
            data = f.read()
        self.media.append((rid, fname, data))
        return rid

    def make_rpr(self, size_pt=13, bold=False, italic=False, color=None, font="Times New Roman", vert_align=None, explicit_no_italic=False):
        rpr = el("w", "rPr")
        sub(rpr, "w", "rFonts", {"w:ascii": font, "w:hAnsi": font, "w:cs": font, "w:eastAsia": font})
        if bold:
            sub(rpr, "w", "b")
            sub(rpr, "w", "bCs")
        if italic:
            sub(rpr, "w", "i")
            sub(rpr, "w", "iCs")
        elif explicit_no_italic:
            sub(rpr, "w", "i", {"w:val": "0"})
            sub(rpr, "w", "iCs", {"w:val": "0"})
        if color:
            sub(rpr, "w", "color", {"w:val": color})
        sz = str(int(round(size_pt * 2)))
        sub(rpr, "w", "sz", {"w:val": sz})
        sub(rpr, "w", "szCs", {"w:val": sz})
        if vert_align:
            sub(rpr, "w", "vertAlign", {"w:val": vert_align})
        return rpr

    def add_rich_para(self, md_text, align="both", size_pt=13, base_bold=False, base_italic=False,
                      color=None, space_before=120, space_after=120, line=288, first_line=0,
                      left_indent=0, hanging=0, keep_next=False, page_break_before=False,
                      style=None, parent=None):
        p = el("w", "p")
        ppr = sub(p, "w", "pPr")
        if style:
            sub(ppr, "w", "pStyle", {"w:val": style})
        if keep_next:
            sub(ppr, "w", "keepNext")
        if page_break_before:
            sub(ppr, "w", "pageBreakBefore")
        sub(ppr, "w", "spacing", {
            "w:before": str(space_before), "w:after": str(space_after),
            "w:line": str(line), "w:lineRule": "auto"
        })
        ind = {}
        if left_indent:
            ind["w:left"] = str(left_indent)
        if first_line:
            ind["w:firstLine"] = str(first_line)
        if hanging:
            ind["w:hanging"] = str(hanging)
        if ind:
            sub(ppr, "w", "ind", ind)
        if align:
            sub(ppr, "w", "jc", {"w:val": align})

        if md_text:
            for chunk, b, it, va in parse_inline_runs(md_text):
                r = sub(p, "w", "r")
                r.append(self.make_rpr(
                    size_pt=size_pt, bold=(base_bold or b), italic=(base_italic or it),
                    color=color, vert_align=va
                ))
                t = sub(r, "w", "t", text=chunk)
                t.set(qn("xml", "space"), "preserve")

        (parent if parent is not None else self.body).append(p)
        return p

    def add_plain_para(self, text="", **kwargs):
        p = el("w", "p")
        ppr = sub(p, "w", "pPr")
        if kwargs.get("style"):
            sub(ppr, "w", "pStyle", {"w:val": kwargs["style"]})
        if kwargs.get("keep_next"):
            sub(ppr, "w", "keepNext")
        if kwargs.get("page_break_before"):
            sub(ppr, "w", "pageBreakBefore")
        sub(ppr, "w", "spacing", {
            "w:before": str(kwargs.get("space_before", 120)),
            "w:after": str(kwargs.get("space_after", 120)),
            "w:line": str(kwargs.get("line", 288)),
            "w:lineRule": "auto"
        })
        ind = {}
        for k, wk in (("left_indent", "w:left"), ("first_line", "w:firstLine"), ("hanging", "w:hanging")):
            if kwargs.get(k):
                ind[wk] = str(kwargs[k])
        if ind:
            sub(ppr, "w", "ind", ind)
        if kwargs.get("align"):
            sub(ppr, "w", "jc", {"w:val": kwargs["align"]})
        if text:
            r = sub(p, "w", "r")
            r.append(self.make_rpr(
                size_pt=kwargs.get("size_pt", 13),
                bold=kwargs.get("bold", False),
                italic=kwargs.get("italic", False),
                color=kwargs.get("color", None),
            ))
            t = sub(r, "w", "t", text=text)
            t.set(qn("xml", "space"), "preserve")
        parent = kwargs.get("parent")
        (parent if parent is not None else self.body).append(p)
        return p

    def add_equation(self, expr_str, eq_num_str):
        """
        Centered mathematical equation with right-aligned equation number '(2.1)' per QĐ 345/2025 §1.2.3.
        """
        p = el("w", "p")
        ppr = sub(p, "w", "pPr")
        sub(ppr, "w", "spacing", {"w:before": "120", "w:after": "120", "w:line": "288", "w:lineRule": "auto"})
        tabs = sub(ppr, "w", "tabs")
        sub(tabs, "w", "tab", {"w:val": "center", "w:pos": str(TEXT_WIDTH_TWIPS // 2)})
        sub(tabs, "w", "tab", {"w:val": "right", "w:pos": str(TEXT_WIDTH_TWIPS)})

        r_tab1 = sub(p, "w", "r")
        r_tab1.append(self.make_rpr(size_pt=13))
        sub(r_tab1, "w", "tab")

        for chunk, b, it, va in parse_math_runs(expr_str):
            r = sub(p, "w", "r")
            r.append(self.make_rpr(size_pt=13, bold=b, italic=it, vert_align=va))
            t = sub(r, "w", "t", text=chunk)
            t.set(qn("xml", "space"), "preserve")

        r_tab2 = sub(p, "w", "r")
        r_tab2.append(self.make_rpr(size_pt=13))
        sub(r_tab2, "w", "tab")

        r_num = sub(p, "w", "r")
        r_num.append(self.make_rpr(size_pt=13, bold=False, italic=False))
        t_num = sub(r_num, "w", "t", text=eq_num_str.strip())
        t_num.set(qn("xml", "space"), "preserve")

        self.body.append(p)
        return p

    def add_page_break(self):
        p = sub(self.body, "w", "p")
        r = sub(p, "w", "r")
        sub(r, "w", "br", {"w:type": "page"})
        return p

    def add_section_break(self, sect_pr):
        p = sub(self.body, "w", "p")
        ppr = sub(p, "w", "pPr")
        ppr.append(sect_pr)
        return p

    def make_sect_pr(self, with_cover_border=False, header_rid=None, page_num_fmt=None, page_num_start=None):
        """
        CTUT QĐ 345/2025 §1.2.1.2 margins:
        Left 3cm (1701), Right 2cm (1134), Top 2cm (1134), Bottom 2cm (1134),
        Header 1cm (567), Footer 1cm (567).
        """
        sect = el("w", "sectPr")
        if header_rid:
            sub(sect, "w", "headerReference", {"w:type": "default", "r:id": header_rid})
        sub(sect, "w", "pgSz", {"w:w": "11906", "w:h": "16838"})
        sub(sect, "w", "pgMar", {
            "w:top": "1134", "w:right": "1134", "w:bottom": "1134", "w:left": "1701",
            "w:header": "567", "w:footer": "567", "w:gutter": "0"
        })
        if with_cover_border:
            pgb = sub(sect, "w", "pgBorders", {"w:offsetFrom": "page"})
            for side in ("top", "left", "bottom", "right"):
                sub(pgb, "w", side, {"w:val": "thickThinSmallGap", "w:sz": "24", "w:space": "24", "w:color": "0000FF"})
        if page_num_start is not None:
            fmt = page_num_fmt or "decimal"
            sub(sect, "w", "pgNumType", {"w:fmt": fmt, "w:start": str(page_num_start)})
        sub(sect, "w", "cols", {"w:space": "720"})
        return sect

    def add_heading(self, level, text, page_break_before=False, is_roman=False, is_intro=False):
        """
        Headings per QĐ 345/2025 Table 1.1:
        - Level 1 (TÊN CHƯƠNG / MỤC LỚN): 14pt, ALL CAPS, Bold, Center.
        - Level 2:
            * In LỜI MỞ ĐẦU (1., 2., 3., 4.): 13pt, ALL CAPS, Bold, Justify.
            * In Chapters (1.1., 1.2., ...): 13pt, Normal case, Bold, Justify.
        - Level 3:
            * 2-part numbering (2.1., 2.2. in Lời mở đầu): 13pt, Normal case, Bold, Justify.
            * 3-part numbering (1.1.1., 1.1.2., ...): 13pt, Normal case, Bold Italic, Justify.
        """
        clean_text = strip_md(text)
        bm_name = f"_TocH{self.next_bm_id:04d}"
        bm_id = str(self.next_bm_id)
        self.next_bm_id += 1
        self.toc_entries.append((level, clean_text, bm_name, is_roman))

        p = el("w", "p")
        ppr = sub(p, "w", "pPr")
        sub(ppr, "w", "pStyle", {"w:val": f"Heading{level}"})
        sub(ppr, "w", "keepNext")
        if page_break_before:
            sub(ppr, "w", "pageBreakBefore")

        if level == 1:
            sub(ppr, "w", "spacing", {"w:before": "120", "w:after": "200", "w:line": "288", "w:lineRule": "auto"})
            sub(ppr, "w", "jc", {"w:val": "center"})
            size_pt, bold, italic = 14, True, False
        elif level == 2:
            sub(ppr, "w", "spacing", {"w:before": "180", "w:after": "120", "w:line": "288", "w:lineRule": "auto"})
            sub(ppr, "w", "jc", {"w:val": "both"})
            size_pt, bold, italic = 13, True, False
        else:
            sub(ppr, "w", "spacing", {"w:before": "140", "w:after": "100", "w:line": "288", "w:lineRule": "auto"})
            sub(ppr, "w", "jc", {"w:val": "both"})
            # 2-part numbering (e.g. 2.1.) stays bold upright per Table 1.1; 3-part (1.1.1.) is bold italic
            is_three_part = bool(re.match(r"^\d+\.\d+\.\d+\.", clean_text))
            size_pt, bold, italic = 13, True, is_three_part

        sub(p, "w", "bookmarkStart", {"w:id": bm_id, "w:name": bm_name})
        r = sub(p, "w", "r")
        r.append(self.make_rpr(size_pt=size_pt, bold=bold, italic=italic, explicit_no_italic=(level == 3 and not italic)))
        t = sub(r, "w", "t", text=clean_text)
        t.set(qn("xml", "space"), "preserve")
        sub(p, "w", "bookmarkEnd", {"w:id": bm_id})
        self.body.append(p)
        return p

    def add_image(self, png_path, svg_path=None, max_w_cm=15.2, max_h_cm=13.0,
                  align="center", space_before=100, space_after=60, keep_next=True):
        with Image.open(png_path) as im:
            w_px, h_px = im.size
        ratio = h_px / w_px
        w_cm = max_w_cm
        h_cm = w_cm * ratio
        if h_cm > max_h_cm:
            h_cm = max_h_cm
            w_cm = h_cm / ratio

        cx = int(w_cm * 360000)
        cy = int(h_cm * 360000)
        png_rid = self.register_media(png_path)
        svg_rid = self.register_media(svg_path) if (svg_path and os.path.exists(svg_path)) else None

        docpr_id = self.next_docpr_id
        self.next_docpr_id += 1

        p = el("w", "p")
        ppr = sub(p, "w", "pPr")
        if keep_next:
            sub(ppr, "w", "keepNext")
        sub(ppr, "w", "spacing", {"w:before": str(space_before), "w:after": str(space_after), "w:line": "240", "w:lineRule": "auto"})
        sub(ppr, "w", "jc", {"w:val": align})
        r = sub(p, "w", "r")
        drawing = sub(r, "w", "drawing")
        inline = sub(drawing, "wp", "inline", {"distT": "0", "distB": "0", "distL": "0", "distR": "0"})
        sub(inline, "wp", "extent", {"cx": str(cx), "cy": str(cy)})
        sub(inline, "wp", "effectExtent", {"l": "0", "t": "0", "r": "0", "b": "0"})
        sub(inline, "wp", "docPr", {"id": str(docpr_id), "name": f"Graphic {docpr_id}"})
        c_nv = sub(inline, "wp", "cNvGraphicFramePr")
        sub(c_nv, "a", "graphicFrameLocks", {"noChangeAspect": "1"})
        graphic = sub(inline, "a", "graphic")
        gdata = sub(graphic, "a", "graphicData", {"uri": PIC_NS})
        pic = sub(gdata, "pic", "pic")
        nv_pic = sub(pic, "pic", "nvPicPr")
        sub(nv_pic, "pic", "cNvPr", {"id": str(docpr_id), "name": os.path.basename(svg_path or png_path)})
        sub(nv_pic, "pic", "cNvPicPr")
        blip_fill = sub(pic, "pic", "blipFill")
        blip = sub(blip_fill, "a", "blip", {"r:embed": png_rid})
        if svg_rid:
            ext_lst = sub(blip, "a", "extLst")
            ext = sub(ext_lst, "a", "ext", {"uri": "{96DAC541-7B7A-43D3-8B79-37D633B846F1}"})
            sub(ext, "asvg", "svgBlip", {"r:embed": svg_rid}, nsmap={"asvg": ASVG_NS})
        stretch = sub(blip_fill, "a", "stretch")
        sub(stretch, "a", "fillRect")
        sp_pr = sub(pic, "pic", "spPr")
        xfrm = sub(sp_pr, "a", "xfrm")
        sub(xfrm, "a", "off", {"x": "0", "y": "0"})
        sub(xfrm, "a", "ext", {"cx": str(cx), "cy": str(cy)})
        prst = sub(sp_pr, "a", "prstGeom", {"prst": "rect"})
        sub(prst, "a", "avLst")

        self.body.append(p)
        return p

    def add_screenshot_placeholder(self, note_text):
        tbl = el("w", "tbl")
        tbl_pr = sub(tbl, "w", "tblPr")
        sub(tbl_pr, "w", "tblW", {"w:w": str(TEXT_WIDTH_TWIPS), "w:type": "dxa"})
        sub(tbl_pr, "w", "jc", {"w:val": "center"})
        sub(tbl_pr, "w", "tblLayout", {"w:type": "fixed"})
        borders = sub(tbl_pr, "w", "tblBorders")
        for side in ("top", "left", "bottom", "right"):
            sub(borders, "w", side, {"w:val": "dashed", "w:sz": "6", "w:space": "0", "w:color": "64748B"})
        grid = sub(tbl, "w", "tblGrid")
        sub(grid, "w", "gridCol", {"w:w": str(TEXT_WIDTH_TWIPS)})
        tr = sub(tbl, "w", "tr")
        tr_pr = sub(tr, "w", "trPr")
        sub(tr_pr, "w", "cantSplit")
        sub(tr_pr, "w", "trHeight", {"w:val": "2600", "w:hRule": "atLeast"})
        tc = sub(tr, "w", "tc")
        tc_pr = sub(tc, "w", "tcPr")
        sub(tc_pr, "w", "tcW", {"w:w": str(TEXT_WIDTH_TWIPS), "w:type": "dxa"})
        sub(tc_pr, "w", "vAlign", {"w:val": "center"})
        self.add_plain_para(note_text, align="center", size_pt=11.5, italic=True, color="475569",
                            space_before=120, space_after=120, line=280, keep_next=True, parent=tc)
        self.body.append(tbl)
        return tbl

    def _append_field(self, p, instr, display_val, size_pt=13, bold=False, italic=False):
        for ftype in ("begin", None, "separate", "val", "end"):
            r = sub(p, "w", "r")
            r.append(self.make_rpr(size_pt=size_pt, bold=bold, italic=italic))
            if ftype in ("begin", "separate", "end"):
                sub(r, "w", "fldChar", {"w:fldCharType": ftype})
            elif ftype is None:
                it = sub(r, "w", "instrText", text=instr)
                it.set(qn("xml", "space"), "preserve")
            else:
                tv = sub(r, "w", "t", text=display_val)
                tv.set(qn("xml", "space"), "preserve")

    def add_caption(self, label_type, chapter_num, seq_num, title_md, is_table=False):
        """
        Strict QĐ 345/2025 Table 1.1 captions:
        - Table caption: ABOVE table, LEFT aligned, 13pt, upright BOLD entire line.
        - Figure caption: BELOW figure, CENTER aligned, 13pt, upright BOLD entire line.
        - Uses real Word SEQ field (\\r 1 for first item in each chapter) + bookmark.
        """
        clean_title = strip_md(title_md)
        bm_name = f"_Toc{'Tab' if is_table else 'Fig'}{self.next_bm_id:04d}"
        bm_id = str(self.next_bm_id)
        self.next_bm_id += 1
        full_label = f"{label_type} {chapter_num}.{seq_num}. {clean_title}"

        if is_table and chapter_num > 0:
            self.tbl_entries.append((full_label, bm_name))
        elif not is_table:
            self.fig_entries.append((full_label, bm_name))

        p = el("w", "p")
        ppr = sub(p, "w", "pPr")
        sub(ppr, "w", "pStyle", {"w:val": "Caption"})
        if is_table:
            sub(ppr, "w", "keepNext")
            sub(ppr, "w", "spacing", {"w:before": "160", "w:after": "80", "w:line": "288", "w:lineRule": "auto"})
            sub(ppr, "w", "jc", {"w:val": "left"})
        else:
            sub(ppr, "w", "spacing", {"w:before": "60", "w:after": "160", "w:line": "288", "w:lineRule": "auto"})
            sub(ppr, "w", "jc", {"w:val": "center"})

        sub(p, "w", "bookmarkStart", {"w:id": bm_id, "w:name": bm_name})

        r1 = sub(p, "w", "r")
        r1.append(self.make_rpr(size_pt=13, bold=True, italic=False))
        t1 = sub(r1, "w", "t", text=f"{label_type} {chapter_num}.")
        t1.set(qn("xml", "space"), "preserve")

        seq_instr = f' SEQ {label_type} \\* ARABIC \\r 1 ' if seq_num == 1 else f' SEQ {label_type} \\* ARABIC '
        self._append_field(p, seq_instr, str(seq_num), size_pt=13, bold=True, italic=False)

        r_dot = sub(p, "w", "r")
        r_dot.append(self.make_rpr(size_pt=13, bold=True, italic=False))
        td = sub(r_dot, "w", "t", text=". ")
        td.set(qn("xml", "space"), "preserve")

        r2 = sub(p, "w", "r")
        r2.append(self.make_rpr(size_pt=13, bold=True, italic=False))
        t2 = sub(r2, "w", "t", text=clean_title)
        t2.set(qn("xml", "space"), "preserve")

        sub(p, "w", "bookmarkEnd", {"w:id": bm_id})
        self.body.append(p)
        return p

    def compute_col_widths(self, headers, rows):
        ncols = len(headers)
        scores = []
        min_widths = []
        for c in range(ncols):
            vals = [strip_md(headers[c])] + [strip_md(r[c]) if c < len(r) else "" for r in rows]
            max_len = max(len(v) for v in vals)
            avg_len = sum(len(v) for v in vals) / max(1, len(vals))
            longest_word = max((len(w) for v in vals for w in re.split(r"[\s/]+", v)), default=4)
            hdr_up = strip_md(headers[c]).upper()
            if hdr_up in ("STT", "#", "MÃ", "MÃ UC"):
                scores.append(max(5, min(9, max_len + 2)))
                min_widths.append(680)
            elif hdr_up in ("TRẠNG THÁI", "ĐÁNH GIÁ"):
                scores.append(max(8, min(12, max_len + 2)))
                min_widths.append(980)
            else:
                scores.append(max(14, 0.55 * avg_len + 0.45 * min(max_len, 75)))
                min_widths.append(min(1800, max(1250, longest_word * 115 + 220)))
        total_s = sum(scores)
        widths = [max(min_widths[i], int(TEXT_WIDTH_TWIPS * (scores[i] / total_s))) for i in range(ncols)]
        s_w = sum(widths)
        if s_w > TEXT_WIDTH_TWIPS:
            excess = s_w - TEXT_WIDTH_TWIPS
            slack = [max(0, widths[i] - min_widths[i]) for i in range(ncols)]
            total_slack = sum(slack)
            if total_slack > 0:
                for i in range(ncols):
                    widths[i] -= int(excess * (slack[i] / total_slack))
            else:
                widths = [int(w * TEXT_WIDTH_TWIPS / s_w) for w in widths]
        elif s_w < TEXT_WIDTH_TWIPS:
            widths = [int(w * TEXT_WIDTH_TWIPS / s_w) for w in widths]
        widths[-1] += TEXT_WIDTH_TWIPS - sum(widths)
        return widths

    def add_white_table(self, headers, rows, col_widths=None, font_size=11.0,
                        borderless=False, three_line=True, trailing_space=True,
                        vpad_override=None, center_short_col0=True):
        """
        Pure white academic table (ZERO background shading) following QĐ 345/2025 §1.2.3:
        - Three-line mode (default): crisp top rule, header bottom rule, table bottom rule;
          ZERO vertical borders (left, right, insideV) and no cluttering horizontal gridlines.
        - Empty or '-' cells are automatically rendered as centered '-'.
        """
        if col_widths is None:
            col_widths = self.compute_col_widths(headers, rows)

        tbl = el("w", "tbl")
        tbl_pr = sub(tbl, "w", "tblPr")
        sub(tbl_pr, "w", "tblW", {"w:w": str(sum(col_widths)), "w:type": "dxa"})
        sub(tbl_pr, "w", "jc", {"w:val": "center"})
        sub(tbl_pr, "w", "tblLayout", {"w:type": "fixed"})
        borders = sub(tbl_pr, "w", "tblBorders")
        if borderless:
            for side in ("top", "left", "bottom", "right", "insideH", "insideV"):
                sub(borders, "w", side, {"w:val": "none", "w:sz": "0", "w:space": "0", "w:color": "auto"})
        elif three_line:
            sub(borders, "w", "top", {"w:val": "single", "w:sz": "8", "w:space": "0", "w:color": "000000"})
            sub(borders, "w", "bottom", {"w:val": "single", "w:sz": "8", "w:space": "0", "w:color": "000000"})
            for side in ("left", "right", "insideH", "insideV"):
                sub(borders, "w", side, {"w:val": "none", "w:sz": "0", "w:space": "0", "w:color": "auto"})
        else:
            for side in ("top", "left", "bottom", "right", "insideH", "insideV"):
                sub(borders, "w", side, {"w:val": "single", "w:sz": "4", "w:space": "0", "w:color": "000000"})

        cmar = sub(tbl_pr, "w", "tblCellMar")
        vpad = str(vpad_override) if vpad_override is not None else ("75" if (three_line and not borderless) else "65")
        for side, val in (("top", vpad), ("bottom", vpad), ("left", "90"), ("right", "90")):
            sub(cmar, "w", side, {"w:w": val, "w:type": "dxa"})

        grid = sub(tbl, "w", "tblGrid")
        for cw in col_widths:
            sub(grid, "w", "gridCol", {"w:w": str(cw)})

        all_rows = ([headers] if headers else []) + rows
        for r_idx, rdata in enumerate(all_rows):
            is_hdr = (headers is not None and r_idx == 0)
            tr = sub(tbl, "w", "tr")
            tr_pr = sub(tr, "w", "trPr")
            sub(tr_pr, "w", "cantSplit")
            if is_hdr:
                sub(tr_pr, "w", "tblHeader")
            for c_idx in range(len(col_widths)):
                cell_val = rdata[c_idx] if c_idx < len(rdata) else ""
                tc = sub(tr, "w", "tc")
                tc_pr = sub(tc, "w", "tcPr")
                sub(tc_pr, "w", "tcW", {"w:w": str(col_widths[c_idx]), "w:type": "dxa"})
                sub(tc_pr, "w", "vAlign", {"w:val": "center"})
                # Header bottom rule for three-line academic table (repeats on every page break!)
                if is_hdr and three_line and not borderless:
                    tc_b = sub(tc_pr, "w", "tcBorders")
                    sub(tc_b, "w", "bottom", {"w:val": "single", "w:sz": "6", "w:space": "0", "w:color": "000000"})

                if isinstance(cell_val, list):
                    for line_txt, lb, la in cell_val:
                        self.add_plain_para(line_txt, align=la, size_pt=font_size, bold=lb,
                                            space_before=20, space_after=20, line=276, parent=tc)
                else:
                    raw = str(cell_val).strip()
                    if not raw or raw in ("-", "–", "—"):
                        raw = "-"
                    clean = strip_md(raw)
                    p_sp = 15 if vpad_override is not None else 25
                    if is_hdr:
                        al = "left" if (len(clean) > 10 or not center_short_col0) else "center"
                        self.add_rich_para(raw, align=al, size_pt=font_size, base_bold=True,
                                           space_before=p_sp + 5, space_after=p_sp + 5, line=260, parent=tc)
                    else:
                        is_center = (
                            clean == "-"
                            or (center_short_col0 and c_idx == 0 and len(clean) <= 6)
                            or clean in ("Đạt", "An toàn")
                        )
                        al = "center" if is_center else "left"
                        self.add_rich_para(raw, align=al, size_pt=font_size, base_bold=False,
                                           space_before=p_sp, space_after=p_sp, line=260, parent=tc)

        self.body.append(tbl)
        if trailing_space:
            self.add_plain_para("", size_pt=6, space_before=0, space_after=60, line=120)
        return tbl

    def insert_dynamic_list(self, placeholder_elem, field_instr, entries, page_map, is_toc=True):
        parent = placeholder_elem.getparent()
        idx = list(parent).index(placeholder_elem)
        parent.remove(placeholder_elem)

        built_paras = []
        for i, item in enumerate(entries):
            if is_toc:
                level, text, bm, _is_roman = item
                style = f"TOC{level}"
                left_ind = (level - 1) * 320
                bold = (level == 1)
            else:
                text, bm = item
                style = "TableofFigures"
                left_ind = 0
                bold = False

            p = el("w", "p")
            ppr = sub(p, "w", "pPr")
            sub(ppr, "w", "pStyle", {"w:val": style})
            tabs = sub(ppr, "w", "tabs")
            sub(tabs, "w", "tab", {"w:val": "right", "w:leader": "dot", "w:pos": str(TEXT_WIDTH_TWIPS)})
            sub(ppr, "w", "spacing", {"w:before": "30" if bold else "15", "w:after": "45", "w:line": "276", "w:lineRule": "auto"})
            if left_ind:
                sub(ppr, "w", "ind", {"w:left": str(left_ind)})

            if i == 0:
                rb = sub(p, "w", "r")
                sub(rb, "w", "fldChar", {"w:fldCharType": "begin"})
                ri = sub(p, "w", "r")
                it = sub(ri, "w", "instrText", text=field_instr)
                it.set(qn("xml", "space"), "preserve")
                rs = sub(p, "w", "r")
                sub(rs, "w", "fldChar", {"w:fldCharType": "separate"})

            hl = sub(p, "w", "hyperlink", {"w:anchor": bm, "w:history": "1"})
            rt = sub(hl, "w", "r")
            rt.append(self.make_rpr(size_pt=12.5, bold=bold))
            tt = sub(rt, "w", "t", text=text)
            tt.set(qn("xml", "space"), "preserve")

            rtab = sub(hl, "w", "r")
            rtab.append(self.make_rpr(size_pt=12.5, bold=bold))
            sub(rtab, "w", "tab")

            self._append_field(hl, f" PAGEREF {bm} \\h ", str(page_map.get(bm, "1")), size_pt=12.5, bold=bold)

            if i == len(entries) - 1:
                re_ = sub(p, "w", "r")
                sub(re_, "w", "fldChar", {"w:fldCharType": "end"})

            built_paras.append(p)

        for off, p in enumerate(built_paras):
            parent.insert(idx + off, p)

    def build_styles_xml(self):
        return f'''<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:styles xmlns:w="{W_NS}">
  <w:docDefaults>
    <w:rPrDefault>
      <w:rPr>
        <w:rFonts w:ascii="Times New Roman" w:hAnsi="Times New Roman" w:cs="Times New Roman" w:eastAsia="Times New Roman"/>
        <w:sz w:val="26"/><w:szCs w:val="26"/>
        <w:lang w:val="vi-VN" w:eastAsia="vi-VN" w:bidi="ar-SA"/>
      </w:rPr>
    </w:rPrDefault>
    <w:pPrDefault>
      <w:pPr><w:spacing w:before="120" w:after="120" w:line="288" w:lineRule="auto"/></w:pPr>
    </w:pPrDefault>
  </w:docDefaults>
  <w:style w:type="paragraph" w:default="1" w:styleId="Normal"><w:name w:val="Normal"/><w:qFormat/></w:style>
  <w:style w:type="paragraph" w:styleId="Heading1">
    <w:name w:val="heading 1"/><w:basedOn w:val="Normal"/><w:next w:val="Normal"/><w:qFormat/>
    <w:pPr><w:keepNext/><w:keepLines/><w:outlineLvl w:val="0"/><w:jc w:val="center"/></w:pPr>
    <w:rPr><w:b/><w:bCs/><w:sz w:val="28"/><w:szCs w:val="28"/></w:rPr>
  </w:style>
  <w:style w:type="paragraph" w:styleId="Heading2">
    <w:name w:val="heading 2"/><w:basedOn w:val="Normal"/><w:next w:val="Normal"/><w:qFormat/>
    <w:pPr><w:keepNext/><w:keepLines/><w:outlineLvl w:val="1"/><w:jc w:val="both"/></w:pPr>
    <w:rPr><w:b/><w:bCs/><w:sz w:val="26"/><w:szCs w:val="26"/></w:rPr>
  </w:style>
  <w:style w:type="paragraph" w:styleId="Heading3">
    <w:name w:val="heading 3"/><w:basedOn w:val="Normal"/><w:next w:val="Normal"/><w:qFormat/>
    <w:pPr><w:keepNext/><w:keepLines/><w:outlineLvl w:val="2"/><w:jc w:val="both"/></w:pPr>
    <w:rPr><w:b/><w:bCs/><w:i/><w:iCs/><w:sz w:val="26"/><w:szCs w:val="26"/></w:rPr>
  </w:style>
  <w:style w:type="paragraph" w:styleId="Caption">
    <w:name w:val="caption"/><w:basedOn w:val="Normal"/><w:next w:val="Normal"/><w:qFormat/>
    <w:rPr><w:b/><w:bCs/><w:sz w:val="26"/><w:szCs w:val="26"/></w:rPr>
  </w:style>
  <w:style w:type="paragraph" w:styleId="TOC1">
    <w:name w:val="toc 1"/><w:basedOn w:val="Normal"/><w:next w:val="Normal"/>
    <w:rPr><w:b/><w:sz w:val="25"/><w:szCs w:val="25"/></w:rPr>
  </w:style>
  <w:style w:type="paragraph" w:styleId="TOC2">
    <w:name w:val="toc 2"/><w:basedOn w:val="Normal"/><w:next w:val="Normal"/>
    <w:pPr><w:ind w:left="320"/></w:pPr>
    <w:rPr><w:sz w:val="25"/><w:szCs w:val="25"/></w:rPr>
  </w:style>
  <w:style w:type="paragraph" w:styleId="TOC3">
    <w:name w:val="toc 3"/><w:basedOn w:val="Normal"/><w:next w:val="Normal"/>
    <w:pPr><w:ind w:left="640"/></w:pPr>
    <w:rPr><w:sz w:val="25"/><w:szCs w:val="25"/></w:rPr>
  </w:style>
  <w:style w:type="paragraph" w:styleId="TableofFigures">
    <w:name w:val="table of figures"/><w:basedOn w:val="Normal"/><w:next w:val="Normal"/>
    <w:rPr><w:sz w:val="25"/><w:szCs w:val="25"/></w:rPr>
  </w:style>
  <w:style w:type="paragraph" w:styleId="Header"><w:name w:val="header"/><w:basedOn w:val="Normal"/></w:style>
</w:styles>'''

    def save(self, out_path):
        rels_items = [
            '<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>',
            '<Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/settings" Target="settings.xml"/>',
            '<Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/header" Target="header1.xml"/>',
            '<Relationship Id="rId4" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/header" Target="header2.xml"/>',
        ]
        for rid, fname, _ in self.media:
            rels_items.append(
                f'<Relationship Id="{rid}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/{fname}"/>'
            )

        doc_rels = f'<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="{REL_NS}">{"".join(rels_items)}</Relationships>'
        root_rels = f'''<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="{REL_NS}">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties" Target="docProps/core.xml"/>
</Relationships>'''

        content_types = f'''<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="{CT_NS}">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Default Extension="png" ContentType="image/png"/>
  <Default Extension="jpeg" ContentType="image/jpeg"/>
  <Default Extension="svg" ContentType="image/svg+xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
  <Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>
  <Override PartName="/word/settings.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.settings+xml"/>
  <Override PartName="/word/header1.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.header+xml"/>
  <Override PartName="/word/header2.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.header+xml"/>
  <Override PartName="/docProps/core.xml" ContentType="application/vnd.openxmlformats-package.core-properties+xml"/>
</Types>'''

        hdr_empty = f'<?xml version="1.0" encoding="UTF-8" standalone="yes"?><w:hdr xmlns:w="{W_NS}"><w:p/></w:hdr>'
        hdr_num = f'''<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:hdr xmlns:w="{W_NS}">
  <w:p>
    <w:pPr><w:pStyle w:val="Header"/><w:spacing w:before="0" w:after="0" w:line="240" w:lineRule="auto"/><w:jc w:val="center"/></w:pPr>
    <w:r><w:rPr><w:rFonts w:ascii="Times New Roman" w:hAnsi="Times New Roman" w:cs="Times New Roman"/><w:sz w:val="26"/><w:szCs w:val="26"/></w:rPr><w:fldChar w:fldCharType="begin"/></w:r>
    <w:r><w:rPr><w:rFonts w:ascii="Times New Roman" w:hAnsi="Times New Roman" w:cs="Times New Roman"/><w:sz w:val="26"/><w:szCs w:val="26"/></w:rPr><w:instrText xml:space="preserve"> PAGE </w:instrText></w:r>
    <w:r><w:rPr><w:rFonts w:ascii="Times New Roman" w:hAnsi="Times New Roman" w:cs="Times New Roman"/><w:sz w:val="26"/><w:szCs w:val="26"/></w:rPr><w:fldChar w:fldCharType="separate"/></w:r>
    <w:r><w:rPr><w:rFonts w:ascii="Times New Roman" w:hAnsi="Times New Roman" w:cs="Times New Roman"/><w:sz w:val="26"/><w:szCs w:val="26"/></w:rPr><w:t>1</w:t></w:r>
    <w:r><w:rPr><w:rFonts w:ascii="Times New Roman" w:hAnsi="Times New Roman" w:cs="Times New Roman"/><w:sz w:val="26"/><w:szCs w:val="26"/></w:rPr><w:fldChar w:fldCharType="end"/></w:r>
  </w:p>
</w:hdr>'''

        settings_xml = f'''<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:settings xmlns:w="{W_NS}">
  <w:updateFields w:val="true"/>
  <w:zoom w:percent="100"/>
  <w:defaultTabStop w:val="720"/>
  <w:characterSpacingControl w:val="doNotCompress"/>
</w:settings>'''

        core_xml = '''<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<cp:coreProperties xmlns:cp="http://schemas.openxmlformats.org/package/2006/metadata/core-properties"
                   xmlns:dc="http://purl.org/dc/elements/1.1/">
  <dc:title>Đồ án 4 - Xây dựng hệ thống phân phối và chấm điểm mã nguồn tự động đa ngôn ngữ, tích hợp cơ chế cô lập an toàn trên nền tảng Kubernetes</dc:title>
  <dc:creator>Nguyễn Trung Kiên</dc:creator>
</cp:coreProperties>'''

        with zipfile.ZipFile(out_path, "w", zipfile.ZIP_DEFLATED) as z:
            z.writestr("[Content_Types].xml", content_types)
            z.writestr("_rels/.rels", root_rels)
            z.writestr("docProps/core.xml", core_xml)
            z.writestr("word/document.xml", etree.tostring(self.doc, xml_declaration=True, encoding="UTF-8", standalone="yes"))
            z.writestr("word/_rels/document.xml.rels", doc_rels)
            z.writestr("word/styles.xml", self.build_styles_xml())
            z.writestr("word/settings.xml", settings_xml)
            z.writestr("word/header1.xml", hdr_empty)
            z.writestr("word/header2.xml", hdr_num)
            for _, fname, data in self.media:
                z.writestr(f"word/media/{fname}", data)


# ==============================================================================
# MARKDOWN PARSER & DIAGRAM RESOLVER
# ==============================================================================

def resolve_diagram_paths(md_img_rel):
    base = os.path.basename(md_img_rel)
    stem = os.path.splitext(base)[0]

    d_png = os.path.join(DIAGRAMS_DIR, f"{stem}.png")
    d_svg = os.path.join(DIAGRAMS_DIR, f"{stem}.svg")
    if os.path.exists(d_png):
        return d_png, (d_svg if os.path.exists(d_svg) else None)

    resolved = os.path.normpath(os.path.join(DRAFT_DIR, md_img_rel))
    if not os.path.exists(resolved):
        resolved = os.path.normpath(os.path.join(REPORT_DIR, md_img_rel))
    sibling_svg = os.path.splitext(resolved)[0] + ".svg"
    return resolved, (sibling_svg if os.path.exists(sibling_svg) else None)


def parse_md_table(lines, start_idx):
    def split_row(line):
        s = line.strip()
        if s.startswith("|"):
            s = s[1:]
        if s.endswith("|"):
            s = s[:-1]
        return [c.strip() for c in s.split("|")]

    headers = split_row(lines[start_idx])
    i = start_idx + 2
    rows = []
    while i < len(lines) and lines[i].strip().startswith("|"):
        rows.append(split_row(lines[i]))
        i += 1
    return headers, rows, i


def render_markdown_chapter(b, md_text, chapter_page_break=True, is_intro=False):
    lines = md_text.splitlines()
    i = 0
    n = len(lines)
    in_references = False

    while i < n:
        line = lines[i].strip()

        if not line or line == "---" or line.startswith("*(Ghi chú: Xuất trực tiếp"):
            i += 1
            continue

        # Headings
        if line.startswith("# "):
            title = line[2:].strip()
            in_references = ("TÀI LIỆU THAM KHẢO" in title.upper())
            b.add_heading(1, title, page_break_before=chapter_page_break, is_roman=False, is_intro=is_intro)
            chapter_page_break = True
            i += 1
            continue
        if line.startswith("## "):
            title = line[3:].strip()
            b.add_heading(2, title, is_roman=False, is_intro=is_intro)
            i += 1
            continue
        if line.startswith("### "):
            title = line[4:].strip()
            b.add_heading(3, title, is_roman=False, is_intro=is_intro)
            i += 1
            continue
        if line.startswith("#### "):
            title = line[5:].strip()
            b.add_heading(3, title, is_roman=False, is_intro=is_intro)
            i += 1
            continue

        # Display equation: $$expr || (2.1)$$
        m_eq = re.match(r"^\$\$(.+?)\|\|\s*(\([^)]+\))\s*\$\$$", line)
        if m_eq:
            b.add_equation(m_eq.group(1).strip(), m_eq.group(2).strip())
            i += 1
            continue

        # Table footnote (*Chú thích: ...*) per QĐ 345/2025 Table 1.1: 11pt, italic, left-aligned
        m_note = re.match(r"^\*(Chú thích:.+)\*$", line)
        if m_note:
            b.add_rich_para(m_note.group(1), align="left", size_pt=11, base_italic=True,
                            space_before=40, space_after=120, line=264, first_line=0)
            i += 1
            continue

        # Blockquote screenshot placeholder
        if line.startswith(">"):
            note = line.lstrip(">").strip().strip("`")
            b.add_screenshot_placeholder(note)
            i += 1
            continue

        # Image: ![alt](path)
        m_img = re.match(r"^!\[([^\]]*)\]\(([^)]+)\)$", line)
        if m_img:
            rel_path = m_img.group(2).strip()
            png_p, svg_p = resolve_diagram_paths(rel_path)
            if os.path.exists(png_p):
                fname_l = os.path.basename(png_p).lower()
                if any(k in fname_l for k in ("01_system", "02_submission", "04_single", "database", "usecase_overview", "fig3_4_security_demo")):
                    max_h = 18.8
                else:
                    max_h = 14.5
                b.add_image(png_p, svg_path=svg_p, max_w_cm=15.6, max_h_cm=max_h)
            else:
                b.add_screenshot_placeholder(f"[Không tìm thấy ảnh: {rel_path}]")
            i += 1
            continue

        # Caption: **Hình X.Y.** ... or **Bảng X.Y.** ...
        m_cap = re.match(r"^\*\*(Hình|Bảng)\s+(\d+)\.(\d+)\.\*\*\s*(.+)$", line)
        if m_cap:
            lbl_type = m_cap.group(1)
            ch_num = int(m_cap.group(2))
            seq_num = int(m_cap.group(3))
            cap_title = m_cap.group(4).strip()
            b.add_caption(lbl_type, ch_num, seq_num, cap_title, is_table=(lbl_type == "Bảng"))
            i += 1
            continue

        # Markdown table (three-line style per QĐ 345/2025 §1.2.3)
        if line.startswith("|") and i + 1 < n and re.match(r"^\|[\s:\-|]+\|$", lines[i + 1].strip()):
            headers, rows, next_i = parse_md_table(lines, i)
            # Check if a table footnote immediately follows
            look = next_i
            while look < n and not lines[look].strip():
                look += 1
            has_footnote = (look < n and lines[look].strip().startswith("*Chú thích:"))
            b.add_white_table(headers, rows, font_size=11.0, three_line=True, trailing_space=(not has_footnote))
            i = next_i
            continue

        # Unordered bullet (- ...)
        if line.startswith("- "):
            bullet_md = line[2:].strip()
            b.add_rich_para("-   " + bullet_md, align="both", size_pt=13, space_before=60, space_after=60,
                            line=288, left_indent=567, hanging=284)
            i += 1
            continue

        # Numbered list (1. ...)
        m_num = re.match(r"^(\d+\.)\s+(.+)$", line)
        if m_num:
            num_prefix, rest_md = m_num.group(1), m_num.group(2)
            b.add_rich_para(f"**{num_prefix}** {rest_md}", align="both", size_pt=13, space_before=60, space_after=60,
                            line=288, left_indent=567, hanging=284)
            i += 1
            continue

        # References ([1] ...) — QĐ 345/2025 §1.3.3: 13pt, hanging indent 1.0cm (567 twips)
        if in_references and re.match(r"^\[\d+\]\s+", line):
            b.add_rich_para(line, align="left", size_pt=13, space_before=60, space_after=80,
                            line=288, left_indent=567, hanging=567)
            i += 1
            continue

        # Normal body paragraph (QĐ 345/2025 §1.2.1.1: 13pt, line 1.2, before/after 6pt, first-line 1cm)
        para_lines = [line]
        i += 1
        while i < n:
            nxt = lines[i].strip()
            if (not nxt or nxt == "---" or nxt.startswith("#") or nxt.startswith("|")
                    or nxt.startswith("- ") or nxt.startswith(">") or nxt.startswith("![")
                    or nxt.startswith("$$") or nxt.startswith("*Chú thích:")
                    or re.match(r"^\*\*(Hình|Bảng)\s+\d+\.\d+\.\*\*", nxt)
                    or re.match(r"^\d+\.\s+", nxt) or re.match(r"^\[\d+\]\s+", nxt)):
                break
            para_lines.append(nxt)
            i += 1
        full_para = " ".join(para_lines)
        b.add_rich_para(full_para, align="both", size_pt=13, space_before=120, space_after=120,
                        line=288, first_line=567)


def extract_section(md_text, heading_title):
    pattern = rf"^## {re.escape(heading_title)}\s*$"
    lines = md_text.splitlines()
    start = None
    for idx, l in enumerate(lines):
        if re.match(pattern, l.strip()):
            start = idx + 1
            break
    if start is None:
        return ""
    out = []
    for l in lines[start:]:
        if l.strip().startswith("## ") or l.strip() == "---":
            break
        out.append(l)
    return "\n".join(out).strip()


def promote_intro_headings(intro_body):
    """
    Single-pass promotion for LỜI MỞ ĐẦU:
      ### -> ##  (Heading2: 1. LÝ DO CHỌN ĐỀ TÀI, 2. MỤC TIÊU NGHIÊN CỨU, ...)
      #### -> ### (Heading3: 2.1. Mục tiêu tổng quát, 2.2. Mục tiêu cụ thể)
    Avoids nested re.sub bug that previously flattened #### into ##!
    """
    def repl(m):
        hashes = m.group(1)
        return "## " if len(hashes) == 3 else "### "
    return "# LỜI MỞ ĐẦU\n\n" + re.sub(r"^(#{3,4})\s+", repl, intro_body, flags=re.M)


def build_report(out_path, page_map=None):
    page_map = page_map or {}
    b = ReportDocxBuilder()

    logo_path = os.path.join(DIAGRAMS_DIR, "ctut_logo.png")
    md_front = open(os.path.join(DRAFT_DIR, "01_PHAN_MO_DAU_VA_THU_TUC.md"), encoding="utf-8").read()
    md_ch1 = open(os.path.join(DRAFT_DIR, "02_CHUONG_1_CO_SO_LY_THUYET_VA_PHAM_VI.md"), encoding="utf-8").read()
    md_ch2 = open(os.path.join(DRAFT_DIR, "03_CHUONG_2_PHUONG_PHAP_PHAN_TICH_VA_THIET_KE.md"), encoding="utf-8").read()
    md_ch3 = open(os.path.join(DRAFT_DIR, "04_CHUONG_3_KET_QUA_THUC_HIEN_VA_THAO_LUAN.md"), encoding="utf-8").read()
    md_ch4 = open(os.path.join(DRAFT_DIR, "05_CHUONG_4_KET_LUAN_VA_TAI_LIEU_THAM_KHAO.md"), encoding="utf-8").read()

    # ==================================================================
    # SECTION 1: TRANG BÌA CHÍNH (BM 2.1) & TRANG BÌA PHỤ (BM 2.2)
    # ==================================================================
    # Page 1: Bìa chính (BM 2.1)
    b.add_plain_para("TRƯỜNG ĐẠI HỌC KỸ THUẬT – CÔNG NGHỆ CẦN THƠ", align="center", size_pt=14, bold=False, space_before=160, space_after=40, line=276)
    b.add_plain_para("KHOA CÔNG NGHỆ THÔNG TIN", align="center", size_pt=14, bold=True, space_before=0, space_after=30, line=276)
    b.add_plain_para("────────────────────", align="center", size_pt=10, space_before=0, space_after=240, line=240)
    b.add_image(logo_path, max_w_cm=3.5, max_h_cm=3.5, space_before=60, space_after=360, keep_next=False)
    b.add_plain_para("ĐỒ ÁN CÔNG NGHỆ THÔNG TIN 4", align="center", size_pt=16, bold=True, space_before=120, space_after=80, line=276)
    b.add_plain_para("Ngành: Công nghệ thông tin", align="center", size_pt=14, bold=True, space_before=0, space_after=380, line=276)

    b.add_plain_para("XÂY DỰNG HỆ THỐNG PHÂN PHỐI VÀ CHẤM ĐIỂM", align="center", size_pt=16, bold=True, space_before=60, space_after=60, line=320)
    b.add_plain_para("MÃ NGUỒN TỰ ĐỘNG ĐA NGÔN NGỮ, TÍCH HỢP CƠ CHẾ", align="center", size_pt=16, bold=True, space_before=0, space_after=60, line=320)
    b.add_plain_para("CÔ LẬP AN TOÀN TRÊN NỀN TẢNG KUBERNETES", align="center", size_pt=16, bold=True, space_before=0, space_after=920, line=320)

    b.add_plain_para("NGUYỄN TRUNG KIÊN", align="center", size_pt=14, bold=True, space_before=260, space_after=4200, line=276)
    b.add_plain_para("Cần Thơ, năm 2026", align="center", size_pt=14, bold=True, space_before=120, space_after=0, line=276)

    # Page 2: Bìa phụ (BM 2.2)
    b.add_page_break()
    b.add_plain_para("TRƯỜNG ĐẠI HỌC KỸ THUẬT – CÔNG NGHỆ CẦN THƠ", align="center", size_pt=14, bold=False, space_before=160, space_after=40, line=276)
    b.add_plain_para("KHOA CÔNG NGHỆ THÔNG TIN", align="center", size_pt=14, bold=True, space_before=0, space_after=30, line=276)
    b.add_plain_para("────────────────────", align="center", size_pt=10, space_before=0, space_after=220, line=240)
    b.add_image(logo_path, max_w_cm=3.5, max_h_cm=3.5, space_before=60, space_after=320, keep_next=False)
    b.add_plain_para("ĐỒ ÁN CÔNG NGHỆ THÔNG TIN 4", align="center", size_pt=16, bold=True, space_before=100, space_after=60, line=276)
    b.add_plain_para("Ngành: Công nghệ thông tin", align="center", size_pt=14, bold=True, space_before=0, space_after=300, line=276)

    b.add_plain_para("XÂY DỰNG HỆ THỐNG PHÂN PHỐI VÀ CHẤM ĐIỂM", align="center", size_pt=16, bold=True, space_before=60, space_after=60, line=320)
    b.add_plain_para("MÃ NGUỒN TỰ ĐỘNG ĐA NGÔN NGỮ, TÍCH HỢP CƠ CHẾ", align="center", size_pt=16, bold=True, space_before=0, space_after=60, line=320)
    b.add_plain_para("CÔ LẬP AN TOÀN TRÊN NỀN TẢNG KUBERNETES", align="center", size_pt=16, bold=True, space_before=0, space_after=700, line=320)

    b.add_white_table(
        headers=None,
        rows=[[
            [("Cán bộ hướng dẫn:", False, "left"), ("ThS. NGUYỄN VĂN CHÍ", True, "left")],
            [("Sinh viên thực hiện:", False, "left"), ("NGUYỄN TRUNG KIÊN", True, "left"), ("MSSV: CNTT2311018", True, "left")]
        ]],
        col_widths=[4535, 4536],
        font_size=14,
        borderless=True,
        three_line=False,
        trailing_space=False
    )
    b.add_plain_para("Cần Thơ, năm 2026", align="center", size_pt=14, bold=True, space_before=3200, space_after=0, line=276)
    b.add_section_break(b.make_sect_pr(with_cover_border=True, header_rid="rId3"))

    # ==================================================================
    # SECTION 2: NHẬN XÉT GVHD & CBPB, LỜI CAM ĐOAN (No page numbers)
    # ==================================================================
    review_pages = [
        ("NHẬN XÉT CỦA GIẢNG VIÊN HƯỚNG DẪN", "Giảng viên hướng dẫn", "Họ và tên GVHD: ThS. Nguyễn Văn Chí"),
        ("NHẬN XÉT CỦA CÁN BỘ PHẢN BIỆN", "Cán bộ phản biện", "Họ và tên CBPB: …………………………………………………………"),
    ]
    for idx_nx, (title_nx, role_label, lecturer_line) in enumerate(review_pages):
        if idx_nx > 0:
            b.add_page_break()
        b.add_plain_para(title_nx, align="center", size_pt=14, bold=True, space_before=80, space_after=180, line=288)
        b.add_plain_para("Tên đề tài: Xây dựng hệ thống phân phối và chấm điểm mã nguồn tự động đa ngôn ngữ, tích hợp cơ chế cô lập an toàn trên nền tảng Kubernetes.",
                         align="both", size_pt=13, space_before=40, space_after=80, line=288)
        b.add_plain_para("Sinh viên thực hiện: Nguyễn Trung Kiên — MSSV: CNTT2311018", align="left", size_pt=13, space_before=40, space_after=80, line=288)
        b.add_plain_para(lecturer_line, align="left", size_pt=13, space_before=40, space_after=140, line=288)
        for _ in range(13):
            p_dot = el("w", "p")
            ppr_d = sub(p_dot, "w", "pPr")
            tabs_d = sub(ppr_d, "w", "tabs")
            sub(tabs_d, "w", "tab", {"w:val": "right", "w:leader": "dot", "w:pos": str(TEXT_WIDTH_TWIPS)})
            sub(ppr_d, "w", "spacing", {"w:before": "40", "w:after": "80", "w:line": "340", "w:lineRule": "auto"})
            r_dot = sub(p_dot, "w", "r")
            r_dot.append(b.make_rpr(size_pt=13))
            sub(r_dot, "w", "tab")
            b.body.append(p_dot)
        b.add_white_table(
            headers=None,
            rows=[[
                [("", False, "left")],
                [
                    ("Cần Thơ, ngày …… tháng …… năm 2026", False, "center"),
                    (role_label, True, "center"),
                    ("(Ký và ghi rõ họ tên)", False, "center"),
                ]
            ]],
            col_widths=[4200, 4871],
            font_size=13,
            borderless=True,
            three_line=False,
            trailing_space=False
        )

    # Lời cam đoan
    b.add_page_break()
    b.add_plain_para("LỜI CAM ĐOAN", align="center", size_pt=14, bold=True, space_before=120, space_after=220, line=288)
    cam_doan = extract_section(md_front, "LỜI CAM ĐOAN")
    for para in [p.strip() for p in cam_doan.split("\n\n") if p.strip()]:
        if para.startswith("*Cần Thơ") or para.startswith("**Nguyễn Trung Kiên"):
            continue
        b.add_rich_para(para.replace("\n", " "), align="both", size_pt=13, space_before=120, space_after=120, line=288, first_line=567)
    b.add_plain_para("", space_before=160, space_after=80)
    b.add_white_table(
        headers=None,
        rows=[[
            [("", False, "left")],
            [
                ("Cần Thơ, ngày …… tháng …… năm 2026", False, "center"),
                ("Sinh viên thực hiện", True, "center"),
                ("(Ký và ghi rõ họ tên)", False, "center"),
                ("", False, "center"),
                ("", False, "center"),
                ("Nguyễn Trung Kiên", True, "center"),
            ]
        ]],
        col_widths=[4200, 4871],
        font_size=13,
        borderless=True,
        three_line=False,
        trailing_space=False
    )
    b.add_section_break(b.make_sect_pr(with_cover_border=False, header_rid="rId3"))

    # ==================================================================
    # SECTION 3: FRONT MATTER WITH ROMAN NUMERALS (i, ii, iii...)
    # Lời cảm ơn -> Tóm lược -> Mục lục -> Danh mục viết tắt -> Hình vẽ -> Bảng biểu
    # ==================================================================
    # Lời cảm ơn (starts page i)
    b.add_heading(1, "LỜI CẢM ƠN", page_break_before=False, is_roman=True)
    cam_on = extract_section(md_front, "LỜI CẢM ƠN")
    for para in [p.strip() for p in cam_on.split("\n\n") if p.strip()]:
        is_closing = para.startswith("Xin trân trọng")
        b.add_rich_para(para.replace("\n", " "), align="left" if is_closing else "both",
                        size_pt=13, base_italic=is_closing, space_before=120, space_after=120, line=288, first_line=567)

    # Tóm lược (starts page ii)
    b.add_heading(1, "TÓM LƯỢC", page_break_before=True, is_roman=True)
    tom_luoc = extract_section(md_front, "TÓM LƯỢC")
    for para in [p.strip() for p in tom_luoc.split("\n\n") if p.strip()]:
        is_kw = para.startswith("**Từ khóa:")
        b.add_rich_para(para.replace("\n", " "), align="both", size_pt=13,
                        space_before=160 if is_kw else 120, space_after=120, line=288,
                        first_line=0 if is_kw else 567)

    # Mục lục (not Heading1 so it doesn't list itself)
    b.add_plain_para("MỤC LỤC", align="center", size_pt=14, bold=True,
                     space_before=120, space_after=180, line=288, page_break_before=True)
    toc_ph = b.add_plain_para("[TOC_PH]")

    # Danh mục các từ viết tắt và thuật ngữ
    b.add_heading(1, "DANH MỤC CÁC TỪ VIẾT TẮT VÀ THUẬT NGỮ", page_break_before=True, is_roman=True)
    abbr_sec = extract_section(md_front, "DANH MỤC CÁC TỪ VIẾT TẮT VÀ THUẬT NGỮ")
    abbr_lines = abbr_sec.splitlines()
    for idx, l in enumerate(abbr_lines):
        if l.strip().startswith("|") and idx + 1 < len(abbr_lines) and "---" in abbr_lines[idx + 1]:
            hdrs, rows, _ = parse_md_table(abbr_lines, idx)
            b.add_white_table(hdrs, rows, col_widths=[1950, 2900, 4221], font_size=10.0,
                              three_line=True, trailing_space=False, vpad_override=35, center_short_col0=False)
            break

    # Danh mục hình vẽ (BEFORE Danh mục bảng biểu per QĐ 345/2025 §1.1!)
    b.add_heading(1, "DANH MỤC HÌNH VẼ", page_break_before=True, is_roman=True)
    lof_ph = b.add_plain_para("[LOF_PH]")

    # Danh mục bảng biểu
    b.add_heading(1, "DANH MỤC BẢNG BIỂU", page_break_before=True, is_roman=True)
    lot_ph = b.add_plain_para("[LOT_PH]")

    b.add_section_break(b.make_sect_pr(with_cover_border=False, header_rid="rId4", page_num_fmt="lowerRoman", page_num_start=1))

    # ==================================================================
    # SECTION 4: MAIN CONTENT WITH ARABIC NUMERALS (1, 2, 3...)
    # Lời mở đầu -> Chương 1..4 -> Tài liệu tham khảo
    # ==================================================================
    intro_body = extract_section(md_front, "LỜI MỞ ĐẦU")
    intro_promoted = promote_intro_headings(intro_body)
    render_markdown_chapter(b, intro_promoted, chapter_page_break=False, is_intro=True)

    render_markdown_chapter(b, md_ch1, chapter_page_break=True)
    render_markdown_chapter(b, md_ch2, chapter_page_break=True)
    render_markdown_chapter(b, md_ch3, chapter_page_break=True)
    render_markdown_chapter(b, md_ch4, chapter_page_break=True)

    # Inject dynamic TOC, LOF, LOT with exact measured Roman + Arabic page numbers
    b.insert_dynamic_list(toc_ph, ' TOC \\o "1-3" \\h \\z \\u ', b.toc_entries, page_map, is_toc=True)
    b.insert_dynamic_list(lof_ph, ' TOC \\h \\z \\c "Hình" ', b.fig_entries, page_map, is_toc=False)
    b.insert_dynamic_list(lot_ph, ' TOC \\h \\z \\c "Bảng" ', b.tbl_entries, page_map, is_toc=False)

    # Final Section 4 properties (top-center Arabic page number starting at 1)
    b.body.append(b.make_sect_pr(with_cover_border=False, header_rid="rId4", page_num_fmt="decimal", page_num_start=1))

    b.save(out_path)
    return b.toc_entries, b.tbl_entries, b.fig_entries


def measure_pages(docx_path, toc_entries, tbl_entries, fig_entries):
    out_dir = "/tmp/doc_verify_final"
    os.makedirs(out_dir, exist_ok=True)
    subprocess.run([
        "libreoffice", "-env:UserInstallation=file:///tmp/lo_profile",
        "--headless", "--convert-to", "pdf", "--outdir", out_dir, docx_path
    ], check=True, env={**os.environ, "HOME": "/tmp"})
    pdf_path = os.path.join(out_dir, os.path.splitext(os.path.basename(docx_path))[0] + ".pdf")

    info = subprocess.check_output(["pdfinfo", pdf_path], text=True)
    total_pages = int(re.search(r"Pages:\s+(\d+)", info).group(1))

    def norm_match(s):
        s = re.sub(r"\s+", " ", s).strip()
        s = re.sub(r"\s*[-–—]\s*", "", s)
        return s

    pages_text = {}
    for p in range(1, total_pages + 1):
        txt = subprocess.check_output(["pdftotext", "-f", str(p), "-l", str(p), pdf_path, "-"], text=True)
        pages_text[p] = norm_match(txt)

    # Section 3 (Roman i) starts at LỜI CẢM ƠN
    sec3_pdf_start = 6
    for p in range(1, total_pages + 1):
        if "LỜI CẢM ƠN" in pages_text[p] and "Trong suốt quá trình học tập" in pages_text[p]:
            sec3_pdf_start = p
            break

    # Section 4 (Arabic 1) starts at LỜI MỞ ĐẦU body
    sec4_pdf_start = sec3_pdf_start + 5
    for p in range(sec3_pdf_start + 1, total_pages + 1):
        if "LỜI MỞ ĐẦU" in pages_text[p] and "LÝ DO CHỌN ĐỀ TÀI" in pages_text[p] and "MỤC LỤC" not in pages_text[p]:
            sec4_pdf_start = p
            break

    page_map = {}

    # 1. Measure Roman front-matter headings in Section 3
    cur_roman_p = sec3_pdf_start
    for _, text, bm, is_roman in toc_entries:
        if not is_roman:
            continue
        needle = norm_match(text)
        for p in range(cur_roman_p, sec4_pdf_start):
            # Avoid matching inside MỤC LỤC itself
            if "MỤC LỤC" in pages_text[p] and needle != "MỤC LỤC":
                continue
            # Also avoid matching TOC overflow page (which contains CHƯƠNG 1. CƠ SỞ...)
            if "CHƯƠNG 1. CƠ SỞ LÝ THUYẾT" in pages_text[p]:
                continue
            if needle in pages_text[p]:
                page_map[bm] = to_roman(p - sec3_pdf_start + 1)
                cur_roman_p = p
                break

    # 2. Measure Arabic main-content headings in Section 4
    cur_min_p = sec4_pdf_start
    for _, text, bm, is_roman in toc_entries:
        if is_roman:
            continue
        needle = norm_match(text)
        for p in range(cur_min_p, total_pages + 1):
            if needle in pages_text[p]:
                page_map[bm] = str(p - sec4_pdf_start + 1)
                cur_min_p = p
                break

    # 3. Measure Figures & Tables in Section 4
    for entries in (tbl_entries, fig_entries):
        cap_min_p = sec4_pdf_start
        for full_label, bm in entries:
            parts = full_label.split(". ", 1)
            needle = norm_match(parts[1] if len(parts) > 1 else full_label)
            for p in range(cap_min_p, total_pages + 1):
                if needle in pages_text[p]:
                    page_map[bm] = str(p - sec4_pdf_start + 1)
                    cap_min_p = p
                    break

    return page_map, total_pages, sec3_pdf_start, sec4_pdf_start, pdf_path


if __name__ == "__main__":
    toc_e, tbl_e, fig_e = build_report(OUT_DOCX)
    pmap, total_p, s3_start, s4_start, pdf_p = measure_pages(OUT_DOCX, toc_e, tbl_e, fig_e)
    print(f"Pass 1: {total_p} total pages (Roman starts p.{s3_start}, Arabic starts p.{s4_start}, main={total_p - s4_start + 1} pages; {len(toc_e)} TOC / {len(tbl_e)} Tables / {len(fig_e)} Figures)")

    toc_e, tbl_e, fig_e = build_report(OUT_DOCX, page_map=pmap)
    pmap2, total_p2, s3_start2, s4_start2, pdf_p = measure_pages(OUT_DOCX, toc_e, tbl_e, fig_e)
    print(f"Pass 2: {total_p2} total pages (Roman starts p.{s3_start2}, Arabic starts p.{s4_start2}, main={total_p2 - s4_start2 + 1} pages)")

    if pmap != pmap2:
        print("Page numbers shifted slightly after filling TOC — running Pass 3 to lock...")
        toc_e, tbl_e, fig_e = build_report(OUT_DOCX, page_map=pmap2)
        pmap3, total_p2, s3_start2, s4_start2, pdf_p = measure_pages(OUT_DOCX, toc_e, tbl_e, fig_e)
        assert pmap2 == pmap3, f"Unstable pagination: {pmap2} vs {pmap3}"
        pmap2 = pmap3

    missing = [bm for (_, _, bm, _) in toc_e if bm not in pmap2] + [bm for (_, bm) in tbl_e + fig_e if bm not in pmap2]
    assert not missing, f"Missing page numbers for bookmarks: {missing}"
    assert total_p2 < 60, f"HARD LIMIT VIOLATED: {total_p2} pages >= 60!"
    print(f"SUCCESS! Final report locked at {total_p2} total pages ({total_p2 - s4_start2 + 1} main content pages, < 60 limit): {OUT_DOCX}")

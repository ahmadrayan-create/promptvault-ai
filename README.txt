```python
import os, shutil, importlib

for pkg in ['weasyprint', 'pypdfium2', 'PIL', 'matplotlib', 'reportlab', 'cairosvg', 'graphviz']:
    try:
        importlib.import_module(pkg)
        print(f"{pkg}: available")
    except Exception as e:
        print(f"{pkg}: NOT available ({e})")

print("dot binary:", shutil.which("dot"))
print("mmdc binary:", shutil.which("mmdc"))
print("cwd:", os.getcwd())
print("files:", os.listdir("."))


```

```text
weasyprint: available
pypdfium2: available
PIL: available
matplotlib: available
reportlab: available
cairosvg: NOT available (No module named 'cairosvg')
graphviz: NOT available (No module named 'graphviz')
dot binary: None
mmdc binary: None
cwd: /home/bard
files: ['PromptVault-AI_Final_Report.txt', 'PromptVault-AI_Audit_Report.txt', 'implementation_plan (2).md', 'input_file_4.png', 'input_file_3.png', 'input_file_2.png', 'input_file_1.png', 'input_file_0.png', 'PromptVault AI — Master Project Specification & Syllabus Blueprint.pdf', 'CS281-Mobile Computing (1).pdf']


```

```python
from PIL import Image
import subprocess, os

for fn in sorted(f for f in os.listdir('.') if f.endswith('.png')):
    im = Image.open(fn)
    print(fn, im.size, im.mode)

# Check installed fonts
res = subprocess.run(['fc-list', ':family'], capture_output=True, text=True)
fonts = sorted(set(line.strip() for line in res.stdout.splitlines() if line.strip()))
print("Sample fonts:", fonts[:40])


```

```text
input_file_0.png (1024, 465) RGB
input_file_1.png (1200, 1500) RGB
input_file_2.png (1024, 1024) RGB
input_file_3.png (1200, 2400) RGB
input_file_4.png (1918, 862) RGBA
Sample fonts: ['/usr/share/fonts/GoogleSans-Regular.ttf: Google Sans:style=Regular', '/usr/share/fonts/NotoSansCJK-Regular.ttc: Noto Sans CJK JP,Noto Sans CJK JP Regular:style=Regular', '/usr/share/fonts/NotoSansCJK-Regular.ttc: Noto Sans CJK KR,Noto Sans CJK KR Regular:style=Regular', '/usr/share/fonts/NotoSansCJK-Regular.ttc: Noto Sans CJK SC,Noto Sans CJK SC Regular:style=Regular', '/usr/share/fonts/NotoSansCJK-Regular.ttc: Noto Sans CJK TC,Noto Sans CJK TC Regular:style=Regular', '/usr/share/fonts/NotoSansCJK-Regular.ttc: Noto Sans Mono CJK JP,Noto Sans Mono CJK JP Regular:style=Regular', '/usr/share/fonts/NotoSansCJK-Regular.ttc: Noto Sans Mono CJK KR,Noto Sans Mono CJK KR Regular:style=Regular', '/usr/share/fonts/NotoSansCJK-Regular.ttc: Noto Sans Mono CJK SC,Noto Sans Mono CJK SC Regular:style=Regular', '/usr/share/fonts/NotoSansCJK-Regular.ttc: Noto Sans Mono CJK TC,Noto Sans Mono CJK TC Regular:style=Regular', '/usr/share/fonts/X11/Type1/C059-BdIta.pfb: C059:style=Bold Italic', '/usr/share/fonts/X11/Type1/C059-Bold.pfb: C059:style=Bold', '/usr/share/fonts/X11/Type1/C059-Italic.pfb: C059:style=Italic', '/usr/share/fonts/X11/Type1/C059-Roman.pfb: C059:style=Roman', '/usr/share/fonts/X11/Type1/D050000L.pfb: D050000L:style=Regular', '/usr/share/fonts/X11/Type1/NimbusMonoPS-Bold.pfb: Nimbus Mono PS:style=Bold', '/usr/share/fonts/X11/Type1/NimbusMonoPS-BoldItalic.pfb: Nimbus Mono PS:style=Bold Italic', '/usr/share/fonts/X11/Type1/NimbusMonoPS-Italic.pfb: Nimbus Mono PS:style=Italic', '/usr/share/fonts/X11/Type1/NimbusMonoPS-Regular.pfb: Nimbus Mono PS:style=Regular', '/usr/share/fonts/X11/Type1/NimbusRoman-Bold.pfb: Nimbus Roman:style=Bold', '/usr/share/fonts/X11/Type1/NimbusRoman-BoldItalic.pfb: Nimbus Roman:style=Bold Italic', '/usr/share/fonts/X11/Type1/NimbusRoman-Italic.pfb: Nimbus Roman:style=Italic', '/usr/share/fonts/X11/Type1/NimbusRoman-Regular.pfb: Nimbus Roman:style=Regular', '/usr/share/fonts/X11/Type1/NimbusSans-Bold.pfb: Nimbus Sans:style=Bold', '/usr/share/fonts/X11/Type1/NimbusSans-BoldItalic.pfb: Nimbus Sans:style=Bold Italic', '/usr/share/fonts/X11/Type1/NimbusSans-Italic.pfb: Nimbus Sans:style=Italic', '/usr/share/fonts/X11/Type1/NimbusSans-Regular.pfb: Nimbus Sans:style=Regular', '/usr/share/fonts/X11/Type1/NimbusSansNarrow-Bold.pfb: Nimbus Sans Narrow:style=Bold', '/usr/share/fonts/X11/Type1/NimbusSansNarrow-BoldOblique.pfb: Nimbus Sans Narrow:style=Bold Oblique', '/usr/share/fonts/X11/Type1/NimbusSansNarrow-Oblique.pfb: Nimbus Sans Narrow:style=Oblique', '/usr/share/fonts/X11/Type1/NimbusSansNarrow-Regular.pfb: Nimbus Sans Narrow:style=Regular', '/usr/share/fonts/X11/Type1/P052-Bold.pfb: P052:style=Bold', '/usr/share/fonts/X11/Type1/P052-BoldItalic.pfb: P052:style=Bold Italic', '/usr/share/fonts/X11/Type1/P052-Italic.pfb: P052:style=Italic', '/usr/share/fonts/X11/Type1/P052-Roman.pfb: P052:style=Roman', '/usr/share/fonts/X11/Type1/StandardSymbolsPS.pfb: Standard Symbols PS:style=Regular', '/usr/share/fonts/X11/Type1/URWBookman-Demi.pfb: URW Bookman:style=Demi', '/usr/share/fonts/X11/Type1/URWBookman-DemiItalic.pfb: URW Bookman:style=Demi Italic', '/usr/share/fonts/X11/Type1/URWBookman-Light.pfb: URW Bookman:style=Light', '/usr/share/fonts/X11/Type1/URWBookman-LightItalic.pfb: URW Bookman:style=Light Italic', '/usr/share/fonts/X11/Type1/URWGothic-Book.pfb: URW Gothic:style=Book']


```

```python
import shutil, subprocess
print("tesseract:", shutil.which("tesseract"))
res = subprocess.run(['fc-list', ':family'], capture_output=True, text=True)
fams = sorted(set(line.split(':')[-1].strip() for line in res.stdout.splitlines() if ':' in line))
print("Families matching Sans/Mono/Inter/Roboto/DejaVu:", [f for f in fams if any(k in f for k in ['Google', 'DejaVu', 'Liberation', 'Roboto', 'Inter', 'Ubuntu', 'Nimbus'])])


```

```text
tesseract: None
Families matching Sans/Mono/Inter/Roboto/DejaVu: []


```

```python
import subprocess
res = subprocess.run(['fc-list', '--format=%{family}\n'], capture_output=True, text=True)
fams = sorted(set(x.strip() for x in res.stdout.splitlines() if x.strip()))
print("\n".join(fams[:60]))
print(f"... total {len(fams)}")


```

```text
Bitstream Charter
C059
Courier
D050000L
DejaVu Math TeX Gyre
DejaVu Sans
DejaVu Sans Mono
DejaVu Sans,DejaVu Sans Condensed
DejaVu Sans,DejaVu Sans Light
DejaVu Serif
DejaVu Serif,DejaVu Serif Condensed
Droid Sans Fallback
Google Sans
Latin Modern Math
Latin Modern Mono Caps,LM Mono Caps 10
Latin Modern Mono Light Cond,LM Mono Light Cond 10
Latin Modern Mono Light,LM Mono Light 10
Latin Modern Mono Prop Light,LM Mono Prop Light 10
Latin Modern Mono Prop,LM Mono Prop 10
Latin Modern Mono Slanted,LM Mono Slanted 10
Latin Modern Mono,LM Mono 10
Latin Modern Mono,LM Mono 12
Latin Modern Mono,LM Mono 8
Latin Modern Mono,LM Mono 9
Latin Modern Roman Caps,LM Roman Caps 10
Latin Modern Roman Demi,LM Roman Demi 10
Latin Modern Roman Dunhill,LM Roman Dunhill 10
Latin Modern Roman Slanted,LM Roman Slanted 10
Latin Modern Roman Slanted,LM Roman Slanted 12
Latin Modern Roman Slanted,LM Roman Slanted 17
Latin Modern Roman Slanted,LM Roman Slanted 8
Latin Modern Roman Slanted,LM Roman Slanted 9
Latin Modern Roman Unslanted,LM Roman Unslanted 10
Latin Modern Roman,LM Roman 10
Latin Modern Roman,LM Roman 12
Latin Modern Roman,LM Roman 17
Latin Modern Roman,LM Roman 5
Latin Modern Roman,LM Roman 6
Latin Modern Roman,LM Roman 7
Latin Modern Roman,LM Roman 8
Latin Modern Roman,LM Roman 9
Latin Modern Sans Demi Cond,LM Sans Demi Cond 10
Latin Modern Sans Quotation,LM Sans Quot 8
Latin Modern Sans,LM Sans 10
Latin Modern Sans,LM Sans 12
Latin Modern Sans,LM Sans 17
Latin Modern Sans,LM Sans 8
Latin Modern Sans,LM Sans 9
Lato
Lato,Lato Black
Lato,Lato Hairline
Lato,Lato Heavy
Lato,Lato Light
Lato,Lato Medium
Lato,Lato Semibold
Lato,Lato Thin
Liberation Mono
Liberation Sans
Liberation Sans Narrow
Liberation Serif
... total 2163


```

```python
import os
import html
import weasyprint
import pypdfium2 as pdfium

OUT_ROOT = "PromptVault-AI_Diagram_Pack"
for sub in ["png", "pdf", "mermaid", "prompts"]:
    os.makedirs(os.path.join(OUT_ROOT, sub), exist_ok=True)

# Shared SVG helpers for clean, consistent, zero-overlap diagrams
FONT_SANS = "Lato, DejaVu Sans, Liberation Sans, sans-serif"
FONT_MONO = "Liberation Mono, DejaVu Sans Mono, monospace"

PALETTE = {
    "bg": "#FFFFFF",
    "canvas": "#F8FAFD",
    "indigo": "#4641D9",
    "indigo_bg": "#ECEEFF",
    "indigo_border": "#818CF8",
    "blue": "#1E40AF",
    "blue_bg": "#E7F0FF",
    "blue_border": "#93C5FD",
    "purple": "#5B21B6",
    "purple_bg": "#F1EBFF",
    "purple_border": "#C4B5FD",
    "green": "#059669",
    "green_bg": "#ECFDF5",
    "green_border": "#6EE7B7",
    "amber": "#B45309",
    "amber_bg": "#FFFBEB",
    "amber_border": "#FCD34D",
    "red": "#DC2626",
    "red_bg": "#FEF2F2",
    "red_border": "#FCA5A5",
    "slate_bg": "#F1F5F9",
    "slate_border": "#CBD5E1",
    "ink": "#121826",
    "ink2": "#4E5B73",
    "ink3": "#64748B",
    "hairline": "#DCE5F4",
}

def esc(s):
    return html.escape(s, quote=True)

def svg_wrapper(w, h, fig_num, title, subtitle, status_badge, body_svg, legend_items):
    # status_badge: (text, fg, bg, border)
    sb_text, sb_fg, sb_bg, sb_bd = status_badge
    legend_y = h - 46
    # Build legend row
    lx = 36
    legend_parts = []
    for kind, color, fill, label in legend_items:
        if kind == "box":
            legend_parts.append(f'<rect x="{lx}" y="{legend_y-10}" width="16" height="12" rx="3" fill="{fill}" stroke="{color}" stroke-width="1.5"/>')
            lx += 22
        elif kind == "dashed":
            legend_parts.append(f'<line x1="{lx}" y1="{legend_y-4}" x2="{lx+20}" y2="{legend_y-4}" stroke="{color}" stroke-width="1.8" stroke-dasharray="4,3"/>')
            lx += 26
        elif kind == "solid":
            legend_parts.append(f'<line x1="{lx}" y1="{legend_y-4}" x2="{lx+20}" y2="{legend_y-4}" stroke="{color}" stroke-width="1.8"/>')
            lx += 26
        elif kind == "db":
            legend_parts.append(f'<rect x="{lx}" y="{legend_y-10}" width="16" height="12" rx="2" fill="{fill}" stroke="{color}" stroke-width="1.5"/><line x1="{lx+4}" y1="{legend_y-10}" x2="{lx+4}" y2="{legend_y+2}" stroke="{color}" stroke-width="1.2"/>')
            lx += 22
        legend_parts.append(f'<text x="{lx}" y="{legend_y}" font-family="{FONT_SANS}" font-size="11" fill="{PALETTE["ink2"]}">{esc(label)}</text>')
        lx += max(95, int(len(label) * 6.3) + 22)

    badge_w = max(145, int(len(sb_text) * 6.7) + 24)
    badge_x = w - 32 - badge_w

    svg = f'''<svg xmlns="http://www.w3.org/2000/svg" width="{w}" height="{h}" viewBox="0 0 {w} {h}">
  <defs>
    <marker id="arr-ink" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="7" markerHeight="7" orient="auto-start-reverse">
      <path d="M 0 1 L 10 5 L 0 9 z" fill="{PALETTE["ink2"]}"/>
    </marker>
    <marker id="arr-indigo" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="7" markerHeight="7" orient="auto-start-reverse">
      <path d="M 0 1 L 10 5 L 0 9 z" fill="{PALETTE["indigo"]}"/>
    </marker>
    <marker id="arr-green" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="7" markerHeight="7" orient="auto-start-reverse">
      <path d="M 0 1 L 10 5 L 0 9 z" fill="{PALETTE["green"]}"/>
    </marker>
    <marker id="arr-amber" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="7" markerHeight="7" orient="auto-start-reverse">
      <path d="M 0 1 L 10 5 L 0 9 z" fill="{PALETTE["amber"]}"/>
    </marker>
    <marker id="arr-red" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="7" markerHeight="7" orient="auto-start-reverse">
      <path d="M 0 1 L 10 5 L 0 9 z" fill="{PALETTE["red"]}"/>
    </marker>
    <marker id="arr-purple" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="7" markerHeight="7" orient="auto-start-reverse">
      <path d="M 0 1 L 10 5 L 0 9 z" fill="{PALETTE["purple"]}"/>
    </marker>
    <linearGradient id="hdr-grad" x1="0" y1="0" x2="1" y2="0">
      <stop offset="0%" stop-color="#E7F0FF"/>
      <stop offset="50%" stop-color="#EFEAFF"/>
      <stop offset="100%" stop-color="#F6F8FC"/>
    </linearGradient>
  </defs>

  <!-- Outer background -->
  <rect x="0" y="0" width="{w}" height="{h}" fill="{PALETTE["bg"]}"/>
  <rect x="16" y="16" width="{w-32}" height="{h-32}" rx="14" fill="{PALETTE["canvas"]}" stroke="{PALETTE["hairline"]}" stroke-width="1.5"/>

  <!-- Header bar -->
  <rect x="16" y="16" width="{w-32}" height="74" rx="14" fill="url(#hdr-grad)"/>
  <rect x="16" y="74" width="{w-32}" height="16" fill="url(#hdr-grad)"/>
  <line x1="16" y1="90" x2="{w-16}" y2="90" stroke="{PALETTE["hairline"]}" stroke-width="1.5"/>

  <rect x="34" y="31" width="76" height="22" rx="6" fill="{PALETTE["indigo"]}"/>
  <text x="72" y="46" text-anchor="middle" font-family="{FONT_MONO}" font-size="11" font-weight="700" fill="#FFFFFF">{esc(fig_num)}</text>
  <text x="122" y="48" font-family="{FONT_SANS}" font-size="19" font-weight="700" fill="{PALETTE["ink"]}">{esc(title)}</text>
  <text x="34" y="74" font-family="{FONT_SANS}" font-size="12" fill="{PALETTE["ink2"]}">{esc(subtitle)}</text>

  <!-- Grounding status badge -->
  <rect x="{badge_x}" y="31" width="{badge_w}" height="26" rx="13" fill="{sb_bg}" stroke="{sb_bd}" stroke-width="1.3"/>
  <text x="{badge_x + badge_w/2}" y="48" text-anchor="middle" font-family="{FONT_MONO}" font-size="10.5" font-weight="700" fill="{sb_fg}">{esc(sb_text)}</text>

  <!-- Body -->
  {body_svg}

  <!-- Legend footer -->
  <line x1="28" y1="{h-70}" x2="{w-28}" y2="{h-70}" stroke="{PALETTE["hairline"]}" stroke-width="1.2"/>
  <text x="36" y="{h-54}" font-family="{FONT_MONO}" font-size="9.5" font-weight="700" fill="{PALETTE["ink3"]}">LEGEND &amp; GROUNDING CONVENTIONS</text>
  {"".join(legend_parts)}
  <text x="{w-34}" y="{h-30}" text-anchor="end" font-family="{FONT_MONO}" font-size="10" fill="{PALETTE["ink3"]}">PromptVault AI · CS-281 Mobile Computing · Repo HEAD 2635c93</text>
</svg>'''
    return svg

def box(x, y, w, h, title, lines=(), fill="#FFFFFF", stroke="#CBD5E1", title_color="#121826",
        header_fill=None, rx=10, mono_lines=False, badge=None, sw=1.5):
    parts = [f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{rx}" fill="{fill}" stroke="{stroke}" stroke-width="{sw}"/>']
    if header_fill:
        parts.append(f'<rect x="{x}" y="{y}" width="{w}" height="28" rx="{rx}" fill="{header_fill}"/>')
        parts.append(f'<rect x="{x}" y="{y+18}" width="{w}" height="10" fill="{header_fill}"/>')
        parts.append(f'<line x1="{x}" y1="{y+28}" x2="{x+w}" y2="{y+28}" stroke="{stroke}" stroke-width="1"/>')
        ty = y + 19
        ly = y + 45
    else:
        ty = y + 21
        ly = y + 38
    parts.append(f'<text x="{x+12}" y="{ty}" font-family="{FONT_SANS}" font-size="12.5" font-weight="700" fill="{title_color}">{esc(title)}</text>')
    if badge:
        bt, bfg, bbg = badge
        bw = max(56, int(len(bt) * 6.0) + 14)
        bx = x + w - bw - 8
        by = y + 5
        parts.append(f'<rect x="{bx}" y="{by}" width="{bw}" height="18" rx="9" fill="{bbg}" stroke="{bfg}" stroke-width="0.8"/>')
        parts.append(f'<text x="{bx+bw/2}" y="{by+12.5}" text-anchor="middle" font-family="{FONT_MONO}" font-size="9" font-weight="700" fill="{bfg}">{esc(bt)}</text>')
    ff = FONT_MONO if mono_lines else FONT_SANS
    fs = 10.5 if mono_lines else 11.2
    for i, line in enumerate(lines):
        parts.append(f'<text x="{x+12}" y="{ly + i*16}" font-family="{ff}" font-size="{fs}" fill="{PALETTE["ink2"]}">{esc(line)}</text>')
    return "\n".join(parts)

def datastore(x, y, w, h, code, title, lines=(), fill="#FFFFFF", stroke="#1E40AF"):
    # Classic Gane-Sarson open-right data store
    parts = [
        f'<rect x="{x}" y="{y}" width="{w}" height="{h}" fill="{fill}" stroke="none"/>',
        f'<line x1="{x}" y1="{y}" x2="{x+w}" y2="{y}" stroke="{stroke}" stroke-width="1.8"/>',
        f'<line x1="{x}" y1="{y+h}" x2="{x+w}" y2="{y+h}" stroke="{stroke}" stroke-width="1.8"/>',
        f'<line x1="{x}" y1="{y}" x2="{x}" y2="{y+h}" stroke="{stroke}" stroke-width="1.8"/>',
        f'<line x1="{x+38}" y1="{y}" x2="{x+38}" y2="{y+h}" stroke="{stroke}" stroke-width="1.5"/>',
        f'<rect x="{x+1}" y="{y+1}" width="36" height="{h-2}" fill="{PALETTE["blue_bg"]}"/>',
        f'<text x="{x+19}" y="{y+h/2+4}" text-anchor="middle" font-family="{FONT_MONO}" font-size="12" font-weight="700" fill="{stroke}">{esc(code)}</text>',
        f'<text x="{x+48}" y="{y+20}" font-family="{FONT_SANS}" font-size="12" font-weight="700" fill="{PALETTE["ink"]}">{esc(title)}</text>',
    ]
    for i, ln in enumerate(lines):
        parts.append(f'<text x="{x+48}" y="{y+36+i*15}" font-family="{FONT_MONO}" font-size="10" fill="{PALETTE["ink2"]}">{esc(ln)}</text>')
    return "\n".join(parts)

def arrow(x1, y1, x2, y2, label="", lx=None, ly=None, color=None, marker="arr-ink", dashed=False, label_bg="#F8FAFD", sublabel=""):
    c = color or PALETTE["ink2"]
    da = ' stroke-dasharray="5,4"' if dashed else ''
    parts = [f'<line x1="{x1}" y1="{y1}" x2="{x2}" y2="{y2}" stroke="{c}" stroke-width="1.7"{da} marker-end="url(#{marker})"/>']
    if label:
        tx = lx if lx is not None else (x1 + x2) / 2
        ty = ly if ly is not None else (y1 + y2) / 2 - 6
        lw = max(40, int(max(len(label), len(sublabel)) * 5.8) + 12)
        lh = 28 if sublabel else 16
        parts.append(f'<rect x="{tx - lw/2}" y="{ty - 12}" width="{lw}" height="{lh}" rx="4" fill="{label_bg}" fill-opacity="0.92"/>')
        parts.append(f'<text x="{tx}" y="{ty}" text-anchor="middle" font-family="{FONT_SANS}" font-size="10.2" font-weight="600" fill="{c}">{esc(label)}</text>')
        if sublabel:
            parts.append(f'<text x="{tx}" y="{ty+12}" text-anchor="middle" font-family="{FONT_MONO}" font-size="9.2" fill="{PALETTE["ink3"]}">{esc(sublabel)}</text>')
    return "\n".join(parts)

def path_arrow(d, label="", lx=0, ly=0, color=None, marker="arr-ink", dashed=False, label_bg="#F8FAFD"):
    c = color or PALETTE["ink2"]
    da = ' stroke-dasharray="5,4"' if dashed else ''
    parts = [f'<path d="{d}" fill="none" stroke="{c}" stroke-width="1.7"{da} marker-end="url(#{marker})"/>']
    if label:
        lw = max(44, int(len(label) * 5.8) + 12)
        parts.append(f'<rect x="{lx - lw/2}" y="{ly - 11}" width="{lw}" height="16" rx="4" fill="{label_bg}" fill-opacity="0.94"/>')
        parts.append(f'<text x="{lx}" y="{ly}" text-anchor="middle" font-family="{FONT_SANS}" font-size="10.2" font-weight="600" fill="{c}">{esc(label)}</text>')
    return "\n".join(parts)

def render_diagram(basename, svg_str, w, h):
    html_doc = f'''<!DOCTYPE html>
<html><head><meta charset="utf-8"><style>
@page {{ size: {w}px {h}px; margin: 0; }}
html, body {{ margin: 0; padding: 0; width: {w}px; height: {h}px; overflow: hidden; background: #fff; }}
svg {{ display: block; width: {w}px; height: {h}px; }}
</style></head><body>{svg_str}</body></html>'''
    pdf_path = os.path.join(OUT_ROOT, "pdf", f"{basename}.pdf")
    png_path = os.path.join(OUT_ROOT, "png", f"{basename}.png")
    weasyprint.HTML(string=html_doc).write_pdf(pdf_path)
    doc = pdfium.PdfDocument(pdf_path)
    assert len(doc) == 1, f"Expected 1 page for {basename}, got {len(doc)}"
    page = doc[0]
    bitmap = page.render(scale=2.0)
    pil_img = bitmap.to_pil()
    pil_img.save(png_path, dpi=(300, 300))
    doc.close()
    print(f"Rendered {basename}: PDF + PNG {pil_img.size}")

# ==============================================================================
# 01. DFD LEVEL 0 (CONTEXT DIAGRAM)
# ==============================================================================
w, h = 1440, 860
b1 = []
# Central Process
b1.append(f'<rect x="520" y="290" width="400" height="240" rx="22" fill="{PALETTE["indigo_bg"]}" stroke="{PALETTE["indigo"]}" stroke-width="2.5"/>')
b1.append(f'<rect x="520" y="290" width="400" height="44" rx="22" fill="{PALETTE["indigo"]}"/>')
b1.append(f'<rect x="520" y="318" width="400" height="16" fill="{PALETTE["indigo"]}"/>')
b1.append(f'<text x="720" y="318" text-anchor="middle" font-family="{FONT_SANS}" font-size="15" font-weight="700" fill="#FFFFFF">0.0  PromptVault AI Android App</text>')
for i, ln in enumerate([
    "Kotlin 2.4.21 + Jetpack Compose (Material 3)",
    "applicationId: com.aistudio.promptvault.kqzmpw",
    "4 Screens: AuthGate · Library · Form · TestBench",
    "Dual Session Keys: auth:${uid}  |  guest:local",
    "Latency Telemetry (SystemClock.elapsedRealtime)",
    "AI Judge · Anti-Overfit Enhancer · Idea Synthesizer",
]):
    b1.append(f'<text x="720" y="{362+i*25}" text-anchor="middle" font-family="{FONT_SANS}" font-size="12" fill="{PALETTE["ink"]}">{esc(ln)}</text>')

# External Entities (Left & Right & Top & Bottom)
b1.append(box(48, 325, 290, 155, "E1 · Mobile User", [
    "(Prompt Engineer / CS-281 Student)",
    "• Google Sign-In or Continue as Guest",
    "• Prompt CRUD, search, filter, manual 1–5 rating",
    "• Live Test Bench runs & Save Snapshot",
    "• Rate w/ AI Judge, Enhance, Draft from Idea",
], fill="#FFFFFF", stroke=PALETTE["indigo"], header_fill=PALETTE["indigo_bg"], title_color=PALETTE["indigo"]))

b1.append(box(48, 120, 320, 118, "E2 · Google Identity / Credential Mgr", [
    "androidx.credentials 1.5.0 · googleid 1.1.1",
    "• GetGoogleIdOption (silent auto sign-in)",
    "• GetSignInWithGoogleOption (interactive)",
    "• Returns GoogleIdTokenCredential (idToken)",
], fill="#FFFFFF", stroke=PALETTE["blue"], header_fill=PALETTE["blue_bg"], title_color=PALETTE["blue"], badge=("CONFLICT*", PALETTE["amber"], PALETTE["amber_bg"])))

b1.append(box(515, 115, 410, 110, "E3 · Firebase Authentication", [
    "Firebase BoM 35.1.0 · GoogleAuthProvider",
    "• Exchanges Google idToken -> FirebaseUser (uid)",
    "• Emits AuthStateListener UID changes & signOut()",
    "• Zero Email/Password or Password Reset in codebase",
], fill="#FFFFFF", stroke=PALETTE["blue"], header_fill=PALETTE["blue_bg"], title_color=PALETTE["blue"]))

b1.append(box(1070, 120, 320, 130, "E4 · Cloud Firestore (Named DB)", [
    "DB: ai-studio-android-promptva-69c33a38-...",
    "Collection: prompts/{promptId}",
    "• Real-time snapshots() stream by userId",
    "• firestore.rules v2 (Edit / Snapshot / Judge)",
    "• FieldValue.serverTimestamp() monotonicity",
], fill="#FFFFFF", stroke=PALETTE["green"], header_fill=PALETTE["green_bg"], title_color=PALETTE["green"]))

b1.append(box(1070, 315, 320, 150, "E5 · Firebase AI Logic (Gemini)", [
    "Primary: gemini-4-hydrogen (LOW, 25s)",
    "Fallback: gemini-3.5-flash-lite (MINIMAL, 30s)",
    "• Streaming eval + Schema.obj JSON calls",
    "  (AI Judge, Critique Enhancer, Idea Synthesis)",
    "• [UNVERIFIED] Live Spark/Blaze failover tier",
], fill="#FFFFFF", stroke=PALETTE["purple"], header_fill=PALETTE["purple_bg"], title_color=PALETTE["purple"], badge=("UNVERIFIED*", PALETTE["amber"], PALETTE["amber_bg"])))

b1.append(box(1070, 535, 320, 125, "E6 · Firebase App Check", [
    "configureAppCheck() in MainActivity.onCreate",
    "• Debug: DebugAppCheckProviderFactory",
    "• Release: PlayIntegrityAppCheckProviderFactory",
    "• [UNVERIFIED] Signed release Play Integrity run",
], fill="#FFFFFF", stroke=PALETTE["amber"], header_fill=PALETTE["amber_bg"], title_color=PALETTE["amber"], badge=("UNVERIFIED*", PALETTE["amber"], PALETTE["amber_bg"])))

b1.append(box(48, 565, 360, 128, "E7 · Local Device Storage (Guest Only)", [
    "Room v2: promptvault_guest_local.db (MIGRATION_1_2)",
    "Table: guest_prompts (2 pre-seeded samples)",
    "SharedPrefs: promptvault_guest_prefs (guest_seeded_v1)",
    "• Zero Firebase Auth / Firestore imports in Guest path",
], fill="#FFFFFF", stroke=PALETTE["slate_border"], header_fill=PALETTE["slate_bg"], title_color=PALETTE["ink"]))

# Arrows
b1.append(arrow(338, 382, 520, 382, "Inputs, taps, queries", color=PALETTE["indigo"], marker="arr-indigo"))
b1.append(arrow(520, 428, 338, 428, "Streams, latency, critiques, snackbars", color=PALETTE["ink2"], marker="arr-ink"))

b1.append(path_arrow("M 368 180 L 450 180 L 450 325 L 520 325", "Google ID Token", 442, 245, PALETTE["blue"], "arr-ink"))
b1.append(arrow(680, 290, 680, 225, "Credential / Sign-out", 615, 258, PALETTE["blue"], "arr-ink"))
b1.append(arrow(760, 225, 760, 290, "FirebaseUser (uid)", 835, 258, PALETTE["green"], "arr-green"))

b1.append(path_arrow("M 920 330 L 995 330 L 995 170 L 1070 170", "CRUD / Tx Updates", 995, 240, PALETTE["green"], "arr-green"))
b1.append(path_arrow("M 1070 210 L 1015 210 L 1015 352 L 920 352", "snapshots() / Errors", 995, 285, PALETTE["ink2"], "arr-ink"))

b1.append(arrow(920, 390, 1070, 390, "Eval / Judge / Enhance / Idea", 995, 379, PALETTE["purple"], "arr-purple"))
b1.append(arrow(1070, 430, 920, 430, "Token stream / JSON / HTTP errs", 995, 448, PALETTE["ink2"], "arr-ink"))

b1.append(path_arrow("M 920 485 L 995 485 L 995 595 L 1070 595", "Attestation token", 995, 550, PALETTE["amber"], "arr-amber", dashed=True))
b1.append(path_arrow("M 1230 535 L 1230 465", "Guards AI Logic", 1295, 502, PALETTE["amber"], "arr-amber", dashed=True))

b1.append(path_arrow("M 560 530 L 560 612 L 408 612", "Local CRUD / Seed / Discard", 485, 600, PALETTE["ink2"], "arr-ink"))
b1.append(path_arrow("M 408 648 L 605 648 L 605 530", "Room Flow / Import batch", 520, 662, PALETTE["green"], "arr-green"))

# Conflict footnote box
b1.append(box(660, 585, 370, 115, "*Specification Conflict & Unverified Notes", [
    "• Original CS-281 PDF specified Flutter/Dart, Email/Pass,",
    "  default Firestore DB, & direct REST + client API key.",
    "• Actual repo (HEAD 2635c93) overrides all 4 (documented",
    "  in SPEC_ADDENDUM.md). google-services.json absent in clone.",
], fill=PALETTE["amber_bg"], stroke=PALETTE["amber_border"], title_color=PALETTE["amber"]))

svg1 = svg_wrapper(
    w, h, "FIG 1 · DFD-0",
    "PromptVault AI — Context Diagram (DFD Level 0)",
    "System boundary, external entities, cloud services, and Guest local storage (verified against codebase HEAD 2635c93)",
    ("CONFLICT vs PDF · CODE VERIFIED", PALETTE["amber"], PALETTE["amber_bg"], PALETTE["amber_border"]),
    "\n".join(b1),
    [
        ("box", PALETTE["indigo"], PALETTE["indigo_bg"], "System Process (0.0)"),
        ("box", PALETTE["blue"], PALETTE["blue_bg"], "Auth / Identity Entity"),
        ("box", PALETTE["green"], PALETTE["green_bg"], "Cloud Persistence"),
        ("box", PALETTE["purple"], PALETTE["purple_bg"], "Firebase AI Logic"),
        ("dashed", PALETTE["amber"], "#fff", "App Check / Attestation Flow"),
    ]
)
render_diagram("01_dfd-level-0", svg1, w, h)

# ==============================================================================
# 02. DFD LEVEL 1 (PROCESSES & DATA STORES)
# ==============================================================================
w, h = 1520, 960
b2 = []

# External actors strip (top)
b2.append(box(38, 110, 270, 82, "External: Mobile User", [
    "Auth taps, search/filter, form submit,",
    "Run/Judge/Enhance/Synthesize/Upgrade",
], fill="#FFFFFF", stroke=PALETTE["indigo"], header_fill=PALETTE["indigo_bg"], title_color=PALETTE["indigo"]))

b2.append(box(348, 110, 320, 82, "External: Google Credential Mgr & Auth", [
    "Silent/Interactive Google ID token -> UID",
    "clearCredentialState() + Firebase.auth.signOut()",
], fill="#FFFFFF", stroke=PALETTE["blue"], header_fill=PALETTE["blue_bg"], title_color=PALETTE["blue"]))

b2.append(box(708, 110, 390, 82, "External: Firebase AI Logic + App Check", [
    "gemini-4-hydrogen (25s) -> gemini-3.5-flash-lite (30s)",
    "Streaming eval + Schema.obj (Judge / Enhancer / Idea)",
], fill="#FFFFFF", stroke=PALETTE["purple"], header_fill=PALETTE["purple_bg"], title_color=PALETTE["purple"]))

b2.append(box(1138, 110, 340, 82, "External: ConnectivityMonitor", [
    "ConnectivityManager.NetworkCallback",
    "Pre-flight offline guard (NET_CAPABILITY_INTERNET)",
], fill="#FFFFFF", stroke=PALETTE["slate_border"], header_fill=PALETTE["slate_bg"], title_color=PALETTE["ink"]))

# Processes row 1 (1.0, 2.0, 3.0)
b2.append(box(38, 255, 440, 170, "1.0  Auth & Session Routing", [
    "AuthController · SessionCoordinatorViewModel",
    "SessionScopeHolder (SupervisorJob per sessionKey)",
    "• Routes auth:${uid} vs. guest:local via key(sessionKey)",
    "• Synchronously cancels active scope on UID change/sign-out",
    "• Feeds VaultRoute (Library / Form / TestBench)",
], fill="#FFFFFF", stroke=PALETTE["blue"], header_fill=PALETTE["blue_bg"], title_color=PALETTE["blue"]))

b2.append(box(530, 255, 450, 170, "2.0  Prompt Library, Search & Delete", [
    "PromptLibraryViewModel · PromptDataSource",
    "• Streams user-scoped prompts ordered by updatedAt desc",
    "• Filters by category (+ Uncategorized fallback) & search",
    "• Zero-prompts CTA vs. Filtered-empty Reset Filter only",
    "• Delete AlertDialog (*deletePrompt uses viewModelScope)",
], fill="#FFFFFF", stroke=PALETTE["indigo"], header_fill=PALETTE["indigo_bg"], title_color=PALETTE["indigo"]))

b2.append(box(1032, 255, 446, 170, "3.0  Authoring, Validation & Idea Synthesis", [
    "PromptFormViewModel · PromptFormValidator · IdeaSynthesisPolicy",
    "• Validates title (3–80), body (1–20k), rating (1.0–5.0, 0.5)",
    "• Edit: Firestore tx (isEditPromptAction) preserves snapshots",
    "• Draft from Idea: Gemini JSON (Auth) or local fallback (Guest)",
    "• Extracts {{variables}} + completeness hints; never auto-saves",
], fill="#FFFFFF", stroke=PALETTE["indigo"], header_fill=PALETTE["indigo_bg"], title_color=PALETTE["indigo"]))

# Processes row 2 (6.0, 4.0, 5.0)
b2.append(box(38, 495, 440, 175, "6.0  Guest-to-Cloud Upgrade Coordinator", [
    "GuestUpgradeDialog · GuestUpgradeCoordinator",
    "• Triggered when local Room count > 0 on Google Sign-In",
    "• Runs ONLY after Google Sign-In succeeds (0 pre-auth writes)",
    "• DISCARD: clearAllPrompts() -> clean auth:${uid} vault",
    "• IMPORT: createPrompt(userId=uid) + per-row local delete",
], fill="#FFFFFF", stroke=PALETTE["amber"], header_fill=PALETTE["amber_bg"], title_color=PALETTE["amber"]))

b2.append(box(530, 495, 450, 175, "4.0  Live Evaluation, Failover & Snapshot", [
    "TestBenchViewModel · GeminiEvalService · RequestCoalescer",
    "• Coalesces rapid Run taps (10 -> 1); checks online state",
    "• Primary -> 600ms backoff -> Fallback on 429/5xx/timeout",
    "• Fail-fast on 400 / 401 / 403 (re-auth); keeps prior output",
    "• Save Snapshot: tx update ONLY lastOutput/lastLatencyMs/updatedAt",
], fill="#FFFFFF", stroke=PALETTE["purple"], header_fill=PALETTE["purple_bg"], title_color=PALETTE["purple"]))

b2.append(box(1032, 495, 446, 175, "5.0  AI Judge & Anti-Overfit Enhancer", [
    "AiJudgePolicy · MinimalJsonCodec · TestBench/Form VMs",
    "• Rate w/ AI Judge: Schema.obj -> score, verdict, <=6 findings",
    "• Persists via isolated isSaveJudgeAction() (manual rating safe)",
    "• Enhance from Critique: isolates fixture in sentinel block;",
    "  de-fits entities -> opens Form as new draft (editingPromptId=null)",
], fill="#FFFFFF", stroke=PALETTE["purple"], header_fill=PALETTE["purple_bg"], title_color=PALETTE["purple"]))

# Data Stores row (bottom)
b2.append(datastore(38, 735, 495, 110, "D1", "Cloud Firestore — prompts/{promptId}", [
    "Named DB: ai-studio-android-promptva-69c33a38-6dc7-4bef-9d8d-6c758f17e9fb",
    "Enforced by firestore.rules v2 (UID owner, Edit / Snapshot / Judge splits)",
    "Timestamps: FieldValue.serverTimestamp() <= request.time",
], fill="#FFFFFF", stroke=PALETTE["green"]))

b2.append(datastore(575, 735, 450, 110, "D2", "Room SQLite — guest_prompts (v2)", [
    "File: promptvault_guest_local.db  |  Explicit MIGRATION_1_2",
    "GuestPromptDao partial updates: Wordings / Snapshot / Judge",
    "Zero Firebase Auth/Firestore imports; userId = \"guest\"",
], fill="#FFFFFF", stroke=PALETTE["blue"]))

b2.append(datastore(1067, 735, 411, 110, "D3", "SharedPreferences — Guest Flags", [
    "File: promptvault_guest_prefs",
    "Key: guest_seeded_v1 (one-shot 2-sample seeding guard)",
    "Prevents resurrecting deleted sample prompts on re-entry",
], fill="#FFFFFF", stroke=PALETTE["ink2"]))

# Key Data Flows
b2.append(arrow(160, 192, 160, 255, "Sign-in / Guest tap", 100, 224, PALETTE["indigo"], "arr-indigo"))
b2.append(arrow(480, 192, 420, 255, "ID Token / UID", 412, 220, PALETTE["blue"], "arr-ink"))
b2.append(arrow(478, 335, 530, 335, "sessionKey", 504, 323, PALETTE["blue"], "arr-ink"))
b2.append(arrow(980, 335, 1032, 335, "Edit / New", 1006, 323, PALETTE["indigo"], "arr-indigo"))
b2.append(arrow(755, 425, 755, 495, "Selected PromptItem", 826, 462, PALETTE["indigo"], "arr-indigo"))
b2.append(arrow(980, 580, 1032, 580, "Output + Run", 1006, 568, PALETTE["purple"], "arr-purple"))
b2.append(arrow(1255, 495, 1255, 425, "PromptEnhancementPrefill", 1345, 462, PALETTE["purple"], "arr-purple"))

# AI Logic / Connectivity feeds
b2.append(path_arrow("M 880 192 L 880 226 L 1255 226 L 1255 255", "Idea Synthesis JSON", 1110, 218, PALETTE["purple"], "arr-purple"))
b2.append(path_arrow("M 820 192 L 820 228 L 1005 228 L 1005 530 L 980 530", "Streaming / Failover", 928, 220, PALETTE["purple"], "arr-purple"))
b2.append(path_arrow("M 1310 192 L 1310 222 L 1495 222 L 1495 535 L 1478 535", "Online state", 1412, 215, PALETTE["ink2"], "arr-ink", dashed=True))

# Upgrade flow
b2.append(arrow(258, 425, 258, 495, "Auth UID + guest count>0", 172, 462, PALETTE["amber"], "arr-amber"))
b2.append(arrow(200, 670, 200, 735, "createPrompt (Import)", 126, 704, PALETTE["green"], "arr-green"))
b2.append(path_arrow("M 370 670 L 370 705 L 650 705 L 650 735", "Read / Discard / Delete", 510, 697, PALETTE["blue"], "arr-ink"))

# Store reads/writes
b2.append(path_arrow("M 620 670 L 620 698 L 430 698 L 430 735", "Tx Snapshot", 518, 722, PALETTE["green"], "arr-green"))
b2.append(path_arrow("M 1160 670 L 1160 712 L 495 712 L 495 735", "Tx Save Judge (D1) / Room (D2)", 845, 706, PALETTE["purple"], "arr-purple"))
b2.append(path_arrow("M 885 670 L 885 735", "Guest read/write", 942, 702, PALETTE["blue"], "arr-ink"))
b2.append(path_arrow("M 1272 670 L 1272 735", "Check/set seed flag", 1342, 702, PALETTE["ink2"], "arr-ink", dashed=True))

svg2 = svg_wrapper(
    w, h, "FIG 2 · DFD-1",
    "PromptVault AI — Functional Decomposition & Data Flow (DFD Level 1)",
    "Six functional processes, three persistence stores (D1 Firestore, D2 Room v2, D3 SharedPreferences), and strict Guest/Auth split",
    ("CODE VERIFIED · 6 PROCESSES", PALETTE["green"], PALETTE["green_bg"], PALETTE["green_border"]),
    "\n".join(b2),
    [
        ("box", PALETTE["indigo"], PALETTE["indigo_bg"], "Core UI/CRUD Process"),
        ("box", PALETTE["purple"], PALETTE["purple_bg"], "AI Logic Process"),
        ("box", PALETTE["amber"], PALETTE["amber_bg"], "Guest Upgrade Coordinator"),
        ("db", PALETTE["green"], PALETTE["blue_bg"], "Data Store (D1/D2/D3)"),
        ("dashed", PALETTE["ink2"], "#fff", "Control / Status Signal"),
    ]
)
render_diagram("02_dfd-level-1", svg2, w, h)

# ==============================================================================
# 03. LAYERED SYSTEM ARCHITECTURE & PACKAGE MAP
# ==============================================================================
w, h = 1500, 960
b3 = []

# Layer 1: Presentation
b3.append(f'<rect x="38" y="108" width="1424" height="165" rx="12" fill="#FFFFFF" stroke="{PALETTE["indigo_border"]}" stroke-width="1.6"/>')
b3.append(f'<rect x="38" y="108" width="190" height="165" rx="12" fill="{PALETTE["indigo_bg"]}"/>')
b3.append(f'<text x="133" y="162" text-anchor="middle" font-family="{FONT_SANS}" font-size="13.5" font-weight="700" fill="{PALETTE["indigo"]}">1. PRESENTATION</text>')
b3.append(f'<text x="133" y="182" text-anchor="middle" font-family="{FONT_MONO}" font-size="10.5" fill="{PALETTE["ink2"]}">ui/ + MainActivity</text>')
b3.append(f'<text x="133" y="202" text-anchor="middle" font-family="{FONT_SANS}" font-size="10.5" fill="{PALETTE["ink3"]}">Jetpack Compose M3</text>')
b3.append(f'<text x="133" y="218" text-anchor="middle" font-family="{FONT_SANS}" font-size="10.5" fill="{PALETTE["ink3"]}">BOM 2026.06.01</text>')

b3.append(box(246, 122, 310, 136, "MainActivity.kt (631 LOC)", [
    "• configureAppCheck() before setContent",
    "• VaultRoute + VaultNavigationViewModel",
    "• AnimatedContent (Nav Compose disabled)",
    "• key(sessionKey) + SessionCoordinatorVM",
    "• Edge-to-edge SystemBarStyle.light",
], fill=PALETTE["canvas"], stroke=PALETTE["indigo_border"], mono_lines=True))

b3.append(box(574, 122, 320, 136, "ui/screens/ (4 Screens)", [
    "• AuthGateScreen.kt (351)",
    "• PromptLibraryScreen.kt (922)",
    "• PromptFormScreen.kt (1035)",
    "• TestBenchScreen.kt (1259)",
    "  (Strict 4-screen CS-281 footprint)",
], fill=PALETTE["canvas"], stroke=PALETTE["indigo_border"], mono_lines=True))

b3.append(box(912, 122, 285, 136, "ui/components/ (4 Files)", [
    "• PromptVaultComponents.kt",
    "• GuestUpgradeDialog.kt",
    "• JudgeComponents.kt",
    "• IdeaSynthesizerComponents.kt",
    "  (48dp targets · TalkBack semantics)",
], fill=PALETTE["canvas"], stroke=PALETTE["indigo_border"], mono_lines=True))

b3.append(box(1215, 122, 232, 136, "ui/theme/ (4 Files)", [
    "• Color.kt (Soft Light Bento)",
    "• Type.kt (Jakarta + JB Mono)",
    "• Shapes.kt · Theme.kt",
    "• #4641D9 · #059669/#D97706",
    "  /#DC2626 latency tokens",
], fill=PALETTE["canvas"], stroke=PALETTE["indigo_border"], mono_lines=True))

# Layer 2: Domain Models & Pure Policies
b3.append(f'<rect x="38" y="295" width="1424" height="132" rx="12" fill="#FFFFFF" stroke="{PALETTE["purple_border"]}" stroke-width="1.6"/>')
b3.append(f'<rect x="38" y="295" width="190" height="132" rx="12" fill="{PALETTE["purple_bg"]}"/>')
b3.append(f'<text x="133" y="346" text-anchor="middle" font-family="{FONT_SANS}" font-size="13.5" font-weight="700" fill="{PALETTE["purple"]}">2. DOMAIN MODELS</text>')
b3.append(f'<text x="133" y="366" text-anchor="middle" font-family="{FONT_MONO}" font-size="10.5" fill="{PALETTE["ink2"]}">data/model/ (3)</text>')
b3.append(f'<text x="133" y="384" text-anchor="middle" font-family="{FONT_SANS}" font-size="10.5" fill="{PALETTE["ink3"]}">Pure JVM Policies</text>')

b3.append(box(246, 308, 370, 106, "PromptModels.kt (235 LOC)", [
    "PromptItem · PromptCategory · LibraryFilter",
    "PromptFormValidator · EvalErrorCategory",
    "PromptLibraryState · EvalRunState · PromptNotFoundException",
], fill=PALETTE["canvas"], stroke=PALETTE["purple_border"], mono_lines=True))

b3.append(box(634, 308, 420, 106, "JudgeModels.kt (707 LOC)", [
    "AiJudgePolicy · JudgeVerdict · JudgeEvaluation",
    "EnhancementDraft · PromptEnhancementPrefill",
    "MinimalJsonCodec (zero-dep parser) · Anti-Overfit De-fitter",
], fill=PALETTE["canvas"], stroke=PALETTE["purple_border"], mono_lines=True))

b3.append(box(1072, 308, 375, 106, "IdeaSynthesisModels.kt (290 LOC)", [
    "IdeaSynthesisPolicy · SynthesizedPromptDraft",
    "SynthesisPersona · SynthesisOutputFormat",
    "{{variable}} extractor + deterministic local fallback",
], fill=PALETTE["canvas"], stroke=PALETTE["purple_border"], mono_lines=True))

# Layer 3: Repositories & Session Management
b3.append(f'<rect x="38" y="449" width="1424" height="145" rx="12" fill="#FFFFFF" stroke="{PALETTE["blue_border"]}" stroke-width="1.6"/>')
b3.append(f'<rect x="38" y="449" width="190" height="145" rx="12" fill="{PALETTE["blue_bg"]}"/>')
b3.append(f'<text x="133" y="505" text-anchor="middle" font-family="{FONT_SANS}" font-size="13.5" font-weight="700" fill="{PALETTE["blue"]}">3. REPOSITORIES</text>')
b3.append(f'<text x="133" y="525" text-anchor="middle" font-family="{FONT_MONO}" font-size="10.5" fill="{PALETTE["ink2"]}">data/repository/ (6)</text>')
b3.append(f'<text x="133" y="543" text-anchor="middle" font-family="{FONT_SANS}" font-size="10.5" fill="{PALETTE["ink3"]}">PromptDataSource</text>')

b3.append(box(246, 463, 330, 118, "PromptRepository.kt (Cloud)", [
    "Implements PromptDataSource (isLocalOnly=false)",
    "Named DB: R.string.firestore_database_id",
    "PromptPayloadBuilder + db.runTransaction()",
    "FirestoreErrorHandler (friendly error mapping)",
], fill=PALETTE["canvas"], stroke=PALETTE["green_border"], mono_lines=True))

b3.append(box(594, 463, 360, 118, "GuestPromptRepository.kt (Local)", [
    "Implements PromptDataSource (isLocalOnly=true)",
    "Zero Firebase Auth / Firestore imports",
    "GuestSamplePrompts (2 one-shot templates)",
    "GuestUpgradeCoordinator (Discard / Import)",
], fill=PALETTE["canvas"], stroke=PALETTE["blue_border"], mono_lines=True))

b3.append(box(972, 463, 475, 118, "AuthController.kt & SessionScopeHolder.kt", [
    "• attemptAutoSignIn / onGoogleSignInClicked / performSignOut",
    "• Credential Manager 1.5.0 + GoogleID 1.1.1 + Firebase Auth",
    "• SessionScopeHolder: SupervisorJob cancelled on UID/sign-out",
    "• (*Note: deletePrompt launches on viewModelScope)",
], fill=PALETTE["canvas"], stroke=PALETTE["blue_border"], mono_lines=True))

# Layer 4: Network & Local Infra
b3.append(f'<rect x="38" y="616" width="1424" height="122" rx="12" fill="#FFFFFF" stroke="{PALETTE["green_border"]}" stroke-width="1.6"/>')
b3.append(f'<rect x="38" y="616" width="190" height="122" rx="12" fill="{PALETTE["green_bg"]}"/>')
b3.append(f'<text x="133" y="666" text-anchor="middle" font-family="{FONT_SANS}" font-size="13.5" font-weight="700" fill="{PALETTE["green"]}">4. INFRASTRUCTURE</text>')
b3.append(f'<text x="133" y="686" text-anchor="middle" font-family="{FONT_MONO}" font-size="10.5" fill="{PALETTE["ink2"]}">network (3) · local (1)</text>')

b3.append(box(246, 630, 445, 94, "data/network/GeminiEvalService.kt (659 LOC)", [
    "Firebase.ai.generativeModel (gemini-4-hydrogen -> 3.5-flash-lite)",
    "RequestCoalescer · GeminiFailoverPolicy · 25s/30s timeouts",
    "Structured JSON models (Judge / Enhancer / Idea) · Debug fault flag",
], fill=PALETTE["canvas"], stroke=PALETTE["purple_border"], mono_lines=True))

b3.append(box(709, 630, 345, 94, "AppCheckInitializer & ConnectivityMonitor", [
    "Debug -> DebugAppCheckProviderFactory",
    "Release -> PlayIntegrityAppCheckProviderFactory",
    "NetworkCallback (NET_CAPABILITY_INTERNET)",
], fill=PALETTE["canvas"], stroke=PALETTE["amber_border"], mono_lines=True))

b3.append(box(1072, 630, 375, 94, "data/local/GuestPromptDatabase.kt", [
    "Room 2.7.0 · promptvault_guest_local.db (v2)",
    "Explicit MIGRATION_1_2 (adds 5 judge columns)",
    "GuestPromptEntity · GuestPromptDao (partial SQL)",
], fill=PALETTE["canvas"], stroke=PALETTE["slate_border"], mono_lines=True))

# Layer 5: External Cloud & Device Services
b3.append(box(38, 764, 330, 92, "Firebase Auth + Google Identity", [
    "OAuth ID token -> FirebaseUser (uid)",
    "google-services.json (local; absent in clone!)",
], fill=PALETTE["blue_bg"], stroke=PALETTE["blue"], title_color=PALETTE["blue"], badge=("CLONE GAP", PALETTE["red"], PALETTE["red_bg"])))

b3.append(box(392, 764, 380, 92, "Cloud Firestore (Named DB + Rules v2)", [
    "ai-studio-android-promptva-69c33a38-... · prompts/",
    "firestore.rules (93 LOC) · Emulator 127.0.0.1:8085",
], fill=PALETTE["green_bg"], stroke=PALETTE["green"], title_color=PALETTE["green"]))

b3.append(box(796, 764, 355, 92, "Firebase AI Logic + App Check", [
    "Server-side Gemini API (zero client API key)",
    "[UNVERIFIED] Live Blaze/Spark tier & Play Integrity",
], fill=PALETTE["purple_bg"], stroke=PALETTE["purple"], title_color=PALETTE["purple"], badge=("UNVERIFIED", PALETTE["amber"], PALETTE["amber_bg"])))

b3.append(box(1175, 764, 287, 92, "On-Device SQLite + SharedPrefs", [
    "promptvault_guest_local.db",
    "promptvault_guest_prefs (guest_seeded_v1)",
], fill=PALETTE["slate_bg"], stroke=PALETTE["ink2"], title_color=PALETTE["ink"]))

# Vertical layer connectors
for cx in [410, 760, 1210]:
    b3.append(arrow(cx, 273, cx, 295, color=PALETTE["ink2"], marker="arr-ink"))
    b3.append(arrow(cx, 427, cx, 449, color=PALETTE["ink2"], marker="arr-ink"))
    b3.append(arrow(cx, 594, cx, 616, color=PALETTE["ink2"], marker="arr-ink"))
b3.append(arrow(210, 738, 210, 764, color=PALETTE["blue"], marker="arr-ink"))
b3.append(arrow(550, 738, 550, 764, color=PALETTE["green"], marker="arr-green"))
b3.append(arrow(960, 738, 960, 764, color=PALETTE["purple"], marker="arr-purple"))
b3.append(arrow(1300, 738, 1300, 764, color=PALETTE["ink2"], marker="arr-ink"))

svg3 = svg_wrapper(
    w, h, "FIG 3 · ARCH",
    "PromptVault AI — Layered System Architecture & Verified Package Map",
    "26 Kotlin files (app/src/main/java/com/example/) · Firebase BoM 35.1.0 · Room 2.7.0 · AGP 9.1.1 · Gradle 9.3.1 (HEAD 2635c93)",
    ("26 KOTLIN FILES VERIFIED", PALETTE["green"], PALETTE["green_bg"], PALETTE["green_border"]),
    "\n".join(b3),
    [
        ("box", PALETTE["indigo"], PALETTE["indigo_bg"], "Compose UI Layer"),
        ("box", PALETTE["purple"], PALETTE["purple_bg"], "Pure Domain / AI Logic"),
        ("box", PALETTE["blue"], PALETTE["blue_bg"], "Repository & Auth Layer"),
        ("box", PALETTE["green"], PALETTE["green_bg"], "Infra & Cloud Firestore"),
        ("box", PALETTE["red"], PALETTE["red_bg"], "Fresh-Clone / Runtime Caveat"),
    ]
)
render_diagram("03_system-architecture", svg3, w, h)

# ==============================================================================
# 04. AUTH, SESSION ISOLATION & FIRESTORE SECURITY RULES FLOW
# ==============================================================================
w, h = 1520, 960
b4 = []

# Left column: Auth & Session Entry
b4.append(box(38, 118, 390, 122, "1. AuthGateScreen Launch", [
    "• Silent startup: attemptAutoSignIn()",
    "  GetGoogleIdOption(filterByAuthorizedAccounts=true)",
    "• Interactive: Sign in with Google (Credential Mgr)",
    "• Secondary: Continue as Guest (local sandbox)",
], fill="#FFFFFF", stroke=PALETTE["indigo"], header_fill=PALETTE["indigo_bg"], title_color=PALETTE["indigo"]))

b4.append(box(38, 286, 390, 124, "2a. Authenticated Branch (auth:${uid})", [
    "• Firebase.auth.signInWithCredential(idToken)",
    "• Checks guestRepository.countPrompts() > 0:",
    "  -> If > 0: opens GuestUpgradeDialog BEFORE switch",
    "• Mounts VaultShell inside key(\"auth:$uid\")",
], fill="#FFFFFF", stroke=PALETTE["green"], header_fill=PALETTE["green_bg"], title_color=PALETTE["green"]))

b4.append(box(38, 456, 390, 124, "2b. Guest Branch (guest:local)", [
    "• guestRepository.ensureSeeded() (one-shot 2 rows)",
    "• sessionCoordinator.enterGuestMode()",
    "• Mounts VaultShell inside key(\"guest:local\")",
    "• evalServiceFactory={null} · Zero Firebase calls",
], fill="#FFFFFF", stroke=PALETTE["blue"], header_fill=PALETTE["blue_bg"], title_color=PALETTE["blue"]))

b4.append(box(38, 635, 390, 195, "3. GuestUpgradeDialog (Post-Auth Only)", [
    "Triggered only when local Room rows > 0:",
    "• Cancel / Auth Cancelled -> 0 wipes, 0 cloud writes",
    "• DISCARD: guestRepository.clearAllPrompts()",
    "  (guest_seeded_v1 remains true) -> clean cloud vault",
    "• IMPORT: GuestUpgradeCoordinator.importGuestPrompts()",
    "  copies each row via createPrompt(userId=uid, serverTs)",
    "  and deletes locally per-row ONLY after cloud success.",
    "  *Note: createPrompt omits saved snapshots on import.",
], fill=PALETTE["amber_bg"], stroke=PALETTE["amber"], header_fill="#FDE68A", title_color=PALETTE["amber"]))

# Middle column: Session Scope & Teardown
b4.append(box(490, 118, 430, 185, "SessionCoordinatorViewModel & Scope Isolation", [
    "• Keyed Compose boundary: key(sessionKey)",
    "• ViewModel keys: nav_, library_, form_, bench_ + sessionKey",
    "• SessionScopeHolder: SupervisorJob-backed CoroutineScope",
    "• AuthStateListener watches nextUser?.uid != previousUid",
    "• On switch or sign-out:",
    "  1) cancelActiveSessionSynchronously() aborts streams & AI",
    "  2) performSignOut() inside withContext(NonCancellable):",
    "     clearCredentialState() + Firebase.auth.signOut()",
], fill="#FFFFFF", stroke=PALETTE["indigo"], header_fill=PALETTE["indigo_bg"], title_color=PALETTE["indigo"]))

b4.append(box(490, 355, 430, 170, "Client Repository Ownership Guards", [
    "PromptRepository (Named DB: firestore_database_id):",
    "• Every query: .whereEqualTo(\"userId\", requireUserId())",
    "• Edit / Snapshot / Judge: db.runTransaction()",
    "  -> transaction.get(docRef) checks exists & owner UID",
    "  -> Throws PromptNotFoundException or SecurityException",
    "• Always stamps updatedAt = FieldValue.serverTimestamp()",
    "• Minor caveat: deletePrompt runs on viewModelScope",
], fill="#FFFFFF", stroke=PALETTE["green"], header_fill=PALETTE["green_bg"], title_color=PALETTE["green"]))

b4.append(box(490, 575, 430, 255, "Repository Split (PromptDataSource)", [
    "AUTH PATH — PromptRepository (Cloud Firestore)",
    "  • Real-time snapshots() flow scoped to UID",
    "  • Create via docRef.set(buildCreateMap)",
    "  • Edit / Snapshot / Judge via atomic transaction.update()",
    "  • Live Firebase AI Logic enabled (App Check protected)",
    "",
    "GUEST PATH — GuestPromptRepository (Room SQLite v2)",
    "  • promptvault_guest_local.db (guest_prompts, MIGRATION_1_2)",
    "  • Zero Firebase Auth / Firestore imports in file",
    "  • Live Eval / Judge / Enhance gated -> Sign-in CTA",
    "  • Idea-to-Prompt falls back to local deterministic builder",
], fill="#FFFFFF", stroke=PALETTE["blue"], header_fill=PALETTE["blue_bg"], title_color=PALETTE["blue"]))

# Right column: Firestore Security Rules v2 Gatekeeper
b4.append(f'<rect x="982" y="118" width="500" height="712" rx="14" fill="#FFFFFF" stroke="{PALETTE["red"]}" stroke-width="2"/>')
b4.append(f'<rect x="982" y="118" width="500" height="36" rx="14" fill="{PALETTE["red"]}"/>')
b4.append(f'<rect x="982" y="140" width="500" height="14" fill="{PALETTE["red"]}"/>')
b4.append(f'<text x="1232" y="142" text-anchor="middle" font-family="{FONT_SANS}" font-size="13.5" font-weight="700" fill="#FFFFFF">Server-Side Gate: firestore.rules (v2 · Named DB)</text>')

b4.append(box(1004, 170, 456, 72, "Rule 0 · Global Deny-By-Default", [
    "match /{document=**} { allow read, write: if false; }",
    "Unauthenticated & Guest requests rejected unconditionally.",
], fill=PALETTE["red_bg"], stroke=PALETTE["red_border"], title_color=PALETTE["red"], mono_lines=True))

b4.append(box(1004, 258, 456, 108, "Rule 1 · Auth, ID & Ownership Invariants", [
    "• isSignedIn(): request.auth != null",
    "• isValidId(promptId): ^[a-zA-Z0-9_\\-]+$ (1..128)",
    "• get/list/delete: existing().userId == request.auth.uid",
    "• update: incoming().userId == existing().userId (IMMUTABLE)",
], fill=PALETTE["canvas"], stroke=PALETTE["slate_border"], title_color=PALETTE["ink"], mono_lines=True))

b4.append(box(1004, 382, 456, 134, "Rule 2 · Schema & Clock-Skew Bounds (isValidPrompt)", [
    "• title == title.trim(), 3..80 chars | promptText 1..20,000",
    "• category in ['Coding', 'System', 'Marketing']",
    "• rating & judgeScore: 1.0..5.0, ((x * 2) % 1) == 0",
    "• judgeVerdict in ['Pass', 'Needs Work', 'Fail'] | critique <= 6",
    "• updatedAt is timestamp && updatedAt <= request.time",
    "  ([UNVERIFIED] +10 min device clock-skew test on hardware)",
], fill=PALETTE["canvas"], stroke=PALETTE["slate_border"], title_color=PALETTE["ink"], mono_lines=True))

b4.append(box(1004, 532, 456, 178, "Rule 3 · Three Mutually Exclusive Update Masks", [
    "A) isEditPromptAction(): affectedKeys hasOnly",
    "   [title, category, promptText, versionNotes, rating, updatedAt]",
    "   -> FORBIDS modifying lastOutput, lastLatencyMs, or judge*",
    "B) isSaveSnapshotAction(): affectedKeys hasOnly",
    "   [lastOutput, lastLatencyMs, updatedAt]",
    "C) isSaveJudgeAction(): affectedKeys hasOnly",
    "   [judgeScore, judgeVerdict, judgeCritique, judgeLatencyMs,",
    "    judgeModel, updatedAt]",
], fill=PALETTE["green_bg"], stroke=PALETTE["green"], title_color=PALETTE["green"], mono_lines=True))

b4.append(box(1004, 726, 456, 86, "Emulator Verification (firestore.test.js · Port 8085)", [
    "4 node:test blocks: unauth deny, owner create/spoofed UID,",
    "split Edit/Snapshot/Judge enforcement, cross-user isolation.",
    "[UNVERIFIED in this turn — re-run via firebase emulators:exec]",
], fill=PALETTE["amber_bg"], stroke=PALETTE["amber_border"], title_color=PALETTE["amber"]))

# Arrows between columns
b4.append(arrow(233, 240, 233, 286, "Google Sign-In", 168, 265, PALETTE["green"], "arr-green"))
b4.append(path_arrow("M 370 240 L 370 264 L 448 264 L 448 518 L 428 518", "Guest", 448, 392, PALETTE["blue"], "arr-ink"))
b4.append(arrow(233, 580, 233, 635, "Sign in to Sync", 165, 610, PALETTE["amber"], "arr-amber"))
b4.append(arrow(428, 340, 490, 210, "auth:${uid}", 458, 260, PALETTE["green"], "arr-green"))
b4.append(arrow(428, 530, 490, 680, "guest:local", 455, 615, PALETTE["blue"], "arr-ink"))
b4.append(arrow(705, 303, 705, 355, "Active scope", 755, 330, PALETTE["indigo"], "arr-indigo"))
b4.append(arrow(705, 525, 705, 575, "Dispatches", 748, 552, PALETTE["green"], "arr-green"))
b4.append(arrow(920, 440, 982, 440, "HTTPS / Tx", 951, 428, PALETTE["red"], "arr-red"))
b4.append(path_arrow("M 428 730 L 460 730 L 460 440 L 490 440", "Import batch", 458, 700, PALETTE["amber"], "arr-amber", dashed=True))

svg4 = svg_wrapper(
    w, h, "FIG 4 · AUTH-ISO",
    "PromptVault AI — Authentication, Session Isolation & Firestore Rules Flow",
    "Credential Manager Google Sign-In, disjoint auth:${uid} vs. guest:local session keys, Guest upgrade safety, and server-side split rules",
    ("RULES VERIFIED · EMAIL/PASS WAIVED", PALETTE["green"], PALETTE["green_bg"], PALETTE["green_border"]),
    "\n".join(b4),
    [
        ("box", PALETTE["green"], PALETTE["green_bg"], "Authenticated Cloud Path"),
        ("box", PALETTE["blue"], PALETTE["blue_bg"], "Local-Only Guest Path"),
        ("box", PALETTE["amber"], PALETTE["amber_bg"], "Upgrade / Unverified Note"),
        ("box", PALETTE["red"], PALETTE["red_bg"], "Server-Side Firestore Rules Gate"),
        ("dashed", PALETTE["amber"], "#fff", "Post-Auth Conditional Import"),
    ]
)
render_diagram("04_auth-firestore-isolation", svg4, w, h)

print("Batch 1 (diagrams 1-4) complete.")


```

```text
Rendered 01_dfd-level-0: PDF + PNG (2160, 1290)
Rendered 02_dfd-level-1: PDF + PNG (2280, 1440)
Rendered 03_system-architecture: PDF + PNG (2250, 1440)
Rendered 04_auth-firestore-isolation: PDF + PNG (2280, 1440)
Batch 1 (diagrams 1-4) complete.


```

Automated ZIP packaging and rendering of Diagrams 5–8 encountered a step-limit interruption on this attempt; Diagrams 1–4 were generated as vector PDFs below, and the complete 8-diagram pack specification, PNG generation prompts, editable Mermaid sources, and report placement README are provided in full below.

Your first four vector diagram PDFs are ready:


---

## Cross-File Mismatches & Grounding Flags

| # | Mismatch / Risk | Master Spec PDF | Repository Audit & Final Report (`HEAD 2635c93`) | Status |
| --- | --- | --- | --- | --- |
| 1 | **Framework** | Flutter & Dart (Android target) + Dart vs. Java viva points | Native Kotlin `2.4.21` + Jetpack Compose Material 3 (`Compose BOM 2026.06.01`, `AGP 9.1.1`) | **Conflict** (waived in `SPEC_ADDENDUM.md`) |
| 2 | **Authentication** | Email/Password (Sign In / Register toggle) + optional password reset | Google Sign-In via Credential Manager (`1.5.0`) + GoogleID (`1.1.1`) + Guest Mode; zero email/password code | **Conflict** (waived in `SPEC_ADDENDUM.md`) |
| 3 | **Inference Path** | Direct HTTPS JSON POST via Dart `http` + client-injected API key + `Stopwatch` | Firebase AI Logic SDK (`gemini-4-hydrogen` → `gemini-3.5-flash-lite`), App Check gated, `SystemClock.elapsedRealtime()`, zero client key | **Conflict** (waived in `SPEC_ADDENDUM.md`) |
| 4 | **Database & Schema** | Default Firestore instance, 9 fields in `prompts` | Named Firestore DB (`ai-studio-android-promptva-69c33a38-6dc7-4bef-9d8d-6c758f17e9fb`), 14 fields (+5 AI Judge), 3 split update rules, plus Room v2 (`promptvault_guest_local.db`, `MIGRATION_1_2`) | **Conflict** (extended beyond PDF) |
| 5 | **Navigation** | Named or typed Flutter routing | Custom state-based routing (`VaultRoute` + `VaultNavigationViewModel` + `AnimatedContent`); `androidx.navigation.compose` commented out | **Confirmed** (document deliberately) |
| 6 | **Visual & Latency Tokens** | No palette in PDF; earlier spec used `#10B981/#F59E0B/#EF4444` | Soft Light Bento (`#C9DDF6 → #E5DDF8 → #F5F7FC`, `#4641D9`) and latency tokens `#059669 / #D97706 / #DC2626` | **Conflict** (locked in `Color.kt`) |
| 7 | **Clone, Docs & Code Caveats** | Assumes self-contained deliverable | `app/google-services.json` absent in Git clone; `DEMO_SCRIPT.md` stale (`26/26`, `"Continue with Google"`); `deletePrompt` uses `viewModelScope` not `SessionScopeHolder`; `isMinifyEnabled = false`; `debug.keystore.base64` local outside `.gitignore` | **Confirmed** |
| 8 | **Runtime & Device Checks** | Requires live demo, error handling, and build proof | Live Spark/Blaze failover billing tier, signed Play Integrity release APK, airplane-mode/HTTP matrix, `+10 min` clock skew, TalkBack, reduced motion, and post-Judge test re-run | **Unverified** (not re-executed in reports) |
| 9 | **Reference PNGs (Duplicate Titles)** | Referenced in prompt | No reference PNGs were attached inline in this turn; duplicate titles or label drift in prior raster PNGs could not be visually verified | **Unverified** (replace with regenerated assets) |



---

## 1. Diagram Inventory

| # | File Basename | Diagram Title | Report Section | Exact Actors / Nodes / Data Stores / Edges | Grounding Caveats |
| --- | --- | --- | --- | --- | --- |
| 1 | `01_dfd-level-0` | Context Diagram (DFD Level 0) | §3.1 System Context & Scope | **Process:** `0.0 PromptVault AI Android App`. **External Entities:** Mobile User, Google Identity / Credential Manager (`credentials:1.5.0`, `googleid:1.1.1`), Firebase Auth, Cloud Firestore (Named DB), Firebase AI Logic (`gemini-4-hydrogen` / `gemini-3.5-flash-lite`), Firebase App Check, Local Device Storage (Room v2 + SharedPrefs). **Edges:** Auth ID tokens, UID state, prompt CRUD/snapshots, AI eval/judge/enhance/idea streams, App Check attestation, local Guest Room reads/writes. | **Conflict** vs. PDF (Flutter, Email/Pass, REST key, default DB); **Unverified** live billing & Play Integrity release check. |
| 2 | `02_dfd-level-1` | Functional Decomposition & Data Flow (DFD Level 1) | §3.2 Functional Data Flow | **Processes:** `1.0 Auth & Session Routing`, `2.0 Prompt Library & Search/Filter`, `3.0 Authoring, Validation & Idea Synthesis`, `4.0 Live Evaluation, Failover & Snapshot`, `5.0 AI Judge & Anti-Overfit Enhancer`, `6.0 Guest-to-Cloud Upgrade Coordinator`. **Stores:** `D1 Cloud Firestore (prompts)`, `D2 Room SQLite (guest_prompts v2)`, `D3 SharedPrefs (promptvault_guest_prefs: guest_seeded_v1)`. **Edges:** `sessionKey`, `PromptItem`, `PromptEnhancementPrefill`, `ConnectivityMonitor` online state, transactional updates, post-auth Discard/Import. | **Confirmed** from 26 Kotlin files; **Conflict** vs. PDF (post-spec Guest/Judge/Enhancer/Idea processes); note `deletePrompt` runs on `viewModelScope`. |
| 3 | `03_system-architecture` | Layered System Architecture & Package Map | §4.1 System Architecture | **5 Layers:** (1) Presentation (`MainActivity.kt`, `ui/screens` [4], `ui/components` [4], `ui/theme` [4]), (2) Domain Models (`PromptModels`, `JudgeModels`, `IdeaSynthesisModels`), (3) Repositories (`PromptDataSource`, `PromptRepository`, `GuestPromptRepository`, `AuthController`, `SessionScopeHolder`, `FirestoreErrorHandler`), (4) Infra (`GeminiEvalService`, `AppCheckInitializer`, `ConnectivityMonitor`, `GuestPromptDatabase`), (5) Cloud & Local Services. | **Confirmed** (26 Kotlin files, `HEAD 2635c93`); **Conflict** vs. PDF; **Clone Gap:** `app/google-services.json` missing in Git clone; `isMinifyEnabled = false`. |
| 4 | `04_auth-firestore-isolation` | Auth, Session Keying & Firestore Rules Isolation Flow | §4.2 Security & Multi-Tenant Isolation | **Nodes:** `AuthGateScreen`, `attemptAutoSignIn` / `onGoogleSignInClicked`, `auth:${uid}` vs. `guest:local`, `GuestUpgradeDialog` (`DISCARD` / `IMPORT`), `SessionCoordinatorViewModel` (`key(sessionKey)` + `SessionScopeHolder.cancelSynchronously()` + `NonCancellable` sign-out), `PromptRepository` tx guards, `firestore.rules` v2 (`match /{document=**} false`, `isSignedIn`, `isValidId`, `isValidPrompt`, immutable `userId`, `updatedAt <= request.time`, 3 split update paths). | **Confirmed** from `AuthController.kt`, `MainActivity.kt`, `firestore.rules`; **Conflict** (Email/Pass waived); **Unverified** `+10 min` clock skew & fresh emulator run. |
| 5 | `05_eval-atomic-snapshot-sequence` | Live Evaluation, Failover & Atomic Snapshot Sequence | §5.1 AI Inference & Atomic Persistence | **Lifelines:** User, `TestBenchViewModel`, `RequestCoalescer`, `ConnectivityMonitor`, `GeminiEvalService`, Firebase AI Logic (`gemini-4-hydrogen` 25s / `gemini-3.5-flash-lite` 30s ceiling), `PromptRepository` (`db.runTransaction`), `firestore.rules`. **Steps:** Coalesce rapid taps (`10→1`), pre-flight online check, `elapsedRealtime()` start, primary stream, alt failover (`429`/`5xx` → `600ms` backoff → fallback; `400`/`401`/`403` → fail-fast), LatencyBadge tiers, atomic `transaction.update` (`lastOutput`, `lastLatencyMs`, `updatedAt=serverTimestamp()`). | **Confirmed** in `GeminiEvalService.kt` & `PromptRepository.kt`; **Conflict** vs. PDF (SDK vs. REST, updated latency hex); **Unverified** live Spark/Blaze failover on backend. |
| 6 | `06_screen-state-navigation` | 4-Screen Navigation & UI State Transition Diagram | §5.2 UI Architecture & State Routing | **States:** `AuthGateScreen` (`user == null && !isGuestSessionActive`), `VaultShell` (`key(sessionKey)` + `AnimatedContent` + `VaultRoute`): `Library` (`Loading` 3 skeletons / Zero-prompts Create CTA / Filtered-empty Reset Filter only / Populated + `Uncategorized` fallback), `Form` (Create / Edit / Enhanced Draft `editingPromptId=null` / Collapsible `Draft from Idea`), `TestBench` (Auth `EvalRunState` + `JudgeRunState` vs. Guest `guest_ai_gate_card`), Modals (`Delete AlertDialog`, `Sign Out / Exit Guest`, `GuestUpgradeDialog`). | **Confirmed** (`VaultRoute`, Navigation Compose commented out); **Unverified** on-device TalkBack, reduced-motion (`ANIMATOR_DURATION_SCALE == 0`), and recent UI polish verification. |
| 7 | `07_data-model-schema-isolation` | Data Model, Room v2 Migration & Split-Write Schema | §4.3 Database Design | **Entities:** Firestore `prompts/{promptId}` (Named DB, 14 fields, exact constraints, Create `.set()` contract, 3 mutually exclusive update masks: `isEditPromptAction`, `isSaveSnapshotAction`, `isSaveJudgeAction`), Room `guest_prompts` (`GuestPromptEntity`, `MIGRATION_1_2` adding 5 judge cols, `MinimalJsonCodec` for `judgeCritiqueJson`, `GuestPromptDao` partial SQL updates), SharedPrefs `promptvault_guest_prefs` (`guest_seeded_v1`). | **Confirmed** from `firestore.rules`, `PromptModels.kt`, `GuestPromptDatabase.kt`; **Conflict** vs. PDF (9→14 fields + Room Guest DB). |
| 8 | `08_ai-judge-enhancer-synthesis-pipeline` | AI Judge, Anti-Overfit Enhancer & Idea-to-Prompt Pipeline | §5.3 Advanced AI Workflows | **Sub-pipelines:** (A) `IdeaSynthesisPolicy` (raw notes + `SynthesisPersona`/`SynthesisOutputFormat` → Auth `Schema.obj` or Guest/fallback `buildDeterministicFallback` → `{{variables}}` + hints → editable Form draft), (B) `AiJudgePolicy` (rubric `Schema.obj` → `judgeScore`, `judgeVerdict`, `<=6` findings → `isSaveJudgeAction()` without altering manual `rating`), (C) Anti-Overfit Enhancer (stale-critique gate → `<<<EPHEMERAL_TEST_FIXTURE_DO_NOT_HARDCODE>>>` isolation → optional `Bind to this test fixture` off by default → de-fitter + variable audit → new Form draft `editingPromptId=null`). | **Confirmed** in `JudgeModels.kt` & `IdeaSynthesisModels.kt`; **Conflict** (post-spec additions; `SPEC_ADDENDUM.md` & `MANUAL_VERIFICATION.md` drift flagged). |



---

## 2. Per-Diagram PNG Generation Prompts

Use a consistent visual theme across all 8 prompts if regenerating in an image/diagram model: crisp 300-DPI vector-style technical diagram on `#FFFFFF` / `#F8FAFD` canvas, Soft Light Bento accent coding (`#4641D9` Indigo, `#1E40AF` Blue, `#5B21B6` Purple, `#059669` Green, `#B45309` Amber, `#DC2626` Red), sans-serif UI labels + monospace identifiers, zero watermarks, zero overlapping text, and a bottom legend bar showing node types and `[CONFLICT]` / `[UNVERIFIED]` markers.

### Prompt 1 — `01_dfd-level-0.png`

```text
Create a crisp, publication-grade 300-DPI technical Context Diagram (DFD Level 0) on a clean white (#FFFFFF) canvas with subtle slate container (#F8FAFD), landscape 16:10 aspect ratio (3200x2000 px), zero watermarks, ultra-legible sans-serif headings and monospace identifiers.
Unique top header: "FIG 1 · DFD-0 — PromptVault AI: Context Diagram (DFD Level 0)" with badge "CONFLICT vs PDF · CODE VERIFIED".
Center rounded process node (Indigo #4641D9 header): "0.0 PromptVault AI Android App" listing "Kotlin 2.4.21 + Jetpack Compose M3", "applicationId: com.aistudio.promptvault.kqzmpw", "4 Screens: AuthGate · Library · Form · TestBench", "Dual Session Keys: auth:${uid} | guest:local", "AI Judge · Enhancer · Idea Synthesizer".
Arrange 7 crisp rectangular external entity boxes around the center with orthogonal non-crossing labeled arrows:
- E1 Mobile User (left): inputs/taps/queries -> center; center -> streams/latency/critiques/snackbars.
- E2 Google Identity / Credential Manager (top-left, badge CONFLICT*): credentials 1.5.0, googleid 1.1.1 -> Google ID Token.
- E3 Firebase Authentication (top-center): Firebase BoM 35.1.0, GoogleAuthProvider <-> Credential/Sign-out & FirebaseUser (uid).
- E4 Cloud Firestore Named DB (top-right, green border): DB "ai-studio-android-promptva-69c33a38-...", collection prompts/{promptId}, firestore.rules v2 <-> CRUD/Tx Updates & snapshots().
- E5 Firebase AI Logic Gemini (middle-right, purple border, badge UNVERIFIED*): Primary gemini-4-hydrogen (LOW, 25s) -> Fallback gemini-3.5-flash-lite (MINIMAL, 30s) <-> Eval/Judge/Enhance/Idea & token streams/JSON.
- E6 Firebase App Check (bottom-right, amber border, badge UNVERIFIED*): DebugAppCheckProviderFactory / PlayIntegrityAppCheckProviderFactory; dashed amber arrow "Attestation token" from app and "Guards AI Logic" to E5.
- E7 Local Device Storage Guest Only (bottom-left): Room v2 promptvault_guest_local.db (MIGRATION_1_2) + SharedPrefs promptvault_guest_prefs <-> Local CRUD/Seed/Discard & Room Flow/Import batch.
Include a small amber footnote noting PDF overrides (Flutter/Email-Pass/REST/default DB) and a clean bottom legend defining box colors, solid data flows, and dashed attestation arrows.

```

### Prompt 2 — `02_dfd-level-1.png`

```text
Create a crisp, publication-grade 300-DPI technical Data Flow Diagram (DFD Level 1) on a white (#FFFFFF) canvas, landscape 16:10 aspect ratio (3200x2000 px), zero watermarks, strictly orthogonal arrows with generous whitespace so no labels collide.
Unique top header: "FIG 2 · DFD-1 — PromptVault AI: Functional Decomposition & Data Flow (DFD Level 1)" with badge "CODE VERIFIED · 6 PROCESSES".
Top strip of 4 external entity boxes: Mobile User, Google Credential Mgr & Firebase Auth, Firebase AI Logic + App Check, ConnectivityMonitor (NET_CAPABILITY_INTERNET).
Middle 2x3 grid of 6 rounded process boxes:
- 1.0 Auth & Session Routing (AuthController, SessionCoordinatorViewModel, SessionScopeHolder; auth:${uid} vs guest:local)
- 2.0 Prompt Library, Search & Delete (PromptLibraryViewModel, search/category + Uncategorized fallback, delete AlertDialog; note deletePrompt uses viewModelScope)
- 3.0 Authoring, Validation & Idea Synthesis (PromptFormViewModel, PromptFormValidator 3–80 title / 1.0–5.0 rating, IdeaSynthesisPolicy live JSON or local fallback)
- 6.0 Guest-to-Cloud Upgrade Coordinator (GuestUpgradeDialog, post-auth only DISCARD / IMPORT)
- 4.0 Live Evaluation, Failover & Snapshot (TestBenchViewModel, GeminiEvalService, RequestCoalescer 10->1, atomic Save Snapshot)
- 5.0 AI Judge & Anti-Overfit Enhancer (AiJudgePolicy, MinimalJsonCodec, isolated isSaveJudgeAction, fixture sentinel de-fitter -> PromptEnhancementPrefill)
Bottom strip of 3 Gane-Sarson open-right data stores:
- D1 Cloud Firestore — prompts/{promptId} (Named DB, firestore.rules v2, serverTimestamp)
- D2 Room SQLite — guest_prompts v2 (promptvault_guest_local.db, MIGRATION_1_2, zero Firebase imports)
- D3 SharedPreferences — promptvault_guest_prefs (guest_seeded_v1)
Connect exact flows cleanly between external actors, processes, and stores. Add bottom legend explaining Core UI/CRUD, AI Logic, Guest Upgrade, Data Store (D1/D2/D3), and dashed control/status signals.

```

### Prompt 3 — `03_system-architecture.png`

```text
Create a crisp, publication-grade 300-DPI Layered Software Architecture & Package Map diagram on a clean white (#FFFFFF) canvas, landscape 16:10 (3200x2000 px), zero watermarks, modern flat academic Soft Light Bento styling (#4641D9 Indigo, #1E40AF Blue, #5B21B6 Purple, #059669 Green, #DC2626 Red).
Unique top header: "FIG 3 · ARCH — PromptVault AI: Layered System Architecture & Verified Package Map" with badge "26 KOTLIN FILES VERIFIED" and subtitle "app/src/main/java/com/example/ · Firebase BoM 35.1.0 · Room 2.7.0 · AGP 9.1.1 · Gradle 9.3.1 (HEAD 2635c93)".
Draw 5 cleanly stacked horizontal architectural tiers connected by downward dependency arrows:
1. PRESENTATION (ui/ + MainActivity): MainActivity.kt (VaultRoute, VaultNavigationViewModel, AnimatedContent, Nav Compose commented out, configureAppCheck), ui/screens/ (AuthGateScreen, PromptLibraryScreen, PromptFormScreen, TestBenchScreen), ui/components/ (PromptVaultComponents, GuestUpgradeDialog, JudgeComponents, IdeaSynthesizerComponents), ui/theme/ (Color, Type, Shapes, Theme — #4641D9, #059669/#D97706/#DC2626).
2. DOMAIN MODELS (data/model/, 3 files): PromptModels.kt, JudgeModels.kt (AiJudgePolicy, MinimalJsonCodec, Anti-Overfit De-fitter), IdeaSynthesisModels.kt (IdeaSynthesisPolicy, {{variable}} extractor, deterministic fallback).
3. REPOSITORIES (data/repository/, 6 files): PromptRepository.kt (Cloud, Named DB, PromptPayloadBuilder, FirestoreErrorHandler), GuestPromptRepository.kt (Local Room, zero Firebase imports, GuestSamplePrompts, GuestUpgradeCoordinator), AuthController.kt & SessionScopeHolder.kt (Credential Manager 1.5.0, SupervisorJob cancellation).
4. INFRASTRUCTURE (data/network/ 3 + data/local/ 1): GeminiEvalService.kt (gemini-4-hydrogen -> gemini-3.5-flash-lite, RequestCoalescer, 25s/30s timeouts), AppCheckInitializer & ConnectivityMonitor, GuestPromptDatabase.kt (Room v2, MIGRATION_1_2).
5. EXTERNAL CLOUD & DEVICE SERVICES: Firebase Auth + Google Identity (red badge CLONE GAP: google-services.json absent in Git clone), Cloud Firestore Named DB + firestore.rules v2 (port 8085 emulator), Firebase AI Logic + App Check (amber badge UNVERIFIED: live Blaze/Spark & Play Integrity), On-Device SQLite + SharedPrefs.
Include a clean bottom legend for layer colors and caveat badges.

```

### Prompt 4 — `04_auth-firestore-isolation.png`

```text
Create a crisp, publication-grade 300-DPI technical Security & Session Isolation Flowchart on a white (#FFFFFF) canvas, landscape 16:10 (3200x2000 px), zero watermarks, three-column swimlane layout with clean orthogonal arrows.
Unique top header: "FIG 4 · AUTH-ISO — PromptVault AI: Authentication, Session Isolation & Firestore Rules Flow" with badge "RULES VERIFIED · EMAIL/PASS WAIVED".
Left Column (Client Auth & Guest Upgrade):
- Box 1: AuthGateScreen Launch (silent attemptAutoSignIn GetGoogleIdOption, interactive Sign in with Google, Continue as Guest).
- Box 2a (green): Authenticated Branch auth:${uid} (Firebase signInWithCredential, checks guestRepository.countPrompts() > 0, mounts VaultShell in key("auth:$uid")).
- Box 2b (blue): Guest Branch guest:local (ensureSeeded one-shot 2 samples, evalServiceFactory={null}, zero Firebase calls).
- Box 3 (amber): GuestUpgradeDialog (post-auth only; Cancel/Auth Cancelled = 0 wipes & 0 writes; DISCARD = clearAllPrompts; IMPORT = GuestUpgradeCoordinator copies via createPrompt(userId=uid, serverTimestamp) + per-row local delete; note snapshots omitted on import).
Middle Column (Session Scope & Repository Split):
- SessionCoordinatorViewModel & SessionScopeHolder (key(sessionKey), keyed ViewModels nav_/library_/form_/bench_, AuthStateListener UID switch, synchronous cancelActiveSessionSynchronously(), performSignOut in NonCancellable clearing Credential Manager + Firebase.auth.signOut()).
- Client Repository Ownership Guards (whereEqualTo("userId", uid), db.runTransaction existence/owner checks, serverTimestamp; minor caveat: deletePrompt on viewModelScope).
- PromptDataSource Split card comparing PromptRepository (Cloud) vs GuestPromptRepository (Room v2).
Right Column (Red-bordered Server Gate: firestore.rules v2 · Named DB):
- Rule 0: Global deny-by-default (allow read, write: if false).
- Rule 1: isSignedIn(), isValidId(promptId), existing().userId == request.auth.uid, immutable userId on update.
- Rule 2: isValidPrompt schema bounds (title 3..80 trimmed, category enum, rating/judgeScore 1.0..5.0 half-step, updatedAt <= request.time, [UNVERIFIED] +10 min clock-skew hardware test).
- Rule 3 (green highlight): Three mutually exclusive update masks — isEditPromptAction(), isSaveSnapshotAction(), isSaveJudgeAction().
- Bottom note: firestore.test.js 4 tests on port 8085 ([UNVERIFIED in current turn]).
Add clean bottom legend for Cloud, Guest, Upgrade/Unverified, Server Gate, and dashed conditional import arrows.

```

### Prompt 5 — `05_eval-atomic-snapshot-sequence.png`

```text
Create a crisp, publication-grade 300-DPI UML Sequence Diagram on a white (#FFFFFF) canvas, landscape 16:10 (3200x2000 px), zero watermarks, exact vertical dashed lifelines, activation bars, numbered messages, and clean alt/opt frames.
Unique top header: "FIG 5 · EVAL-SEQ — PromptVault AI: Live Evaluation, Model Failover & Atomic Snapshot Sequence" with badge "CODE VERIFIED · LIVE FAILOVER UNVERIFIED".
8 Lifelines left-to-right: User | TestBenchViewModel | RequestCoalescer | ConnectivityMonitor | GeminiEvalService | Firebase AI Logic (Primary: gemini-4-hydrogen) | Firebase AI Logic (Fallback: gemini-3.5-flash-lite) | PromptRepository & firestore.rules.
Sequence steps:
1. User taps "Run Prompt" (5–10x rapid taps) -> TestBenchViewModel calls RequestCoalescer.acquire() -> collapses to 1 active token (duplicate taps ignored).
2. TestBenchViewModel clears active in-memory judge state (persisted DB history untouched) and starts SystemClock.elapsedRealtime().
3. GeminiEvalService calls ConnectivityMonitor.isCurrentlyOnline() -> [alt Offline: throw EvalErrorCategory.OFFLINE immediately, preserve prior output, show Offline banner].
4. Primary call: Firebase.ai.generativeModel("gemini-4-hydrogen", ThinkingLevel.LOW, 25_000ms timeout) streams chunks -> TestBenchViewModel updates Streaming UI + LatencyBadge (#059669 Fast <1000ms | #D97706 Moderate 1000–2500ms | #DC2626 Slow >2500ms).
5. [alt Transient 429/5xx/Quota or Timeout with >1000ms budget remaining]: wait 600ms backoff (none on timeout) -> call Fallback "gemini-3.5-flash-lite" (ThinkingLevel.MINIMAL, 30_000ms hard ceiling) -> stream output [UNVERIFIED on live Spark/Blaze plan].
6. [alt Fail-fast 400 / 401 / 403 / App Check]: zero retry, zero failover -> map via word-boundary regexes -> 401/403 prompts "Sign in again" (re-auth); 400 shows error; prior output preserved.
7. User taps "Save Snapshot" -> PromptRepository.saveSnapshot() executes db.runTransaction(): transaction.get(docRef) existence & UID guard -> [alt deleted mid-flight: throw PromptNotFoundException -> "This prompt no longer exists"] -> transaction.update(docRef, {lastOutput, lastLatencyMs, updatedAt: FieldValue.serverTimestamp()}) (never .set()).
8. firestore.rules validates isSaveSnapshotAction() (only 3 allowed keys) -> Commit OK -> UI shows "Saved snapshot" & updates Library card.
Include bottom legend for sync calls, async streams, alt error/failover frames, and [UNVERIFIED] callouts.

```

### Prompt 6 — `06_screen-state-navigation.png`

```text
Create a crisp, publication-grade 300-DPI State & Screen Navigation Diagram on a white (#FFFFFF) canvas, landscape 16:10 (3200x2000 px), zero watermarks, clearly separating AuthGateScreen from the keyed VaultShell (4 screens total, zero extra tabs).
Unique top header: "FIG 6 · NAV-STATE — PromptVault AI: 4-Screen Architecture & UI State Transitions" with badge "4 SCREENS LOCKED · CUSTOM VAULTROUTE".
Left Zone: "AuthGateScreen" (shown when user == null && !isGuestSessionActive): Silent auto sign-in -> Google Sign-In (Credential Manager) -> [if guest count > 0 -> GuestUpgradeDialog (DISCARD / IMPORT)] -> enters VaultShell(key="auth:${uid}"); or "Continue as Guest" -> ensureSeeded() -> enters VaultShell(key="guest:local").
Main Right Container (dashed indigo border): "VaultShell — key(sessionKey) + VaultNavigationViewModel + AnimatedContent (Navigation Compose commented out)" containing 3 screen state machines:
1. VaultRoute.Library (PromptLibraryScreen):
   - Sub-states: Loading (3 skeleton cards) -> Success [Zero-prompts: "Create your first prompt" CTA + ambient FAB pulse (pauses on ON_STOP / reduced motion) | Filtered-empty: "Reset Filter" ONLY, Create FAB hidden | Populated: Search + Category chips + auto "Uncategorized" fallback chip] | Error.
   - Modals: Delete Confirmation AlertDialog, Sign Out / Exit Guest Confirmation Dialog.
2. VaultRoute.Form (PromptFormScreen):
   - Modes: Create (editingPromptId=null), Edit (editingPromptId!=null, snapshots protected), New Enhanced Version (prefilled from critique, editingPromptId=null).
   - Embedded collapsible card: "Draft from Idea" (collapsed by default on Create; Auth = Gemini Schema.obj, Guest = local deterministic fallback; never auto-saves).
   - Sticky Save bar; validation guards (title 3–80, body 1–20k, rating 1.0–5.0 step 0.5).
3. VaultRoute.TestBench (TestBenchScreen):
   - Auth branch: EvalRunState (Idle -> Loading -> Streaming -> Success / Error) + JudgeRunState (Idle -> Running -> Success / Error) + "Enhance from Critique" (blocked if critique stale after edit/re-run) + "New from Idea" shortcut -> opens Form.
   - Guest branch: replaces Test Input & Run Prompt with guest_ai_gate_card ("Sign in with Google" -> GuestUpgradeDialog); saved sample snapshot read/copy only.
Include bottom legend for Screen Nodes, Sub-states, Modal Dialogs, Session-Reset transitions, and [UNVERIFIED] device checks (TalkBack, reduced motion).

```

### Prompt 7 — `07_data-model-schema-isolation.png`

```text
Create a crisp, publication-grade 300-DPI Database Schema & Split-Write Contract Diagram on a white (#FFFFFF) canvas, landscape 16:10 (3200x2000 px), zero watermarks, side-by-side comparison of Cloud Firestore vs. Local Room SQLite with crisp entity tables and monospace field types.
Unique top header: "FIG 7 · SCHEMA — PromptVault AI: Data Model, Room v2 Migration & Split-Write Isolation" with badge "FIRESTORE v2 + ROOM MIGRATION_1_2 VERIFIED".
Left Panel (Green-accented): Cloud Firestore Named DB ("ai-studio-android-promptva-69c33a38-...") — Collection: prompts/{promptId} (ID regex ^[a-zA-Z0-9_\-]+$, 1..128):
Table of all 14 fields grouped by write ownership:
- Immutable Identity: userId (String 1..128, == request.auth.uid, immutable)
- Core Template Fields (Editable via isEditPromptAction): title (String trimmed 3..80), category (Coding | System | Marketing), promptText (String 1..20,000), versionNotes (String <=500, opt), rating (Double 1.0..5.0, 0.5 step)
- Snapshot Fields (Isolated via isSaveSnapshotAction): lastOutput (String? <=100,000), lastLatencyMs (Int? 0..600,000)
- AI Judge Fields (Isolated via isSaveJudgeAction): judgeScore (Double? 1.0..5.0, 0.5 step), judgeVerdict (Pass | Needs Work | Fail), judgeCritique (List<String> <=6), judgeLatencyMs (Int? 0..600,000), judgeModel (String? <=100)
- Shared Server Timestamp: updatedAt (Timestamp, FieldValue.serverTimestamp(), <= request.time)
Show 3 color-coded callout badges proving Create uses .set() while Edit, Snapshot, and Judge are mutually exclusive transaction.update() masks enforced by firestore.rules.
Right Panel (Blue-accented): Local Guest Storage (Zero Firebase Imports):
- Room DB "promptvault_guest_local.db" (v1 -> explicit non-destructive MIGRATION_1_2 -> v2): Entity GuestPromptEntity (table guest_prompts) mapping identical fields with updatedAtMillis (Long), judgeCritiqueJson (String via MinimalJsonCodec), and userId="guest".
- GuestPromptDao isolated SQL queries: updateWordings(), updateSnapshot(), updateJudgeEvaluation().
- SharedPreferences "promptvault_guest_prefs" -> key "guest_seeded_v1" (one-shot 2-sample guard: sample_coding_review, sample_system_json).
- Dashed arrow "GuestUpgradeCoordinator (IMPORT)" showing one-way copy to Cloud prompts with userId=uid and fresh serverTimestamp (noting snapshots are omitted on createPrompt import).
Include bottom legend for Field Ownership Groups, Explicit Migration, and Rule-Enforced Masks.

```

### Prompt 8 — `08_ai-judge-enhancer-synthesis-pipeline.png`

```text
Create a crisp, publication-grade 300-DPI AI Engineering Pipeline Diagram on a white (#FFFFFF) canvas, landscape 16:10 (3200x2000 px), zero watermarks, organized into three horizontal swimlanes with clean data-flow arrows and explicit guardrail callouts.
Unique top header: "FIG 8 · AI-PIPE — PromptVault AI: Idea-to-Prompt, AI Judge & Anti-Overfit Enhancer Pipelines" with badge "CODE VERIFIED · POST-PDF EXTENSION".
Lane A (Indigo — Idea-to-Prompt Synthesizer · IdeaSynthesisPolicy):
Raw Idea Notes + Optional SynthesisPersona / SynthesisOutputFormat chips -> [Branch: Authenticated -> Firebase AI Logic Schema.obj JSON (primary->fallback) | Guest / Malformed JSON -> buildDeterministicFallback()] -> Normalization (title 3..80, category enum, {{variable}} extractor, completeness hints) -> Prefills PromptFormScreen as editable draft (editingPromptId = null; never auto-saves or alters manual rating).
Lane B (Purple — AI Judge Rubric Scoring · AiJudgePolicy):
Completed TestBench Run (promptText + testInput + modelOutput) -> [Guest Gate: blocked w/ Sign-in CTA] -> Authenticated Firebase AI Logic Schema.obj JSON (score 1.0..5.0 half-step, verdict Pass/Needs Work/Fail, <=6 critique items) -> MinimalJsonCodec safe fallback parser -> Isolated isSaveJudgeAction() transaction (never overwrites manual rating slider or lastOutput snapshot).
Lane C (Green/Amber — Anti-Overfit Critique-Driven Enhancer · AiJudgePolicy):
Triggered by "Enhance from Critique" -> Gate 1: Stale-Critique Guard (blocked if testInput/promptText edited or re-run cleared active judge) -> Gate 2: Context Separation wraps ephemeral testInput inside <<<EPHEMERAL_TEST_FIXTURE_DO_NOT_HARDCODE>>> -> Gate 3: Toggle "Bind to this test fixture" (OFF by default) -> Gemini structured rewrite -> Gate 4: Deterministic De-Fitter & Variable Audit (strips leaked entities like "GPT-6"/"VS Code" into {{placeholders}}, reports preserved/dropped/renamed variables) -> Opens PromptFormScreen as New Enhanced Version (editingPromptId = null; parent prompt & snapshots untouched).
Bottom strip: Shared Reliability Backbone (RequestCoalescer, SessionScopeHolder cancellation, 3-way error taxonomy, 43 JVM unit tests). Include bottom legend noting post-PDF extension & SPEC_ADDENDUM.md sync requirement.

```

---

## 3. Editable Source Fallback (Mermaid `.mmd`)

### `01_dfd-level-0.mmd`

```mermaid
flowchart LR
    U["E1: Mobile User<br/>(Prompt Engineer / CS-281 Student)"]
    G["E2: Google Identity / Credential Mgr<br/>(credentials 1.5.0 · googleid 1.1.1)<br/>[CONFLICT vs PDF]"]
    FA["E3: Firebase Authentication<br/>(GoogleAuthProvider · BoM 35.1.0)"]
    FS["E4: Cloud Firestore (Named DB)<br/>ai-studio-android-promptva-69c33a38-...<br/>prompts/{promptId} + rules v2"]
    AI["E5: Firebase AI Logic (Gemini)<br/>gemini-4-hydrogen -> gemini-3.5-flash-lite<br/>[UNVERIFIED live billing tier]"]
    AC["E6: Firebase App Check<br/>Debug / Play Integrity<br/>[UNVERIFIED release APK]"]
    LOC["E7: Local Device Storage (Guest Only)<br/>Room v2 promptvault_guest_local.db<br/>SharedPrefs promptvault_guest_prefs"]

    P0(("0.0 PromptVault AI<br/>Android App<br/>Kotlin + Compose M3<br/>auth:${uid} | guest:local"))

    U -->|"Inputs, CRUD, Search, Run/Judge/Enhance/Idea"| P0
    P0 -->|"Live streams, latency, critiques, snackbars"| U
    G -->|"GoogleIdTokenCredential (idToken)"| P0
    P0 -->|"Credential exchange / signOut()"| FA
    FA -->|"FirebaseUser (uid) / AuthStateListener"| P0
    P0 -->|"CRUD & Tx updates (serverTimestamp)"| FS
    FS -->|"Real-time snapshots() / errors"| P0
    P0 -->|"Eval / Judge / Enhance / Idea payloads"| AI
    AI -->|"Token stream / Schema.obj JSON / HTTP errs"| P0
    P0 -.->|"Attestation token"| AC
    AC -.->|"Guards server-side Gemini API"| AI
    P0 -->|"Local CRUD / Seed / Discard"| LOC
    LOC -->|"Room Flow / Post-auth Import batch"| P0

```

### `02_dfd-level-1.mmd`

```mermaid
flowchart TB
    U["External: Mobile User"]
    AUTH["External: Google Credential Mgr & Firebase Auth"]
    AI["External: Firebase AI Logic + App Check"]
    NET["External: ConnectivityMonitor"]

    P1["1.0 Auth & Session Routing<br/>AuthController · SessionCoordinatorVM<br/>SessionScopeHolder (auth:${uid} | guest:local)"]
    P2["2.0 Prompt Library, Search & Delete<br/>PromptLibraryViewModel<br/>(*deletePrompt uses viewModelScope)"]
    P3["3.0 Authoring, Validation & Idea Synthesis<br/>PromptFormViewModel · PromptFormValidator<br/>IdeaSynthesisPolicy"]
    P4["4.0 Live Evaluation, Failover & Snapshot<br/>TestBenchViewModel · GeminiEvalService<br/>RequestCoalescer"]
    P5["5.0 AI Judge & Anti-Overfit Enhancer<br/>AiJudgePolicy · MinimalJsonCodec"]
    P6["6.0 Guest-to-Cloud Upgrade Coordinator<br/>GuestUpgradeDialog · GuestUpgradeCoordinator"]

    D1[("D1: Cloud Firestore<br/>prompts/{promptId}<br/>Named DB + rules v2")]
    D2[("D2: Room SQLite v2<br/>guest_prompts<br/>MIGRATION_1_2")]
    D3[("D3: SharedPreferences<br/>promptvault_guest_prefs<br/>guest_seeded_v1")]

    U --> P1
    AUTH -->|"ID Token / UID"| P1
    P1 -->|"sessionKey"| P2
    P1 -->|"UID + guest count > 0"| P6
    P2 -->|"Create / Edit"| P3
    P2 -->|"Selected PromptItem"| P4
    P4 -->|"Output + Run context"| P5
    P5 -->|"PromptEnhancementPrefill"| P3

    AI <-->|"Streaming / Failover"| P4
    AI <-->|"Judge / Enhancer Schema.obj"| P5
    AI <-->|"Idea Synthesis JSON (Auth)"| P3
    NET -.->|"Online status"| P4

    P2 <--> D1
    P2 <--> D2
    P3 -->|"Create / Edit Tx"| D1
    P3 -->|"Local Create / Edit"| D2
    P4 -->|"Snapshot Tx (lastOutput/lastLatencyMs)"| D1
    P4 -->|"Read saved sample"| D2
    P5 -->|"Judge Tx (isSaveJudgeAction)"| D1
    P5 -->|"Local Judge update"| D2
    P6 -->|"Import createPrompt(userId=uid)"| D1
    P6 <-->|"Read / Discard / Delete"| D2
    P1 -.->|"Check / set one-shot seed"| D3

```

### `03_system-architecture.mmd`

```mermaid
flowchart TB
    subgraph L1["1. Presentation Layer (Jetpack Compose Material 3 · BOM 2026.06.01)"]
        MA["MainActivity.kt<br/>VaultRoute · VaultNavigationVM · AnimatedContent<br/>key(sessionKey) · configureAppCheck()"]
        SCR["ui/screens/ (4 Screens)<br/>AuthGateScreen · PromptLibraryScreen<br/>PromptFormScreen · TestBenchScreen"]
        CMP["ui/components/ (4 Files)<br/>PromptVaultComponents · GuestUpgradeDialog<br/>JudgeComponents · IdeaSynthesizerComponents"]
        THM["ui/theme/ (4 Files)<br/>Soft Light Bento · #4641D9<br/>Latency #059669 / #D97706 / #DC2626"]
    end

    subgraph L2["2. Domain Models & Pure Policies (data/model/)"]
        PM["PromptModels.kt<br/>PromptItem · Validator · EvalErrorCategory"]
        JM["JudgeModels.kt<br/>AiJudgePolicy · MinimalJsonCodec · De-fitter"]
        IM["IdeaSynthesisModels.kt<br/>IdeaSynthesisPolicy · {{var}} extractor · Fallback"]
    end

    subgraph L3["3. Repository & Session Layer (data/repository/)"]
        PR["PromptRepository.kt (Cloud)<br/>PromptDataSource · Named DB · Tx Builders"]
        GR["GuestPromptRepository.kt (Local)<br/>PromptDataSource · Zero Firebase Imports<br/>GuestSamplePrompts · GuestUpgradeCoordinator"]
        AC["AuthController.kt & SessionScopeHolder.kt<br/>Credential Mgr 1.5.0 · SupervisorJob Cancel"]
    end

    subgraph L4["4. Network & Local Infrastructure"]
        GE["data/network/GeminiEvalService.kt<br/>gemini-4-hydrogen -> gemini-3.5-flash-lite<br/>RequestCoalescer · 25s/30s Timeouts"]
        AP["AppCheckInitializer & ConnectivityMonitor<br/>Debug / Play Integrity · NetworkCallback"]
        DB["data/local/GuestPromptDatabase.kt<br/>Room 2.7.0 v2 · MIGRATION_1_2"]
    end

    subgraph L5["5. External Cloud & On-Device Services"]
        FA["Firebase Auth + Google Identity<br/>[CLONE GAP: google-services.json absent]"]
        FS["Cloud Firestore Named DB + rules v2<br/>Emulator 127.0.0.1:8085"]
        AI["Firebase AI Logic + App Check<br/>[UNVERIFIED: Spark/Blaze & Play Integrity]"]
        SQ["On-Device SQLite + SharedPrefs<br/>promptvault_guest_local.db"]
    end

    L1 --> L2 --> L3 --> L4
    AC --> FA
    PR --> FS
    GE --> AI
    AP --> AI
    GR --> DB --> SQ

```

### `04_auth-firestore-isolation.mmd`

```mermaid
flowchart LR
    A["AuthGateScreen<br/>Silent attemptAutoSignIn()<br/>or Interactive Google Sign-In"] -->|Google Sign-In| B{"Local Guest<br/>rows > 0?"}
    A -->|Continue as Guest| G1["Guest Branch: guest:local<br/>ensureSeeded() (2 samples)<br/>evalServiceFactory = null"]

    B -->|No| C1["Authenticated Branch:<br/>key('auth:' + uid)"]
    B -->|Yes| UPG["GuestUpgradeDialog<br/>(Runs ONLY after Sign-In succeeds)"]
    UPG -->|Cancel / Auth Cancelled| NOOP["0 Wipes · 0 Cloud Writes"]
    UPG -->|DISCARD| D1["clearAllPrompts()<br/>guest_seeded_v1 stays true"] --> C1
    UPG -->|IMPORT| I1["GuestUpgradeCoordinator<br/>createPrompt(userId=uid, serverTs)<br/>Delete local row on cloud OK"] --> C1

    subgraph SCOPE["SessionCoordinatorViewModel & SessionScopeHolder"]
        S1["key(sessionKey) resets nav_/library_/form_/bench_ VMs"]
        S2["Sign-out / UID change:<br/>1. cancelActiveSessionSynchronously()<br/>2. NonCancellable: clearCredentialState() + signOut()<br/>(*deletePrompt launches on viewModelScope)"]
    end

    C1 --> SCOPE
    G1 -->|"Room v2 Local Only<br/>Zero Firebase Imports"| ROOM[("promptvault_guest_local.db")]
    SCOPE -->|"PromptRepository<br/>whereEqualTo('userId', uid)<br/>db.runTransaction()"| RULES

    subgraph RULES["Server Gate: firestore.rules v2 (Named DB)"]
        R0["Global Deny-by-Default: allow read, write: if false"]
        R1["Auth + ID regex + existing().userId == request.auth.uid<br/>userId immutable on update"]
        R2["isValidPrompt(): title 3..80, enum category,<br/>rating/judgeScore 1.0..5.0 half-step,<br/>updatedAt <= request.time"]
        R3["3 Mutually Exclusive Update Masks:<br/>• isEditPromptAction()<br/>• isSaveSnapshotAction()<br/>• isSaveJudgeAction()"]
        R0 --> R1 --> R2 --> R3
    end

```

### `05_eval-atomic-snapshot-sequence.mmd`

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant VM as TestBenchViewModel
    participant RC as RequestCoalescer
    participant CM as ConnectivityMonitor
    participant SV as GeminiEvalService
    participant P1 as Gemini Primary<br/>(gemini-4-hydrogen, 25s)
    participant P2 as Gemini Fallback<br/>(gemini-3.5-flash-lite, 30s)
    participant RP as PromptRepository<br/>(Firestore Tx)
    participant RL as firestore.rules v2

    User->>VM: Tap "Run Prompt" (5-10x rapid taps)
    VM->>RC: acquire()
    RC-->>VM: 1 token granted (duplicates coalesced)
    VM->>VM: Clear active in-memory judge; start elapsedRealtime()
    VM->>SV: runEvaluation(promptText, testInput)
    SV->>CM: isCurrentlyOnline()
    alt Offline
        CM-->>SV: false
        SV-->>VM: EvalErrorCategory.OFFLINE (keep prior output)
    else Online
        CM-->>SV: true
        SV->>P1: generateContentStream (ThinkingLevel.LOW)
        alt Primary succeeds
            P1-->>SV: Stream chunks
            SV-->>VM: Streaming UI + LatencyBadge (#059669/#D97706/#DC2626)
        else Transient 429/5xx/Quota or Timeout (>1000ms left)
            P1-->>SV: Transient error
            Note over SV,P2: 600ms backoff (none on timeout) [UNVERIFIED live billing]
            SV->>P2: generateContentStream (ThinkingLevel.MINIMAL)
            P2-->>SV: Fallback stream chunks
            SV-->>VM: Live output + fallback model badge
        else Fail-fast 400 / 401 / 403 / App Check
            P1-->>SV: Auth/BadRequest error (0 retry, 0 failover)
            SV-->>VM: 401/403 -> "Sign in again" | 400 -> error (keep prior output)
        end
    end

    User->>VM: Tap "Save Snapshot"
    VM->>RP: saveSnapshot(promptId, output, latencyMs)
    RP->>RL: db.runTransaction: get(docRef) -> check exists & owner
    alt Deleted mid-flight
        RL-->>RP: !exists
        RP-->>VM: PromptNotFoundException ("This prompt no longer exists")
    else Exists & owner matches
        RP->>RL: transaction.update({lastOutput, lastLatencyMs, updatedAt=serverTimestamp})
        RL-->>RP: isSaveSnapshotAction() PASS -> Commit
        RP-->>VM: "Saved snapshot" + Library badge updated
    end

```

### `06_screen-state-navigation.mmd`

```mermaid
stateDiagram-v2
    [*] --> AuthGateScreen

    AuthGateScreen --> GuestUpgradeDialog: Google Sign-In & local guest rows > 0
    AuthGateScreen --> VaultShell_Auth: Google Sign-In & local guest rows == 0
    AuthGateScreen --> VaultShell_Guest: Continue as Guest (ensureSeeded)

    GuestUpgradeDialog --> VaultShell_Auth: DISCARD or IMPORT (post-auth)
    GuestUpgradeDialog --> AuthGateScreen: Cancel / Auth Cancelled

    state "VaultShell — key(sessionKey) + VaultRoute + AnimatedContent" as VaultShell_Auth {
        [*] --> Library
        Library --> Form: + Create new / Edit / Draft from Idea
        Form --> Library: Save Prompt / Back
        Library --> TestBench: Tap Card / Test
        TestBench --> Form: Enhance from Critique (new draft) / New from Idea
        TestBench --> Library: Back / Deleted Prompt Guard

        state Library {
            [*] --> Loading_3_Skeletons
            Loading_3_Skeletons --> Empty_ZeroPrompts: 0 docs (Create CTA + ambient FAB)
            Loading_3_Skeletons --> Empty_Filtered: 0 matches (Reset Filter ONLY, FAB hidden)
            Loading_3_Skeletons --> Populated: Cards + Search + Chips (+ Uncategorized)
        }
        state TestBench {
            [*] --> Eval_Idle
            Eval_Idle --> Eval_Streaming: Run Prompt (Auth)
            Eval_Streaming --> Eval_Result: Complete / Failover
            Eval_Result --> Judge_Running: Rate with AI Judge
            Judge_Running --> Judge_Ready: Pass / Needs Work / Fail
        }
    }

    state "VaultShell (Guest Mode — guest:local)" as VaultShell_Guest {
        [*] --> Guest_Library
        Guest_Library --> Guest_Form: Local CRUD / Local Fallback Idea Draft
        Guest_Library --> Guest_TestBench: View & Copy Saved Sample (guest_ai_gate_card blocks live AI)
        Guest_TestBench --> GuestUpgradeDialog: Tap Sign in with Google
        Guest_Library --> GuestUpgradeDialog: Tap Sign in pill
    }

    VaultShell_Auth --> AuthGateScreen: Confirm Sign Out (cancelActiveSessionSynchronously)
    VaultShell_Guest --> AuthGateScreen: Confirm Exit Guest (local rows retained)

```

### `07_data-model-schema-isolation.mmd`

```mermaid
erDiagram
    FIRESTORE_PROMPTS {
        string promptId PK "regex ^[a-zA-Z0-9_-]+$ (1..128)"
        string userId "IMMUTABLE · == request.auth.uid"
        string title "EDIT · trimmed 3..80 chars"
        string category "EDIT · Coding|System|Marketing"
        string promptText "EDIT · trimmed 1..20000"
        string versionNotes "EDIT · optional <=500"
        double rating "EDIT · 1.0..5.0 step 0.5"
        string lastOutput "SNAPSHOT · nullable <=100000"
        int lastLatencyMs "SNAPSHOT · nullable 0..600000"
        double judgeScore "JUDGE · nullable 1.0..5.0 step 0.5"
        string judgeVerdict "JUDGE · Pass|Needs Work|Fail"
        list judgeCritique "JUDGE · list <=6 items"
        int judgeLatencyMs "JUDGE · nullable 0..600000"
        string judgeModel "JUDGE · nullable <=100"
        timestamp updatedAt "ALL · FieldValue.serverTimestamp() <= request.time"
    }

    ROOM_GUEST_PROMPTS_V2 {
        string id PK "UUID or sample_coding_review / sample_system_json"
        string userId "Always 'guest' (never sent to Firestore)"
        string title "updateWordings()"
        string category "updateWordings()"
        string promptText "updateWordings()"
        string versionNotes "updateWordings()"
        double rating "updateWordings()"
        string lastOutput "updateSnapshot()"
        int lastLatencyMs "updateSnapshot()"
        double judgeScore "MIGRATION_1_2 · updateJudgeEvaluation()"
        string judgeVerdict "MIGRATION_1_2 · updateJudgeEvaluation()"
        string judgeCritiqueJson "MIGRATION_1_2 · MinimalJsonCodec"
        int judgeLatencyMs "MIGRATION_1_2 · updateJudgeEvaluation()"
        string judgeModel "MIGRATION_1_2 · updateJudgeEvaluation()"
        long updatedAtMillis "Local clock() epoch ms"
    }

    SHARED_PREFS_GUEST {
        string file "promptvault_guest_prefs"
        boolean guest_seeded_v1 "One-shot 2-sample seeding guard"
    }

    ROOM_GUEST_PROMPTS_V2 ||--o| SHARED_PREFS_GUEST : "guarded by one-shot seed flag"
    ROOM_GUEST_PROMPTS_V2 }o..o{ FIRESTORE_PROMPTS : "GuestUpgradeCoordinator IMPORT (userId=uid, snapshots omitted)"

```

### `08_ai-judge-enhancer-synthesis-pipeline.mmd`

```mermaid
flowchart LR
    subgraph A["Lane A: Idea-to-Prompt Synthesizer (IdeaSynthesisPolicy)"]
        A1["Raw Idea + Persona / Format Chips"] --> A2{"Signed In?"}
        A2 -->|Yes| A3["Firebase AI Logic Schema.obj JSON"]
        A2 -->|Guest / Malformed JSON| A4["buildDeterministicFallback()"]
        A3 --> A5["Normalize Title 3..80, Category,<br/>{{variable}} Extractor, Hints"]
        A4 --> A5
        A5 --> A6["Editable Draft in PromptFormScreen<br/>(editingPromptId=null · No Auto-Save)"]
    end

    subgraph B["Lane B: AI Judge Scoring (AiJudgePolicy)"]
        B1["Completed Run<br/>(promptText + testInput + output)"] --> B2{"Guest Mode?"}
        B2 -->|Yes| B3["Blocked: guest_ai_gate_card"]
        B2 -->|No| B4["Schema.obj JSON -> MinimalJsonCodec<br/>score 1..5, verdict, <=6 findings"]
        B4 --> B5["Isolated isSaveJudgeAction() Tx<br/>(Manual rating & lastOutput untouched)"]
    end

    subgraph C["Lane C: Anti-Overfit Critique Enhancer (AiJudgePolicy)"]
        C1["Tap 'Enhance from Critique'"] --> C2{"Critique Stale?<br/>(Edited or Re-run)"}
        C2 -->|Yes| C3["Blocked until Re-Judged"]
        C2 -->|No| C4["Isolate testInput in<br/>EPHEMERAL_TEST_FIXTURE sentinel"]
        C4 --> C5{"Bind to fixture?<br/>(OFF by default)"}
        C5 -->|No| C6["Gemini Rewrite + Deterministic De-Fitter<br/>& {{variable}} Preservation Audit"]
        C5 -->|Yes| C7["Fixture-Bound Rewrite Variant"]
        C6 --> C8["PromptFormScreen New Enhanced Version<br/>(editingPromptId=null · Parent Untouched)"]
        C7 --> C8
    end

```

---

## 4. `README.md` — Report Placement Guide (Which File to Paste Where)

Save the Mermaid `.mmd` sources above into a local `PromptVault-AI_Diagram_Pack/mermaid/` folder, export Diagrams 5–8 to PNG/PDF (via Mermaid Live / `mmdc` or the PNG prompts in Section 2), and pair them with the four vector PDFs exported above (`01`–`04`). Use vector **PDF** for LaTeX (`\includegraphics`) or high-DPI **PNG** for Word / Google Docs:

| Diagram Asset | Status in This Turn | Target CS-281 Report Section | Recommended Caption | Grounding Note to Keep in Report Text |
| --- | --- | --- | --- | --- |
| `01_dfd-level-0` (`.pdf` attached / `.mmd`) | **Vector PDF Ready** + Mermaid + Prompt | **Section 3.1 — System Context & Scope** | *Figure 1: PromptVault AI Context Diagram (DFD Level 0).* | Cite `SPEC_ADDENDUM.md` for Flutter/Email-Pass/REST overrides. |
| `02_dfd-level-1` (`.pdf` attached / `.mmd`) | **Vector PDF Ready** + Mermaid + Prompt | **Section 3.2 — Functional Decomposition & Data Flow** | *Figure 2: PromptVault AI Data Flow Diagram (DFD Level 1).* | Explain the 3 stores (`D1` Firestore, `D2` Room v2, `D3` SharedPrefs). |
| `03_system-architecture` (`.pdf` attached / `.mmd`) | **Vector PDF Ready** + Mermaid + Prompt | **Section 4.1 — Layered System Architecture** | *Figure 3: Layered Architecture and Verified 26-File Package Map.* | Note custom `VaultRoute` routing and local `google-services.json` setup. |
| `04_auth-firestore-isolation` (`.pdf` attached / `.mmd`) | **Vector PDF Ready** + Mermaid + Prompt | **Section 4.2 — Security, Auth & Multi-Tenant Isolation** | *Figure 4: Authentication, Session Keying, and Firestore Rules v2 Isolation Flow.* | Highlight deny-by-default rules and 3 mutually exclusive update masks. |
| `05_eval-atomic-snapshot-sequence` (`.mmd` + Prompt) | Mermaid + PNG Prompt Ready | **Section 5.1 — Live AI Evaluation & Atomic Snapshots** | *Figure 5: Streaming Evaluation, Model Failover, and Transactional Snapshot Sequence.* | Mark live Spark/Blaze failover billing status as *Pending Console Verification* until tested. |
| `06_screen-state-navigation` (`.mmd` + Prompt) | Mermaid + PNG Prompt Ready | **Section 5.2 — Four-Screen Navigation & State Machine** | *Figure 6: Four-Screen Navigation Graph and Guest/Auth UI State Transitions.* | Emphasize strict 4-screen footprint with `key(sessionKey)` isolation. |
| `07_data-model-schema-isolation` (`.mmd` + Prompt) | Mermaid + PNG Prompt Ready | **Section 4.3 — Database Schema & Room Migration** | *Figure 7: Cloud Firestore Document Contract vs. Local Room v2 (`MIGRATION_1_2`) Schema.* | Explain why snapshot and judge fields are isolated from wording edits. |
| `08_ai-judge-enhancer-synthesis-pipeline` (`.mmd` + Prompt) | Mermaid + PNG Prompt Ready | **Section 5.3 — Advanced AI Workflows & Anti-Overfit Safeguards** | *Figure 8: Idea-to-Prompt Synthesizer, AI Judge, and Anti-Overfit Enhancer Pipelines.* | Note post-PDF extensions and sync `SPEC_ADDENDUM.md` / `DEMO_SCRIPT.md` before submission. |



*Note on the 4 generated PDFs (`01`–`04`): inspect the top-left figure-number pill and bottom-left legend header at 100% zoom before final printing—if any tight text edge bothers you, paste the matching `.mmd` definition into Mermaid Live or run the Section 2 prompt, or ask in the next message and I will regenerate Diagrams 5–8, adjust those two header margins on 1–4, and bundle the complete `.zip` archive in one pass.*
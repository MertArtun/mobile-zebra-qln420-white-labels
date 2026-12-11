# Photo forensics: QLn420 field photos (2026-12-10), independent reading

Scope: six field photos (`kanit/foto-1.png` … `foto-6.png`) and the app source that builds the ZPL
(`ZplLabelBuilder.kt`, `PackageQrLayout.kt`, `PrinterSettings.kt`, `ZplRasterEncoder.kt`, `LabelLayout.kt`,
`PrinterSettingsPanel.kt`). I did not read `kanit/00-kanit-ozeti.md`, `kanit/kirpim/`, anything else under `ekler/`, or the
2026-12-08 notes. All crops, scripts and fits are under
`/private/tmp/claude-501/s/519814512945/scratchpad/forensics/` (abbreviated `F/` below).

Conventions: "dots" are printer dots at 203 dpi (8 dots/mm). In photo 6 the paper comes up out of the printer, so
**"upper" = leading edge, printed earlier** and **"lower" = toward the tear bar, printed later**. `s` is the distance
along the paper in dots, measured downward, with s = 0 at the lower edge of strip 1.

---

## 0. Summary of findings

| # | Finding | Confidence |
|---|---------|-----------|
| 1 | The three strips in photo 6 are the same horizontal slice of the app's **test QR label** (`qrLabel("0000")`: ZXing, ECC M, version 1, mask 0). Module = **27 dots**. Each strip contains QR module rows 0 and 1 plus the top ≈9 dots (≈1/3) of row 2: design rows y ≈ 148 to 211 of the 1218-row format. | Very high |
| 2 | The QR is printed **rotated 180°** relative to the firmware's config-report text. The upright reading is impossible because the fixed timing pattern (row 6, cols 8–12 = D L D L D) fails in 2 of 5 cells. In the rotated reading, all 15 middle cells (3 format bits + 12 data cells) match ZXing "0000". | Very high |
| 3 | **Print order is directly visible: bottom-first.** In every strip, the leading end (upper in photo 6, farther from the tear bar) is design row ≈211. The trailing end is design row 0, the QR top edge. With the QLn rule supplied by zpl-anlam (V68 release notes P1040502-501 p.30: ZPL prints bottom-first by default; `^POI` makes it top-first), the strips were printed with **`^PON`**. This **supersedes my first reading (`^POI`)**, which wrongly assumed `^PON` prints in the config-report sense. | High for the order; the command mapping rests on the cited doc |
| 4 | Encoded content: "0000" matches all 15 observable cells. Only 61 of the 10⁶ six-digit IDs would also match (ZXing would also pick mask 0 for them). So this is almost certainly the settings-panel test print. | High |
| 5 | Strip height **63 ± 1.5 dots (7.9 ± 0.2 mm)**. Strip-to-strip pitch, i.e. paper advance per job, is **417 ± 10 dots (52.1 ± 1.3 mm)**: 411 ± 6 and 426 ± 7 individually, equal within error. | High |
| 6 | Per job, ink reached paper only for design rows ≤ ~211 of 1218. The printer neither imaged nor fed a 1218-row page per job. Printing was bottom-first, so the first imaged row was design row ≈211. This fits a bottom-first page **anchored on an effective page length of ≈212 dots (≈26.5 mm)** instead of 1218. Design rows 212–1217 (rest of the QR and the "0000" text) never reached paper. | High (geometry); the ≈212 length is my inference |
| 7 | The feed is **not synchronised with the label gaps**. Strips 1 and 2 share one label; strip 3 is on the next label at a different offset. Three jobs ≈ one label pitch (3 × 417 = 1250 ± 30 vs ≈1244), which may be a coincidence. | High (not synced); low (the 1/3 relation) |
| 8 | Last strip to tear bar: lower edge **323 ± 25 dots (40 ± 3 mm)**, upper edge **386 ± 25 dots (48 ± 3 mm)**. The nearest physical gap (top of label 3) is 668 ± 25 dots above the tear bar. The next gap is ≈550 dots below it, inside the printer. | Medium-high |
| 9 | Photo 1 shows **3 blank labels** between the two printed shipping labels. Printed label #2 fills one label (aligned within about ±1 cm, which is the limit at this resolution). Then **≈0.9 of a label pitch (≈1130 ± 100 dots, ≈14 cm) of blank stock** reaches the tear bar, i.e. about one whole extra blank label was fed out. | Medium (count); low-medium (lengths) |
| 10 | Stock: white die-cut labels on a white/off-white liner, rounded corners (r ≈ 2–3 mm) and a perforation line in every gap. Label ≈ 102.6 ± 1.5 mm wide (≈4.0 in) on a ≈104.8 ± 1 mm liner. Label length ≈ 48.8 report-line pitches (≈1220–1260 dots, **≈6.0 in**). Gap ≈ 1.14 line pitches, i.e. **26–29 dots (≈3.3–3.6 mm)**. The liner is translucent: print shows through from the back. No black marks anywhere on the back. | High (structure); medium (absolute length) |
| 11 | No evidence of slipping feed. Every vertical-scale change is explained by perspective: smooth 1-D projective fits with rms 0.4 px (photo 6) and 1.3–1.6 px (photos 2 and 5), and identical strip heights. Print is crisp, with no dead-dot streaks. Print-to-stock skew is ≤ 0.5°. | Medium-high |
| 12 | Printer identity for photo 6 is **not established**. Its report tail is paginated differently from printer A's (photo 4). Printer B's ZPL section, including Label Length, is not in any photo. | n/a |

---

## 1. Photo 6: the three printed strips

Key crops: `F/f6-strip1-6x.png`, `F/f6-strip2-6x.png`, `F/f6-strip3-6x.png`, `F/f6-label-2x.png`,
`F/f6-strip-vs-zxing.png` (observed strip vs candidates), `F/f6-annotated.png` (all landmarks), `F/f6-gap-left-4x.png`,
`F/f6-gap-right-4x.png`, `F/f6-tearbar-3x.png`, `F/f6-top-3x.png`.

### 1.1 Source design and module size

- The app's settings-panel test print (`PrinterSettingsPanel.kt` ≈ line 206) sends `ZplLabelBuilder.qrLabel("0000", settings)`.
  With the default/observed 812 (or 832) × 1218 settings, `PackageQrLayout.geometry` gives scale = 1, `qrSize` = 784,
  `qrLeft` = 14 (or 24) and `qrTop` = 40.
- ZXing `QRCodeWriter.renderResult` turns a 21-module symbol plus a 4-module quiet zone (29) into a 784 × 784 bitmap.
  The multiple is ⌊784/29⌋ = **27 dots per module**, with padding (784 − 567)/2 = 108. So the QR body occupies design
  x = qrLeft + 108 … +675 and **design y = 148 … 715**, and the text "0000" sits at y = 840 … 1000.
- Photo check of the 27-dot module: the paper (liner) width is **31.0 QR modules** at all three strips
  (426/13.67, 392/12.67 and 375/12.10 px). That gives **837 ± 8 dots = 104.8 ± 1 mm**, a normal ≈4.12 in liner for 4 in labels.
  A 26-dot module would make the liner 101 mm (narrower than a 4 in label). A 28-dot module would make it 109 mm.
  The die-cut label itself is ≈30.3 modules ≈ 819 dots ≈ **102.6 ± 1.5 mm**.

### 1.2 What the strip shows (cell by cell)

Each strip shows two "⊔" shapes, 7 modules wide, with 5 module columns between them (21 modules in total).
Inside each "⊔" there is a thin bar spanning finder columns 2–4. Subpixel column/row profiles (`F/strips.py`) give:

| paper column (left→right) | upper sliver | middle row | lower (full) row |
|---|---|---|---|
| 0–6 (finder) | D at 0, 2–4, 6 | D at 0, 6 | D at 0–6 |
| 7 | L | L | L |
| 8 | D | D | D |
| 9 | L | L | L |
| 10 | D | D | D |
| 11 | L | L | D |
| 12 | L | D | L |
| 13 | L | L | L |
| 14–20 (finder) | as 0–6 | | |

All three strips are identical (strip 2: `x 419–479`, strip 3: `x 411–471` show the same pattern).

**Upright reading** (format top at the leading end, i.e. top-first) = design rows 4 (part), 5 and 6. Design row 6, cols 8–12
is the fixed timing pattern D L D L D. The observed lower row is D L D **D L**, which fails in cols 11 and 12 regardless
of content. Rejected.

**180° reading** (format top at the trailing end, i.e. bottom-first) = design rows 0, 1 and part of 2, with paper column c = design column 20 − c.

- Design col 8, rows 0/1/2 = L/D/L. These are ZXing format bits 0, 1 and 2 (`TYPE_INFO_COORDINATES` (8,0), (8,1), (8,2), LSB first).
  For ECC M, (bit0, bit1, bit2) = (0, 1, 0) **only for mask 0** (M masks 0–7 end in …010, …101, …100, …011, …001, …110, …111, …000).
- Design cols 9–12, rows 0–2 are the first two EC codewords (bits 130–141). They match the ZXing "0000" symbol cell by cell.
  `F/zxqr.py` re-implements ZXing's v1 numeric encoder and `MaskUtil` penalties. It was cross-checked against segno for
  six-digit inputs on all 8 masks (identical) and decoded back with zxing-cpp. For "0000", segno inserts an extra 0x00
  byte that ZXing does not; my encoder follows ZXing's `terminateBits`. For "0000", ZXing's penalties are
  [310, 434, 362, 462, 448, 522, 381, 405], so it picks **mask 0**.
- Result: **15/15 cells match**. Brute force over 000000–999999 (`F/brute.py`): 244 IDs match the 12 data cells under
  mask 0, and **61** also get mask 0 from ZXing. A random 6-digit ID therefore matches with p ≈ 6 × 10⁻⁵.

Strip height in modules, using the vertical module measured inside each strip: 2.34 / 2.33 / 2.36, i.e.
**2.34 ± 0.03 modules = 63 ± 1.5 dots**. The sliver is 9 ± 1.5 dots of row 2.

- The strip's **lower edge is the QR's own top edge** (design y = 148, a natural boundary).
- The **upper edge is a truncation** at design y ≈ **211 ± 3**, in the middle of module row 2.

### 1.3 `^PON` or `^POI` (revised after the zpl-anlam input)

**Directly visible: which end of each strip left the printer first.**

- Photo 6 shows the paper rising out of the printer through the tear bar. Everything above was printed earlier: the
  config report's closing lines lie above all three strips.
- Within a strip, the part farther from the tear bar passed the print line first, because paper moves outward while printing.
- So each strip's **leading end is its upper edge = design row ≈211** (the truncation), and its **trailing end is its
  lower edge = design row 0** (the QR's own top edge).
- Print order inside the band was therefore design y 211 → 148, descending. That is **bottom-first**.
- Equivalent test: turn photo 6 so the leading end points **down** and the QR fragment reads upright
  (full finder row on top, format column on the left).

**Command mapping (from zpl-anlam, not verifiable from the photos).**

- QLn V68 release notes P1040502-501 p.30 say ZPL prints bottom-first by default, and `^POI` makes it top-first.
- Under that rule the strips were printed with **`^PON`**, which is also the app's default (`PrintOrientation.NORMAL`).
- My first reading (`^POI`) assumed `^PON` prints in the same sense as the firmware's config report, which prints
  top-first (its first line leaves first). Per the release notes that assumption is false on the QLn, so it is withdrawn.
- A `^POI` (top-first) print would place design row 0 at the leading end. Photo 6 would then show "∩" shapes with the
  full finder row on top. It shows "⊔".

**Quiet-zone check.** Under bottom-first, the 148 blank design rows (0–147) were printed after the band, on the trailing
side toward the printer. They are blank, so they cannot be seen directly. The order of QR rows inside the band settles it anyway.

Photo 1 (weak, source page orientation unknown): on both shipping labels the text runs bottom-to-top in the photo.
`LabelLayout` rotates landscape pages 90° clockwise. Printed bottom-first (leading end up in the photo), that text would
appear bottom-to-top, which is consistent with `^PON` **if** the carrier PDF was landscape. Not used as evidence.

### 1.4 Measurements

Scale reference: the QR module (27 dots) inside each strip. The vertical scale was measured from the three internal
module boundaries of each strip (design rows −54, −27 and 0 dots, using the dark→light polarity-matched edges, with a
0.22 px blur bias correction). A 1-D projective model y = (a·s + b)/(c·s + 1) was then fitted through all nine boundaries
with strips equally spaced (`F/pfit.py`): **rms 0.40 px**. As an independent check, the fit predicts strip 1's
truncation edge at s = −63.9, against −63 measured.

| quantity | dots | mm | note |
|---|---|---|---|
| module | 27 | 3.38 | from code; consistent with liner = 31.0 modules |
| strip height | 63 ± 1.5 | 7.9 ± 0.2 | 2.34 modules; same for all three |
| pitch strip 1→2 | 411 ± 6 | 51.4 ± 0.8 | free-pitch fit |
| pitch strip 2→3 | 426 ± 7 | 53.3 ± 0.9 | free-pitch fit |
| pitch (common) | **417 ± 10** | **52.1 ± 1.3** | equal-pitch fit 416.6 ± 7.4 |
| gap (label 2 → label 3) | 26 ± 4 | 3.3 ± 0.5 | edges at y = 754.8 / 766.6 px |
| strip 2 lower edge → label-2 bottom edge | 45 ± 4 | 5.6 ± 0.5 | strip 2 upper edge → same: 108 ± 5 |
| label-3 top edge → strip 3 upper edge | 283 ± 8 | 35.4 ± 1 | → strip 3 lower edge: 346 ± 8 |
| label-2 top edge → strip 1 lower edge | 800 ± 80 (direct, extrapolated) / 757 ± 12 (if label = 1218) | 100 ± 10 / 94.6 ± 1.5 | photo-6 label-2 length 1261 ± 80 |
| strip 3 lower edge → tear-bar teeth | **323 ± 25** | **40 ± 3** | extrapolated 130 px beyond strip 3; linear-scale alternative gives 327 |
| strip 3 upper edge → tear bar | 386 ± 25 | 48 ± 3 | |
| label-3 top edge → tear bar | 668 ± 25 | 84 ± 3 | ≈55 % of label 3 is out; next gap ≈550 dots inside the printer |

Strip positions from the top of the label each sits on (assuming 1218-dot labels), as upper edge … lower edge:
strip 1 at 694 … 757, strip 2 at 1111 … 1174 (both on label 2), strip 3 at 283 … 346 (label 3).

A hypothetical earlier strip one pitch above strip 1 would sit at image y ≈ 325, on blank label 2.
**Strip 1 was the first job after the config report.**

### 1.5 Effective page length and feed per job

- **Feed per job: 417 ± 10 dots** (≈52 mm, ≈2.05 in), constant within error. That is about 1/3 of the label pitch and
  far from the 1218 dots of `^LL`/`zpl.label_length`.
- **Image per job:** only design rows y ≤ ~211 (of 0 … 1217) reached the paper. Inked rows are 148–211. Rows 0–147 are
  blank in the design, so whether they were imaged cannot be seen. The window was therefore at most ≈212 rows long and
  at least 63.
- Print order is bottom-first (§1.3, `^PON` on a QLn), so the first inked row is design row ≈211.
  - If the page were placed bottom-first on `^LL` = 1218, printing would start at design row 1217 and the text and
    QR body would appear. They do not.
  - The observation fits a **bottom-first placement on an effective page length of ≈212 ± 3 dots** (≈26.5 mm, ≈1.04 in):
    printing starts at design row L − 1 ≈ 211 and runs down to row 0 (with `^LT0`).
  - Equivalently, only the last ≈212 rows of a 1218-row bottom-first page were imaged.
  - The QR rows 2.3–20 and the "0000" text (design 212–1217) appear nowhere on this stretch of paper.
  - There is no smear or overprint, so they were not burned onto stationary paper either.
- Two numerical coincidences are worth noting but not over-reading: 2 × 211 ≈ 417, and 3 × 417 ≈ the label pitch.
- **Not gap-synchronised:** offsets within the label are 757 → 1174 → (1244 +) 346. Each step is +417, independent of the gap.

Derived constraint, offered only for whoever knows the QLn print-line geometry. Let D be the print line's distance below
the tear bar. If all three jobs had the same motion profile and there was no backfeed, then after job 3 the strip-3 lower
edge has moved A = 323 + D dots past the print line. That leaves 417 − A = 94 − D dots of forward motion in each job
before the lower edge, and those must contain the 63-dot band, so D ≤ ~31 dots (≈4 mm). If the real D is larger, the
printer must backfeed between jobs (as tear-off mode normally does).

### 1.6 Other photo-6 content

- Top of photo: the end of a config report ("…nd of report." / "Press FEED key to" / "enter DUMP mode.") on one label.
  After the gap, "Dump mode not entered." is printed ≈20 dots below the top of the next label (label 2).
  - In photo 4 (printer A), the same three closing lines are all on one label, so photo 6 is a different printout:
    either printer B, or printer A at another time.
- LCD (`F/f6-lcd-4x.png`): "IMPRESORA LISTA" / "192.168.x.x".
  - Status bar: Bluetooth icon, signal bars, a small centre icon (unreadable) and a battery icon.
  - Soft keys: home icon and "ACERCA DE".
  - No error state is shown. Both config reports show Wi-Fi "Associated: no" and IP 0.0.0.0, so this printer was on a
    network at photo time but not when those reports were printed (or it is a different moment or unit).
- The roll is inside the printer: the media cover is closed and the paper exits upward through the tear bar.
- The left-hand loop (`F/f6-back-left.png`) is the back (liner side) of the printed report. Text and the barcode show
  through mirrored, and there are no black marks or other print on the back.

---

## 2. Photo 1: shipping labels

Crops: `F/f1-strip-1.5x.png`, `F/f1-top-4x.png`, `F/f1-printed-5x.png`, `F/f1-lower-3x.png`, `F/f1-gap345-5x.png`,
`F/f1-gap520-5x.png`, `F/f1-tail-5x.png`, `F/f1-lcd-6x.png`. Fits: `F/f1prof.py`, `F/f1gap.py`, `F/f1fit.py`.

The image is 576 × 1024 and the paper column narrows from 185 to 88 px wide. One pixel is ≈4.5 dots at the top and
≈12–14 dots near the printer.

- Label boundaries (gap lines, full-width horizontal lines) are at image y ≈ 104, 344.5, 519.5 and 649 px. An
  equal-pitch projective fit through them has residuals < 1 px (1 degree of freedom). This supports reading them as
  four consecutive gaps of equal-length labels.
- **Count:** printed label #1 (top, partly out of frame) is followed by **three blank labels**, then printed label #2.
  Medium confidence: the boundary at 649 coincides with the top of print #2, but a full-width edge line is visible there.
- **Alignment:**
  - Print #1 content ends ≈0.05 label pitch (≈60 dots, ≈8 mm) before its trailing gap. Its top is out of frame.
  - Print #2 starts 0.03–0.07 pitch (≈40–90 dots) after its leading gap and ends at k = 4.04 ± 0.05, i.e. at its
    trailing gap within ≈ ±60 dots.
  - So both images are aligned with their labels to roughly ±1 cm. Shifts of a few mm cannot be resolved at this resolution.
- **Blank stock to the tear bar** (tear bar at y ≈ 827 px): from the trailing gap of print #2 it is **0.91 ± 0.08 label
  pitch ≈ 1130 ± 100 dots (≈140 ± 13 mm)**.
  - The next gap is predicted ≈0.09 pitch (≈110 ± 100 dots) below the tear bar, i.e. at it or up to ~2.5 cm inside.
  - So roughly one complete blank label was fed out after the printed one.
  - No gap line is visible in that blank stretch, which is consistent with it being a single label.
  - Low-medium confidence: this relies on the planar projective extrapolation over the last ~70 px.
- Both prints are rasters with the carrier content rotated 90° (text runs bottom-to-top in the photo). See §1.3 for why
  this does not settle `^PO`.
- The LCD is illegible, but it shows the same two-line layout as photo 6. A second QLn with paper out stands on the table
  to the right. A phone on the table shows a label preview. The roll is inside the printer.

---

## 3. Photos 2–5: configuration reports

### 3.1 Which photo is which

- **Printer A**: Bluetooth xx:xx:xx:xx:8B:E9 (photos 2, 3 and 4, one printout).
  - Photos 2 and 3 share the gap after "FTP: on".
  - Photos 3 and 4 share the gap after "File Directory / File Size".
- **Printer B**: Bluetooth xx:xx:xx:xx:FB:E7 (photo 5).
- The beginning of both reports (header, firmware, and so on) is not photographed. Neither is the end of printer B's report.

### 3.2 Printer A transcription (photos 2 → 3 → 4)

```
[label n, lower part]
  Bluetooth Spec: 3.0
  Enabled: on
  Address: xx:xx:xx:xx:8B:E9
  ||||||||||||||||  (barcode, upper part of bars)
=== GAP (perforated) — middle band of the barcode not printed ===
[label n+1]
  ||||||||||||||||  (barcode, lower part)
  AC3FA47C8BE9
  (blank line)
Wireless:
  Radio: 802.11 a/b/g/n
  Region: usa/canada
  Country: usa/canada
  Enabled: on
  MAC Address: xx:xx:xx:xx:8b:e8
  IP Address: 0.0.0.0
  Netmask: 255.255.255.0
  Gateway: 0.0.0.0
  Operating Mode: infrastructure
  International Mode: off
  Preamble Length: long
  Security: wpa psk
  Stored ESSID: [maskelendi]
  Associated: no
  DHCP: on
  DHCP CID type: 1
  DHCP CID: ac3fa47c8be8
  Power Save: off
Ethernet:
  MAC Address: xx:xx:xx:xx:D2:7B
  IP Address: 0.0.0.0
  Netmask: 255.255.255.0
  Gateway: 0.0.0.0
  DHCP: on
  DHCP CID type: 1
  DHCP CID: 00074D68D27B
Active Network Information:
  Active Network: Unknown
  IP Address: 0.0.0.0
  Netmask: 255.255.255.0
  Gateway: 0.0.0.0
  TCP Port: 9100
  Alternate TCP Port: 6101
  TCP JSON Config Port: 9200
  UDP Port: 9100
  Remote Server:
  Remote Server Port: 10013
  TCP: on
  UDP: on
  LPD: on
  DHCP: on
  BOOTP: off
  FTP: on
=== GAP — one line lost entirely (printer B shows "HTTP: on" here) ===
[label n+2]
  SMTP: off            (upper half lost in the gap)
  POP3: off
  SNMP: on
  TELNET: on
  MIRROR: on
  UDP Discovery: on
  Weblink:
  DHCP CID type: 1
  DHCP CID: ac3fa47c8be8
Peripherals:
  LCD: Installed
Power Management:
  In-activity Timeout:3600 Secs
  Low-battery Timeout:60 Secs
  Remote(DTR) pwr-off:Enabled
  Voltage            :8.23
  Low-bat Warning    :6.93(176)
  Low-bat Shut-down:6.53(166)
  Power On Cycles    :264
  Battery Health     :good
  Battery Cycle Count:51
Memory:
  Flash :67108864 Bytes
  RAM   :8388608 Bytes
Label:
  Width :832 dots, 104 mm
  Height:65535 dots, 8191 mm
Sensors: (Adj)
  Pres[DAC:128,Thr:60,Cur:187]
    Label Removed
  Media [48 (832 dots)]
  Back Bar [DAC:132,Thr:70,Cur:1
1]                       (line wrap in the original: Cur:11)
  Gap [DAC:140,Thr:50,Cur:140]
  Temperature :23C (104)
  Voltage     :8.2V (209)
Resident Fonts:
  Font      Sizes  Chars
  --------  -----  -----
  0         0- 6   20-FF
  1         0      20-80
  2         0- 1   20-59
  4         0- 7   20-FF
  5         0- 3   20-FF
  6         0      20-44
  7         0- 1   20-FF
File Directory:
  File               Size
=== GAP — at most one line lost (line slot 95, see 3.4) ===
[label n+3]
  6710030? Bytes Free  (upper half lost; most likely 67100304)
Command Language:
  CCL Key '!'[21]
ZPL Configuration Information:
  Tear Off.........Print Mode
  Gap/Notch........Media Type
  8.0..............Darkness
  +00.........Tear Off Adjust
  1218...........Label Length
  104mm...........Print Width
  7Eh..........Control Prefix
  5Eh...........Format Prefix
  2Ch..............Delimiter
  00.............Top Position
  No Motion....Media Power Up
  Feed......Media Head Closed
  00..............Left Margin
  832............Dots per row
End ZPL Configuration

End of report.

Press FEED key to
enter DUMP mode.

Dump mode not entered.
```

### 3.3 Printer B transcription (photo 5)

```
  Enabled: on          (partly hidden by paper curl)
  Address: xx:xx:xx:xx:FB:E7
  ||||||||||||||||  (barcode)
  AC3FA4DEFBE7
  (blank line)
Wireless:
  Radio: 802.11 a/b/g/n
  Region: usa/canada
  Country: usa/canada
  Enabled: on
  MAC Address: xx:xx:xx:xx:fb:e6
  IP Address: 0.0.0.0
  Netmask: 255.255.255.0
  Gateway: 0.0.0.0
  Operating Mode: infrastructure
  International Mode: off
  Preamble Length: long
  Security: wpa psk
  Stored ESSID: [maskelendi]
  Associated: no
  DHCP: on
  DHCP CID type: 1
  DHCP CID: ac3fa4defbe6
  Power Save: off
Ethernet:
  MAC Address: xx:xx:xx:xx:B0:6F
  IP Address: 0.0.0.0
  Netmask: 255.255.255.0
=== GAP (perforated) — one line lost (printer A shows "Gateway: 0.0.0.0" here) ===
  DHCP: on             (upper half lost)
  DHCP CID type: 1
  DHCP CID: 00074D87B06F
Active Network Information:
  Active Network: Unknown
  IP Address: 0.0.0.0
  Netmask: 255.255.255.0
  Gateway: 0.0.0.0
  TCP Port: 9100
  Alternate TCP Port: 6101
  TCP JSON Config Port: 9200
  UDP Port: 9100
  Remote Server:
  Remote Server Port: 10013
  TCP: on
  UDP: on
  LPD: on
  DHCP: on
  BOOTP: off
  FTP: on
  HTTP: on
  SMTP: off
  POP3: off
  SNMP: on
  TELNET: on
  MIRROR: on
  UDP Discovery: on
  Weblink:
  DHCP CID type: 1
  DHCP CID: ac3fa4defbe6
Peripherals:
  LCD: Installed
Power Management:
  In-activity Timeout:3600 Secs
  Low-battery Timeout:60 Secs
  Remote(DTR) pwr-off:Enabled
  Volta…               (cut by photo edge)
```

Printer B's Memory, Label, Sensors and ZPL Configuration sections are **not photographed**. In particular, its Label
Length, Media Type and Print Mode are unknown.

### 3.4 Label length and gap from the report text

- Text lines on printer A's label n+1 (photo 2) fit a constant-pitch 1-D projective model (`F/lfit.py`): 40 resolved
  lines, rms 1.3 px, max 3.4 px. Headers use the same pitch. There is one blank line after the MAC text line.
  Numbering that line 0:
  - gap 1 runs from n = −4.45 to −3.31
  - label n+1 runs from n = −3.31 to n = 45.48
  - gap 2 starts at 45.48, and the next label's first visible glyph is at 46.67
- **Label length = 48.8 ± 0.3 line pitches. Gap ≈ 1.14 ± 0.1 pitches. Label pitch ≈ 49.95 lines.**
- Self-check: the next gap is then predicted at line slot 95.4–96.6. Observed: "File Size" (line 94) is intact and
  "Bytes Free" (line 96) is cut at the top, so exactly one line slot (95) fell in that gap. ✓
- Character width (monospace): the label spans **69–70 character pitches** at four different heights (`F/cw.py`).
  With a 12-dot font cell that is 830–840 dots, matching the 837-dot liner from photo 6 (the detected edges may be liner rather than die-cut edges).
- Converting to dots needs one calibrated length; photo 6 supplies it:
  - photo-6 label-2 length 1261 ± 80 dots → line pitch ≈ 25.8 ± 1.7 dots
  - photo-6 gap 26 ± 4 dots → ≈ 23 ± 4 dots per pitch
  - Combined: **line pitch ≈ 25 dots, label ≈ 1220 (−50/+90) dots ≈ 6.0 in, gap ≈ 26–29 dots ≈ 3.3–3.6 mm**,
    i.e. a nominal 4 × 6 in die-cut label with a ~1/8 in gap.
- The two reports sit at different offsets relative to the gaps. Counting from the MAC text line, printer A's gaps are at
  lines −4 and 45.5; printer B's is at 24.5, about 21 lines (≈0.42 label) earlier. So at least one of the two reports did
  not start at a label top, unless their unphotographed headers differ by about 21 or 29 lines. Low-medium confidence.

### 3.5 Stock

- **Die-cut labels with rounded corners**: r ≈ 19 px in photo 2 and ≈ 10–12 px in photo 6, i.e. ≈2–3 mm.
  `F/f2-gap-right-4x.png`, `F/f2-gap2-right-4x.png`, `F/f6-gap-left-4x.png`.
- **Liner wider than the label**: ≈1–2 mm per side (photo 2 right side ≈17 px; photo 6 ≈3–5 px). Liner ≈104.8 mm, label ≈102.6 mm.
- **Gap ≈ 3.3–3.6 mm** (above), with a **perforation line** (dashed cut, dash pitch ≈2.5 mm, cuts ≈0.7 mm) running across
  the middle of every gap. It is clearly visible in photos 2, 5 and 6.
- **Liner colour**: white/near-white, slightly greyer/creamier than the label face. In front light the gap reads darker
  than the label (photo 6: ≈170 vs ≈205 grey level).
- **Translucency**: printed text and barcodes are visible from the back through liner and label (photo 6 left loop;
  background loops in photos 2–4). The perforation dashes appear bright (light passing through).
- **Back side**: no black marks, no pre-print, only show-through of front print.

---

## 4. Other observations relevant to diagnosis

1. **Print quality.**
   - QR modules are solid and sharp-edged, with no voids.
   - Config-report text and barcodes are crisp. No vertical white streaks (dead elements) are visible at these resolutions.
   - Darkness looks adequate (report: Darkness 8.0).
   - Confidence: medium-high, limited by the resolution.
2. **Skew.**
   - Photo 6 gap lines: 0.0–0.3°. Strip edges: 0.2–1.1°, and they vary in opposite directions between strips, i.e. paper twist.
   - Print-to-stock skew is ≤ ~0.5° (≤ ~5 dots over 70 mm).
   - The QR is centred on the paper within ±1 mm: left/right margins 141 vs 132 dots at strip 3, and 140 vs 136 at strip 1.
3. **Slip vs perspective.**
   - Photo 6: the vertical/horizontal module ratio falls from 1.01 to 0.93 to 0.92 toward the printer. All nine module
     boundaries fit one smooth projective model (rms 0.40 px), the strips are 2.34/2.33/2.36 modules tall, and the two
     module rows inside each strip are equal within 0.3 px. That is perspective, not compressed printing. Any slip inside
     a strip is < ~3 % (≈2 dots).
   - Photos 2 and 5: line positions fit a constant-pitch projective model (rms 1.3 and 1.6 px; no steps > ~0.15 pitch ≈ 4 dots).
   - The label pitch (≈50 lines) is consistent across three successive gaps on printer A. That suggests a steady feed
     during the report. Absolute slip cannot be excluded without the report font's nominal line pitch, but ≈25 dots would
     match a 6 in label exactly.
4. **Background QR (photos 2, 3, 4).**
   - Out-of-focus loops of stock in the background show a **complete** large QR (all finder patterns, full data area),
     with text below it consistent with "0000", seen through a layer of stock: `F/f2-ghost-wide.png`,
     `F/f3-ghostqr-2x.png`, `F/f4-ghostqr-2x.png`, `F/f4-ghost-wide.png`.
   - So the full design (QR and text) printed correctly at least once on this stock.
   - Its orientation relative to feed cannot be determined: the loop's leading-edge direction is unknown and the view is mirrored.
5. **LCD**: photo 6 shows a ready state with an IP address (see 1.6). Photo 1 is illegible.
6. **Roll position**: inside the printer in photos 1 and 6; the paper exits through the tear bar. No external feeding is visible.
7. **Config-report sensor lines (printer A, verbatim)**: `Pres[DAC:128,Thr:60,Cur:187] Label Removed`,
   `Media [48 (832 dots)]`, `Back Bar [DAC:132,Thr:70,Cur:11]`, `Gap [DAC:140,Thr:50,Cur:140]`.
   Report mode is Tear Off, Gap/Notch, Label Length 1218, Print Width 104 mm. Interpretation is left to the sensor workstream.

---

## 5. What the photos cannot settle

- The ZPL print direction rule itself. The photos prove bottom-first printing. Mapping that to `^PON` relies on the QLn
  release notes cited by zpl-anlam. A bench print of `^XA^PON^FO40,40^A0N,60,60^FDTOP^FS^XZ` should come out with
  "TOP" on the trailing end.
- **Which printer printed photo 6**, and that printer's Label Length / Media Type / Print Mode at the time (printer B's ZPL section is not photographed).
- The **mechanism** that limited imaging to design rows ≤ ~211 while advancing 417 dots per job. My best reading is that
  the firmware placed the bottom-first page on an effective length of ≈212 dots, but the photos cannot show where that
  length came from.

  Nor whether the 2× and 1/3-label numerical relations mean anything.
- Whether blank design rows 0–147 were imaged in each job, and where each job's motion started and stopped. Backfeed
  cannot be seen; only net advance can.
- The QLn420 print-line-to-tear-bar distance (needed to turn §1.4/§1.5 into absolute head positions).
- Whether the three strips are three test-button presses or retries of one job (`^PQ1` in the code, so three jobs is more likely).
- Photo 1: mm-level alignment of the images to the labels, the exact blank length near the tear bar, and the source page
  orientation of the carrier labels (needed to read `^PO` from them).
- The exact label length in dots (it depends on extrapolation or on the report font's line pitch). 6.0 in is the best fit; 5 in and 6.5 in are disfavoured.

## Appendix: files

- Crops: `F/f6-*.png`, `F/f1-*.png`, `F/f2-*.png`, `F/f3-*.png`, `F/f4-*.png`, `F/f5-*.png`.
  Key ones: `f6-strip-vs-zxing.png`, `f6-annotated.png`, `f6-strip{1,2,3}-6x.png`, `f6-gap-left-4x.png`,
  `f6-tearbar-3x.png`, `f1-printed-5x.png`, `f1-tail-5x.png`, `f2-a.png`, `f2-c.png`, `f2-gap-right-4x.png`,
  `f4-zpl-3x.png`, `f4-label-3x.png`, `f5-gap-2.5x.png`, `f5-bottom-2.5x.png`.
- Scripts:
  - `zxqr.py`: ZXing-equivalent v1 numeric QR encoder plus penalty-based mask choice.
  - `cross.py`, `dec.py`: validation against segno and zxing-cpp.
  - `brute.py`: 6-digit ID search.
  - `strips.py`: subpixel strip edges.
  - `pfit.py`: projective fit along the paper in photo 6.
  - `skew.py`.
  - `f1fit.py`: photo-1 label boundaries.
  - `lfit.py`, `lfit5.py`, `cw.py`: report line and character pitch.
  - `render.py`, `annot.py`: figures.

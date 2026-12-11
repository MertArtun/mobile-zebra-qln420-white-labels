# RESEARCH FINDINGS: QLn420 label stock, failure patterns, recovery (media lane, 2026-12-10)

Tags: **[Z]** documented by Zebra (URL + verbatim quote + page). **[C]** community / Zebra-staff forum post. **[I]** my inference. Confidence 0–1 in brackets.
"Other family" means the source is not about QLn. Extends `../../zebra-qln420-inceleme-2026-12-08/ekler/05-media-sensing-research.md`; facts already established there are not repeated unless needed.
All local PDFs are in `../kaynak/`.

## Sources

| ID | Source | Location | Family | Conf. |
|---|---|---|---|---|
| M1 | QLn Series User Guide, 2012 build covering QLn220/320/420 (reseller mirror; same file as S2 in lane 05) | https://www.bsr.at/wp-content/uploads/Zebra_QLn_series_2016_EN.pdf → `kaynak/qln-ug-2016-bsr.pdf` (PDF page = printed page) | QLn | 0.9 |
| M2 | QLn Series User Guide, 2011 (QLn220/320 only) | https://www.zebra.com/content/dam/support-dam/en/documentation/unrestricted/guide/product/qln-ug-en.pdf → `kaynak/qln-ug-en.pdf` | QLn | 0.8 |
| M3 | QLn420 spec sheet (05/2016) | https://www.zebra.com/content/dam/zebra_dam/en/tech-specs/qln420-technical-specifications-external-en-us.pdf → `kaynak/qln420-tech-specs.pdf` | QLn | 0.9 |
| M4 | CPCL for Link-OS Printers PG P1073699-001 (2014) | https://www.zebra.com/content/dam/support-dam/en/documentation/unrestricted/guide/software/cpcl-link-os-pg-en.pdf → `kaynak/cpcl-link-os-pg-en.pdf` | Link-OS mobile (two-key sample is a simulated QLn320 report) | 0.85 |
| M5 | Legacy "Mobile Printing Systems CPCL Programming Manual" (2011) | https://www.zebra.com/content/dam/zebra_new_ia/en-us/manuals/printers/common/programming/cpcl-pm-en.pdf → `kaynak/cpcl-pm-en.pdf` | all Zebra mobile CPCL printers, pre-Link-OS | 0.75 |
| M6 | ZPL II/ZBI2/SGD PG P1134473-11EN (2026-07-05) | https://www.zebra.com/content/dam/support-dam/en/documentation/unrestricted/guide/software/zpl-zbi2-pg-en.pdf → `kaynak/zpl-zbi2-pg-en.pdf` | generic + mobile SGD matrix | 0.9 |
| M7 | QLn V68 firmware release notes P1040502-501 (01/2018) | `kaynak/v68-20-10z-qln-release-notes.pdf` (URL in lane 05, S3) | QLn | 0.9 |
| M8 | Zebra KB "Calibrating Zebra ZQ500/QLn Series Mobile Printers" (= S1) | http://web.archive.org/web/20250707121310/https://supportcommunity.zebra.com/articles/en_US/Knowledge/Calibrating-Zebra-QLn-Series-Mobile-Printers | QLn/ZQ500 | 0.9 |
| M9 | Zebra KB "CPCL/ZPL printer. Setting printer to Gap Sense mode" (= S7) | http://web.archive.org/web/20210511201707/https://support.zebra.com/cpws/docs/comtec/cpcl_gapmode.htm | Encore/Cameo/QL/RW (QLn predecessors) | 0.75 |
| M10 | Zebra US "ZipShip" supplies catalog, Mobile Media Reference Guide pp.45–47 (file modified 2026-03-12) | https://www.zebra.com/content/dam/zebra_dam/en/brochure/portfolio/zipship-brochure-catalog-en-us.pdf → `kaynak/zipship-brochure-catalog-en-us.pdf` | Zebra supplies | 0.85 |
| M11 | QL Series User Guide p.65 (QL220/320/420 Plus, predecessor of QLn) | https://personalcare.manualsonline.com/manuals/mfg/zebra_technologies/ql.html?p=65 | **Other family (QL)** | 0.6 |
| M12 | ZQ600 Plus user guide pages (media specs, Settings, Tools, Troubleshooting) | https://docs.zebra.com/us/en/printers/mobile/zq610-plus-zq620-plus-zq630-plus-user-guide/ … (`r-zq6x0plus-media-specifications.html`, `r-zq6x0plus-settings-menu.html`, `r-zq6x0plus-tools-menu.html`, `r-zq6x0plus-troubleshooting-issues.html`) | **Other family (ZQ600 Plus, QLn420 successor)** | 0.8 |
| M13 | Legacy Zebra KB "Top Of Form Sensing (AutoSense Procedure)", HT146 | http://web.archive.org/web/20040825002400/http://support.zebra.com:80/cpws/docs/eltron/ht146/ht146_tof_sensing.htm | **Other family (Eltron desktop)** | 0.5 |
| M14 | Legacy Zebra KB "Print Mode Details" | http://web.archive.org/web/20211130175355/https://support.zebra.com/cpws/docs/SetUp/Common/Print_Mode.htm | generic, all families | 0.6 |
| M15 | Desktop/industrial docs: ZD421 "Sensor Profile", ZD421 "Select a Print Mode", ZT400 "Printing Issues" | https://docs.zebra.com/us/en/printers/desktop/zd421-and-zd621-desktop-printers-user-guide/tools/printer-diagnostics/sensor-profile.html ; …/print-operations/select-a-print-mode-or-collection-method.html ; https://docs.zebra.com/us/en/printers/industrial/zt400-series-industrial-printer-user-guide/c-zt4x0-ug-diagnostics-and-troubleshooting/c-zt4x0-ug-alerts-and-error-states/c-zt4x1-troubleshooting/r-zt4x0-ug-printing-issues.html | **Other family (desktop / industrial)** | 0.7 |
| F1 | Dev forum thread 31119 "Blank labels on Zebra printer using ZPL" (QLn320, V68.19.7Z, gap media) | http://web.archive.org/web/20240526004614/https://developer.zebra.com/thread/31119 | QLn | 0.75 |
| F2 | Dev forum thread 36977 "Programmatically calibrate with LinkOS" (QLn320 + ZQ620) | http://web.archive.org/web/20240525210952/https://developer.zebra.com/thread/36977 | QLn/ZQ620 | 0.7 |
| F3 | Dev forum thread 36001 "Zebra QLN320" (7 extra labels) | http://web.archive.org/web/20240525175938/https://developer.zebra.com/thread/36001 | QLn | 0.6 |
| F4 | Dev forum thread 35829 "QLn 420 How to position for Tear Off" (V68.20.01Z) | http://web.archive.org/web/20240527084309/https://developer.zebra.com/thread/35829 | QLn420 | 0.7 |
| F5 | Dev forum thread 31537 "label creep on a new QLn320" | http://web.archive.org/web/20240526020246/https://developer.zebra.com/thread/31537 | QLn | 0.6 |
| F6 | Dev forum 24533 "QLN320- Calibration Issue" (3000-unit fleet) | http://web.archive.org/web/20240525205421/https://developer.zebra.com/forum/24533 | QLn | 0.5 |
| F7 | Dev forum thread 33121 (ZQ510 gap not detected) | http://web.archive.org/web/20240526050023/https://developer.zebra.com/thread/33121 | **ZQ510** | 0.5 |

All forum pages were read as the Wayback HTML itself (developer.zebra.com returns 403/404 directly). Replies signed "Robin West", "Steven Si", "Dmitry Prokhorov … Posted on behalf of Zebra Technologies", "Alexander Palchikov … Posted on behalf of Zebra Technologies" are treated as Zebra staff.
No fetched page contained instructions aimed at the reader; no injection attempts seen.

---

## Q1. Stock requirements for gap sensing on the QLn420

### 1.1 Sensors and their position
- **Fixed, centred sensors** [Z, 0.9]. M3 p.1: "Black mark and gap media sensing using fixed center position sensors". M3: "Center-loading media locking for variable roll widths" (the roll is always centred, so the sensors always see the web centreline).
- **Gap sensor location** [Z, 0.8]. M1 p.12 Fig. 2 "QLn420 Shown", item 14 "Gap Sensor": in the base of the media path just behind the printhead, near the centre. Bar sensor (item 2) is in the media cover facing the liner back.
- **Sensor-to-print-line distance.** Bar sensor: "0.625 in. (15,87 mm) +/-0.025 in." for QLn420 (M1 p.65) = 127 dots. Gap sensor to burn line: **not found** (looked in M1, M2, M3, M4, M7, M12). M4 p.233 (SET-TOF) gives "the physical distance between the media sensor and the print line (120 dots for most models)", unspecific.
- **Separate SENSOR TYPE item on the QLn420 LCD** [Z, 0.8]. M1 p.89 SENSORS menu: "SENSOR TYPE — Select the media sensor that is appropriate for the media that you are using. The reflective sensor can be used with all media types. The transmissive sensor should be used only for simple gap media." (The wording is copied from industrial manuals.) F4 shows a QLn420 ZPL configuration label with separate lines "Media Type: Mark" and "Sensor Select: Reflective".
  - [I, 0.5] Probably linked to `media.sense_mode` (M4 p.216: GAP-SENSE "configure[s] the system to use the transmissive sensor"). Not proven. `device.sensor_select` is NOT marked for QLn in the M6 mobile SGD matrix (p.1678, only ZQ610/620/630). Check "Sensor Select" on the ZPL configuration label after any gap setup.

### 1.2 Published dimensional limits (QLn420)
| Parameter | Value | Source |
|---|---|---|
| Media width | 2.0–4.4 in (50.8–111.76 mm) | [Z] M1 p.65; M3 "2.0" (51 mm) … 4.4" (112 mm)" |
| Max print width | 4.1 in (104 mm) | [Z] M3 |
| Label length | 0.5–32 in (12.7–813 mm) | [Z] M1 p.65, M3 |
| Thickness | "0.0024 in. to 0.0075 in. (0,061 mm to 0,190 mm)" (M1 p.65) vs "Minimum Media Thickness 3.2 mil (0.081 mm) … Maximum 7.5 mil (0.190 mm)" (M3) | [Z] **disagreement**; order ≥0.081 mm to satisfy both |
| Max tag thickness | 0.0075 in (0.190 mm) | [Z] M1 p.65 |
| Roll OD | "2.6 in, (66,8 mm) O.D." | [Z] M1 p.65 |
| Core ID | "0.75 in. (19 mm) or 1.38 in (35,05 mm) minimum dia. for linered"; coreless 0.75 in supported | [Z] M1 p.65; M3 "0.75" (19mm) or 1.375" (34.9mm)" |
| Winding | "Use Zebra brand direct thermal media that is outside wound." | [Z] M1 p.65 |
| Media types | "Media may be reflective (black mark) sensing, or transmissive (gap) sensing, die-cut, continuous, or linerless. For die-cut labels, use only full auto dies." | [Z] M1 p.65 |
| Black mark location | "The reflective media black marks should be centered on the media roll." | [Z] M1 p.65 |
| Black mark size | "Minimum mark width: 0.5 in. (12,7 mm) perpendicular to inside edge of media, centered within the width of the roll. Mark length: 0.12 in. to 0.43 in. (3-11 mm)" | [Z] M1 p.65 |
| Black mark size (KB) | "2.4mm to 11.0 mm long by at least 12.7 mm wide, centered on the media … Black marks should be greater than 1.0 ODU (optical density" | [Z] M8 |
| Max label length setting | LABEL LENGTH MAX "at least 1.0 in. (25,4 mm) greater than the actual label length plus the inter-label gap. If yu set the value to one that is smaller than the label length, the printer assumes that continuous media is loaded, and the printer cannot calibrate." | [Z] M1 p.78 |

### 1.3 What is NOT published for the QLn420
- **Inter-label gap minimum/maximum: not found for QLn** (M1, M2, M3, M7, M8, M12 ZQ600 Plus media specs). Closest:
  - QL series (predecessor) M11 p.65: "Inter-label Gap 0.08 in. to 0.16 in. (.12 in. preferred) (2 mm to 4 mm [3 mm preferred])" [Z, other family, 0.6].
  - Industrial ZT docs (lane 05): 2 mm min, 3 mm preferred [Z, other family].
- **Notch/hole dimensions: not found for QLn.** Only M8: "Notched media or media with a hole as the separator marking requires that the notch or hole be located on the label in a place that the sensor will see it. Make sure that the hole/notch centered on the media and the sensor is actually going to be able to locate it" [Z, 0.85].
- **Liner/face opacity or transmissivity: not found** in any Zebra mobile document. Closest:
  - M13 (Eltron HT146 desktop, other family): "The gap sensing feature depends on the ability of the transmissive (gap) sensor to 'see through' the label liner between labels. Label and label backing opacity vary due to manufacturing differences in label stock. The sensor may have difficulty distinguishing the difference between labels and the liner. This may require the user to AutoSense the media." [Z, 0.5]
  - M5 PDF p.467, pg. 15-8 (all mobile CPCL printers): "Gap and Bar Sense commands can be followed by a number to adjust sensitivity. This is useful for gap sense stock from vendors other than Zebra." [Z, 0.75]
  - M4 p.209: default thresholds "70 for mark\bar media and 50 for gap media. These values are selected to be compatible with a wide range of medias, however if the media is unusual performance may be improved through this calibration process." [Z, 0.85]
- **Perforations in the gap:** no restriction found. Zebra's own mobile 4×6 rolls are perforated (M10 p.47 "Perf." = X for 10041912, 10023377, LD-R4AW5B) [Z, 0.85]. [I, 0.7] A perforation inside the gap only adds light in a region that should already read "gap"; harmless.
- **Rounded corners:** nothing for QLn. [I, 0.8] Irrelevant: the sensors read the centreline, corner radii are at the edges.
- **Fanfold:** QLn420 user guide says nothing. M3 lists the accessory "Heavy-duty mount with fanfold tray". QL predecessor M11: "QL 420 models will accept fanfold media if used with an external media supply" [Z, other family].
- **"Full auto dies": Zebra does not define it** (searched M1, M2, M6, M12 and the web). [I, 0.3] Most likely "labels fully die-cut through the face stock, waste matrix removed, giving a clean full-width gap" (as opposed to butt-cut or nicked/partial cuts).

### 1.4 Evidence that thin, translucent desktop-type third-party labels fail on QLn gap sensors
- **Direct evidence: not found.** Looked in: Zebra KB (M8, M9, M13, legacy cpws pages), developer forum (threads 31119, 31537, 33121, 35829, 36001, 36977, forum 24533, comment 41431), docs.zebra.com mobile guides, web searches for "translucent / thin liner / generic labels / gap not detected" with mobile model names.
- **Indirect** [Z/C]:
  - Zebra says opacity variation can defeat gap sensing and the fix is sensitivity calibration (M13, other family).
  - Zebra says the threshold argument exists for non-Zebra gap stock (M5 PDF p.467, pg. 15-8).
  - Zebra staff (F2, Dmitry Prokhorov): "It would be helpful to see a photo of both sides of paper media used to print your labels. There some type of media may that may produce issues." [C, 0.6]
  - M1, M3, M12 all say "Use Zebra brand direct thermal media".
- **Challenge to the lead's reading** [I, 0.6]:
  - Printer A's report gives `Gap [DAC:140,Thr:50,Cur:140]`. M4 p.249 polarity: "For the gap sensor, if the value is less than the threshold, the sensor is currently detecting a gap in the media (the liner)." So at report start the gap sensor read 140, far above the default 50: it saw "label", not "gap", through this stock.
  - The face is therefore not transparent to the sensor. What is unknown is the **liner-only** reading in the gap. It must fall below 50 (or below a re-tuned threshold) for gaps to be seen.
  - Visible show-through of black print is not the same as the gap sensor's transmission (sensor wavelength not documented; typical gap sensors are IR — general knowledge, unverified for QLn).
  - So "too translucent" is plausible but not shown by the evidence. One `AUTOCAL` or sensor-profile test settles it (see 3c and the test list).
- **Thresholds on printer A are the factory defaults** [Z+I, 0.8]: Thr 50 (gap) and 70 (bar) equal the M4 p.209 defaults, so nobody has run AUTOCAL or set a threshold on printer A (or ~JC does not touch thresholds; undocumented).
- `Back Bar [DAC:132,Thr:70,Cur:11]`: bar sensor reads 11 < 70 = "no bar" (M4 p.249: "For the bar sensor, if the value is more than the threshold, we are detecting a bar"). Consistent with a plain white liner back: in bar mode this stock never shows a mark [Z+I, 0.85].

### 1.5 Purchase specification (what to put on the order)
Generic numbers below are Zebra-documented unless tagged [I].

**Common to both roll types**
- Direct thermal paper label, **outside wound** (print face out) [Z].
- Label 4.00 × 6.00 in (101.6 × 152.4 mm) on a liner ≤ 4.4 in (111.8 mm) wide [Z limits; size from the field].
- Total caliper (face + adhesive + liner) **0.081–0.190 mm (3.2–7.5 mil)** [Z, M3 is the stricter source].
- Roll **OD ≤ 2.6 in (66 mm)** [Z]; core **0.75 in (19 mm)** or 1.375 in (35 mm) [Z]. [I] A 4×6 roll at 2.5–2.6 in OD holds about 105–115 labels (M10).
- One label per row, centred on the liner [I, implied by fixed centre sensors].
- Perforation across the liner in the gap: acceptable [Z: Zebra's own rolls are perforated].
- Ask the converter for a **sample roll** and run the acceptance test in "Only a hardware test can settle" before ordering in bulk [I].

**Gap roll**
- Die-cut labels with a full-width gap of **3 mm (0.12 in); accept 2–4 mm** [Z, QL predecessor M11; QLn value not published].
- Gap must cross the centre of the web (fixed centre transmissive sensor) [Z, M3/M8].
- No print, logos or dark coating on the liner (either side) or face in the centre track [I; desktop M15: the sensor profile shows when "pre-printed areas on a label" are read as gaps].
- Liner: standard translucent label liner (glassine/supercalendered). **No Zebra number exists for opacity**; acceptance = AUTOCAL returns "Gap sense set to xx" and the sensor profile shows one clean spike per label pitch [I, 0.6].
- Notch or hole instead of a gap: must be centred across the web (M8). Size: not published for QLn.

**Black-mark roll (lowest risk: the old stock worked, and QLn factory default is MARK)**
- Mark printed on the **liner back** (non-print side), **centred** on the web [Z].
- Mark width across the web **≥ 12.7 mm (0.5 in)** [Z]; [I] order ≥ 25 mm for margin.
- Mark length along the web **3–11 mm** (M1) / 2.4–11 mm (M8); [I] order 3–5 mm.
- Mark density **> 1.0 ODU**, carbon black, matte [Z for ODU; I for "carbon black, matte"].
- One mark per label, **located at the label separation (gap/perforation)** [Z: ^MN "If set to 0, the media mark is expected to be found at the point of separation. (i.e., the perforation, cut point, etc.)", M6 p.307]. A reseller listing of a Zebra 4×6 mobile roll describes this as "Black Mark Sensing 1/8" At Gap" [C, reseller text seen as a search snippet only, 0.4].

**Zebra's own 4×6 media for the QLn420** [Z, M10 pp.45–47, 0.85]
| Part # | Family | Roll | Perf. | Labels/roll | QLn420 in Zebra's table | Sensing stated |
|---|---|---|---|---|---|---|
| LD-R4AW5B | Z-Perform 1000D | 0.75" ID, 2.5" OD | yes | 105 | **x** ("ideal") | "Labels are equipped with black mark sensing." |
| 10023377 | Z-Perform 1000D | 0.75" ID, 2.25" OD | yes | 75 | o ("compatible") | not stated |
| 10041912 | Z-Essentials 500D | 0.75" ID, 2.6" OD | yes | 115 | not in table | not stated |
- Catalog legend: "x Media ideal for your mobile printer … o Media compatible with your mobile printer, but the printer can support a larger outer diameter."
- Most Zebra mobile label items in M10 carry a "black mark sensing" note. [I, 0.7] Zebra's mobile ecosystem defaults to black mark, matching the QLn factory default (M8: "By default the printer will be set to use the mark sensor").
- The catalog is the US edition; availability and part numbers in Mexico are unverified.

---

## Q2. Symptoms and their documented causes

### 2.1 One printed label followed by several blank labels
- **[C, QLn320 V68.19.7Z, gap media, Zebra staff Robin West, F1, 0.75]** User: "The printer prints one required label and two blank labels when I use … ^XA^MNW". Staff: "The issue here is definitely detection of label length. The ^MNW command only tells the printer that it should expect labels, not how long they are. The printer will still have a default label length it will be looking for. … The command to tell the printer to auto-detect the label length is "~JC" … It will waste 2 labels in order to get the detection complete, but then you should be fine until you change to a different type of label stock."
- **[C, QLn320 + ZQ620, user, F2, 0.6]** "If the printer is not calibrated, it rolls out 3 labels for every one I try to print." Zebra staff Steven Si: "Usually, the label calibration takes 2-3 labels at most … Once the calibration is done, the zpl.label_length will be set to whatever the label length detected by the calibration. If you know the label length beforehand, then you can use … ! U1 getvar "zpl.label_length"" to check.
- **[C, QLn320, F3, 0.5]** "when i print label its printing label along with 7 extra labels … media type was gap so i changed it to bar … as soon as i send data the configuration is automatically changed back to gap". Staff: "The configuration change is probably due to the commands used in the ZPL." (A per-job `^MN` overrides the stored mode.)
- **[C, QLn320, black-mark stock, F5, 0.6]** with `^MNM` and no calibration: "This prints 4 blank labels then data on number 5". Zebra-side reply: "You need to calibrate the printer so that it can detect the exact label length based on the black marks. Simply send a ~JC".
- **[C, ZQ510 (other family), F7, 0.5]** gap labels with `^MNW`: "the printer doesn't seem to detect the gap between the labels … It prints as if it is continuous". Zebra-side reply: calibrate with `~JC`.
- **[Z, QLn, M1 p.58]** "Skips labels: Check media for top of form sense mark or label gap. Check that the maximum print field has not been exceeded on label. Ensure bar or gap sensor is not blocked or malfunctioning".
- **[Z, QLn/ZQ500, M8]** wrong sensor causes "incorrectly feeding media, skipping, vertical drifting of print on the media, and media out errors".
- [I, 0.7] Photo 1 (one label, three blanks, one label) is the documented signature of an uncalibrated or wrongly calibrated length in label mode. It does not by itself prove a sensing failure: a stale or wrong `zpl.label_length` produces the same picture.

### 2.2 Only the first ~1 inch prints, then a short feed, not aligned to gaps
- **[C, QLn420 V68.20.01Z, black-mark 152.4 mm stock, F4, 0.7]** "It prints only every second label, after one label the next only some dots/lines are printed". Config label at the time: "Label Length: 1230", "Media Type: Mark", "Sensor Select: Reflective". Zebra staff (Robin): "The first thing to do is calibrate the media."
- **[Z, all mobile CPCL printers, M5 PDF p.477 (Appendix FAQ), 0.7]** "I send a label to the printer, and the label begins to print. Before all of the label is printed, there is a feed to the next label. This happens for 2 attempts before the printer stops. A. Make sure that the label length specified in your command line is shorter than the distance between your eye sense marks … the printer 'sees' an eye sense mark before the entire label has printed and assumes the label stock was not at top of form. It then feeds to the next top of form and tries again. After 2 tries, the printer advances to the next top of form and stops."
- **[Z, Link-OS CPCL, M4 p.217]** "When in LABEL mode, if the printer encounters a mark or gap while printing, the printer will truncate the label at the point the mark is found". M4 p.221 (ON-OUT-OF-PAPER): "The label area defined in the label session should be 32 dots less than the actual size of the label to ensure proper functionality"; Retries default 1. These are CPCL statements; ZPL behaviour on QLn is not documented.
- [I, 0.6] Photo 6 (identical ~1-inch slices about 51 mm apart, each starting at the same image rows) matches either a ~212-dot stored length or a premature "gap" that truncates and restarts the label. The ZPL lane (`04-zpl-anlam-arastirmasi.md`) covers which of the two fits the image rows.

### 2.3 Calibration stores a length far shorter than the label (~212 dots on 4×6)
- **No Zebra document or forum post explains a short calibrated length on QLn: NOT FOUND** (M1, M4, M6, M7, M8, F1–F7, searches on "label length 212", "calibration wrong label length QLn").
- Documented contributing factors:
  - LABEL LENGTH MAX smaller than label + gap + 1 in → "the printer assumes that continuous media is loaded, and the printer cannot calibrate" [Z, M1 p.78]. `ezpl.label_length_max` range 1.0–39.0 in, default 39 [Z, M6]. [I, 0.3] A value near 1.0 in (203 dots) would sit close to 212; cheap to rule out with a getvar.
  - Zebra staff (F2, Dmitry): "you may need to check a label length and max label length setting values … ! U1 getvar "zpl.label_length" ! U1 getvar "ezpl.label_length_max"" [C, 0.6].
  - AUTOCAL on failure: "no values are changed or saved" (M4 p.209) [Z]. [I, 0.5] A failed calibration can leave an old value in place; ~JC failure behaviour on QLn is undocumented.
  - Community (F2, Sal Quintanilla): setting media tracking then immediately sending ~JC "was perhaps too soon, and I'd still be in CONTINUOUS mode during calibration"; he polls with `^XA^HH^XZ` before calibrating [C, user, 0.4]. Relevant to the app's single-write "Calibrar".
  - Zebra staff (F6): fleet where calibration did not update media settings: "update firmware to the latest version and then restore factory default settings. And after that calibrate them one more time." [C, 0.5]
- [I, candidates, each ≤0.4] (a) false gap transitions on this stock (contrast near threshold); (b) stale value from earlier stock or a manual setvar; (c) calibration run in the wrong mode; (d) label-length-max limit; (e) the gap-sensor-to-burn-line distance, if the sensor read "gap" continuously during calibration (distance not published).

### 2.4 FEED does not advance exactly one label
- **Success criterion** [Z, M8]: "The printer should then feed one label properly each time you press the feed button."
- **What FEED does** [Z, M1 p.31]: "Label media will be advanced to the next gap or bar sense marker. Journal (plain) media will be advanced by a length determined by the printer's software."
- **Search length** [Z, Link-OS, M4 p.232, SETFF]: "this value determines how far the printer will feed in search of a mark or gap. If such a mark is found during that time, the feed operation stops. If no such mark is found, the feed operation ends without error. This also applies if the feed key is pressed". Default FeedLength "2030 dots, or 10 inches".
- **After calibration** [Z, QLn V68.20.01Z, M7 p.9]: "The label feed length after a calibration will now be updated to use the newly calibrated length."
- [I, 0.5] So: with an undetectable gap, FEED moves a fixed ~10 in (≈1.6 labels). After a bad calibration storing ~212 dots, FEED would move ~1 in. Either way, FEED ≠ one label means the gap is not being found or the stored length is wrong.

### 2.5 Media-out errors with stock loaded
- [Z, M8]: wrong sensor → "media out errors".
- [C, Zebra staff, lane 05 S8/35092]: continuous stock in gap or bar mode "will feed trying to find a gap or mark… display an out of media error".
- [Z, M7 p.30, ZPL notes for QLn]: for continuous ZPL, `^xa^mnm^xz` then `^mnn` so the bar sensor is used "to determine if it is out of media".
- [I, 0.75] On this stock, bar/mark mode (QLn factory default, M8) finds no mark (Cur 11 < Thr 70) and runs to `ezpl.label_length_max` (default 39 in) → media out or long blank feed. In gap mode, a liner that never reads below threshold would do the same.
- Other doc'd causes [Z, M1 p.57]: cover not latched, spindle binding, label not removed in peel mode, "label sensor is not blocked".

---

## Q3. Recovery options when calibration gives a wrong length

### 3a. Exact recalibration procedure
**Documented** (QLn/ZQ500, M8, verbatim):
```
! U1 setvar "media.type" "label"
! U1 setvar "media.sense_mode" "gap"      (black mark: "bar")
~jc^xa^jus^xz
```
- "The printer should feed a few labels out to calibrate and then you will need to turn the printer off and then back on to complete the calibration. The printer should then feed one label properly each time you press the feed button."
- Older Zebra KB (M9, QLn predecessors): "Once the printer finishes the calibration, you must send the ^JUS command to save the value."
- Label consumption: "Usually … 2-3 labels at most" (F2 staff); "waste 2 labels" (F1 staff); AUTOCAL "uses two labels worth of media" (M4 p.209).
- Loading [Z, M1 pp.28–29]: roll between the supports, "Ensure that the media pulls off the core in the direction shown … the media should be able to spin freely on the supports"; for tear-off mode, pull the media out of the printer and close the media cover until it latches.
- Other triggers [Z, M6]: `! U1 do "zpl.calibrate" ""` ("measures the media label length … sets "zpl.label_length""), `ezpl.manual_calibration`, `ezpl.head_close_action "calibrate"`. LCD "LABEL LENGTH CAL" exists on ZQ600 Plus (M12, other family) but is **not** in the 2012 QLn420 guide.
- **Recommended order** [I, 0.7], combining the above:
  1. Load the roll, latch the cover, printer idle.
  2. Send the two setvars alone; wait ~1 s; confirm with `getvar media.sense_mode` / `ezpl.media_type` (or `^HH`) that the mode changed (F2 community warning).
  3. `! U1 AUTOCAL` (utilities session, see 3c): read the reply. "Gap sense set to xx" → continue. "Gap not detectable: xx" → stop; gap mode cannot work with this stock at any threshold the printer can find.
  4. `~JC` (or `do "zpl.calibrate"`), wait until feeding stops.
  5. `getvar zpl.label_length` must be ≈ the label pitch (≈1218 + 24–32 dots gap for this stock, ±1–2 %; whether it stores label or pitch is undocumented). If it is ~212 or wildly off, do not save.
  6. `^XA^JUS^XZ`, power off/on (M8), press FEED three times: three single labels.
- Practical consequence: costs ~3–5 labels per printer; must be redone whenever the roll type changes (F1 staff).

### 3b. Run die-cut stock in continuous/journal mode with a fixed length
- **Documented behaviour:**
  - [Z, M8]: journal "media.sense_mode … not required … This function will be done by the specified label length within the print job."
  - [Z, M4 p.217]: JOURNAL "if the printer encounters a mark or gap while printing, the printer will ignore it and continue to print through the mark to the label length defined in the label session. When in JOURNAL mode, the only way to synchronize to a mark or gap is to use the FORM command."
  - [C, Zebra staff, F1]: "The ^MNN^LL commands effectively tell the printer that you have continuous (receipt) type paper, not labels, so it will eventually be wrong."
  - [C, QLn320 + staff, F5]: `^MNN ^LL406` on 2-in black-mark stock: "label creep 'down' a little on each label"; staff: calibrate.
  - [Z, other family ZT400, M15]: "Vertical image or label drift — The printer is using non-continuous labels but is configured in continuous mode."
  - [Z, QLn, M7 p.30]: for continuous ZPL send `^xa^mnm^xz` first so the bar sensor detects out-of-media.
- **Drift per label** [I, 0.7]: error per label = (set length − real pitch); it accumulates with no resync. Neither Zebra feed accuracy for the QLn nor die-cut pitch tolerance is published (**not found**). Measure it: print 20 labels and measure the offset of label 20.
- **Where the tear lands** [I, 0.7]: at the end of the programmed length plus `ezpl.tear_off`, not at the perforation, unless the length equals the pitch exactly. Each manual tear or power cycle needs operator realignment (no gap sync).
- **FEED key** [Z, M1 p.31 + M4 p.232]: in journal mode it advances "a length determined by the printer's software" (CPCL default 2030 dots = 10 in). [I] Set `media.feed_length` to the pitch so FEED = one label (CPCL SETFF, M4 p.232; persistent only after `zpl.save`).
- **Paper-out** [Z+I, 0.6]: works if the bar sensor is selected (`^MNM`/`media.sense_mode bar` before `^MNN`, M7 p.30): plain white liner still reflects, an empty path does not (`sensor.back_bar.ppr_out_thold` exists, M6 p.992). Not tested on this stock.
- **Verdict** [I]: a stop-gap for a few days with an operator who realigns; not a production fix.

### 3c. Adjust sensor calibration / thresholds; restore defaults
- **Threshold auto-tune: AUTOCAL** [Z, Link-OS CPCL M4 p.209, 0.65 that it exists on V68]:
  - "The AUTOCAL command is used to calibrate the detection thresholds of the printer based on the currently selected media type. By default, the printer is preset to calibration thresholds of 70 for mark\bar media and 50 for gap media."
  - "the current sensor (as selected by either BAR-SENSE or GAP-SENSE commands) threshold is set. When the command completes, a text message is returned via the same port … `Bar sense set to xx` … The word "Bar" will be replaced with "Gap" … This value is saved as a permanent setting automatically".
  - "If a mark or gap cannot be found or cannot be reliably detected … `Bar not detectable: xx` `Current value unchanged.` … no values are changed or saved."
  - Utilities sessions only; example `! U1 AUTOCAL<CR><LF>`. Side effect: "AUTOCAL performs a SETLP 7 0 40, and also performs a SETLF 0" (line-print font settings).
- **Manual threshold** [Z, M4 pp.212/216]: `! U1 GAP-SENSE 50` then `! U1 SETVAR "zpl.save" ""`. "The valid range is technically 0 to 255, though in reality only values between 30 and 225 can provide meaningful gap detection." Not persistent without `zpl.save`. Legacy mobile (M5 PDF p.467) and M9: "You may need to use them if you are having trouble getting the printer to calibrate once the printer is in Gap Mode."
  - [I, 0.6] Choose a value midway between the liner-only and label readings. Get the readings from `! U1 getvar "sensor.gap.cur"` (marked for QLn in the M6 mobile matrix p.1690; M4 p.249 says "There are no public SGD equivalents", **disagreement**, the getvar settles it) with a gap and then a label over the sensor, or from a sensor profile.
- **Sensor profile** [Z]: `~JG` "Forces a label length measurement, recalibrates the media and ribbon sensors, and prints a graph (media sensor profile)" (M6 p.1756). `device.sensor_profile` "print"/"reply" is marked for QLn (M6 p.1678). LCD: Tools → PRINT INFORMATION → SENSOR PROFILE (M1 p.79, p.89). Reading it (desktop doc, M15): "The spikes should be the same distance apart as the gaps are on the media. If the gap distances are not the same, the printer is having difficulty determining where the gaps are located."
- **LCD**: SENSORS → "MEDIA/RIBBON CAL: Use this menu item to adjust the sensitivity of the media and ribbon sensors"; "LABEL SENSOR" and "TAKE LABEL": "This value is set during sensor calibration. Do not change this setting unless you are told to do so by Zebra Technical Support" [Z, M1 p.89]. Procedure for MEDIA/RIBBON CAL on QLn: **not found**.
- **ZPL ^SS** [Z, generic M6 p.349]: sets web, media, label length and LED values "set during the media calibration process". F4 shows the QLn420 ZPL config label carries matching fields ("Web Sensor: 020 Media Sensor: 024 … Trans Gain: 153 … Trans LED: 059 … Mark LED: 055"). QLn support for ^SS: **not documented** [I, 0.4].
- **Restore defaults**:
  - `^JUF` "reload factory settings", `^JUN` "reload factory network settings", `^JUA` both; "These values are lost at power-off if not saved with ^JUS" [Z, M6 p.278].
  - QLn V68 (M7 p.10): "we recommend users default the printer after updating … send these ZPL commands to the unit: ^XA^JUF^XZ ^XA^JUS^XZ Wait 5 seconds after sending these command and then power cycle the printer." M7 p.27: "Note that this will reset the printer's configuration. Any previously installed customer unique configuration commands will need to be re-applied."
  - `device.restore_defaults` values in M6 p.757: "ip", "wlan", "internal_wired". M7 adds "power" and "all" ("SGD: add ability to restore all defaults (device.restore_defaults with "all" option)").
  - **Does ^JUF/^JUN wipe Bluetooth pairing? NOT FOUND** (searched M4, M6, M7, Link-OS 6.2 notes, docs.zebra.com). Only: "Bluetooth pairing bonds will be retained across upgrades, but not across printer OS downgrades" (Link-OS 6.2 notes) and `bluetooth.clear_bonding_cache` exists. Industrial docs (other family): printer reset "Restores all printer settings other than the network settings"; ZQ600 Plus "Load Defaults: Restore specific printer, print server, and network settings back to the factory defaults … you need to reload all settings that you changed manually" (M12).
  - [I, 0.7] ^JUF returns media type to the factory MARK default (M8: default is mark), so after ^JUF the plain stock fails until reconfigured. Defaults do not improve sensing; use them only to clear corrupted settings before a clean calibration. Avoid ^JUN/^JUA/"all" on Bluetooth-paired fleet printers until the Bluetooth effect is tested on one unit.
  - `device.command_override` list "is saved when the printer is powered off and is not cleared when the printer is defaulted" (M6 p.685).

### 3d. Notch/hole sensing, or making plain stock detectable
- [Z, M8]: holes/notches work if "centered on the media and the sensor is actually going to be able to locate it". Hole/notch dimensions for QLn: not found.
- [Z, M3]: sensors are fixed in the centre; nothing can be moved to a different track.
- [I, 0.8] Field options are impractical: punching a centred hole in every gap of a roll by hand, or printing marks on the liner back. Ordering stock with pre-printed black marks (1.5) is the industrial version of this.
- [I, 0.4] The SENSOR TYPE text "The reflective sensor can be used with all media types" (M1 p.89) is industrial boiler-plate. On the QLn the bar sensor reads the liner back, which is uniform on this stock (Cur 11). Do not rely on it.

### 3e. Replace the stock
- [Z]: "Use Zebra brand direct thermal media" (M1 p.65, M3, M12). Spec and Zebra part numbers in 1.5.
- [I, 0.85] Black-mark 4×6 mobile rolls work with the QLn factory default (MARK) and with the previous field experience. They also remove the dependence on liner contrast.

---

## Q4. Print mode "cutter" (CORTADOR) on a QLn420 without a cutter

- **Definitions** [Z, generic M6 ^MM p.305–306]:
  - "Tear-off — after printing, the label advances so the web is over the tear bar."
  - "Rewind — … The next label is positioned under the printhead (no backfeed motion)."
  - "Cutter — after printing, the media feeds forward and is automatically cut into predetermined lengths." Values "C = Cutter (depends on printer model)"; "Be sure to select the appropriate value for the print mode being used to avoid unexpected results."
  - Legacy KB (M14): "Cutter - Sets the printer for cut mode cutting after each label printed. The labels are loaded though a cutter module".
  - Backfeed is a separate setting [Z, M6 ~JS p.276]: default "N —normal — 90 percent backfeed after label is printed"; "The most common way of eliminating backfeed is to operate in Rewind Mode."
- **SGD links** [Z, M6 p.881–882]: `media.printmode` "is equivalent to ^MM"; "C" ↔ getvar/LCD "CUTTER"; marked for QLn in the mobile matrix (p.1686). `ezpl.print_mode` is the SGD behind the two-key "Print Mode" line (M4 p.248); it is absent from M6. `device.cutter_installed` getvar "Yes"/"No" exists (M6 p.691).
- **QLn specifics** [Z]:
  - LCD (M1 p.78): "PRINT MODE — Select a print mode that is compatible with your printer options", sample value "REWIND". The M4 two-key sample also shows "Rewind...Print Mode". [I, 0.5] Rewind may be the QLn factory default.
  - M7 p.9 (V68.20.01Z): "APPLICATOR mode will be offered and selectable, and the printer will use APPLICATOR paper movement behavior while in the mode; however since the printer does not have an applicator option, the printer will not wait for applicator signals." So the QLn firmware does offer modes for hardware it lacks. **Cutter on QLn: not documented.**
- **Why the LCD item may be locked** [Z + I]:
  - QLn420 default `display.password.level` = "selected": "The user will be prompted to enter a password only if the WML card contains a password ="on" attribute and the user attempts to change a setting" (M6 p.810). M7 p.15: "MEDIA TYPE in the QLn420 … Settings menu is now modifiable and password protected. The default password is "1234"." M7 p.10: "Front Panel passwords are now supported … on the QLn420. The password level can be set from the Tools menu." [I, 0.5] The PRINT MODE card may be password-protected as well.
  - **Command override** [Z, M7 p.31]: "device.override … permanent settings which indicate whether or not the specified ZPL commands are ignored … Supported ZPL commands that can be overridden: ^MN and ^MM". If ^MM is on the list, the app's `^MMT` is silently ignored and the mode stays CUTTER. Config label shows "ACTIVE COMMAND OVERRIDE" (M6 p.685). Check `! U1 getvar "device.command_override.list"`. [I, 0.25] prior; cheap to rule out.
  - [I, 0.4] Or a startup file (CONFIG.SYS/AUTOEXEC.BAT on E:, M7 p.30 mentions ZPL in these files) re-applies the mode at power-up.
- **Can cutter mode alone explain extra feed after each label?** [I, 0.75] **Not whole blank labels.** By the ^MM definition, cutter mode adds a fixed forward move to the cut position after each label (then backfeed per ~JS). That is a constant distance of the order of the cutter offset, not one or more label pitches. Three blank 6-in labels per print (photo 1) needs a length/sensing fault (2.1). Cutter mode can add a constant short over-feed or misplace the tear point [I, 0.4]. Hardware test: `getvar media.printmode`; set "T"; compare one print in each mode on a calibrated roll.

---

## Recovery options ranked for THIS stock (plain white, die-cut, 3–4 mm gap, perforated, thin)

| Rank | Option | Expected to work | Why |
|---|---|---|---|
| 1 | Replace with black-mark 4×6 mobile rolls (spec 1.5; e.g. Zebra LD-R4AW5B), printer in MARK/bar (factory default) + calibrate once | **0.9** | Old black-mark stock already worked; factory default is MARK; no liner-contrast dependence |
| 2 | Gap mode + clean calibration with AUTOCAL check (3a steps 1–6) | **0.5** | Printer A sees the face (Cur 140 vs Thr 50); liner-only reading is unknown. Decided by one AUTOCAL reply |
| 3 | Gap mode + manual threshold from measured `sensor.gap.cur` / sensor profile, then ~JC + `zpl.save` | **0.4** (only if 2 is marginal) | Zebra documents thresholds for non-Zebra gap stock (M5); needs a technician-level test per printer |
| 4 | Journal/continuous mode, fixed length = pitch, bar sensor for paper-out | **0.3** for production, **0.7** as a supervised stop-gap | No resync: drift accumulates, tear point wanders (F1, F5, M15) |
| 5 | Restore defaults (^JUF + ^JUS + power cycle), then redo 2 | **0.15** as a fix by itself | Clears corrupted settings only; returns to MARK; Bluetooth impact unknown |
| 6 | Make the plain stock detectable (punch holes / add marks) | **0.1** | Impractical in the field; order marked stock instead |

---

## Disagreements / Gaps
- QLn420 minimum thickness: 0.061 mm (M1) vs 0.081 mm (M3).
- Black-mark minimum length: 3 mm (M1) vs 2.4 mm (M8).
- `sensor.gap.cur` / `sensor.gap.thold`: marked for QLn (M6 p.1690) vs "no public SGD equivalents" (M4 p.249).
- Zebra-side reply in F3 (Hunter Bradshaw account) suggests `^XA^MNA^XZ~JC`; M6 ^MN says A "is supported only on G-series printers". Do not use ^MNA on QLn.
- **Not found** (with places searched): QLn gap min/max; notch/hole size; liner opacity spec; gap-sensor-to-burn-line distance; meaning of "full auto dies"; any explanation of a ~212-dot calibration; whether ^JUF/^JUN clear Bluetooth pairing; QLn procedure for LCD MEDIA/RIBBON CAL; whether "cutter" is offered on the QLn LCD; QLn feed accuracy. Searched M1–M15, F1–F7, docs.zebra.com mobile/desktop/industrial guides, Zebra KB (live + Wayback), developer forum (Wayback), web search.
- Evidence that thin translucent third-party labels fail on QLn gap sensors: none direct (1.4).

## Only a hardware test can settle
1. **Readings, as-is**: two-key report + ZPL configuration label (Tools → Print Information). Record firmware, Media Type, **Sensor Select**, Print Mode, Label Length, Web/Media sensor values, ACTIVE/INACTIVE COMMAND OVERRIDE.
2. **Getvars**: `media.type`, `media.sense_mode`, `ezpl.media_type`, `zpl.label_length`, `ezpl.label_length_max`, `media.printmode`, `ezpl.print_mode`, `device.command_override.list`, `display.password.level`, `device.cutter_installed`, `sensor.gap.cur`, `sensor.gap.thold`, `sensor.back_bar.cur`.
3. **Gap contrast** (decisive): gap mode → `! U1 AUTOCAL` → reply "Gap sense set to xx" or "Gap not detectable: xx".
4. **Sensor profile** (`~JG` or LCD): one spike per label pitch (≈155–156 mm), nothing in between?
5. **Calibration result**: 3a sequence → `zpl.label_length` ≈ pitch? → ^JUS → power cycle → FEED ×3 = three single labels.
6. **Stock**: measure label, gap, pitch and total caliper; hold the liner to light; photograph both sides (Zebra staff request, F2).
7. **Control**: one old black-mark roll in MARK mode on the same printer.
8. **Cutter**: `getvar media.printmode`; `setvar "media.printmode" "T"` + `^JUS`; does the LCD follow? Compare feed per label T vs C on a calibrated roll.
9. **Journal fallback** (if used): 20 labels with `^MNN` and length = pitch; measure the offset at label 20.
10. **Defaults**: on one non-critical unit only, `^JUF` + `^JUS` + power cycle; check whether phones must re-pair.

# 04 — ZPL/SGD firmware semantics on the QLn420 (V68, Link-OS 5)

Lane: res-zpl-semantics, 2026-12-10. Extends [07-zpl-semantics-research.md](../../zebra-qln420-inceleme-2026-12-08/ekler/07-zpl-semantics-research.md) and [05-media-sensing-research.md](../../zebra-qln420-inceleme-2026-12-08/ekler/05-media-sensing-research.md); facts established there are cited, not re-derived.

Tags: **[Z]** documented by Zebra (URL + verbatim quote + page), **[C]** community or Zebra-staff forum reply, **[I]** my inference. Confidence 0–1 after each item. Sources about other printer families are flagged **(other family)**.

## Bottom line

**The documentation leaves the mechanism open, and it undercuts the "^POI" half of it.**

1. [Z, 0.85] On the QLn, ZPL under `^PON` prints **bottom first**. `^POI` makes it print **top first**.
2. [I, 0.75] So a page shorter than the format holds the **top** rows of the format under both `^PON` and `^POI`. The two differ only in **print order**:
   - `^PON`: the leading end of the strip shows format row ≈212 first, and the 148 blank quiet-zone rows come last.
   - `^POI`: the 148 blank rows come first, then QR row 0, then row 1, then a sliver of row 2.
3. The lead's stated print order is "centre slice → sides → full bar → nothing". That is descending format rows, which is **`^PON` order on a QLn**.
4. The lead excluded `^PON` with the timing-pattern argument. That argument assumed `^PON` prints top-first, so that the rows would be 4→6. On a QLn, `^PON` would also show rows 0–2, so the QR content alone cannot separate `^PON` from `^POI`. Only the strip's direction of travel can.
5. Two documented-in-principle routes produce "only the top ≈212 rows":
   - **(A)** the page itself is ≈212 dots long;
   - **(B)** a 1218-dot page truncated after ≈212 printed rows at a sensed gap. CPCL documents LABEL-mode truncation, and the app sends `media.type=label`.
6. (B) yields the observed content **only under `^POI`**. Under `^PON`, (B) would print format rows 1006–1217, which are blank on the QR label.
7. (A) has **no documented cause**: the app wrote `zpl.label_length` 1218 immediately before the format, and the QLn does not re-learn length at run time.

| Combination | Printed format rows | Print order from the leading end | Fits photo 6 content? |
|---|---|---|---|
| `^PON` + page ≈212 (A) | 0…211 | row 211 → 0 (sliver, sides, full bar, then 148 blank) | yes |
| `^POI` + page ≈212 (A) | 0…211 | row 0 → 211 (148 blank, full bar, sides, sliver) | yes |
| `^POI` + page 1218, truncated after ≈212 printed rows (B) | 0…≈211 | row 0 → 211 | yes |
| `^PON` + page 1218, truncated after ≈212 printed rows (B) | 1217…≈1006 | row 1217 → 1006 | **no** (blank) |

Upright test for the photo team [I from Z, 0.8]:
- Under `^PON`, the QR reads upright (finder row 0 above row 2, column-8 format bits just right of the **left** finder) when the end that left the printer first points **down**.
- Under `^POI`, it reads upright when that end points **up**.

## Update 2026-12-10 after the photo direction check (foto-adli, ekler/01)

- **Observed** [field, per foto-adli]:
  - In photo 6 the strip end farther from the printer led.
  - Each band starts at format row ≈211 and ends at row ≈148, so it was printed bottom-first.
  - The QR reads upright with the leading end pointing down.
  - Paper advance is 417 ± 10 dots per job.
- **Reading** [I from Z, 0.8]:
  - Per R1 this is **`^PON`**.
  - Under `^PON`, truncation of a 1218-dot page (B) would have printed rows 1217…1006, which are blank. So (B) is excluded.
  - The only consistent combination is **`^PON` + effective page ≈212 dots (A)**.
- **Where ≈212 comes from** [Z + field, 0.6]:
  - On gap/mark media the page length is the calibrated `zpl.label_length` (R1, R6).
  - The app README (lines 190 and 194, v4.21) records that a real QLn420 report showed `Gap/Notch` with **ZPL Label Length 212** on this 4×6 stock. It adds that calibration can store "212 gibi yanlış değer" ("a wrong value like 212").
  - A stored 212 explains the page with no extra assumption, **provided the job did not overwrite it with 1218**.
- **Why 1218 may not have applied** [I, ranked]:
  1. [0.5] The phone at printer B runs an app build older than the per-job setvar. In the repo, `printCommands()` gained `labelLengthCommand()` in commit be43580 (2026-12-01, versionName 4.21). Before that the job carried only `^LL1218`, which has no effect on gap/mark media on V68 (R6). With an old build this is fully explained by documentation.
  2. [0.25] Something later in the same job reinstates the calibrated length: the `media.sense_mode` setvar or the `^MNY`/`^MNM` in the header. This is not documented; a getvar right after a job settles it.
  3. [0.15] A length cap: `ezpl.label_length_max` set to about 1.0 in (minimum 1.0 in = 203 dots per R2). Not documented as a page cap; one getvar settles it.
- **The 417 ± 10 pitch** [I, 0.4]:
  - It is ≈ 2 × 208–212: one page plus one blank page of about the same length.
  - This matches the generic pattern "wrong length → blank labels between prints". In C1 (QLn320, ^MNW, uncalibrated) the user saw "one required label and two blank labels".
  - Tear-off present/backfeed (≈32 dots) cannot produce it.
  - No QLn document states the feed after a page whose expected gap is not found.
- **Decisive checks**, no paper waste except the last:
  - On printer B: `! U1 getvar "zpl.label_length"`, `! U1 getvar "ezpl.label_length_max"`, `! U1 getvar "ezpl.media_type"`, `! U1 getvar "appl.name"`.
  - Check the app versionName on the phone used with printer B.
  - Then send one job from a ≥4.21 build and immediately read `zpl.label_length` and `~HS` field `dddd`. If either reads 212, something in the job resets it; bisect by dropping the media setvars, then `^MN`.

## Sources

| # | Source | URL | Local copy | Conf. |
|---|---|---|---|---|
| R1 | Link-OS V5 / V68.20.10Z Printer OS Release Notes P1040502-501 (all V68 builds, 34 pp.) | https://www.zebra.com/content/dam/zebra_new_ia/en-us/software-printer/firmware/en/release-notes/v68-20-10z-p1040502-501-qln320-release-notes.pdf | `kaynak/v68-20-10z-release-notes.pdf` | 0.95 |
| R2 | ZPL II/ZBI2/SGD Programming Guide, docs.zebra.com: ^PO ^LL ^LH ^LS ^LT ^PF ^MM ^MN ^MF ^ML ~JC ^JU ~HS ~JS ~TA ^PW ^PQ ^XZ; SGD zpl.label_length, zpl.calibrate, zpl.system_status, zpl.label_orientation, ezpl.manual_calibration, ezpl.media_type, ezpl.label_length_max, ezpl.label_sensor, ezpl.tear_off, ezpl.head_close_action, ezpl.power_up_action, media.printmode, media.tof, device.host_status, media.dynamic_length_calibration, device.cutter_installed; mobile SGD support matrix | https://docs.zebra.com/us/en/printers/software/zpl-pg/ (page paths `c-zpl-zpl-commands/r-zpl-<cmd>.html`, `c-sgd-printer-commands/r-sgd-<name>.html`, `c-zpl-sgd-command-sgd-command-support/r-zpl-sgd-command-sgds-supported-mobile-printers.html`) | — | 0.9 |
| R3 | Zebra Programming Guide P1012728-008 (2013), ^PO page p.328, with the rendered example | https://support.zebra.com/cpws/docs/zpl/PO_Command.pdf (via http://web.archive.org/web/20201126085517id_/…) | `kaynak/zpl-pg-2013-po-command.pdf` | 0.9 |
| R4 | CPCL Programming Guide for Link-OS 1073699-001 (QLn320 V68.19.x examples) | https://www.zebra.com/content/dam/support-dam/en/documentation/unrestricted/guide/software/cpcl-link-os-pg-en.pdf | `kaynak/cpcl-link-os-pg-en.pdf` | 0.9 |
| R5 | QLn Series User Guide P1028026-002 Rev B (Aug 2012), reseller mirror | https://www.bsr.at/wp-content/uploads/Zebra_QLn_series_2016_EN.pdf | `kaynak/qln-ug-2016-bsr.pdf` | 0.85 |
| R6 | Link-OS v6.7 release notes (QLn section copied from V68) | https://www.zebra.com/content/dam/support-dam/en/documentation/unrestricted/release-notes/Link-OS-v6.7ReleaseNotes.pdf | — | 0.9 |
| R7 | Zebra KB "Label Top" (old cpws page) **(generic / desktop)** | http://web.archive.org/web/20210305045527/https://support.zebra.com/cpws/docs/SetUp/Common/LabelTop.htm | — | 0.7 |
| R8 | Zebra KB "Print Mode Details" (old cpws page) **(generic)** | https://web.archive.org/web/20211130175355id_/https://support.zebra.com/cpws/docs/SetUp/Common/Print_Mode.htm | — | 0.7 |
| R9 | Zebra Setup Utilities how-to (Zebra KB text on a reseller site) **(desktop / tabletop)** | https://www.nbautomation.com/wp-content/uploads/2018/07/Zebra-Setup-Utilities.pdf | — | 0.6 |
| C1 | Zebra forum 31119, **QLn320 V68.19.7Z**, gap media + ^MNW + ^POI; Zebra-staff reply | http://web.archive.org/web/20240526004614/https://developer.zebra.com/thread/31119 | — | 0.7 |
| C2 | Zebra forum 31537, **QLn320** mark stock, uncalibrated; Zebra-staff reply | http://web.archive.org/web/20240526020246/https://developer.zebra.com/thread/31537 | — | 0.65 |
| C3 | Zebra forum 36215, ^PO persists between jobs (user self-answer) | http://web.archive.org/web/20240526005914/https://developer.zebra.com/thread/36215 | — | 0.6 |
| C4 | Zebra forum 36663, **ZQ320** `zpl.print_orientation` (nor/inv) in allcv **(other family)** | http://web.archive.org/web/20240526050137/https://developer.zebra.com/thread/36663 | — | 0.5 |
| C5 | Zebra forum 33200, GK420D: staff says the top of a label leads out **(desktop; conflicts with R1)** | http://web.archive.org/web/20240525191526/https://developer.zebra.com/thread/33200 | — | 0.4 |
| C6 | labelburg PR 232: "bottom of a ZPL label leaves the printer first" on a GK420t **(desktop)** | https://github.com/DL6ER/labelburg/pull/232 | — | 0.5 |
| R10 | Legacy mobile CPCL manual PROMAN-CPCL Rev Y (Apr 2011), `media.type` SGD pg. 14-48 **(pre-Link-OS mobile families)** | (downloaded by another lane) | `kaynak/cpcl-pm-en.pdf` | 0.6 |

Not used as evidence: Labelary (emulator; its docs say nothing on ^PO vs ^LL), third-party troubleshooting blogs.

## Q1 — `^POI` and label length

### Documented

- **QLn print direction** [Z, 0.85]. R1, V68.18.0Z "ZPL Notes for QLn", p.30:
  - "ZPL labels print bottom first by default, as they do on legacy mobile printers and tabletop printers."
  - "Mobile batch files: ZPL commands are now supported in the config.sys and autoexec.bat files. For example the ^POI command can be added to the config.sys file to cause labels to print top first."
  - The same text is repeated in R6 (QLn section).
  - R9 (desktop): "The labels normally print bottom first but can be inverted to be top first."
  - C6 (GK420t, desktop) agrees.
  - C5 (Zebra staff, GK420D desktop) says the opposite ("The leading edge of the label coming out of the printer is the top of the label"). That is a desktop statement; R1 is QLn-specific and wins.
- **Inversion is about the whole label frame** [Z, 0.85].
  - R2 ^PO: "The ^PO command inverts the label format 180 degrees … If the original label contains commands such as ^LL, ^LS, ^LT and ^PF, the inverted label output is affected differently."
  - R2 ^PO: "The ^POI command inverts the x,y coordinates. All image placement is relative to these inverted coordinates. Therefore, a different ^LH (Label Home) can be used to move the print back onto the label."
  - R3 p.328, rendered example: `^POI ^LH330,10 ^FO50,50 …` prints its two text lines upside down at the bottom-right corner of the label. Fields near the format's top therefore land at the page's far (bottom) end.
  - R2 gives no further detail on how ^LL/^LS/^LT/^PF interact.
- **Frame length on gap/mark media is the calibrated length** [Z, 0.85; established in 05].
  - R6 (^LL ,x note): "Previously, the label length that is defined by using ^LL only applied when using continuous media; gap or mark media used the label length measured during calibration."
  - R1 p.31: "The zpl.label_length SGD parameter is updated to the length of the media being used if the ~JC command is executed."
- **Content beyond the bitmap is cut off** [Z, 0.7].
  - R2 ^LL: "If the entered value for y exceeds the acceptable limits, the bottom of the label is cut off. The label also shifts down from top to bottom."
  - R7: "…print too close to the bottom and the image begins to truncate or be cut off. This is because you may have exceeded the bit map length".
- **Mid-print truncation at a sensed gap** [Z for CPCL, 0.5 that it applies to ZPL jobs].
  - R4 LABEL, p.218: "When in LABEL mode, if the printer encounters a mark or gap while printing, the printer will truncate the label at the point the mark is found (taking into account any TOF or skip adjustments). After each label is printed, the media will end in a synchronized position."
  - Its linked SGD is `media.type` = "label", which the app sends for gap and mark profiles.
  - R10 (legacy mobile), `media.type`: "By default, the printer will check for correct media alignment if it encounters the eye-sense mark … during a print cycle (LABEL mode)."
  - Neither source says whether ZPL formats follow it.
- **`^PO` persists** [Z, 0.9]. R2: "Once the ^PO command is sent, the setting is retained until another ^PO command is received, or the printer is turned off." C3 confirms this in practice. The app sends `^PON` or `^POI` explicitly in every format, so this is not an issue.
- **Firmware fix touching ^POI + graphics** [Z, 0.9 that it exists; relevance 0.3]. R1 V68.20.01Z (Oct 2016), p.9: "Memory management during printing has been optimized for cases where a .TTF font, graphics, and inverted orientation printing are being used." Printers on firmware older than V68.20.01Z may misbehave with `^POI` + large `^GFA`. The firmware of printers A and B is unknown.
- **Community, QLn320 V68.19.7Z (C1)** [C, 0.65]: gap stock, `^XA^MNW ^LH20,20^POI …^XZ` → "The printer prints one required label and two blank labels".
  - Zebra-staff reply: "The ^MNW command only tells the printer that it should expect labels, not how long they are. The printer will still have a default label length it will be looking for. … ~JC … It will waste 2 labels in order to get the detection complete".

### Not found

- A statement of which part of an over-long format prints under `^POI`, or whether inversion uses `^LL` or the calibrated length when they differ.
- I looked in: R2 (^PO, ^LL, ^LT, ^LS, ^PF pages), R3, R1 (all 34 pp.), R6, R4, R5, forum threads C1–C5, plus web searches.

### Inference

- [I, 0.75] For a page of length L, the firmware rasterises format rows 0…L−1 (top of format). Rows ≥ L are clipped.
  - `^PON`: page row L−1 is printed first (bottom first).
  - `^POI`: format row 0 sits at page row L−1 and is printed first (top first).
- [I, 0.7] With a truncation after N printed rows of a page L:
  - `^PON` keeps format rows L−1…L−N.
  - `^POI` keeps rows 0…N−1.
  - Hence the table in the bottom line.
- [I, 0.6] The lead's QR argument still fixes **which** rows printed: QR rows 0–2. Rows 4–6 are excluded in any orientation, because the row-6 timing cells in columns 8 and 12 are both black.
  - The column-8 format bits seen on the photo's right only mean "rotated 180° relative to the photo frame".
  - Whether that is `^PON` or `^POI` depends on whether the photo shows the strip leading-end up or down.
- [I, 0.3] **Hypothesis for (B):**
  - If the gap sensor reads "gap" at job start (threshold vs this translucent stock), the truncation point is wherever the gap sensor sits. The page then ends when that point reaches the burn line. Page length ≈ gap-sensor-to-burn-line distance, independent of `zpl.label_length`.
  - R5 documents only the **bar** sensor offset: "Black Bar Sensor to Printhead Burn Line Distance … 0.625 in. (15,87 mm) +/-0.025 in." (QLn420, p.65) = 127 dots.
  - Gap-sensor position: not found.
- [I, 0.3] Coincidences worth one getvar:
  - The 406-dot strip pitch equals the documented **minimum of ^ML** (R2 ^ML: "Values: the dpi of the printer multiplied by two").
  - 203 dots equals the minimum of `ezpl.label_length_max` (R2: "1.0 to 39.0").
  - Read `ezpl.label_length_max` on printer B.

## Q2 — gap/mark mode on V68

- **`^LL` has no effect on gap/mark; `zpl.label_length` is the media length** [Z, 0.85]. Established in 05; quotes as in Q1.
- **No run-time re-learning documented for the QLn** [Z, 0.75].
  - R2 matrix: `media.dynamic_length_calibration` has no mark in the QLn220/320/420 column. Its page says the default is "on" for Desktop printers, "off" for Industrial printers.
  - R1 p.31: "The QLn does not automatically perform ZPL calibration at startup to avoid wasting media."
  - C1 staff: the printer "will still have a default label length it will be looking for".
- **Early gap → truncation**: documented for CPCL LABEL mode only (Q1) [Z for CPCL; ZPL unverified, 0.5].
  - R4 SETFF, p.232: "The printable area of a label (when using LABEL mode) is defined as the current starting position of the label to the trailing edge of the mark or gap (as detected by crossing the current threshold plus four dots), plus the amount specified by feed skip."
- **Format longer than the label** [Z, 0.7].
  - R5 troubleshooting p.58, "Skips labels": "Check media for top of form sense mark or label gap. Check that the maximum print field has not been exceeded on label. Ensure bar or gap sensor is not blocked or malfunctioning".
  - 05 S8 (ZQ320 Plus, Zebra staff): "…fits within the size of the label installed in the printer. Otherwise, you will still see multiple labels" [C].
  - The firmware may clip or may skip; which one happens on a QLn is not documented.
- **Search distance when no gap is found** [Z, 0.8].
  - R4 SETFF/FORM, p.232: FeedLength "default value is 2030 dots, or 10 inches … this value determines how far the printer will feed in search of a mark or gap. If such a mark is found during that time, the feed operation stops. If no such mark is found, the feed operation ends without error. This also applies if the feed key is pressed".
  - R1 V68.20.01Z p.9: "The label feed length after a calibration will now be updated to use the newly calibrated length."
  - [I, 0.4] On firmware ≥ V68.20.01Z, one FEED press on stock with undetectable gaps likely moves one calibrated length. This fits the "operator pressed FEED three times" reading of photo 1.
- **Tear-off feed and backfeed** [Z generic, 0.7; QLn numbers Z, 0.85].
  - R2 ^MM: "Tear-off — after printing, the label advances so the web is over the tear bar."
  - R9: "Tear Off: The label stops with the top of form at the tear bar."
  - R5 p.64, QLn420 "Printhead Burn Line to Tear Edge Distance 0.16 in. (4,06 mm)" ≈ 32 dots.
  - R1 V68.19.13Z p.11: "Label Bar and/or Gap detection during backfeed events has been enhanced to ensure complete label printing", which confirms the QLn backfeeds.
  - R2 ~JS (generic, QLn support not stated): "N —normal — 90 percent backfeed after label is printed"; "Rewind Mode does not backfeed at all."
  - [I, 0.7] Tear-off adds ≈32 dots (+ `ezpl.tear_off`) forward after a label and the same back before the next one. It cannot by itself explain a 406-dot pitch.

## Q3 — per-job commands

| Sent per job | Paper motion | Recalibration | Top-of-form effect | Saved to flash | Basis |
|---|---|---|---|---|---|
| `setvar media.type` | none documented | no | selects LABEL (truncate/sync at gap) vs JOURNAL (print through) | ambiguous (see below) | R4 p.217–218 [Z] |
| `setvar media.sense_mode` | none documented | no (QLn never auto-calibrates) | selects gap vs bar sensor | ambiguous | R4 p.212, p.216 [Z] |
| `setvar zpl.label_length` | none documented | no, but it **replaces** the ~JC result | changes expected pitch; Zebra staff (desktop): "the printer will behave unexpectedly by feeding a number of labels unnecessarily" | RAM until `^JUS` (R2 ^LL: "not persistent across a power cycle unless a ^JUS is received"); R1 suggests putting it "presumably in a startup batch file" | R1 p.31, R2 [Z]; 05 [C] |
| `^PW ^LH ^LS ^PO` | none | no | none | RAM until power-off; `^JUS` saves | R2 [Z, 0.85] |
| `^LL` | none | no | none on gap/mark (V68) | RAM | R2, R6 [Z] |
| `^LT` | "possible to request a negative value large enough to cause the media to backup into the printer"; "does not change the media rest position" | no | none | RAM | R2 [Z] |
| `~SD`, `^MD` | none | no | none | acts on receipt ("Control commands … acted upon when received"); RAM until `^JUS` | R2 [Z] |
| `^MNY/^MNM/^MNN` | none documented | not on QLn (R1) | shared with `media.sense_mode` ("equivalent to ^MNW / ^MNM") | RAM until `zpl.save`/`^JUS` | R4 p.212, p.216 [Z]; motion not found |
| `~TA` | changes the rest position after the next label | no | none | RAM until `^JUS`; V68.18.1Z fixed "ZPL printer does not use stored tear-off setting after power up" (R1 p.28) | R2, R1 [Z] |
| `^XA^JUS^XZ` | none | no | none | **yes** (R2 ^JU "S = save current settings"); V68.18.1Z fixed "ZPL printer delays 2-3 seconds when format contains a ^JUS" | [Z] |

Persistence of setvars [Z, 0.6]. The documents conflict in effect:
- R4 GAP-SENSE/BAR-SENSE (p.212, p.216): "Once set … it is persistent for all subsequent labels until power off. The setting (as well as the threshold) can be made permanent using the zpl.save SGD."
- R4 SETVAR (p.284): "When SETVAR is used to set a setting which is persistent between power cycles, SETVAR will set the setting in such a way that it is saved."
- Whether `media.sense_mode` / `media.type` count as "persistent between power cycles" is not stated. Only a power-cycle test settles whether each per-job setvar writes flash.
- Flash endurance: not found (as in 05).

## Q4 — `~JC` on the QLn

- **What it does** [Z, 0.9]. R2 ~JC: "force a label length measurement and adjust the media and ribbon sensor values … In Continuous Mode, only the media and ribbon sensors are calibrated."
  - R2 `zpl.calibrate`: "measures the media label length … It then sets the "zpl.label_length" parameter to the detected media label length."
  - R1 p.31 as in Q1.
- **Media used** [C, 0.7].
  - C1 (QLn320, Zebra staff): "It will waste 2 labels in order to get the detection complete".
  - R4 AUTOCAL (threshold calibration, p.209): "The command uses two labels worth of media".
  - Zebra QLn KB (05 S1): "feed a few labels out to calibrate and then you will need to turn the printer off and then back on".
- **Which sensor values are stored**: not documented for ~JC.
  - R4 p.249: "The DAC value is set during the printer's manufacturing process and will not change over the life of the printer. … the threshold for the gap and bar sensor can be specified as an optional second parameter of the GAP-SENSE and BAR-SENSE commands."
  - R4 p.209: "By default, the printer is preset to calibration thresholds of 70 for mark\bar media and 50 for gap media."
  - [I, 0.6] Printer A's `Gap [… Thr:50 …]` and `Back Bar [… Thr:70 …]` are exactly these factory defaults. Either AUTOCAL never ran on printer A, or ~JC does not change these thresholds.
  - Polarity, R4 p.249: "For the gap sensor, if the value is less than the threshold, the sensor is currently detecting a gap … For the bar sensor, if the value is more than the threshold, we are detecting a bar."
- **Label vs pitch** (label only, or label + gap): not found.
- **No usable gap** [Z, 0.8].
  - R5 LCD, p.78: "Set the maximum label length to a value that is at least 1.0 in. (25,4 mm) greater than the actual label length plus the interlabel gap. If you set the value to one that is smaller than the label length, the printer assumes that continuous media is loaded, and the printer cannot calibrate."
  - R2 ^ML: "For calibration to work properly, you must set the maximum label length equal to or greater than your actual label length." Minimum "the dpi of the printer multiplied by two" (406 dots).
  - R2 `ezpl.label_length_max`: "1.0 to 39.0 … Default "39"" (the QLn LCD shows 39, R5 p.78).
  - **What length is stored when no gap is found: NOT FOUND.** No documented ~1-inch default or minimum. I looked in: R1, R2 (~JC, ^ML, ^MF, zpl.calibrate, ezpl.manual_calibration, ezpl.label_length_max), R4, R5, R6, C1, C2, plus web search.
- **Blocking / result reporting** [Z, 0.7].
  - `do "zpl.calibrate"` and `do "ezpl.manual_calibration"` document "Values NA" and no response.
  - ~JC is an immediate control command with no response.
  - **CPCL `! U1 AUTOCAL` does report** (R4 p.209): "a text message is returned via the same port the command was issued to … `Bar sense set to xx` … The word "Bar" will be replaced with "Gap" if the printer is currently selected sensor is the gap sensor … This value is saved as a permanent setting automatically". On failure: "`Bar not detectable: xx` / `Current value unchanged.` … In this case, no values are changed or saved." Side effect: it "performs a SETLP 7 0 40, and also performs a SETLF 0" (line-print only).
- **What a host can read afterwards** [Z, 0.8 unless marked].
  - `zpl.label_length` (getvar).
  - `device.host_status` / `~HS`: string 1 `dddd` = "label length (value in number of dots)", `b` paper out, `c` pause; string 2 `r` = print mode (0 Rewind, 1 Peel-Off, 2 Tear-Off, 3 Cutter, 4 Applicator). "The printer will not send a response … MEDIA OUT … HEAD OPEN".
  - `zpl.system_status` (= ~HQES): media out, head open, warning "Need to Calibrate Media". Listed for QLn; whether the QLn ever sets that warning is not documented (0.4).
  - `ezpl.media_type` ("continuous" / "gap/notch" / "mark"), `media.sense_mode` ("bar" / "gap"), `media.type` ("label" / "journal").
  - `sensor.gap.thold` / `sensor.gap.cur` / `sensor.back_bar.*` are marked for QLn in the R2 mobile matrix, but R4 p.249 says "There are no public SGD equivalents for these values". **Disagreement**; a getvar settles it.
  - `media.status`: not found in R2 or R4.

## Q5 — `^MM` modes on the QLn

- **Supported per the QLn guide** [Z, 0.85]. R5 p.27: "You can operate QLn Series printers in one of two different modes: Tear-Off or Peel-Off."
  - The QLn420 peeler has a label-presence sensor. R5 p.64: speed "2 in./second … with peeler".
- **Mode semantics (generic)** [Z, 0.8]. R2 ^MM:
  - "Peel-off — after printing, the label moves forward and activates a Label Available Sensor. Printing stops until the label is manually removed from the printer."
  - "Rewind — … The next label is positioned under the printhead (no backfeed motion)."
  - "Cutter — after printing, the media feeds forward and is automatically cut into predetermined lengths."
  - "Refer to the User Guide for your printer to determine which print modes are supported" and "Be sure to select the appropriate value for the print mode being used to avoid unexpected results."
- **Modes without the hardware** [Z, 0.85]. R1 V68.20.01Z p.9: "APPLICATOR mode will be offered and selectable, and the printer will use APPLICATOR paper movement behavior while in the mode; however since the printer does not have an applicator option, the printer will not wait for applicator signals."
  - **Cutter mode on a cutter-less QLn: NOT FOUND.**
  - [I, 0.4] By analogy, it uses cutter paper movement without cutting.
- **Default print mode on a QLn** [Z sample values, 0.5]:
  - The R5 LCD appendix p.78 shows "PRINT MODE: REWIND" and "MEDIA TYPE: MARK".
  - The R4 two-key mapping (simulated QLn320 V68.19.7Z report, p.248) shows "Rewind...........Print Mode ezpl.print_mode", "Mark.............Media Type", "2030...........Label Length". R4 also says "This simulated report artificially shows all fields".
  - [I, 0.5] The factory ZPL print mode is likely Rewind: the label stops at the burn line and is not presented to the tear bar.
- **SGDs** [Z, 0.85]:
  - `media.printmode` "is equivalent to ^MM", values "T" "P" "R" "A" "C" "D" …; the getvar returns words ("tear off", "peel off", "rewind", "applicator", "cutter"). Listed for QLn.
  - `ezpl.print_mode` is not in the current guide. R4 p.248 names it as the SGD behind the report's "Print Mode" line. Its value set is not documented.
  - `device.cutter_installed` (getvar "Yes"/"No") is listed for QLn.
- **Feed distances** [Z / I]:
  - Tear-off: 0.16 in (≈32 dots) burn line → tear edge, plus `ezpl.tear_off`; backfeed before the next label (Q2).
  - Rewind: no forward present, no backfeed.
  - Peel: to the peel bar, then wait (distance not found).
  - Cutter / applicator on a QLn: not found.
- **Locking the mode** [Z, 0.8]. R1 V68.18.0Z p.31: `device.command_override.add` "^MN" / "^MM" makes the printer ignore those commands in formats. These "are permanent settings". `device.command_override.list` reads them back.

## Q6 — robust command sequence

Every line ends with CR LF. D = documented (source), I = inferred.

### Switch to gap stock

```text
# 0. Preconditions (I): roll loaded, cover closed, printer idle. Read state first (D: R2).
! U1 getvar "appl.name"                 # firmware build, e.g. V68.20.10Z
! U1 getvar "device.host_status"        # head-up flag, paper-out flag, print mode r
! U1 getvar "device.command_override.list"   # D: R1 p.31; must not list ^MN unless intended
# 1. Sensor and mode (D: Zebra QLn KB S1 in 05; R4 p.216-218)
! U1 setvar "media.type" "label"
! U1 setvar "media.sense_mode" "gap"
! U1 getvar "media.sense_mode"          # expect "gap"
! U1 getvar "ezpl.media_type"           # expect "gap/notch"
# 2. Search window (D: R5 p.78, R2 ^ML; value I: label + gap + >=1 in)
! U1 setvar "ezpl.label_length_max" "8.0"
! U1 getvar "ezpl.label_length_max"
# 3. Gap threshold for this stock (D: R4 AUTOCAL p.209; uses about two labels; replies on the same port)
! U1 AUTOCAL
#    read reply: "Gap sense set to xx"  -> continue
#                "Gap not detectable: xx / Current value unchanged." -> STOP: this printer cannot see this stock's gaps (I)
# 4. Length measurement (D: R2 ~JC, R1 p.31; about 2 labels per C1)
~JC
#    wait until motion ends (I: no completion signal is documented; poll the next getvar after a few seconds)
# 5. Judge the result (D: getvars; plausibility rule I)
! U1 getvar "zpl.label_length"          # expect about one label pitch (~1200-1240 for 6-in stock), NOT ~200
! U1 getvar "device.host_status"        # string 1 dddd = same length; b = 0 (no paper out)
! U1 getvar "zpl.system_status"         # error flag 0
# 6. Save only after a plausible length (D: R2 ^JU; ^JU app note quoted in 05: "only send a ^JU command once in a file")
^XA^JUS^XZ
# 7. Zebra's QLn KB asks for a power cycle, then FEED once = exactly one label, gap at the tear bar (D: S1 in 05)
```

To go back to black-mark stock, use the same steps with `"media.sense_mode" "bar"`. Expect `ezpl.media_type` = "mark" and the AUTOCAL reply "Bar sense set to xx". Optional (D: R1): lock the choice with `! U1 setvar "device.command_override.add" "^MN"` so that no format can flip the sensor. Clear it with `device.command_override.clear` before the next stock change.

### Minimal per-job format for gap stock

```text
^XA
^POI                      # or ^PON; always explicit, ^PO persists (D: R2, C3)
^PW812                    # optional, persists (D: R2)
^LH0,0
^CI28                     # only if UTF-8 text (D: 07)
^FO…^GFA…^FS …            # every field inside rows 0 … (zpl.label_length − margin) (I; R2 ^LL "bottom of the label is cut off")
^PQ1
^XZ
```

Leave out of every job:
- `setvar media.*`, because it is redundant and may write flash (D/I, Q3).
- `setvar zpl.label_length`, because it overwrites the ~JC length (D: R1).
- `^MN*` and `^MM`, which belong to the profile, not the job (I; D: R1 override).
- `~JC` and `^JUS` (D: R2, 05).
- `~SD`/`^MD`, `~TA`, `^LT`, `^LS`. Set these once per printer and save them. R7 says to "set the Top Position for the printer and save the value then avoid sending the ^LT".
- `^LL`, which has no effect on gap/mark on V68 (D: R6). If kept, set it to the measured length.

## Disagreements / gaps

- **Print direction**: R1/R9/C6 (bottom first under `^PON`) vs C5 (Zebra staff, GK420D: top leads). R1 is the QLn-specific source.
- **Lead's `^PON` exclusion** relies on top-first printing under `^PON`. That conflicts with R1 for the QLn (see the bottom line).
- **Sensor SGDs**: the R2 matrix lists `sensor.gap.*` for QLn; R4 p.249 says no public SGD equivalents.
- **SETVAR persistence**: R4 SETVAR (saves persistent settings) vs R4 GAP-SENSE/LABEL (persistent until power-off, `zpl.save` to keep).
- **`ezpl.media_type` default** "gap/notch" (R2, generic) vs QLn MARK (R5, 05).
- **Not found**:
  - ZPL-specific truncation at an early gap on the QLn;
  - the length stored when ~JC finds no gap;
  - label vs pitch in `zpl.label_length`;
  - gap-sensor position on the QLn420;
  - cutter mode behaviour on a cutter-less QLn;
  - `media.status`;
  - `ezpl.print_mode` values;
  - whether ~JC changes the CPCL thresholds.
- No prompt-injection content seen in any fetched page.

## Only a hardware test can settle

1. **Direction of photo-6 strips.** Find the end that left printer B first. Point it down: does the QR read upright (→ `^PON`) or upside down (→ `^POI`)? Also check which side of each band the ≈148-dot blank lies on.
2. **Ruler test (decisive for A vs B).**
   - Send a 1218-row format with a horizontal line and its y value printed every 50 dots, under `^PON` and then `^POI`, on the white stock in gap mode, keeping the app's per-job setvar.
   - The numbers that print show the page length and print order:
     - (A) `^PON`: 0–200, highest number first.
     - (B) `^PON`: ≈1000–1200 printed.
     - `^POI`: 0–200, lowest number first.
   - Repeat with `media.type journal` + `^MNN`: if all 1218 rows print, sensing is the cause.
3. **Getvars on printer B before touching it:**
   - `appl.name`, `zpl.label_length`, `ezpl.label_length_max` (1.0/2.0?), `media.type`, `media.sense_mode`, `ezpl.media_type`;
   - `media.printmode`, `ezpl.print_mode`, `ezpl.tear_off`, `device.host_status`, `zpl.system_status`;
   - `device.cutter_installed`, `device.command_override.list`, `sensor.gap.thold`, `sensor.gap.cur`, `zpl.print_orientation`.
4. **`! U1 AUTOCAL`** on the white stock in gap mode. Record the reply text and the new Thr on the two-key report.
5. **`~JC` then `getvar zpl.label_length`.** Compare with the measured label length and pitch (mm × 8).
6. **Gap-sensor position.** Measure the distance from the gap sensor window to the burn line with the cover open (≈26–27 mm would support hypothesis B).
7. **Persistence.** `setvar media.sense_mode` → power cycle without `^JUS` → getvar.
8. **Cutter mode.** `^XA^MMC^XZ`: does the LCD show CUTTER? Measure the feed after a label and read `~HS` field `r`.
9. **FEED key on undetectable gaps.** Measure the feed distance (2030 dots vs the calibrated length).

## Recommendation

- Settle the photo-6 direction (test 1) and run the ruler test (test 2) before acting on the `^POI` theory. The QR content alone cannot tell `^PON` from `^POI` on a QLn, and only (B) has a documented mechanism (CPCL LABEL-mode truncation; ZPL applicability unverified).
- Whatever the outcome, move media setup out of the print path. Use AUTOCAL + ~JC + read-back + `^JUS` per stock change, with the reply and `zpl.label_length` checked. Send jobs as bare formats without setvars or `^MN`.

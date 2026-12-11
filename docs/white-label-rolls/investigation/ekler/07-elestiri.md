# 07 — Critique of the draft `00-rapor.md` (devil's advocate, 2026-12-10)

Target: `../00-rapor.md` (TASLAK). Line numbers `L<n>` refer to that file as read on 2026-12-10.
Inputs read: all five lane reports, `kanit/00-kanit-ozeti.md`, photos 1, 2, 4, 6 and crops `f1-alt`, `f1-ust`, app source on `feat/mobile-single-add-package` @ `4fc60ef` (read only), README 104–226, and three PDFs via `pdftotext` (`qln-ug-2016-bsr.pdf`, `v68-20-10z-release-notes.pdf`, the latter font-shifted and decoded by +29 per character).
No web access. Nothing was changed outside this file.

Severity: **BLOCKER** = the draft would mislead the field or the developer as written. **MAJOR** = a conclusion, ranking or confidence must change. **MINOR** = wording, completeness.
Each finding carries my own confidence (0–1) that the criticism is correct.

## 0. What the draft gets right

- B4 (the strips are the `0000` test QR, 15/15 cells, p ≈ 6·10⁻⁵ for a random ID) is the strongest result in the folder.
- B6 (effective page ≈ 212 rows) is **more robust than the draft says**. The observed print order inside each strip is descending (row 211 → 148). Truncating a 1218-row page after N rows gives rows 1217…1218−N (bottom-first) or ascending 0…N−1 (top-first). Neither matches. So B6 holds under either `^PO` mapping, given the direction-of-travel reading in ek 01 §1.3. The `^PON` claim (B5) is not needed for B6.
- The §6 arithmetic is correct, and it does not depend on the 1218-dot label assumption once it is expressed relative to the gap (see 1a).
- The draft says up front that nothing was tried on a printer, keeps AUTOCAL's CPCL-vs-ZPL caveat, and asks that 4.3.3 ship with 4.3.1 and 4.3.2.
- "Black-mark stock is the lowest-risk direction" is directionally right. Section 4.4 below covers why it is not a clean rollback.

## 1. Findings, ranked

### BLOCKERS

**X1. The field tests in 4.1 can pass a printer that does not track gaps at all.** (Q2a, 2d) Confidence 0.8.
- Target: L85 (step 2 pass criterion), L86–87 (steps 3–4), L94–95 (steps 5.6–6).
- Evidence:
  - The app writes `zpl.label_length` = 1218 on Apply and before every print (`PrinterSettings.kt:85,100`). The real pitch is ≈1245 dots for a 4×6 in label with a 3.3–3.6 mm gap, or ≈1226 for a 100×150 mm label (ek 01 §3.4 allows both: label ≈1220, −50/+90).
  - With gaps undetected and FEED moving the stored length, each press falls 27 dots (3.4 mm) short of the pitch on 4×6, or 8 dots (1 mm) on 100×150. Each press visibly ejects "one label". Over 5 presses the creep is 17 mm or 5 mm. The draft's criterion ("perforasyon … hep aynı yerde") has no reference mark, so a worker will call both cases "one label per press".
  - Step 3 (3 prints) shows no blank labels in the same state. Step 4 then declares "o yazıcıda sorun yok".
  - FEED length when no gap is seen is not documented for ZPL on V68. It can be the stored length, the CPCL SETFF 2030 dots (ek 02 Q4), or the last calibrated length (V68.20.01Z note). Only the first case is deceptive, but it is the one the app forces.
- Change:
  - Replace step 2 with a **deliberate-offset test**. Open the cover, pull about 3 cm of stock past the tear bar, close (note what the head-close FEED action does), then press FEED twice.
    - Pass = the perforation returns to the tear bar.
    - Fail = it stays about 3 cm off.
    - Basis: QLn UG p.31, "Label media will be advanced to the next gap or bar sense marker".
  - Replace step 3 with a **10-label creep test**. Print 10 consecutive labels, then measure with a ruler the distance from the perforation to the first printed line on labels 1 and 10. More than 5 mm of difference = no gap sync.
  - Do this check first on already-printed batches from the white rolls; it may cost nothing.

**X2. Step 5.6's pass value is pre-loaded by step 5.1, and step 6 attributes the app's own calibration failure to H1.** (Q2b, 2d) Confidence 0.8.
- Target: L89–95.
- Evidence:
  - Step 5.1 "Aplicar a Zebra" writes 1218 and saves it with `^JUS` (`PrinterConnectionSession.kt:45-55`).
  - Step 5.3 "Calibrar" is `setvar` ×2 + `~JC` + `^XA^JUS^XZ` in one write, with no read (`PrinterSettings.kt:97`, `BluetoothPrinterManager.kt:124-131`). If `~JC` does nothing or fails, or `^JUS` runs before it finishes, flash still holds Apply's 1218. The report then shows 1218, which is inside "≈1218–1250 olmalı", so the step passes.
  - Calibrar uses the **cached** socket (`BluetoothPrinterManager.kt:134-138` → `PrinterConnectionSession.kt:26-28,71-78`). Step 5.2 power-cycled the printer, so that socket is dead. `isConnected` is `output != null && socket.isConnected` (`BluetoothPrinterManager.kt:165-166`), and Android can keep reporting a dead RFCOMM socket as connected until an I/O call fails. The result is either an error message (the worker is stuck) or a write lost into the dead socket. Confidence 0.5 on which one happens.
  - Step 6 ("212 gibi → H1") reads any failure of the app's Calibrar as a sensor failure. But Calibrar's single-write sequence **is** H2's main suspect (L58).
- Change:
  - Before 5.3: "press **Desconectar → Conectar** after every printer power cycle".
  - In 5.6, read **exactly 1218** as "calibration did not store a measurement". A measured value is expected near the pitch (C1 hint: 1230 for a 1200-dot label, ek 02 Q4, confidence 0.35).
  - Drop the H1/H2 labels from step 6. Route "still fails" to the direct sensor checks (LCD SENSOR PROFILE, AUTOCAL), not to a verdict.

**X3. Developer item 4.3.3 (drop the per-print `zpl.label_length`) contradicts a QLn-specific Zebra note and hands page length back to `~JC`, the path that produced 212.** (Q3) Confidence 0.75.
- Target: L60 (H2 "Kalibrasyonla ölçülen boyu her baskıda ezer"), L125.
- Evidence: V68 release notes p.31, the same paragraph the draft cites in §5 L146. Decoded from the font-shifted PDF text; I restored the word spacing:
  > "Avoiding ZPL calibration at startup — The QLn does not automatically perform ZPL calibration at startup to avoid wasting media. In addition the SGD command zpl.label_length can be used to avoid executing the ~JC command for similar reasons, though ~JC is supported … This parameter allows the user to specify the length of the media being used in dot rows, presumably in a startup batch file."
  - Zebra documents `setvar zpl.label_length` as the QLn's alternative to `~JC`. The 4.21 approach is therefore documented practice, not an override bug. It is at worst redundant once Apply has saved it.
  - The only open question is the **value**: label vs pitch, and 4×6 vs 100×150.
  - There is no evidence that the per-print write breaks anything:
    - Photo 6 shows a 212-row page.
    - If that print came from ≥4.21, the setvar was sent **and** read back as 1218 just before (see M4). The setvar would then be irrelevant to the 212, not its cause.
- Change:
  - Keep the length write. Make it the measured pitch (ruler or a gated calibration read-back).
  - Drop only the per-print `media.*` setvars and `^MN` (the phone-vs-phone flipping in ek 05 §3.4 is real).
  - Remove "Kalibrasyonla ölçülen boyu her baskıda ezer" from H2's support list.

### MAJORS

**M1. H1 "(en olası)" is the lead's preliminary hypothesis surviving by inertia; none of its supporting bullets holds as written.** (Q1b) Confidence 0.8.
- Target: L10, L41–53.
- Evidence, bullet by bullet:
  - L45 "Kalibrasyon … 212 kaydetti" **counts against** "gap invisible". Per ek 02 Q4 and UG p.78, an invisible gap makes `~JC` treat the stock as continuous and fail ("the printer cannot calibrate"). It does not store a short length. A 212 fits false gaps, the wrong mode during `~JC`, a stale value, or something unknown. "Sensor sees nothing" is the one reading it does not fit.
  - L46 / B3, default thresholds 50/70: every Zebra sample report in ek 02 §1.3 shows 50/70, including working printers ("Calibration in Mark mode does not visibly move them"). These are also the **CPCL** two-key thresholds. The ZPL configuration label (LCD TOOLS → PRINT INFORMATION) carries separate "Web Sensor / Media Sensor / Trans Gain / Trans LED" values (C1 paste, ek 02 Q5), and nobody has looked at them. "Bu kâğıda göre hiç ayarlanmamış" is shown only for the CPCL side.
  - L48, receipt paper reads 60–96: ek 02 §1.3 item 4 says readings "cannot be compared across printers" (DAC varies 120–192). Remove it.
  - L44 / B7 rests on CPCL LABEL-mode semantics (M2).
  - Two lanes said the report cannot rank H1. Ek 02 §1.4: "The report neither confirms nor refutes this". Ek 03 §1.4: "plausible but not shown". Ek 02's recommendation: "If gaps prove visible, the evidence points to length and print-mode handling".
- Change:
  - Present H1/H2/H5/H6 (M3) unranked, or rank them equal.
  - Rewrite conclusion 1 as "Tetikleyici kâğıt değişimi; kök neden (sensör / kurulum sırası / seçili sensör-mod / etiket boyu) henüz ayrılmadı".
  - Flip observation: the deliberate-offset FEED test (X1) or the LCD SENSOR PROFILE. If the perforation snaps back, H1 is dead.

**M2. B7 and §6: "the gap passed and the printer did not re-sync, so top-of-form was not being detected" silently imports CPCL LABEL-mode behaviour into ZPL jobs.** (Q1a) Confidence 0.75.
- Target: L25, L44, L64, L157–162.
- Arithmetic, re-expressed relative to the gap's leading edge G so that no 1218 assumption is needed (ek 01 §1.4: strip 2 upper edge is 108 ± 5 before G; pitches 411 ± 6 and 426 ± 7):
  - Job page starts: s1 = G−519 ± 8, s2 = G−108 ± 5, s3 = G+309…318 ± 9.
  - With the gap sensor S dots upstream of the burn line, G reaches the sensor at motion offset 519−S in job 1 and 108−S in job 2.

| Sensor position S (dots) | Gap reaches the sensor during | Would a ZPL engine that ignores gaps while imaging re-sync? |
|---|---|---|
| 0–108 (≤13.5 mm) | job 2, while imaging its 212-row page | no: photo 6 looks identical with a **working** sensor |
| 108–307 | job 1, during the ≈205-dot post-page motion | only if that motion is a gap **search** (not a fixed cutter/present move) |
| 307–519 | job 1, while imaging | no: identical |
| >519 | before job 1 (≈650-dot post-report feed) | n/a |

- The gap-sensor offset is "not found" in all three lanes. The only documented sensor offset is the bar sensor's, 0.625 ± 0.025 in = 122–132 dots (UG p.65), just above the 108 boundary.
- The draft's own §6 L161 cites "Belgelenen davranış (CPCL LABEL modu)". Ek 04 rated its applicability to ZPL at 0.5. Known ZPL behaviour on Zebra desktops is the opposite: an over-long format prints **through** the gap onto the next label, then the printer skips one. That is why UG p.58 lists "maximum print field … exceeded" under "Skips labels". This is my general Zebra knowledge, unverified for V68 (confidence 0.6).
- L162 "İkisi de B6 ve B7'yi değiştirmez" is wrong. If the extra ≈205 dots is a fixed cutter or present move, a gap seen during it means nothing, and B7 says nothing about the sensor.
- B7 says "tam 417". The two pitches are 411 ± 6 and 426 ± 7, a 15 ± 9 difference (1.6σ). That is not significant, but it is exactly the signature a partial reaction to the gap in job 1 would leave. Do not round it away.
- Fourth case the draft does not consider: the transmissive sensor was not the selected sensor at all (M3).
- Change: B7 interpretation confidence → "düşük-orta". Rewrite §6 with the table above, and state that the inference requires (i) CPCL-style reaction to a gap seen mid-page or (ii) a gap-search post-page motion, plus (iii) gap mode with the transmissive sensor selected.

**M3. Two hypotheses are missing; both are cheaper to test than H1/H2.** (Q1, Q6) Confidence 0.7.
- **H5, wrong sensor or mode at print time.**
  - Photo 6's printer state at print time is unknown (B8; printer B's ZPL section was never photographed).
  - Three ways to get there:
    - The phone's "Tipo de papel" = Marca negra (the correct setting for the old stock) sends `media.sense_mode bar` + `^MNM` with every print (`PrinterSettings.kt:80,67`). The bar sensor reads 11 < 70 on this liner, so it never syncs.
    - The QLn420 LCD has a separate SENSORS → SENSOR TYPE (reflective / transmissive, UG p.89). A QLn420 config label in C1 shows "Media Type: Mark" next to "Sensor Select: Reflective". Whether `media.sense_mode` drives it is unproven (ek 03 §1.1, 0.5).
    - Print mode CUTTER (H3).
  - Any of these reproduces B7 with a perfect gap sensor.
- **H6, label shorter than the 1218-row format.**
  - B1 says "boy ≈1218–1220 nokta, Yüksek", but ek 01 gives 1220 −50/+90 and says only 5 in and 6.5 in are disfavoured. 100×150 mm (1199 dots) is within error and is a common size in Mexico (my general knowledge, unverified).
  - A 1218-row raster on a 1199-dot label overflows 19 rows into the gap. UG p.58 #10 then gives "Skips labels: … maximum print field has not been exceeded". This is the classic print + one blank pattern (see M5).
- Change:
  - Add H5 and H6.
  - B1 confidence → "orta (yapı), düşük-orta (mutlak boy)".
  - Field step 0: a ruler (label, gap, 10-pitch length) and LCD SETTINGS → MEDIA TYPE / PRINT MODE, SENSORS → SENSOR TYPE, read before anything is pressed.

**M4. The timeline holds only if photo 6 came from app 4.14–4.20. Under ≥4.21 it falsifies the stored-212 mechanism, and the draft does not say so.** (Q1c) Confidence 0.85.
- Target: L32–37, L35, L151.
- Evidence:
  - From 4.21, "Aplicar e imprimir prueba" prints the test **only after** reading back `zpl.label_length` equal to the form height and sending `^JUS` (`PrinterSettingsPanel.kt:189-206`, `PrinterConnectionSession.kt:45-55`).
  - `0000` is emitted only by that button (`PrinterSettingsPanel.kt:206`; grep finds no other `"0000"`), and only since 4.14 (README:138).
  - So with ≥4.21, the printer answered 1218 moments before printing a 212-row page. Either the page length does not come from `zpl.label_length`, or photo 6 predates 4.21.
  - Git cannot order field events. `be43580` (2026-12-01) carries 4.2 through 4.21 in one commit (README +192 lines). Field phones update from a server on their own schedule (README 4.2–4.11). So L151's "4.21'in boy yazmayı eklediği commit (2026-12-01)" dates a commit, not a field event.
- Related, from 1e: UG p.61 says "Wireless configuration settings may not print correctly when using the Power and Feed key method … the radio takes time to initialize".
  - "Associated: no / IP 0.0.0.0" in both reports is therefore expected for power + FEED reports and is not a conflict with the LCD's 192.168.x.x.
  - If photo 6's report was printed this way, the three strips came right after a reboot, i.e. from flash state plus whatever the phone sent after boot. That sharpens the version question.
- Change:
  - Write the timeline as two explicit branches (≤4.20: stored length; ≥4.21: mechanism unknown, setvar not governing).
  - Make "side-menu screenshot (Version x (code)) of the phone that printed photo 6" field question 1.

**M5. Photo 1: the one within-job observation is ignored, and the draft's argument against H1 uses the weak half of the evidence.** (Q1d) Confidence 0.7.
- Target: L27 (B9), L51, L37.
- Evidence:
  - After the **last** print (#2), ≈0.9 ± 0.08 label pitch of blank stock reaches the tear bar, and the next gap sits 110 ± 100 dots inside it (ek 01 §2). In tear-off mode (printer A's report shows Tear Off) a synced printer stops with the printed label's own trailing gap at the tear bar. So the last job, or something after it, fed about one extra label **and stopped near a gap**.
  - **Third reading**: each job = print + one skipped label (the H6 overflow or a length > label pattern), then stop at a gap. Of the 3 blanks, 1 is job 1's skip and 2 come from FEED, a cover close (printer A has `Media Head Closed: Feed`), or a pre-feed of job 2.
  - This reading needs no operator action after print #2. The "FEED presses only" reading needs one more press after the last print. I rate the third reading at least as likely as either draft reading.
  - A skip that ends at a gap **requires** gap detection. So this reading is stronger evidence that photo 1's printer sees the gaps than L51's argument, and it points at H6 or a length mismatch rather than H1.
  - The alignment that L51 relies on is weak:
    - With no gap sync and 1218-dot moves, 4 pitches give a creep of 4·(1218−P): −108 dots for P = 1245 (4×6), −32 for P = 1226 (100×150).
    - The measured shift between print #1's and print #2's trailing ends is +0.09 pitch ≈ +110 ± 85 dots (ek 01 §2: −0.05 vs +0.04).
    - Sync predicts 0 (1.3σ). No-sync predicts −108 (2.6σ) or −32 (1.7σ).
    - This mildly favours sync, but only if all four advances were 1218-dot moves, which is unknown for the blanks, and ek 01 rates these lengths low-medium.
  - Blank labels carry no information about where each feed stopped. "Tam 3 etiket" describes the stock, not a measurement.
- Change:
  - Replace L51 with the trailing-blank argument.
  - Add the trailing blank to B9 as "son işten sonra ≈1 etiket fazla ilerleme, bir boşlukta durmuş".
  - Field question 2 also asks whether labels come out print/blank alternating. If they do, measure the label (H6) before anything else.

**M6. Steps in 4.1 that cannot be executed as written, or that change the printer silently.** (Q2a, 2b) Confidence 0.8.
- Step 4 "kâğıt tipini 'Usar ajuste' yapıp 3'ü yinele": the spinner alone changes nothing. The profile is saved only by a successful Aplicar (ek 05 §3.2), which also sends `^JUS`. Write "seç + Aplicar a Zebra". Note also that "Usar ajuste" still sends the length setvar, so it does not test the per-print-length half of H2.
- Step 5.1 Aplicar saves the **whole form**: orientation, offsets, darkness, tear position (`PrinterSettings.kt:59-74`, `^JUS`). Add: "Orientación Normal, desplazamientos 0, Intensidad y Posición de corte vacíos, before Aplicar".
- Step 5.3: reconnect after the power cycle (X2).
- Step 5.6: "FEED tuşu basılıyken aç". UG p.59: pressing FEED within 3 s after "Press FEED key to enter DUMP mode" puts the printer into DUMP mode, and every later job prints as hex until power-off. Add "release FEED when printing starts; do not touch FEED until 'Dump mode not entered'".
- Step 2 before a mode check: a printer still in MARK mode with white stock searches for a mark up to LABEL LENGTH MAX (default 39 in ≈ 6 labels) or 2030 dots, possibly with a media-out error. "FEED'e 5 kez bas" can burn 30 labels. Stop at the first abnormal press.
- After calibration, every app print still forces 1218 (`PrinterSettings.kt:100`). So the post-calibration FEED test checks a length that production prints never use. Say so.
- 4.2 / L117 "HEAD CLOSE ACTION → … FEED'e geri alınmalı": restore the value recorded before the change. Printer A shows FEED; others are unknown.
- L80 "≈10 etiket" is about 20–25: report (≈5), 5 FEEDs, 3 prints, calibration (2–5), 5 FEEDs again.

**M7. The procedure starts with the expensive, state-changing steps and omits the cheap discriminating ones.** (Q2c) Confidence 0.75.
Proposed order, cheapest first:

| # | Step | Labels | Separates |
|---|---|---|---|
| 0 | Look at an existing batch of consecutive labels from the white roll: does the print walk relative to the perforation? | 0 | gap sync vs none |
| 1 | Ruler: label length, gap, 10-pitch length; box code of the **old** black-mark roll | 0 | H6; true pitch for everything else |
| 2 | Phone: side-menu version; for this printer: Tipo de papel, Orientación, Alto | 0 | H5, M4 |
| 3 | LCD read-only: SETTINGS → MEDIA TYPE, PRINT MODE, LABEL LENGTH MAX; TOOLS → HEAD CLOSE / POWER UP ACTION; SENSORS → SENSOR TYPE | 0 | H5, H3 |
| 4 | Clean the gap/bar sensor windows. UG p.53: "Ensure the Bar Sensor, Gap Sensor and Label Present Sensor windows are free of dust". Die-cut stock sheds adhesive and dust. | 0 | a dirty-sensor variant of H1 |
| 5 | Two-key report (power + FEED), photograph the ZPL section **before** any change. Printer B's has never been captured. | ≈5 | stored length / mode / print mode |
| 6 | Deliberate-offset FEED test (X1) in the current mode | 2–3 | gap tracking, directly |
| 7 | LCD SENSORS → PRINT INFORMATION → SENSOR PROFILE, photographed. Moved here from 4.2 L117, where it was optional. | few | H1 directly |
| 8 | Only now: setup (5.1–5.6 with the X2 fixes) | 5–10 | — |

- Control roll (L97): if the old black-mark stock is also die-cut, run it in **gap** mode, not Marca negra. Mark mode only proves the bar sensor works. Gap mode on known-good stock separates "this liner" (H1) from "this printer or setup" (H2/H5).

**M8. Developer list 4.3: wrong order for a developer without a printer, one gate that accepts a no-op, and missing items already visible in the code.** (Q3) Confidence 0.75.
- Order:
  - 4.3.5 (a QLn420 and a white roll on the developer's desk) is a **precondition** for 4.3.2 and 4.3.3, not item 5. Otherwise the draft repeats the pattern it criticises in the same line.
  - 4.3.4 (show the active profile in the print dialogs) needs no printer and carries no risk. Ship it with 4.3.1.
  - Then use 4.3.1 to survey the fleet before changing any print path.
- 4.3.2 "seçili boyun ±%5'i içindeyse `^JUS`": ±5% of 1218 accepts the pre-existing 1218 when `~JC` did nothing. Require the read-back to **differ** from the value read before `~JC`, or read `odometer.label_dot_length`, and use a read timeout longer than the current 8 s (`BluetoothPrinterManager.kt:187`).
- Already implemented: L124's "Bitince 'kapat/aç, FEED'e bas' yönergesi" is the current Calibrar success text (`PrinterSettingsPanel.kt:237-238`).
- Missing:
  - Calibrar should open a fresh connection like Apply does (X2).
  - Calibrar should follow the selected media type and refuse "Usar ajuste" / "Continuo". Today it forces gap and moves the spinner (`BluetoothPrinterManager.kt:125`, `PrinterSettingsPanel.kt:235`). Ek 05 §8.3 had this; the draft dropped it.
  - The Calibrar help text "Úsalo al cambiar el tamaño o corregir el avance" (`PrinterSettingsPanel.kt:121-122`) invites use on black-mark rolls (see M9).
  - CORTE MANUAL's `^JUS` persists whatever RAM state the last job left (ek 05 §1 #9).
  - Any app-side AUTOCAL needs an undo (`! U1 GAP-SENSE 50` + `! U1 setvar "zpl.save" ""`, ek 02 §6.5).

**M9. 4.4 "En az riskli çözüm siyah işaretli ruloya dönmek" is not a rollback to the old working state.** (Q4) Confidence 0.8.
- Target: L13, L131, L133.
- Evidence:
  - "Eski kâğıt … kurulumsuz çalışıyordu" was true under an older app with no per-print length or media writes, and with printers in their original flash state.
  - Since then:
    - Printers may hold Gap/Notch, 1218 or 212, possibly CUTTER, all saved by Apply, Calibrar or CORTE MANUAL `^JUS`.
    - App ≥4.21 forces 1218 on black-mark stock too.
    - Profiles live **per phone per printer** (`PrinterSettingsStore` key `<BT>.<field>` on each phone, ek 05 §3.4). One phone still on "Separación" flips the printer back to gap with its next print.
    - Calibrar switches any printer to gap and saves (`BluetoothPrinterManager.kt:125`, `PrinterSettings.kt:97`), even with a black-mark roll loaded, and the app has no mark calibration path.
- Change:
  - Rollback checklist: every phone × printer pair → Marca negra + Aplicar; reconnect after power cycle; one 10-label creep test.
  - Instruct "never press Calibrar etiquetas with black-mark rolls" until the developer fixes M8.
  - Best spec: the **old** supplier's product code, not a new spec built from the Zebra US catalogue (LD-R4AW5B; Mexico availability unverified, ek 03 §1.5).

**M10. 4.4's gap-stock spec accepts the roll that is failing now.** (Q4) Confidence 0.85.
- Target: L134.
- Evidence: the current roll is white, die-cut, has a 3.3–3.6 mm gap and is perforated. It meets "3 mm boşluk (2–4 mm)", and that 2–4 mm figure comes from the QL predecessor, another family (ek 03 §1.3).
- Change:
  - Say plainly that no dimensional spec separates good from bad gap stock here; only a printer-side acceptance test does.
  - Define that test as the deliberate-offset FEED test + a 20-label creep test + AUTOCAL "Gap sense set" or a clean sensor profile. Not the current 4.1, which inherits X1.

**M11. 4.5 stop-gap: as written it drifts, loses the Box ID, or cannot be aligned.** (Q4) Confidence 0.7.
- Target: L138.
- Evidence:
  - The draft computes "≈155,7 mm" from the assumed 1218 + gap. It was not measured. A 2 mm error is 2 cm after 10 labels.
  - The app uses **one** height for both page length and raster:
    - Setting Alto = pitch (1246) puts the carrier Box ID, drawn 10 dots from the raster bottom (`LabelBoxIdOverlay.kt:23-24`, 26 dots tall), at rows ≈1210–1236. That is in the gap, so it is lost or torn.
    - Setting Alto = label (1218) drifts 27 dots per label.
  - FEED in journal mode does not advance one label (UG p.31: "a length determined by the printer's software"), so the worker cannot align with FEED.
  - `Media Head Closed: Feed` moves the paper again after a manual alignment.
  - V68 p.30 recommends `^xa^mnm^xz` before `^mnn` so that paper-out is detected. The app's Continuo sends only `journal` + `^MNN`.
  - "Yazıcı hiçbir sensöre bakmadan" is wrong: paper-out still uses one.
- Change:
  - Measured pitch over 10 labels.
  - HEAD CLOSE ACTION = NO MOTION while on the stop-gap.
  - A manual alignment instruction.
  - Accept the Box ID risk explicitly, or block 4.5 until the app separates page length from raster height.

### MINORS

- **m1.** B8 L26 "Rapor sonu … farklı sayfalanmış, büyük olasılıkla yazıcı B": the same printer paginates differently depending on where the paper sat at boot, so pagination only proves "a different printout". A better, still weak, clue: printer A's stored ESSID is a US ISP's default network and printer B's a Mexican ISP's. Whichever printer could join a network where photo 6 was taken shows an IP. Ask the field. (0.7)
- **m2.** The two reports start about 0.42 label apart relative to the gaps (ek 01 §3.4). Two printers parked in the same synced tear-off position would start at the same offset. At least one was not gap-synced at boot, or the paper was pulled by hand. The draft ignores this. Weak evidence of non-sync. (0.5)
- **m3.** L127 "4.7'den beri … hiçbir değişiklik gerçek cihazda denenmeden sahaya gitti": the README never records a physical test (ek 05 §7.1), but the developer did see a real 212 report. Rephrase as "README'de hiçbir fiziksel test sonucu kayıtlı değil". (0.7)
- **m4.** L112 "Gap not detectable → beyaz kâğıtla gap modu çalışmaz: 4.4 ya da 4.5": one printer's verdict. Clean the window and repeat on a second printer before deciding for the fleet. Give the undo for a successful AUTOCAL. Mention the AUTOCAL side effect `SETLP 7 0 40` / `SETLF 0`; it is harmless for ZPL labels. (0.7)
- **m5.** H4 L76 "Işığı bu kadar geçirmesi ince olduğunu düşündürüyor": any glassine liner shows print through against light. This is not evidence of thinness. Ask for the thickness on the box. (0.6)
- **m6.** V68 p.30: "When the QLn enters a Paused state … Pressing the Feed Button will take the printer out of Pause and will NOT feed any media." Add to the FEED test: "if the first press does nothing, check the LCD for PAUSA and repeat". (0.6)
- **m7.** 4.2 with a Bluetooth serial terminal: the QLn takes one SPP connection at a time (ek 05 B7). Press Desconectar in the app or close it first. (0.6)
- **m8.** §5 L144 lists "QLn alttan başlayarak basar; `^POI` üstten" as read, on one Zebra sentence that conflicts with a desktop staff reply (ek 04 C5). Since B6 does not need it, demote B5 to "orta" and drop "(180° çevirme seçilmemiş)" as a fact about the phone. (0.6)
- **m9.** L62: the forum "1 label + 2–3 blanks" cases had a stored length **longer** than the label (2030-dot default). The app's 1218 is **shorter** than a 4×6 pitch. The pattern transfers only under H6 (shorter label) or on printers never written by a ≥4.21 phone. Qualify it. (0.7)
- **m10.** Scope: the procedure is Turkish desk text. Field staff need a one-page Spanish card with button names exactly as shown (`Aplicar a Zebra`, `Calibrar etiquetas`, `Conectar`) and LCD paths. (0.8)
- **m11.** Checked, no finding: `Pres[…Cur:187] Label Removed` is the same pair as Zebra's own QLn320 sample (ek 02 §1.1). Report lines lost in the gaps only show that the two-key report prints straight through gaps on non-thermal liner. That is expected and is not sensor evidence. Both are correctly left out of the draft.

## 2. Answers to the lead's questions

### 1a. Photo 6 arithmetic

- The arithmetic is right, and label-length independent once tied to the gap (M2 table).
- There **is** a sensor position (S ≲ 108 dots, comparable to the documented 122–132-dot bar-sensor offset) where the gap crossed the sensor only while job 2 was imaging. There is also a band (307–519) where it crossed while job 1 was imaging.
- Under ZPL print-through behaviour, a working sensor gives an identical photo in both cases.
- In the 108–307 band, the conclusion still needs the post-page motion to be a gap search, not a fixed cutter or present move. The draft's own §6 offers the fixed move as an alternative and then says it does not matter (it does).
- Yes, the argument assumes CPCL LABEL truncation (R4 p.218) applies to ZPL.

### 1b. H1 over H2

- Not earned (M1).
- Single flip observation: the deliberate-offset FEED test, or the LCD sensor profile. Either is direct, costs a few labels and needs no tool.

### 1c. Timeline

- It needs app 4.14–4.20 for photo 6. With ≥4.21, the test only prints after a 1218 read-back and `^JUS` (M4).
- Commit dates cannot order field events.
- The reports' "Associated: no" fits power + FEED reports taken right after boot.

### 1d. Photo 1

- The third reading (print + one skipped label per job, ending at a gap, plus 2 extra feeds) is at least as well supported. It is the only one that explains the blank label after the last print without an extra operator action, and it implies that the gaps are detected (M5).
- Alignment is weak evidence for sync, not the basis L51 claims.

### 1e. Ignored details

- The `Media Head Closed: Feed` setting:
  - is a source of blanks in photo 1;
  - confounds step 2, because closing the cover feeds before any FEED press;
  - gives a free test, because the head-close feed is itself a FEED test.
- The LCD IP vs "Associated: no" is a power + FEED artefact (UG p.61).
- Report offsets (m2).
- Presenter line and lines lost in gaps: no finding (m11).
- The post-report feed of ≈650 dots (≈3.2 in, using ek 01 positions that assume a 1218-dot label) before strip 1 is consistent with the documented "≤3 in after a 2-key" fix (V68.18.1Z), and shows that job 1 started without a top-of-form seek. That is normal, so only jobs 2–3 can test re-sync, which narrows B7 further.

### 2. Field procedure

See X1, X2, M6, M7.
- The decision tree does not separate H1 from H2. At every branch, at least one of H1, H2, H5 or H6 gives the same outcome:
  - FEED pass: H1 with 1218 ≈ pitch.
  - Print blanks: H6 or H3 rather than "app commands".
  - Calibration still 212: H2's own Calibrar flaw.
  - 5.6 pass: Apply's pre-loaded 1218.
- Steps that change a working printer without saying so: 5.1 `^JUS` of the whole form; 5.3 `^JUS` right after `~JC`; Calibrar on a black-mark roll; AUTOCAL's permanent threshold; HEAD CLOSE ACTION left on CALIBRATE or reset to the wrong value.
- `^JUF` is correctly absent.

### 3. Developer list

See X3 and M8.
- The removal in 4.3.3 is the one most likely to break a printer that works today: one whose flash holds a bad length while phones force 1218, e.g. a printer power-cycled after a bad Calibrar.
- The draft does warn about this, but it does not see that Zebra documents the setvar as the QLn's own alternative to `~JC`.

### 4. Purchasing and stop-gap

See M9, M10, M11.
- Overstated:
  - "kurulumsuz";
  - "en az riskli" without the rollback cost;
  - Zebra's US part number as the spec;
  - a gap spec that the failing roll already meets;
  - a stop-gap pitch that was computed, not measured.

### 5. Overconfidence audit

| Draft | Statement | Problem | Change to |
|---|---|---|---|
| L10 | "Kök neden kâğıt değişimi." | trigger stated as root cause | "Tetikleyici" |
| L10 | "Eski kâğıtta böyle bir kurulum gerekmiyordu." | under the old app and old flash state only | qualify (M9) |
| L11 | "yaklaşık 212 nokta sanıyordu" | page ≈212 observed; "printer's length setting = 212" inferred | "sayfa ≈212 satırdı" |
| L11 | "boşluk önünden geçtiği hâlde ona göre hizalanmadı" | assumes transmissive sensor selected and CPCL semantics | condition it (M2, M3) |
| L12 | "İkisini ayıran deneme … 10 dakikada" | the procedure does not separate them (X1, X2) | remove until fixed |
| L19 B1 | "boy ≈1218–1220", Yüksek | ek 01: −50/+90; 100×150 not excluded | Orta / düşük-orta |
| L21 B3 | "bu kâğıda göre hiç ayarlanmamış", Yüksek | CPCL thresholds only; ZPL Web/Media values unseen | "CPCL eşikleri varsayılan" |
| L23 B5 | "^PON … (180° seçilmemiş)", Yüksek | one Zebra sentence, conflicting desktop reply; not needed for B6 | Orta |
| L24 B6 | "sayfa boyunu ≈212 alıyordu", Yüksek | the window is measured, the cause is not | split: window Yüksek, cause düşük |
| L25 B7 | "tam 417"; yorum orta-yüksek | 411 vs 426; CPCL import | "417 ± 10 (411/426)"; yorum düşük-orta |
| L26 B8 | "büyük olasılıkla yazıcı B" | pagination argument invalid | "belirsiz" (m1) |
| L30 | "aynı sayıyı veriyor" | same number, unknown printer, different quantity (report value vs page window) | "aynı sayı, hangi yazıcı bilinmiyor" |
| L35 | "Kalibrasyon 212 kaydetti" | source of 212 unknown (Calibrar, LCD, head-close calibrate) | conditional |
| L41 | "(en olası)" | M1 | remove |
| L45 | 212 as support for H1 | contradicts ek 02 Q4 / UG p.78 | move to "Aleyhine" or "belirsiz" |
| L48 | receipt-paper comparison | cross-unit readings not comparable (ek 02 §1.3) | delete |
| L51 | alignment ⇒ gap seen | weak (1.3σ vs 2.6σ, unknown blank moves) | replace with the trailing-blank skip argument (M5) |
| L60 | per-print length "ezer" as harm | Zebra V68 p.31 endorses the setvar | delete (X3) |
| L63 | "deneyemedi (README her sürümde bunu yazıyor)" | README says "ayrıca doğrulanmalı", not "could not" | rephrase |
| L64 | B7 cannot be explained by setup alone | it can, under print-through or a fixed post-page move | qualify |
| L111–112 | AUTOCAL reply ⇒ fleet verdict | one printer, CPCL side | m4 |
| L125 | "1218'e zorlanarak ayakta duran bir yazıcı" | no printer shown to depend on it | "olabilir" + survey first |
| L131 | "Zebra'nın … önerdiği … siyah işaretlidir" | US catalogue, "ideal" mark, availability unknown | qualify |
| L138 | "≈155,7 mm", "hiçbir sensöre bakmadan" | computed; paper-out uses a sensor | M11 |
| L151 | "be43580 … 4.21" | the commit bundles 4.2–4.21 | M4 |
| L161 | CPCL behaviour applied to ZPL | ek 04: 0.5 | state it as an assumption |
| L162 | "İkisi de … değiştirmez" | the fixed-move case voids B7 | delete |

"Verified" items that rest on one source or another printer family:
- Gap polarity (one paragraph, CPCL guide p.249).
- Bottom-first `^PON` (one V68 sentence).
- Mid-print truncation (CPCL LABEL only).
- Gap 2–4 mm (QL predecessor).
- Sensor-profile reading (desktop ZD421 doc).
- Black-mark Zebra roll (US catalogue).
- "Mode change right before `~JC` runs in the old mode" (one forum user, 0.4).
- Forum blank-label cases (QLn320 / ZQ620 with a 2030 default, opposite direction).
- AUTOCAL on V68 (CPCL Link-OS guide; ek 03 gives 0.65 that it exists on V68).
- LCD menu paths (2012 UG; current firmware and Spanish strings unverified).
- `sensor.gap.cur` getvar (mobile SGD table vs CPCL guide "no public SGD").

### 6. Most likely way the whole diagnosis is wrong

**The white roll's gaps are visible; the failures come from per-printer and per-phone state written by an untested setup path.** That state is the selected sensor or mode (phone profile, SENSOR TYPE), the print mode, and a stored or forced length that does not match a label that may not be 4×6. Photo 6 then shows a printer that was not tracking gaps for configuration reasons, not a sensor that cannot see them, and "return to black-mark" inherits the same broken state.

**Cheap observation that reveals it**, on the photo-6 printer, before touching anything:
1. Ruler on the label.
2. Phone side-menu version and that printer's Tipo de papel.
3. LCD MEDIA TYPE, PRINT MODE and SENSOR TYPE.
4. Two-key report ZPL section.
5. Set gap mode (Separación + Aplicar, power cycle, Conectar), then run the deliberate-offset FEED test.

If the perforation returns to the tear bar, H1 is dead.

## 3. Standard critique blocks

### Unstated assumptions

- The photo-6 printer was in gap mode with the transmissive sensor selected. Risk if false: B7 says nothing about the sensor (M3).
- The labels are 4×6 in. Risk if false: 1218 overflows, which gives skip patterns, a wrong stop-gap pitch and wrong FEED criteria (M3, M11).
- QLn ZPL reacts to gaps like CPCL LABEL mode. Risk if false: B7 collapses (M2).
- FEED moves to the next gap or 2030 dots when gaps are invisible. Risk if false: X1's deceptive pass.
- The app's per-print length write is harmful. Risk if false: 4.3.3 removes a Zebra-documented mechanism (X3).

### Second-order effects

- Every `^JUS` in the procedure (Aplicar, Calibrar, CORTE MANUAL) persists the whole RAM state. A field session can leave printers in a new, unrecorded flash state; record before and after.
- Profiles are per phone: fixing one phone does not fix the printer for the next phone (M9).
- The label budget is ≈20–25 per printer, about a quarter of a 105-label roll.

### Scope

- Unnecessary now: 4.2's raw-command route before the LCD sensor profile and the offset FEED test have been tried.
- Missing: ruler; sensor cleaning; capturing state before any change; LCD SENSOR TYPE / PRINT MODE; Spanish field card; old supplier's product code; a rollback checklist for black-mark.

### Reversibility

- Rollback path:
  - Field changes are reversible only if the before-state was recorded (two-key ZPL section, LCD values, phone profile).
  - AUTOCAL undo: `GAP-SENSE 50` + `zpl.save`.
  - App changes 4.3.2–4.3.3 have no kill switch; profiles and print-path behaviour ship in the APK. Gate them on a desk printer, and keep the per-print length write (X3).
- Confidence in rollback as the draft is written: 0.4. With the before-state capture and the M9 checklist: 0.75.

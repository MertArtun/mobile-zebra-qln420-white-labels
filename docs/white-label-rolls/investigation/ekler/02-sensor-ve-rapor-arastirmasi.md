# QLn420 two-key report sensor lines, SGD access, gap-sensing behaviour (2026-12-10)

Research lane: sensor report decoding. Extends [05-media-sensing-research.md](../../zebra-qln420-inceleme-2026-12-08/ekler/05-media-sensing-research.md); does not repeat it. Field evidence: [00-kanit-ozeti.md](../kanit/00-kanit-ozeti.md).

Tags: **[Z]** documented by Zebra (URL + verbatim quote + page), **[C]** community / Zebra-staff forum post, **[I]** my inference. Confidence 0–1 in brackets. **[OF]** = source is about another printer family.

## 0. Answer first: polarity

- **Gap sensor: `Cur < Thr` = gap (liner only). `Cur > Thr` = label/paper over the sensor.** [Z, 0.8] Zebra, CPCL for Link-OS Printers P1073699-001, §11.1.1.2, p.249: "For the gap sensor, if the value is less than the threshold, the sensor is currently detecting a gap in the media (the liner). For the bar sensor, if the value is more than the threshold, we are detecting a bar." Only one Zebra source states it. Four independent Zebra sample reports agree with it on the "paper present" side (§1.3). No sample shows a reading over a gap, a mark or empty media.
- **Printer A, `Gap [DAC:140,Thr:50,Cur:140]`:** when the report started, the gap sensor read "label/paper", 90 counts above threshold. This says nothing about what a gap on this roll reads. [I, 0.85]
- **Printer A, `Back Bar [DAC:132,Thr:70,Cur:11]`:** no black mark under the reflective sensor (11 < 70). This fits a plain white liner. [Z polarity + I, 0.85]
- **Both thresholds are the factory defaults** (gap 50, bar 70). [Z, 0.9] So no successful `AUTOCAL` or `GAP-SENSE n` has changed printer A's gap threshold. Whether `~JC` can change it is undocumented.

## Sources

Local copies are in `../kaynak/` unless marked otherwise.

| ID | Source | URL | Local file | Family | Conf. |
|---|---|---|---|---|---|
| Z1 | CPCL for Link-OS Printers, P1073699-001 (Aug 2014). Sample 2-key is a **QLn320 on V68.19.7Z** | https://www.zebra.com/content/dam/support-dam/en/documentation/unrestricted/guide/software/cpcl-link-os-pg-en.pdf | `cpcl-link-os-pg-en.pdf` | QLn (Link-OS mobile) | 0.9 |
| Z2 | V68 Printer OS release notes P1040502-501 (Jan 2018) | https://www.zebra.com/content/dam/zebra_new_ia/en-us/software-printer/firmware/en/release-notes/v68-20-10z-p1040502-501-qln320-release-notes.pdf | `v68-20-10z-release-notes.pdf` | QLn | 0.9 |
| Z3 | Link-OS v5.2 release notes P1105470-001 (10 Oct 2018), linked from the QLn420 firmware entry | https://www.zebra.com/content/dam/zebra_new_ia/en-us/software-printer/firmware/en/release-notes/link-os-firmware-v5-2-p1105470-001%20.pdf | `link-os-v5.2-release-notes-P1105470-001.pdf` | all Link-OS incl. V68 | 0.85 |
| Z4 | Link-OS 5.3 notes P1105470-002 and P1105470-007 | https://www.zebra.com/content/dam/zebra_new_ia/en-us/software-printer/firmware/en/release-notes/P1105470-002_LINK-OS_FW-V5.3.pdf · https://www.zebra.com/content/dam/zebra_new_ia/en-us/software-printer/firmware/en/P1105470-007-LINK-OS_FW.pdf | `link-os-v5.3-release-notes-P1105470-002.pdf`, `link-os-fw-P1105470-007.pdf` | all Link-OS | 0.85 |
| Z5 | QLn420 support page, Wayback copy 2024-05-25 (the live page's download list no longer renders) | http://web.archive.org/web/20240525074656/https://www.zebra.com/us/en/support-downloads/printers/mobile/qln420.html | — | QLn420 | 0.85 |
| Z6 | QLn Series User Guide P1028026-002 Rev B (reseller mirror, file dated 2016) | https://www.bsr.at/wp-content/uploads/Zebra_QLn_series_2016_EN.pdf | `qln-ug-2016-bsr.pdf` | QLn | 0.85 |
| Z7 | QLn Series Guía del usuario (Spanish, 2011, before the QLn420 menus were added) | https://www.zebra.com/content/dam/support-dam/es/documentation/unrestricted/guide/product/qln-ug-es.pdf | `qln-ug-es.pdf` | QLn | 0.8 |
| Z8 | QLn420 spec sheet (downloaded by another lane) | — | `qln420-tech-specs.pdf` | QLn420 | 0.8 |
| Z9 | ZPL/SGD Programming Guide pages on docs.zebra.com: `sensor.gap.thold`, `sensor.gap.brightness`, `sensor.back_bar.cur`, `sensor.peeler`, `ezpl.label_sensor`, `ezpl.take_label`, `head.latch`, `device.host_status`, `zpl.system_status`, `appl.name`, `device.print_2key`, `odometer.media_marker_count`, `odometer.label_dot_length`, `media.bar_location`, `media.printmode`, `display.password.level`, `display.password.current`, `~JG`, `^SS`, `~JC`, `zpl.calibrate`, `ezpl.manual_calibration`, plus the mobile SGD support table | https://docs.zebra.com/us/en/printers/software/zpl-pg/c-sgd-printer-commands/r-sgd-<name>.html · table: https://docs.zebra.com/us/en/printers/software/zpl-pg/c-zpl-sgd-command-sgd-command-support/r-zpl-sgd-command-sgds-supported-mobile-printers.html | — | generic + mobile table | 0.75 |
| Z10 | Sample 2-key reports in other mobile user guides | `.../support-dam/en/documentation/unrestricted/guide/product/zq610-zq620-ug-en.pdf`, `zq510-zq520-ug-en.pdf`, `zq610plus-zq620plus-zq630plus-ug-en.pdf`, `zq511-zq521-ug-en.pdf`, `zq310plus-zq320plus-ug-en.pdf` (prefix `https://www.zebra.com/content/dam`) | same names | **[OF]** ZQ500/ZQ600/ZQ300 | 0.8 |
| Z11 | Legacy CPCL Programming Manual (QL/RW/MZ era) | https://www.zebra.com/content/dam/zebra_new_ia/en-us/manuals/printers/common/programming/cpcl-pm-en.pdf | `cpcl-pm-en-legacy.pdf` | **[OF]** legacy QL/RW | 0.6 |
| C1 | Developer forum "QLn 420 How to position for Tear Off" (user paste of a QLn420 V68.20.01Z ZPL config label; reply posted for Zebra) | http://web.archive.org/web/20240527084309/https://developer.zebra.com/thread/35829 | — | QLn420 | 0.6 |
| C2 | Developer forum "Programmatically calibrate with LinkOS" (QLn320 + ZQ620; Zebra staff Steven Si) | http://web.archive.org/web/20240525210952/https://developer.zebra.com/thread/36977 | — | QLn320 | 0.65 |
| C3 | Developer forum "Blank labels on Zebra printer using ZPL" (QLn320 V68.19.7Z, gap stock; reply by Hunter Bradshaw) | http://web.archive.org/web/20240526004614/https://developer.zebra.com/thread/31119 | — | QLn320 | 0.65 |
| C4 | Developer forum "QLN320- Calibration Issue" (3000 printers; calibration applied on some units only) | http://web.archive.org/web/20240525205421/https://developer.zebra.com/forum/24533 | — | QLn320 | 0.5 |
| C5 | Old Zebra KB "Setting printer to Gap Sense mode" | http://web.archive.org/web/20210511201707/https://support.zebra.com/cpws/docs/comtec/cpcl_gapmode.htm | — | **[OF]** QL/RW/Encore/Cameo | 0.6 |

Web searches for verbatim strings (`"Gap [DAC"`, `"Pres[DAC"`, `"Sensors: (Adj)"`, `"Thr:50" "Cur:"`, `"Back Bar [DAC"`) found **no** forum post or third-party page that quotes a full mobile two-key report.

## Q1. Sensor lines

### 1.1 Meaning of each line

From Z1, the 2-key ↔ SGD table on p.248 and the explanation on p.249.

| Line (printer A) | What it is | Documented text | Our reading |
|---|---|---|---|
| `Sensors: (Adj)` | Header | p.248: "Fixed Text" [Z, 0.9] | Carries no information. |
| `Pres[DAC:128,Thr:60,Cur:187]` | Presentation (label-present / peel) sensor | p.249: "The Pres section refers to the presentation sensor, which is used for the AUTO-PACE command to detect when a label has been removed." "For the pres sensor, if the reading is greater than the threshold, there is a paper or label present at the presentation sensor." "The threshold for the presentation sensor cannot be adjusted" [Z, 0.85] | 187 > 60: paper at the presenter when the report started. [I, 0.7] |
| `Label Removed` | Peeler status | p.248: linked SGD `sensor.peeler`. Z9 `sensor.peeler`: "'clear' means the last printed item has been removed, or there are no items waiting to be removed." Z1 p.243 (`<ESC>i`): "In order for this bit to give valid results, the peeler sensor must be engaged." [Z, 0.8] | Logical state, not the raw reading. Zebra's own QLn320 sample shows the same pair (`Cur:221` with `Label Removed`), so this combination is normal. [I, 0.7] |
| `Media [48 (832 dots)]` | Width-sense raw value (dots) | p.248: "media.width_sense.ad, media.width_sense.in_dots" [Z, 0.7] | 832 dots = full QLn420 head width. **Disagreement:** a reply posted for Zebra in C1 says of the QLn420: "The printer has no sensor to detect the media width, only the length". The same raw value 48 maps to 384 dots in the Z1 sample and to 832 here, so 832 is probably a default, not a measurement. [I, 0.55] |
| `Back Bar [DAC:132,Thr:70,Cur:11]` | Reflective bar (black-mark) sensor, reading the liner back | p.249: "DAC (which controls how much light is emitted by the sensor), the threshold, and the current sensor reading"; "For the bar sensor, if the value is more than the threshold, we are detecting a bar." p.212 BAR-SENSE: "the default value of 70" [Z, 0.85] | 11 < 70: no mark. Thr 70 = default. |
| `Gap [DAC:140,Thr:50,Cur:140]` | Transmissive gap sensor | p.249 as quoted in §0. p.216 GAP-SENSE: "the default value of 50" [Z, 0.85] | 140 > 50: label/paper over the sensor. Thr 50 = default. `Cur` equal to `DAC` here is a coincidence, not a cap: Pres `Cur` 187 exceeds its `DAC` 128. [I, 0.6] |
| `Temperature :23C (104)` | Head temperature, raw AD in brackets | p.248: `sensor.read_head_temperature_in_celsius`, `sensor.read_head_temperature` [Z] | Normal. |
| `Voltage :8.2V (209)` | Battery, raw 8-bit AD in brackets | p.249 §11.1.1.3 [Z] | Normal. |

Physical meaning of the three numbers [Z1 p.249, 0.85]:

- "Each value ranges from 0 to 255."
- "The DAC value is set during the printer's manufacturing process and will not change over the life of the printer."
- "The current sensor reading reflects the reading at the time the two-key report started."
- "There are no public SGD equivalents for these values." This was true for the 2014 guide only. The current mobile SGD table now lists `sensor.gap.cur` and `sensor.gap.thold` for the QLn (§Q2).

Cross-check of DAC = emitter drive [C/I, 0.5]: the QLn420 ZPL config label pasted in C1 shows "Take Label: 128". Our Pres DAC is 128, and so is every ZQ sample's. `ezpl.take_label` is documented as "This command sets the brightness of the take-label sensor" (Z9). So the Pres DAC is the take-label LED brightness.

### 1.2 Report layout dates printer A's firmware

- Zebra's V68.19.7Z QLn320 sample (Z1 p.248) prints `Gap […]` then `Bar […]`.
- Printer A prints `Back Bar […]` **before** `Gap […]`. That is the layout of the later ZQ samples (V85, V91, V101; there the line reads `Black Bar`).
- [I, 0.5] Printer A's firmware is newer than V68.19.7Z.
- **Doc conflict:** Z9 `media.bar_location` says the QLn uses "front", while the report label and the mobile table (`sensor.back_bar.*` for the QLn, `sensor.front_bar.*` only for the iMZ) say "back". This has no practical effect: the old black-mark rolls had marks on the liner back and worked.

### 1.3 Sample reports compared

No Zebra or community sample printed on **known gap stock** or **known black-mark stock** was found.

- Every sample was printed in Mark/Continuous mode, with paper over both sensors and no mark under the bar sensor.
- The ZQ510/520 and ZQ610 Plus guides reuse the ZQ620 sample verbatim, so there are four independent samples.

| Source | Model / FW | Media Type, Label Length | Pres | Bar | Gap |
|---|---|---|---|---|---|
| Z1 p.248 | QLn320, V68.19.7Z | Mark, 2030 | 255/60/221 | Bar 255/70/9 | 120/50/61 |
| Z10 zq610-zq620 p.78 (reused in ZQ510/520 p.66 and ZQ610 Plus p.119) **[OF]** | ZQ620, V85.20.08Z | Mark, 2030 | 128/60/0 | Black Bar 136/70/0 | 130/50/96 |
| Z10 zq511-zq521 p.56 **[OF]** | ZQ521, V91.21.02Z | Mark, 2030 | — | Black Bar 120/70/1 | 130/50/96 |
| Z10 zq310plus p.80 **[OF]** | ZQ320 Plus, V101 | Continuous, 2030 | — | Front Bar 143/70/?, Black Bar 144/70/0 | 192/50/60 |
| Z6 p.61–63 | QLn320, V68.16.0 | Mark, 1225 | (no sensor section in this build) | — | — |
| **Printer A** | QLn420, unknown | Gap/Notch, 1218 | 128/60/187 | Back Bar 132/70/11 | **140/50/140** |

Reasoning across samples (all [I]):

1. Single-ply receipt paper reads 60–96 on the gap sensor, always above 50. That agrees with the documented polarity. [0.75]
2. Bar readings over white paper are 0–11, always below 70. That agrees too. [0.85]
3. All thresholds are 50/70 = the documented factory defaults. Calibration in Mark mode does not visibly move them. [0.8]
4. Printer A's label+liner reads 140, the highest gap reading among the samples. DAC differs per unit (120–192), so readings cannot be compared across printers. Whether a gap on this roll drops below 50 is **unknown**. The report cannot answer it. [0.9]

### 1.4 Where this challenges the lead's preliminary reading

- **"The transmissive sensor does not see a usable difference."** The report neither confirms nor refutes this. It only shows that label+liner sits far on the "media" side. The open quantity is the liner-only reading. §6 tests 2–4 measure it directly. [I, 0.85]
- **Photo 1 (whole blank labels between label-aligned prints)** matches a known Zebra-forum pattern where gap sensing works but the stored length is wrong:
  - C2 (QLn320/ZQ620): "If the printer is not calibrated, it rolls out 3 labels for every one I try to print."
  - C3 (QLn320 V68.19.7Z, gap stock): "prints one required label and two blank labels". Reply posted for Zebra: "The ^MNW command only tells the printer that it should expect labels, not how long they are. The printer will still have a default label length it will be looking for."
  - [I, 0.5] With invisible gaps I would expect long feeds or drift, not whole-label steps. Caveat: a 9-dot-per-label drift (1218 vs a ≈1227-dot pitch) would not show in a photo.
- **212 dots** matches no documented constant or distance. The only documented sensor distance is the bar sensor to the burn line: 0.625 in ≈ 127 dots (Z6 p.65). So 212 is a measured or written value whose source is still not found. [I, 0.7]

## Q2. SGD and command access on V68

Support marks come from the mobile SGD table (Z9). Its footer says: "This table indicates support based on the most recent Link-OS system release", i.e. V68.20.15Z for the QLn. The table is not complete: it omits `media.type` and `media.sense_mode`, which the QLn certainly has.

| Variable | QLn in table | Documented behaviour (Z9 unless noted) | Use |
|---|---|---|---|
| `sensor.gap.cur` | X | "0" to "255" (back_bar.cur page; gap.cur page not fetched) | **Live gap reading** |
| `sensor.gap.thold` | X | "retrieves the current gap sensor threshold level" (getvar only) | Read threshold |
| `sensor.gap.brightness` / `.gain` / `.offset` | X / X / X | getvar only | LED/AFE state |
| `sensor.back_bar.cur` / `.thold` / `.ppr_out_thold` / `.brightness` / `.gain` / `.offset` | X | getvar; "back bar sensor paper out threshold" | Bar sensor + paper-out threshold |
| `sensor.peel.cur` / `.thold` / `.gain` / `.brightness`; `sensor.peeler` | X | peeler "clear"/"not clear" | Presenter |
| `sensor.width.cur`, `sensor.width.in_dots` | X | width sensor value | (see Q1 width disagreement) |
| `sensor.front_bar.*`, `sensor.cover_open`, `sensor.paper_supply`, `sensor.self_adjusting_enable` | — | not listed for the QLn | not available |
| `media.status` | — | no docs page (404), not in table | **not found** |
| `head.latch` | X | "ok" is closed, "open" is open | Cover state |
| `device.host_status` | X | String 1 has "paper out flag" and "label length (value in number of dots)"; String 2 has "head up flag" and Print Mode (0 Rewind … 3 Cutter). "the printer will not send a response … if … MEDIA OUT … HEAD OPEN" | Status + current length |
| `zpl.system_status` | X | equals `~HQES`; error "Media Out", "Head Open"; warning "Need to Calibrate Media" | Status |
| `odometer.media_marker_count` | X | "counting the bar sense marks on the back of the media or the gap in gap media. Labels are counted whether or not they have been printed." | **Gap-detection counter (read only, never set)** |
| `odometer.label_dot_length` | X | "returns the length of the last label printed or fed (in dots)" | **Measured pitch after a FEED** |
| `ezpl.label_sensor` | X | "This command sets the paper out threshold value." "0"–"255", default "70" | Do not touch (see LCD note) |
| `ezpl.take_label` | X | "sets the brightness of the take-label sensor", default "0" | Do not touch |
| `device.command_override.add` | X | Z2 p.31: "Supported ZPL commands that can be overridden: ^MN and ^MM" | Makes the printer ignore per-job `^MN`/`^MM` |

**Setting the threshold or LED by command:**

- **Gap/bar threshold: yes.** [Z, 0.85]
  - `! U1 GAP-SENSE <n>` / `! U1 BAR-SENSE <n>` (Z1 p.212/216). "The valid range is technically 0 to 255, though in reality only values between 30 and 225 can provide meaningful gap detection." "When the threshold is set with this command it is not permanently stored … it can be made permanent" with `! U1 SETVAR "zpl.save" ""`.
  - **`! U1 AUTOCAL`** (Z1 p.209): "used to calibrate the detection thresholds of the printer based on the currently selected media type … The command uses two labels worth of media."
    - On success it returns "Gap sense set to xx", and "This value is saved as a permanent setting automatically".
    - On failure it returns "Gap not detectable: xx / Current value unchanged." and "no values are changed or saved".
    - Side effect: "AUTOCAL performs a SETLP 7 0 40, and also performs a SETLF 0", which changes CPCL line-print font settings.
  - Legacy QL/RW family [OF]: C5 says the number "You may need to use … if you are having trouble getting the printer to calibrate once the printer is in Gap Mode". Z11 p.467: "useful for gap sense stock from vendors other than Zebra".
- **DAC/LED: no.** "set during the printer's manufacturing process and will not change" (Z1 p.249). The `sensor.*.brightness` SGDs are getvar only. [Z, 0.8]
- **Does `~JC` / `zpl.calibrate` / `ezpl.manual_calibration` change thresholds on the QLn?** Not documented.
  - `~JC` (generic): "force a label length measurement and adjust the media and ribbon sensor values".
  - `zpl.calibrate`: "measures the media label length … sets 'zpl.label_length'".
  - `ezpl.manual_calibration`: "initiates a manual calibration sequence".
  - Z3 (20.15Z): "A self-adjusting capability has been added to the Peel sensor so that the sensors settings are preserved through a manual calibration". [I, 0.5] So a manual calibration does rewrite sensor settings on V68.
- **Sensor profile (`~JG`):**
  - The QLn420 LCD has it. Z6 p.89, SENSORS menu: "PRINT INFORMATION — Use this menu item to print a sensor profile … SENSOR PROFILE". Z6 p.79, TOOLS → PRINT INFORMATION prints "configuration label, sensor profile, … two-key report". [Z, 0.8]
  - The `~JG` ZPL command on the QLn: **not documented either way.** It is not in the V68 "not present in this release" list (Z2 p.30–31). Test it. [I, 0.5]

**Other ways to get report text without photos** [Z]:

- `! U1 do "device.save_2key" "now"` then `! U1 do "file.type" "2key.txt"` (Z2 p.32).
- CPCL `<ESC>I` "Send Two-Key report to host" (Z1 p.294).
- `! U1 setvar "device.print_2key" ""` prints it (Z9).

## Q3. `Label: Height:65535 dots, 8191 mm`

**Fixed text, not a measurement.** [Z, 0.9]

- Z1 p.248 maps "Height:65535 dots, 8191 mm" to "Fixed Text". The Width line maps to `media.width_sense_in_dots`.
- All Z10 samples print the identical line on printers in Mark mode with 2030-dot labels.
- The older QLn320 sample (V68.16.0, Z6 p.62) prints "Height:0 dots, 0 mm". So older builds printed a different constant, also not measured.
- 65535 is the CPCL unit-number maximum (Z1 parameter tables "0 to 65535"); 65535 / 8 dots/mm = 8191 mm.
- The calibrated length is in the ZPL section (`Label Length` = `zpl.label_length`, Z1 p.248).

## Q4. Behaviour when the gap sensor never changes state

**Documented pieces:**

- **Factory defaults** (Z1 p.209): "the printer is preset to calibration thresholds of 70 for mark\bar media and 50 for gap media. These values are selected to be compatible with a wide range of medias, however if the media is unusual performance may be improved through this calibration process." [Z, 0.85]
- **CPCL feed / FEED key** (Z1 p.232, SETFF): "When a FORM operation is performed … this value determines how far the printer will feed in search of a mark or gap. If such a mark is found during that time, the feed operation stops. If no such mark is found, the feed operation ends without error. This also applies if the feed key is pressed". "The default value is 2030 dots, or 10 inches." [Z, 0.75; whether the FEED key under ZPL uses this or `zpl.label_length` is not stated]
- **FEED after calibration** (Z2 p.9, V68.20.01Z): "The label feed length after a calibration will now be updated to use the newly calibrated length." Also: "The printer will now feed to the SET-TOF defined position when that setting has been set, and the FEED button is pressed." [Z, 0.85]
- **ZPL calibration without a visible gap** (Z6 p.78, LABEL LENGTH MAX): "Set the maximum label length to a value that is at least 1.0 in. … greater than the actual label length plus the inter-label gap. If you set the value to one that is smaller than the label length, the printer assumes that continuous media is loaded, and the printer cannot calibrate." The default shown is 39 in. [Z, 0.75] [I, 0.6] If no gap is ever seen, a gap-mode `~JC` feeds up to about 39 in and gives up as "continuous". It does **not** store a short length like 212.
- **What zpl.label_length holds after calibration:**
  - C2, Zebra staff (Steven Si): "Usually, the label calibration takes 2-3 labels at most … Once the calibration is done, the zpl.label_length will be set to whatever the label length detected by the calibration." [C, 0.7] This confirms the snippet-only quote in 05.
  - Stored value vs label length [C, 0.35]: the QLn420 paste in C1 shows "Label Length: 1230" in Mark mode for "black mark paper of 152,4mm length" (1200 dots). That hints the stored value is the pitch (label + gap/mark), not the label alone.
  - For this roll: about 1199 dots if label only, about 1223–1231 if pitch (150 mm + 3–4 mm gap). [I]
- **Legacy CPCL behaviour, label longer than the sensed pitch** [OF, legacy QL/RW, Z11 p.477]: "the printer 'sees' an eye sense mark before the entire label has printed and assumes the label stock was not at top of form. It then feeds to the next top of form and tries again. After 2 tries, the printer advances to the next top of form and stops." Not verified for V68 ZPL. [0.4 for the QLn]
- **Paper-out in gap mode: not documented for the QLn.**
  - Clues: Z2 p.30, for ZPL continuous media, use `^MNM` first because "printer uses the sensor to determine if it is out of media". Z9: `ezpl.label_sensor` "sets the paper out threshold value"; `sensor.back_bar.ppr_out_thold` exists on the QLn.
  - [I, 0.4] The selected sensor detects paper-out. In gap mode that is the gap sensor: no media lets more light through and reads like an over-long gap. Bar mode has its own paper-out threshold.
- **Distances:**
  - Bar sensor → print line, QLn420: "0.625 in. (15,87 mm) +/-0.025 in." (Z6 p.65) ≈ 127 dots. [Z, 0.9]
  - Gap sensor → print line and print line → tear bar: **not found.**
  - The spec sheet only says "Black mark and gap media sensing using fixed center position sensors" (Z8).
  - Z6 p.10/12 diagrams place the gap sensor (14) in the body, centred, between the roll and the printhead, and the bar sensor (2) in the media cover.
- **Minimum label length:** 0.5 in (Z6 p.65; Z8 "Minimum Label Length 0.5" (12.7mm)"). [Z, 0.9]
  - V68.18.3Z fixed "PRINT: skipping labels with ½ inch (12 mm) label stock" (Z2 p.26).
  - V68.19.10Z: "Throughput for small label (1.5" long and shorter) has been enhanced" (Z2 p.13).
- **Fallback length:**
  - Not documented as a default. Every factory-state sample shows `Label Length 2030` (Z1, Z10), equal to the CPCL feed default of 2030 dots. [I, 0.6]
  - C3, reply posted for Zebra: "The printer will still have a default label length it will be looking for." [C, 0.6]
- **Print modes without the hardware** (Z2 p.9, V68.20.01Z): "APPLICATOR mode will be offered and selectable, and the printer will use APPLICATOR paper movement behavior while in the mode; however since the printer does not have an applicator option, the printer will not wait for applicator signals." [Z, 0.85]
  - The same for CUTTER is **not documented**. [I, 0.45] If CUTTER (`CORTADOR`) is selectable, it uses cutter paper movement: feed to a cut position and backfeed. That could add extra feed per job, like the photo-6 strip pitch. Test 7 settles it.
- **Not found:** any documented mechanism that yields about 212 dots.
  - Looked in: Z1, Z2, Z3, Z4, Z6, Z7, Z8, Z9, Z11, forum threads C1–C4.
  - Web searches: "QLn calibration wrong label length short", "prints only first inch", "thin liner gap not detected", "translucent".

## Q5. LCD menus (QLn420)

English, from Z6 Appendix D. The QLn220/320 have no such menu tree.

| Menu | Item | Text / default shown | Notes |
|---|---|---|---|
| SETTINGS (p.77–78) | MEDIA TYPE | "Select the type of media that you are using." MARK | Z2 p.15 (V68.19.7Z): "MEDIA TYPE in the QLn420 and QLn HC Settings menu is now modifiable and password protected. The default password is "1234"." So before V68.19.7Z it was read-only. [Z, 0.85] |
| | TEAR OFF | "adjust the position of the media over the tear-off bar after printing." 0 | |
| | PRINT MODE | "Select a print mode that is compatible with your printer options." REWIND | Read-only status and password: **not documented.** `media.printmode` values include "C" Cutter; the "getvar response and control panel display" for C is "CUTTER" (Z9). |
| | LABEL LENGTH MAX | 39 (quote in Q4) | |
| | LANGUAGE | "The selections … are displayed in the actual languages" | |
| TOOLS (p.79–80) | PRINT INFORMATION | "Prints a printer configuration label, sensor profile, barcode information, font information, images, formats, two-key report, and network settings." | The "configuration label" is a ZPL-style report. The C1 paste of it shows "Web Sensor", "Media Sensor", "Mark Sensor", "Trans Gain", "Trans LED", "Mark LED", "Backfeed: Before". This is a second, richer source of sensor values. |
| | IDLE DISPLAY | FW VERSION | Printer B's idle screen shows an IP address, so its IDLE DISPLAY is set to IP. |
| | POWER UP ACTION / HEAD CLOSE ACTION | NO MOTION / FEED; "i.e. feed, calibrate, etc." | Front-panel route to calibration: set HEAD CLOSE ACTION = CALIBRATE, then close the cover. [Z, 0.7] |
| SENSORS (p.89) | SENSOR TYPE | "The reflective sensor can be used with all media types. The transmissive sensor should be used only for simple gap media." | |
| | MEDIA/RIBBON CAL | "adjust the sensitivity of the media and ribbon sensors." | The only front-panel sensor calibration. Procedure not documented. [Z, 0.7] |
| | PRINT INFORMATION → SENSOR PROFILE | "print a sensor profile" | **Use this as the gap-visibility test.** |
| | LABEL SENSOR, TAKE LABEL | "This value is set during sensor calibration. Do not change this setting unless you are told to do so by Zebra Technical Support" | [I, 0.5] Map to `ezpl.label_sensor` / `ezpl.take_label`. |

**Passwords** [Z]:

- V68.19.7Z (Z2 p.14) protects BACKLIGHT TIMEOUT and COMMAND LANGUAGE with "1234".
- V68.19.13Z (Z2 p.10): "Front Panel passwords are now supported … on the QLn420. The password level can be set from the Tools menu."
- `display.password.level` default "selected" on the QLn420: "prompted … only if the WML card contains a password ="on" attribute" (Z9).
- `display.password.current` default "1234", except EMEA units bought after 1 Aug 2025 (Z9).
- The full list of protected or read-only items is **not documented**. It lives in the printer's menu WML. `display.root_wml` defaults to "INDEX420.WML" (Z2 p.16).

**Spanish UI: not found.**

- The Spanish QLn guide (Z7, 2011) predates the QLn420 menus.
- Its hardware terms are "Sensor de separación" (gap sensor), "Sensor de barras", "Barra cortapapel" and "Sensor de etiquetas", with modes "Arrancar" / "Despegar".
- The Spanish ZQ610/620 guide **[OF]** keeps LCD menu names in English. Checked: https://www.zebra.com/content/dam/support-dam/es/documentation/unrestricted/guide/product/zq610-zq620-ug-es.pdf
- Seen in the field photo: "IMPRESORA LISTA" = "PRINTER READY" (Z6 p.38 Fig. 20) and the soft key **"ACERCA DE" = "ABOUT"**. Staff report "CORTADOR" = CUTTER. [I, 0.8]
- Practical step: switch the LCD to English for diagnosis (LANGUAGE menu or `display.language`, which the QLn supports per Z9) so screens match Z6.

## Q6. Firmware

- **Last QLn firmware: V68.20.15Z (Link-OS 5.2), not V68.20.10Z.** [Z, 0.85] This corrects 05.
  - Z5 (Wayback 2024-05-25): "Firmware V68.20.15Z.zip (released 15-Oct-2018) Link-OS v5.2 for QLn220, QLn320, QLn420, QLn220-HC and QLn320-HC". Its release-notes link is Z3.
  - Disagreement: the V68 section inside Z3/Z4 still lists V68.20.10Z (22 Jan 2018) as its newest entry. The 20.15Z build is described only in the generic "Build Number: 20.15Z — Release Date: 12 October 2018" section, which "applies to all Link-OS printer models".
  - Z4 (P1105470-007): "The V68, V73, V78 and V79 builds are deprecated, they are no longer being updated."
  - Live support page (checked 2026-12-10): downloads list empty; "Service and Support Discontinuation" 31 Dec 2025 for LATAM/NA.
- **How to read the installed version** [Z]:
  - 2-key report header "Program: … Firmware:V68.xx.xxZ" (Z1 p.246; linked SGD `appl.name`).
  - `! U1 getvar "appl.name"` (Z9).
  - CPCL `! U1 NAME` returns e.g. "V68.19.6Z" (Z1 p.241).
  - `<ESC>v` returns "Zebra Technologies QLn320 V68.19.6Z 9/18/2013 C27C <serial>" (Z1 p.244).
  - LCD idle screen with IDLE DISPLAY = FW VERSION (Z6 p.38–39, 80).
  - From 20.15Z on, "The build number (vxx.20.15z) can be viewed by pressing the ABOUT button on the main screen" (Z3 p.3).
  - [I, 0.5] Printer B's "ACERCA DE" key points to 20.15Z. Pressing it gives the build without any tool.
- **Release-note items on sensing, calibration, length, tear-off and cutter** (Z2 page numbers; Z3 for 20.15Z):

| Build (date) | Item (verbatim) | Page |
|---|---|---|
| V68.20.15Z (12 Oct 2018) | "A self-adjusting capability has been added to the Peel sensor so that the sensors settings are preserved through a manual calibration." | Z3 p.4 |
| V68.20.01Z (14 Oct 2016) | "The label feed length after a calibration will now be updated to use the newly calibrated length." / "The range for zpl.label_length has been corrected in the allconfig." / "APPLICATOR mode will be offered and selectable …" / "The printer will now feed to the SET-TOF defined position when that setting has been set, and the FEED button is pressed." | 8–9 |
| V68.20.10Z (22 Jan 2018) | New `media.tof_tune` (−50…50) and `print.vertical_dpi_adjust` "to compensate for label layout variations" | 4 |
| V68.19.13Z (31 Aug 2015) | "Label Bar and/or Gap detection during backfeed events has been enhanced to ensure complete label printing." / "The Head Open detection system has been enhanced to avoid false head open reports." | 11 |
| V68.19.10Z (7 Jan 2015) | "Media sensing calibration has been enhanced to increase accuracy." / "Throughput for small label (1.5" long and shorter) has been enhanced." / "Media cover open (print head open) detection has been improved." | 13–14 |
| V68.19.7Z (21 Mar 2014) | MEDIA TYPE modifiable + password; 2-key gets a PCC line | 14–15 |
| V68.19.4Z (10 Jun 2013) | "Peel sensor performance has been corrected to support additional use cases" | 19 |
| V68.19.2Z (15 Feb 2013) | "Printer will no longer skip labels when ^LT and ^PQ are used in a format." (the app sends `^LT`) | 20 |
| V68.18.3Z (10 Sep 2012) | "PRINT: skipping labels with ½ inch (12 mm) label stock" / "PRINT: first label printed is not registered correctly" / new `media.feed_skip` | 26–27 |
| V68.18.1Z (7 Jun 2012) | "Print: Printer feeds ~10 inches after a 2-key (should be 3 inches max)" / "ZPL: printer does not use stored tear-off setting after power up" / "ZPL: ^MF command fails to perform media calibration" | 28 |
| V68.18.0Z (13 Jan 2012) | ZPL added; no auto-calibration at start-up; `zpl.label_length` updated by `~JC`; `device.command_override` for "^MN and ^MM" | 30–31 |
| V68.16.2ZA / V68.16.3Z (2011) | "HW: incorrect media width sensor operation" | 32–33 |

No release-note item mentions cutter mode on the QLn. **Not found.**

## Disagreements / gaps

- **Gap polarity rests on one Zebra paragraph (Z1 p.249).** The samples confirm only the "paper present" side. No source shows readings for a gap, a mark or empty media.
- **Pres:** "reading greater than threshold = paper present" sits next to "Label Removed" in Zebra's own sample. This is explained by `sensor.peeler` being a logical state that needs the peeler engaged, but it shows the doc text is terse.
- **Width sensor:** Z1 maps the Media line to `media.width_sense.*` and V68.16.x fixed "media width sensor operation". The reply posted for Zebra in C1 says the QLn420 has no width sensor.
- **Bar location:** `media.bar_location` says QLn = "front"; the report and the mobile table say back.
- **Last firmware:** V68.20.15Z (Z5, Z3) vs V68.20.10Z (the V68 section of Z2/Z3/Z4).
- **Media thickness:** UG says QLn420 "0.0024 in. to 0.0075 in." (Z6 p.65); spec sheet says "Minimum Media Thickness 3.2 mil (0.081 mm)" (Z8). This matters if the new roll is thin. Measure it.
- **Not found:**
  - gap sensor → print line distance; print line → tear bar distance;
  - origin of 212 dots;
  - QLn behaviour in ZPL gap mode when no gap is seen during printing (as opposed to calibration);
  - which sensor flags paper-out in gap mode;
  - whether `~JC` changes thresholds on V68;
  - `~JG` support;
  - Spanish LCD strings;
  - which LCD items are read-only.
- **Prompt injection:** none seen in fetched pages.

## 6. Only a hardware test can settle (in order, one printer)

Record before changing anything: `appl.name`, `media.type`, `media.sense_mode`, `ezpl.media_type`, `zpl.label_length`, `ezpl.label_length_max`, `media.printmode`, `sensor.gap.thold`, `sensor.back_bar.thold`. Save the 2-key with `device.save_2key` + `file.type 2key.txt`.

1. **Firmware:** press "ACERCA DE" on the idle screen, or `getvar "appl.name"`. Expect V68.20.15Z or older.
2. **Sensor profile** from LCD SENSORS → PRINT INFORMATION → SENSOR PROFILE (and `~JG` via ZPL to learn whether it is supported), with the new roll loaded. Evenly spaced spikes every ≈1227 dots = gaps visible. Flat trace = invisible. Spikes every ≈212 dots = false gaps.
3. **Live readings:** getvar `sensor.gap.cur` and `sensor.back_bar.cur` with, in turn, a label, a gap and no media over the sensor window (cover closed). Do this with HEAD CLOSE ACTION set to NO MOTION so closing the cover does not move the media. Gap reading < `sensor.gap.thold` and label reading > threshold = workable.
4. **Gap-detection counter:** getvar `odometer.media_marker_count`, press FEED three times in gap mode, getvar again. +3 means gaps are detected. Then getvar `odometer.label_dot_length` for the measured pitch. Read only; do not setvar these.
5. **`! U1 AUTOCAL` in gap mode:** "Gap sense set to xx" = sensor can separate liner from label (threshold saved). "Gap not detectable: xx" = it cannot. This writes a permanent threshold; undo with `! U1 GAP-SENSE 50` + `! U1 SETVAR "zpl.save" ""`.
6. **`~JC` → wait → getvar `zpl.label_length`:** 212 again, about 1199 (label), or about 1227 (pitch)? Print the LCD configuration label before and after. Do Web/Media sensor, Trans LED or Gain change? That shows whether `~JC` re-thresholds.
7. **Print mode:** getvar `media.printmode`. Print the "0000" test once in CUTTER and once in TEAR OFF (`media.printmode` "T"). Compare the strip pitch with photo 6.
8. **Physical:** measure label, gap and total thickness (micrometer if available; spec minimum 0.061–0.081 mm). Hold the liner over light at the gap.

## Recommendation

- The two-key report does not show whether this roll's gaps are visible. It only shows the label reads clearly as "media" (140 vs threshold 50) and that thresholds are untouched factory defaults.
- Settle it in about 10 minutes on one printer with the LCD sensor profile, the `odometer.media_marker_count` FEED test and `AUTOCAL`. These are documented, mostly read-only, and need no app change.
- If gaps prove visible, the evidence points to length and print-mode handling (per-job `zpl.label_length`, CUTTER mode) rather than the sensor.
- `device.command_override` for `^MN`/`^MM` is a documented V68 option to stop phones from overriding the printer's media settings.

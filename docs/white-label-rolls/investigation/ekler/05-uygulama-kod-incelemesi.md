# 05 — App code review: what the app sends to the QLn420, where the settings come from, and what can hide a bad media state

Repo: `/Users/mert/Fmnaproject/mobile-zebra-qln420`, branch `feat/mobile-single-add-package` @ `4fc60ef` (versionName 4.27, versionCode 39, `app/build.gradle.kts:20-21`). Working tree clean.
Compared with `main` @ `2cac3bc` (4.21) and `fix/intake-save-loading` @ `e56bb6e` (4.23).
Paths are relative to `app/src/main/java/com/fmna/zebraqln420/` unless stated. Line numbers are for the current branch.

Statement labels:

- **[CODE f:l]** read in the source at that line. **[TEST f:l]** asserted by a unit test. **[README:l]** the developer's text. **[GIT]** from `git`.
- **[INF]** my inference. Confidence 0–1 is given where it is not 1.0.
- Nothing was built or run (no JDK/Android SDK). No printer was used. ZPL/SGD printer semantics are out of scope here; where I lean on them I cite the earlier research files `zebra-qln420-inceleme-2026-12-08/ekler/05` and `07`.

## 0. Findings first

1. **The lead's "What the app sends" section is correct in substance.** Corrections and additions are in section 1. The most useful additions:
   - Apply sends the `zpl.label_length` setvar **after** `^XZ`. A print sends it **before** `^XA` (`PrinterSettings.kt:88` vs `:100`).
   - "Calibrar" runs on the cached connection; Apply and CORTE MANUAL always open a fresh one.
   - "Activar CORTE MANUAL" also ends with `^JUS`. That saves whatever media, length and `^MN` state the last job left in RAM, not only `^MMT`.
   - The QR origin y=148 holds only for a profile height of exactly 1218 dots. A taller profile pushes the QR down by (h−1218)/2.
   - "Test Etiketi" on the printer screen prints a different label (text + Code 128), not the QR.
2. **`^POI` has exactly one source:** `PrinterSettings.formatCommands()` line 61, driven by the profile's `orientation`. Templates never contain `^PO`. `decorate()` validates and drops a template `^PO` (`:133`). The QR label goes through the same header rewrite (`BluetoothPrinterManager.kt:83` → `PrinterSettings.kt:100,107-143`). This is asserted by `PrinterSettingsTest.kt:186-197` (`"^POI\r\n^LT-10\r\n"` in a decorated QR).
   - **The QR print dialog shows nothing about 180°.** The QR preview is not rotated and the profile is not displayed (`MainActivity.kt:927-932`).
   - Only the printer-settings screen ("Orientación: Girar 180°") and the shipping-label preview (image rotated 180°, `MainActivity.kt:1780,1792`) reveal it.
   - A stored INVERTED profile can only come from a successful "Aplicar a Zebra" or "Aplicar e imprimir prueba" on that phone, for that printer, with "Girar 180°" selected.
3. **Every app print to the QLn sends `! U1 setvar "zpl.label_length" "<profile height>"` and `^LL<profile height>` immediately before the format**, in every media mode, including "Usar ajuste de impresora" (`PrinterSettings.kt:85,100`; `PrinterSettingsTest.kt:124-140`).
   - If photo 6 really shows ≈1-inch pages, that happened right after the app wrote 1218 dots.
   - That would mean the per-print setvar does not govern the physical page on that printer/stock. [INF 0.7, conditional on the photo reading]
4. **Two phones can hold different profiles for the same printer** (SharedPreferences `fmna_printer_settings`, key `<BT-ADDRESS>.<field>`, `PrinterSettingsStore.kt:8,26-37`).
   - Media setvars, `^MN`, `~SD` and `~TA` leak from one phone's job into another phone's "Usar ajuste de impresora" job.
   - Width, length, orientation and offsets do not leak, because every job re-sends them.
5. **Nothing in the app reads the sensor state.** The only two reads are `zpl.label_length` (Apply) and `ezpl.print_mode` (CORTE MANUAL).
   - Apply's read-back checks a value it wrote a few bytes earlier.
   - "Calibrar" reports success when the bytes are handed to Bluetooth (`BluetoothPrinterManager.kt:130`).
6. **M1–M7 and B1–B10: none fixed. M6 and M7 slightly changed by 4.24** (a second read-back, for print mode only). Section 5.
7. **4.22–4.27 did not change a single byte that a print or Apply/Calibrate puts on the wire.** `PrinterSettings.kt`, `ZplLabelBuilder.kt`, `ZplRasterEncoder.kt`, `PackageQrLayout.kt` and the layout files are untouched since `main`. Only additions:
   - 4.24: CORTE MANUAL (new bytes).
   - 4.22: the Oto FS flows.
   - 4.23: dialogs stay open after printing, so repeated taps print identical jobs.
   - 4.24–4.27 were committed today as one commit `4fc60ef "ara güncelleme"` (2026-12-10 12:16 +0300) [GIT].
8. **Minimal changes** are in section 8. Ranked by value for the white-stock problem:
   - a read-only "Leer ajustes de Zebra" button (no printer risk);
   - showing the active profile (media, size, 180°) in the print dialogs;
   - calibration that follows the selected media and reads the measured length back before `^JUS`;
   - dropping the per-print `zpl.label_length` (and per-print media setvars) for gap/mark;
   - a few millimetres of margin on carrier rasters.

---

## 1. Check of the lead's "What the app sends" section

| # | Lead's statement | Verdict | Evidence / correction |
|---|---|---|---|
| 1 | Every print = `mediaCommands()` + setvar `zpl.label_length` + one ZPL format with header `^XA ^PW ^LL ^LH0,0 ^PON\|^POI ^LT ^LS [~SD ^MD0] [^MN] [~TA]` | **Correct** | `PrinterSettings.kt:59-74,100`. Order inside the header is exactly that. Additions: (a) the QR label and the test label keep `^CI28`, inserted after the header (`:135-138,143`). (b) `^LT`/`^LS` carry the profile's offsets (not always 0). (c) The whole job is one Bluetooth write, UTF-8 (`BluetoothPrinterManager.kt:83-84,138`). (d) `^PQ` = copies (1–20) for shipping labels, always 1 for QR, bulk and test (`MainActivity.kt:901,1833,1905`; `ZplRasterEncoder.kt:9`). |
| 2 | `mediaCommands()` per profile: default → nothing; gap → `media.type=label`, `media.sense_mode=gap`; mark → `label`+`bar`; continuous → `media.type=journal` | **Correct** | `PrinterSettings.kt:77-82`; `PrinterSettingsTest.kt:90-98` (exact strings). |
| 3 | Default profile 812×1218, NORMAL, PRINTER_DEFAULT; user can choose 180° (`^POI`) | **Correct** | `PrinterSettings.kt:39-46`; store defaults `PrinterSettingsStore.kt:14-21`; spinner `PrinterSettingsPanel.kt:32,171`. Darkness and tear-off default to null (not sent). Offsets default to 0. |
| 4 | Shipping label = full-page 812×1218 bitmap as `^FO0,<row>^GFA` fields | **Correct** | Two fields at the default size: `^FO0,0^GFA,99960,99960,102,…` (rows 0–979) and `^FO0,980^GFA,24276,24276,102,…` (rows 980–1217) (`ZplRasterEncoder.kt:15-33`; `ZplRasterEncoderTest.kt:66-89`). The bitmap size follows the profile (`MainActivity.kt:1731,1799,1904`). |
| 5 | Box ID QR: one `^FO14,40^GFA` 784×784 graphic; version-1 QR, 27 dots/module, 4-module quiet zone, first black row y=148; ID text at y=840, height 160 | **Correct for a profile of exactly 812(–832)×1218 and a numeric ID** | Geometry: `PackageQrLayout.kt:36-55`; `PackageQrLayoutTest.kt:8-19` (812/1218/784/14/40/35/840/742/160). ECC M and quiet zone 4: `PackageQrLayout.kt:61-67`. Module count and size are not in the repo. They come from ZXing: 784/29 = 27 dots, padding (784−567)/2 = 108, so the symbol spans x 122–688, y 148–714. README:102 states 567×567 dots for 6-digit IDs, and `ZplLabelBuilderTest.kt:26-49` asserts 550–650. [INF 0.9] Caveats: (a) height h>1218 keeps 27-dot modules but moves the QR down by (h−1218)/2 (`:42,49`); width 832 moves it right by 10 dots. (b) Text height is 160 only for IDs of up to 6 digits, otherwise min(160, 742/len) (`:85-89`). (c) Wire form: `^FO14,40^GFA,76832,76832,98,<hex>^FS` then `^FO35,840^A0N,160,160^FB742,1,0,C^FD<id>^FS`. |
| 6 | "Aplicar e imprimir prueba" prints the same QR with ID `0000` (`PrinterSettingsPanel.kt:206`) | **Correct, with conditions** | It prints only if Apply's read-back succeeded (`:189-206`). It uses the **form** values, not the stored profile. It reuses the connection Apply just opened. No `^JUS` is in the test print itself. |
| 7 | "Aplicar a Zebra": media setvars, field-less `^XA…^XZ`, setvar `zpl.label_length`, getvar, then `^XA^JUS^XZ` | **Correct** | Fresh connection (`PrinterConnectionSession.kt:43`). Write 1 = `configurationZpl()` (`PrinterSettings.kt:88`). Write 2 = getvar (`PrinterLabelLength.kt:12`). Read with an 8 s watchdog (`BluetoothPrinterManager.kt:187`). Write 3 = `^XA\r\n^JUS\r\n^XZ\r\n` only if the reply equals the profile height exactly (`PrinterConnectionSession.kt:45-55`; `PrinterLabelLength.kt:15-20`). Note: the length setvar is **after** the format here, but **before** it in a print. "Usar ajuste" sends no media lines and no `^MN`. |
| 8 | "Calibrar etiquetas": always gap: `label`, `gap`, `~JC`, `^XA^JUS^XZ` in one write | **Correct** | `BluetoothPrinterManager.kt:124-132`, `PrinterSettings.kt:97`; `PrinterSettingsTest.kt:143-156`. Additions: it uses the **cached** connection if one is open (`sendTo` → `printTo`, `PrinterConnectionSession.kt:26-28,74-77`). It ignores the form, including unsaved edits and the spinner. On delivery it saves the stored profile with `media=GAP` and moves the spinner to "Separación" (`PrinterSettingsPanel.kt:235`). |
| 9 | 4.24 "Activar CORTE MANUAL": `^XA^MMT^XZ`, getvar `ezpl.print_mode`, `^XA^JUS^XZ`; added because a printer showed CORTADOR | **Correct** | `PrinterPrintMode.kt:10-11`; `PrinterConnectionSession.kt:36-39`; `PrinterConnectionSessionTest.kt:221-236`; README:222. Fresh connection. `^JUS` is sent only if the reply is "tear off" (case-insensitive). The profile is not touched. **Side effect:** that `^JUS` also persists whatever `media.*`, `^MN`, `zpl.label_length`, `~SD`, `~TA` the last job left in RAM. "^JUS saves the current settings" is HIGH in `ekler/07:30`. [INF 0.8] |
| 10 | README 4.21: real report Gap/Notch, label length 212 on 4×6; workaround: rewrite 1218 with "Aplicar" | **Correct, incomplete** | README:190,194. The 4.21 workaround is **also** the per-print setvar: "now written directly in Apply **and before every print**" (README:190). |

Lead's reading, point 1, cross-check against the QR the code emits. This is QR geometry, not code. [INF 0.7]

- In a version-1 symbol, rows 0–2 between the two top finders are:
  - col 7: separator;
  - col 8: format information;
  - cols 9–12: data;
  - col 13: separator.
- Timing patterns (row 6, col 6) do not occur in rows 0–2. Under `^PON` the column next to the right finder would be **data** (col 12), not timing. So the "timing pattern" argument against `^PON` does not hold as written.
- What does discriminate:
  - Which side the format column sits on: next to the left finder under `^PON`, next to the right finder under 180°.
  - The print order of the finder slices: under `^PON`, row 0 (full bar) is printed first.
- The code requests ECC level M (`PackageQrLayout.kt:65`). If the white-black-white column really is col 8 rows 0–2, then among the eight M masks only mask 0 has those three low format bits. That fits the lead's "M, mask 0". [INF 0.7]

## 2. Byte sequences (question 1)

Notation: every line ends in `\r\n` unless marked. `<hex>` is compressed ASCII-hex. The default profile is 812×1218, NORMAL, PRINTER_DEFAULT, darkness null, tear null, offsets 0. "Write" = one `OutputStream.write`+`flush` with a 60 s watchdog (`BluetoothPrinterManager.kt:177-184`). "Read" = up to 256 bytes until the closing quote or CR/LF, with an 8 s watchdog (`:186-191`; `PrinterLabelLength.kt:23-42`).

### 2.1 Shipping label (single, Oto FS auto label, bulk)

One write, on the cached connection if it is to the same address and `isConnected`; otherwise a new connection (15 s connect watchdog) (`PrinterConnectionSession.kt:71-99`). No read.

```
! U1 setvar "zpl.label_length" "1218"
^XA
^PW812
^LL1218
^LH0,0
^PON
^LT0
^LS0
^FO0,0^GFA,99960,99960,102,<hex rows 0–979>^FS
^FO0,980^GFA,24276,24276,102,<hex rows 980–1217>^FS
^PQ<copies 1–20; bulk always 1>
^XZ
```

The template header `^XA ^PW812 ^LL1218 ^LH0,0 ^LT0 ^LS0` (`ZplRasterEncoder.kt:22`) is replaced by `formatCommands()` (`PrinterSettings.kt:143`).

Bulk printing:

- The profile is captured once at batch start (`MainActivity.kt:1896`).
- There is one download → raster → write per label, sequentially.
- The batch stops at the first failure (`:1908`).

### 2.2 Box ID QR label (package QR modal, inventory "Imprimir etiqueta", Oto FS QR result)

One write. Built by `ZplLabelBuilder.qrLabel` (`ZplLabelBuilder.kt:14-34`) with `printer.settingsFor(device.address)` at tap time (`MainActivity.kt:978-980`).

```
! U1 setvar "zpl.label_length" "1218"
^XA
^PW812
^LL1218
^LH0,0
^PON
^LT0
^LS0
^CI28
^FO14,40^GFA,76832,76832,98,<hex>^FS
^FO35,840^A0N,160,160^FB742,1,0,C^FD<BoxID>^FS
^PQ1
^XZ                                   (no trailing CR/LF)
```

### 2.3 Settings-screen "Aplicar e imprimir prueba"

Three writes and one read on a **fresh** connection, then a fourth write on the same connection:

1. W1 = Apply's `configurationZpl()` (2.5).
2. W2 = getvar `zpl.label_length`.
3. R = the reply.
4. W3 = `^XA\r\n^JUS\r\n^XZ\r\n`, only if R equals the form height.
5. W4 = the 2.2 QR job with ID `0000`, built from the **form** settings (`PrinterSettingsPanel.kt:206`).

If R does not match, nothing more is sent. The panel shows "Zebra informa un largo de …; no se envió una etiqueta de prueba" (`:193-198`).

### 2.4 Printer screen "Test Etiketi" (the other test label)

One write. `ZplLabelBuilder.testLabel` → `warehouseLabel("QLN420-TEST", "BLUETOOTH-OK", <BT name>)` (`ZplLabelBuilder.kt:36-79`; `MainActivity.kt:2057-2063`). At 812×1218 the scale is 1 and left is 0:

```
! U1 setvar "zpl.label_length" "1218"
^XA
^PW812
^LL1218
^LH0,0
^PON
^LT0
^LS0
^CI28
^FO35,30^A0N,34,34^FB742,1,0,L^FDFMNA PLUS WAREHOUSE^FS
^FO35,80^GB742,2,2^FS
^FO35,110^A0N,30,30^FB742,1,0,L^FDKutu / FMNA Kodu^FS
^FO35,150^A0N,52,52^FB742,1,0,L^FDQLN420-TEST^FS
^FO35,225^BY3,2,105^BCN,105,Y,N,N^FDQLN420-TEST^FS
^FO35,365^A0N,s,s^FB742,1,0,L^FDMusteri: <BT name>^FS      (s = min(24, 742/len))
^FO35,405^A0N,22,22^FB742,1,0,L^FDTracking: BLUETOOTH-OK^FS
^PQ1
^XZ
```

All content is in the top ≈430 dots. On a 1-inch page only the title, the rule and part of "Kutu / FMNA Kodu" would fit. [INF]

### 2.5 "Aplicar a Zebra"

Fresh connection (`PrinterConnectionSession.kt:43`). W1 (UTF-8), W2 (ASCII), R, then W3 only on an exact match:

```
W1  [media lines, see table]
    ^XA
    ^PW812
    ^LL1218
    ^LH0,0
    ^PON
    ^LT0
    ^LS0
    [~SDnn
    ^MD0]
    [^MNY|^MNM|^MNN]
    [~TAnnn]
    ^XZ
    ! U1 setvar "zpl.label_length" "1218"
W2  ! U1 getvar "zpl.label_length"
R   "1218"            (also accepted: 1218<CR/LF>)
W3  ^XA
    ^JUS
    ^XZ
```

On a mismatch, invalid reply or timeout:

- The socket is closed. There is no `^JUS` and no retry (`:56-59`).
- The phone profile is not saved (`BluetoothPrinterManager.kt:92-95`; `PrinterProfiles.kt:34-43`).
- The printer has already executed W1. [CODE; persistence of the effect: INF]

### 2.6 "Calibrar etiquetas"

One write, the same for every stored media type and every orientation. It uses the cached connection if one is open.

```
! U1 setvar "media.type" "label"
! U1 setvar "media.sense_mode" "gap"
~JC
^XA
^JUS
^XZ
```

There is no read. Success means the bytes were delivered (`BluetoothPrinterManager.kt:130` comment).

### 2.7 "Activar CORTE MANUAL" (4.24)

Fresh connection:

```
W1  ^XA
    ^MMT
    ^XZ
W2  ! U1 getvar "ezpl.print_mode"
R   "tear off"        (anything else → PrinterPrintModeMismatch, no save)
W3  ^XA
    ^JUS
    ^XZ
```

### 2.8 Variants by media choice and orientation

Applies to 2.1–2.5. Calibrar (2.6) and CORTE MANUAL (2.7) do not vary.

| Profile media ("Tipo de papel") | Lines before `^XA` in a print | Header addition | Apply W1 |
|---|---|---|---|
| Usar ajuste de impresora | `! U1 setvar "zpl.label_length" "<h>"` only | none | no media lines, no `^MN` |
| Separación entre etiquetas (GAP) | `! U1 setvar "media.type" "label"`, `! U1 setvar "media.sense_mode" "gap"`, then the length setvar | `^MNY` after `^LS` (after `~SD/^MD0` if set, before `~TA`) | media lines + `^MNY` |
| Marca negra (MARK) | `"label"`, `"bar"`, length setvar | `^MNM` | media lines + `^MNM` |
| Continuo | `! U1 setvar "media.type" "journal"`, length setvar | `^MNN` | `journal` + `^MNN` |
| Girar 180° | unchanged | `^POI` replaces `^PON`; nothing else changes (the bitmap is not rotated by the app) | `^POI` |

The length setvar and `^LL` are always sent, in every media mode (`PrinterSettingsTest.kt:124-140` iterates over all four modes).

### 2.9 Which operations end with `^JUS`

| Operation | `^JUS` | When |
|---|---|---|
| Aplicar a Zebra | yes | after an exact length read-back |
| Aplicar e imprimir prueba | yes (the Apply part) | before the test QR |
| Calibrar etiquetas | yes | in the same write, right after `~JC` |
| Activar CORTE MANUAL | yes | after reading "tear off" |
| Shipping, QR, bulk, Test Etiketi | **never** | `PrinterSettingsTest.kt:111-121` asserts no `^JUS`/`~JC` in prints |

## 3. Where the settings come from (question 2)

### 3.1 Storage

| What | Where | Key |
|---|---|---|
| Per-printer profile | SharedPreferences `fmna_printer_settings` (`PrinterSettingsStore.kt:8`) | `<BT ADDRESS UPPERCASE>.width/.height/.orientation/.media/.top/.shift` always; `.darkness`/`.tear` only when set (`:26-37`) |
| Selected printer | SharedPreferences `fmna_printer`, `selected_address`, fallback `last_address` (`BluetoothPrinterManager.kt:19,31-37,56`) | — |
| Display unit | SharedPreferences `fmna_printer_display`, `unit` (`PrinterSettingsPanel.kt:22-23,138`) | — |
| In-flight Apply | memory, `PrinterProfiles.pending` (`PrinterProfiles.kt:18,21-30`) | visible to every print until Apply finishes |

- A missing key gives the defaults. An unreadable value (for example a bad enum) gives a full default profile (`PrinterSettingsStore.kt:12-23`).
- `android:allowBackup="true"` (`AndroidManifest.xml:15`). A phone restored from a Google backup may arrive with an old profile. [INF 0.6]

### 3.2 What each control changes

| Control | Effect on the wire | Saved when |
|---|---|---|
| Printer spinner (printer screen and every print dialog) | none; sets `selected_address`, the default printer of all dialogs (`MainActivity.kt:1694-1696`) | immediately |
| Bağlan / Conectar | none; opens a fresh socket (`BluetoothPrinterManager.kt:51-60`) | `last_address` |
| Bağlantıyı Kes | closes the socket (`:154`) | — |
| Unidades | display only | immediately |
| Ancho / Alto | `^PW` / `^LL` / `zpl.label_length` in every job; raster and QR geometry | on a successful Apply |
| "Medida 4 × 6 pulgadas" | fills 812/1218 into the fields; nothing sent (`PrinterSettingsPanel.kt:64-71`) | — |
| Orientación | `^PON`/`^POI` in every job; shipping-label preview rotated | on a successful Apply |
| Intensidad | blank → nothing; n → `~SDnn ^MD0` in every job | on a successful Apply |
| Tipo de papel | see 2.8 | on a successful Apply (or GAP via Calibrar) |
| Desplazamiento vertical / horizontal | `^LT` / `^LS` in every job; blank is rejected | on a successful Apply |
| Posición de corte manual | blank → nothing; n → `~TA` in every job | on a successful Apply |
| Aplicar a Zebra / Aplicar e imprimir prueba | 2.5 / 2.3 | the profile is saved only after the exact read-back |
| Calibrar etiquetas | 2.6 | stored profile `media` → GAP on delivery; nothing else changes, and form edits are not saved |
| Activar CORTE MANUAL | 2.7 | profile untouched |
| Test Etiketi | 2.4 with the stored profile | — |

"Calibrar" never updates the stored height from the measured length, and it never reads it.

### 3.3 A phone that never opened the settings screen

It has no keys, so it uses the defaults. It sends exactly the 2.1 and 2.2 sequences:

- the length setvar for 1218;
- `^PW812 ^LL1218 ^LH0,0 ^PON ^LT0 ^LS0`;
- no media setvars, no `^MN`, no `~SD`, no `~TA`.

Opening the screen alone saves nothing. `bind()` only reads (`PrinterSettingsPanel.kt:147-165`).

### 3.4 Two phones, one printer

They can hold different profiles: the store is local to each phone. Each job carries the sending phone's own values. Example: phone A is GAP/1218/NORMAL; phone B is "Usar ajuste"/1218/INVERTED; phone C is MARK/1199.

| Job | Sent | Left in printer RAM afterwards [INF] |
|---|---|---|
| A prints | `label`/`gap`, length 1218, `^MNY`, `^PON` | gap sensing, `^MNY`, length 1218 |
| B prints | length 1218, `^POI`, no media | **still gap/`^MNY` from A**; B's label is inverted |
| C prints | `label`/`bar`, length 1199, `^MNM`, `^PON` | bar sensing, `^MNM`, length 1199 |
| B prints | length 1218, `^POI` | **bar/`^MNM` from C**, now on white stock |

- Values that leak between phones: `media.type`, `media.sense_mode`, `^MN`, `~SD`, `~TA`. Only phones that set them send them.
- Values that never leak: `^PW`, `^LL`, `zpl.label_length`, `^PO`, `^LH`, `^LT`, `^LS`. Every job resends them.
- Any `^JUS` makes the current mix permanent: Apply, Calibrar, or CORTE MANUAL from any phone.

## 4. Photo 6: `^POI` (question 3)

- **Source.** The only emitter is `PrinterSettings.kt:61`: `append(if (orientation == PrintOrientation.NORMAL) "^PON\r\n" else "^POI\r\n")`.
  - `rg "POI|\^PO"` finds no other emitter.
  - The templates contain no `^PO`: `ZplLabelBuilder.kt:21-33,58-75`, `ZplRasterEncoder.kt:22`.
  - A template `^PO` would be validated and dropped, not retained (`PrinterSettings.kt:133`; only `^CI` is retained, `:135-138`).
  - The printer's saved orientation cannot leak into an app job, because every job sends `^PON` or `^POI` explicitly. [CODE; ZPL override semantics INF 0.9]
- **The QR goes through the rewrite.** Every QR path calls `printer.printTo(device, qrLabel(...), settings)` (`MainActivity.kt:980`; `PrinterSettingsPanel.kt:206`). That runs `settings.printCommands(zpl)` (`BluetoothPrinterManager.kt:83`), which runs `decorate(zpl)` (`PrinterSettings.kt:100,107-143`). Test: `PrinterSettingsTest.kt:186-197` decorates `qrLabel("109983", 4)` with INVERTED and asserts `"^POI\r\n^LT-10\r\n"`, one `^PW`, one `^LL`, and a byte-identical body.
- **How a profile becomes INVERTED.** Only via `readSettings()` (`PrinterSettingsPanel.kt:171`) → `configure()` → `PrinterProfiles.finish(success)`. So "Aplicar a Zebra" or "Aplicar e imprimir prueba" must have succeeded, including an exact length read-back, on that phone, for printer B, with "Girar 180°" selected.
  - While such an Apply is in flight, prints already use it (`PrinterProfiles.kt:23`).
  - Calibrar preserves the orientation (`BluetoothPrinterManager.kt:125`).
  - A failed Apply reverts the profile.
- **What the operator can see**:
  - Impresora → that printer → "Orientación: Girar 180°" (`PrinterSettingsPanel.kt:156`).
  - Shipping-label preview: the image is shown upside down (`MainActivity.kt:1780,1792`).
  - Android "Sistem Yazdır" PDF: rotated (`QrPrintDocumentAdapter.kt:64`).
  - **QR modal: nothing.** The preview is the bare QR bitmap, not rotated, and the profile is not shown (`MainActivity.kt:899-901,927-932,962-963`).
  - Test Etiketi: nothing on the phone.
- **Three identical strips.** Since 4.23 the QR modal stays open after a successful send and re-enables "Zebra ile Yazdır" (`MainActivity.kt:980-987`; README:218). Three taps give three identical one-copy jobs. Three presses of "Aplicar e imprimir prueba" would give the same result, plus three `^JUS`. [CODE; which one happened is unknown]
- **Length sent with it.** Whichever path printed the strips, the job began with `! U1 setvar "zpl.label_length" "<h>"` and `^LL<h>`. If it was the test button, the printer had **just answered** `zpl.label_length` = h before the QR was sent (`PrinterConnectionSession.kt:45-55`).

## 5. M1–M7 and B1–B10 against 4.27

### 5.1 M items (app's share in the media problem)

| # | 2026-12-08 finding (main 4.21) | Current location | Status |
|---|---|---|---|
| M1 | Default "Usar ajuste" sends no sensor command; the app neither notices nor warns | `PrinterSettings.kt:43,65,78`; store default `PrinterSettingsStore.kt:18` | **Unchanged** |
| M2 | Profile per phone; media setvars + `^MN` re-sent in every print | `PrinterSettingsStore.kt:8`; `PrinterSettings.kt:64-69,77-82,100` | **Unchanged** |
| M3 | Calibrar ignores the selected type, always gap, saves, flips the profile to GAP | `BluetoothPrinterManager.kt:124-132` (was `:110-117`); `PrinterSettingsPanel.kt:224-246`, spinner forced at `:235`; helper text `:119-125` | **Unchanged** (lines moved by +14 because `enableTearOff` was inserted) |
| M4 | Every print writes `zpl.label_length` = profile height; only a 4×6 preset | `PrinterSettings.kt:85,100`; preset `PrinterSettingsPanel.kt:64-71` | **Unchanged** |
| M5 | Raster = profile size, zero vertical margin; Box ID 10 dots from the bottom | `LabelLayout.kt:32-51`; `LabelBoxIdOverlay.kt:20-26`; `LabelLayoutTest.kt:12-18` (top 0, 1218); `LabelBoxIdOverlayTest` (bottom 1208) | **Unchanged** |
| M6 | No status read; "sent" shown as success | success toasts `MainActivity.kt:986,1839`; counter `:1836` | **Unchanged for prints.** 4.24 added one more read (`ezpl.print_mode`), used only by CORTE MANUAL |
| M7 | Real settings not shown; "Usar ajuste" is not a reset; "Largo verificado" is a self-echo; procedure only in the Turkish README | `PrinterSettingsPanel.kt:215-217`; `PrinterConnectionSession.kt:45-55` | **Unchanged.** 4.24 added "CORTE MANUAL verificado" (`:259-261`). It reads a printer-side value, but persists unrelated RAM state with `^JUS` (1 #9) |

### 5.2 B items ("printer sometimes misbehaves")

| # | Finding | Current location | Status |
|---|---|---|---|
| B1 | Socket kept indefinitely; liveness = `isConnected` | reuse `PrinterConnectionSession.kt:74-77`; `BluetoothPrinterManager.kt:165-166` | **Unchanged.** Apply and CORTE MANUAL force a fresh socket; Calibrar, prints and tests do not |
| B2 | Rotation recreates the Activity; `onDestroy` shuts the printer down mid-write | `MainActivity.kt:2144-2150` (`printer.shutdown()` at 2149, unconditional); `AndroidManifest.xml:38-46` (no `configChanges`/`screenOrientation`) | **Unchanged** (`isChangingConfigurations` is used only for the Auto FS state at `:785`) |
| B3 | Bulk stops at the first error; no record, no resume | `MainActivity.kt:1895-1913` (stop at 1908) | **Unchanged** |
| B4 | Raw Turkish/English errors in a SHORT toast | `showError` `MainActivity.kt:2075-2080`; `toast` `:2083`; messages `PrinterConnectionSession.kt:107-109`, `BluetoothPrinterManager.kt:178` | **Unchanged.** Panel and CORTE MANUAL messages are bilingual |
| B5 | Conectar/Apply close and reopen with no wait or retry | `PrinterConnectionSession.kt:71-99` (`disconnect()` at 80, then `create()` at 81) | **Unchanged.** CORTE MANUAL now follows the same pattern |
| B6 | 60 s write watchdog | `BluetoothPrinterManager.kt:179` | **Unchanged** |
| B7 | Connection never closed when idle; the QLn accepts one phone at a time | no idle close anywhere | **Unchanged** |
| B8 | (4.23 branch) dialog stays open after success, no "printed" state | label `MainActivity.kt:1835-1840`; QR `:980-987` | **Unchanged, now part of 4.27.** Both dialogs stay open |
| B9 | Bluetooth off reported as "pair first" | `BluetoothPrinterManager.kt:46`; QR `MainActivity.kt:952,970-973`; label `:1710-1716`; bulk `:1885-1890`; spinner prompt `:1685` | **Unchanged.** The Oto FS variants re-list devices and request permission on tap (`:990-999,1842-1852`); that is a permission fix, not an adapter-off fix |
| B10 | Disconnect/logout/printer change closes the socket right after the write returns | `MainActivity.kt:2051,2071`; `BluetoothPrinterManager.kt:154`; `PrinterConnectionSession.kt:80,114-117` | **Unchanged** |

### 5.3 What 4.22–4.27 changed in the print path

`git diff main..HEAD -- app/src/main` [GIT]:

| File | Change | Wire effect |
|---|---|---|
| `PrinterPrintMode.kt` (new, 4.24) | `TEAR_OFF`, `QUERY`, `verifyTearOff` | new operation 2.7 |
| `PrinterConnectionSession.kt` | `configureTo` refactored into `configureAndVerifyTo` (`:41-60`); `enableTearOffTo` (`:36-39`) | Apply bytes unchanged (`PrinterConnectionSessionTest.kt:166-181` still expects `[configurationZpl, QUERY, SAVE]`) |
| `BluetoothPrinterManager.kt` | `enableTearOff` (`:110-122`) | — |
| `PrinterSettingsPanel.kt` | "Modo de impresión" block + button + message (`:76-93,248-278`); button locked while sending (`:285`) | — |
| `MainActivity.kt` (4.22–4.23) | Oto FS auto-label preview (`prepareLabelPrintDialog(job, onClosed, onFailed)`, `:1721-1747`); QR modal `notice`/`onClosed`, re-list on tap (`:890-1000`); both dialogs stay open after success; printer button blocked while an intake is busy (`:388`) | none; payload and settings selection unchanged |
| `MainActivity.kt` (4.25–4.27) | form simplification only | none |

Unchanged since `main`: `PrinterSettings.kt`, `PrinterSettingsStore.kt`, `PrinterProfiles.kt`, `PrinterLabelLength.kt`, `ZplLabelBuilder.kt`, `ZplRasterEncoder.kt`, `PackageQrLayout.kt`, `QrCodeGenerator.kt`, `LabelLayout.kt`, `LabelRasterizer.kt`, `LabelBoxIdOverlay.kt` (not in the diff stat).

Dead print code (unchanged):

- `WarehouseActivity` is not in the manifest (README:3 says so too).
- `BluetoothPrinterManager.print()` (`:69-77`) and `reconnectLast()` (`:62-67`) have no callers.

## 6. Unit tests as ground truth (question 5)

There are 173 `@Test` in `app/src/test` (164 on 4.23, plus 6 in `PrinterConnectionSessionTest` and 3 in `PrinterPrintModeTest`). The expected strings:

| Test | Asserted |
|---|---|
| `PrinterSettingsTest.kt:66-70` | default header = `"^PW812\r\n^LL1218\r\n^LH0,0\r\n^PON\r\n^LT0\r\n^LS0\r\n"`; no `~SD`, `^MD`, `^MN`, `~TA` |
| `:72-80` | `PrinterSettings(609,1015,7,INVERTED,GAP,-18,12,-8)` → `"^PW609\r\n^LL1015\r\n^LH0,0\r\n^POI\r\n^LT12\r\n^LS-8\r\n~SD07\r\n^MD0\r\n^MNY\r\n~TA-018\r\n"`; `~SD30\r\n^MD0`; `~TA000/007/-007/120/-120` |
| `:82-87` | GAP→`^MNY`, MARK→`^MNM`, CONTINUOUS→`^MNN` |
| `:89-98` | `mediaCommands()`: `""`; `"! U1 setvar \"media.type\" \"label\"\r\n! U1 setvar \"media.sense_mode\" \"gap\"\r\n"`; same with `"bar"`; `"! U1 setvar \"media.type\" \"journal\"\r\n"` |
| `:100-108` | `configurationZpl()` starts with `mediaCommands() + "^XA\r\n"` and ends with `"^XZ\r\n" + labelLengthCommand()`; contains no `^FO ^FD ^GF ^PQ ^JUS ~JC` |
| `:110-121` | for **all four** modes `printCommands(x) == mediaCommands() + labelLengthCommand() + decorate(x)`; no `~JC`, no `^JUS` |
| `:123-140` | `"! U1 setvar \"zpl.label_length\" \"1218\"\r\n"` exactly once, before `^XA`, for **all four** modes including PRINTER_DEFAULT; Apply ends with it; calibration never contains it |
| `:142-156` | calibration = `"! U1 setvar \"media.type\" \"label\"\r\n! U1 setvar \"media.sense_mode\" \"gap|bar\"\r\n~JC\r\n^XA\r\n^JUS\r\n^XZ\r\n"`; no `^LL ^PW ^FO ^FD ^GF ^PQ ~JA ~SD ~TA` (MARK is tested but unreachable from the UI) |
| `:158-165` | calibration throws for PRINTER_DEFAULT and CONTINUOUS |
| `:167-176` | `decorate` output = `"^XA\r\n" + formatCommands() + "^CI28\r\n" + body`, with the body byte-identical |
| `:178-183` | template `~SD ^MD ^MN ~TA` are not inherited; `^LT0\r\n^LS0\r\n` present |
| `:185-197` | QR and raster with INVERTED, top −10 → contain `"^POI\r\n^LT-10\r\n"`, one `^PW`, one `^LL` |
| `ZplRasterEncoderTest.kt:66-89` | 812×1218: 2 fields, 102 B/row, 124,236 bytes; pre-decoration header `"^PW812\r\n^LL1218\r\n^LH0,0\r\n^LT0\r\n^LS0\r\n"` |
| `ZplRasterEncoderTest.kt:91-98` | ends with `"^PQ1\r\n^XZ\r\n"` / `"^PQ20\r\n^XZ\r\n"` |
| `ZplLabelBuilderTest.kt:26-49,52-71,90-103` | QR black 550–650 dots, ≥4-module quiet zone; `^PW812`, `^LL1218`; Box ID font ≥140 below the QR; no `^BQ`; `^LH0,0 ^LT0 ^LS0` before the first `^FO`; `^PQ` clamped 1–20 |
| `PackageQrLayoutTest.kt:8-19` | 812/1218/784/14/40/35/840/742/160 |
| `PrinterConnectionSessionTest.kt:15-30` | consecutive labels reuse one connection (one `connect()`) |
| `:166-181,183-193` | Apply: fresh connection even for the same address; writes `[configurationZpl, QUERY, SAVE]`; read after 2 writes |
| `:195-219` | reply `"212"` → `PrinterLabelLengthMismatch`, writes `[configurationZpl, QUERY]` only; timeout → no SAVE |
| `:221-236` | CORTE MANUAL writes `"^XA\r\n^MMT\r\n^XZ\r\n"`, `"! U1 getvar \"ezpl.print_mode\"\r\n"`, `"^XA\r\n^JUS\r\n^XZ\r\n"` |
| `:238-308` | "cutter", `"?"`, timeout, write failure, failed save, shutdown during read → no SAVE, no retry |
| `PrinterLabelLengthTest.kt:16-22` | `"212"` vs 1218 is a mismatch (the 4.21 field value is encoded as a test) |
| `PrinterPrintModeTest.kt:9-31` | accepts `"tear off"` in quoted and CR/LF forms; rejects cutter, peel off, rewind |

Not asserted anywhere:

- the panel's calibrate → GAP forcing and spinner flip (UI, untested);
- any printer behaviour;
- any full-job golden string;
- Android raster output (`LabelRasterizer` has no tests).

## 7. README statements, 4.7–4.27 (question 6)

Translated from Turkish. The line number is the README line.

### 7.1 Observations on a real printer

| Ver. | Line | Statement (English) |
|---|---|---|
| 4.21 | 190 | "On a real QLn420 configuration report, with Gap/Notch selected, a ZPL Label Length of 212 dots was seen; the 4×6 label in use is 1218 dots at the app's 203 dpi scale." |
| 4.21 | 194 | "The CPCL 'Height 65535' field in the report must not be interpreted as the same field as this ZPL length." (implies a report with Height 65535 was seen; printer A shows the same today) |
| 4.24 | 222 | "[Sends] `^XA^MMT^XZ` … to a QLn420 whose CUTTER [CORTADOR] mode cannot be changed from the screen, without needing a computer." |
| 4.15 | 146 | "The roughly one-minute delay reported on the phone was not measured live." (user report, not a printer test) |

No README line records a physical test result after a change.

### 7.2 Explicitly not verified on a real printer

| Ver. | Line | Statement (English) |
|---|---|---|
| — | 27 | "Completion of the transfer is not confirmation of physical printing. No automatic reprint on interruption." |
| — | 33 | "Connection and single-label printing must be verified separately on a real Zebra." |
| — | 50 | "Real package creation, duplicate save and Bluetooth printing were not tried on the live system during this change." |
| 4.3 | 72 | "On a real device, choose between two Zebras and reopen the app; check selection and physical alignment with package QR, single and several consecutive carrier labels." (instruction; no result recorded) |
| 4.7 | 92 | "The actual print start time must be measured separately on the phone/printer; the first connection and the printer waking from sleep may add time." |
| 4.9 | 104 | "Physical print size and readability must be verified separately on a real Zebra." |
| 4.10 | 108 | "…the screen does not claim to show values read from the printer." |
| 4.10 | 114 | "Completion of the Bluetooth write is not a device response that the printer read and accepted the setting; darkness, sensor and alignment must be verified separately on a real QLn420." |
| 4.12 | 130 | "Physical printing on a real Zebra was not tried during this work." |
| 4.16 | 154 | "Printing and barcode reading must be tried separately on a real QLn420." |
| 4.19 | 178 | "No live trial was done on a real phone/Zebra." |
| 4.20 | 184 | "The on-screen result states that the command was sent; no physical completion response is read from the printer." |
| 4.20 | 186 | "Command order and the absence of calibration in normal prints are checked by unit tests; the physical result must be verified separately on a real QLn420." |
| 4.21 | 194 | "The verified length is not proof that the sensor sees the physical gap. After Apply, FEED should advance one label; then take one test print. If FEED still advances wrongly, the media path and sensor must be inspected separately. Calibration stores the length the sensor re-measured; if a wrong value such as 212 appears again, rewrite the real size with Apply." |
| 4.21 | 196 | "The physical printer result must be verified separately." |
| 4.22 | 208 | "The physical phone/camera and Zebra printing must be tried separately in the field. Tests do not buy real package or carrier labels." |
| 4.23 | 218 | "Bluetooth sending does not verify physical paper output." |
| 4.24 | 226 | "Verification covers the active mode the printer reports; it does not measure physical FEED alignment or persistence after a restart. … It is not claimed that a sensor or mechanical problem is solved by this change." |

### 7.3 Stated reason for each print-related change

| Ver. | Lines | Change | Stated reason (English) |
|---|---|---|---|
| 4.3 (context) | 70 | Every job resets origin and shifts | "Every ZPL job resets the origin and horizontal/vertical shift values. **The paper sensor and printer calibration are not changed.**" (original design; reversed by 4.10 and 4.21) |
| 4.7 | 86-92 | Reuse the Bluetooth connection; no auto-retry; ASCII-hex compression; field split at 99,999 bytes | Faster print start. "To prevent the risk of a duplicate label, no automatic reprint is done if sending is interrupted" (88). The field limit follows the ZPL guide (90). |
| 4.9 | 100-104 | QR as a full-dot graphic, 784×784 | About 2.7× the old 10 dots/module print (102). "Without depending on the printer's native barcode magnification setting" (104). |
| 4.10 | 106-114 | Settings screen; profile per BT address; settings re-sent in every job; media SGD before ZPL | "Later QR, carrier, bulk and test prints re-send the selected printer's settings in every job; **they are also applied to a printer that was turned back on**" (110). "For gap/mark the physical sensor may determine the label length; on continuous paper ^LL determines it. **No automatic calibration or flash save on each print**" (112). |
| 4.12 | 124-128 | Rotate landscape sources 90° | Sideways DHL labels should use the 4×6 area vertically (126). |
| 4.14 | 136-138 | Test QR shows `0000` | none given |
| 4.15 | 140-146 | Separate network queue for labels | Removes a queue wait found in code; ~1 min delay reported on phones (146). |
| 4.16 | 148-152 | Box ID text at bottom-right of carrier labels | "This request updates the 4.3 decision to remove the Box ID" (152). |
| 4.18 | 168-170 | FS/Box ID badges in the preview | UI only; "the print image and ZPL do not change" (170). |
| 4.20 | 180-186 | "Calibrar etiquetas" (gap only) | Zebra QLn calibration guideline (186). "This button is not for black-mark or continuous paper" (182). No `^LL` or test label afterwards "that would change the measured length" (184). |
| 4.21 | 188-196 | `zpl.label_length` setvar in Apply **and before every print**; Apply read-back + conditional `^JUS` | Field observation of 212 (190). "The previous version sent only ^LL; this command's default length mode does not cover gap/black-mark paper" (190). |
| 4.22 | 198-210 | Oto FS auto-label opens in the Zebra preview | feature; no ZPL change |
| 4.23 | 218 | Preview and QR dialogs stay open after a successful send | "If the paper ran out, the user can refill it and press Print again" (218). |
| 4.24 | 220-226 | "Activar CORTE MANUAL" | A QLn420 stuck in CUTTER mode that the screen cannot change (222). Save only after reading "tear off" (224). |
| 4.25–4.27 | 5-17 | Form simplification | "The 4.24 printer settings are also in this version" (17). No print change. |

Documentation drift:

- README:110 says "Apply & print test" prints QR `123456` and that the profile is saved "if sending succeeds". 4.14 changed the test to `0000`, and 4.21 made saving conditional on verification.
- README:112 "no flash save on each print" sits next to the 4.21 per-print `zpl.label_length` setvar. Its persistence on V68 is unknown (`ekler/05:135`).

## 8. Minimal changes (question 7). Described only; nothing was edited

Ordered by value for "switch a printer to white gap stock reliably and see what happened from the phone".

### 8.1 Read-only "Leer ajustes de Zebra" (diagnosis first)

- **What.** A button on the printer screen opens a fresh connection and sends one `! U1 getvar "<name>"` per value, each followed by `readSgdValue()`. It shows the raw replies next to the phone's stored profile.
  - Values: `ezpl.media_type`, `media.type`, `media.sense_mode`, `zpl.label_length` (also in mm), `ezpl.print_mode`, firmware (`appl.name`).
  - Optional: `ezpl.head_close_action`, `ezpl.power_up_action`, `ezpl.label_length_max`.
  - It highlights a mismatch with the phone's "Tipo de papel" and size.
  - No setvar and no `^JUS`.
- **Files.**
  - `PrinterConnectionSession.kt`: a `readSgd(address, names)` built like `configureAndVerifyTo` but without writes or a save.
  - `BluetoothPrinterManager.kt`: an executor wrapper like `enableTearOff`.
  - `PrinterSettingsPanel.kt`: button + TextView.
  - `PrinterConnectionSessionTest.kt`: fake replies.
  - `PrinterLabelLength.readValue` already bounds and frames quoted replies, including `"gap/notch"` and `"?"`.
- **Risk.** Low (read-only). Abort on the first timeout: 8 s per value, and a printer in an error state may not answer.
- **Real printer needed?** Yes, once, to confirm the variable names and reply framing on V68. `appl.name` as the firmware variable is unverified here (0.75). Ask the docs lane.

### 8.2 Show the active profile in every print dialog

- **What.** One line under the printer spinner in the QR modal and the label dialog, for example "4 × 6 in · Separación entre etiquetas · **Girar 180°**", from `settingsFor(device.address)`. Update it when the spinner changes.
- **Files.** `MainActivity.kt` (QR modal around `:962-963`, label dialog around `:1820`). Labels through `words()`.
- **Risk.** None. **Real printer needed?** No. It would have made photo 6's `^POI` visible to the operator.

### 8.3 Calibration that follows the selected media type, with read-back before saving

- **What.**
  - `calibrateLabels()` reads `MediaTracking.entries[mediaChoice.selectedItemPosition]`.
  - It accepts GAP or MARK (`calibrationZpl()` already supports both, `PrinterSettings.kt:91-98`, tested `:142-156`). It refuses "Usar ajuste" and "Continuo" with a message, and does not force the spinner (`PrinterSettingsPanel.kt:235`).
  - `calibrateGapLabels` becomes `calibrate(printer, media)` (`BluetoothPrinterManager.kt:124-132`).
  - Second step, split the single write:
    1. fresh connection;
    2. `media.*` + `~JC`;
    3. getvar `zpl.label_length` with a longer timeout (calibration feeds several labels);
    4. show "Zebra midió X mm";
    5. send `^XA^JUS^XZ` only if X is plausible for the profile height (e.g. ±5 %); otherwise do not save and say so;
    6. drop the socket afterwards, because the message asks for a power cycle (fixes the stale-socket half of B1 after calibration).
  - This reuses `configureAndVerifyTo` with a tolerance verifier.
- **Files.** `PrinterSettingsPanel.kt`, `BluetoothPrinterManager.kt`, `PrinterConnectionSession.kt`, `PrinterSettings.kt` (split `calibrationZpl` into calibrate and save), tests.
- **Risk.**
  - Choosing GAP/MARK from the spinner: low.
  - Read-back timing: medium. It is unknown whether the getvar is answered during or after `~JC` motion.
  - Black-mark calibration with `~JC` on QLn: untested.
- **Real printer needed?** Yes.

### 8.4 Stop overwriting the calibrated length on every print

- **What.** In `printCommands()` (`PrinterSettings.kt:100`), send `labelLengthCommand()` only when `media == CONTINUOUS`. For GAP, MARK and "Usar ajuste", the printer's calibrated length stands.
  - Keep the explicit length write in Apply as the deliberate fallback ("set the length without calibrating", `ekler/05:49,133`).
  - The `^LL` in the header can stay. On V68 gap/mark it does not override the media length (`ekler/07:19`); on continuous it is the length.
- **Files.** `PrinterSettings.kt`; `PrinterSettingsTest.kt:110-121,123-140` must be rewritten because they lock in the current behaviour.
- **Risk.** Medium. A printer currently "held" at 1218 by the forced setvar (e.g. one that mis-measures 212) would print short pages until it is calibrated. Ship it together with 8.1 and 8.3 so that state is visible and fixable.
- **Real printer needed?** Yes: compare FEED and print on gap stock with and without the setvar (`ekler/05:209`).

### 8.5 Stop re-sending media setvars and `^MN` on every print

- **What.**
  - `printCommands()` drops `mediaCommands()`.
  - `decorate()` uses a header variant without `^MN` (for example `formatCommands(includeMedia = false)`). `configurationZpl()` keeps the full header.
  - Media is then set only by Apply and Calibrar, and saved with `^JUS`. This ends phone-against-phone flipping (3.4, M2) and makes the printer the single owner of its media state.
- **Files.** `PrinterSettings.kt`; tests `PrinterSettingsTest.kt:110-121,178-183`.
- **Risk.** Medium (behaviour change). A phone can no longer "repair" a printer by printing; an explicit Apply is needed. README:110's rationale ("applied to a printer that was turned back on") no longer holds unless the media state is saved.
- **Real printer needed?** Yes, to confirm that `media.sense_mode` and `^MN` survive a power cycle after `^JUS` (`ekler/05:100-103`).

### 8.6 Carrier raster a few millimetres shorter than the label

- **What.**
  - Keep the bitmap at the profile size. The size checks at `MainActivity.kt:1793,1832` stay valid.
  - Fit the source into `height − 2·m`, offset down by `m`, with m ≈ 12–16 dots (1.5–2 mm). That is a `margin` parameter in `LabelLayout.fit` (`LabelLayout.kt:32-51`), passed from `LabelRasterizer.fitMatrix` (`LabelRasterizer.kt:47-52`).
  - Move the Box ID up by `m` (`LabelBoxIdOverlay.kt:23`).
  - The white rows compress to `,` so transfer cost is nil.
  - The QR label already has 40 dots of top margin and ≥218 dots of bottom margin at 1218 (`PackageQrLayout.kt:16-21`). No change is needed there.
- **Files.** `LabelLayout.kt`, `LabelRasterizer.kt`, `LabelBoxIdOverlay.kt`; tests `LabelLayoutTest.kt:12-27` and `LabelBoxIdOverlayTest` (bottom 1208).
- **Risk.** Low. The carrier artwork shrinks by about 2–3 %, so 1D module widths shrink by the same factor; scaling is already fractional.
- **Real printer needed?** One print and a barcode scan.

### 8.7 Smaller items the code suggests

| Change | Files | Risk | Printer? |
|---|---|---|---|
| "100 × 150 mm" preset next to 4×6 (1199 vs 1218 dots) | `PrinterSettingsPanel.kt:64-71` | none | no |
| CORTE MANUAL: read `ezpl.media_type`/`zpl.label_length` before its `^JUS`, or warn that `^JUS` saves the current media state too | `PrinterConnectionSession.kt:36-39`, panel text | low | yes |
| Apply failure text: say that the printer may already have the new settings (B-item F11 in `ekler/03`) | `PrinterSettingsPanel.kt:193-202` | none | no |
| Map transport errors to Spanish and use a dialog, not a short toast (B4) | `MainActivity.kt:2075-2083` | low | no |
| Not printer-related, but hides failures: lock orientation or keep the printer manager alive across recreation (B2) | `AndroidManifest.xml:38-46` or `MainActivity.kt:2149` | low | no |

## 9. Gaps and disagreements

- Whether the per-print `zpl.label_length` setvar controls the physical page in gap mode on V68 is not settled by the code. Photo 6, if read correctly, says it does not. This belongs to the ZPL and photo lanes.
- Persistence of `media.sense_mode`, `media.type` and `zpl.label_length` without `^JUS`, and exactly what `^JUS` saves (e.g. `^PO`), are unknown here. They determine how long a leak between phones lasts (3.4).
- The QR module size and version come from ZXing behaviour, cross-checked with README:102 and test bounds, not from code in the repo (0.9).
- Which phone and which button produced photo 6 cannot be determined from code. Repeated QR taps and repeated "Aplicar e imprimir prueba" both fit.
- The lead's "timing pattern" argument against `^PON` does not hold for QR rows 0–2 (section 1, end). The `^POI` conclusion can still be right on other cues.
- `appl.name` as the firmware SGD is unverified (0.75).

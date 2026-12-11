# 06 - Independent source verification (QLn420 gap-label problem)

Date: 2026-12-10. Verifier re-opened every source below; nothing is taken from reports 01-05.
Method: Wayback/forum pages fetched with curl and converted to text locally; docs.zebra.com and zebra.com
pages/PDFs fetched directly; local PDFs in `kaynak/` read with `pdftotext -layout` (V68 notes decoded +29).
PDF page numbers below equal the printed page numbers unless stated.
No prompt-injection text was found in any fetched page.

Families: QLn = QLn220/320/420 (Link-OS mobile, V68 firmware). "Other mobile" = ZQ500/ZQ600(+).
"Industrial" = ZT2xx/ZT4xx/ZT5xx. "Desktop" = ZD620 etc.

## Verdict table

| Claim | Verdict | Source (family) |
|---|---|---|
| A1 default = mark sensor | CONFIRMED | KB (QLn + ZQ500) |
| A2 gap commands + `~jc^xa^jus^xz` | CONFIRMED | KB |
| A3 power-cycle "to complete the calibration" | CONFIRMED | KB |
| A4 one label per FEED press | CONFIRMED | KB |
| A5 wrong-sensor symptoms | CONFIRMED | KB |
| A6 hole/notch, black-mark size, uncalibratable media | PARTLY (nothing on uncalibratable media; mark text truncated in source) | KB |
| B1 thread 31119 | CONFIRMED (replier's Zebra role not shown on page) | forum (QLn320) |
| B2 thread 36977 | PARTLY (quotes exact; "too soon" is a user; only one replier is marked as Zebra) | forum (QLn320 + ZQ620) |
| B3 thread 35829 + full config label | PARTLY (black-MARK paper, not gap; pasted label is incomplete, poster cut it with "...") | forum (QLn420) |
| B4 thread 36001 | PARTLY (reply says "probably"; the same replier suggests ^MNA, which the ZPL guide limits to G-series) | forum (QLn320) |
| C1 does ZPL use CPCL Thr 50/70 or ZPL cal values? | NOT FOUND (only partial links, listed below; one source conflict) | CPCL guide, ZPL guide, V68 notes |
| C2 AUTOCAL text | CONFIRMED (reply literally shows "Bar sense set to xx"; "Bar" becomes "Gap" in gap mode). Guide names no model list | CPCL for Link-OS (QLn320 in examples) |
| C3 sensor.gap.cur / .thold on QLn | CONFIRMED (X in QLn column; row names print with a trailing "a" footnote mark whose note was not found) | ZPL guide p.1690 |
| D1 what MEDIA/RIBBON CAL does | PARTLY: QLn doc gives one sentence only; the step-by-step is industrial (ZT230/ZT400) | QLn UG p.89; ZT docs |
| D2 HEAD CLOSE ACTION values | PARTLY: full value list is generic/industrial; QLn guide only says "feed, calibrate, etc." (QLn default FEED) | ZPL guide p.813; QLn UG p.80; ZT200 docs |
| D3 reading a sensor profile | PARTLY: only industrial interpretation exists; no mobile/QLn interpretation found | ZT200/ZT400 docs; ZPL ^SS p.349 |
| D4 V68 MEDIA TYPE password "1234" / front-panel passwords | CONFIRMED: V68.19.7Z p.15 and V68.19.13Z p.10 | V68 release notes (QLn) |
| E1 Android Printer Setup Utility supports QLn | CONTRADICTED by Zebra's own docs (Link-OS 5.2+ only, no QLn in list); Play listing says Link-OS 5.0+ (disagreement) | docs.zebra.com, Google Play |
| E2 ZSU "Open Communication With Printer" | CONFIRMED | ZSU release notes 1.1.9.1327; Zebra techdocs |
| F Spanish LCD strings | NOT AVAILABLE as text: Spanish guides show the LCD in ENGLISH (mobile ZQ610/620) or as "ENGLISH (Spanish gloss)" | ZQ610/620 ES (mobile), ZT200/ZT400 ES (industrial), ZD620 ES (desktop) |
| G1 QLn420 0.16 in / 0.625 in | CONFIRMED | QLn UG pp.64-65 |
| G2 SETFF 2030 + V68.20.01Z feed length | CONFIRMED | CPCL guide p.232; V68 notes p.9 |

---

## A. Knowledge-base article "Calibrating Zebra ZQ500/QLn Series Mobile Printers"

URL read: http://web.archive.org/web/20250707121310/https://supportcommunity.zebra.com/articles/en_US/Knowledge/Calibrating-Zebra-QLn-Series-Mobile-Printers
(Wayback CDX lists this as the only HTTP-200 capture. The live site now redirects to support.zebra.com,
which is a JavaScript-only portal and returns no article text to a fetch, so the Wayback copy is the only readable one.)
Applicable To (verbatim): "Zebra ZQ510, ZQ520, QLn220, Zebra QLn320, Zebra QLn420." Family: QLn + ZQ500 mobile.

- A1 CONFIRMED. "Although the printer attempts to automatically calibration, the sensors may not properly detect the media in which case the following steps need to be taken to apply the appropriate settings.  By default the printer will be set to use the mark sensor for black mark media so if gap media is being used, you will most likely be required to configure the printer for that media type."
  Corroborated: QLn UG Appendix D p.77 shows MEDIA TYPE default screen "MARK"; V68 notes p.30: black mark sensor is the CPCL default ("In CPCL, that is the default behavior").
- A2 CONFIRMED. "Gap Media: ! U1 setvar "media.type" "label" / ! U1 setvar "media.sense_mode" "gap" / ~jc^xa^jus^xz" (combined block under "See below for proper command structure for each media type"). Requirement stated: "You must have communication with a PC as this does require commands to be sent to the unit". Method stated: "Calibrating Printer by Sending Commands through Zebra Setup Utilities or ZDesigner Driver".
- A3 CONFIRMED. "The printer should feed a few labels out to calibrate and then you will need to turn the printer off and then back on to complete the calibration."
- A4 CONFIRMED. "The printer should then feed one label properly each time you press the feed button."
- A5 CONFIRMED. "The steps below should help correct incorrectly feeding media, skipping, vertical drifting of print on the media, and media out errors due to incorrect media sensors being used for the given media." Issue line also lists "Labels are skipping."
- A6 PARTLY.
  - Notch/hole: "Note:  Notched media or media with a hole as the separator marking requires that the notch or hole be located on the label in a place that the sensor will see it. Make sure that the hole/notch centered on the media and the sensor is actually going to be able to locate it when the media is being fed. The sensors location are highlighted below" (followed by an image only).
  - Black mark: "Size and location of the black marks – 2.4mm to 11.0 mm long by at least 12.7 mm wide, centered on the media" / "Black marks should be greater than 1.0 ODU (optical density" (sentence is cut off in the source HTML itself).
    Disagreement: QLn UG p.65 says mark length "0.12 in. to 0.43 in. (3-11 mm)", min width 0.5 in (12,7 mm).
  - Journal: "The "media.sense_mode" command is not required with continuous journal media ..."
  - Nothing about media that cannot be calibrated.

## B. Developer-forum threads (Wayback)

Role note: the archived HTML has no staff badges. Only "Dmitry Prokhorov ... Posted on behalf of Zebra Technologies" is marked.
"Hunter Bradshaw" replies are signed "Robin West"/"Robin"; "Steven Si" has no role shown. Timestamps are inconsistent (question
"3 years 1 month ago", answer "5 years ago"), a forum-migration artefact.

B1 http://web.archive.org/web/20240526004614/https://developer.zebra.com/thread/31119 - CONFIRMED (family QLn320)
- "We use printer QLn 320 Zebra with firmware V68.19.7Z, non-continuous media with gaps. The printer prints one required label and two blank labels when I use the ZPL command: ^XA^MNW ..."
- Workaround the poster used: "^XA^MNN^LL200^XZ^XA^JUS^XZ" -> "The printer prints labels with correct size and doesn't print blank labels."
- Reply (Hunter Bradshaw): "The issue here is definitely detection of label length. The ^MNW command only tells the printer that it should expect labels, not how long they are. The printer will still have a default label length it will be looking for. The ^MNN^LL commands effectively tell the printer that you have continuous (receipt) type paper, not labels, so it will eventually be wrong. The command to tell the printer to auto-detect the label length is "~JC" without quotes. It does not need to be in a print format as it is an immediate action command. It will waste 2 labels in order to get the detection complete, but then you should be fine until you change to a different type of label stock."

B2 http://web.archive.org/web/20240525210952/https://developer.zebra.com/thread/36977 - PARTLY (family QLn320 and ZQ620)
- OP: "I created an iOS app that prints labels to a QLn320 and ZQ620 mobile printer. If the printer is not calibrated, it rolls out 3 labels for every one I try to print."
- OP: "If I programmatically send ~jc^xa^jus^xz to the printer, it prints out about 8 completely black labels plus a few more. If I continue to send the calibration command, it will send 3 labels for every 1 I intend to print. If I remove the calibration command, it will subsequently print properly."
- OP: "! U1 getvar "media.type" / ! U1 getvar "media.sense_mode" I already get a return of "label" and "bar" even though it's not truly calibrated to my needs."
- Steven Si (role not shown; reply duplicated on page): "Usually, the label calibration takes 2-3 labels at most, even when calibrating from an app. ... Make sure that your app only sends the calibration commend once. Once the calibration is done, the zpl.label_length will be set to whatever the label length detected by the calibration. If you know the label length beforehand, then you can use the following command to check if the printer has been calibrated or not from your app. ! U1 getvar "zpl.label_length""
- Dmitry Prokhorov (Posted on behalf of Zebra Technologies): "It would be helpful to see a photo of both sides of paper media used to print your labels. There some type of media may that may produce issues. Also you may need to check a label length and max label length setting values with a following commands: ! U1 getvar "zpl.label_length" / ! U1 getvar "ezpl.label_length_max""
- "Too soon" is a USER (Sal Quintanilla), and his setup was MARK tracking + TRANSMISSIVE sensor with an external feeder: "I'm programmatically setting media tracking to MARK and the sensor to TRANSMISSIVE, and then use ^XA^HH^XZ in a loop to make sure they're set. I did that because I found that if I immediately followed up those settings with a calibration using "~jc^xa^jus^xz", it was perhaps too soon, and I'd still be in CONTINUOUS mode during calibration... With the wait, it works great."

B3 http://web.archive.org/web/20240527084309/https://developer.zebra.com/thread/35829 - PARTLY (family QLn420)
- Symptom verbatim: "It prints only every second label, after one label the next only some dots/lines are printed..."
- MEDIA IS BLACK MARK, NOT GAP: "We are using black mark paper of 152,4mm length and 104mm wide." Also a CPCL tear-off positioning problem ("PRESENT-AT and / or SETFF commands. Nothing helped.").
- Reply (Hunter Bradshaw): "The first thing to do is calibrate the media. The setting to do that is in the driver, under Printing Preferences -> Tools -> Action -> Calibrate Media." ... "The printer has no sensor to detect the media width, only the length, so you have to set it."
- The configuration label as posted, VERBATIM AND COMPLETE (the poster's own "..." elisions and the run-together line are in the source HTML; there are no Maximum Length, Media Power Up, Head Close, Media/Ribbon or Darkness lines in the thread):

```
When printing the Configuration Info from the Printer Menu, it (now) says:
...
Tear Off: +000
Print Mode: Tear Off
Media Type: Mark
Sensor Select: Reflective
Print Width: 623 ---> this is only 79mm!!!
Label Length: 1230
...
Backfeed: Before
Label Top: +000
Left Position: +0000
Reprint Mode: Disabled
Web Sensor: 020Media Sensor: 024Take Label: 128
Mark Sensor: 027
Mark Med Sensor: 027
Trans Gain: 153
Trans Base: 000
Trans LED: 059
Mark Gain: 164
Mark LED: 055
Resolution: 832 8/mm Full
Link-OS Version: 4.0
Firmware: V68.20.01Z
```
  ("Web Sensor: 020Media Sensor: 024Take Label: 128" is one line in the HTML, i.e. three fields run together.)

B4 http://web.archive.org/web/20240525175938/https://developer.zebra.com/thread/36001 - PARTLY (family QLn320)
- OP: "after making configuration when i print label its printing label along with 7 extra labels. when i check the media type it was gap so i changed it to bar and saved the setting. But as soon as i send data the configuration is automatically changed back to gap."
- Reply 1: "Did you calibrate the printer? Try sending '^XA^MNA^XZ~JC' to have the printer detect the label length."
- Reply 2: "What was sent to the printer? Is it ZPL? The configuration change is probably due to the commands used in the ZPL. Take a look at the ZPL that was sent to the printer. It may give you some clue."
- Conflict: ZPL guide ^MN (p.307) footnote on value A ("auto-detects the type of media during calibration"): "3. This parameter is supported only on G-series printers." Do not copy ^MNA to a QLn.

## C. Two threshold systems

C2 CONFIRMED - CPCL Programming Guide for Link-OS-Enabled Printers, P1073699-001 Rev. A, (c) 2014, local `kaynak/cpcl-link-os-pg-en.pdf`.
- p.209: "The AUTOCAL command is used to calibrate the detection thresholds of the printer based on the currently selected media type. By default, the printer is preset to calibration thresholds of 70 for mark\bar media and 50 for gap media. ... The command uses two labels worth of media to perform the calibration."
- p.209: "the current sensor (as selected by either BAR-SENSE or GAP-SENSE commands) threshold is set." Reply shown is "Bar sense set to xx"; "The word "Bar" will be replaced with "Gap" if the printer is currently selected sensor is the gap sensor." "This value is saved as a permanent setting automatically, and will be preserved upon power cycle." Failure: "Bar not detectable: xx / Current value unchanged." ("In this case, no values are changed or saved.")
- p.209 "Valid Session Types: Utilities Sessions Only"; example "! U1 AUTOCAL". p.210 side effect: "AUTOCAL performs a SETLP 7 0 40, and also performs a SETLF 0." (changes CPCL line-print font/feed).
- Coverage: the guide names no model list; §1.1: "This document is a non-final formatted version of a user manual intended to be the final version of documentation for the CPCL language as implemented in Link-OS enabled printers." Examples are a QLn320 (pp.246-248).

C1 NOT FOUND. No Zebra text says whether ZPL printing on QLn/ZQ500/ZQ600 uses the CPCL Thr 50/70 or the ZPL calibration values. What exists:
- Sense MODE is shared, threshold relation not stated: CPCL p.216 GAP-SENSE "configure the system to use the transmissive sensor ... The setting is shared with the ZPL setting specified by ^MN, and is equivalent to ^MNW." p.212 BAR-SENSE "... equivalent to ^MNM."
- CPCL p.249 (two-key): "There are no public SGD equivalents for these values. The DAC value is set during the printer's manufacturing process ... For the gap sensor, if the value is less than the threshold, the sensor is currently detecting a gap (the liner). For the bar sensor, if the value is more than the threshold, we are detecting a bar." The current reading "reflects the reading at the time the two-key report started."
  CONFLICT: ZPL guide (P1134473-11EN, 2026/07/05) p.1008 documents `sensor.gap.thold` ("retrieves the current gap sensor threshold level") and marks it supported on QLn (p.1690). Whether it returns the two-key "Thr" is unverified.
- ZPL ~JC p.254: "force a label length measurement and adjust the media and ribbon sensor values." ^SS p.349: web/media/ribbon/label-length values "set during the media calibration process". zpl.calibrate p.1085: "measures the media label length ... sets the "zpl.label_length" parameter". ezpl.label_sensor p.815: "sets the paper out threshold value", default "70". ezpl.manual_calibration p.816: "initiates a manual calibration sequence."
- V68 notes p.31 (V68.18.0Z "ZPL Notes for QLn"): "The QLn does not automatically perform ZPL calibration at startup to avoid wasting media. In addition, the SGD command zpl.label_length can be used to avoid executing the ~JC command ..." and "The zpl.label_length SGD parameter is updated to the length of the media being used if the ~JC command is executed." p.30: "For printing on continuous media with ZPL, we recommend using the black mark sensor. In CPCL, that is the default behavior so no additional steps are required. That is not the case for ZPL."
- The mobile ZPL configuration-label field names (Trans Gain, Trans LED, Mark Gain ...) are not explained in any Zebra document found.
- Searched with no hit on the relation: CPCL guide (AUTOCAL, GAP-SENSE, BAR-SENSE, SETFF, two-key ch.11), V68 notes (all), Link-OS v5.x/v6.x notes (P1105470-007, -009), ZPL guide (~JC, ~JG, ^JS, ^SS, ^MN, ^MF, ^ML, ezpl.*, zpl.calibrate, sensor.*, device.sensor_select, SGD tables), user guides QLn (Rev A 2011, Rev B 2012), ZQ510/520, ZQ511/521, ZQ310+/320+, ZQ610/620, ZQ610+/620+/630+.

C3 CONFIRMED. ZPL guide p.1674 header: "SGDs Supported for Mobile Printers ... Command Name / Mobile / iMZ220/iMZ320 | KR403 | QLn220/QLn320/QLn420 | ZQ112/ZQ120/ZQ220 | ZQ310/ZQ320 | ZQ510/ZQ520 | ZQ610/ZQ620/ZQ630 | ZR138 | ZR318/ZR328/ZR338 | ZR628/ZR638/ZR658/ZR668". p.1698: "An X indicates that the SGD is supported for the particular device.This table indicates support based on the most recent Link-OS system release."
Rows p.1690 (columns mapped from PDF x-coordinates): `sensor.gap.cur` X: iMZ, QLn, ZQ310/320, ZQ510/520, ZQ610/620/630. `sensor.gap.thold` same. (Both print as "sensor.gap.cura"/"sensor.gap.tholda"; no footnote text for "a" was found.)
Also p.1678: `device.sensor_select` X only under ZQ610/620/630 - NOT QLn, although the QLn LCD has SENSOR TYPE and the config label prints "Sensor Select".

## D. Front-panel calibration

Local `kaynak/qln-ug-2016-bsr.pdf` is NOT a 2016 edition: it is P1028026-002 Rev. B, August 2012 (reseller copy). The official zebra.com English QLn guide (support-dam .../qln-ug-en.pdf, same file as local `qln-ug-en.pdf`) is Rev. A April 2011 and has no Appendix D.
Appendix D confirmed: p.77 SETTINGS (MEDIA TYPE default screen MARK, TEAR OFF 0), p.78 (PRINT MODE screen REWIND, LABEL LENGTH MAX 39), p.79-80 TOOLS (PRINT INFORMATION, POWER UP ACTION = NO MOTION, HEAD CLOSE ACTION = FEED), p.89 SENSORS.

D1 PARTLY.
- QLn (p.89): "MEDIA/RIBBON CAL - Use this menu item to adjust the sensitivity of the media and ribbon sensors." That is all QLn documentation says. SENSOR TYPE: "Select the media sensor that is appropriate for the media that you are using. The reflective sensor can be used with all media types. The transmissive sensor should be used only for simple gap media." LABEL SENSOR / TAKE LABEL: "This value is set during sensor calibration. Do not change this setting unless you are told to do so by Zebra Technical Support ..."
- Other mobile: ZQ610/620 UG p.110 SENSORS menu has MEDIA STATUS, LABEL LENGTH CAL, TAKE LABEL (no description of LABEL LENGTH CAL). ZQ600 Plus UG p.77 TOOLS: "Label Length Cal - Calibrate the printer to adjust the length of the label." No MEDIA/RIBBON CAL on either.
- INDUSTRIAL (ZT210/ZT220/ZT230) https://docs.zebra.com/us/en/printers/industrial/zt200-series-industrial-printer-user-guide/configuration/r-zt2x0-calibrating-the-ribbon-and-media-sensors/t-zt2x0-performing-manual-sensor-calibration.html :
  "Follow the calibration procedure exactly as presented. All of the steps must be performed even if only one of the sensors requires adjustment." Start: "Press and hold PAUSE + CANCEL for 2 seconds." / "Send the ezpl.manual_calibration SGD command" / "ZT230 printer only: ... located under the TOOLS menu and the SENSORS menu ... Press RIGHT SELECT to select START." Then: "Extend the media approximately 8 in. (203 mm) out of the printer." "Remove the exposed labels so that only the liner remains." "Pull the media into the printer so that only the backing is between the media sensors." "Remove the ribbon (if used)." close head, "Press PAUSE to begin the media calibration process." ... "Pull the media forward until a label is positioned under the media sensors." ... "Press FEED to test if calibration was successful. If one label feeds correctly each time, the printer is properly calibrated."
  The ZT400 page (…/zt400-series-industrial-printer-user-guide/…/t-zt4x0-ug-performing-manual-sensor-calibration.html) is the same procedure.
- INDUSTRIAL ZT230 tools page: "Media and Ribbon Sensor Calibration - Calibrate the printer to adjust the sensitivity of the media and ribbon sensors ... Related ZPL command(s): ~JC  SGD command used: ezpl.manual_calibration". ZT510 page says "^JC" (typo) for the same item.
- DESKTOP ZD620 ES guide p.91: "MEDIA/RIBBON CAL (CALIBRACIÓN DE MEDIOS/CINTA) ... Comandos ZPL relacionados: ~JC  Comando SGD utilizado: ezpl.manual_calibration".
- Not documented anywhere: whether the QLn420 MEDIA/RIBBON CAL item runs the backing-only manual sequence or a ~JC-style run.

D2 PARTLY.
- ZPL guide p.813 (generic): ezpl.head_close_action values ""feed" feed to the first web after sensor; "calibrate" is used to force a label length measurement and adjust the media and ribbon sensor values; "length" ...; "no motion" no media feed; "short cal" short calibration. Default "calibrate"". Mobile table p.1679 marks it supported on QLn.
- ^MF p.302: value S (short calibration) footnote "These values are supported only on Xi4, RXi4, XiIIIPlus, PAX, ZM400/ZM600, RZ400/RZ600, and S4M printers."
- QLn UG p.80: "HEAD CLOSE ACTION - Set the action for the printer to take when you close the printhead, i.e. feed, calibrate, etc." screen default "FEED". POWER UP ACTION: "i.e. no motion, calibrate, etc." default "NO MOTION". So "calibrate" is named for QLn, but only as an example.
- INDUSTRIAL ZT200 docs: "CALIBRATE—adjusts sensor levels and thresholds, determines the label length, and feeds the media to the next web." "SHORT CAL—sets the media and web thresholds without adjusting sensor gain, determines the label length, and feeds the media to the next web."

D3 PARTLY (industrial only). https://docs.zebra.com/us/en/printers/industrial/zt200-series-industrial-printer-user-guide/troubleshooting/c-zt2x0-printer-diagnostics/r-zt2x0-sensor-profile.html (same text on ZT400):
"The line labeled MEDIA (1) on the sensor profile indicates the media sensor readings. The media sensor threshold settings is indicated by WEB (2). The media out threshold is indicated by OUT (3). The upward or downward spikes (4) indicate divisions between labels (the web, notch, or black mark), and the lines between the spikes (5) indicate where labels are located. If you compare the sensor profile printout to a length of your media, the spikes should be the same distance apart as the gaps on the media. If the distances are not the same, the printer may be having difficulty determining where the gaps are located."
ZPL ^SS p.349-350 (generic): "Notice the numbers from 000 to 100 and where the words WEB, MEDIA, and RIBBON appear ... the black vertical spike ... represents where the printer sensed the transition from media to web to media." "The media and sensor profiles produced vary in appearance from printer to printer."
QLn: only "Use this menu item to print a sensor profile." (UG p.89). For the two-key Gap line, CPCL p.249 (quoted in C1) is the only QLn-applicable reading rule.

D4 CONFIRMED. `kaynak/v68-20-10z-release-notes.pdf` (P1040502-501, 01/23/2018; the -qln- copy is byte-identical).
- p.15, inside V68.19.7Z (Release Date 21 March 2014, section starts p.14): "MEDIA TYPE in the QLn420 and QLn HC Settings menu is now modifiable and password protected. The default password is "1234"." Same section p.14: "COMMAND LANGUAGE ... The default password is "1234"" and "BACKLIGHT TIMEOUT in the QLn420 and QL HC Tools menu is now password protected."
- p.10, inside V68.19.13Z (31 August 2015): "Front Panel passwords are now supported on the QLn220 and QLn320 Healthcare units – and on the QLn420. The password level can be set from the Tools menu."
- (ZQ600 Plus UG p.77 adds: for printers bought in EMEA after 1 Aug 2025 the PIN is undefined; otherwise "The default printer pin is 1234." Other family.)

## E. Tools

E1 CONTRADICTED / sources disagree.
- https://docs.zebra.com/us/en/printers/software/mpsu-android/c-xpsu-introduction-and-installation/r-xpsu-requirements/r-xpsu-firmware-requirements.html : "The application supports printers running Link-OS version 5.2 or later."
- …/r-printer-platform.html : Mobile list = "ZQ300 Plus series, ZQ500 series, ZQ600 series, ZQ600 Plus series". No QLn.
- QLn's last OS: V68.20.10Z notes p.2 "This is Link-OS version 5."; Link-OS v6.x notes (P1105470-007) p.8: "The V68, V73, V78 and V79 builds are deprecated, they are no longer being updated."
- Google Play listing (https://play.google.com/store/apps/details?id=com.zebra.printersetup , "Updated on Sep 11, 2024"): "The app supports Zebra printer models running Link-OS 5.0 and later ..." and "The app supports Bluetooth Classic, network and USB On-The-Go connectivity." A user review on the same page reports media settings failing with a QLn320 (user claim, not Zebra).
- Features (docs, …/t-xpsu-printer-actions.html): "Calibrate Media - Automatically starts the media calibration on the printer." (…/t-mpsu-files.html): "This feature is designed for sending files such as ZPL scripts, SGD commands, or printer operating system files to the printer." No interactive raw-command terminal is documented.
- Older fact sheet that a search snippet claimed lists QLn: the URL now 404s and has no Wayback capture -> NOT CONFIRMED.

E2 CONFIRMED (Windows tool, family-neutral; QLn listed).
- ZSU release notes v1.1.9.1327 (28 Nov 2025) https://www.zebra.com/content/dam/support-dam/en/documentation/unrestricted/release-notes/0001/zebra-setup-utilities-release-notes-v1191327.pdf : wizard list "6. Open Communication with Printer."; supported printers include "QLn420 (CPCL)" and "QLn420 (ZPL)"; change log: "The direct communication window can now receive all data sent by the printer." "Binary data can now be received and displayed in the direct comm window." Known issue: Bluetooth + "simple secure pairing" causes "continuous disconnecting/connecting and prompting for credentials".
- Zebra Link-OS best practices https://techdocs.zebra.com/link-os/2-14/bestpractices/content/index.html : "On PC - Select 'Open Communication to Printer'. Type in the top box: ! U1 setvar "device.languages" "zpl" / ! U1 getvar "device.languages" Hit Enter. ... Click 'Send to Printer' twice."
- The KB article "Zebra Setup Utilities -- Sending Printer Commands and Receiving Data" is 404 on the old site, JS-only on the new one, and not in Wayback -> not read.

## F. Spanish LCD wording

Result: no Zebra Spanish guide gives on-screen Spanish strings as text.
- MOBILE, closest to QLn: ZQ610/ZQ620 "Guía del usuario" P1098271-03ES https://www.zebra.com/content/dam/zebra_new_ia/en-us/manuals/printers/mobile/zq600/zq610-zq620-ug-es.pdf , Apéndice D pp.95-110: LCD screens are printed in ENGLISH with language ENGLISH: "MEDIA TYPE / MARK", "TEAR OFF / 0", "PRINT MODE / REWIND", "LABEL LENGTH MAX / 39", "LANGUAGE / ENGLISH", "PRINT INFORMATION / SETTINGS / PRINT", "POWER UP ACTION / NO MOTION", "HEAD CLOSE ACTION / FEED", "LABEL LENGTH CAL", "TAKE LABEL". Headings: "Menú SETTINGS (configuración)" p.95, "Menú TOOLS (herramientas)" p.98, "Menú LANGUAGES (idioma)" p.108, "Menú SENSORS (sensores)" p.110.
- INDUSTRIAL ZT200 ES P1048261-07ESLA and ZT400 ES P1066582-07ESLA use "ENGLISH (Spanish gloss)":
  ZT200 p.83 / ZT400 p.77 MEDIA TYPE values "CONTINUOUS (CONTINUO)", "GAP/NOTCH (ESPACIO/MUESCA)", "MARK (MARCA)"; row label "Tipo de medio(s)".
  ZT200 p.87 / ZT400 p.81 PRINT MODE: "TEAR OFF (DESPRENDER)", "CUTTER (CORTADOR)", "PEEL (DESPEGAR)", ZT400 adds "REWIND (RETROCEDER)" (but ZT400 p.60 says "REWIND (RETROCESO)").
  ZT200 p.89 "Longitud máxima de la etiqueta". ZT200 p.95 "Acción de cierre de cabezal", "CALIBRATE (CALIBRAR)". ZT200 p.111 SENSOR TYPE "Tipo de sensor": "TRANSMISSIVE (TRANSMISIÓN)", "REFLECTIVE (REFLECTANTE)". ZT200 p.92 "SENSOR PROFILE (PERFIL DEL SENSOR)". Menus: "SETTINGS (AJUSTES)" (ZT200) vs "SETTINGS (CONFIGURACIÓN)" (ZT400), "TOOLS (HERRAMIENTAS)" but also mistranslated "TOOLS (PUERTOS)" on many pages, "SENSORS (SENSORES)", "LANGUAGE (IDIOMA)". MEDIA/RIBBON CAL is an image only.
- DESKTOP ZD620/ZD420 ES P1131665-01ESLA: p.89 "HEAD CLOSE ACTION (ACCIÓN DE CIERRE DEL CABEZAL)", p.91 "MEDIA/RIBBON CAL (CALIBRACIÓN DE MEDIOS/CINTA)", p.86 "PRINT INFORMATION (IMPRIMIR INFORMACIÓN)", p.116 "SENSOR TYPE (TIPO DE SENSOR)". Its Settings table pp.79-85 is in PORTUGUESE ("MEDIA TYPE (Tipo de mídia)", "Valores aceitos"), and ZD620 values differ ("GAP/WEB", "MARK/NOTCH"). p.111: LANGUAGE options include "SPANISH" and "SPANISH 2".
- Conclusion: glosses are inconsistent between guides, so they are translations for readers, not proof of what the LCD shows. Treat any Spanish LCD string list as unverified.

## G. Numbers

G1 CONFIRMED. qln-ug-2016-bsr.pdf (Rev. B 2012). p.64 "Printing Specifications", columns QLn320 | QLn220 | QLn420: "Printhead Burn Line to Tear Edge Distance  0.20 in. (5,08 mm) | 0.17 in. (4,31 mm) | 0.16 in. (4,06 mm)". p.65 "Label Specifications": "Black Bar Sensor to Printhead Burn Line Distance.  0.625 in. (15,87 mm) +/- 0.025 in. (+/-0.635 mm) | 0.53 in. (13,46 mm) | 0.625 in. (15,87 mm) +/-0.025 in. (+/-0.635 mm)". (The Rev A 2011 guide has no QLn420 column.)

G2 CONFIRMED.
- CPCL p.232 SETFF: "The default value is 2030 dots, or 10 inches. When a FORM operation is performed, either in a utilities or label session, this value determines how far the printer will feed in search of a mark or gap. If such a mark is found during that time, the feed operation stops. If no such mark is found, the feed operation ends without error. This also applies if the feed key is pressed, or a form feed character is sent in line print."
- V68 notes p.9, inside V68.20.01Z (14 October 2016; section pp.5-9): "The label feed length after a calibration will now be updated to use the newly calibrated length." (Also in Link-OS v5.x/v6.x notes.)

## Things that complicate or contradict "no black mark -> must use gap sensor -> gap sensing/calibration is failing"

1. The forum cases look like LABEL-LENGTH problems, not sensor failures: B1 (blank labels with ^MNW until ~JC), B2 (3 labels per print when uncalibrated). Default ZPL label length on Link-OS mobile two-key samples is 2030 dots (10 in) (CPCL p.248; ZQ600 Plus UG p.119). V68 notes p.31: QLn never runs ZPL calibration at startup; POWER UP ACTION defaults to NO MOTION and HEAD CLOSE ACTION to FEED (UG p.80). So after a stock change, nothing re-measures length unless ~JC / MEDIA/RIBBON CAL is done.
2. LABEL LENGTH MAX can block calibration with no sensor fault: QLn UG p.78 "If yu set the value to one that is smaller than the label length, the printer assumes that continuous media is loaded, and the printer cannot calibrate." Must be at least label + gap + 1.0 in (about 7.1 in or more for 6 in labels); default 39. ^ML p.304 says the same for ZPL.
3. MEDIA TYPE and SENSOR TYPE are separate items on the QLn420 (SETTINGS vs SENSORS). The forum shows mixed states (B3 Mark + Reflective; B2 user Mark + Transmissive). The ZPL guide does not list `device.sensor_select` as supported on QLn, yet the menu and label show it. Check both on each printer.
4. The app's job can undo printer settings: CPCL p.216 says the sense mode "is shared with the ZPL setting specified by ^MN"; B4 shows a setting changed back after each job. Report 05 says the app sends ^MNY/^MNM/^MNN per stored profile. A per-printer profile left on "mark" re-selects the bar sensor on every job.
5. Zebra's own docs say the reflective sensor "can be used with all media types" (QLn UG p.89, ZT guides), while the ZD620 guide says it is "generally" only for black mark. "Gap stock therefore needs the transmissive sensor" is the KB's advice, not a stated hardware limit.
6. Firmware build matters: before V68.20.01Z the FEED-key length is not updated after calibration (V68 p.9). A Link-OS 6.x fix "Media sensor calibration values on Mobile printers will be properly saved across a default and power cycle" (P1105470-007 p.10) never reached V68 (deprecated). Re-check `zpl.label_length` after the power cycle the KB requires.
7. CPCL AUTOCAL only sets the CPCL threshold, needs Utilities session, and changes SETLP/SETLF. It does not set zpl.label_length.

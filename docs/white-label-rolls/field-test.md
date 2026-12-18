# QLn420 white roll field test

[Download the current FMNA+ Zebra Setup APK](https://github.com/MertArtun/mobile-zebra-qln420-white-labels/releases/latest/download/FMNA-Zebra-ROLL.apk). The app opens on the printer screen with its own profiles. Printing works offline. The app uses the network to download ROLL updates. Test one QLn420 at a time.

If you installed the original debug-signed 4.27-roll.1 build, copy any diagnostic results you need, uninstall that ROLL app and install the current APK once. Future updates use the same ROLL signing key and keep local settings. Android prompts for installation approval.

## Guided setup

Use Check for updates in the existing signed app. Releases through roll.10 and from roll.12 use this repository. Only roll.11 reads the interim distribution feed, which provides a migration build. [Installation QR](QR.png) · [Number stickers](Zebra-01-30.pdf). Use one setup phone for the fleet. Fresh installs start in Spanish and upgrades retain the selected language. Disconnect Warehouse, pair one printer at a time and assign its physical sticker number (01–99) under Add a Zebra. Numbers are unique on the phone and bound to Bluetooth addresses. The list shows the last guided check, not live telemetry. Recheck after using technical tools or changing stock.

Use 4 × 6 inch white gap labels. Setup reads the model, firmware, lid, media, length, sensor and counter. Only a QLn420 with V68.20.15 and compatible readings proceeds. Review both prints before the ten-label test. Restore is automatic after the short check. After ten aligned prints confirm save separately, then turn the printer off and back on. Confirm the restart on the phone to reconnect and verify. An existing threshold of 90 skips printing and requires the same restart check. A verified setting alone does not prove shipping alignment. Print the optional number sticker, cut it out and attach it to the matching printer. Open Warehouse from Setup to release Bluetooth first. Check one real label before a batch.

If interrupted, select the same numbered printer to restore. If a persistent save is ambiguous, stop and ask a supervisor to use Technical tools on the same printer. Never erase the app's data when recovery is pending. Send status to support shares the numbered summary and diagnostic history with the paired private inbox only on request. The supervisor supplies the initial pairing code.

## Printer numbers in Warehouse

Update both apps to versions supporting number sharing. On the Setup phone, Warehouse reads the assigned numbers automatically when it comes to the foreground. On other phones, open **Warehouse • Share printer numbers** in Setup. In Warehouse, open **Zebra Printer → Scan Zebra Setup QR**, scan the code and confirm the list. Repeat after changing numbers. Each scan replaces the previous imported list. Assignments made in Setup on the same phone take priority.

Only paired printers appear in Warehouse. Pair missing printers in Android Bluetooth settings and refresh the list. Sticker **Zebra 01** appears as **Zebra 1**. The QR contains only numbers and Bluetooth addresses; it does not transfer pairing, printer settings or diagnostic history.

## Split prints on 4 × 6 inch gap stock

Use the short comparisons before spending stock on another ten-print run. Disconnect Warehouse and other phones. Connect ROLL to the same printer and read the settings. Keep the cover closed. Leave FEED alone during printing.

1. Run **A** once. It sends two full-height patterns using the printer's current tracking and length. Each pair of marks (A1 TOP and A1 END, then A2 TOP and A2 END) should be on its own physical label.
2. Wait for motion to stop. Select what actually happened, including **Split across labels** if the two marks straddle a gap. Add the physical label count in a note and tap **Send report**. A question mark in the comparison indicates missing data. Do not repeat a job to recover a missing reading.
3. If needed, compare **B**, which selects gap tracking with the same artwork. **C** keeps gap tracking and shortens only the artwork to 256 dots. Each button sends two independent numbered formats. The physical label count can exceed two. None writes a label length, changes tear-off position or sends a save command.
4. Read the settings again to inspect the gap sensor and separation offsets. **Print sensor graph** is optional and separate. It requests ~JG, which can recalibrate and consume multiple labels on supported firmware. Photograph the graph if printed. The report records the operator's answer, not an image.

## D · Temporary GAP threshold trial

Use D once on the V68.20.15 field unit with 4 × 6 inch white gap labels and Warehouse disconnected. Keep the app open. The value 90 is an experimental choice for this roll. ROLL reads the current threshold and checks for label stock, gap mode, a threshold from 30 through 89 and a paper reading above 90. It stores the original threshold on the phone for this Bluetooth address, then checks the change to 90, the return to the original and the change back to 90. Only verified readbacks allow the two full-height prints. D sends no save, calibration, tracking override in the artwork or label length command.

Wait for motion to stop without pressing FEED. Check that D1 TOP and D1 END share one label and D2 TOP and D2 END share the next one, with no blanks. Choose the observed result, including **Unsure** if needed. This starts the counter check and automatic restoration. Wait for confirmation, note the number of physical labels and send the report.

If interrupted, reconnect to the same printer and use **Restore GAP threshold** before any other job. ROLL checks the live value before restoring and keeps the backup if it cannot verify the original. If recovery fails, leave printing paused and send the report. Do not clear app data or reinstall.

## E · Ten prints at GAP 90 and optional save

On the same V68.20.15 printer with 4 × 6 inch white gap labels, disconnect Warehouse, leave the cover closed and run **E · GAP 90 · 10 labels** once. The separate phone profile test uses the regular profile. E repeats the D preflight and sends ten numbered full-height formats in one job. Do not press FEED. Wait for the printer to stop. Check that exactly ten physical labels were used, each with both matching marks, E1 through E10, no blanks, splits or drift. Choose **Unsure** if in doubt.

The save prompt requires an aligned result, complete readings, a marker increase of exactly ten, gap mode, a 1218-dot label length and a final threshold of 90. Otherwise ROLL attempts to restore the original threshold. Selecting the original value at the prompt also restores it without saving. On a connection error ROLL can reconnect and repeat a read-only check. It never replays a print job or a save command automatically.

**Save 90** rechecks the same printer, firmware, mode, length, counter and threshold before sending the [Zebra save command](https://www.zebra.com/content/dam/support-dam/en/documentation/unrestricted/guide/software/cpcl-link-os-pg-en.pdf#page=216). Other active settings may also be saved. The phone retains the original GAP threshold per Bluetooth address. **Undo saved GAP** requires confirmation and saves that original threshold. It cannot restore unrelated settings. Keep the app data intact.

After saving or undoing, wait for readback. Disconnect, power-cycle Zebra, reconnect, tap **Read Zebra settings** and confirm `sensor.gap.thold` matches the requested value. Only this separate check confirms persistence. Send the report and a photo of the strip. If a save is unconfirmed, stop printing and use the recovery button on the same printer before resuming work.

## Full calibration and acceptance

1. Photograph the printer profile in Warehouse, then disconnect Warehouse and any other phone from that printer. Record the stock dimensions and gap in mm. Select the same printer in ROLL and connect.
2. Choose **Read Zebra settings**. Keep the lid closed. Choose **FEED test** and wait for the prompt. Press FEED twice, waiting for each advance. Answer the alignment question. Copy the initial log before making changes.
3. For white die-cut stock, select **Gap / web sensing** and enter the actual label height without the gap. Run **Calibrate labels** once. This feeds stock and can save printer settings. An unchanged, unreadable, shorter or more than 8% longer measurement will not trigger a save command. If the app cannot confirm calibration, stop and send the log before changing anything else.
4. After a successful calibration, disconnect, power-cycle the printer, reconnect, read settings again and repeat FEED. If alignment is correct, choose **Print 10 test labels**. Check the saved profile in the confirmation. Let all ten finish before answering. Read the settings again.
5. Record blanks, skipped numbers, and the distances from the top perforation to the first black line on labels 1 and 10. Use **Add note** and **Copy all**. Do not include customer data. Disconnect ROLL.

A clean trial has all numbers 1–10, both horizontal lines on each label, no blanks, less than 5 mm drift, and a marker increase of 10 when available. The counter counts detected markers, not successful prints. The synthetic raster contains no shipping data. Validate actual shipping labels separately before rollout. Warehouse and other phones can still send their own profiles.

## Publish a field build

Push to `fix/white-roll-field-test` in MertArtun/mobile-zebra-qln420-white-labels. Keep the repository public for anonymous access from phones. The **Zebra ROLL distribution** workflow runs unit tests and lint, then publishes the signed APK and its checksum manifest together. Keep the latest release reserved for this channel. The app checks on open and every minute while in the foreground. You can also tap **Check for updates**.

For a local debug build, use JDK 17 and Android SDK 34. Run `sh gradlew -PfieldTest=true testDebugUnitTest assembleDebug lintDebug` from a clean source copy without tracked Gradle build outputs. Local debug APKs are unsuitable for in-place updates from this channel. Keep the dedicated ROLL signing key backed up and separate from Warehouse signing.

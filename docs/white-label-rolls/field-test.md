# QLn420 white roll field test · 4.27-roll.1

Use the FMNA+ Zebra ROLL APK attached to the v4.27-roll.1 pre-release. The old APK tracked under app/build predates this test. The new app has its own printer profiles, opens directly on the printer screen and has no Internet permission. It does send commands to the physical printer. Test one QLn420 at a time.

1. Photograph the printer profile in Warehouse, then disconnect Warehouse and any other phone from that printer. Record the stock dimensions and gap in mm. Select the same printer in ROLL and connect.
2. Choose **Read Zebra settings**. Keep the lid closed. Choose **FEED test** and wait for the prompt. Press FEED twice, waiting for each advance. Answer the alignment question. Copy the initial log before making changes.
3. For white die-cut stock, select **Gap / web sensing** and enter the actual label height without the gap. Run **Calibrate labels** once. This feeds stock and can save printer settings. An unchanged, unreadable, shorter or more than 8% longer measurement will not trigger a save command. If the app cannot confirm calibration, stop and send the log before changing anything else.
4. After a successful calibration, disconnect, power-cycle the printer, reconnect, read settings again and repeat FEED. If alignment is correct, choose **Print 10 test labels**. Check the saved profile in the confirmation. Let all ten finish before answering. Read the settings again.
5. Record blanks, skipped numbers, and the distances from the top perforation to the first black line on labels 1 and 10. Use **Add note** and **Copy all**. Do not include customer data. Disconnect ROLL.

A clean trial has all numbers 1–10, both horizontal lines on each label, no blanks, less than 5 mm drift, and a marker increase of 10 when available. The counter counts detected markers, not successful prints. The synthetic raster contains no shipping data. Validate actual shipping labels separately before rollout. Warehouse and other phones can still send their own profiles.

## Build

From a clean source copy without tracked build outputs, point the Android SDK path at SDK 34 and use JDK 17. Run `sh gradlew -PfieldTest=true testDebugUnitTest assembleDebug lintDebug`. Verify the APK package is `com.fmna.zebraqln420.rolltest`, version code 9139, with Bluetooth and without Internet permission. This field APK uses a debug signature and has no production update path.

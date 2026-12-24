# Raahi Local

Double-click Start-Raahi.cmd on Windows. Alternatively, from the repository root with Node 26, install dependencies once with `npm ci --prefix web --ignore-scripts`, then run `node web/server.cjs` and open http://localhost:5180/. Use the demo buttons for fictional data only. The local SQLite file is web/campus.sqlite. This prototype has a separate datastore from the original Firebase app. Sessions expire after eight hours or server restart. Run `node web/test.cjs` for isolated API tests.

For a new college, select **Admin sign in → Register a college**. Enter the college name and an admin password. Add a building, publish rooms and create student accounts under Manage. Use a unique roll per student. Room CSV uses six plain comma-separated columns without headers or quoted commas. The final faculty field is optional.

    105,Java classroom,1,CLASSROOM,48,Dr Roy

Under Exams enter unique rolls separated by commas or newlines, select rooms, allocate, optionally swap assignments and publish. Students select their college by name and sign in with their roll number and password. Refresh to see changes. Only publish verified entries. Assigned rooms stay locked. Remove a draft before changing its rooms. Published exams cannot be removed from this interface.

## Maps and account access

- Select **Manage → Upload campus map** to add a JPG or PNG up to 12 MB. Select an existing building or enter a new name and click its location. Check every pin before publishing. Visitors and exam candidates can view this map without signing in.
- Under Manage, open Edit buildings to enter real coordinates. Map percentages are independent of GPS. Add verified walking paths between rooms and mark step-free connections. The router uses only saved connections.
- Upload a JPG or PNG per floor. Students can expand the plan under the selected building. Plans are visual references. Routes use the separate path data.
- Download room QR codes under Manage. Scan them in Directions to set a start. GPS suggests a mapped building within 1 km. Confirm the room manually. The sample campus is fictional. The Maps link opens external walking directions.
- Ask Raahi runs a small local intent classifier and searches campus records. Try ?Room 105 kahan hai?? or ?My exam seat?. It cannot answer general questions.
- After registering, generate a recovery code under Account and store it privately. Forgot password accepts it once. A college administrator can also reset student access under Manage. Keep a copy of the administrator recovery code. The demo accounts have fixed passwords.


## Install on a laptop or phone

Visit [Raahi](https://raahi-campus.onrender.com/) in a regular browser window. Use the download icon at the top right and select **Install on this device** if offered. Otherwise follow the on-screen instructions. On iPhone or iPad, use Safari's Share menu and choose **Add to Home Screen**. On Android, the same menu in Raahi also offers a signed APK.

The web app opens in its own window. Campus data requires internet access. The service worker shows a retry page when offline and does not cache personal data. Run `node web/tests/install.cjs` from the project root for local checks, or append `--live` to check the deployed build and downloaded APK.

## Online Android client

Download the signed [Raahi APK](https://raahi-campus.onrender.com/Raahi.apk) on Android 8 or later. It opens the hosted Raahi preview over HTTPS and needs internet access. The online preview uses temporary storage.

To update the Android wrapper, increment the version in `web/android/hosted/AndroidManifest.xml` and run `web/android/build.ps1 -Hosted` on the original Windows signing profile. Keep `.gradle/raahi-release.p12` and its Windows-protected `.gradle/raahi-release.dpapi` out of Git. Back up the signing key and recovery information securely. The build verifies the APK before copying it to `web/android/Raahi.apk`. Deploy that file with the same server. Web-only changes do not require an APK update.

## Local Android client

Run Start-Raahi.cmd first, then connect one authorized Android test phone and double-click Run-Raahi-USB.cmd to install and open the local client. The separate native Firebase debug APK under app/build/outputs/apk/debug uses its original backend.

Build the local client with web/android/build.ps1 using JDK 17, Android SDK 37.0 and build tools 36.0.0. The APK loads the local server in a WebView. Keep the PC server running and connect a test device with authorized USB debugging. From the project root run in PowerShell

    .\.gradle\sdk\platform-tools\adb.exe reverse tcp:5180 tcp:5180
    .\.gradle\sdk\platform-tools\adb.exe install -r build\local\Raahi-Local.apk

Open Raahi Local. Repeat reverse after reconnection. The APK is for local development only. Do not enter real student records. Local HTTP, public demo credentials and self-registration require a production deployment review.

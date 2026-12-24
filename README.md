# Raahi

Raahi helps campus visitors and exam candidates find buildings and rooms. Students can sign in to see assigned seats. Administrators manage maps, verified paths and exams.

## Local web app

Install Node.js 26 and run `Start-Raahi.cmd` on Windows, or follow the [local setup guide](web/README.md). Open http://127.0.0.1:5180/. Choose **College student** or **Admin sign in** for the demo buttons. Use fictional data only.

The local SQLite database and uploaded maps stay on the device. A fresh checkout starts with a sample campus.

## Android app

This contains everything you need to run your app locally.

View your app in AI Studio: https://ai.studio/apps/371f7cc3-d063-4c92-9548-d528ff270c03

## Run Locally

**Prerequisites:**  [Android Studio](https://developer.android.com/studio)


1. Open Android Studio
2. Select **Open** and choose the directory containing this project
3. Allow Android Studio to fix any incompatibilities as it imports the project.
4. Supply the Firebase Android configuration locally as `app/google-services.json`. This project uses Firebase AI Logic and App Check.
5. Remove this line from the app's `build.gradle.kts` file: `signingConfig = signingConfigs.getByName("debugConfig")`
6. Run the app on an emulator or physical device
7. If you have already published your app in AI Studio, please [request upload key reset](https://support.google.com/googleplay/android-developer/answer/9842756#zippy=%2Crequest-an-upload-key-reset) in Google Play Console.

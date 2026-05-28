# Expense Tracker Installation & User Guide

This guide details how to install, build, run, and configure the Personal Expense Tracker application.

---

## 1. Prerequisites

- **Android SDK:** API 24 (Android 7.0) minimum, API 36 target.
- **Java JDK:** Java 17 or Java 21 (Android Studio Bundled JBR 21 is recommended).
- **Android Studio:** Ladybug (2024.2.1) or newer recommended.

---

## 2. Importing into Android Studio

1. Open Android Studio.
2. Select **File > Open** (or **Open an Existing Project** from the Welcome screen).
3. Navigate to the root directory where you cloned/extracted the project: `C:\Users\ashir\Downloads\mo`.
4. Click **OK**. Android Studio will import the project and index the files.
5. Gradle will sync automatically. If it asks to download Gradle wrapper, allow it.

---

## 3. Running the App on an Emulator/Device

### Option A: Via Android Studio (Recommended)
1. Connect a physical Android device via USB (with **USB Debugging** enabled in Developer Options), or start an Android Virtual Device (AVD) from the Device Manager.
2. Click the **Run** button (green play icon in the top toolbar).
3. Android Studio will build the debug APK and deploy it directly to the device.

### Option B: Build APK via Command Line
To compile and generate the APK files manually from the terminal:

**On Windows (PowerShell):**
```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "C:\Users\ashir\AppData\Local\Android\Sdk"
.\gradlew assembleDebug
```

After compilation, the installable APK will be available at:
`[project-root]/app/build/outputs/apk/debug/app-debug.apk`

---

## 4. How to Install the APK on your Phone

1. Transfer the compiled `app-debug.apk` file to your Android phone via USB, email, or a sharing service.
2. On your phone, open a File Manager and navigate to the APK file.
3. Tap on the APK file. If prompted with a warning about "installing from unknown sources," go to settings and toggle **Allow from this source**.
4. Tap **Install** and then **Open** to launch the Expense Tracker!

---

## 5. Security & Biometrics Configuration

1. Launch the app and click **Continue as Guest (Offline Mode)** on the login screen.
2. Navigate to the **Settings** tab (gear icon in bottom navigation bar).
3. Toggle **App PIN Protection** on. You will be prompted to enter and confirm a 4-digit PIN.
4. Toggle **Biometric Lock** on. The app will now trigger your phone's native fingerprint/facial recognition prompt whenever you reopen the app!

---

## 6. How to Export Reports

1. Add a few transactions in the **Dashboard** or **Expenses** tab.
2. Navigate to the **Analytics** tab (bar chart icon in bottom navigation bar).
3. Scroll down to **Statements & Exports**.
4. Tap **CSV** to export a comma-separated values spreadsheet, or **PDF** to compile a multi-page financial statement.
5. The system sharing dialog will appear, allowing you to share/email the file or save it directly to your device's downloads folder.

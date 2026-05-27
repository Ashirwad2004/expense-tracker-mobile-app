# Expense Tracker - Clean Architecture Android App

A production-ready, offline-first personal expense tracking application built for Android.

## Features

- **Authentication & Fallback:** 
  - Supports Email Login/Registration, Google Sign-In, and Guest Mode.
  - Built with dynamic manual Firebase Auth initialization, meaning the app compiles instantly without requiring a `google-services.json` file.
  - Automatic offline login fallback to local encrypted credentials when network connectivity is lost.
- **Dashboard Overview:** 
  - Dynamic balance calculator, weekly/monthly spending stats, linear budget limits progress indicator, warning notifications, and recent transaction log.
- **Expense Management:** 
  - Add, edit, or delete transactions with amount entry, native DatePickerDialog, payment method select chips, notes, and category filters.
- **Budgeting System:** 
  - Setup overall monthly budget limits and category-specific budget bounds. Generates warning indicators when spending exceeds 85% of set limits.
- **Visual Analytics:** 
  - Beautiful custom Canvas-based interactive Pie Charts and Weekly Bar Charts with scale formatting.
- **Data Export:** 
  - Native multi-page PDF generation (drawn using `PdfDocument`) and CSV report writer. Uses FileProvider to launch intent-based share menus.
- **Security Lock:** 
  - Double security barrier supporting a 4-digit PIN lock screen and native Biometric prompt validation.

---

## Tech Stack

- **Language:** Kotlin
- **UI Framework:** Jetpack Compose with Material 3 (Material Design)
- **Architecture:** Clean Architecture (Domain, Data, Presentation layers) + MVVM pattern
- **Local Storage:** Room Database (Room KTX, SQLite)
- **Security:** Android Keystore + EncryptedSharedPreferences (AES-256)
- **Background Tasks:** WorkManager for periodic and manual synchronizations
- **Auth Service:** Firebase Auth (free tier) + Google Sign-In

---

## Folder Structure

```
├── app
│   ├── build.gradle.kts (App Gradle build configurations)
│   └── src
│       └── main
│           ├── AndroidManifest.xml (Permissions & Activity declaration)
│           ├── java/com/personal/expensetracker
│           │   ├── ExpenseApp.kt (App setup, DI container, WorkManager)
│           │   ├── data
│           │   │   ├── database (Room DB configuration, DAOs, Entities)
│           │   │   ├── repository (Room & Firebase Auth implementations)
│           │   │   ├── security (Biometrics, PIN hashing, encryption)
│           │   │   └── sync (WorkManager SyncWorker)
│           │   ├── di
│           │   │   └── AppContainer.kt (Manual DI container)
│           │   ├── domain
│           │   │   ├── model (Core Business Entities)
│           │   │   ├── repository (Contract interfaces)
│           │   │   └── usecase (Domain use cases)
│           │   └── ui
│           │       ├── MainActivity.kt (Entry activity)
│           │       ├── components (Custom canvas charts, UI states)
│           │       ├── navigation (Screens & NavGraph definitions)
│           │       ├── screens (Auth, Dashboard, Expense, Budget, Analytics, Settings)
│           │       └── theme (Color schemes, Typography, Themes)
│           └── res (Vector drawables, themes, XML configurations)
```

---

## How to Set Up Real Firebase Auth

By default, the app is initialized with mock configurations in `ExpenseApp.kt` so it compiles immediately. To hook it up to your real Firebase project:

1. Create a project in the [Firebase Console](https://console.firebase.google.com/).
2. Add an Android app and register the package name: `com.personal.expensetracker`.
3. Download `google-services.json` and place it in the `app/` folder.
4. Enable the Google Services Gradle plugin in `build.gradle.kts`:
   - Uncomment the plugin `alias(libs.plugins.google.services)` or simply keep the manual initialization code and update the keys inside the `FirebaseOptions.Builder` inside [ExpenseApp.kt](file:///c:/Users/ashir/Downloads/mo/app/src/main/java/com/personal/expensetracker/ExpenseApp.kt).
5. Enable **Email/Password** and **Google** Sign-in methods in the Firebase Authentication console.

---

## Build Instructions

To build the APK from command-line, configure the environment variables (`JAVA_HOME` and `ANDROID_HOME`) and run the Gradle wrapper:

### Windows PowerShell:
```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "C:\Users\ashir\AppData\Local\Android\Sdk"
.\gradlew assembleRelease
```

The compiled APK will be located at:
`[project-root]/app/build/outputs/apk/release/app-release-unsigned.apk`
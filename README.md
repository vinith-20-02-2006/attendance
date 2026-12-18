# AttendTrack — Student Attendance & Daily Task Reporting (Android)

AttendTrack is a native Android application built with **Kotlin** and **Jetpack Compose (Material 3)**, backed by an on-device **SQLite** database (`AttendTrackDbHelper`) and persistent session storage (`SessionManager`).

## Login Portals & Demo Credentials

The app provides two completely separate login flows from the initial portal screen:

1. **Student Portal** (Student accounts only — Admin accounts are rejected here)
   - `alex.m` / `student123` — *Alex Mercer* (`CS-2026-01`, starts unchecked-in today so you can test live check-in, report submission, and check-out)
   - `priya.s` / `student123` — *Priya Sharma* (`CS-2026-02`, already checked in today)
   - `liam.o` / `student123` — *Liam O'Connor* (`CS-2026-05`, absent today)
   - New students can also register via **Create an account** on the Student Login screen.

2. **Admin Portal** (Admin accounts only — Student accounts are rejected here)
   - `admin` / `admin123` — *Dr. Elena Vance*

---

## Implemented Features

### Student Dashboard
- **Daily Check-In & Check-Out (`Today` tab)**: One-tap check-in and confirmed check-out with exact recorded date, time, optional session notes, and calculated duration.
- **Submit & Update Daily Task Report (`Today` & `Reports` tabs)**: Submit task title, work summary, hours spent, and blockers for today; update today's report (or revise any report marked *Needs Revision*) at any time.
- **Personal Attendance History (`History` tab)**: Present/Absent summary metrics and chronological log showing exact check-in and check-out timestamps.
- **Task Report Archive (`Reports` tab)**: Filter reports by review status (`All`, `Pending Review`, `Approved`, `Needs Revision`) and inspect admin feedback.

### Admin Dashboard
- **Daily Attendance Overview (`Attendance` tab)**:
  - Interactive date navigation (previous/next day arrows, `Today` jump, and Material 3 calendar date picker).
  - Unmistakable **Total**, **Present** (green), and **Absent** (red) count cards with attendance ratio bar.
  - Full student list showing exact check-in and check-out timestamps (or explicit **Absent** status) for the selected day, with search and `All / Present / Absent` filters.
- **Task Report Review (`Reports` tab)**: Filter submitted reports by date and review status, view the student's attendance timestamps alongside their report, and save review decisions (`Approved`, `Needs Revision`, `Pending Review`) with written feedback.
- **Student Directory (`Students` tab)**: Search all enrolled students, tap any student to open their full historical attendance & task log (`StudentDetailScreen`), or tap **+ Add Student** to enroll new student accounts.

---

## Data Storage & Multi-Device Backend Setup

### Out-of-the-box Persistence (Single Device / Local SQLite)
- All accounts (with PBKDF2-HMAC-SHA256 salted password hashes), attendance check-in/check-out records, and task reports are persisted locally on the device in `attendtrack.db` (`app/src/main/kotlin/com/attendtrack/app/data/local/AttendTrackDbHelper.kt`).
- Active login sessions persist across app restarts via `SharedPreferences` (`SessionManager.kt`).
- Because records live on the device, the APK works immediately offline with zero external setup.

### Required Setup for Multi-Device Production Sync
If students check in from their own phones while an administrator monitors from a separate phone, you must connect a shared remote backend (for example **Firebase Firestore + Firebase Auth**, **Supabase**, or a **REST API + PostgreSQL/MySQL**):
1. Create a remote project (e.g., Firebase project with Authentication & Firestore, or a Supabase project) and add its client SDK and configuration file (such as `app/google-services.json` for Firebase or API base URL/keys in `local.properties`).
2. Implement `AttendanceRepository` (`app/src/main/kotlin/com/attendtrack/app/data/repository/AttendanceRepository.kt`) with your remote client (optionally keeping `AttendTrackDbHelper` as an offline cache) and wire it in `AttendTrackApp.kt`.
3. Add `<uses-permission android:name="android.permission.INTERNET" />` in `app/src/main/AndroidManifest.xml`.

---

## Building the APK & Installing on Android

### Prerequisites
- **JDK 17** (`JAVA_HOME`)
- **Android SDK** (`ANDROID_HOME`) with Platform API 37 / 36 and Build-Tools

### Build Commands (Windows PowerShell)
```powershell
$env:JAVA_HOME = "$env:LOCALAPPDATA\Android\jdk-17"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"

# Run unit tests
.\gradlew.bat testDebugUnitTest

# Build installable Debug APK
.\gradlew.bat assembleDebug
```
The compiled debug APK is output to:
`app\build\outputs\apk\debug\app-debug.apk`

For a signed **Release APK**, configure a signing keystore in `app/build.gradle.kts` (`signingConfigs`) and run `.\gradlew.bat assembleRelease`.

### Installing on an Android Device
- **Option A — USB / ADB**: Enable *Developer Options* and *USB Debugging* on your Android phone, connect via USB, and run:
  ```powershell
  adb install -r app\build\outputs\apk\debug\app-debug.apk
  ```
- **Option B — Direct APK Transfer**: Copy `app-debug.apk` to your phone (via USB, Drive, or email), open it in the device's Files app, and allow *Install unknown apps* when prompted.

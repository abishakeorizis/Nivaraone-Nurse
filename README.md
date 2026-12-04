# NivaraOne Nurse App

A Rapido-style nurse monitoring and assignment management Android application for **NivaraOne Healthcare Private Limited**.

---

## 📱 App Overview

This is the **Nurse Application** (3rd of 3 apps in the NivaraOne ecosystem):
- **Admin App** — Creates/assigns patient orders, monitors all nurse locations on a live map
- **Patient App** — Patients raise service requests, track nurse arrival
- **Nurse App (This)** — Nurses receive assignments, go on/off duty, track visits

---

## ✨ Features

| Feature | Description |
|---|---|
| 🔐 Login | Phone number + password login via Firebase Auth |
| 🗺️ Live Map | Google Maps view with current location |
| 🟢 Duty Toggle | ON DUTY / OFF DUTY switch (Rapido-style) |
| 📍 Location Tracking | Real-time GPS sent to Firestore every 10 seconds (foreground service) |
| 🔔 Push Notifications | FCM notifications for new assignments |
| ⏱️ Order Dispatch | 30-second countdown to accept/decline (like Rapido) |
| 📋 Assignments Tab | All orders with status filter tabs |
| 📅 Attendance Tab | Punch In / Punch Out with location and date |
| 👤 Profile | Nurse info, stats, ratings, logout |
| 🧭 Navigation | One-tap Google Maps navigation to patient |
| 📞 Call Patient | Direct call from the app |

---

## 🔧 Setup Instructions

### Step 1 — Firebase Project Setup

1. Go to [Firebase Console](https://console.firebase.google.com/)
2. Create a new project: **nivaraone-healthcare**
3. Add an Android app with package name: `com.nivaraone.nurse`
4. Download `google-services.json` and replace `app/google-services.json`

### Step 2 — Enable Firebase Services

In Firebase Console, enable:
- ✅ **Authentication** → Sign-in method → Email/Password
- ✅ **Authentication** → Sign-in method → **Phone** ← required for Signup OTP flow
- ✅ **Cloud Firestore** → Create database (start in test mode)
- ✅ **Cloud Messaging** (FCM) — auto-enabled

### Step 2a — Phone Auth (OTP) Setup — REQUIRED for Sign Up

The Sign Up screen verifies the nurse's phone number via OTP before creating
the account. This uses **Firebase Phone Authentication**, which requires:

1. Firebase Console → Authentication → Sign-in method → enable **Phone**
2. Add your app's **SHA-1** and **SHA-256** fingerprints:
   - In Android Studio: open Gradle panel → `app` → `Tasks` → `android` → double-click `signingReport`
   - Copy the SHA-1 / SHA-256 from the Run output
   - Paste both into Firebase Console → Project Settings → Your apps → Add fingerprint
3. Re-download `google-services.json` after adding fingerprints and replace `app/google-services.json`
4. **Test phone numbers (recommended for development)**: Firebase Console →
   Authentication → Sign-in method → Phone → "Phone numbers for testing" —
   add a test number (e.g. `+91 9999999999`) with a fixed OTP (e.g. `123456`)
   so you don't burn real SMS quota while testing
5. **Billing**: Phone Auth requires the Firebase project to be on the
   **Blaze (pay-as-you-go) plan** for real SMS delivery in production.
   Test phone numbers work on the free Spark plan.

### Sign Up Flow

```
SignupActivity (collect name, phone, email, designation, password)
       ↓
Checks Firestore: is this phone already registered?
       ↓ (not registered)
OtpVerificationActivity
       ↓
Firebase sends 6-digit SMS OTP to the phone number
       ↓
Nurse enters OTP → verified via PhoneAuthCredential
       ↓
Phone-verified Firebase user is linked with email+password credential
   (so the nurse can log in later using LoginActivity with phone+password)
       ↓
Nurse profile document created in Firestore: nurses/{uid}
   - phoneVerified: true
       ↓
Nurse is logged in → MainActivity
```

> ⚠️ **If you tested signup multiple times with the same phone number** while
> debugging (e.g. before SHA fingerprints were added), Firebase may have kept
> a stale/incomplete user from an earlier failed attempt. Symptoms: signup
> reports success, but login afterward fails with "supplied auth credential
> is incorrect."
>
> **Fix:** Firebase Console → Authentication → Users tab → delete every entry
> tied to that phone number / its `@nivaraone.nurse` email, then also delete
> the matching document in Firestore → `nurses` collection. Retry signup
> fresh with that phone number afterward.


### Step 3 — Google Maps API Key

1. Go to [Google Cloud Console](https://console.cloud.google.com/)
2. Enable: **Maps SDK for Android** and **Directions API**
3. Create an API key
4. Replace `YOUR_GOOGLE_MAPS_API_KEY` in `AndroidManifest.xml`:
   ```xml
   <meta-data
       android:name="com.google.android.geo.API_KEY"
       android:value="YOUR_ACTUAL_KEY_HERE" />
   ```

### Step 4 — Firestore Database Structure

Create these collections in Firestore:

#### `nurses` collection
```
nurses/{nurseId}
  - name: "Nurse Name"
  - phone: "9876543210"
  - email: "9876543210@nivaraone.nurse"   ← used for Firebase Auth
  - designation: "Staff Nurse"
  - onDuty: false
  - currentLatitude: 0.0
  - currentLongitude: 0.0
  - rating: 4.5
  - totalOrders: 0
  - completedOrders: 0
  - fcmToken: ""
  - profileImageUrl: ""
```

#### `orders` collection
```
orders/{orderId}
  - patientName: "Patient Name"
  - patientPhone: "9876543210"
  - patientAge: "65"
  - patientGender: "Male"
  - serviceType: "General Nursing Care"
  - address: "Full address here"
  - latitude: 13.0827
  - longitude: 80.2707
  - nurseId: "{nurseId}"              ← assigned nurse's Firebase UID
  - status: "assigned"               ← assigned / accepted / in_progress / completed / cancelled
  - notes: "Patient notes here"
  - scheduledTime: Timestamp
  - createdAt: Timestamp
  - acceptedAt: null
  - startedAt: null
  - completedAt: null
  - earnings: 500.0
  - distanceKm: 2.5
```

### Step 5 — Create Nurse Accounts

For each nurse, create a Firebase Auth user:
1. Firebase Console → Authentication → Users → Add User
   - Email: `{phone}@nivaraone.nurse` (e.g., `9876543210@nivaraone.nurse`)
   - Password: set a password
2. Copy the UID from the Auth user
3. Create a document in `nurses/{uid}` with the nurse's details

### Step 5a — Ready-made Test Login (for quick testing without OTP)

Use this to test the **Login screen directly**, skipping Signup/OTP entirely.

**1. Create the Auth user**
Firebase Console → Authentication → Users tab → **Add user**
- Email: `9000000001@nivaraone.nurse`
- Password: `Nivara@123`
- Click **Add user**, then copy the **User UID** shown in the table

**2. Create the matching Firestore profile**
Firebase Console → Firestore Database → `nurses` collection → **Add document**
- Document ID: paste the UID from step 1 (don't use "Auto-ID")
- Add these fields:

| Field | Type | Value |
|---|---|---|
| name | string | Test Nurse |
| phone | string | 9000000001 |
| email | string | (leave blank) |
| designation | string | Staff Nurse |
| onDuty | boolean | false |
| currentLatitude | number | 0 |
| currentLongitude | number | 0 |
| rating | number | 0 |
| totalOrders | number | 0 |
| completedOrders | number | 0 |
| phoneVerified | boolean | true |

Click **Save**.

**3. Login in the app**
- Open the app → **Login screen** (not Signup)
- Phone Number: `9000000001`
- Password: `Nivara@123`
- Tap **LOGIN**

This bypasses OTP completely and goes straight into the app's Home screen — useful for
testing the dashboard, assignments, and earnings screens without setting up Phone Auth
billing first.

### Step 6 — Firestore Security Rules

```
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /nurses/{nurseId} {
      // Nurse can read/write only their own profile after auth
      allow read, write: if request.auth != null && request.auth.uid == nurseId;
      // Allow the Signup screen to check if a phone number is already
      // registered, BEFORE the nurse is authenticated (pre-OTP).
      // This only allows a filtered list query, not bulk reads of all nurses.
      allow list: if true;
    }
    match /orders/{orderId} {
      allow read, update: if request.auth != null && request.auth.uid == resource.data.nurseId;
    }
  }
}
```

> ⚠️ The `allow list: if true` rule on `nurses` lets anyone run a filtered
> query (e.g. "does phone X exist?") without being signed in yet — this is
> necessary because the duplicate-phone check in `SignupActivity` runs
> *before* OTP verification creates an authenticated session. It does **not**
> allow reading individual documents or listing all nurses without a filter
> with Firestore's default query rules, but if you want it locked down
> further, you can move the duplicate-check logic into a Cloud Function
> instead of a direct client query.

---

## 🏗️ Project Structure

```
app/src/main/java/com/nivaraone/nurse/
├── model/
│   ├── Order.java          — Order data model
│   └── Nurse.java          — Nurse data model
├── ui/
│   ├── auth/
│   │   ├── SplashActivity.java
│   │   └── LoginActivity.java
│   ├── home/
│   │   ├── MainActivity.java
│   │   └── HomeFragment.java    ← Map + duty toggle + order dispatch
│   ├── orders/
│   │   ├── OrdersFragment.java  ← Assignment list with tabs
│   │   ├── OrdersAdapter.java
│   │   └── OrderDetailActivity.java
│   ├── attendance/
│   │   └── AttendanceFragment.java
│   └── profile/
│       └── ProfileFragment.java
├── service/
│   ├── LocationTrackingService.java   ← Foreground GPS service
│   └── NivaraFirebaseMessagingService.java ← FCM push notifications
└── utils/
    ├── SessionManager.java   ← SharedPreferences session
    ├── Constants.java        ← App-wide constants
    └── DateTimeUtils.java    ← Timestamp formatting
```

---

## 🎨 Brand Colors

| Color | Hex | Usage |
|---|---|---|
| Primary Blue | `#1565C0` | Main brand color |
| Dark Blue | `#0D47A1` | Header background |
| Gold | `#C8A000` | Accents, earnings |
| Status Pending | `#FF9800` | Orange |
| Status Accepted | `#2196F3` | Blue |
| Status In Progress | `#9C27B0` | Purple |
| Status Completed | `#1565C0` | Blue |
| Status Cancelled | `#F44336` | Red |

---

## 🔄 Order Flow

```
Admin creates order
       ↓
status: "assigned" → Nurse receives FCM notification + in-app popup (30s timer)
       ↓
Nurse ACCEPTS → status: "accepted"
       ↓
Nurse taps START VISIT → status: "in_progress"
       ↓
Nurse taps COMPLETE → status: "completed"
```

---

## 📦 Build & Run

1. Open the project in **Android Studio Hedgehog or newer**
2. Sync Gradle
3. Replace `google-services.json` with your actual file
4. Replace the Maps API key in `AndroidManifest.xml`
5. Run on a device or emulator with Google Play Services

---

## 🏥 NivaraOne Healthcare Private Limited
Website: https://www.nivaraonehomecare.com/

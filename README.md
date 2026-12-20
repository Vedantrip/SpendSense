# SpendSense 💸

**SpendSense** is a modern, privacy-focused, offline-first personal finance and expense tracking Android application built with **Jetpack Compose** and **Kotlin**. It helps users monitor daily spending, predict end-of-month budget forecasts, manage digital UPI wallets with instant QR code generation, and analyze category breakdowns—all completely on-device without requiring an internet connection.

---

## 🌟 Key Features

### 📊 1. Home Dashboard
* **Monthly Budget Tracking:** Monitor overall spending vs. set monthly budget in real time.
* **Daily Pace Indicator:** Compare actual daily spend rate against recommended safe daily limits.
* **Category Breakdown:** Interactive category visual charts for instant distribution visibility.
* **Quick Access:** Fast access to log new expenses or jump directly into Forecast and History views.

### 🔮 2. Predictive Forecasting & Insights
* **Intelligent Forecast Engine:** Driven by , analyzing historical velocity and days remaining in the month.
* **End-of-Month Projections:** Predicts whether you will finish under or over budget based on current daily spending trends.
* **Actionable Advice:** Real-time financial insights alerting users to budget health, spending spikes, or savings opportunities.

### 💳 3. UPI Wallet & Offline QR Generator
* **UPI Wallet Integration:** Store payee name and UPI Virtual Payment Address (VPA).
* **On-Device QR Generation:** Generates offline UPI payment QR codes using ZXing.
* **Income & Received Funds Log:** Track incoming funds to calculate true net balances for the month.

### 📜 4. Expense History & Data Portability
* **Filter & Search:** View and filter past transactions by category.
* **Undoable Deletions:** Single-tap instant "Undo" snack-bars to restore accidentally deleted expenses.
* **Backup & Restore:** Full JSON backup creation and restoration to keep your financial data safe and portable.
* **CSV Import Support:** Import expense records directly from CSV formatted data .

### ⚡ 5. Smart Integrations & Quick Logging
* **Share Intent Parsing (`ACTION_SEND`):** Share payment SMS or transaction text from any app to automatically pre-fill expense drafts.
* **App Launcher Shortcuts (`ACTION_QUICK_ADD`):** Quick-add launcher shortcut for logging expenses directly from your Android home screen.
* **Background Spending Alerts:** Uses via `WorkManager` for daily automated spending checks.

---

## 🛠️ Architecture & Tech Stack

SpendSense is built using modern Android development practices and Jetpack libraries:

* **Language:** Kotlin 2.x
* **UI Framework:** with Material 3 styling and Edge-to-Edge display enablement.
* **State & ViewModel:** Android Jetpack `ViewModel` with Kotlin `StateFlow` and Coroutines for Unidirectional Data Flow (UDF).
* **Background Tasks:** Android Jetpack `WorkManager` for periodic background alerts.
* **Offline Storage:** SharedPreferences JSON storage for repository persistence.
* **QR Code Rendering:** `com.google.zxing:core` for offline vector-based QR rendering.
* **Target SDK:** Android 16 (API 36) / Minimum SDK: Android 8.0 (API 26)


## 🚀 Building & Running the Project

### Prerequisites
* **Android Studio:** Ladybug (2024.2) or newer recommended.
* **JDK:** Java 17 or higher.
* **Android SDK:** API 36 SDK installed.

### Steps
1. **Clone the repository:**
   ```bash
   git clone <repository-url>
   cd SpendSense
   ```

2. **Open in Android Studio:**
   - Open Android Studio and select **Open**.
   - Navigate to the `SpendSense` project folder.

3. **Build the project via Gradle:**
   - Command line:
     ```bash
     ./gradlew assembleDebug
     ```
   - Or run the `app` module directly from Android Studio.

4. **Run Unit Tests:**
   ```bash
   ./gradlew test
   ```

---

## 🔒 Privacy & Security

SpendSense is designed with an **offline-first & privacy-first approach**:
* **No Cloud Dependencies:** All transaction records, wallet information, and budget settings remain local on your device.
* **No Account Required:** Start tracking expenses instantly without registering or signing in.
* **Offline QR Code Generation:** QR codes are generated directly on-device without sending sensitive UPI IDs to remote servers.

---

## 📄 License

This project is licensed under the MIT License.

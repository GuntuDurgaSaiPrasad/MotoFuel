# MotoFuel — Android Bike & Car Fuel, Expense & Mileage Tracker

A native Android app (Kotlin + Jetpack Compose + Material 3) with **4×2 (resizable to 4×4) & 2×2 home-screen widgets**, designed for **any bike or car** in India (**₹ INR** currency).

## Features (v1.7.0)

- **Home-Screen Widgets (App + Widget synced themes)**
  - **Dashboard Widget** (4×2, resizable up to 4×4): Last-tank mileage (`km/L`), delta vs avg, overall avg, monthly spend (`₹`), cost/km, color-coded remaining range + estimated days left, service/maintenance countdown, quick **`Odo`** button, and quick **`+ Fill`** overlay
  - **Compact Widget** (2×2): Mileage, monthly spend, range bar, and quick **`+`** button
  - **Glass / Opacity Slider** (`25%`–`100%`) to blend cleanly over any wallpaper
- **4 Built-In Themes**
  - **Titanium Frost** *(default)* — daylight silver-white with cobalt blue & teal
  - **Rally Dakar** — desert night with rally orange & sand gold
  - **Cyber Neon** — midnight indigo with electric cyan & hot magenta
  - **Stealth Matte** — pure AMOLED black with acid-lime telemetry
- **Smart Pump Calculator & Date Picker**
  - Pre-fills last `price/L` — type **either** Liters **or** Total Cost (`₹`) and the other auto-calculates
  - Backdate any fill-up with the built-in date picker
- **Service & Invoice Tracker with Offline OCR**
  - Log oil changes, chain lube, brake pads, air filter, tires, insurance & PUC/Reg
  - **Share-to-MotoFuel** from any service app, Files, Gallery, or WhatsApp
  - On-device **PDF & photo OCR** (`PdfRenderer` + Google ML Kit) auto-reads cost, invoice #, odometer & date — plus **`See text`** viewer and **`View Invoice`** button
  - One-tap service interval presets for **bikes & cars** (`3,000 km`, `6,000 km`, `10,000 km`)
- **Insights, Charts, Backup & Alerts**
  - **Mileage Trend** & **6-Month Fuel Spend** charts + **Best/Worst Tank** & **Avg Ride/Day**
  - **One-tap Backup & Restore (JSON)** + **CSV Export**
  - Deduplicated **low-fuel, service & maintenance notifications** with daily background checks

## Download & Install
1. Open the **Releases** section on the right side of this GitHub page.
2. Download **`MotoFuel-v1.7.0.apk`**.
3. Open it on your Android phone → allow **Install unknown apps** if prompted.
4. If Play Protect asks *"App not recognized"*, tap **More details → Install anyway**.
5. Open **MotoFuel** → **Vehicle** tab to set your vehicle name, tank size, service interval, theme & pin the home-screen widget!

## Build from Source
Requirements: JDK 17+ (built with JDK 22) and Android SDK 34 (`build-tools 34.0.0`).
```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```
Output APK: `app\build\outputs\apk\debug\app-debug.apk`

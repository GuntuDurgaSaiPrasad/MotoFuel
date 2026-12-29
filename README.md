# MotoFuel — Android Bike & Car Fuel, Expense & Mileage Tracker

A native Android app (Kotlin + Jetpack Compose + Material 3) with **4×2 (resizable to 4×4) & 2×2 home-screen widgets**, designed for **any bike or car** in India (**₹ INR** currency).

## Features (v2.1.0)

- **Shareable Mileage & Trip Split Cards**: Generate crisp `1080×1350` PNG cards (theme-synced!) straight from **Home** (mileage flex card) and **Map & Directions** (group-ride trip cost split across 1–5 riders, works even before logging any fill-ups!).

- **Traffic-Check Quick Show Mode (`Docs` tab)**: Full-screen, **max-brightness** swipeable card deck (**RC → DL → Insurance → PUC**) with photo/PDF preview, status pill, and 1-tap Open/Share.

- **Live Map, Directions & Trip Fuel Cost (`Home` → Directions button)**: Embedded **OpenStreetMap** (`OSMDroid` — ₹0, zero API keys!) with **nearby-first live place autocomplete** (distance labels, Photon + local Nominatim fallback), expandable full-screen **tap-to-pin** routing, real road distance/ETA (`OSRM`), **Trip Fuel Estimator** (liters, `₹` cost, `Tank OK` / `Refuel` check), 1-tap nearby **`Petrol` / `Service` / `Puncture` / `Parking`**, saved places (`Home`, `Work`), and 1-tap **Start** to launch **Google Maps** voice turn-by-turn navigation!

- **Document Vault (`Docs` tab)**: Store **RC, DL (shared across all vehicles), Insurance, PUC, Warranty & Purchase Invoices** via **Camera, Gallery, or PDF** — with **offline OCR auto-read** (expiry date & doc/plate #), expiry alerts (30 days & expired), **View / Share**, optional **Biometric / PIN Vault Lock**, Undo delete & full **ZIP backup**!

- **Multi-Vehicle Garage**: Track your **bike, car, or scooter** separately — each with its own mileage, tank size, service schedule, fuel logs, and active home-screen widget
- **Home-Screen Widgets (App + Widget synced themes)**:
  - **Dashboard Widget** (4×2, resizable up to 4×4): Mileage (`km/L`), delta vs avg, monthly spend (`₹`), cost/km, range + estimated days left, service countdown, quick **`Odo`** & **`+ Fill`** buttons
  - **Compact Widget** (2×2): Mileage, monthly spend, range bar & quick **`+`** button
  - **Glass / Opacity Slider** (`25%`–`100%`) + **App Icon Long-Press Shortcuts** (*Quick Fill* / *Update Odo*)
- **4 Synced Themes**: **Titanium Frost** *(default)*, **Rally Dakar**, **Cyber Neon**, **Stealth Matte**
- **Smart Fill-Up Logging**:
  - **Fuel Type Tag** (`Petrol`, `XP95 / Prem`, `Diesel`, `CNG`, `E20`) with per-fuel `km/L` comparison
  - **Trip-Meter Mode** (`Odometer` or `Trip km` input)
  - **Smart Pump Calculator** (pre-filled `price/L`, auto-calculates liters ↔ cost) + date picker + **Undo Snackbar** on delete
- **Service & Invoice Tracker with Offline OCR**:
  - Share-to-MotoFuel from any service app, Files, Gallery, or WhatsApp
  - On-device **PDF & photo OCR** (`PdfRenderer` + Google ML Kit) auto-reads cost, invoice #, odometer & date
  - **Export Service History PDF** summary (great for resale!) + service interval presets (`3,000` / `6,000` / `10,000 km`)
- **Insights, Charts, Full ZIP Backup & Updates**:
  - **Mileage Trend**, **6-Month Fuel Spend**, & **Fuel Price (`₹/L`) Trend** charts + **Best/Worst Tank** & **Avg Ride/Day**
  - **Full ZIP Backup & Restore** (saves all vehicles, logs, settings **and attached invoice PDFs/photos!**) + legacy `.json` restore + CSV export
  - Smart **low-fuel, service & maintenance notifications** with daily background checks
  - In-app **Check Updates** (via GitHub Releases) & **Share App** button

## Download & Install
1. Open **Releases** on the right side of this GitHub page.
2. Download the signed **`MotoFuel-v2.1.0-arm64.apk`** (smaller release build for modern 64-bit Android phones).
3. Open it → allow **Install unknown apps** if prompted.
4. If Play Protect shows *"App not recognized"*, tap **More details → Install anyway**.
   *(If upgrading from v1.7.0 debug build: take a **Backup ZIP** in **Vehicle** tab first, uninstall old debug app once, install `v1.8.0` release, then **Restore**. All future v1.8.x+ updates install right over the top with zero data loss!)*

## Build from Source
Requirements: JDK 17+ (built with JDK 22) and Android SDK 34 (`build-tools 34.0.0`).
```powershell
.\gradlew.bat testDebugUnitTest assembleRelease
```

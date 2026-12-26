<div align="center">

# E-Rahab

**Camera-Free Smart Elbow Rehabilitation Brace with Native Google Filament 3D, Real-Time Muscle Pain Highlighting & AI Form Analysis**

[![Android](https://img.shields.io/badge/Android-Kotlin%20%2B%20Compose-3DDC84?logo=android&logoColor=white)](android/)
[![3D Engine](https://img.shields.io/badge/3D-Google%20Filament%201.56-0A84FF?logo=google&logoColor=white)](android/app/src/main/java/com/rehabbrace/app/ui/Arm3DFilamentView.kt)
[![Hardware](https://img.shields.io/badge/Hardware-ESP32--C3%20%2B%20Dual%20MPU6050-0EA5E9?logo=espressif&logoColor=white)](docs/elbow_brace_component_arrangement.png)
[![ML](https://img.shields.io/badge/ML-99.4%25%20Accuracy-FA2D48?logo=scikit-learn&logoColor=white)](ml/)
[![BLE](https://img.shields.io/badge/Protocol-BLE%205.0%20(50%20Hz)-0A84FF?logo=bluetooth&logoColor=white)](#ble-gatt-protocol)

*Sign up → 1-tap BLE pair → Live 3D muscle pain highlighting → Sensor-only guided exercises with Voice Coach & zero camera.*

</div>

---

## Visual Showcase

| Dual-Pod Hardware Arrangement | Live Pain Map (Native Google Filament) |
|:---:|:---:|
| ![Hardware Arrangement](docs/elbow_brace_component_arrangement.png) | <img src="docs/app_3d_preview.png" width="280" alt="E-Rahab Live Pain Map"/> |

| Right Arm HD Anatomy | Left Arm HD Anatomy |
|:---:|:---:|
| <img src="docs/right_arm_preview.png" width="240" alt="Right Arm Anatomy"/> | <img src="docs/left_arm_preview.png" width="240" alt="Left Arm Anatomy"/> |

---

## What's Inside the App

- **100% Native Kotlin + Jetpack Compose** *(zero WebView, zero XML layouts)* with **BitChord OLED Dark + Liquid Glass** floating navigation bar.
- **Native Google Filament 3D Engine (`1.56.0`)** rendering **Full HD anatomical Left & Right arms** (`30k–42k` tris/part, untouched diffuse muscle map) with:
  - **Real-time pixel-level muscle highlighting** (`BB`, `B`, `D`, `TB`, `BR`, `ECRL`, `ECRB`, `ED`, `PT`, `FCR`, `FCU`, `APL`, `THEN`) — **zero floating dots**! Tints the exact muscle patch **Red (`7–10`)**, **Amber (`4–6`)**, or **Green (`1–3`)** while keeping painted muscle labels sharp.
  - **Smooth anatomical elbow hinging** (`0°–145°` bend, `−85°..+85°` twist) sealed by `elbow_cap.glb`.
  - **Direct touch 360° orbit, pinch-to-zoom, and double-tap reset.**
- **Hospital Health Intake Sign-Up & Editable Profile:** Captures **Name, Age, Weight, Blood Pressure, Affected Arm, Condition, Pain Baseline, Diabetes & Cardiac precautions** — computes personalized **safe ROM limits & safety tips**.
- **Revolut-Inspired Home & Progress (`open-ui 2061880496`):**
  - **3D Perspective Flip Hero Card** with animated diagonal border sheen (tap to flip between live brace telemetry and patient health summary).
  - **Pulsing Coachmark Borders** guiding the next step (`Pair Brace` → `Pain Mapping` → `Start Exercise`).
  - **Interactive Scrub-Draggable Glowing ROM Graph** using real workout sessions only.
- **OpenUI Health & Fitness Primitives:** Pulsing **Blood Oxygen-style Radial Elbow Gauge** (`2444949528`) and **BurnBar-style Spring-Loaded Ticking Counters** (`2966865554`).
- **Guided Sensor-Only Exercise Mode:** Unlocks after pairing (with optional Demo Preview mode). Features **built-in Android `TextToSpeech` Voice Coach** + animated **on-screen gesture cards** (`↑ Bend Up` → `Hold Steady` → `↓ Lower Slowly`).
- **Smart Liquid Glass BLE Pairing Sheet:** Pulsing BLE radar, 3-step visual setup, safe permission handling for Android 12+ and ≤11, auto-dismissing status pills.
- **Zero Fake Data:** Empty initial state; all pain hotspots & sessions persist locally on device and can be **edited or marked resolved/deleted** as pain decreases.

---

## System Architecture

```mermaid
flowchart LR
    subgraph Brace["Wearable Brace (Dual-Pod)"]
        IMU1["MPU6050 #1<br/>Upper Arm (0x68)"]
        IMU2["MPU6050 #2<br/>Forearm (0x69)"]
        BTN["Tactile Pain Button<br/>(GPIO 3)"]
        ESP["ESP32-C3 SuperMini<br/>Sensor Fusion + Safety"]
        MOT["3V Coin Vibration Motor<br/>(PWM + NPN + Diode)"]
        PWR["3.7V Li-Po (600–1000mAh)<br/>+ TP4056 + Switch"]
        IMU1 -- "4-wire silicone I2C (100 kHz)" --> ESP
        IMU2 -- "I2C (0x69)" --> ESP
        BTN --> ESP
        ESP --> MOT
        PWR --> ESP
    end

    subgraph Phone["Android App (100% Native Kotlin + Compose)"]
        BLE["BLE 5.0 GATT Client<br/>(CONNECTION_PRIORITY_HIGH)"]
        FIL["Google Filament 1.56.0<br/>HD Anatomy + Texture Glow"]
        UI["Liquid Glass + Revolut<br/>& OpenUI Motion System"]
        VOICE["Voice Coach (TTS) +<br/>Sensor-Only Rep Tracker"]
        BLE --> FIL
        BLE --> VOICE
        FIL --> UI
        VOICE --> UI
    end

    subgraph ML["Machine Learning Pipeline"]
        PIPE["Preprocessing + Imputer<br/>+ StandardScaler"]
        MODEL["HistGradientBoosting<br/>(99.4% Val Accuracy)"]
        PIPE --> MODEL
    end

    ESP -- "BLE Notify (50 Hz, 20-byte binary)" --> BLE
    BLE -- "BLE Write (CALIBRATE / LIMITS)" --> ESP
    VOICE --> PIPE
```

---

## Hardware Specifications (BOM)

| Component | Part / Spec | Qty | Purpose |
|---|---|---|---|
| **MCU** | ESP32-C3 SuperMini | 1 | Dual-IMU fusion, local safety engine, BLE 5.0 |
| **Upper-Arm IMU** | MPU6050 (`GY-521`, `AD0 → GND` = `0x68`) | 1 | Posture-independent elbow angle reference |
| **Forearm IMU** | MPU6050 (`GY-521`, `AD0 → 3.3V` = `0x69`) | 1 | Flexion–extension, twist, velocity & jerk |
| **Pain Button** | Momentary tactile push button (`GPIO 3`) | 1 | Freeze & bookmark painful joint angle hands-free |
| **Haptic Motor** | 3V coin vibration motor (`GPIO 4`, PWM) | 1 | Silent haptic safety & pain-zone alerts |
| **Motor Driver** | `2N2222`/`S8050` NPN + `1 kΩ` + `1N5819` diode | 1 set | Safe inductive load driving from GPIO |
| **Battery** | 3.7V 600–1000 mAh Li-Po (PCM protected) | 1 | ~7–15 hrs active streaming per charge |
| **Charger** | TP4056 USB-C module (`DW01A` protection) | 1 | Safe rechargeable power + overcharge protection |
| **Switch** | Mini SPDT slide switch | 1 | Isolate battery when flashing over USB |
| **Inter-Pod Cable** | 4-wire silicone ribbon (28 AWG, ~20–25 cm) | 1 | Flexible `VCC, GND, SDA, SCL` bridge |
| **Brace** | Hinged breathable sleeve + 3D-printed dual pods | 1 set | Removable pods for comfort & washing |

### ESP32-C3 SuperMini Pinout

| Signal | GPIO | Notes |
|---|---|---|
| I2C `SDA` / `SCL` | `GPIO 6` / `GPIO 7` | Shared by both MPU6050s at `100 kHz` |
| Pain Button | `GPIO 3` | Active-LOW (`INPUT_PULLUP`) |
| Vibration Motor | `GPIO 4` | PWM → `1 kΩ` → NPN base |
| Battery ADC *(opt.)* | `GPIO 0` | `100 kΩ / 100 kΩ` divider from `OUT+` |
| Power Input | `5V` (VIN) | TP4056 `OUT+` → Slide Switch → `5V` |

> **Avoided strapping pins:** `GPIO 2`, `GPIO 8`, `GPIO 9`.

---

## BLE GATT Protocol

- **Service UUID:** `4fafc201-1fb5-459e-8fcc-c5c9c331914b`
- **Telemetry (`Notify`, 50 Hz):** `beb5483e-36e1-4688-b7f5-ea07361b26a8` (20-byte little-endian binary packet)
- **Command (`Write`):** `1c95d5e3-d8f7-413a-bf3d-7a2e5d7be87e` (`CALIBRATE`, `SET_LIMITS`, `SET_PAIN_ZONES`, `HAPTIC_TEST`)

---

## Machine Learning Pipeline (`ml/`)

Built with `scikit-learn`, `pandas`, and `joblib` on **2,600 biomechanically grounded elbow rep windows** (plus automatic ingestion of real CSV logs in `ml/real_data/`).

| Model | 5-Fold CV F1 (Macro) | Test Accuracy | Test F1 (Macro) |
|---|---|---|---|
| **HistGradientBoosting** *(Selected)* | **0.9904 ± 0.0031** | **99.42%** | **0.9942** |
| RandomForest | 0.9875 ± 0.0032 | 99.23% | 0.9923 |
| MLP Neural Network | 0.9822 ± 0.0069 | 96.92% | 0.9689 |

**5 Form Classes:** `good` · `incomplete_rom` · `too_fast` · `overextension` · `jerky_pain`

---

## Repository Structure

```text
E-Rehab/
├── android/                    # Native Kotlin + Jetpack Compose app (Google Filament 3D)
│   └── app/src/main/
│       ├── assets/models/      # Full HD Left/Right arms, elbow_cap.glb & anatomy_base.jpg
│       └── java/com/rehabbrace/app/
│           ├── ble/            # Crash-safe BLE 5.0 GATT client + explicit demo preview
│           ├── exercise/       # ElbowKinematics, RepTracker & VoiceCoach (TTS)
│           ├── model/          # MuscleAtlas, UserProfile, PainMarkerStore & Tips engine
│           ├── theme/          # OLED Dark palette & Liquid Glass styling tokens
│           └── ui/             # Arm3DFilamentView, RevolutHomeComponents, OpenUiComponents,
│                               # ProfileScreens, PairingSheet, GlassNavBar, Screens
├── models/                     # Parametric Sculta (Forma) source scripts & exports
├── ml/                         # Dataset generator, preprocessing, trainer & saved model
└── docs/                       # Hardware cutaway diagram & live app/anatomy previews
```

---

## Quick Start

### 1. Build & Install the Android App

```bash
cd android
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### 2. Run the ML Pipeline

```bash
cd ml
uv run --with numpy --with pandas --with scikit-learn --with joblib python3 generate_and_train.py
```

---

## Academic Context & Team

Developed under **215EXS2201 / EXSEL – Design-Build** at **Kalasalingam Academy of Research and Education (KARE)**, aligned with **UN SDG 3 (Good Health and Well-being)**.

- **Faculty Supervisor:** Dr. Sakthivel Sankaran (Dept. of Biomedical Engineering)
- **Team Members:**
  - Gampala Pavan Sai Reddy (`9924005042`)
  - Esambadi Goutham Reddy (`99240040465`)
  - Eediga Shireesha (`99240040487`)
  - Gaduputi Ramya Sree (`99240040038`)
  - J Gayathri (`9924001029`)

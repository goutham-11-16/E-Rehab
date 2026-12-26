<div align="center">

# E-Rahab

**Camera-Free Smart Elbow Rehabilitation Brace with Live 3D Pain Mapping & AI Form Analysis**

[![Android](https://img.shields.io/badge/Android-Kotlin%20%2B%20Compose-3DDC84?logo=android&logoColor=white)](android/)
[![Hardware](https://img.shields.io/badge/Hardware-ESP32--C3%20%2B%20Dual%20MPU6050-0EA5E9?logo=espressif&logoColor=white)](docs/elbow_brace_component_arrangement.png)
[![3D Engine](https://img.shields.io/badge/3D-Three.js%20%2B%20Sculta-000000?logo=three.js&logoColor=white)](models/)
[![ML](https://img.shields.io/badge/ML-99.4%25%20Accuracy-FA2D48?logo=scikit-learn&logoColor=white)](ml/)
[![BLE](https://img.shields.io/badge/Protocol-BLE%205.0%20(50%20Hz)-0A84FF?logo=bluetooth&logoColor=white)](#ble-gatt-protocol)

*Pair → Wear → Calibrate → Move live in 3D & pin pain spots → Track sensor-only exercises with zero camera.*

</div>

---

## Overview

**E-Rahab** is an affordable, portable, **camera-free** smart elbow rehabilitation system designed for safe, supervised home recovery. Instead of relying on clinic goniometers or phone cameras (which fail in poor lighting and drain battery), E-Rahab uses **dual wrist/upper-arm IMUs** over **BLE 5.0** to mirror real arm motion live in 3D at **~25–55 ms latency**.

### End-to-End User Flow

1. **1-Tap Pair** — Switch on the brace, open the app, and auto-connect via our custom BLE 5.0 Service UUID (zero Settings menu, auto-reconnects every session).
2. **Wear & Calibrate** — Straps securely on either the **Left or Right arm** with a 3-second zero-pose calibration.
3. **Live 3D Pain Mapping** — Move your arm to the position where discomfort starts, freeze the angle (on-screen or via the physical **Pain Button**), tap the exact spot on the 3D arm/hand, and record pain intensity (`1–10`).
4. **Sensor-Only Exercise Tracking** — Perform workouts with **zero camera**. Live rep counting, tempo & smoothness tracking, safe ROM enforcement, and instant **haptic vibration alerts** (`<100 ms`) protect against overextension or pain-zone spikes.
5. **ML Form Analysis** — Classifies every rep (`good`, `incomplete_rom`, `too_fast`, `overextension`, `jerky_pain`) to monitor recovery progress over time.

---

## Visual Showcase

| Dual-Pod Hardware Arrangement | Live 3D Arm (Offline Three.js WebView) |
|:---:|:---:|
| ![Hardware Arrangement](docs/elbow_brace_component_arrangement.png) | ![App 3D Preview](docs/app_3d_preview.png) |

| Right Arm 3D CAD (Sculta / Forma) | Left Arm 3D CAD (Sculta / Forma) |
|:---:|:---:|
| ![Right Arm](docs/right_arm_preview.png) | ![Left Arm](docs/left_arm_preview.png) |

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

    subgraph Phone["Android App (Kotlin + Jetpack Compose)"]
        BLE["BLE 5.0 GATT Client<br/>(CONNECTION_PRIORITY_HIGH)"]
        UI["Liquid Glass UI<br/>(OLED Dark + Floating Nav)"]
        VIEW3D["Live 3D Arm Engine<br/>(Offline Three.js WebView)"]
        REP["Sensor-Only Rep &<br/>Safety Tracker"]
        BLE --> VIEW3D
        BLE --> REP
        VIEW3D --> UI
        REP --> UI
    end

    subgraph ML["Machine Learning Pipeline"]
        PIPE["Preprocessing + Imputer<br/>+ StandardScaler"]
        MODEL["HistGradientBoosting<br/>(99.4% Val Accuracy)"]
        PIPE --> MODEL
    end

    ESP -- "BLE Notify (50 Hz, 20-byte binary)" --> BLE
    BLE -- "BLE Write (CALIBRATE / LIMITS)" --> ESP
    REP --> PIPE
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

### Expected Performance

| Metric | Target |
|---|---|
| **End-to-End Motion Latency** | **~25–55 ms** *(~20–35 ms with high-priority BLE)* |
| **Local Haptic Alert Response** | **~10–25 ms** *(runs directly on ESP32-C3)* |
| **Angle Accuracy** | **±2°** vs. manual goniometer |
| **Battery Life** | **~7–15 hours** continuous active use |

---

## BLE GATT Protocol

- **Service UUID:** `4fafc201-1fb5-459e-8fcc-c5c9c331914b`
- **Telemetry (`Notify`, 50 Hz):** `beb5483e-36e1-4688-b7f5-ea07361b26a8`  
  Compact **20-byte little-endian** packet: `u_pitch, u_roll, f_pitch, f_roll, elbow_deg, twist_deg, ang_vel, accel_g, flags (pain_btn + alert), battery_pct`.
- **Command (`Write`):** `1c95d5e3-d8f7-413a-bf3d-7a2e5d7be87e`  
  Commands: `CALIBRATE`, `SET_LIMITS`, `SET_PAIN_ZONES`, `HAPTIC_TEST`.

---

## Machine Learning Pipeline (`ml/`)

Built with `scikit-learn`, `pandas`, and `joblib` on **2,600 biomechanically grounded elbow rep windows** (plus automatic ingestion of real CSV logs dropped into `ml/real_data/`).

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
├── android/                    # Native Kotlin + Jetpack Compose app (Liquid Glass OLED UI)
│   └── app/src/main/
│       ├── assets/
│       │   ├── models/         # Exported Sculta/Forma Left & Right arm .glb meshes
│       │   └── web3d/          # 100% offline Three.js live 3D arm & pain-mapping engine
│       └── java/com/rehabbrace/app/
│           ├── ble/            # BLE 5.0 GATT client + built-in 50 Hz simulator mode
│           ├── exercise/       # Camera-free rep counter, tempo & pain-zone tracker
│           ├── model/          # Telemetry, PainMarker, ArmSide, Session data models
│           ├── theme/          # OLED Dark palette & Liquid Glass styling tokens
│           └── ui/             # Floating GlassNavBar, Home, Pain Map, Exercise, History
├── models/                     # Parametric Sculta (Forma) 3D CAD scripts & .glb exports
├── ml/                         # Dataset generator, preprocessing, trainer & saved model
└── docs/                       # Hardware cutaway diagram & 3D preview renders
```

---

## Quick Start

### 1. Build the Android App

```bash
cd android
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

> The app ships with a **built-in 50 Hz dual-IMU Simulator Mode**, so you can test the live 3D arm, Left/Right switching, pain mapping, and sensor-only exercise tracking immediately without hardware connected.

### 2. Run the ML Pipeline

```bash
cd ml
# Optional: drop real CSV logs matching the 12 feature columns + `label` into ml/real_data/
uv run --with numpy --with pandas --with scikit-learn --with joblib python3 generate_and_train.py
```

### 3. Rebuild the 3D Arm Models (Sculta / Forma)

```bash
cd models
npx -y sculta-3d eval --scene --no-strict --out right_arm.glb --render right_arm_preview.png right_arm.sculta
npx -y sculta-3d eval --scene --no-strict --out left_arm.glb  --render left_arm_preview.png  left_arm.sculta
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

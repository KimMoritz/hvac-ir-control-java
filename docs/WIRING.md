# Wiring & Raspberry Pi Setup (IR Transmitter)

This guide shows the minimal hardware circuit needed to send 940 nm infrared (IR) commands from a Raspberry Pi using `hvac-ir-control`.

> **Compatibility:** `PigpioFfmTransmitter` uses `libpigpio.so`, which works on **Raspberry Pi Zero W, Zero 2 W, 1, 2, 3, and 4**. It does **not** work on **Raspberry Pi 5**.

## Parts Needed

| Qty | Part | Value / Example |
| --- | --- | --- |
| 1 | 940 nm IR LED (5 mm) | `TSAL6200`, `TSAL6400`, or generic 940 nm IR emitter |
| 1 | NPN transistor | `PN2222` / `2N2222`, `2N3904`, `BC547`, or `BC337` |
| 1 | Base resistor (**R1**) | **470 Ω** (330 Ω – 1 kΩ works) |
| 1 | LED resistor (**R2**) | **47 Ω**, 1/4 W (39 Ω – 100 Ω works) |
| 1 | Mini breadboard + DuPont jumper wires | Solderless testing |

## Wiring Diagram

> Turn the Raspberry Pi **off and unplugged** while wiring.

```text
   Raspberry Pi                         Breadboard
   ------------                         ----------

   Pin 2 (5V)  ---------[ R2: 47 ohm ]--------(+) IR LED (-)---------+
                                            (long leg) (short leg)   |
                                                                     |
                                                                   [ C ] Collector
   Pin 15 (GPIO 22) ----[ R1: 470 ohm ]--------------------------- [ B ] Base   (NPN transistor)
                                                                   [ E ] Emitter
                                                                     |
   Pin 6 (GND)  -----------------------------------------------------+
```

- **Default pins:** Physical **Pin 2** (`5V`), Physical **Pin 6** (`GND`), Physical **Pin 15** (`BCM GPIO 22`).
  - Note: `DemoMitsubishi` uses `BCM GPIO 23` (Physical **Pin 16**) by default — adjust the pin number in code or wire to Pin 16 when running the demo.
- **IR LED polarity:** **long leg** = Anode (`+`, toward R2 / 5V), **short leg / flat rim** = Cathode (`−`, toward Collector `C`).
- **Transistor pinout (flat face toward you, legs down):**
  - `PN2222` / `2N2222A` (plastic) & `2N3904`: **E – B – C**
  - `BC547` / `BC337`: **C – B – E** (reversed!)
- **Quick test:** Point your smartphone camera (front/selfie camera usually works best) at the tip of the IR LED while sending a command — you should see brief purple/white flashes.

## Raspberry Pi Configuration

1. **Install Java 25**
   - On Raspberry Pi OS **Trixie** (Debian 13): `sudo apt install -y openjdk-25-jdk maven`
   - On Raspberry Pi OS **Bookworm** (Debian 12): install **Eclipse Temurin 25** (`temurin-25-jdk`) from the Adoptium apt repository.
2. **Install `libpigpio.so`**
   - On **Bookworm**: `sudo apt install -y pigpio`
   - On **Trixie**: `pigpio` must be built from source:
     ```bash
     sudo apt install -y build-essential unzip wget
     wget https://github.com/joan2937/pigpio/archive/master.zip
     unzip master.zip && cd pigpio-master && make && sudo make install && sudo ldconfig
     ```
3. **Disable `pigpiod`** (this library calls `libpigpio.so` directly via FFM, so the daemon must not hold the hardware):
   ```bash
   sudo systemctl disable --now pigpiod 2>/dev/null || true
   ```
4. **Run with root and native access enabled:**
   ```bash
   sudo java --enable-native-access=ALL-UNNAMED ...
   ```
   *(Pass `new LoggingWaveTransmitter()` instead of `new PigpioFfmTransmitter()` to dry-run without hardware or `sudo`.)*

For a complete beginner walkthrough including `systemd` and HTTPS setup, see the companion controller guide in [`mitsubishi-hvac-controller-java`](https://github.com/KimMoritz/mitsubishi-hvac-controller-java/blob/main/docs/HARDWARE_AND_SETUP.md).

# hvac-ir-control (Java 25)

Java 25 port of [`HVAC-IR-Control`](https://github.com/KimMoritz/HVAC-IR-Control) (`hvac_ircontrol` Python package) for encoding and transmitting Mitsubishi HVAC infrared control frames on a Raspberry Pi.

## Features

- Byte-for-byte compatible 18-byte Mitsubishi IR frame encoding (including CRC checksum, clock, start/end timers, i-See, area, and powerful modes).
- NEC, RC-5, and RAW IR waveform generators (`WaveGenerator`, `IrSender`).
- Zero runtime dependencies.
- Pluggable `GpioWaveTransmitter` abstraction:
  - `PigpioFfmTransmitter`: calls `libpigpio.so` directly using the Java 25 Foreign Function & Memory (FFM) API (no JNI build required).
  - `LoggingWaveTransmitter`: mock/dry-run backend for development and testing without Raspberry Pi hardware.

## Hardware & Wiring

See **[docs/WIRING.md](docs/WIRING.md)** for the parts list, simple breadboard wiring diagram, transistor pinout warning, and Raspberry Pi `libpigpio.so` setup instructions.

## Build & Test

Requires **Java 25 (LTS)** and **Maven 3.9+**.

```bash
mvn clean test
mvn clean install
```

## Usage

```java
// Mock mode (no hardware required)
Mitsubishi hvac = new Mitsubishi(22, LogLevel.ERRORS_ONLY, new LoggingWaveTransmitter());

// On Raspberry Pi with libpigpio.so (run with --enable-native-access=ALL-UNNAMED)
// Mitsubishi hvac = new Mitsubishi(22, LogLevel.ERRORS_ONLY, new PigpioFfmTransmitter());

hvac.sendCommand(
        Mitsubishi.ClimateMode.HOT,
        21,
        Mitsubishi.FanMode.SPEED_2,
        Mitsubishi.VanneVerticalMode.MIDDLE_BOTTOM,
        Mitsubishi.VanneHorizontalMode.MIDDLE,
        Mitsubishi.ISeeMode.ISEE_OFF,
        Mitsubishi.AreaMode.FULL,
        Mitsubishi.PowerfulMode.POWERFUL_OFF
);

hvac.powerOff();
```

## Coordinates

```xml
<dependency>
    <groupId>se.kimmoritz</groupId>
    <artifactId>hvac-ir-control</artifactId>
    <version>1.2.0</version>
</dependency>
```

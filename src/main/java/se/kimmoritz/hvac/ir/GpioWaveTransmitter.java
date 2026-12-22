package se.kimmoritz.hvac.ir;

import java.util.List;

/**
 * Hardware abstraction for transmitting generated IR pulse trains over a GPIO pin.
 * <p>
 * Implementations may target {@code libpigpio} directly on a Raspberry Pi
 * ({@link PigpioFfmTransmitter}), log pulses without hardware
 * ({@link LoggingWaveTransmitter}), or capture pulses in unit tests.
 */
public interface GpioWaveTransmitter {
    /**
     * Transmits the given sequence of pulses on the specified BCM GPIO pin.
     *
     * @param gpioPin BCM GPIO pin number (0..31)
     * @param pulses  ordered pulse sequence to emit
     */
    void transmit(int gpioPin, List<Pulse> pulses);
}

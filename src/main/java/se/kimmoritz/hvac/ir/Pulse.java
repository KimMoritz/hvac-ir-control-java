package se.kimmoritz.hvac.ir;

/**
 * Single GPIO pulse entry matching the {@code gpioPulse_t} struct used by {@code libpigpio}.
 *
 * @param gpioOn  bitmask of GPIO pins to set high
 * @param gpioOff bitmask of GPIO pins to set low
 * @param usDelay duration in microseconds before the next transition
 */
public record Pulse(int gpioOn, int gpioOff, int usDelay) {
    public Pulse {
        if (usDelay < 0) {
            throw new IllegalArgumentException("usDelay must be >= 0, got " + usDelay);
        }
    }
}

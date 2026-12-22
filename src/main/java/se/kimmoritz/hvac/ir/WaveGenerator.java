package se.kimmoritz.hvac.ir;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.logging.Logger;

/**
 * Square-wave pulse generator converting marks (carrier burst) and spaces (low signal)
 * into {@link Pulse} entries suitable for {@code libpigpio}.
 */
public final class WaveGenerator {
    private static final Logger LOG = Logger.getLogger(WaveGenerator.class.getName());
    public static final int MAX_PULSES = 12_000;

    private final int gpioPin;
    private final int frequencyHz;
    private final double dutyCycle;
    private final LogLevel logLevel;
    private final List<Pulse> pulses = new ArrayList<>();

    public WaveGenerator(int gpioPin, int frequencyHz, double dutyCycle, LogLevel logLevel) {
        if (gpioPin < 0 || gpioPin > 31) {
            throw new IllegalArgumentException("gpioPin must be between 0 and 31, got " + gpioPin);
        }
        if (frequencyHz <= 0) {
            throw new IllegalArgumentException("frequencyHz must be > 0, got " + frequencyHz);
        }
        if (dutyCycle <= 0.0 || dutyCycle >= 1.0) {
            throw new IllegalArgumentException("dutyCycle must be in (0, 1), got " + dutyCycle);
        }
        this.gpioPin = gpioPin;
        this.frequencyHz = frequencyHz;
        this.dutyCycle = dutyCycle;
        this.logLevel = logLevel == null ? LogLevel.MINIMAL : logLevel;
    }

    public void addPulse(int gpioOn, int gpioOff, int usDelay) {
        if (pulses.size() >= MAX_PULSES) {
            throw new IllegalStateException("Exceeded maximum pigpio pulse count of " + MAX_PULSES);
        }
        pulses.add(new Pulse(gpioOn, gpioOff, usDelay));
    }

    /**
     * Pulls the configured GPIO pin low for {@code durationUs} microseconds.
     */
    public void zero(int durationUs) {
        logVerbose("SPACE\t" + durationUs);
        addPulse(0, 1 << gpioPin, durationUs);
    }

    /**
     * Generates a modulated carrier burst on the configured GPIO pin for {@code durationUs} microseconds.
     */
    public void one(int durationUs) {
        logVerbose(" MARK\t" + durationUs);
        double periodTime = 1_000_000.0 / frequencyHz;
        int onDuration = (int) Math.round(periodTime * dutyCycle);
        int offDuration = (int) Math.round(periodTime * (1.0 - dutyCycle));
        int totalPeriods = (int) Math.round(durationUs / periodTime);
        int totalPulses = totalPeriods * 2;
        int pinMask = 1 << gpioPin;

        for (int i = 0; i < totalPulses; i++) {
            if (i % 2 == 0) {
                addPulse(pinMask, 0, onDuration);
            } else {
                addPulse(0, pinMask, offDuration);
            }
        }
    }

    public List<Pulse> pulses() {
        return Collections.unmodifiableList(pulses);
    }

    public int pulseCount() {
        return pulses.size();
    }

    public void clear() {
        pulses.clear();
    }

    private void logVerbose(String message) {
        if (logLevel.includes(LogLevel.VERBOSE)) {
            LOG.fine(message);
        }
    }
}

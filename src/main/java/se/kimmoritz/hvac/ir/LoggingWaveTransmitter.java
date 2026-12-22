package se.kimmoritz.hvac.ir;

import java.util.List;
import java.util.logging.Logger;

/**
 * Non-hardware {@link GpioWaveTransmitter} that logs transmissions without touching GPIO.
 * Useful for local development, dry runs, and non-Raspberry Pi environments.
 */
public final class LoggingWaveTransmitter implements GpioWaveTransmitter {
    private static final Logger LOG = Logger.getLogger(LoggingWaveTransmitter.class.getName());

    @Override
    public void transmit(int gpioPin, List<Pulse> pulses) {
        LOG.info(() -> "Mock IR transmit on GPIO pin " + gpioPin + " (" + pulses.size() + " pulses)");
    }
}

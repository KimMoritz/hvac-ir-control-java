package se.kimmoritz.hvac.ir;

import java.util.List;
import java.util.Objects;
import java.util.logging.Logger;

/**
 * Encodes byte payloads into binary IR bitstrings and dispatches the resulting
 * pulse train to a {@link GpioWaveTransmitter}.
 */
public final class IrSender {
    private static final Logger LOG = Logger.getLogger(IrSender.class.getName());

    private final int gpioPin;
    private final IrProtocol protocol;
    private final int frequencyHz;
    private final double dutyCycle;
    private final LogLevel logLevel;
    private final GpioWaveTransmitter transmitter;

    public IrSender(int gpioPin, NecProtocol protocol, LogLevel logLevel, GpioWaveTransmitter transmitter) {
        this(gpioPin, protocol, protocol.config().frequencyHz(), protocol.config().dutyCycle(), logLevel, transmitter);
    }

    public IrSender(int gpioPin, Rc5Protocol protocol, LogLevel logLevel, GpioWaveTransmitter transmitter) {
        this(gpioPin, protocol, protocol.config().frequencyHz(), protocol.config().dutyCycle(), logLevel, transmitter);
    }

    public IrSender(int gpioPin, RawProtocol protocol, LogLevel logLevel, GpioWaveTransmitter transmitter) {
        this(gpioPin, protocol, protocol.config().frequencyHz(), protocol.config().dutyCycle(), logLevel, transmitter);
    }

    public IrSender(
            int gpioPin,
            IrProtocol protocol,
            int frequencyHz,
            double dutyCycle,
            LogLevel logLevel,
            GpioWaveTransmitter transmitter
    ) {
        this.gpioPin = gpioPin;
        this.protocol = Objects.requireNonNull(protocol, "protocol must not be null");
        this.frequencyHz = frequencyHz;
        this.dutyCycle = dutyCycle;
        this.logLevel = logLevel == null ? LogLevel.MINIMAL : logLevel;
        this.transmitter = Objects.requireNonNull(transmitter, "transmitter must not be null");
    }

    /**
     * Converts a byte frame into the exact binary string expected by {@link IrProtocol#processCode},
     * matching the Python {@code IrSender.send_data} bit-ordering logic.
     */
    public static String encodeData(byte[] data, int maxMask, boolean mustInvert) {
        Objects.requireNonNull(data, "data must not be null");
        StringBuilder code = new StringBuilder(data.length * 8);

        for (int i = 0; i < data.length; i++) {
            int idx = mustInvert ? i : (data.length - i - 1);
            int value = Byte.toUnsignedInt(data[idx]);
            int mask = 1;
            while (mask < maxMask && mask > 0) {
                char bit = (value & mask) != 0 ? '1' : '0';
                if (mustInvert) {
                    code.append(bit);
                } else {
                    code.insert(0, bit);
                }
                mask <<= 1;
            }
        }
        return code.toString();
    }

    public List<Pulse> sendCode(String irCode, int repeatCount) {
        if (repeatCount < 1) {
            throw new IllegalArgumentException("repeatCount must be >= 1, got " + repeatCount);
        }
        WaveGenerator generator = new WaveGenerator(gpioPin, frequencyHz, dutyCycle, logLevel);
        for (int i = 0; i < repeatCount; i++) {
            protocol.processCode(irCode, generator);
        }
        List<Pulse> pulses = generator.pulses();
        transmitter.transmit(gpioPin, pulses);
        return pulses;
    }

    public List<Pulse> sendData(byte[] data, int maxMask, boolean mustInvert, int repeatCount) {
        if (logLevel.includes(LogLevel.MINIMAL)) {
            LOG.info(() -> "Sending data " + (mustInvert ? "inverted: " : ": ") + toHex(data));
        }
        String binary = encodeData(data, maxMask, mustInvert);
        return sendCode(binary, repeatCount);
    }

    public static String toHex(byte[] data) {
        StringBuilder sb = new StringBuilder(data.length * 3);
        for (int i = 0; i < data.length; i++) {
            if (i > 0) {
                sb.append(' ');
            }
            sb.append(String.format("%02X", Byte.toUnsignedInt(data[i])));
        }
        return sb.toString();
    }
}

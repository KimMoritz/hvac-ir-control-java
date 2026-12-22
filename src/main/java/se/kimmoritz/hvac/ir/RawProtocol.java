package se.kimmoritz.hvac.ir;

/**
 * Raw IR protocol encoder emitting direct high/low durations per bit.
 */
public final class RawProtocol implements IrProtocol {
    public record Config(int frequencyHz, double dutyCycle, int oneDuration, int zeroDuration) {
        public static Config defaults() {
            return new Config(36_000, 0.33, 520, 520);
        }
    }

    private final Config config;

    public RawProtocol(Config config) {
        this.config = config;
    }

    public Config config() {
        return config;
    }

    @Override
    public void processCode(String binaryCode, WaveGenerator generator) {
        for (int i = 0; i < binaryCode.length(); i++) {
            char bit = binaryCode.charAt(i);
            if (bit == '0') {
                generator.zero(config.zeroDuration());
            } else if (bit == '1') {
                generator.one(config.oneDuration());
            } else {
                throw new IllegalArgumentException("Non-binary digit in IR code at index " + i + ": " + bit);
            }
        }
    }
}

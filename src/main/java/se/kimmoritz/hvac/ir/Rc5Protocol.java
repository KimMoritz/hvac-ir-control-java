package se.kimmoritz.hvac.ir;

/**
 * RC-5 Manchester-encoded IR protocol encoder.
 */
public final class Rc5Protocol implements IrProtocol {
    public record Config(int frequencyHz, double dutyCycle, int oneDuration, int zeroDuration) {
        public static Config defaults() {
            return new Config(36_000, 0.33, 889, 889);
        }
    }

    private final Config config;

    public Rc5Protocol(Config config) {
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
                generator.one(config.zeroDuration());
                generator.zero(config.zeroDuration());
            } else if (bit == '1') {
                generator.zero(config.oneDuration());
                generator.one(config.oneDuration());
            } else {
                throw new IllegalArgumentException("Non-binary digit in IR code at index " + i + ": " + bit);
            }
        }
    }
}

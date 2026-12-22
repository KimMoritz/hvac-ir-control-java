package se.kimmoritz.hvac.ir;

/**
 * NEC-style IR protocol encoder (configurable timings to support Mitsubishi and other HVAC remotes).
 */
public final class NecProtocol implements IrProtocol {
    public record Config(
            int frequencyHz,
            double dutyCycle,
            int leadingPulseDuration,
            int leadingGapDuration,
            int onePulseDuration,
            int oneGapDuration,
            int zeroPulseDuration,
            int zeroGapDuration,
            int trailingPulseDuration,
            int trailingGapDuration
    ) {
        public static Config defaults() {
            return new Config(38_000, 0.33, 9_000, 4_500, 562, 1_686, 562, 562, 562, 0);
        }
    }

    private final Config config;

    public NecProtocol(Config config) {
        this.config = config;
    }

    public Config config() {
        return config;
    }

    @Override
    public void processCode(String binaryCode, WaveGenerator generator) {
        if (config.leadingPulseDuration() > 0 || config.leadingGapDuration() > 0) {
            generator.one(config.leadingPulseDuration());
            generator.zero(config.leadingGapDuration());
        }
        for (int i = 0; i < binaryCode.length(); i++) {
            char bit = binaryCode.charAt(i);
            if (bit == '0') {
                generator.one(config.zeroPulseDuration());
                generator.zero(config.zeroGapDuration());
            } else if (bit == '1') {
                generator.one(config.onePulseDuration());
                generator.zero(config.oneGapDuration());
            } else {
                throw new IllegalArgumentException("Non-binary digit in IR code at index " + i + ": " + bit);
            }
        }
        if (config.trailingPulseDuration() > 0) {
            generator.one(config.trailingPulseDuration());
            if (config.trailingGapDuration() > 0) {
                generator.zero(config.trailingGapDuration());
            }
        }
    }
}

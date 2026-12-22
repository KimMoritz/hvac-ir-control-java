package se.kimmoritz.hvac.ir;

/**
 * Common contract for IR waveform protocol encoders (NEC, RC-5, RAW).
 */
public interface IrProtocol {
    void processCode(String binaryCode, WaveGenerator generator);
}

package se.kimmoritz.hvac.ir;

import org.junit.jupiter.api.Test;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MitsubishiTest {

    @Test
    void encodesHot21CommandFrameMatchingPythonAlgorithm() {
        Mitsubishi.Command cmd = new Mitsubishi.Command(
                Mitsubishi.ClimateMode.HOT,
                21,
                Mitsubishi.FanMode.SPEED_2,
                Mitsubishi.VanneVerticalMode.MIDDLE_BOTTOM,
                Mitsubishi.VanneHorizontalMode.MIDDLE,
                Mitsubishi.ISeeMode.ISEE_OFF,
                Mitsubishi.AreaMode.FULL,
                null,
                null,
                Mitsubishi.PowerfulMode.POWERFUL_OFF,
                Mitsubishi.PowerMode.POWER_ON
        );
        LocalTime clock = LocalTime.of(14, 35); // 14*6 + 35/10 = 84 + 3 = 87 = 0x57

        byte[] frame = Mitsubishi.encodeFrame(cmd, clock);

        byte[] expected = {
                0x23, (byte) 0xCB, 0x26, 0x01, 0x00,
                0x20,       // PowerOn
                0x08,       // Hot | ISeeOff
                0x05,       // 21 - 16
                0x30,       // Hot2 (0x00) | Middle (0x30)
                0x62,       // Speed2 (0x02) | MiddleBottom (0x60)
                0x57,       // 14:35 -> 87
                0x00,       // endTime
                0x00,       // startTime
                (byte) 0x80,// NoTimeControl (0x00) | Full (0x80)
                0x10,       // Unused14
                0x00,       // PowerfulOff
                0x00,       // Unused16
                0x00        // CRC placeholder
        };
        int sum = 0;
        for (int i = 0; i < 17; i++) {
            sum += Byte.toUnsignedInt(expected[i]);
        }
        expected[17] = (byte) (sum & 0xFF);

        assertArrayEquals(expected, frame);
    }

    @Test
    void clampsTemperatureToSupportedRange() {
        Mitsubishi.Command lowCmd = new Mitsubishi.Command(
                Mitsubishi.ClimateMode.COLD, 10, Mitsubishi.FanMode.AUTO,
                Mitsubishi.VanneVerticalMode.AUTO, Mitsubishi.VanneHorizontalMode.NOT_SET,
                Mitsubishi.ISeeMode.ISEE_OFF, Mitsubishi.AreaMode.NOT_SET,
                null, null, Mitsubishi.PowerfulMode.POWERFUL_OFF, Mitsubishi.PowerMode.POWER_ON
        );
        Mitsubishi.Command highCmd = new Mitsubishi.Command(
                Mitsubishi.ClimateMode.HOT, 40, Mitsubishi.FanMode.AUTO,
                Mitsubishi.VanneVerticalMode.AUTO, Mitsubishi.VanneHorizontalMode.NOT_SET,
                Mitsubishi.ISeeMode.ISEE_OFF, Mitsubishi.AreaMode.NOT_SET,
                null, null, Mitsubishi.PowerfulMode.POWERFUL_OFF, Mitsubishi.PowerMode.POWER_ON
        );

        byte[] lowFrame = Mitsubishi.encodeFrame(lowCmd, LocalTime.NOON);
        byte[] highFrame = Mitsubishi.encodeFrame(highCmd, LocalTime.NOON);

        assertEquals(0, Byte.toUnsignedInt(lowFrame[7]));  // 16 - 16
        assertEquals(15, Byte.toUnsignedInt(highFrame[7])); // 31 - 16
    }

    @Test
    void encodesStartAndEndTimeControlBits() {
        Mitsubishi.Command both = new Mitsubishi.Command(
                Mitsubishi.ClimateMode.AUTO, 20, Mitsubishi.FanMode.AUTO,
                Mitsubishi.VanneVerticalMode.AUTO, Mitsubishi.VanneHorizontalMode.SWING,
                Mitsubishi.ISeeMode.ISEE_ON, Mitsubishi.AreaMode.RIGHT,
                LocalTime.of(7, 20), LocalTime.of(22, 50),
                Mitsubishi.PowerfulMode.POWERFUL_ON, Mitsubishi.PowerMode.POWER_ON
        );

        byte[] frame = Mitsubishi.encodeFrame(both, LocalTime.of(0, 0));

        assertEquals(0x20 | 0x40, Byte.toUnsignedInt(frame[6]));
        assertEquals(22 * 6 + 5, Byte.toUnsignedInt(frame[11]));
        assertEquals(7 * 6 + 2, Byte.toUnsignedInt(frame[12]));
        assertEquals(0x07 | 0xC0, Byte.toUnsignedInt(frame[13]));
        assertEquals(0x08, Byte.toUnsignedInt(frame[15]));
    }

    @Test
    void powerOffTransmitsTwoRepeatedFrames() {
        List<Integer> pulseCounts = new ArrayList<>();
        GpioWaveTransmitter capture = (pin, pulses) -> {
            assertEquals(22, pin);
            pulseCounts.add(pulses.size());
        };
        Mitsubishi hvac = new Mitsubishi(22, LogLevel.ERRORS_ONLY, capture);

        List<Pulse> pulses = hvac.powerOff(LocalTime.of(12, 0));

        assertEquals(1, pulseCounts.size());
        assertEquals(pulses.size(), pulseCounts.getFirst());
        assertTrue(pulses.size() > 1000);
    }

    @Test
    void encodeDataMatchesPythonBitOrder() {
        byte[] data = {0x23, (byte) 0xCB};
        // Python mustInvert=True iterates LSB-first per byte
        String inverted = IrSender.encodeData(data, 0xFF, true);
        assertEquals("1100010011010011", inverted);

        // Non-inverted iterates MSB-first reversed
        String normal = IrSender.encodeData(data, 0xFF, false);
        assertEquals("0010001111001011", normal);
    }

    @Test
    void necProtocolRejectsNonBinaryInput() {
        WaveGenerator gen = new WaveGenerator(22, 38_000, 0.33, LogLevel.ERRORS_ONLY);
        NecProtocol nec = new NecProtocol(NecProtocol.Config.defaults());
        assertThrows(IllegalArgumentException.class, () -> nec.processCode("10X01", gen));
    }

    @Test
    void rc5AndRawProtocolsProducePulses() {
        WaveGenerator rc5Gen = new WaveGenerator(17, 36_000, 0.33, LogLevel.ERRORS_ONLY);
        new Rc5Protocol(Rc5Protocol.Config.defaults()).processCode("01", rc5Gen);
        assertTrue(rc5Gen.pulseCount() > 10);

        WaveGenerator rawGen = new WaveGenerator(17, 36_000, 0.33, LogLevel.ERRORS_ONLY);
        new RawProtocol(RawProtocol.Config.defaults()).processCode("01", rawGen);
        assertTrue(rawGen.pulseCount() > 10);
    }
}

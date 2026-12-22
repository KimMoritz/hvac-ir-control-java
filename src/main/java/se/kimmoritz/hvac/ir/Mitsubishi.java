package se.kimmoritz.hvac.ir;

import java.time.LocalTime;
import java.util.List;
import java.util.Objects;

/**
 * Mitsubishi HVAC IR frame encoder and sender.
 * <p>
 * Ported from {@code HVAC-IR-Control} ({@code hvac_ircontrol/mitsubishi.py}), tested originally
 * on Mitsubishi MSZ-FE12NA.
 */
public final class Mitsubishi {
    public static final String LIBRARY_VERSION = "1.2.0";

    public static final int FREQUENCY_HZ = 38_000;
    public static final double DUTY_CYCLE = 0.33;
    public static final int MIN_TEMP = 16;
    public static final int MAX_TEMP = 31;
    public static final int MAX_MASK = 0xFF;
    public static final int FRAME_LENGTH = 18;
    public static final int PACKET_REPEAT_COUNT = 2;

    // Timings in microseconds
    public static final int HDR_MARK = 3400;
    public static final int HDR_SPACE = 1750;
    public static final int BIT_MARK = 450;
    public static final int ONE_SPACE = 1300;
    public static final int ZERO_SPACE = 420;
    public static final int RPT_MARK = 440;
    public static final int RPT_SPACE = 17100;

    // Byte indices in the 18-byte Mitsubishi frame
    private static final int IDX_POWER = 5;
    private static final int IDX_CLIMATE_AND_ISEE = 6;
    private static final int IDX_TEMPERATURE = 7;
    private static final int IDX_CLIMATE_AND_HORIZONTAL_VANNE = 8;
    private static final int IDX_FAN_AND_VERTICAL_VANNE = 9;
    private static final int IDX_CLOCK = 10;
    private static final int IDX_END_TIME = 11;
    private static final int IDX_START_TIME = 12;
    private static final int IDX_TIME_CONTROL_AND_AREA = 13;
    private static final int IDX_POWERFUL_MODE = 15;
    private static final int IDX_CRC = 17;

    private static final byte[] BASE_FRAME = {
            0x23, (byte) 0xCB, 0x26, 0x01, 0x00, 0x20,
            0x08, 0x06, 0x30, 0x45, 0x67, 0x00,
            0x00, 0x00, 0x10, 0x00, 0x00, 0x1F
    };

    public enum PowerMode {
        POWER_OFF(0b00000000),
        POWER_ON(0b00100000);

        private final int code;
        PowerMode(int code) { this.code = code; }
        public int code() { return code; }
    }

    public enum ClimateMode {
        HOT(0b00001000, 0b00000000),
        COLD(0b00011000, 0b00000110),
        DRY(0b00010000, 0b00000010),
        AUTO(0b00100000, 0b00000000);

        private final int code;
        private final int climate2;
        ClimateMode(int code, int climate2) {
            this.code = code;
            this.climate2 = climate2;
        }
        public int code() { return code; }
        public int climate2() { return climate2; }
    }

    public enum ISeeMode {
        ISEE_OFF(0b00000000),
        ISEE_ON(0b01000000);

        private final int code;
        ISeeMode(int code) { this.code = code; }
        public int code() { return code; }
    }

    public enum PowerfulMode {
        POWERFUL_OFF(0b00000000),
        POWERFUL_ON(0b00001000);

        private final int code;
        PowerfulMode(int code) { this.code = code; }
        public int code() { return code; }
    }

    public enum VanneHorizontalMode {
        NOT_SET(0b00000000),
        LEFT(0b00010000),
        MIDDLE_LEFT(0b00100000),
        MIDDLE(0b00110000),
        MIDDLE_RIGHT(0b01000000),
        RIGHT(0b01010000),
        SWING(0b11000000);

        private final int code;
        VanneHorizontalMode(int code) { this.code = code; }
        public int code() { return code; }
    }

    public enum FanMode {
        SPEED_1(0b00000001),
        SPEED_2(0b00000010),
        SPEED_3(0b00000011),
        AUTO(0b10000000);

        private final int code;
        FanMode(int code) { this.code = code; }
        public int code() { return code; }
    }

    public enum VanneVerticalMode {
        AUTO(0b01000000),
        TOP(0b01001000),
        MIDDLE_TOP(0b01010000),
        MIDDLE(0b01011000),
        MIDDLE_BOTTOM(0b01100000),
        BOTTOM(0b01101000),
        SWING(0b01111000);

        private final int code;
        VanneVerticalMode(int code) { this.code = code; }
        public int code() { return code; }
    }

    public enum TimeControlMode {
        NO_TIME_CONTROL(0b00000000),
        CONTROL_START(0b00000101),
        CONTROL_END(0b00000011),
        CONTROL_BOTH(0b00000111);

        private final int code;
        TimeControlMode(int code) { this.code = code; }
        public int code() { return code; }
    }

    public enum AreaMode {
        NOT_SET(0b00000000),
        LEFT(0b01000000),
        RIGHT(0b11000000),
        FULL(0b10000000);

        private final int code;
        AreaMode(int code) { this.code = code; }
        public int code() { return code; }
    }

    public record Command(
            ClimateMode climateMode,
            int temperature,
            FanMode fanMode,
            VanneVerticalMode vanneVerticalMode,
            VanneHorizontalMode vanneHorizontalMode,
            ISeeMode iseeMode,
            AreaMode areaMode,
            LocalTime startTime,
            LocalTime endTime,
            PowerfulMode powerful,
            PowerMode powerMode
    ) {
        public Command {
            Objects.requireNonNull(climateMode, "climateMode must not be null");
            Objects.requireNonNull(fanMode, "fanMode must not be null");
            Objects.requireNonNull(vanneVerticalMode, "vanneVerticalMode must not be null");
            Objects.requireNonNull(vanneHorizontalMode, "vanneHorizontalMode must not be null");
            Objects.requireNonNull(iseeMode, "iseeMode must not be null");
            Objects.requireNonNull(areaMode, "areaMode must not be null");
            Objects.requireNonNull(powerful, "powerful must not be null");
            Objects.requireNonNull(powerMode, "powerMode must not be null");
        }
    }

    private final int gpioPin;
    private final LogLevel logLevel;
    private final GpioWaveTransmitter transmitter;

    public Mitsubishi(int gpioPin, LogLevel logLevel) {
        this(gpioPin, logLevel, new PigpioFfmTransmitter());
    }

    public Mitsubishi(int gpioPin, LogLevel logLevel, GpioWaveTransmitter transmitter) {
        if (gpioPin < 0 || gpioPin > 31) {
            throw new IllegalArgumentException("gpioPin must be between 0 and 31, got " + gpioPin);
        }
        this.gpioPin = gpioPin;
        this.logLevel = logLevel == null ? LogLevel.MINIMAL : logLevel;
        this.transmitter = Objects.requireNonNull(transmitter, "transmitter must not be null");
    }

    public int gpioPin() {
        return gpioPin;
    }

    public List<Pulse> powerOff() {
        return powerOff(LocalTime.now());
    }

    public List<Pulse> powerOff(LocalTime clockTime) {
        Command cmd = new Command(
                ClimateMode.AUTO,
                21,
                FanMode.AUTO,
                VanneVerticalMode.AUTO,
                VanneHorizontalMode.SWING,
                ISeeMode.ISEE_OFF,
                AreaMode.NOT_SET,
                null,
                null,
                PowerfulMode.POWERFUL_OFF,
                PowerMode.POWER_OFF
        );
        return send(cmd, clockTime);
    }

    public List<Pulse> sendCommand(
            ClimateMode climateMode,
            int temperature,
            FanMode fanMode,
            VanneVerticalMode vanneVerticalMode,
            VanneHorizontalMode vanneHorizontalMode,
            ISeeMode iseeMode,
            AreaMode areaMode,
            PowerfulMode powerful
    ) {
        return sendCommand(
                climateMode,
                temperature,
                fanMode,
                vanneVerticalMode,
                vanneHorizontalMode,
                iseeMode,
                areaMode,
                null,
                null,
                powerful,
                LocalTime.now()
        );
    }

    public List<Pulse> sendCommand(
            ClimateMode climateMode,
            int temperature,
            FanMode fanMode,
            VanneVerticalMode vanneVerticalMode,
            VanneHorizontalMode vanneHorizontalMode,
            ISeeMode iseeMode,
            AreaMode areaMode,
            LocalTime startTime,
            LocalTime endTime,
            PowerfulMode powerful,
            LocalTime clockTime
    ) {
        Command cmd = new Command(
                climateMode,
                temperature,
                fanMode,
                vanneVerticalMode,
                vanneHorizontalMode,
                iseeMode,
                areaMode,
                startTime,
                endTime,
                powerful,
                PowerMode.POWER_ON
        );
        return send(cmd, clockTime);
    }

    public List<Pulse> send(Command command) {
        return send(command, LocalTime.now());
    }

    public List<Pulse> send(Command command, LocalTime clockTime) {
        byte[] frame = encodeFrame(command, clockTime);
        NecProtocol protocol = new NecProtocol(new NecProtocol.Config(
                FREQUENCY_HZ,
                DUTY_CYCLE,
                HDR_MARK,
                HDR_SPACE,
                BIT_MARK,
                ONE_SPACE,
                BIT_MARK,
                ZERO_SPACE,
                RPT_MARK,
                RPT_SPACE
        ));
        IrSender sender = new IrSender(gpioPin, protocol, logLevel, transmitter);
        return sender.sendData(frame, MAX_MASK, true, PACKET_REPEAT_COUNT);
    }

    /**
     * Encodes a {@link Command} into the 18-byte Mitsubishi IR frame (including CRC checksum),
     * matching the Python implementation byte-for-byte.
     */
    public static byte[] encodeFrame(Command command, LocalTime clockTime) {
        Objects.requireNonNull(command, "command must not be null");
        Objects.requireNonNull(clockTime, "clockTime must not be null");

        byte[] data = BASE_FRAME.clone();
        data[IDX_POWER] = (byte) command.powerMode().code();
        data[IDX_CLIMATE_AND_ISEE] = (byte) (command.climateMode().code() | command.iseeMode().code());

        int clampedTemp = Math.max(MIN_TEMP, Math.min(MAX_TEMP, command.temperature()));
        data[IDX_TEMPERATURE] = (byte) (clampedTemp - 16);

        data[IDX_CLIMATE_AND_HORIZONTAL_VANNE] = (byte) (
                command.climateMode().climate2() | command.vanneHorizontalMode().code()
        );
        data[IDX_FAN_AND_VERTICAL_VANNE] = (byte) (
                command.fanMode().code() | command.vanneVerticalMode().code()
        );

        data[IDX_CLOCK] = (byte) encodeTime(clockTime);
        data[IDX_END_TIME] = (byte) (command.endTime() == null ? 0 : encodeTime(command.endTime()));
        data[IDX_START_TIME] = (byte) (command.startTime() == null ? 0 : encodeTime(command.startTime()));

        TimeControlMode timeControl;
        if (command.endTime() != null && command.startTime() != null) {
            timeControl = TimeControlMode.CONTROL_BOTH;
        } else if (command.endTime() != null) {
            timeControl = TimeControlMode.CONTROL_END;
        } else if (command.startTime() != null) {
            timeControl = TimeControlMode.CONTROL_START;
        } else {
            timeControl = TimeControlMode.NO_TIME_CONTROL;
        }
        data[IDX_TIME_CONTROL_AND_AREA] = (byte) (timeControl.code() | command.areaMode().code());
        data[IDX_POWERFUL_MODE] = (byte) command.powerful().code();

        int sum = 0;
        for (int i = 0; i < IDX_CRC; i++) {
            sum += Byte.toUnsignedInt(data[i]);
        }
        data[IDX_CRC] = (byte) (sum & 0xFF);
        return data;
    }

    private static int encodeTime(LocalTime time) {
        return (time.getHour() * 6) + (time.getMinute() / 10);
    }
}

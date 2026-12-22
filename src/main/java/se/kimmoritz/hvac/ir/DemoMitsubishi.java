package se.kimmoritz.hvac.ir;

/**
 * Simple CLI demo mirroring {@code python/demo_mitsu.py}.
 * Uses {@link LoggingWaveTransmitter} when {@code --mock} is passed.
 */
public final class DemoMitsubishi {
    private DemoMitsubishi() {}

    public static void main(String[] args) throws InterruptedException {
        boolean mock = args.length > 0 && "--mock".equalsIgnoreCase(args[0]);
        GpioWaveTransmitter transmitter = mock ? new LoggingWaveTransmitter() : new PigpioFfmTransmitter();
        Mitsubishi hvac = new Mitsubishi(23, LogLevel.ERRORS_ONLY, transmitter);

        System.out.println("Power OFF");
        hvac.powerOff();
        Thread.sleep(2_000);

        System.out.println("Sending Cold 18C command");
        hvac.sendCommand(
                Mitsubishi.ClimateMode.COLD,
                18,
                Mitsubishi.FanMode.AUTO,
                Mitsubishi.VanneVerticalMode.AUTO,
                Mitsubishi.VanneHorizontalMode.NOT_SET,
                Mitsubishi.ISeeMode.ISEE_ON,
                Mitsubishi.AreaMode.FULL,
                Mitsubishi.PowerfulMode.POWERFUL_ON
        );
    }
}

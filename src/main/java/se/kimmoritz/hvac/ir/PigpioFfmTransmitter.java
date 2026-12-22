package se.kimmoritz.hvac.ir;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemoryLayout;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.StructLayout;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.util.List;
import java.util.logging.Logger;

/**
 * Raspberry Pi {@link GpioWaveTransmitter} backed by {@code libpigpio.so} via
 * the standard Java 25 Foreign Function &amp; Memory (FFM) API — no JNI wrapper required.
 * <p>
 * Note: Running against {@code libpigpio.so} on a Raspberry Pi typically requires
 * {@code --enable-native-access=ALL-UNNAMED} and root privileges (or appropriate capabilities).
 */
public final class PigpioFfmTransmitter implements GpioWaveTransmitter {
    private static final Logger LOG = Logger.getLogger(PigpioFfmTransmitter.class.getName());
    private static final int PI_OUTPUT = 1;
    private static final int PI_WAVE_MODE_ONE_SHOT = 0;

    private static final StructLayout PULSE_LAYOUT = MemoryLayout.structLayout(
            ValueLayout.JAVA_INT.withName("gpioOn"),
            ValueLayout.JAVA_INT.withName("gpioOff"),
            ValueLayout.JAVA_INT.withName("usDelay")
    );

    private final MethodHandle gpioInitialise;
    private final MethodHandle gpioSetMode;
    private final MethodHandle gpioWaveClear;
    private final MethodHandle gpioWaveAddGeneric;
    private final MethodHandle gpioWaveCreate;
    private final MethodHandle gpioWaveTxSend;
    private final MethodHandle gpioWaveTxBusy;
    private final MethodHandle gpioWaveDelete;
    private final MethodHandle gpioTerminate;

    public PigpioFfmTransmitter() {
        this("pigpio");
    }

    public PigpioFfmTransmitter(String libraryName) {
        Linker linker = Linker.nativeLinker();
        SymbolLookup lookup = SymbolLookup.libraryLookup(System.mapLibraryName(libraryName), Arena.global());

        this.gpioInitialise = downcall(linker, lookup, "gpioInitialise",
                FunctionDescriptor.of(ValueLayout.JAVA_INT));
        this.gpioSetMode = downcall(linker, lookup, "gpioSetMode",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
        this.gpioWaveClear = downcall(linker, lookup, "gpioWaveClear",
                FunctionDescriptor.of(ValueLayout.JAVA_INT));
        this.gpioWaveAddGeneric = downcall(linker, lookup, "gpioWaveAddGeneric",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
        this.gpioWaveCreate = downcall(linker, lookup, "gpioWaveCreate",
                FunctionDescriptor.of(ValueLayout.JAVA_INT));
        this.gpioWaveTxSend = downcall(linker, lookup, "gpioWaveTxSend",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
        this.gpioWaveTxBusy = downcall(linker, lookup, "gpioWaveTxBusy",
                FunctionDescriptor.of(ValueLayout.JAVA_INT));
        this.gpioWaveDelete = downcall(linker, lookup, "gpioWaveDelete",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
        this.gpioTerminate = downcall(linker, lookup, "gpioTerminate",
                FunctionDescriptor.ofVoid());
    }

    private static MethodHandle downcall(Linker linker, SymbolLookup lookup, String name, FunctionDescriptor descriptor) {
        MemorySegment address = lookup.find(name)
                .orElseThrow(() -> new UnsatisfiedLinkError("Symbol not found in libpigpio: " + name));
        return linker.downcallHandle(address, descriptor);
    }

    @Override
    public synchronized void transmit(int gpioPin, List<Pulse> pulses) {
        if (gpioPin < 0 || gpioPin > 31) {
            throw new IllegalArgumentException("gpioPin must be between 0 and 31, got " + gpioPin);
        }
        try (Arena arena = Arena.ofConfined()) {
            int init = (int) gpioInitialise.invokeExact();
            if (init < 0) {
                throw new IllegalStateException("pigpio gpioInitialise() failed with code " + init);
            }
            try {
                int modeRes = (int) gpioSetMode.invokeExact(gpioPin, PI_OUTPUT);
                if (modeRes != 0) {
                    throw new IllegalStateException("pigpio gpioSetMode() failed with code " + modeRes);
                }
                int clearRes = (int) gpioWaveClear.invokeExact();
                if (clearRes != 0) {
                    throw new IllegalStateException("pigpio gpioWaveClear() failed with code " + clearRes);
                }

                MemorySegment pulseBuffer = arena.allocate(PULSE_LAYOUT, pulses.size());
                long stride = PULSE_LAYOUT.byteSize();
                for (int i = 0; i < pulses.size(); i++) {
                    Pulse p = pulses.get(i);
                    long base = i * stride;
                    pulseBuffer.set(ValueLayout.JAVA_INT, base, p.gpioOn());
                    pulseBuffer.set(ValueLayout.JAVA_INT, base + 4, p.gpioOff());
                    pulseBuffer.set(ValueLayout.JAVA_INT, base + 8, p.usDelay());
                }

                int added = (int) gpioWaveAddGeneric.invokeExact(pulses.size(), pulseBuffer);
                if (added < 0) {
                    throw new IllegalStateException("pigpio gpioWaveAddGeneric() failed with code " + added);
                }

                int waveId = (int) gpioWaveCreate.invokeExact();
                if (waveId < 0) {
                    throw new IllegalStateException("pigpio gpioWaveCreate() failed with code " + waveId);
                }

                try {
                    int sent = (int) gpioWaveTxSend.invokeExact(waveId, PI_WAVE_MODE_ONE_SHOT);
                    if (sent < 0) {
                        throw new IllegalStateException("pigpio gpioWaveTxSend() failed with code " + sent);
                    }
                    while (((int) gpioWaveTxBusy.invokeExact()) != 0) {
                        Thread.sleep(100);
                    }
                    LOG.fine(() -> "Transmitted IR wave " + waveId + " (" + pulses.size() + " pulses) on GPIO " + gpioPin);
                } finally {
                    int ignored = (int) gpioWaveDelete.invokeExact(waveId);
                }
            } finally {
                gpioTerminate.invokeExact();
            }
        } catch (RuntimeException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for IR wave transmission", e);
        } catch (Throwable t) {
            throw new IllegalStateException("Failed to invoke libpigpio via FFM", t);
        }
    }
}

package se.kimmoritz.hvac.ir;

/**
 * Verbosity level for IR encoding/transmission diagnostics.
 */
public enum LogLevel {
    ERRORS_ONLY(0),
    MINIMAL(2),
    NORMAL(5),
    VERBOSE(10);

    private final int level;

    LogLevel(int level) {
        this.level = level;
    }

    public int level() {
        return level;
    }

    public boolean includes(LogLevel required) {
        return required.level <= this.level;
    }
}

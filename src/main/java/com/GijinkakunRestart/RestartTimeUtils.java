package com.GijinkakunRestart;

import java.time.LocalTime;
import java.time.temporal.ChronoUnit;

public final class RestartTimeUtils {

    private static final long SECONDS_IN_DAY = 24 * 60 * 60;
    private static final long TICKS_PER_SECOND = 20;

    private RestartTimeUtils() {
    }

    /**
     * Compute the tick delay until a warning should be issued.
     *
     * @param now                   current time
     * @param targetTime            restart time
     * @param warningSecondsBefore  seconds before restart to warn
     * @return non-negative delay in ticks
     */
    public static long computeDelayTicks(LocalTime now, LocalTime targetTime, long warningSecondsBefore) {
        long secondsUntilRestart = now.until(targetTime, ChronoUnit.SECONDS);
        if (secondsUntilRestart < 0) {
            secondsUntilRestart += SECONDS_IN_DAY;
        }
        long delaySeconds = secondsUntilRestart - warningSecondsBefore;
        return Math.max(delaySeconds * TICKS_PER_SECOND, 0);
    }

    /**
     * Compute the number of seconds until the restart time, wrapping to the next day if needed.
     *
     * @param now        current time
     * @param targetTime restart time
     * @return non-negative seconds until the target
     */
    public static long secondsUntilRestart(LocalTime now, LocalTime targetTime) {
        long secondsUntilRestart = now.until(targetTime, ChronoUnit.SECONDS);
        if (secondsUntilRestart < 0) {
            secondsUntilRestart += SECONDS_IN_DAY;
        }
        return secondsUntilRestart;
    }

    /**
     * Compute the seconds until the next restart, considering an optional forced restart time.
     *
     * @param now              current time
     * @param configuredTime   configured daily restart time
     * @param forcedRestartTime optional forced restart time (nullable)
     * @return non-negative seconds until the soonest restart
     */
    public static long secondsUntilNextRestart(LocalTime now, LocalTime configuredTime, LocalTime forcedRestartTime) {
        long configuredSeconds = secondsUntilRestart(now, configuredTime);
        if (forcedRestartTime == null) {
            return configuredSeconds;
        }
        long forcedSeconds = secondsUntilRestart(now, forcedRestartTime);
        return Math.min(forcedSeconds, configuredSeconds);
    }
}

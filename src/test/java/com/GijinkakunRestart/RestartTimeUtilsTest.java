package com.GijinkakunRestart;

import org.junit.jupiter.api.Test;

import java.time.LocalTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RestartTimeUtilsTest {

    @Test
    void computesDelaySameDay() {
        LocalTime now = LocalTime.of(10, 0);
        LocalTime restart = LocalTime.of(10, 30);
        long delay = RestartTimeUtils.computeDelayTicks(now, restart, 15 * 60);
        assertEquals(900 * 20, delay);
    }

    @Test
    void computesDelayAcrossMidnight() {
        LocalTime now = LocalTime.of(23, 50);
        LocalTime restart = LocalTime.of(0, 10);
        long delay = RestartTimeUtils.computeDelayTicks(now, restart, 5 * 60);
        assertEquals(900 * 20, delay);
    }

    @Test
    void clampsNegativeDelayToZero() {
        LocalTime now = LocalTime.of(10, 0);
        LocalTime restart = LocalTime.of(10, 0);
        long delay = RestartTimeUtils.computeDelayTicks(now, restart, 30 * 60);
        assertEquals(0, delay);
    }

    @Test
    void secondsUntilSameDay() {
        LocalTime now = LocalTime.of(9, 0);
        LocalTime restart = LocalTime.of(10, 0);
        long seconds = RestartTimeUtils.secondsUntilRestart(now, restart);
        assertEquals(3600, seconds);
    }

    @Test
    void secondsUntilAcrossMidnight() {
        LocalTime now = LocalTime.of(23, 50);
        LocalTime restart = LocalTime.of(0, 5);
        long seconds = RestartTimeUtils.secondsUntilRestart(now, restart);
        assertEquals(15 * 60, seconds);
    }

    @Test
    void nextRestartUsesForcedWhenSooner() {
        LocalTime now = LocalTime.of(10, 0);
        LocalTime configured = LocalTime.of(12, 0);
        LocalTime forced = LocalTime.of(10, 30);
        long seconds = RestartTimeUtils.secondsUntilNextRestart(now, configured, forced);
        assertEquals(30 * 60, seconds);
    }

    @Test
    void nextRestartUsesConfiguredWhenForcedIsLater() {
        LocalTime now = LocalTime.of(10, 0);
        LocalTime configured = LocalTime.of(10, 20);
        LocalTime forced = LocalTime.of(11, 0);
        long seconds = RestartTimeUtils.secondsUntilNextRestart(now, configured, forced);
        assertEquals(20 * 60, seconds);
    }
}

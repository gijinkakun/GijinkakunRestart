package com.GijinkakunRestart;

import be.seeseemelk.mockbukkit.MockBukkit;
import be.seeseemelk.mockbukkit.ServerMock;
import be.seeseemelk.mockbukkit.entity.PlayerMock;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GijinkakunRestartCommandTest {

    private ServerMock server;
    private GijinkakunRestart plugin;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.load(GijinkakunRestart.class);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void forcedRestartCancelsDailyAndSchedulesForcedTasks() {
        assertTrue(plugin.getScheduledDailyTaskCountForTest() > 0, "Daily restart should be scheduled on enable");

        PlayerMock admin = server.addPlayer();
        admin.setOp(true);
        server.dispatchCommand(admin, "gijinkakunrestart 1");

        assertEquals(0, plugin.getScheduledDailyTaskCountForTest(), "Daily tasks should be cancelled for forced restart");
        assertTrue(plugin.getScheduledForcedTaskCountForTest() > 0, "Forced restart tasks should be scheduled");
        assertNotNull(plugin.getNextForcedRestartTimeForTest(), "Forced restart time should be recorded");
    }

    @Test
    void timeCommandUsesForcedWhenScheduled() {
        PlayerMock admin = server.addPlayer();
        admin.setOp(true);
        server.dispatchCommand(admin, "gijinkakunrestart 1");

        Duration untilRestart = plugin.timeUntilNextRestart();
        assertTrue(untilRestart.getSeconds() <= 60 && untilRestart.getSeconds() > 0, "Forced restart should be the next restart");

        PlayerMock viewer = server.addPlayer();
        server.dispatchCommand(viewer, "gijinkakunrestart time");
        String message = viewer.nextMessage();
        assertNotNull(message, "Time command should respond");
        assertTrue(message.contains("Server Restart in"), "Response should include restart countdown");
    }
}

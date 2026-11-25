package dev.adenvt.stoneportal.portal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.bukkit.Axis;
import org.junit.jupiter.api.Test;

class EntryCountdownTest {

    private static final Portal GATE_A = portal("a");
    private static final Portal GATE_B = portal("b");
    private static final UUID PLAYER = UUID.randomUUID();

    @Test
    void doesNotRestartWhileTheSameGateIsCounting() {
        EntryCountdown<String> countdown = new EntryCountdown<>();
        countdown.arm(PLAYER, GATE_A, "a-task");

        assertTrue(countdown.armedFor(PLAYER, GATE_A));
        assertFalse(countdown.armedFor(PLAYER, GATE_B));
    }

    @Test
    void runningIntoASecondGateReplacesTheFirstCountdown() {
        EntryCountdown<String> countdown = new EntryCountdown<>();
        assertNull(countdown.arm(PLAYER, GATE_A, "a-task"));

        assertEquals(
                "a-task",
                countdown.arm(PLAYER, GATE_B, "b-task"),
                "the first gate's task is handed back so it can be cancelled");
        assertFalse(countdown.complete(PLAYER, GATE_A), "a slow run must not be crossed by the gate it left behind");
        assertTrue(countdown.armedFor(PLAYER, GATE_B));
    }

    @Test
    void onlyTheArmingGateCanFinishTheCountdown() {
        EntryCountdown<String> countdown = new EntryCountdown<>();
        countdown.arm(PLAYER, GATE_A, "a-task");

        assertFalse(countdown.complete(PLAYER, GATE_B), "a gate that never armed this cannot cross it");
        assertTrue(countdown.complete(PLAYER, GATE_A));
        assertFalse(countdown.complete(PLAYER, GATE_A), "a finished countdown cannot finish twice");
    }

    @Test
    void leavingThePortalTakesItsCountdownAway() {
        EntryCountdown<String> countdown = new EntryCountdown<>();
        countdown.arm(PLAYER, GATE_A, "a-task");

        assertEquals("a-task", countdown.take(PLAYER));
        assertNull(countdown.take(PLAYER), "nothing left to cancel");
        assertFalse(countdown.complete(PLAYER, GATE_A), "a taken countdown never crosses");
    }

    @Test
    void eachPlayerCountsDownOnTheirOwn() {
        EntryCountdown<String> countdown = new EntryCountdown<>();
        UUID other = UUID.randomUUID();

        assertNull(countdown.arm(PLAYER, GATE_A, "player-a"));
        assertNull(countdown.arm(other, GATE_B, "other-b"));

        assertTrue(countdown.complete(other, GATE_B));
        assertTrue(countdown.armedFor(PLAYER, GATE_A), "one player's finish leaves the other counting");
    }

    private static Portal portal(String name) {
        PortalShape shape = new PortalShape(new BlockPos(0, 0, 0), new BlockPos(1, 2, 0), Axis.Z, 2, 3);
        return new Portal(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "world",
                name,
                name,
                shape,
                new BlockPos(2, 0, 0),
                new BlockPos(-1, 0, 0),
                System.currentTimeMillis());
    }
}

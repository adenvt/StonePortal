package dev.adenvt.stoneportal.portal;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LeashCarryTest {

    @Test
    void carriesALeashedEntityHeldByTheCrossingPlayer() {
        assertTrue(LeashCarry.shouldCarry(true, true, 9.0D), "3 blocks behind the player");
    }

    @Test
    void ignoresAnEntityLeashedToSomebodyElse() {
        assertFalse(LeashCarry.shouldCarry(true, false, 1.0D));
    }

    @Test
    void ignoresAnEntityBeyondTheLeashRange() {
        assertFalse(LeashCarry.shouldCarry(true, true, LeashCarry.MAX_DISTANCE_SQUARED + 1.0D));
    }
}

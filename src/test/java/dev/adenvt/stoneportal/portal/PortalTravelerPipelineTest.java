package dev.adenvt.stoneportal.portal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import org.bukkit.Axis;
import org.junit.jupiter.api.Test;

/**
 * Proves the order of the travel pipeline (partner, access, cost) and that the phase 2
 * seams can short circuit it.
 */
class PortalTravelerPipelineTest {

    private static final Portal SOURCE = portal();
    private static final Portal PARTNER = portal();

    @Test
    void failsWithoutPartner() {
        AtomicInteger calls = new AtomicInteger();

        TravelPipeline.Outcome outcome = TravelPipeline.evaluate(
                SOURCE,
                Optional.empty(),
                destination -> calls.incrementAndGet() > 0,
                destination -> calls.incrementAndGet() > 0);

        assertEquals(TravelPipeline.Result.NO_PARTNER, outcome.result());
        assertNull(outcome.destination());
        assertEquals(0, calls.get());
    }

    @Test
    void accessIsCheckedBeforeCost() {
        AtomicInteger costCalls = new AtomicInteger();

        TravelPipeline.Outcome outcome = TravelPipeline.evaluate(
                SOURCE, Optional.of(PARTNER), destination -> false, destination -> costCalls.incrementAndGet() > 0);

        assertEquals(TravelPipeline.Result.DENIED, outcome.result());
        assertEquals("no-access", outcome.messageKey());
        assertEquals(0, costCalls.get());
    }

    @Test
    void refusedCostStopsTheTravel() {
        Predicate<Portal> allowed = destination -> true;

        TravelPipeline.Outcome outcome =
                TravelPipeline.evaluate(SOURCE, Optional.of(PARTNER), allowed, destination -> false);

        assertEquals(TravelPipeline.Result.DENIED, outcome.result());
        assertEquals("insufficient-funds", outcome.messageKey());
    }

    @Test
    void travelsWhenAccessAndCostPass() {
        TravelPipeline.Outcome outcome =
                TravelPipeline.evaluate(SOURCE, Optional.of(PARTNER), destination -> true, destination -> true);

        assertEquals(TravelPipeline.Result.TRAVEL, outcome.result());
        assertSame(PARTNER, outcome.destination());
    }

    private static Portal portal() {
        PortalShape shape = new PortalShape(new BlockPos(0, 0, 0), new BlockPos(1, 2, 0), Axis.Z, 2, 3);
        return new Portal(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "world",
                "home",
                "Home",
                shape,
                new BlockPos(2, 0, 0),
                new BlockPos(-1, 0, 0),
                System.currentTimeMillis());
    }
}

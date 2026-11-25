package dev.adenvt.stoneportal.portal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class VanillaPortalLinkTest {

    @Test
    void aimsAtTheNearestPortalThatIsNotOurs() {
        List<VanillaPortalLink.Candidate> candidates = List.of(
                new VanillaPortalLink.Candidate(4.0, true),
                new VanillaPortalLink.Candidate(12.0, false),
                new VanillaPortalLink.Candidate(20.0, false));

        VanillaPortalLink.Decision decision = VanillaPortalLink.choose(candidates, 128);

        assertEquals(1, decision.targetIndex());
        assertEquals(1, decision.searchRadius());
        assertFalse(decision.refuse());
    }

    @Test
    void leavesTheNearestVanillaPortalAlone() {
        List<VanillaPortalLink.Candidate> candidates =
                List.of(new VanillaPortalLink.Candidate(6.0, false), new VanillaPortalLink.Candidate(8.0, true));

        assertEquals(0, VanillaPortalLink.choose(candidates, 128).targetIndex());
    }

    @Test
    void refusesTheTripWhenEveryCandidateIsOurs() {
        List<VanillaPortalLink.Candidate> candidates =
                List.of(new VanillaPortalLink.Candidate(9.0, true), new VanillaPortalLink.Candidate(30.0, true));

        VanillaPortalLink.Decision decision = VanillaPortalLink.choose(candidates, 128);

        assertEquals(-1, decision.targetIndex());
        assertEquals(128, decision.searchRadius());
        assertTrue(decision.refuse());
    }

    @Test
    void keepsTheRadiusWhenThereIsNothingToLinkTo() {
        VanillaPortalLink.Decision decision = VanillaPortalLink.choose(List.of(), 128);

        assertEquals(128, decision.searchRadius());
        assertFalse(decision.refuse());
    }

    @Test
    void cannotShortenBelowTheMinimumRadius() {
        List<VanillaPortalLink.Candidate> candidates =
                List.of(new VanillaPortalLink.Candidate(0.0, true), new VanillaPortalLink.Candidate(0.0, false));

        assertEquals(1, VanillaPortalLink.choose(candidates, 128).searchRadius());
    }
}

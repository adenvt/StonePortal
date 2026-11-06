package dev.adenvt.stoneportal.portal;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
    }

    @Test
    void leavesTheNearestVanillaPortalAlone() {
        List<VanillaPortalLink.Candidate> candidates = List.of(
                new VanillaPortalLink.Candidate(6.0, false),
                new VanillaPortalLink.Candidate(8.0, true));

        assertEquals(0, VanillaPortalLink.choose(candidates, 128).targetIndex());
    }

    @Test
    void shortensTheSearchWhenEveryCandidateIsOurs() {
        List<VanillaPortalLink.Candidate> candidates = List.of(
                new VanillaPortalLink.Candidate(9.0, true),
                new VanillaPortalLink.Candidate(30.0, true));

        VanillaPortalLink.Decision decision = VanillaPortalLink.choose(candidates, 128);

        assertEquals(-1, decision.targetIndex());
        assertEquals(8, decision.searchRadius());
    }

    @Test
    void keepsTheRadiusWhenThereIsNothingToLinkTo() {
        assertEquals(128, VanillaPortalLink.choose(List.of(), 128).searchRadius());
    }

    @Test
    void cannotShortenBelowTheMinimumRadius() {
        List<VanillaPortalLink.Candidate> candidates = List.of(new VanillaPortalLink.Candidate(0.0, true));

        assertEquals(1, VanillaPortalLink.choose(candidates, 128).searchRadius());
    }
}

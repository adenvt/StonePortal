package dev.adenvt.stoneportal.economy;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TravelCostProviderTest {

    private static TravelCostProvider.Cost ten() {
        return new TravelCostProvider.Cost(10.0D, "coins");
    }

    @Test
    void aLonePlayerPaysTheBasePriceOnce() {
        assertEquals(10.0D, ten().times(1).amount(), "one traveller, one fare");
    }

    @Test
    void everyExtraTravellerMultipliesTheFare() {
        assertEquals(30.0D, ten().times(3).amount(), "player + 2 mobs");
        assertEquals(40.0D, ten().times(4).amount(), "player + 3 mobs");
    }

    @Test
    void aNonPositiveTravellerCountStillPaysTheBasePriceOnce() {
        assertEquals(10.0D, ten().times(0).amount());
        assertEquals(10.0D, ten().times(-2).amount());
    }

    @Test
    void theCurrencyLabelIsPreserved() {
        assertEquals("coins", ten().times(5).currencyLabel());
    }
}

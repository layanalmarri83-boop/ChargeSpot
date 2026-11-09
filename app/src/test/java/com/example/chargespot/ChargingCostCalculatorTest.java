package com.example.chargespot;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class ChargingCostCalculatorTest {
    @Test
    public void calculateCost_returnsCorrectAmount() {
        double result = ChargingCostCalculator.calculateCost(20.0, 0.75);
        assertEquals(15.0, result, 0.001);
    }

    @Test
    public void calculateCost_returnsZeroForNoEnergy() {
        double result = ChargingCostCalculator.calculateCost(0.0, 0.75);
        assertEquals(0.0, result, 0.001);
    }

    @Test(expected = IllegalArgumentException.class)
    public void calculateCost_rejectsNegativeEnergy() {
        ChargingCostCalculator.calculateCost(-5.0, 0.75);
    }
}
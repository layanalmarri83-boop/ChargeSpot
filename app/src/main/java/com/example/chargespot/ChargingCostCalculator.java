package com.example.chargespot;

import java.math.BigDecimal;
import java.math.RoundingMode;

public class ChargingCostCalculator {
    // Calculate charging cost based on actual energy used
    public static double calculateCost(double energyUsedKwh, double pricePerKwh) {

        if (!Double.isFinite(energyUsedKwh) ||
                !Double.isFinite(pricePerKwh) ||
                energyUsedKwh < 0 ||
                pricePerKwh < 0) {
            throw new IllegalArgumentException("Invalid charging data");
        }

        BigDecimal energy = BigDecimal.valueOf(energyUsedKwh);
        BigDecimal price = BigDecimal.valueOf(pricePerKwh);

        return energy.multiply(price)
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();
    }
}
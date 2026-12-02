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
    public static double resolvePowerKw(
            String chargingType, Double storedPowerKw) {

        if (storedPowerKw != null) {
            if (!Double.isFinite(storedPowerKw)
                    || storedPowerKw <= 0) {
                throw new IllegalArgumentException(
                        "Invalid charger power.");
            }
            return storedPowerKw;
        }

        if ("AC".equalsIgnoreCase(chargingType)) {
            return 22.0;
        }

        if ("DC".equalsIgnoreCase(chargingType)) {
            return 50.0;
        }

        throw new IllegalArgumentException(
                "Invalid charging type.");
    }

    public static double calculateEnergy(
            long startedAtMillis,
            long endedAtMillis,
            double powerKw) {

        if (startedAtMillis < 0
                || endedAtMillis < startedAtMillis
                || !Double.isFinite(powerKw)
                || powerKw <= 0) {

            throw new IllegalArgumentException(
                    "Invalid charging session data.");
        }

        double durationHours =
                (endedAtMillis - startedAtMillis) / 3600000.0;

        return durationHours * powerKw;
    }
}
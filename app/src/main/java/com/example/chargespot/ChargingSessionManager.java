package com.example.chargespot;

import com.google.firebase.Timestamp;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;

public class ChargingSessionManager {

    static Map<String, Object> buildCompletionData(
            Timestamp startedAt,
            String date,
            String endTime,
            double powerKw,
            double pricePerKwh,
            long nowMillis) {

        if (startedAt == null) {
            throw new IllegalArgumentException(
                    "Session start time is missing.");
        }

        long startedAtMillis =
                startedAt.toDate().getTime();

        long endedAtMillis =
                ReservationHoldManager.startMillis(
                        date, endTime);

        if (endedAtMillis <= startedAtMillis) {
            throw new IllegalArgumentException(
                    "Invalid session end time.");
        }

        if (nowMillis < endedAtMillis) {
            throw new IllegalStateException(
                    "Charging session has not ended yet.");
        }

        double energyKwh =
                ChargingCostCalculator.calculateEnergy(
                        startedAtMillis,
                        endedAtMillis,
                        powerKw);

        double cost =
                ChargingCostCalculator.calculateCost(
                        energyKwh, pricePerKwh);

        if (!Double.isFinite(energyKwh)
                || !Double.isFinite(cost)) {
            throw new IllegalArgumentException(
                    "Invalid charging calculation.");
        }

        Map<String, Object> updates = new HashMap<>();

        updates.put("endedAt",
                new Timestamp(new Date(endedAtMillis)));

        updates.put("energyKwh", energyKwh);
        updates.put("cost", cost);
        updates.put("status", "Completed");

        return updates;
    }
}

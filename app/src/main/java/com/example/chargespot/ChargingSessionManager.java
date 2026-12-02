package com.example.chargespot;

import com.google.firebase.Timestamp;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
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
    public static Task<Void> completeSession(String sessionId) {

        FirebaseUser driver =
                FirebaseAuth.getInstance().getCurrentUser();

        if (driver == null) {
            return Tasks.forException(
                    new IllegalStateException("Please sign in first."));
        }

        if (sessionId == null || sessionId.trim().isEmpty()) {
            return Tasks.forException(
                    new IllegalArgumentException("Invalid session ID."));
        }

        FirebaseFirestore db = FirebaseFirestore.getInstance();

        DocumentReference sessionRef =
                db.collection("sessions").document(sessionId);

        return db.runTransaction(transaction -> {

            DocumentSnapshot session =
                    transaction.get(sessionRef);

            if (!session.exists()
                    || !driver.getUid().equals(
                    session.getString("driverId"))) {
                throw sessionError("Charging session not found.");
            }

            String status = session.getString("status");

            if ("Completed".equals(status)) {
                return null;
            }

            if (!"Active".equals(status)) {
                throw sessionError("Charging session is not active.");
            }

            String reservationId =
                    session.getString("reservationId");

            String stationId =
                    session.getString("stationId");

            String chargerId =
                    session.getString("chargerId");

            if (reservationId == null || reservationId.isEmpty()
                    || stationId == null || stationId.isEmpty()
                    || chargerId == null || chargerId.isEmpty()){


                throw sessionError("Missing session information.");

            }

            DocumentReference reservationRef =
                    db.collection("reservations")
                            .document(reservationId);

            DocumentReference chargerRef =
                    db.collection("stations")
                            .document(stationId)
                            .collection("chargers")
                            .document(chargerId);

            DocumentSnapshot reservation =
                    transaction.get(reservationRef);

            DocumentSnapshot charger =
                    transaction.get(chargerRef);

            if (!reservation.exists()
                    || !driver.getUid().equals(
                    reservation.getString("driverId"))
                    || !stationId.equals(
                    reservation.getString("stationId"))
                    || !chargerId.equals(
                    reservation.getString("chargerId"))
                    || !"Checked In".equals(
                    reservation.getString("status"))) {

                throw sessionError("Invalid charging reservation.");
            }

            if (!charger.exists()
                    || !"occupied".equals(charger.getString("status"))
                    || !reservationId.equals(
                    charger.getString("checkInReservationId"))) {

                throw sessionError("Invalid charger status.");
            }

            Double pricePerKwh =
                    session.getDouble("pricePerKwh");

            if (pricePerKwh == null) {
                throw sessionError("Session price is missing.");
            }

            double powerKw =
                    ChargingCostCalculator.resolvePowerKw(
                            charger.getString("chargingType"),
                            charger.getDouble("powerKw"));

            Map<String, Object> updates =
                    buildCompletionData(
                            session.getTimestamp("startedAt"),
                            reservation.getString("date"),
                            reservation.getString("endTime"),
                            powerKw,
                            pricePerKwh,
                            System.currentTimeMillis());

            transaction.update(sessionRef, updates);

            ChargingSessionEndHelper
                    .completeReservationAndReleaseCharger(
                            transaction,
                            reservationRef,
                            chargerRef);

            return null;
        });
    }

    private static FirebaseFirestoreException sessionError(
            String message) {

        return new FirebaseFirestoreException(
                message,
                FirebaseFirestoreException.Code.FAILED_PRECONDITION);
    }
}

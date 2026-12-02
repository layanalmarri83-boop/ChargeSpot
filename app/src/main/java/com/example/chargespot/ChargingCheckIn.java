package com.example.chargespot;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
public class ChargingCheckIn {
    static String checkTime(String date, String startTime, long now) {
        long start = ReservationHoldManager.startMillis(date, startTime);
        long deadline = ReservationHoldManager.deadlineMillis(date, startTime);

        if (start < 0 || deadline < 0) {
            return "Reservation time is unavailable.";
        }

        if (now < start) {
            return "Check-in opens at " + startTime + ".";
        }

        if (now >= deadline) {
            return "The check-in period has ended.";
        }

        return null;
    }
    static String checkReservation(
            com.google.firebase.firestore.DocumentSnapshot reservation,
            String driverUid,
            long now) {
        if (driverUid == null || driverUid.isEmpty()) {
            return "Please sign in first.";
        }

        if (!reservation.exists()) {
            return "Reservation not found.";
        }

        if (!driverUid.equals(reservation.getString("driverId"))) {
            return "This reservation does not belong to you.";
        }

        if (!"Reserved".equals(reservation.getString("status"))) {
            return "This reservation is no longer available for check-in.";
        }

        return checkTime(
                reservation.getString("date"),
                reservation.getString("startTime"),
                now);
    }
    public static Task<String> checkIn(String reservationId) {
        FirebaseUser driver = FirebaseAuth.getInstance().getCurrentUser();
        if (driver == null) {
            return Tasks.forException(
                    new IllegalStateException("Please sign in first."));
        }

        if (reservationId == null || reservationId.isEmpty()) {
            return Tasks.forException(
                    new IllegalArgumentException("Reservation not found."));
        }

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        DocumentReference reservationRef =
                db.collection("reservations").document(reservationId);
        DocumentReference sessionRef =
                db.collection("sessions").document();
        return db.runTransaction(transaction -> {
            DocumentSnapshot reservation = transaction.get(reservationRef);

            String error = checkReservation(
                    reservation, driver.getUid(), System.currentTimeMillis());

            if (error != null) {
                throw new FirebaseFirestoreException(error,
                        FirebaseFirestoreException.Code.FAILED_PRECONDITION);
            }

            String stationId = reservation.getString("stationId");
            String chargerId = reservation.getString("chargerId");

            if (stationId == null || stationId.isEmpty()
                    || chargerId == null || chargerId.isEmpty()) {
                throw new FirebaseFirestoreException(
                        "The reservation is missing its station or charger.",
                        FirebaseFirestoreException.Code.FAILED_PRECONDITION);
            }

            DocumentReference chargerRef = db.collection("stations")
                    .document(stationId)
                    .collection("chargers")
                    .document(chargerId);

            DocumentSnapshot charger = transaction.get(chargerRef);
            String status = charger.getString("status");

            if (!"reserved".equals(status) && !"available".equals(status)) {
                throw new FirebaseFirestoreException(
                        "This charger is not available for check-in.",
                        FirebaseFirestoreException.Code.FAILED_PRECONDITION);
            }
            Double pricePerKwh = charger.getDouble("pricePerKwh");

            if (pricePerKwh == null
                    || !Double.isFinite(pricePerKwh)
                    || pricePerKwh < 0) {

                throw new FirebaseFirestoreException(
                        "Invalid charger price.",
                        FirebaseFirestoreException.Code.FAILED_PRECONDITION);
            }

            java.util.Map<String, Object> sessionData =
                    new java.util.HashMap<>();

            sessionData.put("driverId", driver.getUid());
            sessionData.put("reservationId", reservationId);
            sessionData.put("stationId", stationId);
            sessionData.put("chargerId", chargerId);
            sessionData.put("startedAt", FieldValue.serverTimestamp());
            sessionData.put("endedAt", null);
            sessionData.put("status", "Active");
            sessionData.put("energyKwh", 0.0);
            sessionData.put("pricePerKwh", pricePerKwh);
            sessionData.put("cost", 0.0);

            transaction.set(sessionRef, sessionData);
            transaction.update(reservationRef,
                    "status", "Checked In",
                    "checkedInAt", FieldValue.serverTimestamp(),
                    "sessionId", sessionRef.getId());
            transaction.update(chargerRef,
                    "status", "occupied",
                    "checkInReservationId", reservationId);

            return sessionRef.getId();

        });
    }

            }
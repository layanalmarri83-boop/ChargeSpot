package com.example.chargespot;

import android.util.Log;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Transaction;

import java.util.Random;

public class IoTSensorSimulator {

    private static final String TAG = "IoTSimulator";

    private final FirebaseFirestore db =
            FirebaseFirestore.getInstance();

    private final Random random = new Random();

    private final ChargerStatusProcessor processor =
            new ChargerStatusProcessor();

    public void simulateStatusUpdate() {

        db.collection("stations")
                .get()
                .addOnSuccessListener(stations -> {

                    for (DocumentSnapshot station : stations) {

                        station.getReference()
                                .collection("chargers")
                                .get()
                                .addOnSuccessListener(chargers -> {

                                    for (DocumentSnapshot charger : chargers) {
                                        processCharger(charger);
                                    }
                                })
                                .addOnFailureListener(e ->
                                        Log.e(TAG, "Charger read failed", e));
                    }
                })
                .addOnFailureListener(e ->
                        Log.e(TAG, "Station read failed", e));
    }

    private void processCharger(DocumentSnapshot charger) {

        boolean vehicleDetected = random.nextBoolean();

        boolean connectorConnected =
                vehicleDetected && random.nextInt(100) < 90;

        boolean faultDetected =
                !vehicleDetected && random.nextInt(100) < 3;

        IoTSensorReading reading = new IoTSensorReading(
                vehicleDetected,
                connectorConnected,
                faultDetected
        );

        String newStatus = processor.determineStatus(reading);

        db.runTransaction((Transaction.Function<Void>) transaction -> {

            DocumentSnapshot current =
                    transaction.get(charger.getReference());

            String currentStatus = current.getString("status");

            String reservationId =
                    current.getString("checkInReservationId");

            Boolean simulated =
                    current.getBoolean("iotSimulated");

            if (currentStatus == null
                    || "reserved".equalsIgnoreCase(currentStatus)
                    || "out_of_service".equalsIgnoreCase(currentStatus)
                    || "out of service".equalsIgnoreCase(currentStatus)
                    || reservationId != null
                    || ("occupied".equalsIgnoreCase(currentStatus)
                    && !Boolean.TRUE.equals(simulated))) {

                return null;
            }

            transaction.update(
                    charger.getReference(),
                    "status", newStatus,
                    "vehicleDetected", vehicleDetected,
                    "connectorConnected", connectorConnected,
                    "faultDetected", faultDetected,
                    "lastSensorReading", System.currentTimeMillis(),
                    "iotSimulated", true
            );

            return null;

        }).addOnSuccessListener(unused ->
                Log.d(TAG, "Sensor update completed: " + charger.getId())
        ).addOnFailureListener(e ->
                Log.e(TAG, "Transaction failed: " + charger.getId(), e));
    }
}
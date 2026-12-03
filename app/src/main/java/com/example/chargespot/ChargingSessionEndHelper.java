package com.example.chargespot;

import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.Transaction;

public class ChargingSessionEndHelper {

    public static void completeReservationAndReleaseCharger(
            Transaction transaction,
            DocumentReference reservationRef,
            DocumentReference chargerRef) {

        if (transaction == null
                || reservationRef == null
                || chargerRef == null) {
            throw new IllegalArgumentException(
                    "Transaction and document references are required.");
        }

        // Update reservation status
        transaction.update(
                reservationRef,
                "status", "Completed"
        );

        // Release the charger
        transaction.update(
                chargerRef,
                "status", "available",
                "checkInReservationId", FieldValue.delete()
        );
    }
}

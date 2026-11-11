package com.example.chargespot;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ReservationHoldManager {
    public static final int CHECK_IN_LIMIT_MINUTES = 15;

    public static long startMillis(String date, String time) {
        if (date == null || time == null) {
            return -1;
        }

        try {
            Date start = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
                    .parse(date + " " + time);
            return start == null ? -1 : start.getTime();
        } catch (ParseException exception) {
            return -1;
        }
    }

    public static long deadlineMillis(String date, String time) {
        long start = startMillis(date, time);
        return start < 0 ? -1 : start + CHECK_IN_LIMIT_MINUTES * 60L * 1000L;
    }

    public static void updateAll(Runnable onDone) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        db.collection("reservations")
                .whereEqualTo("status", "Reserved")
                .get()
                .addOnSuccessListener(snapshot -> {
                    long now = System.currentTimeMillis();
                    List<Task<?>> tasks = new ArrayList<>();

                    for (QueryDocumentSnapshot doc : snapshot) {
                        String date = doc.getString("date");
                        String startTime = doc.getString("startTime");
                        String stationId = doc.getString("stationId");
                        String chargerId = doc.getString("chargerId");

                        long start = startMillis(date, startTime);
                        long deadline = deadlineMillis(date, startTime);

                        if (start < 0 || stationId == null || chargerId == null) {
                            continue;
                        }

                        DocumentReference charger = db.collection("stations")
                                .document(stationId)
                                .collection("chargers")
                                .document(chargerId);

                        if (now >= deadline) {
                            tasks.add(doc.getReference().update("status", "Expired"));
                            tasks.add(switchStatus(charger, "reserved", "available"));
                        } else if (now >= start) {
                            tasks.add(switchStatus(charger, "available", "reserved"));
                        }
                    }

                    Tasks.whenAllComplete(tasks).addOnCompleteListener(task -> {
                        if (onDone != null) {
                            onDone.run();
                        }
                    });
                })
                .addOnFailureListener(exception -> {
                    if (onDone != null) {
                        onDone.run();
                    }
                });
    }

    private static Task<Void> switchStatus(
            DocumentReference charger, String from, String to) {
        return charger.get().continueWithTask(task -> {
            DocumentSnapshot doc = task.getResult();

            if (doc != null && doc.exists()
                    && from.equals(doc.getString("status"))) {
                return charger.update("status", to);
            }

            return Tasks.<Void>forResult(null);
        });
    }
}

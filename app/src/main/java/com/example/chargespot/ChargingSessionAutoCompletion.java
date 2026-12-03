package com.example.chargespot;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.HashSet;
import java.util.Set;

public class ChargingSessionAutoCompletion {

    private static final String TAG = "AutoCompletion";
    private static final long CHECK_INTERVAL = 30000L;

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Set<String> processingSessions = new HashSet<>();

    private boolean monitoring = false;

    public interface OnSessionCompletedListener {
        void onSessionCompleted(String sessionId);
    }

    private OnSessionCompletedListener completionListener;

    public void setOnSessionCompletedListener(
            OnSessionCompletedListener listener) {
        this.completionListener = listener;
    }

    private final Runnable checkRunnable = new Runnable() {
        @Override
        public void run() {
            if (!monitoring) {
                return;
            }

            checkActiveSessions();

            handler.postDelayed(this, CHECK_INTERVAL);
        }
    };

    public void startMonitoring() {
        if (monitoring) {
            return;
        }

        monitoring = true;
        handler.post(checkRunnable);
    }

    public void stopMonitoring() {
        monitoring = false;
        handler.removeCallbacks(checkRunnable);
    }

    private void checkActiveSessions() {

        FirebaseUser driver = FirebaseAuth.getInstance().getCurrentUser();

        if (driver == null) {
            return;
        }

        db.collection("sessions")
                .whereEqualTo("driverId", driver.getUid())
                .whereEqualTo("status", "Active")
                .get()
                .addOnSuccessListener(snapshot -> {

                    for (QueryDocumentSnapshot session : snapshot) {

                        String sessionId = session.getId();
                        String reservationId =
                                session.getString("reservationId");

                        if (reservationId == null
                                || processingSessions.contains(sessionId)) {
                            continue;
                        }

                        checkReservationEndTime(sessionId, reservationId);
                    }
                })
                .addOnFailureListener(error ->
                        Log.e(TAG, "Failed to load sessions", error));
    }

    private void checkReservationEndTime(
            String sessionId,
            String reservationId) {

        processingSessions.add(sessionId);

        db.collection("reservations")
                .document(reservationId)
                .get()
                .addOnSuccessListener(reservation -> {

                    if (!reservation.exists()) {
                        processingSessions.remove(sessionId);
                        return;
                    }

                    String date = reservation.getString("date");
                    String endTime = reservation.getString("endTime");

                    long endMillis =
                            ReservationHoldManager.startMillis(
                                    date, endTime);

                    if (endMillis < 0) {
                        processingSessions.remove(sessionId);
                        return;
                    }

                    if (System.currentTimeMillis() >= endMillis) {

                        ChargingSessionManager.completeSession(sessionId)
                                .addOnSuccessListener(unused -> {

                                    Log.d(TAG,
                                            "Session completed: " + sessionId);

                                    processingSessions.remove(sessionId);
                                    if (monitoring && completionListener != null) {
                                        completionListener.onSessionCompleted(sessionId);
                                    }
                                })
                                .addOnFailureListener(error -> {

                                    Log.e(TAG,
                                            "Failed to complete session",
                                            error);
                                    processingSessions.remove(sessionId);
                                });

                    } else {
                        processingSessions.remove(sessionId);
                    }
                })
                .addOnFailureListener(error -> {

                    Log.e(TAG,
                            "Failed to read reservation",
                            error);

                    processingSessions.remove(sessionId);
                });
    }
}
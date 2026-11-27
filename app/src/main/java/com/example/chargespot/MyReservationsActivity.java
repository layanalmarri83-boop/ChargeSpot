package com.example.chargespot;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.WriteBatch;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MyReservationsActivity extends AppCompatActivity {
    private ListView reservationList;
    private final List<DocumentSnapshot> shownReservations = new ArrayList<>();
    private Map<String, String> stationNames = new HashMap<>();
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            Intent intent = new Intent(MyReservationsActivity.this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
            return;
        }
        setContentView(R.layout.activity_my_reservations);

        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.main), (view, insets) -> {
                    Insets bars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars());
                    int side = (int) (24 * getResources().getDisplayMetrics().density);
                    view.setPadding(
                            bars.left + side, bars.top + side,
                            bars.right + side, bars.bottom + side);
                    return insets;
                });

        reservationList = findViewById(R.id.reservationList);
        reservationList.setOnItemClickListener((parent, view, position, id) ->
                onReservationClicked(position));
        findViewById(R.id.backButton).setOnClickListener(view -> finish());

        loadReservations();
    }
    @Override
    protected void onRestart() {
        super.onRestart();
        loadReservations();
    }
    private void loadReservations() {
        String uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        ReservationHoldManager.updateAll(() ->
                db.collection("stations").get()
                        .addOnSuccessListener(stationSnapshot -> {
                            Map<String, String> names = new HashMap<>();
                            for (DocumentSnapshot station : stationSnapshot.getDocuments()) {
                                names.put(station.getId(), station.getString("name"));
                            }

                            db.collection("reservations")
                                    .whereEqualTo("driverId", uid)
                                    .get()
                                    .addOnSuccessListener(snapshot ->
                                            showReservations(snapshot.getDocuments(), names))
                                    .addOnFailureListener(this::showError);
                        })
                        .addOnFailureListener(this::showError));
    }

    private void showReservations(
            List<DocumentSnapshot> docs, Map<String, String> names) {
        List<DocumentSnapshot> sorted = new ArrayList<>(docs);
        Collections.sort(sorted, (a, b) ->
                (b.getString("date") + b.getString("startTime"))
                        .compareTo(a.getString("date") + a.getString("startTime")));
        shownReservations.clear();
        shownReservations.addAll(sorted);
        stationNames = names;
        SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm", Locale.US);
        List<String> lines = new ArrayList<>();

        for (DocumentSnapshot doc : sorted) {
            String date = doc.getString("date");
            String startTime = doc.getString("startTime");
            String status = doc.getString("status");
            String stationName = names.get(doc.getString("stationId"));

            String line = (stationName != null ? stationName : "Station")
                    + "\nCharger: " + doc.getString("chargerId")
                    + "\n" + date + " | " + startTime + " - " + doc.getString("endTime")
                    + "\nStatus: " + status;

            if ("Reserved".equals(status)) {
                long deadline = ReservationHoldManager.deadlineMillis(date, startTime);
                if (deadline >= 0) {
                    line += " | Check in by "
                            + timeFormat.format(new Date(deadline));
                }
            }

            lines.add(line);
        }

        if (lines.isEmpty()) {
            lines.add("No reservations yet");
        }

        reservationList.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_list_item_1, lines));
    }
    private void onReservationClicked(int position) {
        // "No reservations yet" line has no document behind it
        if (position < 0 || position >= shownReservations.size()) {
            return;
        }

        DocumentSnapshot reservation = shownReservations.get(position);
        if (!"Reserved".equals(reservation.getString("status"))) {
            Toast.makeText(this,
                    "This reservation can no longer be modified or cancelled",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        String[] options = {"Modify", "Cancel Reservation","Check in"};
        new AlertDialog.Builder(this)
                .setTitle("Reservation")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        openModify(reservation);
                    } else if (which == 1) {
                        confirmCancel(reservation);
                    } else if (which == 2) {
                        startActivity(new android.content.Intent(
                                MyReservationsActivity.this,
                                ChargingCheckInActivity.class));
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }
    private void showError(Exception exception) {
        Toast.makeText(this,
                "Could not load reservations: " + exception.getMessage(),
                Toast.LENGTH_LONG).show();
    }
    private void openModify(DocumentSnapshot reservation) {
        String date = reservation.getString("date");
        String startTime = reservation.getString("startTime");
        String now = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date());

        // Same text comparison style as ReservationActivity (yyyy-MM-dd HH:mm)
        if (date == null || startTime == null
                || (date + " " + startTime).compareTo(now) <= 0) {
            Toast.makeText(this,
                    "Reservations can only be modified before the start time",
                    Toast.LENGTH_LONG).show();
            return;
        }

        String stationId = reservation.getString("stationId");
        Intent intent = new Intent(this, ReservationActivity.class);
        intent.putExtra(ReservationActivity.EXTRA_RESERVATION_ID, reservation.getId());
        intent.putExtra(ReservationActivity.EXTRA_STATION_ID, stationId);
        intent.putExtra(ReservationActivity.EXTRA_STATION_NAME, stationNames.get(stationId));
        intent.putExtra(ReservationActivity.EXTRA_CHARGER_ID, reservation.getString("chargerId"));
        intent.putExtra(ReservationActivity.EXTRA_DATE, date);
        intent.putExtra(ReservationActivity.EXTRA_START_TIME, startTime);
        intent.putExtra(ReservationActivity.EXTRA_END_TIME, reservation.getString("endTime"));
        startActivity(intent);
    }
    private void confirmCancel(DocumentSnapshot reservation) {
        new AlertDialog.Builder(this)
                .setTitle("Cancel Reservation")
                .setMessage("Are you sure you want to cancel this reservation?")
                .setPositiveButton("Yes, cancel", (dialog, which) ->
                        cancelReservation(reservation.getId()))
                .setNegativeButton("No", null)
                .show();
    }

    // D7.1: re-read, then cancel (and release the charger if it was already held)
    private void cancelReservation(String reservationId) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        DocumentReference reservationRef =
                db.collection("reservations").document(reservationId);

        reservationRef.get()
                .addOnSuccessListener(reservationDoc -> {
                    if (!reservationDoc.exists()
                            || !"Reserved".equals(reservationDoc.getString("status"))) {
                        Toast.makeText(this,
                                "This reservation can no longer be cancelled",
                                Toast.LENGTH_LONG).show();
                        loadReservations();
                        return;
                    }

                    String stationId = reservationDoc.getString("stationId");
                    String chargerId = reservationDoc.getString("chargerId");
                    String date = reservationDoc.getString("date");
                    String startTime = reservationDoc.getString("startTime");

                    DocumentReference chargerRef = db.collection("stations")
                            .document(stationId)
                            .collection("chargers").document(chargerId);

                    chargerRef.get()
                            .addOnSuccessListener(chargerDoc -> {
                                String now = new SimpleDateFormat(
                                        "yyyy-MM-dd HH:mm", Locale.US).format(new Date());
                                boolean started = (date + " " + startTime).compareTo(now) <= 0;
                                boolean chargerHeld =
                                        "reserved".equals(chargerDoc.getString("status"));

                                WriteBatch batch = db.batch();
                                batch.update(reservationRef, "status", "Cancelled");
                                if (started && chargerHeld) {
                                    batch.update(chargerRef, "status", "available");
                                }

                                batch.commit()
                                        .addOnSuccessListener(unused -> {
                                            Toast.makeText(this,
                                                    "Reservation cancelled",
                                                    Toast.LENGTH_SHORT).show();
                                            loadReservations();
                                        })
                                        .addOnFailureListener(exception ->
                                                Toast.makeText(this,
                                                        "Cancel failed: " + exception.getMessage(),
                                                        Toast.LENGTH_LONG).show());
                            })
                            .addOnFailureListener(this::showError);
                })
                .addOnFailureListener(this::showError);
    }
}

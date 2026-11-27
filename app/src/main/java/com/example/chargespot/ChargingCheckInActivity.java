package com.example.chargespot;

import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

public class ChargingCheckInActivity extends AppCompatActivity {

    private Spinner reservationSpinner;
    private TextView message;
    private Button checkInButton;

    private final List<String> reservationIds = new ArrayList<>();
    private final List<String> reservationLabels = new ArrayList<>();
    private ArrayAdapter<String> adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_charging_check_in);

        reservationSpinner = findViewById(R.id.reservationSpinner);
        message = findViewById(R.id.checkInMessage);
        checkInButton = findViewById(R.id.checkInButton);

        adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, reservationLabels);
        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item);
        reservationSpinner.setAdapter(adapter);

        checkInButton.setOnClickListener(view -> checkInSelectedReservation());
        loadReservations();
    }

    private void loadReservations() {
        FirebaseUser driver = FirebaseAuth.getInstance().getCurrentUser();

        if (driver == null) {
            message.setText("Please sign in first.");
            return;
        }

        message.setText("Loading your reservations...");

        FirebaseFirestore.getInstance().collection("reservations")
                .whereEqualTo("driverId", driver.getUid())
                .get()
                .addOnSuccessListener(snapshot -> {
                    long now = System.currentTimeMillis();

                    for (QueryDocumentSnapshot doc : snapshot) {
                        if (!"Reserved".equals(doc.getString("status"))) {
                            continue;
                        }

                        String date = doc.getString("date");
                        String startTime = doc.getString("startTime");
                        long deadline = ReservationHoldManager
                                .deadlineMillis(date, startTime);

                        if (deadline <= now) {
                            continue;
                        }

                        String label = date + " at " + startTime
                                + " | Station: " + doc.getString("stationId")
                                + " | Charger: " + doc.getString("chargerId");

                        reservationIds.add(doc.getId());
                        reservationLabels.add(label);
                    }

                    adapter.notifyDataSetChanged();

                    if (reservationIds.isEmpty()) {
                        message.setText("No upcoming reservations for check-in.");
                    } else {
                        message.setText("Check-in opens at your reservation start time.");
                        checkInButton.setEnabled(true);
                    }
                })
                .addOnFailureListener(error ->
                        message.setText("Could not load reservations: "
                                + error.getMessage()));
    }

    private void checkInSelectedReservation() {
        int position = reservationSpinner.getSelectedItemPosition();
        if (position < 0 || position >= reservationIds.size()) {
            return;
        }

        String reservationId = reservationIds.get(position);
        checkInButton.setEnabled(false);
        reservationSpinner.setEnabled(false);
        message.setText("Checking in...");

        ChargingCheckIn.checkIn(reservationId)
                .addOnSuccessListener(unused -> {
                    message.setText("Check-in successful. Your charging session has started.");
                })
                .addOnFailureListener(error -> {
                    message.setText("Check-in failed: " + error.getMessage());
                    reservationSpinner.setEnabled(true);
                    checkInButton.setEnabled(true);
                });
    }
}
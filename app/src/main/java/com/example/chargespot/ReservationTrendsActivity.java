package com.example.chargespot;

import android.os.Bundle;
import android.content.Intent;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.DocumentSnapshot;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.Date;
import java.util.TreeMap;

public class ReservationTrendsActivity extends AppCompatActivity {

    private FirebaseFirestore db;

    private TextView tvTotalReservations;
    private TextView tvCancelledReservations;
    private TextView tvCancellationRate;
    private TextView tvTrends;

    private String currentMode = "daily";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            Intent intent = new Intent(this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
            return;
        }

        setContentView(R.layout.activity_reservation_trends);

        db = FirebaseFirestore.getInstance();

        tvTotalReservations = findViewById(R.id.tvTotalReservations);
        tvCancelledReservations = findViewById(R.id.tvCancelledReservations);
        tvCancellationRate = findViewById(R.id.tvCancellationRate);
        tvTrends = findViewById(R.id.tvTrends);

        findViewById(R.id.btnDaily).setOnClickListener(v -> {
            currentMode = "daily";
            loadTrends();
        });

        findViewById(R.id.btnWeekly).setOnClickListener(v -> {
            currentMode = "weekly";
            loadTrends();
        });

        findViewById(R.id.btnMonthly).setOnClickListener(v -> {
            currentMode = "monthly";
            loadTrends();
        });

        findViewById(R.id.btnRefresh).setOnClickListener(v ->
                loadTrends());

        findViewById(R.id.btnBack).setOnClickListener(v ->
                finish());

        loadTrends();
    }

    private void loadTrends() {

        final String mode = currentMode;

        db.collection("reservations").get()
                .addOnSuccessListener(result -> {

                    if (!mode.equals(currentMode)) return;

                    int total = 0;
                    int cancelled = 0;

                    TreeMap<String, int[]> trends = new TreeMap<>();

                    for (DocumentSnapshot doc : result) {

                        String date = doc.getString("date");
                        String status = doc.getString("status");

                        if (date == null) continue;

                        String key = periodKey(date, mode);

                        if (key == null) continue;

                        total++;

                        int[] counts = trends.get(key);

                        if (counts == null) {
                            counts = new int[2];
                            trends.put(key, counts);
                        }

                        counts[0]++;

                        if ("Cancelled".equalsIgnoreCase(status)) {
                            cancelled++;
                            counts[1]++;
                        }
                    }

                    double rate = total == 0 ? 0 :
                            (cancelled * 100.0 / total);

                    tvTotalReservations.setText(
                            "Total Reservations: " + total);

                    tvCancelledReservations.setText(
                            "Cancelled Reservations: " + cancelled);

                    tvCancellationRate.setText(
                            String.format(Locale.US,
                                    "Cancellation Rate: %.1f%%", rate));

                    StringBuilder text = new StringBuilder();

                    for (String key : trends.descendingKeySet()) {

                        int[] counts = trends.get(key);

                        double periodRate =
                                counts[1] * 100.0 / counts[0];

                        text.append(key)
                                .append("\nReservations: ")
                                .append(counts[0])
                                .append("\nCancelled: ")
                                .append(counts[1])
                                .append("\nCancellation Rate: ")
                                .append(String.format(Locale.US,
                                        "%.1f%%", periodRate))
                                .append("\n\n");
                    }

                    if (trends.isEmpty()) {
                        tvTrends.setText("No reservation data yet");
                    } else {
                        tvTrends.setText(text.toString().trim());
                    }

                })
                .addOnFailureListener(e -> {

                    if (!mode.equals(currentMode)) return;

                    tvTotalReservations.setText("Total Reservations: --");
                    tvCancelledReservations.setText("Cancelled Reservations: --");
                    tvCancellationRate.setText("Cancellation Rate: --");
                    tvTrends.setText("Could not load reservation trends");

                    Toast.makeText(this,
                            "Failed to load reservation trends",
                            Toast.LENGTH_LONG).show();
                });
    }

    private String periodKey(String date, String mode) {

        try {
            SimpleDateFormat format =
                    new SimpleDateFormat("yyyy-MM-dd", Locale.US);

            format.setLenient(false);

            Date parsedDate = format.parse(date);

            if (parsedDate == null) return null;

            if ("monthly".equals(mode)) {
                return new SimpleDateFormat(
                        "yyyy-MM", Locale.US).format(parsedDate);
            }

            if ("weekly".equals(mode)) {

                Calendar calendar = Calendar.getInstance(Locale.US);
                calendar.setTime(parsedDate);

                int offset = calendar.get(Calendar.DAY_OF_WEEK)
                        - Calendar.SUNDAY;

                calendar.add(Calendar.DAY_OF_MONTH, -offset);

                return "Week starting " +
                        format.format(calendar.getTime());
            }

            return format.format(parsedDate);

        } catch (Exception e) {
            return null;
        }
    }
}
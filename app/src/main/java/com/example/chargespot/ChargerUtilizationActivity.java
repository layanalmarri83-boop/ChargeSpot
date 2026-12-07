package com.example.chargespot;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ChargerUtilizationActivity extends AppCompatActivity {

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final Map<String, String> stationNames = new HashMap<>();
    private final List<String> chargerKeys = new ArrayList<>();
    private List<DocumentSnapshot> reservationDocs = new ArrayList<>();
    private ListView utilizationList;
    private TextView tvNote;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            Intent intent = new Intent(this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
            return;
        }

        setContentView(R.layout.activity_charger_utilization);

        utilizationList = findViewById(R.id.utilizationList);
        tvNote = findViewById(R.id.tvNote);

        findViewById(R.id.btnLast7).setOnClickListener(v -> showUtilization(7));
        findViewById(R.id.btnLast30).setOnClickListener(v -> showUtilization(30));
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        loadData();
    }

    private void loadData() {
        db.collection("stations").get()
                .addOnSuccessListener(stations -> {
                    List<DocumentSnapshot> stationDocs = stations.getDocuments();
                    int[] pending = {stationDocs.size()};
                    if (pending[0] == 0) {
                        loadReservations();
                        return;
                    }
                    for (DocumentSnapshot station : stationDocs) {
                        stationNames.put(station.getId(), station.getString("name"));
                        station.getReference().collection("chargers").get()
                                .addOnSuccessListener(chargers -> {
                                    for (DocumentSnapshot charger : chargers.getDocuments()) {
                                        chargerKeys.add(station.getId() + "/" + charger.getId());
                                    }
                                    if (--pending[0] == 0) loadReservations();
                                })
                                .addOnFailureListener(this::showError);
                    }
                })
                .addOnFailureListener(this::showError);
    }

    private void loadReservations() {
        db.collection("reservations").get()
                .addOnSuccessListener(reservations -> {
                    reservationDocs = reservations.getDocuments();
                    showUtilization(7);
                })
                .addOnFailureListener(this::showError);
    }

    private void showUtilization(int days) {
        SimpleDateFormat dayFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        Calendar calendar = Calendar.getInstance(Locale.US);
        String to = dayFormat.format(calendar.getTime());
        calendar.add(Calendar.DAY_OF_YEAR, -(days - 1));
        String from = dayFormat.format(calendar.getTime());

        Map<String, double[]> usage = new HashMap<>();
        for (String key : chargerKeys) {
            usage.put(key, new double[2]);
        }

        for (DocumentSnapshot reservation : reservationDocs) {
            String status = reservation.getString("status");
            String date = reservation.getString("date");
            String start = reservation.getString("startTime");
            String end = reservation.getString("endTime");
            if (date == null || start == null || end == null) continue;

            boolean counted = "Reserved".equals(status) || "Checked In".equals(status)
                    || "Completed".equals(status);
            if (!counted || date.compareTo(from) < 0 || date.compareTo(to) > 0) continue;

            int minutes = toMinutes(end) - toMinutes(start);
            if (minutes <= 0) continue;

            String key = reservation.getString("stationId") + "/" + reservation.getString("chargerId");
            double[] row = usage.get(key);
            if (row == null) continue;
            row[0] += minutes;
            row[1] += 1;
        }

        List<Map.Entry<String, double[]>> ranked = new ArrayList<>(usage.entrySet());
        Collections.sort(ranked, (a, b) -> Double.compare(b.getValue()[0], a.getValue()[0]));

        List<String> lines = new ArrayList<>();
        int rank = 1;
        for (Map.Entry<String, double[]> entry : ranked) {
            lines.add(rank + ". " + describe(entry, days));
            rank++;
        }
        if (lines.isEmpty()) {
            lines.add("No chargers found");
        }

        String summary = "Last " + days + " days. Utilization = reserved hours / ("
                + days + " days x 24 h).";
        if (!ranked.isEmpty()) {
            summary += "\n\nMost used: " + shortName(ranked.get(0))
                    + "\nLeast used: " + shortName(ranked.get(ranked.size() - 1));
        }
        tvNote.setText(summary);
        utilizationList.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_list_item_1, lines));
    }

    private String shortName(Map.Entry<String, double[]> entry) {
        String[] parts = entry.getKey().split("/");
        String stationName = stationNames.get(parts[0]);
        return (stationName != null ? stationName : "Station") + " - " + parts[1];
    }

    private String describe(Map.Entry<String, double[]> entry, int days) {
        double hours = entry.getValue()[0] / 60.0;
        double utilization = entry.getValue()[0] / (days * 24 * 60.0) * 100;
        return shortName(entry)
                + "\nBookings: " + (int) entry.getValue()[1]
                + " | Reserved: " + String.format(Locale.US, "%.1f", hours) + " h"
                + " | Utilization: " + String.format(Locale.US, "%.1f", utilization) + "%";
    }

    private int toMinutes(String time) {
        String[] parts = time.split(":");
        return Integer.parseInt(parts[0]) * 60 + Integer.parseInt(parts[1]);
    }

    private void showError(Exception e) {
        Toast.makeText(this, "Could not load utilization data. Please try again.",
                Toast.LENGTH_LONG).show();
    }
}

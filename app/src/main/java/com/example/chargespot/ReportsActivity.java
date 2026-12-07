package com.example.chargespot;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TreeMap;

public class ReportsActivity extends AppCompatActivity {

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private List<DocumentSnapshot> paymentDocs = new ArrayList<>();
    private List<DocumentSnapshot> sessionDocs = new ArrayList<>();
    private ListView reportList;
    private TextView tvSummary;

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

        setContentView(R.layout.activity_reports);

        reportList = findViewById(R.id.reportList);
        tvSummary = findViewById(R.id.tvSummary);

        findViewById(R.id.btnDaily).setOnClickListener(v -> showReport("daily"));
        findViewById(R.id.btnWeekly).setOnClickListener(v -> showReport("weekly"));
        findViewById(R.id.btnMonthly).setOnClickListener(v -> showReport("monthly"));
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        loadData();
    }

    // نحمّل المدفوعات والجلسات مرة وحدة، ونعيد التجميع عند تغيير الفترة
    private void loadData() {
        db.collection("payments").get()
                .addOnSuccessListener(payments -> {
                    paymentDocs = payments.getDocuments();
                    db.collection("sessions").get()
                            .addOnSuccessListener(sessions -> {
                                sessionDocs = sessions.getDocuments();
                                showReport("daily");
                            })
                            .addOnFailureListener(this::showError);
                })
                .addOnFailureListener(this::showError);
    }

    private void showReport(String mode) {
        // لكل فترة: [عدد الجلسات، الطاقة kWh، الإيرادات]
        TreeMap<String, double[]> rows = new TreeMap<>();
        double totalRevenue = 0;
        double totalEnergy = 0;
        int totalSessions = 0;

        for (DocumentSnapshot payment : paymentDocs) {
            Timestamp createdAt = payment.getTimestamp("createdAt");
            Double amount = payment.getDouble("amount");
            if (createdAt == null || amount == null) continue;

            getRow(rows, periodKey(createdAt.toDate(), mode))[2] += amount;
            totalRevenue += amount;
        }

        for (DocumentSnapshot session : sessionDocs) {
            Timestamp startedAt = session.getTimestamp("startedAt");
            Double energy = session.getDouble("energyKwh");
            // الجلسات المكتملة فقط تُحسب في الاستخدام
            if (!"Completed".equals(session.getString("status")) || startedAt == null) continue;

            double[] row = getRow(rows, periodKey(startedAt.toDate(), mode));
            row[0] += 1;
            if (energy != null) {
                row[1] += energy;
                totalEnergy += energy;
            }
            totalSessions++;
        }

        List<String> lines = new ArrayList<>();
        for (String key : rows.descendingKeySet()) {
            double[] row = rows.get(key);
            String label = mode.equals("weekly") ? "Week starting " + key : key;
            lines.add(label
                    + "\nSessions: " + (int) row[0]
                    + " | Energy: " + String.format(Locale.US, "%.1f", row[1]) + " kWh"
                    + "\nRevenue: " + String.format(Locale.US, "%.2f", row[2]) + " SAR");
        }
        if (lines.isEmpty()) {
            lines.add("No data yet");
        }

        tvSummary.setText("Total sessions: " + totalSessions
                + " | Energy: " + String.format(Locale.US, "%.1f", totalEnergy) + " kWh"
                + "\nTotal revenue: " + String.format(Locale.US, "%.2f", totalRevenue) + " SAR");
        reportList.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_list_item_1, lines));
    }

    private double[] getRow(TreeMap<String, double[]> rows, String key) {
        double[] row = rows.get(key);
        if (row == null) {
            row = new double[3];
            rows.put(key, row);
        }
        return row;
    }

    // daily = اليوم، weekly = بداية الأسبوع (الأحد)، monthly = الشهر
    private String periodKey(Date date, String mode) {
        if (mode.equals("monthly")) {
            return new SimpleDateFormat("yyyy-MM", Locale.US).format(date);
        }
        SimpleDateFormat dayFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        if (mode.equals("weekly")) {
            Calendar calendar = Calendar.getInstance(Locale.US);
            calendar.setTime(date);
            calendar.set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY);
            return dayFormat.format(calendar.getTime());
        }
        return dayFormat.format(date);
    }

    private void showError(Exception e) {
        Toast.makeText(this, "Could not load reports. Please try again.",
                Toast.LENGTH_LONG).show();
    }
}

package com.example.chargespot;

import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.DocumentSnapshot;

import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import android.os.Handler;
import android.os.Looper;
import android.content.Intent;
public class AdminDashboardActivity extends AppCompatActivity {

    private FirebaseFirestore db;
    private TextView tvActiveStations;
    private TextView tvTodaySessions;
    private TextView tvTodayRevenue;
private IoTSensorSimulator sensorSimulator;
    private final Handler simulatorHandler =
            new Handler(Looper.getMainLooper());

    private final Runnable simulationRunnable = new Runnable() {
        @Override
        public void run() {
            sensorSimulator.simulateStatusUpdate();
            simulatorHandler.postDelayed(this, 30000);
        }
    };
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_dashboard);

        db = FirebaseFirestore.getInstance();
        sensorSimulator = new IoTSensorSimulator();
        BackupManager backupManager = new BackupManager();

        backupManager.isAdmin()
                .addOnSuccessListener(isAdmin -> {
                    if (isAdmin) {
                        BackupScheduler.scheduleBackup(
                                getApplicationContext());
                    }
                })
                .addOnFailureListener(e ->
                        android.util.Log.e(
                                "BackupScheduler",
                                "Admin verification failed", e));
        tvActiveStations = findViewById(R.id.tvActiveStations);
        tvTodaySessions = findViewById(R.id.tvTodaySessions);
        tvTodayRevenue = findViewById(R.id.tvTodayRevenue);

        findViewById(R.id.btnRefresh).setOnClickListener(v ->
                loadStatistics());
        findViewById(R.id.btnBackupRecovery)
                .setOnClickListener(v -> {
                    Intent intent = new Intent(
                            AdminDashboardActivity.this,
                            BackupRecoveryActivity.class);

                    startActivity(intent);
                });

        findViewById(R.id.btnBack).setOnClickListener(v ->
                finish());

        loadStatistics();
    }

    private void loadStatistics() {

        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);

        Date startOfDay = calendar.getTime();

        calendar.add(Calendar.DAY_OF_MONTH, 1);
        Date endOfDay = calendar.getTime();

        db.collection("stations")
                .whereEqualTo("available", true)
                .get()
                .addOnSuccessListener(result ->
                        tvActiveStations.setText(
                                String.valueOf(result.size())))
                .addOnFailureListener(e ->
                        showError(tvActiveStations));

        db.collection("sessions")
                .whereGreaterThanOrEqualTo("startedAt", startOfDay)
                .whereLessThan("startedAt", endOfDay)
                .get()
                .addOnSuccessListener(result ->
                        tvTodaySessions.setText(
                                String.valueOf(result.size())))
                .addOnFailureListener(e ->
                        showError(tvTodaySessions));

        db.collection("payments")
                .whereGreaterThanOrEqualTo("createdAt", startOfDay)
                .whereLessThan("createdAt", endOfDay)
                .get()
                .addOnSuccessListener(result -> {

                    double revenue = 0;

                    for (DocumentSnapshot document : result) {

                        String status = document.getString("status");
                        Double amount = document.getDouble("amount");

                        if ("success".equals(status) && amount != null) {
                            revenue += amount;
                        }
                    }

                    tvTodayRevenue.setText(
                            String.format(Locale.US, "%.2f SAR", revenue));

                })
                .addOnFailureListener(e -> {
                    showError(tvTodayRevenue);
                    android.util.Log.e("AdminDashboard", "Revenue error", e);
                    Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void showError(TextView textView) {
        textView.setText("--");

        Toast.makeText(this,
                "Failed to load statistics",
                Toast.LENGTH_SHORT).show();
    }
    @Override
    protected void onResume() {
        super.onResume();
        simulatorHandler.removeCallbacks(simulationRunnable);
        simulatorHandler.post(simulationRunnable);
    }

    @Override
    protected void onPause() {
        super.onPause();
        simulatorHandler.removeCallbacks(simulationRunnable);
    }
}
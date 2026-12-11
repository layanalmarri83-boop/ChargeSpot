package com.example.chargespot;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.Source;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class BackupRecoveryActivity extends AppCompatActivity {

    private TextView tvLastBackup;
    private TextView tvBackupStatus;
    private TextView tvAutomaticBackup;

    private Button btnBackupNow;
    private Button btnRestoreData;

    private ProgressBar progressBackup;

    private BackupManager backupManager;
    private boolean adminAuthorized = false;
    private boolean backupAvailable = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_backup_recovery);

        backupManager = new BackupManager();

        tvLastBackup = findViewById(R.id.tvLastBackup);
        tvBackupStatus = findViewById(R.id.tvBackupStatus);
        tvAutomaticBackup = findViewById(R.id.tvAutomaticBackup);

        btnBackupNow = findViewById(R.id.btnBackupNow);
        btnRestoreData = findViewById(R.id.btnRestoreData);

        progressBackup = findViewById(R.id.progressBackup);

        Button btnBack = findViewById(R.id.btnBack);

        btnBack.setOnClickListener(v -> finish());

        btnBackupNow.setOnClickListener(v -> performBackup());

        btnRestoreData.setOnClickListener(v -> performRestore());

        checkAdminAccess();
    }

    private void checkAdminAccess() {

        setLoading(true);

        backupManager.isAdmin()
                .addOnSuccessListener(isAdmin -> {

                    adminAuthorized = isAdmin;

                    if (isAdmin) {

                        BackupScheduler.scheduleBackup(this);

                        tvAutomaticBackup.setText(
                                "Scheduled every 24 hours");

                        loadLastBackup();

                    } else {

                        tvBackupStatus.setText("Access denied");
                        tvAutomaticBackup.setText("Not configured");

                        setLoading(false);
                    }
                })
                .addOnFailureListener(e -> {

                    tvBackupStatus.setText("Access check failed");
                    setLoading(false);
                });
    }

    private void performBackup() {

        setLoading(true);

        tvBackupStatus.setText("Creating backup...");

        backupManager.createBackup()
                .addOnSuccessListener(unused -> {

                    Toast.makeText(this,
                            "Backup completed successfully",
                            Toast.LENGTH_SHORT).show();

                    loadLastBackup();
                })
                .addOnFailureListener(e -> {

                    tvBackupStatus.setText("Backup failed");

                    Toast.makeText(this,
                            "Backup failed: " + e.getMessage(),
                            Toast.LENGTH_LONG).show();

                    setLoading(false);
                });
    }

    private void performRestore() {

        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Restore Data")
                .setMessage(
                        "Restore the latest backup into the recovery test collection?")
                .setPositiveButton("Restore", (dialog, which) -> {

                    setLoading(true);

                    tvBackupStatus.setText("Restoring data...");

                    backupManager.restoreBackup()
                            .addOnSuccessListener(unused -> {

                                tvBackupStatus.setText(
                                        "Test recovery completed");
                                Toast.makeText(this,
                                        "Test recovery successful",
                                        Toast.LENGTH_SHORT).show();

                                setLoading(false);
                            })
                            .addOnFailureListener(e -> {

                                tvBackupStatus.setText(
                                        "Recovery failed");

                                Toast.makeText(this,
                                        "Recovery failed: " + e.getMessage(),
                                        Toast.LENGTH_LONG).show();

                                setLoading(false);
                            });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void loadLastBackup() {

        FirebaseFirestore.getInstance()
                .collection("systemBackups")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(1)
                .get(Source.SERVER)
                .addOnSuccessListener(snapshot -> {

                    backupAvailable = !snapshot.isEmpty();

                    if (!backupAvailable) {

                        tvLastBackup.setText("No backup available");
                        tvBackupStatus.setText("No backup found");

                    } else {

                        Date date = snapshot.getDocuments()
                                .get(0).getDate("createdAt");

                        if (date != null) {

                            SimpleDateFormat format =
                                    new SimpleDateFormat(
                                            "dd/MM/yyyy - hh:mm a",
                                            Locale.getDefault());

                            tvLastBackup.setText(format.format(date));

                        } else {

                            tvLastBackup.setText("Date unavailable");
                        }

                        tvBackupStatus.setText("Backup available");
                    }

                    setLoading(false);
                })
                .addOnFailureListener(e -> {

                    backupAvailable = false;

                    tvBackupStatus.setText("Unable to check backup");

                    setLoading(false);
                });
    }

    private void setLoading(boolean loading) {

        progressBackup.setVisibility(
                loading ? View.VISIBLE : View.GONE);

        btnBackupNow.setEnabled(
                !loading && adminAuthorized);

        btnRestoreData.setEnabled(
                !loading && adminAuthorized && backupAvailable);
    }
}
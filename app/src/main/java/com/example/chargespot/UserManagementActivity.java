package com.example.chargespot;

import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;

public class UserManagementActivity extends AppCompatActivity {

    private final FirebaseFirestore db =
            FirebaseFirestore.getInstance();

    private final List<String> driverNames = new ArrayList<>();
    private final List<DocumentSnapshot> drivers = new ArrayList<>();

    private ArrayAdapter<String> adapter;
    private TextView tvEmptyDrivers;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_user_management);

        ListView lvDrivers = findViewById(R.id.lvDrivers);
        tvEmptyDrivers = findViewById(R.id.tvEmptyDrivers);

        adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_list_item_1,
                driverNames
        );

        lvDrivers.setAdapter(adapter);
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());

        lvDrivers.setOnItemClickListener(
                (parent, view, position, id) ->
                        showDriverDetails(position)
        );

        checkAdminAndLoadDrivers();
    }

    private void checkAdminAndLoadDrivers() {

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            Toast.makeText(this,
                    "Please log in first.",
                    Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        String uid = FirebaseAuth.getInstance()
                .getCurrentUser().getUid();

        db.collection("admins")
                .document(uid)
                .get()
                .addOnSuccessListener(document -> {

                    if (document.exists()) {
                        loadDrivers();
                    } else {
                        Toast.makeText(this,
                                "Access denied. Admin only.",
                                Toast.LENGTH_LONG).show();
                        finish();
                    }
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this,
                            "Failed to verify admin access.",
                            Toast.LENGTH_LONG).show();
                    finish();
                });
    }

    private void loadDrivers() {

        db.collection("drivers")
                .get()
                .addOnSuccessListener(snapshot -> {

                    driverNames.clear();
                    drivers.clear();

                    for (DocumentSnapshot document : snapshot.getDocuments()) {

                        drivers.add(document);

                        String name = document.getString("fullName");

                        driverNames.add(
                                name != null ? name : document.getId()
                        );
                    }

                    adapter.notifyDataSetChanged();

                    tvEmptyDrivers.setVisibility(
                            drivers.isEmpty()
                                    ? View.VISIBLE
                                    : View.GONE
                    );
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this,
                            "Failed to load driver accounts.",
                            Toast.LENGTH_LONG).show();
                });
    }

    private void showDriverDetails(int position) {

        DocumentSnapshot driver = drivers.get(position);

        String name = driver.getString("fullName");
        String email = driver.getString("email");
        String phone = driver.getString("phone");

        Boolean suspendedValue = driver.getBoolean("isSuspended");
        boolean isSuspended = suspendedValue != null && suspendedValue;

        String details =
                "Full Name: " + (name != null ? name : "N/A") +
                        "\n\nEmail: " + (email != null ? email : "N/A") +
                        "\n\nPhone: " + (phone != null ? phone : "N/A") +
                        "\n\nStatus: " + (isSuspended ? "Suspended" : "Active");

        new AlertDialog.Builder(this)
                .setTitle("Driver Account Details")
                .setMessage(details)
                .setPositiveButton(
                        isSuspended ? "Activate Account" : "Suspend Account",
                        (dialog, which) -> {

                            boolean newStatus = !isSuspended;

                            new AlertDialog.Builder(this)
                                    .setTitle("Confirm Action")
                                    .setMessage(newStatus
                                            ? "Are you sure you want to suspend this driver?"
                                            : "Are you sure you want to activate this driver?")
                                    .setNegativeButton("Cancel", null)
                                    .setPositiveButton("Confirm", (d, w) ->
                                            updateDriverSuspension(
                                                    driver.getId(),
                                                    newStatus
                                            ))
                                    .show();
                        })
                .setNegativeButton("Close", null)
                .show();
    }
    private void updateDriverSuspension(String driverId, boolean isSuspended) {

        db.collection("drivers")
                .document(driverId)
                .update("isSuspended", isSuspended)

                .addOnSuccessListener(unused -> {

                    Toast.makeText(this,
                            isSuspended
                                    ? "Driver suspended successfully"
                                    : "Driver activated successfully",
                            Toast.LENGTH_SHORT).show();

                    loadDrivers();
                })

                .addOnFailureListener(e -> {

                    Toast.makeText(this,
                            "Failed: " + e.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }
}

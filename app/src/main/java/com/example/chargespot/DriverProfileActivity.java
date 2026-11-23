package com.example.chargespot;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.activity.EdgeToEdge;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Map;

public class DriverProfileActivity extends AppCompatActivity {

    private EditText etProfileName, etProfilePhone;
    private TextView tvProfileEmail, tvProfileVehicle;
    private Button btnSaveProfile;

    private FirebaseFirestore db;
    private String uid;

    // Values loaded from Firestore, used later to detect "No changes to save"
    private String originalName = "";
    private String originalPhone = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Flow step 2: the driver must be signed in
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            Intent intent = new Intent(DriverProfileActivity.this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
            return;
        }
        uid = user.getUid();

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_driver_profile);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        etProfileName = findViewById(R.id.etProfileName);
        etProfilePhone = findViewById(R.id.etProfilePhone);
        tvProfileEmail = findViewById(R.id.tvProfileEmail);
        tvProfileVehicle = findViewById(R.id.tvProfileVehicle);
        btnSaveProfile = findViewById(R.id.btnSaveProfile);

        db = FirebaseFirestore.getInstance();

        // Not editable until the profile is loaded successfully
        btnSaveProfile.setOnClickListener(v -> saveProfile());
        setEditingEnabled(false);
        loadProfile();
    }

    // Flow step 3: retrieve and display the driver's document
    private void loadProfile() {
        db.collection("drivers")
                .document(uid)
                .get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        Toast.makeText(this,
                                "Profile not found",
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    showProfile(doc);
                    setEditingEnabled(true);
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this,
                                "Failed to load profile: " + e.getMessage(),
                                Toast.LENGTH_LONG).show());
    }

    private void showProfile(DocumentSnapshot doc) {
        String name = doc.getString("fullName");
        String phone = doc.getString("phone");
        String email = doc.getString("email");

        originalName = name != null ? name : "";
        originalPhone = phone != null ? phone : "";

        etProfileName.setText(originalName);
        etProfilePhone.setText(originalPhone);
        tvProfileEmail.setText(email != null ? email : "-");

        // vehicle is a map written by AddVehicleActivity (D3.1)
        Object vehicleObj = doc.get("vehicle");
        if (vehicleObj instanceof Map) {
            Map<?, ?> vehicle = (Map<?, ?>) vehicleObj;
            String vehicleText =
                    "Plate: " + valueOrDash(vehicle.get("licensePlate")) + "\n"
                            + "Connector: " + valueOrDash(vehicle.get("connectorType")) + "\n"
                            + "Battery: " + valueOrDash(vehicle.get("batteryCapacity")) + " kWh";
            tvProfileVehicle.setText(vehicleText);
        } else {
            tvProfileVehicle.setText("No vehicle added");
        }
    }

    private String valueOrDash(Object value) {
        return value != null ? String.valueOf(value) : "-";
    }

    private void setEditingEnabled(boolean enabled) {
        etProfileName.setEnabled(enabled);
        etProfilePhone.setEnabled(enabled);
        btnSaveProfile.setEnabled(enabled);
    }
    // Flow steps 5 and 6: validate, then update only fullName and phone
    private void saveProfile() {
        String nameText = etProfileName.getText().toString().trim();
        String phoneText = etProfilePhone.getText().toString().trim();

        if (nameText.isEmpty() || phoneText.isEmpty()) {
            Toast.makeText(this,
                    "Please fill in all fields",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        if (nameText.length() < 2 || nameText.length() > 50) {
            etProfileName.setError("Name must be between 2 and 50 characters");
            return;
        }

        if (!phoneText.matches("05\\d{8}")) {
            etProfilePhone.setError("Phone must be 10 digits starting with 05");
            return;
        }

        if (nameText.equals(originalName) && phoneText.equals(originalPhone)) {
            Toast.makeText(this,
                    "No changes to save",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        btnSaveProfile.setEnabled(false);

        db.collection("drivers")
                .document(uid)
                .update("fullName", nameText, "phone", phoneText)
                .addOnSuccessListener(aVoid -> {
                    originalName = nameText;
                    originalPhone = phoneText;
                    etProfileName.setText(nameText);
                    etProfilePhone.setText(phoneText);
                    btnSaveProfile.setEnabled(true);
                    Toast.makeText(this,
                            "Profile updated successfully",
                            Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> {
                    // Keep the entered values so the driver can retry
                    btnSaveProfile.setEnabled(true);
                    Toast.makeText(this,
                            "Failed to update profile: " + e.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }
}
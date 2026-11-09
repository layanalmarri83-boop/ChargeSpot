package com.example.chargespot;
import android.os.Bundle; import android.widget.ArrayAdapter; import android.widget.Button; import android.widget.EditText; import android.widget.Spinner; import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity; import androidx.core.graphics.Insets; import androidx.core.view.ViewCompat; import androidx.core.view.WindowInsetsCompat;
import com.google.firebase.auth.FirebaseAuth; import com.google.firebase.auth.FirebaseUser; import com.google.firebase.firestore.FirebaseFirestore;
import java.util.HashMap; import java.util.Locale; import java.util.Map;
import android.content.Intent;
public class AddVehicleActivity extends AppCompatActivity {
    private EditText licensePlateInput;
    private EditText batteryCapacityInput;
    private Spinner connectorTypeSpinner;
    private Button saveVehicleButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            Intent intent = new Intent(AddVehicleActivity.this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
            return;
        }
        setContentView(R.layout.activity_add_vehicle);

        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.main), (view, insets) -> {
                    Insets bars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                                    | WindowInsetsCompat.Type.ime());
                    view.setPadding(
                            bars.left, bars.top, bars.right, bars.bottom);
                    return insets;
                });

        licensePlateInput = findViewById(R.id.licensePlateInput);
        batteryCapacityInput = findViewById(R.id.batteryCapacityInput);
        connectorTypeSpinner = findViewById(R.id.connectorTypeSpinner);
        saveVehicleButton = findViewById(R.id.saveVehicleButton);

        String[] connectors = {
                "Select connector type",
                "Type 1",
                "Type 2",
                "CCS1",
                "CCS2",
                "CHAdeMO",
                "NACS"
        };

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                connectors);

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item);

        connectorTypeSpinner.setAdapter(adapter);
        saveVehicleButton.setOnClickListener(view -> saveVehicle());
    }

    private void saveVehicle() {
        String plate = licensePlateInput.getText()
                .toString().trim().toUpperCase(Locale.ROOT);

        String capacityText = batteryCapacityInput.getText()
                .toString().trim();

        licensePlateInput.setError(null);
        batteryCapacityInput.setError(null);

        if (plate.isEmpty()) {
            licensePlateInput.setError("Enter license plate");
            licensePlateInput.requestFocus();
            return;
        }

        if (!plate.matches("[\\p{L}\\p{N} -]{2,20}")
                || !plate.matches(".*[\\p{L}\\p{N}].*")) {
            licensePlateInput.setError("Enter a valid license plate");
            licensePlateInput.requestFocus();
            return;
        }

        if (connectorTypeSpinner.getSelectedItemPosition() == 0) {
            Toast.makeText(this,
                    "Select connector type",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        double capacity;

        try {
            capacity = Double.parseDouble(capacityText);
        } catch (NumberFormatException exception) {
            batteryCapacityInput.setError("Enter a valid battery capacity");
            batteryCapacityInput.requestFocus();
            return;
        }

        if (Double.isNaN(capacity)
                || Double.isInfinite(capacity)
                || capacity <= 0) {
            batteryCapacityInput.setError("Capacity must be greater than 0");
            batteryCapacityInput.requestFocus();
            return;
        }

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {
            Toast.makeText(this,
                    "Please sign in first",
                    Toast.LENGTH_LONG).show();
            return;
        }

        Map<String, Object> vehicle = new HashMap<>();
        vehicle.put("licensePlate", plate);
        vehicle.put("connectorType",
                connectorTypeSpinner.getSelectedItem().toString());
        vehicle.put("batteryCapacity", capacity);

        saveVehicleButton.setEnabled(false);
        saveVehicleButton.setText("Saving...");

        FirebaseFirestore.getInstance()
                .collection("drivers")
                .document(user.getUid())
                .update("vehicle", vehicle)
                .addOnSuccessListener(unused -> {
                    Toast.makeText(this,
                            "Vehicle saved successfully",
                            Toast.LENGTH_LONG).show();
                    finish();
                })
                .addOnFailureListener(exception -> {
                    saveVehicleButton.setEnabled(true);
                    saveVehicleButton.setText("Save Vehicle");

                    Toast.makeText(this,
                            "Saving failed: " + exception.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }}
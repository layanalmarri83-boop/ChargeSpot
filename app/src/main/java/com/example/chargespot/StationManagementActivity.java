package com.example.chargespot;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;
import android.widget.EditText;
import androidx.appcompat.app.AlertDialog;
import java.util.HashMap;
import java.util.Map;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.WriteBatch;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;


public class StationManagementActivity extends AppCompatActivity {

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final List<String> stationNames = new ArrayList<>();
    private final List<String> stationIds = new ArrayList<>();
    private final List<Double> stationLats = new ArrayList<>();
    private final List<Double> stationLngs = new ArrayList<>();
    private ArrayAdapter<String> adapter;
    private TextView tvEmpty;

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

        setContentView(R.layout.activity_station_management);

        ListView lvStations = findViewById(R.id.lvStations);
        tvEmpty = findViewById(R.id.tvEmpty);

        adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_list_item_1, stationNames);
        lvStations.setAdapter(adapter);

        loadStations();
        findViewById(R.id.btnAddStation).setOnClickListener(v -> showStationDialog(-1));
        findViewById(R.id.btnLogout).setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            Intent intent = new Intent(this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });
        lvStations.setOnItemClickListener((parent, view, position, id) -> showActionsDialog(position));
    }

    private void loadStations() {
        db.collection("stations")
                .get()
                .addOnSuccessListener(snapshot -> {
                    stationNames.clear();
                    stationIds.clear();
                    stationLats.clear();
                    stationLngs.clear();
                    for (QueryDocumentSnapshot doc : snapshot) {
                        String name = doc.getString("name");
                        stationIds.add(doc.getId());
                        stationLats.add(doc.getDouble("latitude"));
                        stationLngs.add(doc.getDouble("longitude"));
                        stationNames.add(name != null ? name : doc.getId());
                    }
                    adapter.notifyDataSetChanged();
                    tvEmpty.setVisibility(stationNames.isEmpty() ? View.VISIBLE : View.GONE);
                })
                .addOnFailureListener(e -> Toast.makeText(this,
                        "Failed to load stations. Please try again.",
                        Toast.LENGTH_LONG).show());
    }
    private void showActionsDialog(int position) {
        new AlertDialog.Builder(this)
                .setTitle(stationNames.get(position))
                .setItems(new String[]{"Edit", "Delete"}, (d, which) -> {
                    if (which == 0) {
                        showStationDialog(position);
                    } else {
                        confirmDelete(position);
                    }
                })
                .show();
    }

    // position = -1 يعني إضافة محطة جديدة، وغير ذلك تعديل المحطة في هذا الموضع
    private void showStationDialog(int position) {
        boolean isEdit = position >= 0;
        String stationId = isEdit ? stationIds.get(position) : null;

        View view = getLayoutInflater().inflate(R.layout.dialog_station_form, null);
        EditText etName = view.findViewById(R.id.etStationName);
        EditText etLat = view.findViewById(R.id.etLatitude);
        EditText etLng = view.findViewById(R.id.etLongitude);

        if (isEdit) {
            etName.setText(stationNames.get(position));
            Double lat = stationLats.get(position);
            Double lng = stationLngs.get(position);
            if (lat != null) etLat.setText(String.valueOf(lat));
            if (lng != null) etLng.setText(String.valueOf(lng));
        }

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(isEdit ? "Edit Station" : "Add Station")
                .setView(view)
                .setPositiveButton("Save", null)
                .setNegativeButton("Cancel", null)
                .create();
        dialog.show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = etName.getText().toString().trim();
            String latText = etLat.getText().toString().trim();
            String lngText = etLng.getText().toString().trim();

            String error = validateStationData(name, latText, lngText, stationId);
            if (error != null) {
                Toast.makeText(this, error, Toast.LENGTH_LONG).show();
                return;
            }

            v.setEnabled(false);
            double lat = Double.parseDouble(latText);
            double lng = Double.parseDouble(lngText);

            com.google.android.gms.tasks.Task<?> task;
            if (isEdit) {
                task = db.collection("stations").document(stationId)
                        .update("name", name, "latitude", lat, "longitude", lng);
            } else {
                Map<String, Object> station = new HashMap<>();
                station.put("name", name);
                station.put("latitude", lat);
                station.put("longitude", lng);
                station.put("pricePerKwh", 0.0);
                station.put("available", true);
                station.put("connectorType", "Type 2");
                task = db.collection("stations").add(station);
            }

            task.addOnSuccessListener(r -> {
                        Toast.makeText(this,
                                isEdit ? "Station updated successfully."
                                        : "Station added successfully.",
                                Toast.LENGTH_SHORT).show();
                        dialog.dismiss();
                        loadStations();
                    })
                    .addOnFailureListener(e -> {
                        v.setEnabled(true);
                        Toast.makeText(this,
                                isEdit ? "Failed to update the station. Please try again."
                                        : "Failed to save the station. Please try again.",
                                Toast.LENGTH_LONG).show();
                    });
        });
    }

    // currentId = null عند الإضافة؛ عند التعديل نستثني المحطة نفسها من فحص التكرار
    private String validateStationData(String name, String latText, String lngText,
                                       String currentId) {
        if (name.isEmpty() || latText.isEmpty() || lngText.isEmpty()) {
            return "Please fill all fields.";
        }
        double lat, lng;
        try {
            lat = Double.parseDouble(latText);
            lng = Double.parseDouble(lngText);
        } catch (NumberFormatException e) {
            return "Latitude and longitude must be numbers.";
        }
        if (lat < -90 || lat > 90 || lng < -180 || lng > 180) {
            return "Coordinates are out of range.";
        }
        for (int i = 0; i < stationNames.size(); i++) {
            if (stationNames.get(i).equalsIgnoreCase(name)
                    && !stationIds.get(i).equals(currentId)) {
                return "A station with this name already exists.";
            }
        }
        return null;
    }
    private void confirmDelete(int position) {
        new AlertDialog.Builder(this)
                .setTitle("Delete Station")
                .setMessage("Are you sure you want to delete \""
                        + stationNames.get(position) + "\"? Its chargers will be deleted too.")
                .setPositiveButton("Delete", (d, w) -> checkReservationsThenDelete(position))
                .setNegativeButton("Cancel", null)
                .show();
    }

    // hasUpcomingReservations: حجز غير ملغي ولا منتهي، وتاريخه اليوم أو بعده
    private void checkReservationsThenDelete(int position) {
        String stationId = stationIds.get(position);
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());

        db.collection("reservations")
                .whereEqualTo("stationId", stationId)
                .get()
                .addOnSuccessListener(snapshot -> {

                    boolean hasUpcoming = false;
                    for (QueryDocumentSnapshot r : snapshot) {
                        String date = r.getString("date");
                        String status = r.getString("status");

                        boolean active = status != null
                                && !status.equals("Cancelled")
                                && !status.equals("Expired");
                        if (active && date != null && date.compareTo(today) >= 0) {
                            hasUpcoming = true;
                            break;
                        }
                    }
                    if (hasUpcoming) {
                        Toast.makeText(this,
                                "This station has upcoming reservations and cannot be deleted.",
                                Toast.LENGTH_LONG).show();
                    } else {
                        deleteStation(stationId);
                    }
                })
                .addOnFailureListener(e -> Toast.makeText(this,
                        "Could not check reservations. The station was not deleted.",
                        Toast.LENGTH_LONG).show());
    }

    private void deleteStation(String stationId) {
        DocumentReference stationRef = db.collection("stations").document(stationId);

        stationRef.collection("chargers")
                .get()
                .addOnSuccessListener(chargers -> {
                    WriteBatch batch = db.batch();
                    for (DocumentSnapshot c : chargers) {
                        batch.delete(c.getReference());
                    }
                    batch.delete(stationRef);
                    batch.commit()
                            .addOnSuccessListener(unused -> {
                                Toast.makeText(this, "Station deleted successfully.",
                                        Toast.LENGTH_SHORT).show();
                                loadStations();
                            })
                            .addOnFailureListener(e -> Toast.makeText(this,
                                    "Failed to delete the station. Please try again.",
                                    Toast.LENGTH_LONG).show());
                })
                .addOnFailureListener(e -> Toast.makeText(this,
                        "Failed to delete the station. Please try again.",
                        Toast.LENGTH_LONG).show());
    }

}
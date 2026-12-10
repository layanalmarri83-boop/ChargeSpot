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

        // A23.1 - Reservation Trends
        findViewById(R.id.btnReservationTrends).setOnClickListener(v -> {
            Intent intent = new Intent(this, ReservationTrendsActivity.class);
            startActivity(intent);
        });

        ListView lvStations = findViewById(R.id.lvStations);
        tvEmpty = findViewById(R.id.tvEmpty);

        adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_list_item_1, stationNames);
        lvStations.setAdapter(adapter);

        loadStations();
        findViewById(R.id.btnAddStation).setOnClickListener(v -> showStationDialog(-1));
        findViewById(R.id.btnReports).setOnClickListener(v ->
                startActivity(new Intent(this, ReportsActivity.class)));
        findViewById(R.id.btnUtilization).setOnClickListener(v ->
                startActivity(new Intent(this, ChargerUtilizationActivity.class)));
        findViewById(R.id.btnManageUsers).setOnClickListener(v -> {
            Intent intent = new Intent(
                    StationManagementActivity.this,
                    UserManagementActivity.class
            );
            startActivity(intent);
        });
        findViewById(R.id.btnAdminDashboard).setOnClickListener(v -> {
            Intent intent = new Intent(
                    StationManagementActivity.this,
                    AdminDashboardActivity.class
            );
            startActivity(intent);
        });
        findViewById(R.id.btnFlaggedChargers).setOnClickListener(v -> {
            showFlaggedChargers();
        });findViewById(R.id.btnHistoricalRecords).setOnClickListener(v -> {
            showHistoricalRecords();
        });

        findViewById(R.id.btnLogout).setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            Intent intent = new Intent(this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });
        lvStations.setOnItemClickListener((parent, view, position, id) -> showActionsDialog(position));
    }
    private void showHistoricalRecords() {
        android.widget.LinearLayout layout =
                new android.widget.LinearLayout(this);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        layout.setPadding(40, 20, 40, 20);

        android.widget.Button fromButton =
                new android.widget.Button(this);
        fromButton.setText("From Date");

        android.widget.Button toButton =
                new android.widget.Button(this);
        toButton.setText("To Date");

        layout.addView(fromButton);
        layout.addView(toButton);

        final java.util.Calendar[] from = {null};
        final java.util.Calendar[] to = {null};

        fromButton.setOnClickListener(v -> {
            java.util.Calendar now = java.util.Calendar.getInstance();

            new android.app.DatePickerDialog(this,
                    (view, year, month, day) -> {
                        from[0] = java.util.Calendar.getInstance();
                        from[0].clear();
                        from[0].set(year, month, day);
                        fromButton.setText("From: " + day + "/" +
                                (month + 1) + "/" + year);
                    },
                    now.get(java.util.Calendar.YEAR),
                    now.get(java.util.Calendar.MONTH),
                    now.get(java.util.Calendar.DAY_OF_MONTH)).show();
        });

        toButton.setOnClickListener(v -> {
            java.util.Calendar now = java.util.Calendar.getInstance();

            new android.app.DatePickerDialog(this,
                    (view, year, month, day) -> {
                        to[0] = java.util.Calendar.getInstance();
                        to[0].clear();
                        to[0].set(year, month, day);
                        to[0].add(java.util.Calendar.DAY_OF_MONTH, 1);
                        toButton.setText("To: " + day + "/" +
                                (month + 1) + "/" + year);
                    },
                    now.get(java.util.Calendar.YEAR),
                    now.get(java.util.Calendar.MONTH),
                    now.get(java.util.Calendar.DAY_OF_MONTH)).show();
        });

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Filter Historical Records")
                .setView(layout)
                .setPositiveButton("Filter", null)
                .setNeutralButton("Show All", (d, w) ->
                        loadHistoricalRecords(null, null))
                .setNegativeButton("Cancel", null)
                .create();

        dialog.show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    if (from[0] == null || to[0] == null) {
                        Toast.makeText(this, "Please select both dates",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }

                    if (!from[0].before(to[0])) {
                        Toast.makeText(this, "Invalid date range",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }

                    dialog.dismiss();
                    loadHistoricalRecords(from[0].getTime(),
                            to[0].getTime());
                });
    }
    private void loadHistoricalRecords(java.util.Date fromDate, java.util.Date toDate) {

        com.google.firebase.firestore.Query query =
                db.collection("historicalRecords")
                        .orderBy("timestamp",
                                com.google.firebase.firestore.Query.Direction.DESCENDING);

        if (fromDate != null) {
            query = query.whereGreaterThanOrEqualTo("timestamp", fromDate);
        }

        if (toDate != null) {
            query = query.whereLessThan("timestamp", toDate);
        }

        query.get()
                .addOnSuccessListener(snapshot -> {

                    if (snapshot.isEmpty()) {
                        Toast.makeText(this,
                                "No historical records found",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }

                    List<String> records = new java.util.ArrayList<>();

                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        String type = doc.getString("type");
                        String station = doc.getString("stationName");

                        if (station == null) {
                            station = doc.getString("stationId");
                        }

                        String details;

                        if ("charger".equals(type)) {
                            details = "Charger: " + doc.getString("chargerId")
                                    + "\nOld status: " + doc.getString("oldStatus")
                                    + "\nNew status: " + doc.getString("newStatus");
                        } else {
                            details = "Action: " + doc.getString("action")
                                    + "\nOld data: " + doc.get("oldData")
                                    + "\nNew data: " + doc.get("newData");
                        }

                        records.add("Station: " + station
                                + "\n" + details
                                + "\nDate: " + doc.getDate("timestamp"));
                    }

                    new AlertDialog.Builder(this)
                            .setTitle("Historical Records")
                            .setItems(records.toArray(new String[0]), null)
                            .setNegativeButton("Close", null)
                            .show();

                })
                .addOnFailureListener(e ->
                        Toast.makeText(this,
                                "Failed to load historical records",
                                Toast.LENGTH_LONG).show());
    } private void showFlaggedChargers() {

        db.collection("stations").get()
                .addOnSuccessListener(stations -> {

                    List<String> names = new java.util.ArrayList<>();
                    List<DocumentReference> refs = new java.util.ArrayList<>();

                    List<com.google.android.gms.tasks.Task<com.google.firebase.firestore.QuerySnapshot>>
                            tasks = new java.util.ArrayList<>();

                    for (DocumentSnapshot station : stations.getDocuments()) {
                        tasks.add(station.getReference()
                                .collection("chargers")
                                .whereEqualTo("status", "out_of_service")
                                .get());
                    }

                    com.google.android.gms.tasks.Tasks.whenAllSuccess(tasks)
                            .addOnSuccessListener(results -> {

                                for (int i = 0; i < results.size(); i++) {
                                    com.google.firebase.firestore.QuerySnapshot result =
                                            (com.google.firebase.firestore.QuerySnapshot) results.get(i);

                                    DocumentSnapshot station =
                                            stations.getDocuments().get(i);

                                    String stationName = station.getString("name");

                                    for (DocumentSnapshot charger : result.getDocuments()) {
                                        names.add((stationName != null
                                                ? stationName : station.getId())
                                                + " - " + charger.getId());

                                        refs.add(charger.getReference());
                                    }
                                }

                                if (names.isEmpty()) {
                                    Toast.makeText(this,
                                            "No flagged chargers found",
                                            Toast.LENGTH_SHORT).show();
                                    return;
                                }

                                new AlertDialog.Builder(this)
                                        .setTitle("Flagged Chargers")
                                        .setItems(names.toArray(new String[0]),
                                                (dialog, which) ->
                                                        showChargerStatusDialog(refs.get(which)))
                                        .setNegativeButton("Close", null)
                                        .show();
                            })
                            .addOnFailureListener(e ->
                                    Toast.makeText(this,
                                            "Failed to load chargers",
                                            Toast.LENGTH_LONG).show());
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this,
                                "Failed to load stations",
                                Toast.LENGTH_LONG).show());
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
        String stationId = stationIds.get(position);
        String stationName = stationNames.get(position);

        new AlertDialog.Builder(this)
                .setTitle(stationName)
                .setItems(new String[]{"Edit", "Delete", "Update   Status","Register Charger Port"}, (dialog, which) -> {
                    if (which == 0) {
                        showStationDialog(position);
                    } else if (which == 1) {
                        confirmDelete(position);
                    } else if (which == 2) {
                        showChargerPicker(stationId);
                    } else if (which == 3) {
                        showRegisterChargerDialog(stationId);
                    }
                })
                .show();
    }

    private void showChargerPicker(String stationId) {
        db.collection("stations").document(stationId).collection("chargers")
                .get()
                .addOnSuccessListener(snapshot -> {
                    List<DocumentSnapshot> chargers = snapshot.getDocuments();
                    if (chargers.isEmpty()) {
                        Toast.makeText(this, "No chargers found for this station.",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }

                    String[] chargerNames = new String[chargers.size()];
                    for (int i = 0; i < chargers.size(); i++) {
                        chargerNames[i] = chargers.get(i).getId();
                    }

                    new AlertDialog.Builder(this)
                            .setTitle("Select Charger")
                            .setItems(chargerNames, (dialog, which) ->
                                    showChargerStatusDialog(chargers.get(which).getReference()))
                            .setNegativeButton("Cancel", null)
                            .show();
                })
                .addOnFailureListener(e -> {
                    android.util.Log.e("ChargerStatus", "Failed to load chargers", e);
                    Toast.makeText(this, "Could not load chargers. Please try again.",
                            Toast.LENGTH_LONG).show();
                });
    }

    private void showChargerStatusDialog(DocumentReference chargerRef) {
        String[] labels = {"Available", "Occupied", "Out of Service"};
        String[] values = {"available", "occupied", "out_of_service"};

        new AlertDialog.Builder(this)
                .setTitle("Update Status: " + chargerRef.getId())
                .setItems(labels, (dialog, which) -> {
                    String newStatus = values[which];

                    db.runTransaction(transaction -> {
                        DocumentSnapshot charger = transaction.get(chargerRef);
                        if (!charger.exists()) {
                            return "This charger no longer exists.";
                        }
                        String currentStatus = charger.getString("status");

                        if ("reserved".equalsIgnoreCase(currentStatus)
                                || "Reserved".equalsIgnoreCase(currentStatus)
                                || charger.contains("checkInReservationId")) {
                            return "This charger is reserved or has an active charging session.";
                        }
                        java.util.Map<String, Object> history = new java.util.HashMap<>();

                        history.put("type", "charger");
                        history.put("stationId", chargerRef.getParent().getParent().getId());
                        history.put("chargerId", chargerRef.getId());
                        history.put("oldStatus", charger.getString("status"));
                        history.put("newStatus", newStatus);
                        history.put("timestamp", com.google.firebase.firestore.FieldValue.serverTimestamp());

                        transaction.set(db.collection("historicalRecords").document(), history);
                        Map<String, Object> updates = new HashMap<>();

                        updates.put("status", newStatus);
                        updates.put("iotSimulated", false);

                        transaction.update(chargerRef, updates);
                        return "Charger status updated to " + labels[which] + ".";
                    }).addOnSuccessListener(message ->
                            Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                    ).addOnFailureListener(e -> {
                        android.util.Log.e("ChargerStatus", "Failed to update charger status", e);
                        Toast.makeText(this, "Could not update the charger status.",
                                Toast.LENGTH_LONG).show();
                    });
                })
                .setNegativeButton("Cancel", null)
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

            DocumentReference stationRef = isEdit
                    ? db.collection("stations").document(stationId)
                    : db.collection("stations").document();

            com.google.android.gms.tasks.Task<?> task =
                    db.runTransaction(transaction -> {

                        DocumentSnapshot oldStation = transaction.get(stationRef);

                        Map<String, Object> station = new HashMap<>();
                        station.put("name", name);
                        station.put("latitude", lat);
                        station.put("longitude", lng);

                        if (isEdit) {
                            transaction.update(stationRef, station);
                        } else {
                            station.put("pricePerKwh", 0.0);
                            station.put("available", true);
                            station.put("connectorType", "Type 2");
                            transaction.set(stationRef, station);
                        }

                        Map<String, Object> history = new HashMap<>();
                        history.put("type", "station");
                        history.put("stationId", stationRef.getId());
                        history.put("stationName", name);
                        history.put("action", isEdit ? "updated" : "created");
                        history.put("oldData", oldStation.getData());
                        history.put("newData", station);
                        history.put("timestamp",
                                com.google.firebase.firestore.FieldValue.serverTimestamp());

                        transaction.set(
                                db.collection("historicalRecords").document(),
                                history);

                        return null;
                    });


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
        DocumentReference stationRef =
                db.collection("stations").document(stationId);

        stationRef.get().addOnSuccessListener(oldStation -> {
            if (!oldStation.exists()) {
                Toast.makeText(this, "Station not found.",
                        Toast.LENGTH_SHORT).show();
                return;
            }

            stationRef.collection("chargers").get()
                    .addOnSuccessListener(chargers -> {
                        WriteBatch batch = db.batch();

                        for (DocumentSnapshot c : chargers) {
                            batch.delete(c.getReference());
                        }

                        Map<String, Object> history = new HashMap<>();
                        history.put("type", "station");
                        history.put("stationId", stationId);
                        history.put("stationName", oldStation.getString("name"));
                        history.put("action", "deleted");
                        history.put("oldData", oldStation.getData());
                        history.put("newData", null);
                        history.put("timestamp",
                                com.google.firebase.firestore.FieldValue.serverTimestamp());

                        batch.set(
                                db.collection("historicalRecords").document(),
                                history);

                        batch.delete(stationRef);

                        batch.commit()
                                .addOnSuccessListener(unused -> {
                                    Toast.makeText(this,
                                            "Station deleted successfully.",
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
        }).addOnFailureListener(e -> Toast.makeText(this,
                "Failed to load station data.",
                Toast.LENGTH_LONG).show());
    }
    // A24.1 - Register Charger Port
    private void showRegisterChargerDialog(String stationId) {
        android.widget.LinearLayout layout =
                new android.widget.LinearLayout(this);

        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        layout.setPadding(40, 20, 40, 20);

        android.widget.EditText connectorInput =
                new android.widget.EditText(this);
        connectorInput.setHint("Connector Type");

        android.widget.EditText chargingInput =
                new android.widget.EditText(this);
        chargingInput.setHint("Charging Type (AC/DC)");

        android.widget.EditText priceInput =
                new android.widget.EditText(this);
        priceInput.setHint("Price per kWh");
        priceInput.setInputType(
                android.text.InputType.TYPE_CLASS_NUMBER |
                        android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);

        layout.addView(connectorInput);
        layout.addView(chargingInput);
        layout.addView(priceInput);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Register Charger Port")
                .setView(layout)
                .setPositiveButton("Register", null)
                .setNegativeButton("Cancel", null)
                .create();

        dialog.show();

        dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {

                    String connectorType =
                            connectorInput.getText().toString().trim();

                    String chargingType =
                            chargingInput.getText().toString().trim()
                                    .toUpperCase(java.util.Locale.ROOT);

                    String priceText =
                            priceInput.getText().toString().trim();

                    if (connectorType.isEmpty()) {
                        connectorInput.setError("Enter connector type");
                        return;
                    }

                    if (!chargingType.equals("AC") &&
                            !chargingType.equals("DC")) {
                        chargingInput.setError("Enter AC or DC");
                        return;
                    }

                    if (priceText.isEmpty()) {
                        priceInput.setError("Enter price per kWh");
                        return;
                    }

                    double price;

                    try {
                        price = Double.parseDouble(priceText);

                        if (price <= 0 || Double.isNaN(price)
                                || Double.isInfinite(price)) {
                            priceInput.setError("Enter a positive price");
                            return;
                        }

                    } catch (NumberFormatException e) {
                        priceInput.setError("Invalid price");
                        return;
                    }

                    java.util.Map<String, Object> charger =
                            new java.util.HashMap<>();

                    charger.put("connectorType", connectorType);
                    charger.put("chargingType", chargingType);
                    charger.put("pricePerKwh", price);
                    charger.put("status", "available");

                    dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                            .setEnabled(false);

                    db.collection("stations")
                            .document(stationId)
                            .collection("chargers")
                            .add(charger)
                            .addOnSuccessListener(documentReference -> {
                                Toast.makeText(this,
                                        "Charger registered successfully.",
                                        Toast.LENGTH_SHORT).show();

                                dialog.dismiss();
                            })
                            .addOnFailureListener(e -> {
                                dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                                        .setEnabled(true);

                                Toast.makeText(this,
                                        "Failed to register charger. Please try again.",
                                        Toast.LENGTH_LONG).show();
                            });
                });
    }
}
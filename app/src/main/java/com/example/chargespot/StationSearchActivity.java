package com.example.chargespot;

import android.Manifest;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class StationSearchActivity extends AppCompatActivity {
    private Spinner connectorFilterSpinner;
    private EditText maxPriceInput;
    private CheckBox availableOnlyCheck;
    private Button searchButton;
    private ListView stationList;

    private static class Result {
        String text;
        float distance;
        String id;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_station_search);

        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.main), (view, insets) -> {
                    Insets bars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars());
                    int side = (int) (24 * getResources().getDisplayMetrics().density);
                    view.setPadding(
                            bars.left + side, bars.top + side,
                            bars.right + side, bars.bottom + side);
                    return insets;
                });

        connectorFilterSpinner = findViewById(R.id.connectorFilterSpinner);
        maxPriceInput = findViewById(R.id.maxPriceInput);
        availableOnlyCheck = findViewById(R.id.availableOnlyCheck);
        searchButton = findViewById(R.id.searchButton);
        stationList = findViewById(R.id.stationList);

        String[] connectors = {
                "Any connector",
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

        connectorFilterSpinner.setAdapter(adapter);
        searchButton.setOnClickListener(view -> searchStations());
        findViewById(R.id.backButton)
                .setOnClickListener(view -> finish());
    }

    private void searchStations() {
        maxPriceInput.setError(null);

        double maxPrice = Double.MAX_VALUE;
        String priceText = maxPriceInput.getText().toString().trim();

        if (!priceText.isEmpty()) {
            try {
                maxPrice = Double.parseDouble(priceText);
            } catch (NumberFormatException exception) {
                maxPriceInput.setError("Enter a valid price");
                maxPriceInput.requestFocus();
                return;
            }

            if (maxPrice < 0) {
                maxPriceInput.setError("Price cannot be negative");
                maxPriceInput.requestFocus();
                return;
            }
        }

        if (ActivityCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION},
                    1);
            return;
        }

        LocationManager manager =
                (LocationManager) getSystemService(LOCATION_SERVICE);
        Location here = manager.getLastKnownLocation(
                LocationManager.GPS_PROVIDER);

        if (here == null) {
            here = manager.getLastKnownLocation(
                    LocationManager.NETWORK_PROVIDER);
        }

        if (here == null) {
            Toast.makeText(this,
                    "Location unavailable. Turn on location and try again",
                    Toast.LENGTH_LONG).show();
            return;
        }

        final Location myLocation = here;
        final double priceLimit = maxPrice;
        final String connector = connectorFilterSpinner
                .getSelectedItemPosition() == 0
                ? null
                : connectorFilterSpinner.getSelectedItem().toString();
        final boolean availableOnly = availableOnlyCheck.isChecked();

        searchButton.setEnabled(false);
        searchButton.setText("Searching...");

        FirebaseFirestore.getInstance()
                .collection("stations")
                .get()
                .addOnSuccessListener(snapshot -> {
                    List<Result> results = new ArrayList<>();


                    for (DocumentSnapshot doc : snapshot.getDocuments()) {
                        Double lat = doc.getDouble("latitude");
                        Double lng = doc.getDouble("longitude");
                        Double price = doc.getDouble("pricePerKwh");
                        Boolean available = doc.getBoolean("available");
                        String type = doc.getString("connectorType");

                        if (lat == null || lng == null || price == null) {
                            continue;
                        }

                        if (connector != null && !connector.equals(type)) {
                            continue;
                        }

                        if (price > priceLimit) {
                            continue;
                        }

                        boolean isAvailable = Boolean.TRUE.equals(available);

                        if (availableOnly && !isAvailable) {
                            continue;
                        }

                        float[] distance = new float[1];
                        Location.distanceBetween(
                                myLocation.getLatitude(),
                                myLocation.getLongitude(),
                                lat, lng, distance);

                        Result result = new Result();
                        result.distance = distance[0];
                        result.id = doc.getId();
                        result.text = doc.getString("name")
                                + "\n" + type
                                + " | " + price + " SAR/kWh"
                                + " | " + (isAvailable
                                ? "Available" : "Unavailable")
                                + "\n" + String.format(Locale.US,
                                "%.1f km away", distance[0] / 1000);
                        results.add(result);
                    }

                    Collections.sort(results,
                            (a, b) -> Float.compare(a.distance, b.distance));

                    List<String> lines = new ArrayList<>();
                    for (Result result : results) {
                        lines.add(result.text);
                    }

                    stationList.setAdapter(new ArrayAdapter<>(this,
                            android.R.layout.simple_list_item_1, lines));
                    stationList.setOnItemClickListener((parent, view, position, id) -> {
                        Result selectedStation = results.get(position);
                            android.content.Intent intent = new android.content.Intent(
                                    StationSearchActivity.this,
                                        ChargerAvailabilityActivity.class
                                );
                                intent.putExtra("stationId", selectedStation.id);
                                startActivity(intent);
                                  });
                    searchButton.setEnabled(true);
                    searchButton.setText("Search");

                    if (lines.isEmpty()) {
                        Toast.makeText(this,
                                "No stations match your filters",
                                Toast.LENGTH_SHORT).show();
                    }
                })
                .addOnFailureListener(exception -> {
                    searchButton.setEnabled(true);
                    searchButton.setText("Search");

                    Toast.makeText(this,
                            "Search failed: " + exception.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(
                requestCode, permissions, grantResults);

        if (requestCode == 1 && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            searchStations();
        } else {
            Toast.makeText(this,
                    "Location permission is needed to find nearby stations",
                    Toast.LENGTH_LONG).show();
        }
    }
}
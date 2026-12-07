package com.example.chargespot;

import android.os.Bundle;
import android.graphics.Color;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;
import com.google.firebase.auth.FirebaseAuth;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;

public class ChargerAvailabilityActivity extends AppCompatActivity {
    private ListView chargerList;
    private final ArrayList<String> stations = new ArrayList<>();
    private final ArrayList<Integer> statusColors = new ArrayList<>();
    private final ArrayList<String> chargerIds = new ArrayList<>();
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_charger_availability);
        chargerList = findViewById(R.id.chargerList);
        ReservationHoldManager.updateAll(null);
        loadChargerAvailability();

    }

    private void loadChargerAvailability() {

        String selectedStationId = getIntent().getStringExtra("stationId");

        if (selectedStationId == null || selectedStationId.isEmpty()) {
            Toast.makeText(this, "No station selected", Toast.LENGTH_LONG).show();
            return;
        }

        FirebaseFirestore.getInstance()
                .collection("stations")
                .document(selectedStationId)
                .collection("chargers")
                .addSnapshotListener((queryDocumentSnapshots, error) -> {
                    if (error != null) {
                        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
                            return;
                        }
                        Toast.makeText(this, "Error: " + error.getMessage(), Toast.LENGTH_LONG).show();
                        return;
                    }

                    if (queryDocumentSnapshots == null) {
                        return;
                    }
                    android.util.Log.d("D5", "Chargers found: " + queryDocumentSnapshots.size());
                    stations.clear();
                    statusColors.clear();
                    chargerIds.clear();
                    for (com.google.firebase.firestore.QueryDocumentSnapshot document
                            : queryDocumentSnapshots) {


                        String name = document.getId();
                        String status = document.getString("status");

                        String statusText;
                        int color;

                        if ("available".equals(status)) {
                            statusText = "Available";
                            color = Color.rgb(46, 125, 50);

                        } else if ("occupied".equals(status)) {
                            statusText = "Occupied";
                            color = Color.rgb(230, 126, 34);
                        } else if ("reserved".equals(status)) {
                            statusText = "Reserved";
                            color = Color.rgb(41, 128, 185);

                        } else if ("out_of_service".equals(status)) {
                            statusText = "Out of Service";
                            color = Color.RED;

                        } else {
                            statusText = "Unknown";
                            color = Color.GRAY;
                        }

                        stations.add("Charger: " + name +"\nStatus: "+ statusText);
                        statusColors.add(color);
                        chargerIds.add(name);
                    }

                    ArrayAdapter<String> adapter =
                            new ArrayAdapter<String>(
                                    this,
                                    android.R.layout.simple_list_item_1,
                                    stations
                            ) {
                                @Override
                                public View getView(
                                        int position,
                                        View convertView,
                                        ViewGroup parent
                                ) {
                                    TextView view = (TextView) super.getView(
                                            position, convertView, parent
                                    );
                                    view.setTextColor(statusColors.get(position));
                                    view.setPadding(24, 24, 24, 24);
                                    return view;
                                }
                            };
                    chargerList.setAdapter(adapter);

                });
        chargerList.setOnItemClickListener((parent, view, position, id) -> {
            android.content.Intent intent =
                    new android.content.Intent(this, ReservationActivity.class);
            intent.putExtra(ReservationActivity.EXTRA_STATION_ID, selectedStationId);
            intent.putExtra(ReservationActivity.EXTRA_CHARGER_ID, chargerIds.get(position));
            intent.putExtra(ReservationActivity.EXTRA_STATION_NAME,
                    getIntent().getStringExtra("stationName"));
            startActivity(intent);
        });
    }
}
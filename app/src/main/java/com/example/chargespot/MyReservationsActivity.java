package com.example.chargespot;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MyReservationsActivity extends AppCompatActivity {
    private ListView reservationList;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            Intent intent = new Intent(MyReservationsActivity.this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
            return;
        }
        setContentView(R.layout.activity_my_reservations);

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

        reservationList = findViewById(R.id.reservationList);
        findViewById(R.id.backButton).setOnClickListener(view -> finish());

        loadReservations();
    }

    private void loadReservations() {
        String uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        ReservationHoldManager.updateAll(() ->
                db.collection("stations").get()
                        .addOnSuccessListener(stationSnapshot -> {
                            Map<String, String> names = new HashMap<>();
                            for (DocumentSnapshot station : stationSnapshot.getDocuments()) {
                                names.put(station.getId(), station.getString("name"));
                            }

                            db.collection("reservations")
                                    .whereEqualTo("driverId", uid)
                                    .get()
                                    .addOnSuccessListener(snapshot ->
                                            showReservations(snapshot.getDocuments(), names))
                                    .addOnFailureListener(this::showError);
                        })
                        .addOnFailureListener(this::showError));
    }

    private void showReservations(
            List<DocumentSnapshot> docs, Map<String, String> names) {
        List<DocumentSnapshot> sorted = new ArrayList<>(docs);
        Collections.sort(sorted, (a, b) ->
                (b.getString("date") + b.getString("startTime"))
                        .compareTo(a.getString("date") + a.getString("startTime")));

        SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm", Locale.US);
        List<String> lines = new ArrayList<>();

        for (DocumentSnapshot doc : sorted) {
            String date = doc.getString("date");
            String startTime = doc.getString("startTime");
            String status = doc.getString("status");
            String stationName = names.get(doc.getString("stationId"));

            String line = (stationName != null ? stationName : "Station")
                    + "\nCharger: " + doc.getString("chargerId")
                    + "\n" + date + " | " + startTime + " - " + doc.getString("endTime")
                    + "\nStatus: " + status;

            if ("Reserved".equals(status)) {
                long deadline = ReservationHoldManager.deadlineMillis(date, startTime);
                if (deadline >= 0) {
                    line += " | Check in by "
                            + timeFormat.format(new Date(deadline));
                }
            }

            lines.add(line);
        }

        if (lines.isEmpty()) {
            lines.add("No reservations yet");
        }

        reservationList.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_list_item_1, lines));
    }

    private void showError(Exception exception) {
        Toast.makeText(this,
                "Could not load reservations: " + exception.getMessage(),
                Toast.LENGTH_LONG).show();
    }
}

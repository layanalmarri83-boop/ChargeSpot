package com.example.chargespot;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class ChargingHistoryActivity extends AppCompatActivity {

    private LinearLayout historyContainer;
    private TextView historyMessage;

    private final FirebaseFirestore db =
            FirebaseFirestore.getInstance();

    private int loadVersion = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            finish();
            return;
        }

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_charging_history);

        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.historyRoot), (view, insets) -> {

                    Insets bars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars());

                    view.setPadding(bars.left, bars.top,
                            bars.right, bars.bottom);

                    return insets;
                });

        historyContainer = findViewById(R.id.historyContainer);
        historyMessage = findViewById(R.id.historyMessage);

        findViewById(R.id.historyBackButton)
                .setOnClickListener(view -> finish());
    }

    @Override
    protected void onResume() {
        super.onResume();

        FirebaseUser user =
                FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {
            finish();
            return;
        }

        if (historyContainer != null) {
            loadHistory(user.getUid());
        }
    }

    private boolean isCurrentDriver(String driverId, int version) {

        FirebaseUser user =
                FirebaseAuth.getInstance().getCurrentUser();

        return !isFinishing()
                && !isDestroyed()
                && user != null
                && driverId.equals(user.getUid())
                && version == loadVersion;
    }

    private void loadHistory(String driverId) {

        int version = ++loadVersion;

        historyContainer.removeAllViews();
        historyMessage.setVisibility(View.VISIBLE);
        historyMessage.setText(R.string.d10_loading);

        db.collection("sessions")
                .whereEqualTo("driverId", driverId)
                .get(Source.SERVER)
                .addOnSuccessListener(sessionSnapshot -> {

                    if (!isCurrentDriver(driverId, version)) {
                        return;
                    }

                    db.collection("payments")
                            .whereEqualTo("driverId", driverId)
                            .get(Source.SERVER)
                            .addOnSuccessListener(paymentSnapshot -> {

                                if (!isCurrentDriver(driverId, version)) {
                                    return;
                                }

                                showHistory(
                                        sessionSnapshot.getDocuments(),
                                        paymentSnapshot.getDocuments(),
                                        driverId,
                                        version);
                            })
                            .addOnFailureListener(error ->
                                    showError(driverId, version));
                })
                .addOnFailureListener(error ->
                        showError(driverId, version));
    }

    private void showHistory(
            List<DocumentSnapshot> sessions, List<DocumentSnapshot> payments,
            String driverId,
            int version) {

        Map<String, DocumentSnapshot> paymentMap =
                new HashMap<>();

        Set<String> sessionIds = new HashSet<>();

        List<DocumentSnapshot> completedSessions =
                new ArrayList<>();

        for (DocumentSnapshot payment : payments) {

            String sessionId = payment.getString("sessionId");

            if (sessionId != null
                    && "success".equals(payment.getString("status"))) {

                paymentMap.put(sessionId, payment);
            }
        }

        for (DocumentSnapshot session : sessions) {

            sessionIds.add(session.getId());

            if ("Completed".equals(session.getString("status"))) {
                completedSessions.add(session);
            }
        }

        completedSessions.sort((a, b) ->
                Long.compare(
                        timeValue(b, "endedAt"),
                        timeValue(a, "endedAt")));

        historyMessage.setVisibility(View.GONE);

        for (DocumentSnapshot session : completedSessions) {

            displaySession(
                    session,
                    paymentMap.get(session.getId()),
                    driverId,
                    version);
        }

        List<DocumentSnapshot> oldPayments =
                new ArrayList<>(payments);

        oldPayments.sort((a, b) ->
                Long.compare(
                        timeValue(b, "createdAt"),
                        timeValue(a, "createdAt")));

        for (DocumentSnapshot payment : oldPayments) {

            if (!sessionIds.contains(
                    payment.getString("sessionId"))) {

                displayOldPayment(payment);
            }
        }

        if (historyContainer.getChildCount() == 0) {
            historyMessage.setVisibility(View.VISIBLE);
            historyMessage.setText("No charging history found.");
        }
    }

    private void displaySession(
            DocumentSnapshot session,
            DocumentSnapshot payment,
            String driverId,
            int version) {

        String stationId = readText(session, "stationId");

        String date = formatDate(session, "startedAt");

        String energy = formatNumber(
                session, "energyKwh", "kWh");

        String cost = formatNumber(
                session, "cost", "SAR");

        Double amount = session.getDouble("cost");

        String method = payment == null
                ? "Not available"
                : readText(payment, "paymentMethod");

        String paymentStatus;

        if (payment != null) {
            paymentStatus = "Paid";
        } else if (amount != null && amount == 0) {
            paymentStatus = "No payment required";
        } else {
            paymentStatus = "Unpaid";
        }

        TextView recordView = createRecordView();

        String details =
                "\nEnergy Used: " + energy
                        + "\nTotal Cost: " + cost
                        + "\nPayment Method: " + method
                        + "\nPayment Status: " + paymentStatus;

        String heading =
                "Charging Session\n\nDate: " + date
                        + "\nStation: ";

        recordView.setText(heading + stationId + details);

        historyContainer.addView(recordView);

        if (!stationId.equals(
                getString(R.string.d10_unavailable))
                && !stationId.contains("/")) {

            db.collection("stations")
                    .document(stationId)
                    .get(Source.SERVER)
                    .addOnSuccessListener(station -> {

                        if (!isCurrentDriver(driverId, version)) {
                            return;
                        }

                        String name = station.getString("name");

                        if (name != null && !name.trim().isEmpty()) {
                            recordView.setText(
                                    heading + name + details);
                        }
                    });
        }

        if (payment == null
                && amount != null
                && Double.isFinite(amount)
                && amount > 0) {

            Button paymentButton = new Button(this);

            paymentButton.setText("View Cost / Pay");

            paymentButton.setOnClickListener(view ->
                    startActivity(
                            ChargingCostActivity.createIntent(
                                    this, session.getId())));

            historyContainer.addView(paymentButton);
        }

        addDivider();
    }

    private void displayOldPayment(DocumentSnapshot payment) {

        TextView recordView = createRecordView();

        String unavailable =
                getString(R.string.d10_unavailable);

        recordView.setText(getString(
                R.string.d10_record,
                formatDate(payment, "createdAt"),
                unavailable,
                unavailable,
                formatNumber(payment, "amount", "SAR"),
                readText(payment, "paymentMethod"),
                readText(payment, "status")));

        historyContainer.addView(recordView);

        addDivider();
    }

    private TextView createRecordView() {

        TextView view = new TextView(this);

        view.setTextSize(16);

        int padding = Math.round(
                16 * getResources().getDisplayMetrics().density);

        view.setPadding(padding, padding, padding, padding);

        return view;
    }

    private void addDivider() {

        View divider = new View(this);

        divider.setBackgroundColor(0xFFCCCCCC);

        historyContainer.addView(divider,
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, 1));
    }

    private long timeValue(
            DocumentSnapshot document, String key) {

        Timestamp value = document.getTimestamp(key);

        return value == null
                ? Long.MIN_VALUE
                : value.toDate().getTime();
    }

    private String formatDate(
            DocumentSnapshot document, String key) {

        Timestamp value = document.getTimestamp(key);

        if (value == null) {
            return getString(R.string.d10_unavailable);
        }

        return DateFormat.getDateTimeInstance(
                        DateFormat.MEDIUM, DateFormat.SHORT)
                .format(value.toDate());
    }

    private String formatNumber(
            DocumentSnapshot document,
            String key,
            String unit) {

        Double value = document.getDouble(key);

        if (value == null
                || !Double.isFinite(value)
                || value < 0) {

            return getString(R.string.d10_unavailable);
        }

        return String.format(
                Locale.US, "%.2f %s", value, unit);
    }

    private String readText(
            DocumentSnapshot document, String key) {

        String value = document.getString(key);

        return value == null || value.trim().isEmpty()
                ? getString(R.string.d10_unavailable)
                : value;
    }

    private void showError(String driverId, int version) {

        if (isCurrentDriver(driverId, version)) {
            historyMessage.setVisibility(View.VISIBLE);
            historyMessage.setText(R.string.d10_error);
        }
    }
}
package com.example.chargespot;

import android.os.Bundle;
import android.view.View;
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
import java.util.List;

public class ChargingHistoryActivity extends AppCompatActivity {

    private LinearLayout historyContainer;
    private TextView historyMessage;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        FirebaseUser user =
                FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {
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

        loadHistory(user.getUid());
    }

    private boolean isCurrentDriver(String driverId) {

        FirebaseUser user =
                FirebaseAuth.getInstance().getCurrentUser();

        return !isFinishing() && !isDestroyed()
                && user != null
                && driverId.equals(user.getUid());
    }

    private void loadHistory(String driverId) {

        historyContainer.removeAllViews();
        historyMessage.setVisibility(View.VISIBLE);
        historyMessage.setText(R.string.d10_loading);

        FirebaseFirestore.getInstance()
                .collection("payments")
                .whereEqualTo("driverId", driverId)
                .get(Source.SERVER)
                .addOnSuccessListener(snapshot -> {

                    if (!isCurrentDriver(driverId)) {
                        return;
                    }

                    if (snapshot.isEmpty()) {
                        historyMessage.setText(R.string.d10_empty);
                        return;
                    }

                    List<DocumentSnapshot> records =
                            new ArrayList<>(snapshot.getDocuments());

                    records.sort((a, b) ->
                            Long.compare(paymentTime(b), paymentTime(a)));

                    historyMessage.setVisibility(View.GONE);

                    for (DocumentSnapshot record : records) {
                        displayRecord(record);
                    }
                })
                .addOnFailureListener(error -> {
                    if (isCurrentDriver(driverId)) {
                        historyMessage.setText(R.string.d10_error);
                    }
                });
    }

    private long paymentTime(DocumentSnapshot document) {

        Object value = document.get("createdAt");

        if (value instanceof Timestamp) {
            return ((Timestamp) value).toDate().getTime();
        }

        return Long.MIN_VALUE;
    }

    private String readText(DocumentSnapshot document, String key) {

        Object value = document.get(key);

        if (value instanceof String
                && !((String) value).trim().isEmpty()) {
            return (String) value;
        }

        return getString(R.string.d10_unavailable);
    }

    private void displayRecord(DocumentSnapshot document) {

        String unavailable = getString(R.string.d10_unavailable);

        String date = unavailable;
        Object timestamp = document.get("createdAt");

        if (timestamp instanceof Timestamp) {date = DateFormat.getDateTimeInstance(
                        DateFormat.MEDIUM, DateFormat.SHORT)
                .format(((Timestamp) timestamp).toDate());
        }

        String amount = unavailable;
        Object value = document.get("amount");

        if (value instanceof Number) {

            double cost = ((Number) value).doubleValue();

            if (Double.isFinite(cost) && cost >= 0) {
                amount = getString(R.string.d10_amount, cost);
            }
        }

        TextView recordView = new TextView(this);
        recordView.setTextSize(16);

        int padding = Math.round(
                16 * getResources().getDisplayMetrics().density);

        recordView.setPadding(
                padding, padding, padding, padding);

        recordView.setText(getString(
                R.string.d10_record,
                date,
                unavailable,
                unavailable,
                amount,
                readText(document, "paymentMethod"),
                readText(document, "status")));

        historyContainer.addView(recordView);

        View divider = new View(this);
        divider.setBackgroundColor(0xFFCCCCCC);

        historyContainer.addView(divider,
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, 1));
    }
}
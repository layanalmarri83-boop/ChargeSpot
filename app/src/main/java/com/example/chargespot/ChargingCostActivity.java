package com.example.chargespot;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;

import java.util.Locale;

public class ChargingCostActivity extends AppCompatActivity {

    public static Intent createIntent(
            Context context,
            String sessionId) {

        Intent intent = new Intent(
                context, ChargingCostActivity.class);

        intent.putExtra("sessionId", sessionId);

        return intent;
    }

    public static Intent createIntent(
            Context context,
            String sessionId,
            String stationId,
            String chargerId,
            double energyUsedKwh) {

        Intent intent = createIntent(context, sessionId);

        intent.putExtra("stationId", stationId);
        intent.putExtra("chargerId", chargerId);
        intent.putExtra("energyUsedKwh", energyUsedKwh);

        return intent;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_charging_cost);

        TextView tvEnergyUsed =
                findViewById(R.id.tvEnergyUsed);

        TextView tvPricePerKwh =
                findViewById(R.id.tvPricePerKwh);

        TextView tvTotalCost =
                findViewById(R.id.tvTotalCost);

        Button btnProceedToPayment =
                findViewById(R.id.btnProceedToPayment);

        btnProceedToPayment.setEnabled(false);

        FirebaseUser driver =
                FirebaseAuth.getInstance().getCurrentUser();

        String sessionId =
                getIntent().getStringExtra("sessionId");

        if (driver == null || sessionId == null
                || sessionId.trim().isEmpty()) {

            Toast.makeText(this,
                    "Invalid charging session.",
                    Toast.LENGTH_LONG).show();

            return;
        }

        FirebaseFirestore.getInstance()
                .collection("sessions")
                .document(sessionId)
                .get(Source.SERVER)
                .addOnSuccessListener(document -> {

                    if (!document.exists()
                            || !driver.getUid().equals(
                            document.getString("driverId"))) {

                        Toast.makeText(this,
                                "Charging session not found.",
                                Toast.LENGTH_LONG).show();
                        return;
                    }

                    if (!"Completed".equals(
                            document.getString("status"))) {

                        Toast.makeText(this,
                                "Charging session is not completed.",
                                Toast.LENGTH_LONG).show();
                        return;
                    }

                    Double energyKwh =
                            document.getDouble("energyKwh");

                    Double pricePerKwh =
                            document.getDouble("pricePerKwh");

                    Double cost =
                            document.getDouble("cost");

                    if (!isValid(energyKwh)
                            || !isValid(pricePerKwh)
                            || !isValid(cost)) {

                        Toast.makeText(this,
                                "Invalid charging data.",
                                Toast.LENGTH_LONG).show();
                        return;
                    }

                    tvEnergyUsed.setText(
                            String.format(Locale.US,
                                    "%.2f kWh", energyKwh));

                    tvPricePerKwh.setText(
                            String.format(Locale.US,
                                    "%.2f SAR/kWh", pricePerKwh));

                    tvTotalCost.setText(
                            String.format(Locale.US,
                                    "SAR %.2f", cost));

                    if (cost == 0) {
                        Toast.makeText(this,
                                "No payment required.",Toast.LENGTH_LONG).show();
                        return;
                    }

                    btnProceedToPayment.setEnabled(true);

                    btnProceedToPayment.setOnClickListener(v -> {

                        Intent intent = new Intent(
                                ChargingCostActivity.this,
                                MakePaymentActivity.class);

                        intent.putExtra("sessionId", sessionId);
                        intent.putExtra("totalCost", cost);
                        intent.putExtra("stationId", document.getString("stationId"));

                        startActivity(intent);
                    });
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this,
                                "Unable to load charging cost.",
                                Toast.LENGTH_LONG).show());
    }

    private static boolean isValid(Double value) {
        return value != null
                && Double.isFinite(value)
                && value >= 0;
    }
}
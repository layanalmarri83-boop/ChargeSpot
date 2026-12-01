package com.example.chargespot;

import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Locale;

public class ChargingCostActivity extends AppCompatActivity {
    public static android.content.Intent createIntent(
            android.content.Context context,
            String sessionId,
            String stationId,
            String chargerId,
            double energyUsedKwh) {

        android.content.Intent intent =
                new android.content.Intent(
                        context, ChargingCostActivity.class);

        intent.putExtra("sessionId", sessionId);
        intent.putExtra("stationId", stationId);
        intent.putExtra("chargerId", chargerId);
        intent.putExtra("energyUsedKwh", energyUsedKwh);

        return intent;
    }
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_charging_cost);

        TextView tvEnergyUsed = findViewById(R.id.tvEnergyUsed);
        TextView tvPricePerKwh = findViewById(R.id.tvPricePerKwh);
        TextView tvTotalCost = findViewById(R.id.tvTotalCost);
        Button btnProceedToPayment =
                findViewById(R.id.btnProceedToPayment);

        btnProceedToPayment.setEnabled(false);

        // Receive charging session information
        String sessionId = getIntent().getStringExtra("sessionId");
        String stationId = getIntent().getStringExtra("stationId");
        String chargerId = getIntent().getStringExtra("chargerId");

        double energyUsedKwh =
                getIntent().getDoubleExtra("energyUsedKwh", -1);

        // Validate received data
        if (sessionId == null || sessionId.trim().isEmpty()
                || stationId == null || stationId.trim().isEmpty()
                ||chargerId==null||chargerId.trim().isEmpty()
                || !Double.isFinite(energyUsedKwh)
                || energyUsedKwh < 0){

            Toast.makeText(this,
                    "Charging session data is missing or invalid.",
                    Toast.LENGTH_LONG).show();
            return;
        }

        // Display energy used
        tvEnergyUsed.setText(
                String.format(Locale.US, "%.2f kWh", energyUsedKwh));

        // Read the actual charger price from Firebase
        FirebaseFirestore.getInstance()
                .collection("stations")
                .document(stationId)
                .collection("chargers")
                .document(chargerId)
                .get()
                .addOnSuccessListener(document -> {

                    if (!document.exists()) {
                        Toast.makeText(this,
                                "Charger not found.",
                                Toast.LENGTH_LONG).show();
                        return;
                    }

                    Double pricePerKwh =
                            document.getDouble("pricePerKwh");

                    if (pricePerKwh == null
                            || !Double.isFinite(pricePerKwh)
                            || pricePerKwh < 0) {

                        Toast.makeText(this,
                                "Invalid charger price.",
                                Toast.LENGTH_LONG).show();
                        return;
                    }

                    double totalCost =
                            ChargingCostCalculator.calculateCost(
                                    energyUsedKwh, pricePerKwh);

                    tvPricePerKwh.setText(
                            String.format(Locale.US,
                                    "%.2f SAR/kWh", pricePerKwh));

                    tvTotalCost.setText(
                            String.format(Locale.US,
                                    "SAR %.2f", totalCost));

                    btnProceedToPayment.setEnabled(true);

                    btnProceedToPayment.setOnClickListener(v -> {
                                android.content.Intent intent = new android.content.Intent(
                                        ChargingCostActivity.this,
                                        MakePaymentActivity.class
                                );
                                intent.putExtra("sessionId", sessionId);
                                intent.putExtra("totalCost", totalCost);

                                startActivity(intent);
                    });

                            })
                .addOnFailureListener(e ->
                        Toast.makeText(this,
                                "Firebase Error: " + e.getMessage(),
                                Toast.LENGTH_LONG).show()
                );
    }
    }

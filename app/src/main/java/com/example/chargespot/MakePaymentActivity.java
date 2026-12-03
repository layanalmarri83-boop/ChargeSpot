package com.example.chargespot;

import android.os.Bundle;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.HashMap;
import java.util.Map;
import android.content.Intent;
import com.google.firebase.auth.FirebaseAuth;
public class MakePaymentActivity extends AppCompatActivity {
    private boolean cardValidated = false;
    private boolean paymentInProgress = false;
    private FirebaseFirestore db = FirebaseFirestore.getInstance();
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            Intent intent = new Intent(MakePaymentActivity.this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
            return;
        }
        EdgeToEdge.enable(this);

        setContentView(R.layout.activity_make_payment);
        android.widget.TextView tvStationName =
                findViewById(R.id.tvStationName);

        String paymentStationId = getIntent().getStringExtra("stationId");

        if (paymentStationId != null && !paymentStationId.trim().isEmpty()) {
            FirebaseFirestore.getInstance()
                    .collection("stations")
                    .document(paymentStationId)
                    .get()
                    .addOnSuccessListener(station -> {
                        String name = station.getString("name");
                        if (name != null && !name.trim().isEmpty()) {
                            tvStationName.setText(name);
                        }
                    });
        }

        android.widget.RadioButton savedCardOption = findViewById(R.id.rbSavedCard);

        androidx.activity.result.ActivityResultLauncher<Intent> savedCardLauncher =
                registerForActivityResult(
                        new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
                        result -> {
                            if (result.getResultCode() != RESULT_OK || result.getData() == null) {
                                return;
                            }

                            String label = result.getData().getStringExtra("selectedCardLabel");
                            if (label == null || label.isEmpty()) {
                                return;
                            }

                            savedCardOption.setText(label);
                            savedCardOption.setVisibility(android.view.View.VISIBLE);
                            savedCardOption.setChecked(true);
                        });
        findViewById(R.id.btnViewSavedCards).setOnClickListener(v ->
                savedCardLauncher.launch(new Intent(this, SavedCardsActivity.class)));

        double totalCost = getIntent().getDoubleExtra("totalCost", -1);

        if (!Double.isFinite(totalCost) || totalCost <= 0) {
            Toast.makeText(this,
                    "Invalid payment amount.",
                    Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        android.widget.TextView tvTotalAmount =
                findViewById(R.id.tvTotalAmount);

        tvTotalAmount.setText(
                String.format(java.util.Locale.US,
                        "SAR %.2f", totalCost)
        );
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
        android.widget.RadioGroup paymentGroup = findViewById(R.id.rgPaymentMethod);
        android.widget.Button payNowButton = findViewById(R.id.btnPayNow);
        androidx.activity.result.ActivityResultLauncher<android.content.Intent> cardLauncher =
                registerForActivityResult(
                        new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
                        result -> {
                            if (result.getResultCode() == RESULT_OK
                                    && result.getData() != null
                                    && result.getData().getBooleanExtra("cardValidated", false)) {
                                cardValidated = true;
                                Intent cardResult = result.getData();

                                if (cardResult.getBooleanExtra("saveCard", false)) {
                                    String lastFour = cardResult.getStringExtra("cardLastFour");
                                    com.google.firebase.auth.FirebaseUser driver =
                                            FirebaseAuth.getInstance().getCurrentUser();
                                    if (driver != null && lastFour != null && lastFour.matches("[0-9]{4}")) {
                                        Map<String, Object> savedCard = new HashMap<>();
                                        savedCard.put("lastFour", lastFour);

                                        db.collection("drivers")
                                                .document(driver.getUid())
                                                .collection("savedCards")
                                                .add(savedCard)
                                                .addOnFailureListener(error ->
                                                        Toast.makeText(
                                                                MakePaymentActivity.this,
                                                                "Couldn't save this card. You can still pay.",
                                                                Toast.LENGTH_LONG
                                                        ).show());
                                    }
                                }
                                android.widget.Toast.makeText(
                                        this,
                                        "Card details confirmed",
                                        android.widget.Toast.LENGTH_SHORT
                                ).show();
                            }
                        }
                );


        payNowButton.setOnClickListener(v -> {
            if (paymentInProgress) {
                return;
            }
            Map<String, Object> paymentData = new HashMap<>();
            String sessionId = getIntent().getStringExtra("sessionId");

            if (sessionId == null || sessionId.trim().isEmpty()) {
                android.widget.Toast.makeText(
                        this,
                        "Charging session not found.",
                        android.widget.Toast.LENGTH_LONG
                ).show();
                return;
            }

            paymentData.put("sessionId", sessionId);
            com.google.firebase.auth.FirebaseUser currentUser =
                    com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();

            if (currentUser == null) {
                android.widget.Toast.makeText(
                        this,
                        "Please log in before making a payment.",
                        android.widget.Toast.LENGTH_LONG
                ).show();
                return;
            }

            paymentData.put("driverId", currentUser.getUid());
            paymentData.put("amount", totalCost);
            paymentData.put("status", "success");
            paymentData.put("createdAt", com.google.firebase.firestore.FieldValue.serverTimestamp());
            int selectedMethod =
                    paymentGroup.getCheckedRadioButtonId();
            if (selectedMethod == R.id.rbApplePay) {
                paymentData.put("paymentMethod", "Apple Pay");
            } else if (selectedMethod == R.id.rbNewCard || selectedMethod == R.id.rbSavedCard) {
                paymentData.put("paymentMethod", "Card");
            }

            if (selectedMethod == -1) {

                android.widget.Toast.makeText(
                        this,
                        "Cannot proceed. Please select a payment method.",
                        android.widget.Toast.LENGTH_LONG
                ).show();

            } else if (selectedMethod == R.id.rbApplePay) {

                android.content.Intent intent =
                        new android.content.Intent(
                                MakePaymentActivity.this,
                                PaymentSuccessActivity.class
                        );

                intent.putExtra("paidAmount", totalCost);
                paymentInProgress = true;
                payNowButton.setEnabled(false);
                db.collection("payments")
                        .document(currentUser.getUid() + "_" + sessionId)
                        .set(paymentData)
                        .addOnSuccessListener(unused -> {
                            startActivity(intent);
                            finish();
                        })
                        .addOnFailureListener(e -> {
                            paymentInProgress = false;
                            payNowButton.setEnabled(true);
                            String errorMessage = "Payment failed. Please try again.";

                            if (e instanceof com.google.firebase.firestore.FirebaseFirestoreException) {
                                com.google.firebase.firestore.FirebaseFirestoreException firebaseError =
                                        (com.google.firebase.firestore.FirebaseFirestoreException) e;
                                if (firebaseError.getCode() ==
                                        com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                                    errorMessage = "Payment could not be completed. Please contact support.";
                                }
                            }

                            android.widget.Toast.makeText(
                                    MakePaymentActivity.this,
                                    errorMessage,
                                    android.widget.Toast.LENGTH_LONG
                            ).show();
                            });

                return;

            } else if (selectedMethod == R.id.rbNewCard || selectedMethod == R.id.rbSavedCard) {
                if (selectedMethod == R.id.rbSavedCard || cardValidated) {
                    android.content.Intent intent =
                            new android.content.Intent(
                                    MakePaymentActivity.this,
                                    PaymentSuccessActivity.class
                            );

                    intent.putExtra("paidAmount", totalCost);
                    paymentInProgress = true;
                    payNowButton.setEnabled(false);
                    db.collection("payments")
                            .document(currentUser.getUid() + "_" + sessionId)
                            .set(paymentData)
                            .addOnSuccessListener(unused -> {
                                startActivity(intent);
                                finish();
                            })
                            .addOnFailureListener(e -> {
                                paymentInProgress = false;
                                payNowButton.setEnabled(true);
                                        String errorMessage = "Payment failed. Please try again.";

                                        if (e instanceof com.google.firebase.firestore.FirebaseFirestoreException) {
                                            com.google.firebase.firestore.FirebaseFirestoreException firebaseError =
                                                    (com.google.firebase.firestore.FirebaseFirestoreException) e;
                                            if (firebaseError.getCode() ==
                                                    com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                                                errorMessage = "Payment could not be completed. Please contact support.";
                                            }
                                        }

                                android.widget.Toast.makeText(
                                        MakePaymentActivity.this,
                                        errorMessage,
                                        android.widget.Toast.LENGTH_LONG
                                ).show();

                            });

                    return;
                }
                android.content.Intent intent =
                        new android.content.Intent(
                                MakePaymentActivity.this,
                                AddCardActivity.class
                        );

                cardLauncher.launch(intent);
            }
        });
        }
    }

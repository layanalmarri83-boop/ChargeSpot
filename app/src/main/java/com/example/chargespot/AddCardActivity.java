package com.example.chargespot;

import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import android.content.Intent;
import com.google.firebase.auth.FirebaseAuth;

public class AddCardActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            Intent intent = new Intent(AddCardActivity.this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
            return;
        }
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_add_card);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
        android.widget.EditText expiryDate = findViewById(R.id.etExpiryDate);
        expiryDate.addTextChangedListener( new android.text.TextWatcher() {
            private boolean formatting = false;

            @Override
            public void beforeTextChanged(
                    CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(
                    CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(android.text.Editable s) {

                if (formatting) {
                    return;
                }

                formatting = true;

                String digits = s.toString().replaceAll("[^0-9]", "");

                if (digits.length() > 4) {
                    digits = digits.substring(0, 4);
                }

                String formatted = digits;

                if (digits.length() > 2) {
                    formatted = digits.substring(0, 2)
                            + "/" + digits.substring(2);
                }

                if (!s.toString().equals(formatted)) {
                    expiryDate.setText(formatted);
                    expiryDate.setSelection(formatted.length());
                }

                formatting = false;
            }
        });
        android.widget.EditText cardNumber = findViewById(R.id.etCardNumber);
        cardNumber.addTextChangedListener( new android.text.TextWatcher() {
            private boolean formatting = false;

            @Override
            public void beforeTextChanged(
                    CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(
                    CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(android.text.Editable s) {

                if (formatting) {
                    return;
                }

                formatting = true;

                String digits = s.toString().replaceAll("[^0-9]", "");

                if (digits.length() > 16) {
                    digits = digits.substring(0, 16);
                }

                StringBuilder formatted = new StringBuilder();

                for (int i = 0; i < digits.length(); i++) {
                    if (i > 0 && i % 4 == 0) {
                        formatted.append(" ");
                    }
                    formatted.append(digits.charAt(i));
                }

                String result = formatted.toString();

                if (!s.toString().equals(result)) {
                    cardNumber.setText(result);
                    cardNumber.setSelection(result.length());
                }

                formatting = false;
            }
        });
        android.widget.EditText cvv = findViewById(R.id.etCVV);
        android.widget.EditText cardholderName = findViewById(R.id.etCardholderName);
        android.widget.Button confirmButton = findViewById(R.id.btnConfirmCard);
        confirmButton.setOnClickListener(v -> {
            String number = cardNumber.getText().toString()
                    .replace(" ", "");

            String expiry = expiryDate.getText().toString().trim();

            String cvvText = cvv.getText().toString().trim();

            String name = cardholderName.getText().toString().trim();

// Check card number
            if (!number.matches("[0-9]{16}")) {
                cardNumber.setError("Card number must be 16 digits");
                cardNumber.requestFocus();
                return;
            }

// Check expiry date format
            if (!expiry.matches("(0[1-9]|1[0-2])/\\d{2}")) {
                expiryDate.setError("Enter a valid date (MM/YY)");
                expiryDate.requestFocus();
                return;
            }

// Check if the card is expired
            int month = Integer.parseInt(expiry.substring(0, 2));
            int year = Integer.parseInt(expiry.substring(3, 5));

            java.util.Calendar today = java.util.Calendar.getInstance();

            int currentMonth = today.get(java.util.Calendar.MONTH) + 1;
            int currentYear = today.get(java.util.Calendar.YEAR) % 100;

            if (year < currentYear ||
                    (year == currentYear && month < currentMonth)) {

                expiryDate.setError("Card has expired");
                expiryDate.requestFocus();
                return;
            }

// Check CVV
            if (!cvvText.matches("[0-9]{3}")) {
                cvv.setError("CVV must be 3 digits");
                cvv.requestFocus();
                return;
            }

// Check cardholder name
            if (name.isEmpty()) {
                cardholderName.setError("Enter cardholder name");
                cardholderName.requestFocus();
                return;
            }

// Return to payment screen
            android.content.Intent result =
                    new android.content.Intent();

            result.putExtra("cardValidated", true);
            android.widget.CheckBox saveCardBox = findViewById(R.id.cbSaveCard);
            boolean saveCard = saveCardBox.isChecked();

            result.putExtra("saveCard", saveCard);
            if (saveCard) {
                result.putExtra("cardLastFour", number.substring(number.length() - 4));
            }
            setResult(RESULT_OK, result);
            finish();
        });
        }
        }



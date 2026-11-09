package com.example.chargespot;

import android.os.Bundle;
import android.util.Patterns;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import android.content.Intent;

import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {

    EditText fullName, email, phone, password, confirmPassword;
    Button createAccountButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        fullName = findViewById(R.id.fullName);
        email = findViewById(R.id.email);
        phone = findViewById(R.id.phone);
        password = findViewById(R.id.password);
        confirmPassword = findViewById(R.id.confirmPassword);
        createAccountButton = findViewById(R.id.createAccountButton);

        createAccountButton.setOnClickListener(v -> createAccount());
        findViewById(R.id.goToLoginButton).setOnClickListener(v -> {
            Intent intent = new Intent(MainActivity.this, LoginActivity.class);
            startActivity(intent);
        });
    }

    private void createAccount() {

        String nameText = fullName.getText().toString().trim();
        String emailText = email.getText().toString().trim();
        String phoneText = phone.getText().toString().trim();
        String passwordText = password.getText().toString();
        String confirmText = confirmPassword.getText().toString();

        if (nameText.isEmpty() || emailText.isEmpty()||
        phoneText.isEmpty() || passwordText.isEmpty()||
        confirmText.isEmpty()) {

            Toast.makeText(this,
                    "Please fill in all fields",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(emailText).matches()) {
            email.setError("Enter a valid email");
            return;
        }

        if (passwordText.length() < 8) {
            password.setError("Password must be at least 8 characters");
            return;
        }

        if (!passwordText.equals(confirmText)) {
            confirmPassword.setError("Passwords do not match");
            return;
        }

        FirebaseAuth auth = FirebaseAuth.getInstance();
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        createAccountButton.setEnabled(false);

        auth.createUserWithEmailAndPassword(emailText, passwordText)
                .addOnCompleteListener(task -> {

                    if (task.isSuccessful()) {

                        String userId = auth.getCurrentUser().getUid();

                        java.util.Map<String, Object> driver = new java.util.HashMap<>();
                        driver.put("fullName", fullName.getText().toString().trim());
                        driver.put("email", emailText);
                        driver.put("phone", phone.getText().toString().trim());

                        db.collection("drivers")
                                .document(userId)
                                .set(driver)
                                .addOnSuccessListener(aVoid -> {
                                    createAccountButton.setEnabled(true);

                                    Toast.makeText(this,
                                            "Account created successfully!",
                                            Toast.LENGTH_LONG).show();
                                    Intent intent = new Intent(MainActivity.this, DriverHomeActivity.class);
                                    startActivity(intent);
                                    finish();


                                })
                                .addOnFailureListener(e -> {
                                    createAccountButton.setEnabled(true);

                                    Toast.makeText(this,
                                            "Account created, but saving data failed: " + e.getMessage(),
                                            Toast.LENGTH_LONG).show();
                                });

                    } else {
                        createAccountButton.setEnabled(true);

                        Toast.makeText(this,
                                "Account creation failed: " + task.getException().getMessage(),
                                Toast.LENGTH_LONG).show();
                    }
                });
    }
}
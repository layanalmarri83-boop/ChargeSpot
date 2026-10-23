package com.example.chargespot;

import android.os.Bundle;
import android.util.Patterns;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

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

        Toast.makeText(this,
                "Account information is valid!",
                Toast.LENGTH_LONG).show();
    }
}
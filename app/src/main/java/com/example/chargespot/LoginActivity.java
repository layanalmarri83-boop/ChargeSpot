package com.example.chargespot;
import android.content.Intent; import android.os.Bundle; import android.widget.Button; import android.widget.EditText; import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.firestore.FirebaseFirestore;
public class LoginActivity extends AppCompatActivity {
    EditText loginEmail, loginPassword;
    Button loginButton;
    FirebaseAuth auth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        auth = FirebaseAuth.getInstance();

        loginEmail = findViewById(R.id.loginEmail);
        loginPassword = findViewById(R.id.loginPassword);
        loginButton = findViewById(R.id.loginButton);

        loginButton.setOnClickListener(v -> loginUser());
    }

    private void loginUser() {

        String email = loginEmail.getText().toString().trim();
        String password = loginPassword.getText().toString();

        if (email.isEmpty() || password.isEmpty()) {
            Toast.makeText(this,
                    "Please fill all fields",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        auth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {

                    if (task.isSuccessful()) {

                        Toast.makeText(this,
                                "Login Successful",
                                Toast.LENGTH_SHORT).show();

                        String uid = auth.getCurrentUser().getUid();
                        FirebaseFirestore.getInstance()
                                .collection("admins")
                                .document(uid)
                                .get()
                                .addOnSuccessListener(doc -> {
                                    if (doc.exists()) {
                                        openHome(true);
                                    } else {
                                        checkDriverStatus(uid);
                                    }
                                })
                                .addOnFailureListener(e -> {
                                    auth.signOut();
                                    Toast.makeText(this,
                                            "Could not verify your account. Please check your connection and try again.",
                                            Toast.LENGTH_LONG).show();
                                });

                    } else {

                        // Only the message changes: network failure vs. wrong credentials
                        if (task.getException() instanceof FirebaseNetworkException) {
                            Toast.makeText(this,
                                    "No internet connection. Please check your connection and try again.",
                                    Toast.LENGTH_LONG).show();
                        } else {
                            Toast.makeText(this,
                                    "Invalid email or password",
                                    Toast.LENGTH_SHORT).show();
                        }
                    }
                });
    }
    private void checkDriverStatus(String uid) {

        FirebaseFirestore.getInstance()
                .collection("drivers")
                .document(uid)
                .get()
                .addOnSuccessListener(driverDoc -> {

                    if (!driverDoc.exists()) {
                        auth.signOut();

                        Toast.makeText(this,
                                "Driver account not found.",
                                Toast.LENGTH_LONG).show();
                        return;
                    }

                    Boolean isSuspended =
                            driverDoc.getBoolean("isSuspended");

                    if (Boolean.TRUE.equals(isSuspended)) {

                        auth.signOut();

                        Toast.makeText(this,
                                "Your account has been suspended.",
                                Toast.LENGTH_LONG).show();

                    } else {
                        openHome(false);
                    }
                })
                .addOnFailureListener(e -> {

                    auth.signOut();

                    Toast.makeText(this,
                            "Could not check account status.",
                            Toast.LENGTH_LONG).show();
                });
    }
    private void openHome(boolean isAdmin) {
        Intent intent = new Intent(
                LoginActivity.this,
                isAdmin ? StationManagementActivity.class : DriverHomeActivity.class
        );
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
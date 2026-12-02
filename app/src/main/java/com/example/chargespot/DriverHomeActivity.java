package com.example.chargespot;
import com.google.firebase.auth.FirebaseAuth;
import android.content.Intent; import android.os.Bundle;
import androidx.activity.EdgeToEdge; import androidx.appcompat.app.AppCompatActivity; import androidx.core.graphics.Insets; import androidx.core.view.ViewCompat; import androidx.core.view.WindowInsetsCompat;

public class DriverHomeActivity extends AppCompatActivity {
    private ChargingSessionAutoCompletion autoCompletion;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            Intent intent = new Intent(DriverHomeActivity.this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
            return;
        }
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_driver_home);
        autoCompletion = new ChargingSessionAutoCompletion();
        autoCompletion.setOnSessionCompletedListener(sessionId -> {
            if (!isFinishing() && !isDestroyed()
                    && FirebaseAuth.getInstance().getCurrentUser() != null) {
                startActivity(ChargingCostActivity.createIntent(
                        DriverHomeActivity.this, sessionId));
            }
        });
        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.main), (view, insets) -> {
                    Insets bars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars());
                    view.setPadding(
                            bars.left, bars.top,
                            bars.right, bars.bottom);
                    return insets;
                });

        findViewById(R.id.addVehicleButton)
                .setOnClickListener(view -> {
                    Intent intent = new Intent(
                            DriverHomeActivity.this,
                            AddVehicleActivity.class);
                    startActivity(intent);
                });
        findViewById(R.id.findStationsButton)
                .setOnClickListener(view -> startActivity(new Intent(
                        DriverHomeActivity.this,
                        StationSearchActivity.class)));
        findViewById(R.id.myReservationsButton)
                .setOnClickListener(view -> startActivity(new Intent(
                        DriverHomeActivity.this,
                        MyReservationsActivity.class)));
        findViewById(R.id.myProfileButton)
                .setOnClickListener(view -> startActivity(new Intent(
                        DriverHomeActivity.this,
                        DriverProfileActivity.class)));
        findViewById(R.id.chargingHistoryButton)
                .setOnClickListener(view -> startActivity(new Intent(
                        DriverHomeActivity.this,
                        ChargingHistoryActivity.class)));
        findViewById(R.id.logoutButton).setOnClickListener(v -> { FirebaseAuth.getInstance().signOut();
            Intent intent = new Intent(DriverHomeActivity.this, MainActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });
    }
    @Override
    protected void onStart() {
        super.onStart();

        if (autoCompletion != null) {
            autoCompletion.startMonitoring();
        }
    }

    @Override
    protected void onStop() {
        if (autoCompletion != null) {
            autoCompletion.stopMonitoring();
        }

        super.onStop();
    }
}
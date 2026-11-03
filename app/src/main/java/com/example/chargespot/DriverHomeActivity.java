package com.example.chargespot;
import android.content.Intent; import android.os.Bundle;
import androidx.activity.EdgeToEdge; import androidx.appcompat.app.AppCompatActivity; import androidx.core.graphics.Insets; import androidx.core.view.ViewCompat; import androidx.core.view.WindowInsetsCompat;
public class DriverHomeActivity extends AppCompatActivity {


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_driver_home);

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
    }
}
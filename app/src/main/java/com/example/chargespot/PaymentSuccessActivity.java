package com.example.chargespot;

import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class PaymentSuccessActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_paymen_success);
        android.widget.TextView paidAmount =
                findViewById(R.id.tvPaidAmount);

        double amount = getIntent().getDoubleExtra("paidAmount", 30.0);

        paidAmount.setText(
                String.format(java.util.Locale.US, "SAR %.2f", amount)
        );
        android.widget.Button backHomeButton =
                findViewById(R.id.btnBackHome);
        backHomeButton.setOnClickListener(v -> {
            android.content.Intent intent =
                    new android.content.Intent(
                            PaymentSuccessActivity.this,
                            DriverHomeActivity.class
                    );
                    intent.addFlags(
                            android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP |
                                    android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP
                    );

                    startActivity(intent);
                    finish();
        });

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
    }
}
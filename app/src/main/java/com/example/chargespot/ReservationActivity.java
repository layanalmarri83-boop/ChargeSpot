package com.example.chargespot;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.Calendar;
import java.util.Locale;

public class ReservationActivity extends AppCompatActivity {

    // مفاتيح البيانات اللي تنتقل بين الشاشات (لازم تطابق ما ترسله شاشة أروب)
    public static final String EXTRA_STATION_ID = "stationId";
    public static final String EXTRA_STATION_NAME = "stationName";
    public static final String EXTRA_CHARGER_ID = "chargerId";

    // قيم للتجربة فقط: استبدليها بمعرّفات حقيقية من Firebase Console
    private static final String TEST_STATION_ID = "PUT_REAL_STATION_ID";
    private static final String TEST_CHARGER_ID = "PUT_REAL_CHARGER_ID";

    private TextView stationNameText;
    private TextView chargerText;
    private Button selectDateButton;
    private Button startTimeButton;
    private Button endTimeButton;
    private Button confirmButton;

    private String stationId;
    private String stationName;
    private String chargerId;
    private String chargerStatus;   // تُقرأ من Firestore، نستخدمها في الخطوة الجاية

    private String selectedDate;       // مثل 2026-11-10
    private String selectedStartTime;  // مثل 18:00
    private String selectedEndTime;    // مثل 19:00

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_reservation);

        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.main), (view, insets) -> {
                    Insets bars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars());
                    int side = (int) (24 * getResources().getDisplayMetrics().density);
                    view.setPadding(
                            bars.left + side, bars.top + side,
                            bars.right + side, bars.bottom + side);
                    return insets;
                });

        stationNameText = findViewById(R.id.stationNameText);
        chargerText = findViewById(R.id.chargerText);
        selectDateButton = findViewById(R.id.selectDateButton);
        startTimeButton = findViewById(R.id.startTimeButton);
        endTimeButton = findViewById(R.id.endTimeButton);
        confirmButton = findViewById(R.id.confirmButton);

        // استقبال البيانات من الشاشة السابقة (D5.1)
        stationId = getIntent().getStringExtra(EXTRA_STATION_ID);
        stationName = getIntent().getStringExtra(EXTRA_STATION_NAME);
        chargerId = getIntent().getStringExtra(EXTRA_CHARGER_ID);

        // وضع التجربة: إذا فتحنا الشاشة مباشرة بدون بيانات
        if (stationId == null || chargerId == null) {
            stationId = TEST_STATION_ID;
            chargerId = TEST_CHARGER_ID;
            stationName = "Test Station";
        }

        stationNameText.setText(stationName != null ? stationName : "Station");

        // نعطّل زر التأكيد لين يتحمّل الشاحن من Firestore
        confirmButton.setEnabled(false);
        loadCharger();

        selectDateButton.setOnClickListener(view -> showDatePicker());
        startTimeButton.setOnClickListener(view -> showTimePicker(true));
        endTimeButton.setOnClickListener(view -> showTimePicker(false));
        confirmButton.setOnClickListener(view -> confirmReservation());
        findViewById(R.id.backButton).setOnClickListener(view -> finish());
    }

    // قراءة الشاحن من: stations / {stationId} / chargers / {chargerId}
    private void loadCharger() {
        chargerText.setText("Loading charger...");

        FirebaseFirestore.getInstance()
                .collection("stations").document(stationId)
                .collection("chargers").document(chargerId)
                .get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        chargerText.setText("Charger not found");
                        Toast.makeText(this,
                                "This charger does not exist",
                                Toast.LENGTH_LONG).show();
                        return;
                    }

                    chargerStatus = doc.getString("status");
                    String type = doc.getString("connectorType");

                    chargerText.setText("Charger: " + chargerId
                            + (type != null ? " | " + type : "")
                            + (chargerStatus != null ? " | " + chargerStatus : ""));

                    confirmButton.setEnabled(true);
                })
                .addOnFailureListener(exception -> {
                    chargerText.setText("Could not load charger");
                    Toast.makeText(this,
                            "Failed to load charger: " + exception.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private void showDatePicker() {
        Calendar now = Calendar.getInstance();

        DatePickerDialog dialog = new DatePickerDialog(this,
                (view, year, month, day) -> {
                    selectedDate = String.format(Locale.US,
                            "%04d-%02d-%02d", year, month + 1, day);
                    selectDateButton.setText(selectedDate);
                },
                now.get(Calendar.YEAR),
                now.get(Calendar.MONTH),
                now.get(Calendar.DAY_OF_MONTH));

        dialog.getDatePicker().setMinDate(System.currentTimeMillis() - 1000);
        dialog.show();
    }

    private void showTimePicker(boolean isStart) {
        Calendar now = Calendar.getInstance();

        TimePickerDialog dialog = new TimePickerDialog(this,
                (view, hour, minute) -> {
                    String time = String.format(Locale.US,
                            "%02d:%02d", hour, minute);
                    if (isStart) {
                        selectedStartTime = time;
                        startTimeButton.setText(time);
                    } else {
                        selectedEndTime = time;
                        endTimeButton.setText(time);
                    }
                },
                now.get(Calendar.HOUR_OF_DAY),
                now.get(Calendar.MINUTE),
                true);

        dialog.show();
    }

    private void confirmReservation() {
        // مؤقت: نعرض القيم فقط. التحقق والحفظ في الخطوة الجاية
        Toast.makeText(this,
                stationId + " | " + chargerId + " | " + selectedDate + " | "
                        + selectedStartTime + " - " + selectedEndTime,
                Toast.LENGTH_LONG).show();
    }
}
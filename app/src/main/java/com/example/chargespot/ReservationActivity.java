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
import java.util.Calendar;
import java.util.Locale;

public class ReservationActivity extends AppCompatActivity {

    // مفاتيح البيانات اللي تنتقل بين الشاشات (لازم نتفق عليها مع الفريق)
    public static final String EXTRA_STATION_ID = "stationId";
    public static final String EXTRA_STATION_NAME = "stationName";

    private TextView stationNameText;
    private Button selectDateButton;
    private Button startTimeButton;
    private Button endTimeButton;
    private Button confirmButton;

    private String stationId;
    private String stationName;

    // القيم المختارة، وتبقى null لين يختارها السائق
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
        selectDateButton = findViewById(R.id.selectDateButton);
        startTimeButton = findViewById(R.id.startTimeButton);
        endTimeButton = findViewById(R.id.endTimeButton);
        confirmButton = findViewById(R.id.confirmButton);

        // استقبال بيانات المحطة من الشاشة السابقة
        stationId = getIntent().getStringExtra(EXTRA_STATION_ID);
        stationName = getIntent().getStringExtra(EXTRA_STATION_NAME);

        // قيم مؤقتة للتجربة لين يتربط مع شاشة البحث
        if (stationId == null) {
            stationId = "test_station";
            stationName = "Test Station";
        }
        stationNameText.setText(stationName);

        selectDateButton.setOnClickListener(view -> showDatePicker());
        startTimeButton.setOnClickListener(view -> showTimePicker(true));
        endTimeButton.setOnClickListener(view -> showTimePicker(false));
        confirmButton.setOnClickListener(view -> confirmReservation());
        findViewById(R.id.backButton).setOnClickListener(view -> finish());
    }

    private void showDatePicker() {
        Calendar now = Calendar.getInstance();

        DatePickerDialog dialog = new DatePickerDialog(this,
                (view, year, month, day) -> {
                    // month يبدأ من 0 في أندرويد، لذلك نضيف 1
                    selectedDate = String.format(Locale.US,
                            "%04d-%02d-%02d", year, month + 1, day);
                    selectDateButton.setText(selectedDate);
                },
                now.get(Calendar.YEAR),
                now.get(Calendar.MONTH),
                now.get(Calendar.DAY_OF_MONTH));

        // منع اختيار تاريخ في الماضي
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
                true); // true = نظام 24 ساعة

        dialog.show();
    }

    private void confirmReservation() {
        // مؤقت: نعرض القيم بس. التحقق والحفظ في Firestore في الخطوة الجاية
        Toast.makeText(this,
                stationName + " | " + selectedDate + " | "
                        + selectedStartTime + " - " + selectedEndTime,
                Toast.LENGTH_LONG).show();
    }
}

package com.example.chargespot;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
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
import androidx.appcompat.app.AlertDialog;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import java.util.HashMap;
import java.util.Map;

import com.google.firebase.auth.FirebaseAuth;
import android.content.Intent;
public class ReservationActivity extends AppCompatActivity {

    // مفاتيح البيانات اللي تنتقل بين الشاشات (لازم تطابق ما ترسله الشاشة السابقة)
    public static final String EXTRA_STATION_ID = "stationId";
    public static final String EXTRA_STATION_NAME = "stationName";
    public static final String EXTRA_CHARGER_ID = "chargerId";
    public static final String EXTRA_RESERVATION_ID = "reservationId";
    public static final String EXTRA_DATE = "date";
    public static final String EXTRA_START_TIME = "startTime";
    public static final String EXTRA_END_TIME = "endTime";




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
    private String reservationId;      // null = new reservation, otherwise edit mode
    private String originalDate;
    private String originalStartTime;
    private String originalEndTime;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            Intent intent = new Intent(ReservationActivity.this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
            return;
        }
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

        if (stationId == null || chargerId == null) {
            Toast.makeText(this, "No charger selected", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        stationNameText.setText(stationName != null ? stationName : "Station");
        reservationId = getIntent().getStringExtra(EXTRA_RESERVATION_ID);
        if (reservationId != null) {
            originalDate = getIntent().getStringExtra(EXTRA_DATE);
            originalStartTime = getIntent().getStringExtra(EXTRA_START_TIME);
            originalEndTime = getIntent().getStringExtra(EXTRA_END_TIME);

            selectedDate = originalDate;
            selectedStartTime = originalStartTime;
            selectedEndTime = originalEndTime;

            selectDateButton.setText(selectedDate);
            startTimeButton.setText(selectedStartTime);
            endTimeButton.setText(selectedEndTime);
            confirmButton.setText("Save Changes");
        }
        // نعطّل زر التأكيد الى ان يتحمّل الشاحن من Firestore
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

        // 1) حقول ناقصة
        if (selectedDate == null || selectedStartTime == null
                || selectedEndTime == null) {
            Toast.makeText(this,
                    "Please select date, start time and end time",
                    Toast.LENGTH_LONG).show();
            return;
        }

        // 2) وقت النهاية لازم يكون بعد البداية (صيغة HH:mm تتقارن كنص)
        if (selectedEndTime.compareTo(selectedStartTime) <= 0) {
            Toast.makeText(this,
                    "End time must be after start time",
                    Toast.LENGTH_LONG).show();
            return;
        }

        // 3) ما نقبل وقت بداية مضى اليوم
        Calendar now = Calendar.getInstance();
        String today = String.format(Locale.US, "%04d-%02d-%02d",
                now.get(Calendar.YEAR),
                now.get(Calendar.MONTH) + 1,
                now.get(Calendar.DAY_OF_MONTH));
        String nowTime = String.format(Locale.US, "%02d:%02d",
                now.get(Calendar.HOUR_OF_DAY),
                now.get(Calendar.MINUTE));

        if (selectedDate.equals(today)
                && selectedStartTime.compareTo(nowTime) < 0) {
            Toast.makeText(this,
                    "Start time cannot be in the past",
                    Toast.LENGTH_LONG).show();
            return;
        }
// Edit mode: nothing changed
        if (reservationId != null
                && selectedDate.equals(originalDate)
                && selectedStartTime.equals(originalStartTime)
                && selectedEndTime.equals(originalEndTime)) {
            Toast.makeText(this, "No changes to save", Toast.LENGTH_SHORT).show();
            return;
        }
        // 4) الشاحن خارج الخدمة
        if ("out_of_service".equals(chargerStatus)) {
            Toast.makeText(this,
                    "This charger is out of service",
                    Toast.LENGTH_LONG).show();
            return;
        }

        // 5) السائق لازم يكون مسجّل دخوله
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            Toast.makeText(this,
                    "Please log in to reserve a charger",
                    Toast.LENGTH_LONG).show();
            return;
        }

        // مؤقت: التحقق نجح. فحص التعارض والحفظ في الخطوة الجاية
        if (reservationId != null) {
            recheckAndUpdate(user.getUid());
        } else {
            checkOverlapAndSave(user.getUid());
        }
    }
    // الخطوة 8: نقرأ حجوزات نفس الشاحن في نفس اليوم ونتأكد ما فيه تداخل
    private void checkOverlapAndSave(String driverId) {
        confirmButton.setEnabled(false);
        confirmButton.setText(reservationId != null ? "Saving..." : "Reserving...");

        FirebaseFirestore db = FirebaseFirestore.getInstance();

        db.collection("reservations")
                .whereEqualTo("stationId", stationId)
                .whereEqualTo("chargerId", chargerId)
                .whereEqualTo("date", selectedDate)
                .get()
                .addOnSuccessListener(snapshot -> {
                    for (QueryDocumentSnapshot doc : snapshot) {
                        // Edit mode: the reservation being modified does not overlap itself
                        if (doc.getId().equals(reservationId)) {
                            continue;
                        }
                        String status = doc.getString("status");
                        // الحجوزات الملغية أو المنتهية ما تمنع حجزاً جديداً
                        if ("Cancelled".equals(status) || "Expired".equals(status)) {
                            continue;
                        }

                        String start = doc.getString("startTime");
                        String end = doc.getString("endTime");
                        if (start == null || end == null) {
                            continue;
                        }

                        // تداخل: بداية الموجود قبل نهاية الجديد، ونهايته بعد بداية الجديد
                        if (start.compareTo(selectedEndTime) < 0
                                && end.compareTo(selectedStartTime) > 0) {
                            resetConfirmButton();
                            Toast.makeText(this,
                                    "This time slot is not available, please choose another time",
                                    Toast.LENGTH_LONG).show();
                            return;
                        }
                    }

                    // ما فيه تداخل: نحفظ الحجز
                    if (reservationId != null) {
                        updateReservation(db);
                    } else {
                        saveReservation(db, driverId);
                    }
                })
                .addOnFailureListener(exception -> {
                    resetConfirmButton();
                    Toast.makeText(this,
                            "Could not check availability: " + exception.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    // الخطوة 9: حفظ الحجز كمستند جديد في reservations
    private void saveReservation(FirebaseFirestore db, String driverId) {
        Map<String, Object> reservation = new HashMap<>();
        reservation.put("driverId", driverId);
        reservation.put("stationId", stationId);
        reservation.put("chargerId", chargerId);
        reservation.put("date", selectedDate);
        reservation.put("startTime", selectedStartTime);
        reservation.put("endTime", selectedEndTime);
        reservation.put("status", "Reserved");
        reservation.put("createdAt", Timestamp.now());

        db.collection("reservations")
                .add(reservation)
                .addOnSuccessListener(ref -> showConfirmation(ref.getId()))
                .addOnFailureListener(exception -> {
                    resetConfirmButton();
                    Toast.makeText(this,
                            "Reservation failed: " + exception.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }
    // D7.1: re-read the reservation and the charger before saving the changes
    private void recheckAndUpdate(String driverId) {
        confirmButton.setEnabled(false);
        confirmButton.setText("Saving...");

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.collection("reservations").document(reservationId).get()
                .addOnSuccessListener(reservationDoc -> {
                    if (!reservationDoc.exists()
                            || !"Reserved".equals(reservationDoc.getString("status"))) {
                        Toast.makeText(this,
                                "This reservation can no longer be modified",
                                Toast.LENGTH_LONG).show();
                        finish();
                        return;
                    }

                    db.collection("stations").document(stationId)
                            .collection("chargers").document(chargerId)
                            .get()
                            .addOnSuccessListener(chargerDoc -> {
                                chargerStatus = chargerDoc.getString("status");
                                if ("out_of_service".equals(chargerStatus)) {
                                    resetConfirmButton();
                                    Toast.makeText(this,
                                            "This charger is out of service",
                                            Toast.LENGTH_LONG).show();
                                    return;
                                }
                                checkOverlapAndSave(driverId);
                            })
                            .addOnFailureListener(exception -> {
                                resetConfirmButton();
                                Toast.makeText(this,
                                        "Could not check charger: " + exception.getMessage(),
                                        Toast.LENGTH_LONG).show();
                            });
                })
                .addOnFailureListener(exception -> {
                    resetConfirmButton();
                    Toast.makeText(this,
                            "Could not check reservation: " + exception.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    // D7.1: update only date, startTime and endTime (status and other fields stay as they are)
    private void updateReservation(FirebaseFirestore db) {
        db.collection("reservations").document(reservationId)
                .update("date", selectedDate,
                        "startTime", selectedStartTime,
                        "endTime", selectedEndTime)
                .addOnSuccessListener(unused -> {
                    Toast.makeText(this,
                            "Reservation updated successfully",
                            Toast.LENGTH_LONG).show();
                    finish();
                })
                .addOnFailureListener(exception -> {
                    resetConfirmButton();
                    Toast.makeText(this,
                            "Update failed: " + exception.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }
    // الخطوة 10: رسالة التأكيد
    private void showConfirmation(String reservationId) {
        new AlertDialog.Builder(this)
                .setTitle("Reservation Confirmed")
                .setMessage("Reservation ID: " + reservationId
                        + "\nCharger: " + chargerId
                        + "\nDate: " + selectedDate
                        + "\nTime: " + selectedStartTime + " - " + selectedEndTime)
                .setCancelable(false)
                .setPositiveButton("OK", (dialog, which) -> finish())
                .show();
    }

    private void resetConfirmButton() {
        confirmButton.setEnabled(true);
        confirmButton.setText(reservationId != null ? "Save Changes" : "Confirm Reservation");
    }
}
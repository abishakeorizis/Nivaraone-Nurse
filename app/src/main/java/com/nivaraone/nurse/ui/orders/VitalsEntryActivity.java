package com.nivaraone.nurse.ui.orders;

import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.nivaraone.nurse.databinding.ActivityVitalsEntryBinding;
import com.nivaraone.nurse.utils.Constants;

import java.util.HashMap;
import java.util.Map;

public class VitalsEntryActivity extends AppCompatActivity {

    private ActivityVitalsEntryBinding binding;
    private FirebaseFirestore db;
    private String orderId;
    private String selectedShiftDate;
    private int selectedDayNumber;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityVitalsEntryBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        db = FirebaseFirestore.getInstance();
        orderId = getIntent().getStringExtra(Constants.EXTRA_ORDER_ID);
        selectedShiftDate = getIntent().getStringExtra("EXTRA_SHIFT_DATE");
        selectedDayNumber = getIntent().getIntExtra("EXTRA_DAY_NUMBER", 0);

        int defaultStatusBarHeight = getStatusBarHeight();
        binding.toolbar.setPadding(
                binding.toolbar.getPaddingLeft(),
                defaultStatusBarHeight,
                binding.toolbar.getPaddingRight(),
                binding.toolbar.getPaddingBottom()
        );

        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(binding.toolbar, (v, insets) -> {
            androidx.core.graphics.Insets statusBarInsets = insets.getInsets(
                    androidx.core.view.WindowInsetsCompat.Type.statusBars());
            int topPadding = Math.max(defaultStatusBarHeight, statusBarInsets.top);
            v.setPadding(v.getPaddingLeft(), topPadding, v.getPaddingRight(), v.getPaddingBottom());
            return insets;
        });

        setSupportActionBar(binding.toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        if (orderId == null) {
            Toast.makeText(this, "Order not found", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        loadExistingVitals();

        binding.btnSaveVitals.setOnClickListener(v -> saveVitals());
    }

    private void loadExistingVitals() {
        db.collection(Constants.COLLECTION_ORDERS)
                .document(orderId)
                .collection("vitals")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .get()
                .addOnSuccessListener(query -> {
                    if (query != null && !query.isEmpty()) {
                        com.google.firebase.firestore.DocumentSnapshot targetDoc = null;
                        if (selectedShiftDate != null && !selectedShiftDate.isEmpty()) {
                            for (com.google.firebase.firestore.DocumentSnapshot doc : query.getDocuments()) {
                                if (selectedShiftDate.equals(doc.getString("shiftDate"))) {
                                    targetDoc = doc;
                                    break;
                                }
                            }
                        }

                        if (targetDoc != null) {
                            binding.etBP.setText(targetDoc.getString("bp"));
                            binding.etPulse.setText(targetDoc.getString("pulse"));
                            binding.etTemp.setText(targetDoc.getString("temp"));
                            binding.etSpO2.setText(targetDoc.getString("spo2"));
                            binding.etRespRate.setText(targetDoc.getString("respRate"));
                            binding.etSugar.setText(targetDoc.getString("sugar"));
                            binding.etWeight.setText(targetDoc.getString("weight"));
                            binding.etVitalNotes.setText(targetDoc.getString("notes"));
                        }
                    }
                });
    }

    private void saveVitals() {
        String bp = binding.etBP.getText().toString().trim();
        String pulse = binding.etPulse.getText().toString().trim();
        String temp = binding.etTemp.getText().toString().trim();
        String spo2 = binding.etSpO2.getText().toString().trim();
        String respRate = binding.etRespRate.getText().toString().trim();
        String sugar = binding.etSugar.getText().toString().trim();
        String weight = binding.etWeight.getText().toString().trim();
        String notes = binding.etVitalNotes.getText().toString().trim();

        if (bp.isEmpty() && pulse.isEmpty() && temp.isEmpty() && spo2.isEmpty() && respRate.isEmpty() && sugar.isEmpty() && weight.isEmpty()) {
            Toast.makeText(this, "Please enter at least one vital sign", Toast.LENGTH_SHORT).show();
            return;
        }

        binding.btnSaveVitals.setEnabled(false);
        binding.btnSaveVitals.setText("SAVING...");

        Map<String, Object> vitals = new HashMap<>();
        vitals.put("bp", bp);
        vitals.put("pulse", pulse);
        vitals.put("temp", temp);
        vitals.put("spo2", spo2);
        vitals.put("respRate", respRate);
        vitals.put("sugar", sugar);
        vitals.put("weight", weight);
        vitals.put("notes", notes);
        vitals.put("timestamp", Timestamp.now());
        if (selectedShiftDate != null && !selectedShiftDate.isEmpty()) {
            vitals.put("shiftDate", selectedShiftDate);
        }
        if (selectedDayNumber > 0) {
            vitals.put("dayNumber", selectedDayNumber);
        }

        com.nivaraone.nurse.utils.SessionManager session = new com.nivaraone.nurse.utils.SessionManager(this);
        String nurseName = session.getNurseName();
        String nurseId = session.getNurseId();
        if (nurseName != null && !nurseName.isEmpty()) {
            vitals.put("nurseName", nurseName);
        }
        if (nurseId != null && !nurseId.isEmpty()) {
            vitals.put("nurseId", nurseId);
        }

        db.collection(Constants.COLLECTION_ORDERS)
                .document(orderId)
                .collection("vitals")
                .add(vitals)
                .addOnSuccessListener(doc -> {
                    Toast.makeText(this, "Vitals saved successfully!", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e -> {
                    binding.btnSaveVitals.setEnabled(true);
                    binding.btnSaveVitals.setText("SAVE VITALS");
                    Toast.makeText(this, "Failed to save vitals", Toast.LENGTH_SHORT).show();
                });
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    private int getStatusBarHeight() {
        int result = 0;
        int resourceId = getResources().getIdentifier("status_bar_height", "dimen", "android");
        if (resourceId > 0) {
            result = getResources().getDimensionPixelSize(resourceId);
        }
        if (result <= 0) {
            result = (int) (32 * getResources().getDisplayMetrics().density);
        }
        return result;
    }
}

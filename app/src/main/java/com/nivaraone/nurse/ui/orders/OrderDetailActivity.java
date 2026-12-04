package com.nivaraone.nurse.ui.orders;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.nivaraone.nurse.R;
import com.nivaraone.nurse.databinding.ActivityOrderDetailBinding;
import android.graphics.Color;
import com.nivaraone.nurse.model.MedicationItem;
import com.nivaraone.nurse.model.Order;
import com.nivaraone.nurse.model.TimelineEvent;
import com.nivaraone.nurse.service.LocationTrackingService;
import com.nivaraone.nurse.utils.Constants;
import com.nivaraone.nurse.utils.DateTimeUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class OrderDetailActivity extends AppCompatActivity {

    private ActivityOrderDetailBinding binding;
    private FirebaseFirestore db;
    private String orderId;
    private Order currentOrder;
    private TimelineAdapter timelineAdapter;
    private ListenerRegistration timelineListener;
    private MedicationNotesAdapter medicationNotesAdapter;
    private DailyRosterAdapter dailyRosterAdapter;
    private String activeMedicationTab = "normal";

    private String selectedShiftDate;
    private int selectedDayNumber;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityOrderDetailBinding.inflate(getLayoutInflater());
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

        if (orderId != null) {
            setupMedicationNotes();
            setupDailyRoster();
            loadOrderDetails();
            setupTimeline();
        } else {
            Toast.makeText(this, "Order not found", Toast.LENGTH_SHORT).show();
            finish();
        }

        binding.btnCallPatient.setOnClickListener(v -> callPatient());
        binding.btnNavigate.setOnClickListener(v -> openNavigation());

        binding.btnStartVisit.setText("Swipe to Start Care »");
        binding.btnStartVisit.setTrackColor(getColor(R.color.primary_blue));
        binding.btnStartVisit.setOnSwipeCompleteListener(() -> {
            com.nivaraone.nurse.utils.SessionManager sess = new com.nivaraone.nurse.utils.SessionManager(this);
            if (!sess.isOnDuty()) {
                binding.btnStartVisit.reset();
                showMandatoryTurnOnDutyDialog();
            } else {
                updateOrderStatus(Constants.STATUS_IN_PROGRESS);
            }
        });

        binding.btnReachedLocation.setText("Swipe when Reached »");
        binding.btnReachedLocation.setTrackColor(Color.parseColor("#1D5FD6"));
        binding.btnReachedLocation.setOnSwipeCompleteListener(() -> handleReachedLocation());

        binding.btnCompleteVisit.setText("Swipe to Complete Visit »");
        binding.btnCompleteVisit.setTrackColor(getColor(R.color.primary_blue_dark));
        binding.btnCompleteVisit.setOnSwipeCompleteListener(() -> {
            binding.btnCompleteVisit.reset();
            confirmComplete();
        });
        binding.btnCancelOrder.setOnClickListener(v -> confirmCancel());
        binding.cardPatientInfoTile.setOnClickListener(v -> showPatientDetailsWindow());
        binding.cardDailyRoster.setOnClickListener(v -> showDailyRosterWindow());
        binding.cardClinicalNotes.setOnClickListener(v -> showEditClinicalNotesDialog());
        binding.cardMedicationNotes.setOnClickListener(v -> showMedicationNotesWindow());
        binding.cardTimeline.setOnClickListener(v -> showHealthTimelineWindow());
        binding.cardVitals.setOnClickListener(v -> {
            Intent intent = new Intent(this, VitalsEntryActivity.class);
            intent.putExtra(Constants.EXTRA_ORDER_ID, orderId);
            if (selectedShiftDate != null && !selectedShiftDate.isEmpty()) {
                intent.putExtra("EXTRA_SHIFT_DATE", selectedShiftDate);
            }
            if (selectedDayNumber > 0) {
                intent.putExtra("EXTRA_DAY_NUMBER", selectedDayNumber);
            }
            startActivity(intent);
        });

        loadLatestVitals();
    }

    private AlertDialog mandatoryDutyDialog;

    private void showMandatoryTurnOnDutyDialog() {
        if (isFinishing() || isDestroyed()) return;
        if (mandatoryDutyDialog != null && mandatoryDutyDialog.isShowing()) return;

        View dialogView = getLayoutInflater().inflate(R.layout.dialog_turn_on_duty, null);

        mandatoryDutyDialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .setCancelable(false)
                .create();

        if (mandatoryDutyDialog.getWindow() != null) {
            mandatoryDutyDialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        com.google.android.material.button.MaterialButton btnOnDuty =
                dialogView.findViewById(R.id.btnOnDuty);

        btnOnDuty.setOnClickListener(v -> {
            mandatoryDutyDialog.dismiss();
            autoTurnOnDuty();
            Toast.makeText(this, "ON DUTY activated! You can now continue.", Toast.LENGTH_SHORT).show();
            populateUI();
        });

        mandatoryDutyDialog.show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        com.nivaraone.nurse.utils.SessionManager session = new com.nivaraone.nurse.utils.SessionManager(this);
        if (!session.isOnDuty() && !isTodayShiftCompleted()) {
            showMandatoryTurnOnDutyDialog();
        }
    }

    private String extractDocumentDate(DocumentSnapshot doc) {
        if (doc == null) return "";
        String sDate = doc.getString("shiftDate");
        if (sDate != null && !sDate.trim().isEmpty()) {
            return sDate.trim();
        }

        Timestamp ts = doc.getTimestamp("timestamp");
        if (ts != null) {
            java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault());
            return sdf.format(ts.toDate());
        }

        return "";
    }

    private void resetVitalsUI() {
        if (binding == null) return;
        binding.tvBPValue.setText("--");
        binding.tvPulseValue.setText("--");
        binding.tvTempValue.setText("--");
        binding.tvSpO2Value.setText("--");
        binding.tvRespRateValue.setText("--");
        binding.tvSugarValue.setText("--");
        binding.tvWeightValue.setText("--");
        binding.layoutVitalNotes.setVisibility(View.GONE);
        binding.tvVitalLastUpdate.setText("Not recorded for this shift");
    }

    private void loadLatestVitals() {
        if (orderId == null) return;

        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault());
        String targetDate = (selectedShiftDate != null && !selectedShiftDate.isEmpty())
                ? selectedShiftDate
                : sdf.format(new java.util.Date());

        db.collection(Constants.COLLECTION_ORDERS)
                .document(orderId)
                .collection("vitals")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null || snapshots == null || snapshots.isEmpty()) {
                        resetVitalsUI();
                        return;
                    }

                    DocumentSnapshot targetDoc = null;
                    for (DocumentSnapshot doc : snapshots.getDocuments()) {
                        String docDate = extractDocumentDate(doc);
                        if (targetDate.equals(docDate)) {
                            targetDoc = doc;
                            break;
                        }
                    }

                    if (targetDoc == null) {
                        resetVitalsUI();
                        return;
                    }

                    binding.tvBPValue.setText(targetDoc.getString("bp") != null ? targetDoc.getString("bp") : "--");
                    binding.tvPulseValue.setText(targetDoc.getString("pulse") != null ? targetDoc.getString("pulse") : "--");
                    binding.tvTempValue.setText(targetDoc.getString("temp") != null ? targetDoc.getString("temp") : "--");
                    binding.tvSpO2Value.setText(targetDoc.getString("spo2") != null ? targetDoc.getString("spo2") : "--");
                    binding.tvRespRateValue.setText(targetDoc.getString("respRate") != null ? targetDoc.getString("respRate") : "--");
                    binding.tvSugarValue.setText(targetDoc.getString("sugar") != null ? targetDoc.getString("sugar") : "--");
                    binding.tvWeightValue.setText(targetDoc.getString("weight") != null ? targetDoc.getString("weight") : "--");

                    String notes = targetDoc.getString("notes");
                    if (notes != null && !notes.isEmpty()) {
                        binding.layoutVitalNotes.setVisibility(View.VISIBLE);
                        binding.tvVitalNotesValue.setText(notes);
                    } else {
                        binding.layoutVitalNotes.setVisibility(View.GONE);
                    }

                    Timestamp ts = targetDoc.getTimestamp("timestamp");
                    if (ts != null) {
                        binding.tvVitalLastUpdate.setText("Last updated: " + DateTimeUtils.formatDateTime(ts));
                    }
                });
    }

    private void setupTimeline() {
        timelineAdapter = new TimelineAdapter();
        binding.rvTimeline.setLayoutManager(new androidx.recyclerview.widget.LinearLayoutManager(this));
        binding.rvTimeline.setAdapter(timelineAdapter);

        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault());
        String targetDate = (selectedShiftDate != null && !selectedShiftDate.isEmpty())
                ? selectedShiftDate
                : sdf.format(new java.util.Date());

        timelineListener = db.collection(Constants.COLLECTION_ORDERS)
                .document(orderId)
                .collection("timeline")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null || snapshots == null) return;

                    List<TimelineEvent> events = new ArrayList<>();
                    for (com.google.firebase.firestore.DocumentSnapshot doc : snapshots.getDocuments()) {
                        String docDate = extractDocumentDate(doc);
                        if (!targetDate.equals(docDate)) {
                            continue;
                        }

                        TimelineEvent event = doc.toObject(TimelineEvent.class);
                        if (event != null) events.add(event);
                    }

                    timelineAdapter.setEvents(events);
                    binding.tvEmptyTimeline.setVisibility(events.isEmpty() ? View.VISIBLE : View.GONE);
                    if (events.isEmpty()) {
                        binding.tvEmptyTimeline.setText("No events logged for " + targetDate);
                    }
                });
    }

    private void showHealthTimelineWindow() {
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_health_timeline_window, null);

        com.google.android.material.bottomsheet.BottomSheetDialog sheetDialog =
                new com.google.android.material.bottomsheet.BottomSheetDialog(this);
        sheetDialog.setContentView(dialogView);

        androidx.recyclerview.widget.RecyclerView rvSheet = dialogView.findViewById(R.id.rvTimelineSheet);
        android.widget.TextView tvEmpty = dialogView.findViewById(R.id.tvEmptyTimelineSheet);
        android.widget.TextView tvSubtitle = dialogView.findViewById(R.id.tvTimelineSheetSubtitle);

        TimelineAdapter sheetAdapter = new TimelineAdapter();
        rvSheet.setLayoutManager(new androidx.recyclerview.widget.LinearLayoutManager(this));
        rvSheet.setAdapter(sheetAdapter);

        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault());
        String targetDate = (selectedShiftDate != null && !selectedShiftDate.isEmpty())
                ? selectedShiftDate
                : sdf.format(new java.util.Date());

        if (tvSubtitle != null) {
            tvSubtitle.setText("Logged care events for " + targetDate);
        }

        db.collection(Constants.COLLECTION_ORDERS)
                .document(orderId)
                .collection("timeline")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null || snapshots == null) return;

                    List<TimelineEvent> events = new ArrayList<>();
                    for (com.google.firebase.firestore.DocumentSnapshot doc : snapshots.getDocuments()) {
                        String docDate = extractDocumentDate(doc);
                        if (!targetDate.equals(docDate)) {
                            continue;
                        }

                        TimelineEvent event = doc.toObject(TimelineEvent.class);
                        if (event != null) events.add(event);
                    }

                    sheetAdapter.setEvents(events);
                    rvSheet.setVisibility(events.isEmpty() ? View.GONE : View.VISIBLE);
                    if (tvEmpty != null) {
                        tvEmpty.setVisibility(events.isEmpty() ? View.VISIBLE : View.GONE);
                        if (events.isEmpty()) {
                            tvEmpty.setText("No health events logged for " + targetDate + " yet.");
                        }
                    }
                });

        View btnLogNew = dialogView.findViewById(R.id.btnLogNewEventSheet);
        if (btnLogNew != null) {
            btnLogNew.setOnClickListener(v -> {
                sheetDialog.dismiss();
                showAddTimelineDialog();
            });
        }

        View btnClose = dialogView.findViewById(R.id.btnCloseTimelineWindow);
        View btnDone = dialogView.findViewById(R.id.btnDoneTimelineWindow);

        if (btnClose != null) btnClose.setOnClickListener(v -> sheetDialog.dismiss());
        if (btnDone != null) btnDone.setOnClickListener(v -> sheetDialog.dismiss());

        sheetDialog.show();
    }

    private boolean isSpecialTabSelected = false;

    private void showPatientDetailsWindow() {
        if (currentOrder == null) return;
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_patient_details_sheet, null);

        com.google.android.material.bottomsheet.BottomSheetDialog sheetDialog =
                new com.google.android.material.bottomsheet.BottomSheetDialog(this);
        sheetDialog.setContentView(dialogView);

        android.widget.TextView tvInitial = dialogView.findViewById(R.id.tvSheetPatientInitial);
        android.widget.TextView tvName = dialogView.findViewById(R.id.tvSheetPatientName);
        android.widget.TextView tvAge = dialogView.findViewById(R.id.tvSheetPatientAge);
        android.widget.TextView tvPhone = dialogView.findViewById(R.id.tvSheetPatientPhone);
        android.widget.TextView tvService = dialogView.findViewById(R.id.tvSheetServiceType);
        android.widget.TextView tvScheduled = dialogView.findViewById(R.id.tvSheetScheduledTime);
        android.widget.TextView tvNotes = dialogView.findViewById(R.id.tvSheetNotes);
        View btnCall = dialogView.findViewById(R.id.btnSheetCallPatient);

        String pName = currentOrder.getPatientName();
        if (pName != null && !pName.isEmpty()) {
            if (tvInitial != null) tvInitial.setText(pName.substring(0, 1).toUpperCase());
            if (tvName != null) tvName.setText(pName);
        }

        if (tvAge != null) {
            String ageStr = currentOrder.getPatientAge() != null && !currentOrder.getPatientAge().isEmpty() ? currentOrder.getPatientAge() + " yrs" : "";
            String genderStr = currentOrder.getPatientGender() != null ? currentOrder.getPatientGender() : "";
            String ageGender = (!ageStr.isEmpty() && !genderStr.isEmpty()) ? ageStr + " • " + genderStr : ageStr + genderStr;
            tvAge.setText(ageGender.isEmpty() ? "Patient Info" : ageGender);
        }

        if (tvPhone != null) {
            boolean isCompleted = Constants.STATUS_COMPLETED.equalsIgnoreCase(currentOrder.getStatus());
            tvPhone.setText(isCompleted ? "••••••••••" : currentOrder.getPatientPhone());
        }

        if (tvService != null) tvService.setText(currentOrder.getServiceName());
        if (tvScheduled != null) {
            tvScheduled.setText(currentOrder.getScheduledTime() != null ? com.nivaraone.nurse.utils.DateTimeUtils.formatDateTime(currentOrder.getScheduledTime()) : "Scheduled Visit");
        }

        if (tvNotes != null) {
            tvNotes.setText(currentOrder.getNotes() != null && !currentOrder.getNotes().isEmpty() ? currentOrder.getNotes() : "No special instructions");
        }

        if (btnCall != null) {
            btnCall.setOnClickListener(v -> {
                boolean isCompleted = Constants.STATUS_COMPLETED.equalsIgnoreCase(currentOrder.getStatus());
                if (isCompleted) {
                    Toast.makeText(this, "Phone calling disabled for completed visits", Toast.LENGTH_SHORT).show();
                    return;
                }
                Intent intent = new Intent(Intent.ACTION_DIAL);
                intent.setData(Uri.parse("tel:" + currentOrder.getPatientPhone()));
                startActivity(intent);
            });
        }

        View btnClose = dialogView.findViewById(R.id.btnClosePatientSheet);
        View btnDone = dialogView.findViewById(R.id.btnDonePatientSheet);

        if (btnClose != null) btnClose.setOnClickListener(v -> sheetDialog.dismiss());
        if (btnDone != null) btnDone.setOnClickListener(v -> sheetDialog.dismiss());

        sheetDialog.show();
    }

    private void showDailyRosterWindow() {
        if (currentOrder == null) return;
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_daily_roster_sheet, null);

        com.google.android.material.bottomsheet.BottomSheetDialog sheetDialog =
                new com.google.android.material.bottomsheet.BottomSheetDialog(this);
        sheetDialog.setContentView(dialogView);

        androidx.recyclerview.widget.RecyclerView rvSheet = dialogView.findViewById(R.id.rvSheetDailyRoster);
        rvSheet.setLayoutManager(new androidx.recyclerview.widget.LinearLayoutManager(this));

        DailyRosterAdapter adapter = new DailyRosterAdapter();
        adapter.setItems(currentOrder.getDailySchedule());
        rvSheet.setAdapter(adapter);

        View btnClose = dialogView.findViewById(R.id.btnCloseRosterSheet);
        View btnDone = dialogView.findViewById(R.id.btnDoneRosterSheet);

        if (btnClose != null) btnClose.setOnClickListener(v -> sheetDialog.dismiss());
        if (btnDone != null) btnDone.setOnClickListener(v -> sheetDialog.dismiss());

        sheetDialog.show();
    }

    private void showMedicationNotesWindow() {
        if (currentOrder == null) return;
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_medication_notes_sheet, null);

        com.google.android.material.bottomsheet.BottomSheetDialog sheetDialog =
                new com.google.android.material.bottomsheet.BottomSheetDialog(this);
        sheetDialog.setContentView(dialogView);

        androidx.recyclerview.widget.RecyclerView rvSheet = dialogView.findViewById(R.id.rvSheetMedicationNotes);
        android.widget.TextView tvEmpty = dialogView.findViewById(R.id.tvSheetEmptyMedicationNotes);
        View layoutGeneral = dialogView.findViewById(R.id.layoutSheetGeneralMedicationNotes);
        android.widget.TextView tvGeneral = dialogView.findViewById(R.id.tvSheetGeneralMedicationNotes);

        com.google.android.material.button.MaterialButton btnTabNormal = dialogView.findViewById(R.id.btnSheetTabNormalMedication);
        com.google.android.material.button.MaterialButton btnTabSpecial = dialogView.findViewById(R.id.btnSheetTabSpecialMedication);

        rvSheet.setLayoutManager(new androidx.recyclerview.widget.LinearLayoutManager(this));
        MedicationNotesAdapter sheetAdapter = new MedicationNotesAdapter();
        rvSheet.setAdapter(sheetAdapter);

        if (currentOrder.getGeneralMedicationNotes() != null && !currentOrder.getGeneralMedicationNotes().trim().isEmpty()) {
            if (layoutGeneral != null) layoutGeneral.setVisibility(View.VISIBLE);
            if (tvGeneral != null) tvGeneral.setText(currentOrder.getGeneralMedicationNotes().trim());
        } else {
            if (layoutGeneral != null) layoutGeneral.setVisibility(View.GONE);
        }

        Runnable updateMedicationTabUI = () -> {
            List<MedicationItem> allList = currentOrder.getParsedMedicationNotes();
            List<MedicationItem> filteredList = new ArrayList<>();

            if (allList != null) {
                for (MedicationItem item : allList) {
                    if (isSpecialTabSelected) {
                        if ("special".equalsIgnoreCase(item.getCategory())) filteredList.add(item);
                    } else {
                        if (!"special".equalsIgnoreCase(item.getCategory())) filteredList.add(item);
                    }
                }
            }

            sheetAdapter.setItems(filteredList);
            rvSheet.setVisibility(filteredList.isEmpty() ? View.GONE : View.VISIBLE);
            if (tvEmpty != null) {
                tvEmpty.setVisibility(filteredList.isEmpty() ? View.VISIBLE : View.GONE);
            }

            if (btnTabNormal != null && btnTabSpecial != null) {
                if (isSpecialTabSelected) {
                    btnTabSpecial.setBackgroundTintList(android.content.res.ColorStateList.valueOf(androidx.core.content.ContextCompat.getColor(this, R.color.primary_blue)));
                    btnTabSpecial.setTextColor(androidx.core.content.ContextCompat.getColor(this, R.color.white));
                    btnTabNormal.setBackgroundTintList(android.content.res.ColorStateList.valueOf(androidx.core.content.ContextCompat.getColor(this, R.color.white)));
                    btnTabNormal.setTextColor(androidx.core.content.ContextCompat.getColor(this, R.color.primary_blue));
                } else {
                    btnTabNormal.setBackgroundTintList(android.content.res.ColorStateList.valueOf(androidx.core.content.ContextCompat.getColor(this, R.color.primary_blue)));
                    btnTabNormal.setTextColor(androidx.core.content.ContextCompat.getColor(this, R.color.white));
                    btnTabSpecial.setBackgroundTintList(android.content.res.ColorStateList.valueOf(androidx.core.content.ContextCompat.getColor(this, R.color.white)));
                    btnTabSpecial.setTextColor(androidx.core.content.ContextCompat.getColor(this, R.color.primary_blue));
                }
            }
        };

        if (btnTabNormal != null) {
            btnTabNormal.setOnClickListener(v -> {
                isSpecialTabSelected = false;
                updateMedicationTabUI.run();
            });
        }
        if (btnTabSpecial != null) {
            btnTabSpecial.setOnClickListener(v -> {
                isSpecialTabSelected = true;
                updateMedicationTabUI.run();
            });
        }

        updateMedicationTabUI.run();

        View btnClose = dialogView.findViewById(R.id.btnCloseMedicationSheet);
        View btnDone = dialogView.findViewById(R.id.btnDoneMedicationSheet);

        if (btnClose != null) btnClose.setOnClickListener(v -> sheetDialog.dismiss());
        if (btnDone != null) btnDone.setOnClickListener(v -> sheetDialog.dismiss());

        sheetDialog.show();
    }

    private void showAddTimelineDialog() {
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_add_timeline, null);
        com.google.android.material.chip.ChipGroup chipGroup = dialogView.findViewById(R.id.chipGroup);
        com.google.android.material.chip.ChipGroup cgPrescribedMeds = dialogView.findViewById(R.id.cgPrescribedMeds);
        android.widget.TextView tvMedsHeader = dialogView.findViewById(R.id.tvMedsHeader);
        com.google.android.material.textfield.TextInputEditText etCareGivenTime = dialogView.findViewById(R.id.etCareGivenTime);
        android.widget.EditText etDetails = dialogView.findViewById(R.id.etDetails);

        // Set initial care given time to current time
        java.text.SimpleDateFormat timeFormat = new java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault());
        java.util.Calendar cal = java.util.Calendar.getInstance();
        etCareGivenTime.setText(timeFormat.format(cal.getTime()));

        etCareGivenTime.setOnClickListener(v -> {
            int hour = cal.get(java.util.Calendar.HOUR_OF_DAY);
            int minute = cal.get(java.util.Calendar.MINUTE);
            new android.app.TimePickerDialog(this, (view, selectedHour, selectedMinute) -> {
                cal.set(java.util.Calendar.HOUR_OF_DAY, selectedHour);
                cal.set(java.util.Calendar.MINUTE, selectedMinute);
                etCareGivenTime.setText(timeFormat.format(cal.getTime()));
            }, hour, minute, false).show();
        });

        // Populate Prescribed Medications chips
        if (currentOrder != null && currentOrder.getParsedMedicationNotes() != null && !currentOrder.getParsedMedicationNotes().isEmpty()) {
            if (tvMedsHeader != null) tvMedsHeader.setVisibility(View.VISIBLE);
            if (cgPrescribedMeds != null) {
                cgPrescribedMeds.setVisibility(View.VISIBLE);
                cgPrescribedMeds.removeAllViews();

                for (MedicationItem med : currentOrder.getParsedMedicationNotes()) {
                    com.google.android.material.chip.Chip chip = new com.google.android.material.chip.Chip(this);
                    chip.setText(med.getName() + " (" + med.getDosage() + ")");
                    chip.setCheckable(true);
                    chip.setClickable(true);
                    chip.setFocusable(true);

                    chip.setOnCheckedChangeListener((buttonView, isChecked) -> {
                        if (isChecked) {
                            etDetails.setText(med.getName() + " - " + med.getDosage() + (med.getNotes() != null && !med.getNotes().isEmpty() ? " [" + med.getNotes() + "]" : ""));
                            String medType = med.getType() != null ? med.getType().toLowerCase() : "";
                            if (medType.contains("inj")) {
                                chipGroup.check(R.id.chipInjection);
                            } else if (medType.contains("tab") || medType.contains("cap")) {
                                chipGroup.check(R.id.chipTablet);
                            } else {
                                chipGroup.check(R.id.chipCareGiven);
                            }
                        }
                    });
                    cgPrescribedMeds.addView(chip);
                }
            }
        } else {
            if (tvMedsHeader != null) tvMedsHeader.setVisibility(View.GONE);
            if (cgPrescribedMeds != null) cgPrescribedMeds.setVisibility(View.GONE);
        }

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        View btnClose = dialogView.findViewById(R.id.btnCloseDialog);
        View btnCancel = dialogView.findViewById(R.id.btnCancelDialog);
        View btnSave = dialogView.findViewById(R.id.btnSaveEventDialog);

        if (btnClose != null) btnClose.setOnClickListener(v -> dialog.dismiss());
        if (btnCancel != null) btnCancel.setOnClickListener(v -> dialog.dismiss());

        if (btnSave != null) {
            btnSave.setOnClickListener(v -> {
                int selectedId = chipGroup.getCheckedChipId();
                String type = "";
                if (selectedId == R.id.chipFood) type = "Food";
                else if (selectedId == R.id.chipDrink) type = "Drink";
                else if (selectedId == R.id.chipTablet) type = "Tablet";
                else if (selectedId == R.id.chipInjection) type = "Injection";
                else if (selectedId == R.id.chipCareGiven) type = "Care Given";

                String details = etDetails.getText().toString().trim();
                String careGivenTime = etCareGivenTime.getText() != null ? etCareGivenTime.getText().toString().trim() : "";

                if (type.isEmpty() || details.isEmpty()) {
                    Toast.makeText(this, "Please select category and enter details", Toast.LENGTH_SHORT).show();
                    return;
                }

                dialog.dismiss();
                saveTimelineEvent(type, details, careGivenTime);
            });
        }

        dialog.show();
    }

    private void saveTimelineEvent(String type, String details, String careGivenTime) {
        Map<String, Object> event = new HashMap<>();
        event.put("type", type);
        event.put("details", details);
        event.put("careGivenTime", careGivenTime);
        event.put("timestamp", Timestamp.now());
        if (selectedShiftDate != null && !selectedShiftDate.isEmpty()) {
            event.put("shiftDate", selectedShiftDate);
        }
        if (selectedDayNumber > 0) {
            event.put("dayNumber", selectedDayNumber);
        }

        com.nivaraone.nurse.utils.SessionManager session = new com.nivaraone.nurse.utils.SessionManager(this);
        String nurseName = session.getNurseName();
        if (nurseName == null || nurseName.isEmpty()) {
            nurseName = currentOrder != null ? currentOrder.getNurseName() : "";
        }
        String nurseId = session.getNurseId();
        if (nurseId == null || nurseId.isEmpty()) {
            nurseId = currentOrder != null ? currentOrder.getNurseId() : "";
        }
        if (nurseName != null && !nurseName.isEmpty()) {
            event.put("nurseName", nurseName);
        }
        if (nurseId != null && !nurseId.isEmpty()) {
            event.put("nurseId", nurseId);
        }

        db.collection(Constants.COLLECTION_ORDERS)
                .document(orderId)
                .collection("timeline")
                .add(event)
                .addOnSuccessListener(doc -> Toast.makeText(this, "Event logged successfully", Toast.LENGTH_SHORT).show())
                .addOnFailureListener(e -> Toast.makeText(this, "Failed to log event", Toast.LENGTH_SHORT).show());
    }

    private void showEditClinicalNotesDialog() {
        if (currentOrder == null) return;
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_edit_clinical_notes, null);
        android.widget.EditText etDiagnosis = dialogView.findViewById(R.id.etDiagnosis);
        android.widget.EditText etPresentHistory = dialogView.findViewById(R.id.etPresentHistory);
        android.widget.EditText etPastHistory = dialogView.findViewById(R.id.etPastHistory);

        etDiagnosis.setText(currentOrder.getDiagnosis());
        etPresentHistory.setText(currentOrder.getPresentHistory());
        etPastHistory.setText(currentOrder.getPastHistory());

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        View btnClose = dialogView.findViewById(R.id.btnCloseNotesDialog);
        View btnCancel = dialogView.findViewById(R.id.btnCancelNotesDialog);
        View btnSave = dialogView.findViewById(R.id.btnSaveNotesDialog);

        if (btnClose != null) btnClose.setOnClickListener(v -> dialog.dismiss());
        if (btnCancel != null) btnCancel.setOnClickListener(v -> dialog.dismiss());

        if (btnSave != null) {
            btnSave.setOnClickListener(v -> {
                String diagnosis = etDiagnosis.getText().toString().trim();
                String presentHistory = etPresentHistory.getText().toString().trim();
                String pastHistory = etPastHistory.getText().toString().trim();

                dialog.dismiss();
                updateClinicalNotes(diagnosis, presentHistory, pastHistory);
            });
        }

        dialog.show();
    }

    private void updateClinicalNotes(String diagnosis, String presentHistory, String pastHistory) {
        showLoading(true);
        Map<String, Object> update = new HashMap<>();
        update.put("diagnosis", diagnosis);
        update.put("presentHistory", presentHistory);
        update.put("pastHistory", pastHistory);

        db.collection(Constants.COLLECTION_ORDERS)
                .document(orderId)
                .update(update)
                .addOnSuccessListener(aVoid -> {
                    showLoading(false);
                    Toast.makeText(this, "Clinical notes updated", Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> {
                    showLoading(false);
                    Toast.makeText(this, "Failed to update notes", Toast.LENGTH_SHORT).show();
                });
    }

    private void loadOrderDetails() {
        showLoading(true);

        db.collection(Constants.COLLECTION_ORDERS)
                .document(orderId)
                .addSnapshotListener((doc, error) -> {
                    showLoading(false);
                    if (error != null || doc == null || !doc.exists()) return;

                    try {
                        currentOrder = doc.toObject(Order.class);
                        if (currentOrder != null) {
                            currentOrder.setOrderId(doc.getId());
                            populateUI();
                        }
                    } catch (Exception e) {
                        android.util.Log.e("ORDER_DETAIL", "Error parsing order detail: " + doc.getId(), e);
                    }
                });
    }

    private void setupDailyRoster() {
        dailyRosterAdapter = new DailyRosterAdapter();
        binding.rvDailyRoster.setLayoutManager(new androidx.recyclerview.widget.LinearLayoutManager(this));
        binding.rvDailyRoster.setAdapter(dailyRosterAdapter);
    }

    private boolean areAllDailyScheduleDaysCompleted(List<Map<String, Object>> schedule) {
        if (schedule == null || schedule.isEmpty()) return true;
        for (Map<String, Object> day : schedule) {
            String dayStatus = day.get("status") != null ? String.valueOf(day.get("status")) : "";
            if (!"completed".equalsIgnoreCase(dayStatus)) {
                return false;
            }
        }
        return true;
    }

    private void setupMedicationNotes() {
        medicationNotesAdapter = new MedicationNotesAdapter();
        binding.rvMedicationNotes.setLayoutManager(new androidx.recyclerview.widget.LinearLayoutManager(this));
        binding.rvMedicationNotes.setAdapter(medicationNotesAdapter);

        binding.btnTabNormalMedication.setOnClickListener(v -> switchMedicationTab("normal"));
        binding.btnTabSpecialMedication.setOnClickListener(v -> switchMedicationTab("special"));
    }

    private void switchMedicationTab(String category) {
        this.activeMedicationTab = category;
        boolean isNormal = "normal".equalsIgnoreCase(category);

        int activeBg = getResources().getColor(R.color.primary_blue);
        int activeText = getResources().getColor(R.color.white);
        int inactiveText = getResources().getColor(R.color.primary_blue);

        if (isNormal) {
            binding.btnTabNormalMedication.setBackgroundTintList(android.content.res.ColorStateList.valueOf(activeBg));
            binding.btnTabNormalMedication.setTextColor(activeText);
            binding.btnTabNormalMedication.setStrokeWidth(0);

            binding.btnTabSpecialMedication.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.TRANSPARENT));
            binding.btnTabSpecialMedication.setTextColor(inactiveText);
            binding.btnTabSpecialMedication.setStrokeColor(android.content.res.ColorStateList.valueOf(inactiveText));
            binding.btnTabSpecialMedication.setStrokeWidth((int) (1.5 * getResources().getDisplayMetrics().density));
        } else {
            binding.btnTabSpecialMedication.setBackgroundTintList(android.content.res.ColorStateList.valueOf(activeBg));
            binding.btnTabSpecialMedication.setTextColor(activeText);
            binding.btnTabSpecialMedication.setStrokeWidth(0);

            binding.btnTabNormalMedication.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.TRANSPARENT));
            binding.btnTabNormalMedication.setTextColor(inactiveText);
            binding.btnTabNormalMedication.setStrokeColor(android.content.res.ColorStateList.valueOf(inactiveText));
            binding.btnTabNormalMedication.setStrokeWidth((int) (1.5 * getResources().getDisplayMetrics().density));
        }

        populateMedicationNotes();
    }

    private void populateMedicationNotes() {
        if (currentOrder == null) return;

        List<MedicationItem> allItems = currentOrder.getParsedMedicationNotes();
        List<MedicationItem> filteredItems = new ArrayList<>();

        int normalCount = 0;
        int specialCount = 0;

        for (MedicationItem item : allItems) {
            if ("special".equalsIgnoreCase(item.getCategory())) {
                specialCount++;
                if ("special".equalsIgnoreCase(activeMedicationTab)) {
                    filteredItems.add(item);
                }
            } else {
                normalCount++;
                if ("normal".equalsIgnoreCase(activeMedicationTab)) {
                    filteredItems.add(item);
                }
            }
        }

        binding.btnTabNormalMedication.setText("Normal Instruction (" + normalCount + ")");
        binding.btnTabSpecialMedication.setText("Special Instruction (" + specialCount + ")");

        medicationNotesAdapter.setItems(filteredItems);
        binding.tvEmptyMedicationNotes.setVisibility(filteredItems.isEmpty() ? View.VISIBLE : View.GONE);

        String genNotes = currentOrder.getGeneralMedicationNotes();
        if (genNotes != null && !genNotes.trim().isEmpty()) {
            binding.layoutGeneralMedicationNotes.setVisibility(View.VISIBLE);
            binding.tvGeneralMedicationNotes.setText(genNotes);
        } else {
            binding.layoutGeneralMedicationNotes.setVisibility(View.GONE);
        }
    }

    private boolean isTodayShiftCompleted() {
        if (currentOrder == null) return false;
        if (Constants.STATUS_COMPLETED.equalsIgnoreCase(currentOrder.getStatus())) return true;

        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault());
        String targetDate = (selectedShiftDate != null && !selectedShiftDate.isEmpty())
                ? selectedShiftDate
                : sdf.format(new java.util.Date());

        if (currentOrder.getDailySchedule() != null && !currentOrder.getDailySchedule().isEmpty()) {
            for (Map<String, Object> day : currentOrder.getDailySchedule()) {
                String dayDate = day.get("date") != null ? String.valueOf(day.get("date")) : "";
                if (targetDate.equals(dayDate)) {
                    String st = day.get("status") != null ? String.valueOf(day.get("status")) : "";
                    if ("completed".equalsIgnoreCase(st)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private void populateUI() {
        binding.tvOrderId.setText("#" + orderId.substring(0, Math.min(8, orderId.length())).toUpperCase());
        binding.tvPatientName.setText(currentOrder.getPatientName());

        String pName = currentOrder.getPatientName();
        String initial = "P";
        if (pName != null && !pName.trim().isEmpty()) {
            initial = String.valueOf(pName.trim().charAt(0)).toUpperCase();
        }
        if (binding.tvPatientInitial != null) {
            binding.tvPatientInitial.setText(initial);
        }
        if (binding.tvPatientAge != null) {
            binding.tvPatientAge.setText(
                    (currentOrder.getPatientAge() != null ? currentOrder.getPatientAge() : "—")
                    + " / " + (currentOrder.getPatientGender() != null ? currentOrder.getPatientGender() : "—"));
        }

        boolean isCompleted = isTodayShiftCompleted();
        if (isCompleted) {
            binding.tvPatientPhone.setText("•••••••••• (Hidden for Privacy)");
            binding.tvAddress.setText("•••••••••• (Masked for Privacy)");
            binding.tvStatus.setText("COMPLETED");
            binding.tvStatus.setTextColor(getColor(R.color.status_completed));
        } else {
            binding.tvPatientPhone.setText(currentOrder.getPatientPhone() != null ? currentOrder.getPatientPhone() : "—");
            binding.tvAddress.setText(currentOrder.getAddress());

            String status = currentOrder.getStatus();
            binding.tvStatus.setText(status != null ? status.replace("_", " ").toUpperCase() : "—");

            int statusColor;
            switch (status != null ? status : "") {
                case Constants.STATUS_ASSIGNED: statusColor = R.color.status_accepted; break;
                case Constants.STATUS_ACCEPTED: statusColor = R.color.status_accepted; break;
                case Constants.STATUS_IN_PROGRESS: statusColor = R.color.status_in_progress; break;
                case Constants.STATUS_COMPLETED: statusColor = R.color.status_completed; break;
                case Constants.STATUS_CANCELLED: statusColor = R.color.status_cancelled; break;
                default: statusColor = R.color.status_pending; break;
            }
            binding.tvStatus.setTextColor(getColor(statusColor));
        }

        binding.tvServiceType.setText(currentOrder.getServiceType());
        binding.tvScheduledTime.setText(DateTimeUtils.formatDateTime(currentOrder.getScheduledTime()));
        
        // Clinical Notes
        binding.tvDiagnosisValue.setText(currentOrder.getDiagnosis() != null && !currentOrder.getDiagnosis().isEmpty() 
                ? currentOrder.getDiagnosis() : "—");
        binding.tvPresentHistoryValue.setText(currentOrder.getPresentHistory() != null && !currentOrder.getPresentHistory().isEmpty() 
                ? currentOrder.getPresentHistory() : "—");
        binding.tvPastHistoryValue.setText(currentOrder.getPastHistory() != null && !currentOrder.getPastHistory().isEmpty() 
                ? currentOrder.getPastHistory() : "—");

        populateMedicationNotes();

        if (currentOrder.getDailySchedule() != null && !currentOrder.getDailySchedule().isEmpty()) {
            binding.cardDailyRoster.setVisibility(View.VISIBLE);
            dailyRosterAdapter.setItems(currentOrder.getDailySchedule());
        } else {
            binding.cardDailyRoster.setVisibility(View.GONE);
        }

        // If completed, show completion time
        if (Constants.STATUS_COMPLETED.equals(currentOrder.getStatus()) && currentOrder.getCompletedAt() != null) {
            binding.tvScheduledTime.append("\nCompleted: " + DateTimeUtils.formatDateTime(currentOrder.getCompletedAt()));
        }

        // Show diagnosis if available
        if (currentOrder.getDiagnosis() != null && !currentOrder.getDiagnosis().isEmpty()) {
            binding.tvNotes.setText("Diagnosis: " + currentOrder.getDiagnosis() + (currentOrder.getNotes() != null && !currentOrder.getNotes().isEmpty() ? "\n" + currentOrder.getNotes() : ""));
        } else {
            binding.tvNotes.setText(currentOrder.getNotes() != null
                    ? currentOrder.getNotes() : "No additional notes");
        }

        updateActionButtons(currentOrder.getStatus());

        // Show Patient Feedback if available (check per-day rating first, then order-level rating)
        double feedbackRating = currentOrder.getRating();
        String feedbackMsg = currentOrder.getReview();
        boolean hasCompletedOrRatedDay = false;
        if (currentOrder.getDailySchedule() != null && !currentOrder.getDailySchedule().isEmpty()) {
            for (Map<String, Object> day : currentOrder.getDailySchedule()) {
                Object rObj = day.get("rating");
                double dRating = 0;
                if (rObj instanceof Number) {
                    dRating = ((Number) rObj).doubleValue();
                } else if (rObj != null) {
                    try { dRating = Double.parseDouble(rObj.toString()); } catch (Exception ignored) {}
                }
                if (dRating > 0) {
                    feedbackRating = dRating;
                    feedbackMsg = day.get("ratingMsg") != null ? String.valueOf(day.get("ratingMsg")) : "";
                    hasCompletedOrRatedDay = true;
                }
            }
        }

        if ((Constants.STATUS_COMPLETED.equals(currentOrder.getStatus()) || hasCompletedOrRatedDay) && feedbackRating > 0) {
            binding.cardPatientFeedback.setVisibility(View.VISIBLE);
            binding.tvPatientRatingValue.setText(String.valueOf(feedbackRating));
            binding.tvPatientStars.setText(getStarString(feedbackRating));
            
            if (feedbackMsg != null && !feedbackMsg.isEmpty()) {
                binding.tvPatientReviewMsg.setText("\"" + feedbackMsg + "\"");
            } else {
                binding.tvPatientReviewMsg.setText("No message provided");
            }
        } else {
            binding.cardPatientFeedback.setVisibility(View.GONE);
        }
    }

    private String getStarString(double rating) {
        StringBuilder stars = new StringBuilder();
        int fullStars = (int) rating;
        for (int i = 0; i < 5; i++) {
            if (i < fullStars) stars.append("★");
            else stars.append("☆");
        }
        return stars.toString();
    }

    private void updateActionButtons(String status) {
        binding.btnStartVisit.setVisibility(View.GONE);
        binding.btnReachedLocation.setVisibility(View.GONE);
        binding.btnCompleteVisit.setVisibility(View.GONE);
        binding.btnCancelOrder.setVisibility(View.GONE);

        boolean shiftDone = isTodayShiftCompleted();

        if (shiftDone || Constants.STATUS_COMPLETED.equals(status) || Constants.STATUS_CANCELLED.equals(status)) {
            binding.btnCallPatient.setVisibility(View.GONE);
            binding.btnNavigate.setVisibility(View.GONE);

            binding.btnAddTimeline.setVisibility(View.GONE);
            binding.cardClinicalNotes.setOnClickListener(null);
            binding.cardVitals.setOnClickListener(null);

            setFlowStage(3);
            return;
        }

        binding.btnCallPatient.setVisibility(View.VISIBLE);
        binding.btnNavigate.setVisibility(View.VISIBLE);

        binding.btnAddTimeline.setVisibility(View.VISIBLE);
        binding.cardClinicalNotes.setOnClickListener(v -> showEditClinicalNotesDialog());
        binding.cardVitals.setOnClickListener(v -> {
            Intent intent = new Intent(this, VitalsEntryActivity.class);
            intent.putExtra(Constants.EXTRA_ORDER_ID, orderId);
            if (selectedShiftDate != null && !selectedShiftDate.isEmpty()) {
                intent.putExtra("EXTRA_SHIFT_DATE", selectedShiftDate);
            }
            if (selectedDayNumber > 0) {
                intent.putExtra("EXTRA_DAY_NUMBER", selectedDayNumber);
            }
            startActivity(intent);
        });

        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault());
        String todayStr = sdf.format(new java.util.Date());

        boolean isReached = false;
        if (currentOrder != null) {
            if (currentOrder.getDailySchedule() != null && !currentOrder.getDailySchedule().isEmpty()) {
                for (Map<String, Object> day : currentOrder.getDailySchedule()) {
                    String dayDate = day.get("date") != null ? String.valueOf(day.get("date")) : "";
                    if (todayStr.equals(dayDate)) {
                        Object r = day.get("reachedLocation");
                        if (r instanceof Boolean && (Boolean) r) {
                            isReached = true;
                        }
                        break;
                    }
                }
            }
        }

        switch (status) {
            case Constants.STATUS_ASSIGNED:
            case Constants.STATUS_ACCEPTED:
                setFlowStage(1); // Step 1: Basic details only
                binding.btnStartVisit.setVisibility(View.VISIBLE);
                binding.btnCancelOrder.setVisibility(View.VISIBLE);
                break;

            case Constants.STATUS_IN_PROGRESS:
            case "started":
                if (!isReached) {
                    setFlowStage(2); // Step 2: Map & Location details only
                    binding.btnReachedLocation.setVisibility(View.VISIBLE);
                } else {
                    setFlowStage(3); // Step 3: Show all details of patient
                    binding.btnCompleteVisit.setVisibility(View.VISIBLE);
                }
                break;
        }
    }

    private void setFlowStage(int stage) {
        if (stage == 1) {
            // Step 1: Basic details only
            binding.cardDailyRoster.setVisibility(View.GONE);
            binding.cardClinicalNotes.setVisibility(View.GONE);
            binding.cardMedicationNotes.setVisibility(View.GONE);
            binding.cardLocation.setVisibility(View.GONE);
            binding.cardTimeline.setVisibility(View.GONE);
            binding.cardVitals.setVisibility(View.GONE);
        } else if (stage == 2) {
            // Step 2: Map & Location details only
            binding.cardDailyRoster.setVisibility(View.GONE);
            binding.cardClinicalNotes.setVisibility(View.GONE);
            binding.cardMedicationNotes.setVisibility(View.GONE);
            binding.cardLocation.setVisibility(View.VISIBLE);
            binding.cardTimeline.setVisibility(View.GONE);
            binding.cardVitals.setVisibility(View.GONE);
        } else {
            // Step 3: Show ALL details of patient
            if (currentOrder != null && currentOrder.getDailySchedule() != null && !currentOrder.getDailySchedule().isEmpty()) {
                binding.cardDailyRoster.setVisibility(View.VISIBLE);
            } else {
                binding.cardDailyRoster.setVisibility(View.GONE);
            }
            binding.cardClinicalNotes.setVisibility(View.VISIBLE);
            binding.cardMedicationNotes.setVisibility(View.VISIBLE);
            binding.cardLocation.setVisibility(View.VISIBLE);
            binding.cardTimeline.setVisibility(View.VISIBLE);
            binding.cardVitals.setVisibility(View.VISIBLE);
        }
    }

    private void handleReachedLocation() {
        if (currentOrder == null) return;
        showLoading(true);

        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault());
        String todayStr = sdf.format(new java.util.Date());

        Map<String, Object> update = new HashMap<>();

        if (currentOrder.getDailySchedule() != null && !currentOrder.getDailySchedule().isEmpty()) {
            for (Map<String, Object> day : currentOrder.getDailySchedule()) {
                String dayDate = day.get("date") != null ? String.valueOf(day.get("date")) : "";
                if (todayStr.equals(dayDate)) {
                    day.put("reachedLocation", true);
                    day.put("reachedAt", Timestamp.now());
                    break;
                }
            }
            update.put("dailySchedule", currentOrder.getDailySchedule());
        }

        update.put("reachedLocation", true);
        update.put("reachedAt", Timestamp.now());

        db.collection(Constants.COLLECTION_ORDERS)
                .document(orderId)
                .update(update)
                .addOnSuccessListener(unused -> {
                    showLoading(false);
                    Toast.makeText(this, "Location reached! Care details unlocked.", Toast.LENGTH_SHORT).show();
                    populateUI();
                })
                .addOnFailureListener(e -> {
                    showLoading(false);
                    Toast.makeText(this, "Failed to update location status.", Toast.LENGTH_SHORT).show();
                });
    }

    private void autoTurnOnDuty() {
        com.nivaraone.nurse.utils.SessionManager session = new com.nivaraone.nurse.utils.SessionManager(this);
        String nurseId = session.getNurseId();
        if (nurseId == null || nurseId.isEmpty()) return;

        session.setOnDuty(true);

        try {
            Intent intent = new Intent(this, LocationTrackingService.class);
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                startForegroundService(intent);
            } else {
                startService(intent);
            }
        } catch (Exception ignored) {}

        Map<String, Object> nurseUpdate = new HashMap<>();
        nurseUpdate.put("onDuty", true);
        nurseUpdate.put("lastDutyOn", Timestamp.now());
        db.collection(Constants.COLLECTION_NURSES).document(nurseId).update(nurseUpdate);
    }

    public interface LocationResultCallback {
        void onLocationFetched(double lat, double lng, String address);
    }

    private void fetchFreshDeviceLocation(LocationResultCallback callback) {
        if (androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.ACCESS_FINE_LOCATION) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            String fallbackAddress = currentOrder != null && currentOrder.getAddress() != null ? currentOrder.getAddress() : "Current Location";
            double fallbackLat = currentOrder != null ? currentOrder.getLatitude() : 0.0;
            double fallbackLng = currentOrder != null ? currentOrder.getLongitude() : 0.0;
            callback.onLocationFetched(fallbackLat, fallbackLng, fallbackAddress);
            return;
        }

        com.google.android.gms.location.FusedLocationProviderClient client =
                com.google.android.gms.location.LocationServices.getFusedLocationProviderClient(this);

        com.google.android.gms.location.CurrentLocationRequest request = new com.google.android.gms.location.CurrentLocationRequest.Builder()
                .setPriority(com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY)
                .build();

        client.getCurrentLocation(request, null).addOnSuccessListener(loc -> {
            if (loc != null) {
                double lat = loc.getLatitude();
                double lng = loc.getLongitude();
                String addr = getAddressFromLatLng(lat, lng);
                callback.onLocationFetched(lat, lng, addr);
            } else {
                client.getLastLocation().addOnSuccessListener(lastLoc -> {
                    if (lastLoc != null) {
                        double lat = lastLoc.getLatitude();
                        double lng = lastLoc.getLongitude();
                        String addr = getAddressFromLatLng(lat, lng);
                        callback.onLocationFetched(lat, lng, addr);
                    } else {
                        String fallbackAddress = currentOrder != null && currentOrder.getAddress() != null ? currentOrder.getAddress() : "Current Location";
                        double fallbackLat = currentOrder != null ? currentOrder.getLatitude() : 0.0;
                        double fallbackLng = currentOrder != null ? currentOrder.getLongitude() : 0.0;
                        callback.onLocationFetched(fallbackLat, fallbackLng, fallbackAddress);
                    }
                }).addOnFailureListener(e -> {
                    String fallbackAddress = currentOrder != null && currentOrder.getAddress() != null ? currentOrder.getAddress() : "Current Location";
                    double fallbackLat = currentOrder != null ? currentOrder.getLatitude() : 0.0;
                    double fallbackLng = currentOrder != null ? currentOrder.getLongitude() : 0.0;
                    callback.onLocationFetched(fallbackLat, fallbackLng, fallbackAddress);
                });
            }
        }).addOnFailureListener(e -> {
            String fallbackAddress = currentOrder != null && currentOrder.getAddress() != null ? currentOrder.getAddress() : "Current Location";
            double fallbackLat = currentOrder != null ? currentOrder.getLatitude() : 0.0;
            double fallbackLng = currentOrder != null ? currentOrder.getLongitude() : 0.0;
            callback.onLocationFetched(fallbackLat, fallbackLng, fallbackAddress);
        });
    }

    private String getAddressFromLatLng(double lat, double lng) {
        try {
            android.location.Geocoder geocoder = new android.location.Geocoder(this, java.util.Locale.getDefault());
            java.util.List<android.location.Address> addresses = geocoder.getFromLocation(lat, lng, 1);
            if (addresses != null && !addresses.isEmpty()) {
                return addresses.get(0).getAddressLine(0);
            }
        } catch (Exception ignored) {}
        return String.format(java.util.Locale.getDefault(), "Lat: %.5f, Lng: %.5f", lat, lng);
    }

    private void autoPunchInForShift() {
        com.nivaraone.nurse.utils.SessionManager session = new com.nivaraone.nurse.utils.SessionManager(this);
        String nurseId = session.getNurseId();
        String nurseName = session.getNurseName();
        if (nurseId == null || nurseId.isEmpty()) return;

        java.text.SimpleDateFormat sdfDate = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault());
        java.text.SimpleDateFormat sdfDocId = new java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.getDefault());
        java.util.Date now = new java.util.Date();

        String dateStr = sdfDate.format(now);
        String docId = nurseId + "_" + sdfDocId.format(now);

        fetchFreshDeviceLocation((lat, lng, addressStr) -> {
            db.collection("attendance").document(docId).get().addOnSuccessListener(existingDoc -> {
                Map<String, Object> attendance = new HashMap<>();
                attendance.put("nurseId", nurseId);
                attendance.put("nurseName", nurseName);
                attendance.put("date", dateStr);

                // Do not overwrite punchInTime if already punched in earlier
                if (!existingDoc.exists() || existingDoc.getTimestamp("punchInTime") == null) {
                    attendance.put("punchInTime", Timestamp.now());
                    attendance.put("punchInAddress", addressStr);
                    attendance.put("punchInLat", lat);
                    attendance.put("punchInLng", lng);
                    attendance.put("status", "present");
                }

                attendance.put("orderId", orderId);
                attendance.put("patientName", currentOrder != null ? currentOrder.getPatientName() : "");

                db.collection("attendance")
                        .document(docId)
                        .set(attendance, com.google.firebase.firestore.SetOptions.merge())
                        .addOnSuccessListener(aVoid -> android.util.Log.d("AUTO_ATTENDANCE", "Auto Punch In success with current GPS: " + addressStr))
                        .addOnFailureListener(e -> android.util.Log.e("AUTO_ATTENDANCE", "Auto Punch In error", e));
            }).addOnFailureListener(e -> android.util.Log.e("AUTO_ATTENDANCE", "Failed to check existing attendance doc", e));
        });
    }

    private void autoPunchOutAndTurnOffDuty() {
        com.nivaraone.nurse.utils.SessionManager session = new com.nivaraone.nurse.utils.SessionManager(this);
        String nurseId = session.getNurseId();
        if (nurseId == null || nurseId.isEmpty()) return;

        // 1. Turn Off Duty in Session & Firestore & Stop Location Tracking Service
        session.setOnDuty(false);

        try {
            Intent intent = new Intent(this, LocationTrackingService.class);
            intent.setAction(LocationTrackingService.ACTION_STOP_SERVICE);
            startService(intent);
        } catch (Exception ignored) {}

        Map<String, Object> nurseUpdate = new HashMap<>();
        nurseUpdate.put("onDuty", false);
        nurseUpdate.put("lastDutyOff", Timestamp.now());
        db.collection(Constants.COLLECTION_NURSES).document(nurseId).update(nurseUpdate);

        // 2. Fetch current device GPS for Punch Out
        fetchFreshDeviceLocation((lat, lng, addressStr) -> {
            java.text.SimpleDateFormat sdfDocId = new java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.getDefault());
            java.util.Date now = new java.util.Date();
            String todayDocId = nurseId + "_" + sdfDocId.format(now);

            Map<String, Object> punchOutUpdate = new HashMap<>();
            punchOutUpdate.put("punchOutTime", Timestamp.now());
            punchOutUpdate.put("punchOutAddress", addressStr);
            punchOutUpdate.put("punchOutLat", lat);
            punchOutUpdate.put("punchOutLng", lng);
            punchOutUpdate.put("status", "completed");

            db.collection("attendance").document(todayDocId).get().addOnSuccessListener(doc -> {
                if (doc.exists()) {
                    Timestamp in = doc.getTimestamp("punchInTime");
                    if (in != null) {
                        long diffMillis = now.getTime() - in.toDate().getTime();
                        double totalHours = diffMillis / (1000.0 * 60.0 * 60.0);
                        punchOutUpdate.put("totalHours", Math.round(totalHours * 100.0) / 100.0);
                        punchOutUpdate.put("hoursWorked", Math.round(totalHours * 10.0) / 10.0);
                    }
                    db.collection("attendance").document(todayDocId).update(punchOutUpdate);
                }
            });
        });
    }

    private void updateOrderStatus(String newStatus) {
        if (currentOrder == null) return;
        showLoading(true);

        Map<String, Object> update = new HashMap<>();
        update.put(Constants.FIELD_STATUS, newStatus);

        if (Constants.STATUS_IN_PROGRESS.equals(newStatus)) {
            update.put("startedAt", Timestamp.now());
            autoTurnOnDuty();
            if (currentOrder != null && currentOrder.getDailySchedule() != null && !currentOrder.getDailySchedule().isEmpty()) {
                java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault());
                String todayStr = sdf.format(new java.util.Date());
                for (Map<String, Object> day : currentOrder.getDailySchedule()) {
                    String dayDate = day.get("date") != null ? String.valueOf(day.get("date")) : "";
                    if (todayStr.equals(dayDate)) {
                        String st = day.get("status") != null ? String.valueOf(day.get("status")) : "";
                        if (!"completed".equalsIgnoreCase(st) && !"cancelled".equalsIgnoreCase(st)) {
                            day.put("status", "on_duty");
                        }
                        break;
                    }
                }
                update.put("dailySchedule", currentOrder.getDailySchedule());
            }
        } else if (Constants.STATUS_COMPLETED.equals(newStatus)) {
            update.put("completedAt", Timestamp.now());
        }

        db.collection(Constants.COLLECTION_ORDERS)
                .document(orderId)
                .update(update)
                .addOnSuccessListener(unused -> {
                    showLoading(false);
                    String msg = Constants.STATUS_IN_PROGRESS.equals(newStatus)
                            ? "Care started & ON DUTY activated!" : "Visit completed!";
                    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
                    populateUI();
                })
                .addOnFailureListener(e -> {
                    showLoading(false);
                    Toast.makeText(this, "Failed to update. Try again.", Toast.LENGTH_SHORT).show();
                });
    }

    private void confirmComplete() {
        if (currentOrder == null) return;

        android.widget.EditText otpInput = new android.widget.EditText(this);
        otpInput.setHint("Enter 4-digit OTP");
        otpInput.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        otpInput.setPadding(50, 40, 50, 40);

        new AlertDialog.Builder(this)
                .setTitle("Complete Visit")
                .setMessage("Please enter the OTP provided by the patient to complete this visit.")
                .setView(otpInput)
                .setPositiveButton("Verify & Complete", (d, w) -> {
                    String enteredOtp = otpInput.getText().toString().trim();
                    String actualOtp = currentOrder.getOtp();

                    if (enteredOtp.isEmpty()) {
                        Toast.makeText(this, "Please enter OTP", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault());
                    String todayStr = sdf.format(new java.util.Date());

                    boolean hasSchedule = (currentOrder.getDailySchedule() != null && !currentOrder.getDailySchedule().isEmpty());

                    if (hasSchedule) {
                        java.util.Map<String, Object> targetDay = null;

                        // 1. Check if matches today's day OTP or active OTP
                        for (java.util.Map<String, Object> day : currentOrder.getDailySchedule()) {
                            String dayDate = day.get("date") != null ? String.valueOf(day.get("date")) : "";
                            String dayOtp = day.get("otp") != null ? String.valueOf(day.get("otp")) : "";
                            if (todayStr.equals(dayDate)) {
                                if ((!dayOtp.isEmpty() && enteredOtp.equals(dayOtp)) || (actualOtp != null && enteredOtp.equals(actualOtp))) {
                                    targetDay = day;
                                    break;
                                }
                            }
                        }

                        // 2. If not today's entry, check if matches any day's OTP in the schedule
                        if (targetDay == null) {
                            for (java.util.Map<String, Object> day : currentOrder.getDailySchedule()) {
                                String dayOtp = day.get("otp") != null ? String.valueOf(day.get("otp")) : "";
                                if (!dayOtp.isEmpty() && enteredOtp.equals(dayOtp)) {
                                    targetDay = day;
                                    break;
                                }
                            }
                        }

                        if (targetDay != null) {
                            // Mark only this specific day as completed
                            targetDay.put("status", "completed");
                            targetDay.put("completedAt", Timestamp.now());

                            // Check if all days in schedule are completed
                            boolean allCompleted = true;
                            for (java.util.Map<String, Object> day : currentOrder.getDailySchedule()) {
                                String st = day.get("status") != null ? String.valueOf(day.get("status")) : "";
                                if (!"completed".equalsIgnoreCase(st)) {
                                    allCompleted = false;
                                    break;
                                }
                            }

                            Map<String, Object> update = new HashMap<>();
                            update.put("dailySchedule", currentOrder.getDailySchedule());
                            if (allCompleted) {
                                update.put(Constants.FIELD_STATUS, Constants.STATUS_COMPLETED);
                                update.put("completedAt", Timestamp.now());
                            } else {
                                update.put(Constants.FIELD_STATUS, Constants.STATUS_IN_PROGRESS);
                            }

                            final boolean finalAllCompleted = allCompleted;
                            final java.util.Map<String, Object> finalTargetDay = targetDay;

                            showLoading(true);
                            db.collection(Constants.COLLECTION_ORDERS)
                                    .document(orderId)
                                    .update(update)
                                    .addOnSuccessListener(unused -> {
                                        showLoading(false);
                                        if (finalAllCompleted) {
                                            Toast.makeText(this, "All schedule days completed! Visit finalized.", Toast.LENGTH_LONG).show();
                                            finish();
                                        } else {
                                            String dNum = finalTargetDay.get("dayNumber") != null ? String.valueOf(finalTargetDay.get("dayNumber")) : "";
                                            Toast.makeText(this, "Day " + dNum + " shift completed!", Toast.LENGTH_LONG).show();
                                            populateUI();
                                        }
                                    })
                                    .addOnFailureListener(e -> {
                                        showLoading(false);
                                        Toast.makeText(this, "Failed to update: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                                    });
                            return;
                        } else {
                            Toast.makeText(this, "Invalid OTP for today's shift. Please check the code.", Toast.LENGTH_SHORT).show();
                            return;
                        }
                    } else {
                        // Single-visit order without daily schedule
                        if (actualOtp != null && enteredOtp.equals(actualOtp)) {
                            updateOrderStatus(Constants.STATUS_COMPLETED);
                        } else {
                            Toast.makeText(this, "Invalid OTP. Please try again.", Toast.LENGTH_SHORT).show();
                        }
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void confirmCancel() {
        new AlertDialog.Builder(this)
                .setTitle("Cancel Assignment")
                .setMessage("Are you sure you want to cancel this assignment?")
                .setPositiveButton("Yes, Cancel", (d, w) ->
                        updateOrderStatus(Constants.STATUS_CANCELLED))
                .setNegativeButton("No", null)
                .show();
    }

    private void callPatient() {
        if (currentOrder == null || currentOrder.getPatientPhone() == null) return;
        Intent callIntent = new Intent(Intent.ACTION_DIAL,
                Uri.parse("tel:" + currentOrder.getPatientPhone()));
        startActivity(callIntent);
    }

    private void openNavigation() {
        if (currentOrder == null) return;
        
        if (currentOrder.getLatitude() == 0 && currentOrder.getLongitude() == 0) {
            Toast.makeText(this, "Invalid patient location coordinates.", Toast.LENGTH_SHORT).show();
            return;
        }

        Uri gmmUri = Uri.parse("google.navigation:q="
                + currentOrder.getLatitude() + "," + currentOrder.getLongitude());
        Intent mapIntent = new Intent(Intent.ACTION_VIEW, gmmUri);
        mapIntent.setPackage("com.google.android.apps.maps");
        if (mapIntent.resolveActivity(getPackageManager()) != null) {
            startActivity(mapIntent);
        } else {
            // Fallback to web maps with destination address or coordinates
            Uri browserUri = Uri.parse("https://www.google.com/maps/dir/?api=1&destination="
                    + currentOrder.getLatitude() + "," + currentOrder.getLongitude());
            startActivity(new Intent(Intent.ACTION_VIEW, browserUri));
        }
    }

    private void showLoading(boolean show) {
        binding.layoutLoading.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (timelineListener != null) timelineListener.remove();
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

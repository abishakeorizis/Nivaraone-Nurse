package com.nivaraone.nurse.ui.attendance;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.google.android.gms.location.CurrentLocationRequest;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;
import com.nivaraone.nurse.databinding.FragmentAttendanceBinding;
import com.nivaraone.nurse.ui.home.MainActivity;
import com.nivaraone.nurse.utils.SessionManager;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class AttendanceFragment extends Fragment {

    private FragmentAttendanceBinding binding;
    private FirebaseFirestore db;
    private SessionManager session;
    private FusedLocationProviderClient fusedLocationClient;

    private com.google.firebase.firestore.ListenerRegistration historyListener;
    private com.google.firebase.firestore.ListenerRegistration todayListener;
    private AttendanceHistoryAdapter historyAdapter;

    // Currently captured location
    private String currentAddress = "";
    private double currentLat = 0;
    private double currentLng = 0;
    private boolean locationReady = false;

    private final ActivityResultLauncher<String> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                if (granted) {
                    fetchCurrentLocation();
                } else {
                    if (binding != null) {
                        binding.tvCurrentLocation.setText("Location permission denied. Enable it in Settings to punch in/out.");
                    }
                    if (getContext() != null) {
                        Toast.makeText(getContext(), "Location permission is required for attendance", Toast.LENGTH_LONG).show();
                    }
                }
            });

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentAttendanceBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        Context ctx = getContext();
        if (ctx == null) return;

        db = FirebaseFirestore.getInstance();
        session = new SessionManager(ctx);
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(ctx);

        historyAdapter = new AttendanceHistoryAdapter();

        updateDateTime();
        ensureLocationPermissionThenFetch();
        checkTodayAttendance();

        // Listen for live Duty status changes from Admin Dashboard
        MainActivity.dutyStateLiveData.observe(getViewLifecycleOwner(), onDuty -> {
            if (binding != null && isAdded()) {
                checkTodayAttendance();
            }
        });

        binding.btnLogin.setOnClickListener(v -> handlePunchIn());
        binding.btnLogout.setOnClickListener(v -> handlePunchOut());
        binding.btnViewHistory.setOnClickListener(v -> showAttendanceHistoryBottomSheet());
    }

    @Override
    public void onResume() {
        super.onResume();
        if (isAdded() && binding != null) {
            checkTodayAttendance();
            loadAttendanceHistory();
        }
    }

    @android.annotation.SuppressLint("SetJavaScriptEnabled")
    private void setupLocationAnimationInWebView(android.webkit.WebView webView) {
        Context ctx = getContext();
        if (webView == null || !isAdded() || ctx == null) return;
        try {
            android.webkit.WebSettings settings = webView.getSettings();
            settings.setJavaScriptEnabled(true);
            settings.setDomStorageEnabled(true);
            settings.setUseWideViewPort(true);
            settings.setLoadWithOverviewMode(true);

            webView.setBackgroundColor(0x00000000);
            webView.setOverScrollMode(android.webkit.WebView.OVER_SCROLL_NEVER);
            webView.setVerticalScrollBarEnabled(false);
            webView.setHorizontalScrollBarEnabled(false);

            try (java.io.InputStream is = ctx.getAssets().open("animation_location.svg")) {
                byte[] buffer = new byte[is.available()];
                int bytesRead = is.read(buffer);
                if (bytesRead > 0) {
                    String svgString = new String(buffer, 0, bytesRead, java.nio.charset.StandardCharsets.UTF_8);
                    String htmlData = "<!DOCTYPE html><html><head>" +
                            "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no\" />" +
                            "<style>" +
                            "html, body { margin:0; padding:0; width:100%; height:100%; overflow:hidden; background:transparent; display:flex; justify-content:center; align-items:center; }" +
                            "svg { width:100%; height:100%; object-fit:contain; display:block; }" +
                            "</style></head><body>" + svgString + "</body></html>";

                    webView.loadDataWithBaseURL("file:///android_asset/", htmlData, "text/html", "UTF-8", null);
                } else {
                    webView.loadUrl("file:///android_asset/animation_location.svg");
                }
            }
        } catch (Exception e) {
            android.util.Log.e("AttendanceFragment", "Error loading location animation", e);
        }
    }

    private void showProminentLocationDisclosure(Runnable onAgreeRunnable) {
        Context ctx = getContext();
        if (!isAdded() || ctx == null) return;

        View dialogView = LayoutInflater.from(ctx).inflate(com.nivaraone.nurse.R.layout.dialog_location_disclosure, null);
        android.webkit.WebView webAnim = dialogView.findViewById(com.nivaraone.nurse.R.id.webLocationAnimation);
        setupLocationAnimationInWebView(webAnim);

        androidx.appcompat.app.AlertDialog dialog = new androidx.appcompat.app.AlertDialog.Builder(ctx)
                .setView(dialogView)
                .setCancelable(false)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        dialogView.findViewById(com.nivaraone.nurse.R.id.btnAgree).setOnClickListener(v -> {
            dialog.dismiss();
            if (session != null) {
                session.setLocationDisclosureAccepted(true);
            }
            if (onAgreeRunnable != null) {
                onAgreeRunnable.run();
            }
        });

        dialogView.findViewById(com.nivaraone.nurse.R.id.btnDeny).setOnClickListener(v -> {
            dialog.dismiss();
            if (binding != null) {
                binding.tvCurrentLocation.setText("Location permission denied.");
            }
            if (getContext() != null) {
                Toast.makeText(getContext(), "Location permission required for attendance", Toast.LENGTH_LONG).show();
            }
        });

        dialog.show();
    }

    private void ensureLocationPermissionThenFetch() {
        Context ctx = getContext();
        if (ctx == null) return;

        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            fetchCurrentLocation();
        } else {
            if (binding != null) {
                binding.tvCurrentLocation.setText("Requesting location permission...");
            }
            showProminentLocationDisclosure(() -> {
                locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION);
            });
        }
    }

    private void deleteTodayAttendance() {
        Context ctx = getContext();
        if (session == null || db == null) return;
        String nurseId = session.getNurseId();
        String docId = nurseId + "_" + new SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(new Date());

        db.collection("attendance").document(docId).delete()
                .addOnSuccessListener(aVoid -> {
                    if (binding != null && isAdded()) {
                        if (getContext() != null) {
                            Toast.makeText(getContext(), "Records deleted", Toast.LENGTH_SHORT).show();
                        }
                        resetAttendanceUI();
                    }
                });
    }

    private void resetAttendanceUI() {
        if (binding == null) return;
        binding.cardPunchSummary.setVisibility(View.GONE);
        binding.tvNoRecords.setVisibility(View.VISIBLE);
        binding.btnLogin.setEnabled(true);
        binding.btnLogout.setEnabled(false);
    }

    private void updateDateTime() {
        if (binding == null) return;
        SimpleDateFormat sdf = new SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.getDefault());
        binding.tvCurrentDate.setText(sdf.format(new Date()));
    }

    private void fetchCurrentLocation() {
        Context ctx = getContext();
        if (!isAdded() || binding == null || ctx == null || fusedLocationClient == null) return;

        if (ActivityCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            binding.tvCurrentLocation.setText("Location permission required");
            return;
        }

        locationReady = false;
        binding.tvCurrentLocation.setText("Fetching current location...");

        CurrentLocationRequest request = new CurrentLocationRequest.Builder()
                .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
                .build();

        fusedLocationClient.getCurrentLocation(request, null)
                .addOnSuccessListener(location -> {
                    if (binding == null || !isAdded()) return;
                    if (location != null) {
                        onLocationFetched(location);
                    } else {
                        Context currentCtx = getContext();
                        if (currentCtx != null && ActivityCompat.checkSelfPermission(currentCtx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                            fusedLocationClient.getLastLocation().addOnSuccessListener(last -> {
                                if (binding == null || !isAdded()) return;
                                if (last != null) {
                                    onLocationFetched(last);
                                } else {
                                    binding.tvCurrentLocation.setText("Unable to fetch location. Try turning on GPS.");
                                }
                            });
                        } else if (binding != null) {
                            binding.tvCurrentLocation.setText("Unable to fetch location. Try turning on GPS.");
                        }
                    }
                })
                .addOnFailureListener(e -> {
                    if (binding != null && isAdded()) {
                        binding.tvCurrentLocation.setText("Unable to fetch location. Try turning on GPS.");
                    }
                });
    }

    private void onLocationFetched(@NonNull Location location) {
        if (binding == null || !isAdded()) return;

        currentLat = location.getLatitude();
        currentLng = location.getLongitude();
        locationReady = true;

        Context ctx = getContext();
        if (ctx != null) {
            try {
                Geocoder geocoder = new Geocoder(ctx, Locale.getDefault());
                List<Address> addresses = geocoder.getFromLocation(currentLat, currentLng, 1);
                if (addresses != null && !addresses.isEmpty()) {
                    currentAddress = addresses.get(0).getAddressLine(0);
                } else {
                    currentAddress = String.format(Locale.getDefault(), "Lat: %.5f, Lng: %.5f", currentLat, currentLng);
                }
            } catch (Exception e) {
                currentAddress = String.format(Locale.getDefault(), "Lat: %.5f, Lng: %.5f", currentLat, currentLng);
            }
        } else {
            currentAddress = String.format(Locale.getDefault(), "Lat: %.5f, Lng: %.5f", currentLat, currentLng);
        }

        if (binding != null && binding.tvCurrentLocation != null) {
            binding.tvCurrentLocation.setText(currentAddress);
        }
    }

    private void handlePunchIn() {
        Context ctx = getContext();
        if (session == null || db == null || ctx == null) return;
        String nurseId = session.getNurseId();
        if (nurseId == null || nurseId.isEmpty()) return;

        if (!locationReady) {
            Toast.makeText(ctx, "Still fetching location. Please wait...", Toast.LENGTH_SHORT).show();
            ensureLocationPermissionThenFetch();
            return;
        }

        String todayStr = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(new Date());

        db.collection("attendance")
                .whereEqualTo("nurseId", nurseId)
                .whereEqualTo("date", todayStr)
                .get()
                .addOnSuccessListener(snapshots -> {
                    Context currentCtx = getContext();
                    if (binding == null || !isAdded() || currentCtx == null) return;
                    if (snapshots != null && snapshots.size() >= 2) {
                        Toast.makeText(currentCtx, "Maximum daily limit of 2 attendance punch-ins reached for today.", Toast.LENGTH_LONG).show();
                        binding.btnLogin.setEnabled(false);
                        return;
                    }

                    String currentDate = new SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.getDefault()).format(new Date());
                    String currentTime = new SimpleDateFormat("hh:mm a", Locale.getDefault()).format(new Date());
                    String nurseName = session.getNurseName();

                    String details = "Name: " + nurseName + "\n" +
                            "Date: " + currentDate + "\n" +
                            "Time: " + currentTime + "\n" +
                            "Location: " + currentAddress;

                    new com.google.android.material.dialog.MaterialAlertDialogBuilder(currentCtx)
                            .setTitle("Punch In Details")
                            .setMessage(details)
                            .setPositiveButton("Confirm Punch In", (dialog, which) -> performPunchIn())
                            .setNegativeButton("Cancel", null)
                            .show();
                });
    }

    private void showAttendanceHistoryBottomSheet() {
        Context ctx = getContext();
        if (!isAdded() || ctx == null) return;

        View dialogView = LayoutInflater.from(ctx).inflate(com.nivaraone.nurse.R.layout.dialog_attendance_history, null);

        com.google.android.material.bottomsheet.BottomSheetDialog sheetDialog =
                new com.google.android.material.bottomsheet.BottomSheetDialog(ctx);
        sheetDialog.setContentView(dialogView);

        androidx.recyclerview.widget.RecyclerView rvSheet = dialogView.findViewById(com.nivaraone.nurse.R.id.rvSheetAttendanceHistory);
        TextView tvEmpty = dialogView.findViewById(com.nivaraone.nurse.R.id.tvSheetEmptyHistory);
        TextView tvCount = dialogView.findViewById(com.nivaraone.nurse.R.id.tvSheetHistoryCount);

        AttendanceHistoryAdapter sheetAdapter = new AttendanceHistoryAdapter();
        rvSheet.setLayoutManager(new androidx.recyclerview.widget.LinearLayoutManager(ctx));
        rvSheet.setAdapter(sheetAdapter);

        String nurseId = session != null ? session.getNurseId() : "";
        if ((nurseId == null || nurseId.isEmpty()) && com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser() != null) {
            nurseId = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser().getUid();
        }

        SimpleDateFormat monthSdf = new SimpleDateFormat("yyyy-MM", Locale.getDefault());
        String currentMonthStr = monthSdf.format(new Date());

        if (nurseId != null && !nurseId.isEmpty() && db != null) {
            db.collection("attendance")
                    .whereEqualTo("nurseId", nurseId)
                    .addSnapshotListener((snapshots, error) -> {
                        if (error != null || !isAdded()) return;

                        if (snapshots != null && !snapshots.isEmpty()) {
                            List<DocumentSnapshot> monthList = new ArrayList<>();
                            for (DocumentSnapshot doc : snapshots.getDocuments()) {
                                String docDate = doc.getString("date");
                                Timestamp t = doc.getTimestamp("punchInTime");

                                boolean isMonthMatch = false;
                                if (docDate != null && docDate.startsWith(currentMonthStr)) {
                                    isMonthMatch = true;
                                } else if (t != null && currentMonthStr.equals(monthSdf.format(t.toDate()))) {
                                    isMonthMatch = true;
                                }

                                if (isMonthMatch) {
                                    monthList.add(doc);
                                }
                            }

                            Collections.sort(monthList, (d1, d2) -> {
                                Timestamp t1 = d1.getTimestamp("punchInTime");
                                Timestamp t2 = d2.getTimestamp("punchInTime");
                                long m1 = t1 != null ? t1.toDate().getTime() : 0;
                                long m2 = t2 != null ? t2.toDate().getTime() : 0;
                                return Long.compare(m2, m1);
                            });

                            sheetAdapter.setHistoryList(monthList);
                            rvSheet.setVisibility(monthList.isEmpty() ? View.GONE : View.VISIBLE);
                            tvEmpty.setVisibility(monthList.isEmpty() ? View.VISIBLE : View.GONE);
                            if (tvCount != null) {
                                tvCount.setText("(" + monthList.size() + " Records for " + new SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(new Date()) + ")");
                            }
                        } else {
                            rvSheet.setVisibility(View.GONE);
                            tvEmpty.setVisibility(View.VISIBLE);
                            if (tvCount != null) tvCount.setText("(0 Records)");
                        }
                    });
        }

        dialogView.findViewById(com.nivaraone.nurse.R.id.btnCloseHistory).setOnClickListener(v -> sheetDialog.dismiss());
        dialogView.findViewById(com.nivaraone.nurse.R.id.btnDoneHistory).setOnClickListener(v -> sheetDialog.dismiss());

        sheetDialog.show();
    }

    private void loadAttendanceHistory() {
        if (session == null || db == null) return;
        String nurseId = session.getNurseId();
        if ((nurseId == null || nurseId.isEmpty()) && com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser() != null) {
            nurseId = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser().getUid();
        }
        if (nurseId == null || nurseId.isEmpty() || binding == null || !isAdded()) return;

        SimpleDateFormat monthSdf = new SimpleDateFormat("yyyy-MM", Locale.getDefault());
        String currentMonthStr = monthSdf.format(new Date());

        if (historyListener != null) {
            historyListener.remove();
            historyListener = null;
        }

        historyListener = db.collection("attendance")
                .whereEqualTo("nurseId", nurseId)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null || binding == null || !isAdded()) return;

                    if (snapshots != null && !snapshots.isEmpty()) {
                        List<DocumentSnapshot> currentMonthList = new ArrayList<>();

                        for (DocumentSnapshot doc : snapshots.getDocuments()) {
                            String docDate = doc.getString("date");
                            Timestamp t = doc.getTimestamp("punchInTime");

                            boolean isCurrentMonth = false;
                            if (docDate != null && docDate.startsWith(currentMonthStr)) {
                                isCurrentMonth = true;
                            } else if (t != null && currentMonthStr.equals(monthSdf.format(t.toDate()))) {
                                isCurrentMonth = true;
                            }

                            if (isCurrentMonth) {
                                currentMonthList.add(doc);
                            }
                        }

                        Collections.sort(currentMonthList, (d1, d2) -> {
                            Timestamp t1 = d1.getTimestamp("punchInTime");
                            Timestamp t2 = d2.getTimestamp("punchInTime");
                            long m1 = t1 != null ? t1.toDate().getTime() : 0;
                            long m2 = t2 != null ? t2.toDate().getTime() : 0;
                            return Long.compare(m2, m1);
                        });

                        if (historyAdapter != null) {
                            historyAdapter.setHistoryList(currentMonthList);
                        }
                    } else {
                        if (historyAdapter != null) {
                            historyAdapter.setHistoryList(new ArrayList<>());
                        }
                    }
                });
    }

    // Maximum shift window: 24 Hours 30 Minutes = 88,200,000 milliseconds
    private static final long SHIFT_WINDOW_MAX_MILLIS = (24 * 60 + 30) * 60 * 1000L;

    private void performPunchIn() {
        Context ctx = getContext();
        if (session == null || db == null || ctx == null) return;
        String nurseId = session.getNurseId();
        String docId = nurseId + "_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date());
        session.setActiveAttendanceDocId(docId);

        Map<String, Object> attendance = new HashMap<>();
        attendance.put("nurseId", nurseId);
        attendance.put("nurseName", session.getNurseName());
        attendance.put("date", new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(new Date()));
        attendance.put("punchInTime", Timestamp.now());
        attendance.put("punchInAddress", currentAddress);
        attendance.put("punchInLat", currentLat);
        attendance.put("punchInLng", currentLng);
        attendance.put("status", "present");

        db.collection("attendance").document(docId).set(attendance)
                .addOnSuccessListener(aVoid -> {
                    Context currentCtx = getContext();
                    if (session != null) {
                        session.setOnDuty(true);
                    }
                    if (db != null && nurseId != null && !nurseId.isEmpty()) {
                        Map<String, Object> nurseDuty = new HashMap<>();
                        nurseDuty.put("onDuty", true);
                        nurseDuty.put("lastDutyOn", Timestamp.now());
                        db.collection("nurses").document(nurseId).update(nurseDuty);
                    }

                    if (currentCtx != null) {
                        try {
                            Intent serviceIntent = new Intent(currentCtx, com.nivaraone.nurse.service.LocationTrackingService.class);
                            ContextCompat.startForegroundService(currentCtx, serviceIntent);
                        } catch (Exception ignored) {}

                        Toast.makeText(currentCtx, "Punched In Successfully! You are now ON DUTY", Toast.LENGTH_SHORT).show();
                    }

                    if (binding != null && isAdded()) {
                        checkTodayAttendance();
                        loadAttendanceHistory();
                    }
                })
                .addOnFailureListener(e -> {
                    Context currentCtx = getContext();
                    if (currentCtx != null) {
                        Toast.makeText(currentCtx, "Failed to Punch In", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void handlePunchOut() {
        Context ctx = getContext();
        if (!locationReady || ctx == null) {
            if (ctx != null) {
                Toast.makeText(ctx, "Still fetching location. Please wait...", Toast.LENGTH_SHORT).show();
            }
            ensureLocationPermissionThenFetch();
            return;
        }

        String currentDate = new SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.getDefault()).format(new Date());
        String currentTime = new SimpleDateFormat("hh:mm a", Locale.getDefault()).format(new Date());
        String nurseName = session != null ? session.getNurseName() : "";

        String details = "Name: " + nurseName + "\n" +
                "Date: " + currentDate + "\n" +
                "Time: " + currentTime + "\n" +
                "Location: " + currentAddress;

        new com.google.android.material.dialog.MaterialAlertDialogBuilder(ctx)
                .setTitle("Punch Out Details")
                .setMessage(details)
                .setPositiveButton("Confirm Punch Out", (dialog, which) -> performPunchOut())
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void performPunchOut() {
        if (session == null || db == null) return;
        String nurseId = session.getNurseId();
        if ((nurseId == null || nurseId.isEmpty()) && com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser() != null) {
            nurseId = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser().getUid();
        }
        if (nurseId == null || nurseId.isEmpty()) return;

        final String finalNurseId = nurseId;
        String cachedDocId = session.getActiveAttendanceDocId();
        if (cachedDocId != null && !cachedDocId.isEmpty()) {
            executePunchOutOnDoc(cachedDocId);
        } else {
            db.collection("attendance")
                    .whereEqualTo("nurseId", finalNurseId)
                    .get()
                    .addOnSuccessListener(snapshots -> {
                        if (!isAdded() || binding == null) return;
                        String targetDocId = null;
                        if (snapshots != null && !snapshots.isEmpty()) {
                            List<DocumentSnapshot> docList = new ArrayList<>(snapshots.getDocuments());
                            Collections.sort(docList, (d1, d2) -> {
                                Timestamp t1 = d1.getTimestamp("punchInTime");
                                Timestamp t2 = d2.getTimestamp("punchInTime");
                                long m1 = t1 != null ? t1.toDate().getTime() : 0;
                                long m2 = t2 != null ? t2.toDate().getTime() : 0;
                                return Long.compare(m2, m1);
                            });

                            for (DocumentSnapshot doc : docList) {
                                if (doc.getTimestamp("punchOutTime") == null && doc.getTimestamp("punchInTime") != null) {
                                    targetDocId = doc.getId();
                                    break;
                                }
                            }
                        }
                        if (targetDocId == null) {
                            targetDocId = finalNurseId + "_" + new SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(new Date());
                        }
                        executePunchOutOnDoc(targetDocId);
                    })
                    .addOnFailureListener(e -> {
                        String fallbackDocId = finalNurseId + "_" + new SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(new Date());
                        executePunchOutOnDoc(fallbackDocId);
                    });
        }
    }

    private void executePunchOutOnDoc(String activeDocId) {
        if (session == null || db == null) return;
        String nurseId = session.getNurseId();
        if ((nurseId == null || nurseId.isEmpty()) && com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser() != null) {
            nurseId = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser().getUid();
        }
        final String finalNurseId = nurseId;

        Map<String, Object> update = new HashMap<>();
        update.put("punchOutTime", Timestamp.now());
        update.put("punchOutAddress", currentAddress);
        update.put("punchOutLat", currentLat);
        update.put("punchOutLng", currentLng);
        update.put("status", "completed");

        db.collection("attendance").document(activeDocId).get().addOnSuccessListener(doc -> {
            if (binding == null || !isAdded()) return;
            Timestamp in = doc.getTimestamp("punchInTime");
            if (in != null) {
                long diffMillis = new Date().getTime() - in.toDate().getTime();
                double totalHours = diffMillis / (1000.0 * 60.0 * 60.0);
                update.put("totalHours", Math.round(totalHours * 100.0) / 100.0);
            }

            db.collection("attendance").document(activeDocId).set(update, SetOptions.merge())
                    .addOnSuccessListener(aVoid -> {
                        Context currentCtx = getContext();
                        if (session != null) {
                            session.clearActiveAttendanceDocId();
                            session.setOnDuty(false);
                        }
                        if (db != null && finalNurseId != null && !finalNurseId.isEmpty()) {
                            Map<String, Object> nurseDuty = new HashMap<>();
                            nurseDuty.put("onDuty", false);
                            nurseDuty.put("lastDutyOff", Timestamp.now());
                            db.collection("nurses").document(finalNurseId).update(nurseDuty);
                        }

                        if (currentCtx != null) {
                            try {
                                Intent stopIntent = new Intent(currentCtx, com.nivaraone.nurse.service.LocationTrackingService.class);
                                stopIntent.setAction(com.nivaraone.nurse.service.LocationTrackingService.ACTION_STOP_SERVICE);
                                currentCtx.startService(stopIntent);
                            } catch (Exception ignored) {}

                            Toast.makeText(currentCtx, "Punched Out Successfully! You are now OFF DUTY", Toast.LENGTH_SHORT).show();
                        }

                        if (binding != null && isAdded()) {
                            checkTodayAttendance();
                        }
                    })
                    .addOnFailureListener(e -> {
                        Context currentCtx = getContext();
                        if (currentCtx != null) {
                            Toast.makeText(currentCtx, "Error updating record: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                        }
                    });
        }).addOnFailureListener(e -> {
            Context currentCtx = getContext();
            if (currentCtx != null) {
                Toast.makeText(currentCtx, "Error finding attendance doc: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void checkTodayAttendance() {
        if (session == null || db == null) return;
        String nurseId = session.getNurseId();
        if ((nurseId == null || nurseId.isEmpty()) && com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser() != null) {
            nurseId = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser().getUid();
        }
        if (nurseId == null || nurseId.isEmpty() || binding == null || !isAdded()) return;

        if (todayListener != null) {
            todayListener.remove();
            todayListener = null;
        }

        todayListener = db.collection("attendance")
                .whereEqualTo("nurseId", nurseId)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null || binding == null || !isAdded()) return;

                    DocumentSnapshot activeShiftDoc = null;
                    DocumentSnapshot latestTodayCompletedDoc = null;
                    int countToday = 0;
                    String todayStr = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(new Date());

                    if (snapshots != null && !snapshots.isEmpty()) {
                        List<DocumentSnapshot> docList = new ArrayList<>(snapshots.getDocuments());
                        Collections.sort(docList, (d1, d2) -> {
                            Timestamp t1 = d1.getTimestamp("punchInTime");
                            Timestamp t2 = d2.getTimestamp("punchInTime");
                            long m1 = t1 != null ? t1.toDate().getTime() : 0;
                            long m2 = t2 != null ? t2.toDate().getTime() : 0;
                            return Long.compare(m2, m1);
                        });

                        for (DocumentSnapshot doc : docList) {
                            Timestamp in = doc.getTimestamp("punchInTime");
                            Timestamp out = doc.getTimestamp("punchOutTime");
                            String docDate = doc.getString("date");

                            if (docDate == null && in != null) {
                                docDate = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(in.toDate());
                            }

                            if (todayStr.equals(docDate)) {
                                countToday++;
                            }

                            if (out == null && in != null && activeShiftDoc == null) {
                                long elapsed = System.currentTimeMillis() - in.toDate().getTime();
                                if (elapsed <= SHIFT_WINDOW_MAX_MILLIS) {
                                    activeShiftDoc = doc;
                                }
                            }

                            if (out != null && latestTodayCompletedDoc == null && todayStr.equals(docDate)) {
                                latestTodayCompletedDoc = doc;
                            }
                        }
                    }

                    if (activeShiftDoc != null) {
                        String docId = activeShiftDoc.getId();
                        if (session != null) {
                            session.setActiveAttendanceDocId(docId);
                            session.setOnDuty(true);
                        }

                        Timestamp in = activeShiftDoc.getTimestamp("punchInTime");
                        displayAttendanceRecord(in, null);
                        if (binding != null) {
                            binding.btnLogin.setEnabled(false);
                            binding.btnLogout.setEnabled(true);
                        }
                    } else if (latestTodayCompletedDoc != null) {
                        if (session != null) {
                            session.clearActiveAttendanceDocId();
                        }
                        Timestamp in = latestTodayCompletedDoc.getTimestamp("punchInTime");
                        Timestamp out = latestTodayCompletedDoc.getTimestamp("punchOutTime");
                        displayAttendanceRecord(in, out);

                        if (binding != null) {
                            if (countToday >= 2) {
                                binding.btnLogin.setEnabled(false);
                            } else {
                                binding.btnLogin.setEnabled(true);
                            }
                            binding.btnLogout.setEnabled(false);
                        }
                    } else {
                        if (session != null) {
                            session.clearActiveAttendanceDocId();
                        }
                        resetAttendanceUI();
                    }
                });
    }

    private void displayAttendanceRecord(Timestamp in, Timestamp out) {
        if (binding == null) return;

        SimpleDateFormat timeFormat = new SimpleDateFormat("hh:mm a", Locale.getDefault());
        binding.tvNoRecords.setVisibility(View.GONE);
        binding.cardPunchSummary.setVisibility(View.VISIBLE);

        if (in != null) {
            binding.tvPunchInDetails.setText(timeFormat.format(in.toDate()).toLowerCase(Locale.getDefault()));
            binding.btnLogin.setEnabled(out != null);
        }

        if (out != null) {
            binding.tvPunchOutDetails.setText(timeFormat.format(out.toDate()).toLowerCase(Locale.getDefault()));
            binding.btnLogout.setEnabled(false);

            if (in != null) {
                long diffMillis = out.toDate().getTime() - in.toDate().getTime();
                long hours = diffMillis / (1000 * 60 * 60);
                long minutes = (diffMillis / (1000 * 60)) % 60;
                binding.tvTotalHours.setText(hours + "h " + minutes + "m");
                binding.tvTotalHours.setVisibility(View.VISIBLE);
            }
        } else {
            binding.tvPunchOutDetails.setText("--");
            binding.tvTotalHours.setText("--");
            binding.tvTotalHours.setVisibility(View.VISIBLE);
            binding.btnLogout.setEnabled(in != null);
            binding.btnLogin.setEnabled(false);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (historyListener != null) {
            historyListener.remove();
            historyListener = null;
        }
        if (todayListener != null) {
            todayListener.remove();
            todayListener = null;
        }
        binding = null;
    }
}

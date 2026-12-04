package com.nivaraone.nurse.ui.home;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.bumptech.glide.Glide;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.nivaraone.nurse.R;
import com.nivaraone.nurse.databinding.FragmentHomeBinding;
import com.nivaraone.nurse.model.Order;
import com.nivaraone.nurse.service.LocationTrackingService;
import com.nivaraone.nurse.ui.orders.OrderDetailActivity;
import com.nivaraone.nurse.utils.Constants;
import com.nivaraone.nurse.utils.SessionManager;

import java.util.HashMap;
import java.util.Map;

public class HomeFragment extends Fragment implements OnMapReadyCallback {

    private FragmentHomeBinding binding;
    private GoogleMap googleMap;
    private FusedLocationProviderClient fusedLocationClient;
    private FirebaseFirestore db;
    private SessionManager session;
    private ListenerRegistration orderListener;
    private Order incomingOrder;
    private Order activeOrder;
    private final java.util.List<Order> activeOrdersList = new java.util.ArrayList<>();
    private int currentActiveIndex = 0;
    private CountDownTimer orderTimer;
    private boolean isOnDuty = false;

    private static final int LOCATION_PERMISSION_REQUEST = 100;

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                Boolean fineGranted = result.getOrDefault(Manifest.permission.ACCESS_FINE_LOCATION, false);
                Boolean coarseGranted = result.getOrDefault(Manifest.permission.ACCESS_COARSE_LOCATION, false);

                if (Boolean.TRUE.equals(fineGranted) || Boolean.TRUE.equals(coarseGranted)) {
                    if (googleMap != null && isAdded()) {
                        try {
                            if (ActivityCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                                googleMap.setMyLocationEnabled(true);
                                moveToCurrentLocation();
                            }
                        } catch (SecurityException ignored) {}
                    }
                    checkBackgroundLocationAndStartService();
                } else {
                    if (isAdded()) {
                        Toast.makeText(requireContext(), "Location permission is required for duty tracking.", Toast.LENGTH_LONG).show();
                        revertDutyState();
                    }
                }
            });

    private final ActivityResultLauncher<String> bgLocationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (!isGranted && isAdded()) {
                    Toast.makeText(requireContext(), "Background location disabled. GPS updates may pause when app is closed.", Toast.LENGTH_LONG).show();
                }
                if (isAdded()) {
                    startLocationService();
                }
            });

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isAdded()) {
                    checkBackgroundLocationAndStartService();
                }
            });

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        db = FirebaseFirestore.getInstance();
        session = new SessionManager(requireContext());
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(requireActivity());

        // Init map
        binding.mapView.onCreate(savedInstanceState);
        binding.mapView.getMapAsync(this);

        // Nurse info
        binding.tvNurseName.setText("Welcome, " + session.getNurseName());
        binding.tvNurseId.setText("ID: " + session.getNurseId().substring(0, 6).toUpperCase());

        loadNurseProfile();

        // Duty toggle
        isOnDuty = session.isOnDuty();
        updateDutyUI();

        // Real-time synchronization with MainActivity duty state (from Admin Dashboard)
        MainActivity.dutyStateLiveData.observe(getViewLifecycleOwner(), remoteOnDuty -> {
            if (remoteOnDuty != null && remoteOnDuty != isOnDuty) {
                isOnDuty = remoteOnDuty;
                session.setOnDuty(isOnDuty);
                updateDutyUI();
                Context ctx = getContext();
                if (ctx != null && isAdded()) {
                    if (isOnDuty) {
                        checkForegroundPermissionsAndStart();
                        Toast.makeText(ctx, "Duty switched ON by Admin", Toast.LENGTH_SHORT).show();
                    } else {
                        stopLocationService();
                        Toast.makeText(ctx, "Duty switched OFF by Admin", Toast.LENGTH_SHORT).show();
                    }
                }
            }
        });

        binding.layoutDutyToggle.setOnClickListener(v -> toggleDuty());

        // Accept/Decline
        binding.btnAcceptOrder.setOnClickListener(v -> acceptOrder());
        binding.btnDeclineOrder.setOnClickListener(v -> declineOrder());

        // Active order actions
        binding.btnNavigate.setOnClickListener(v -> openNavigation());
        binding.btnCallPatient.setOnClickListener(v -> callPatient());
        binding.btnCompleteVisit.setOnClickListener(v -> completeVisit());

        android.view.GestureDetector gestureDetector = new android.view.GestureDetector(requireContext(),
                new android.view.GestureDetector.SimpleOnGestureListener() {
                    private static final int SWIPE_THRESHOLD = 50;
                    private static final int SWIPE_VELOCITY_THRESHOLD = 50;

                    @Override
                    public boolean onDown(android.view.MotionEvent e) {
                        return true;
                    }

                    @Override
                    public boolean onFling(android.view.MotionEvent e1, android.view.MotionEvent e2, float velocityX, float velocityY) {
                        if (e1 == null || e2 == null) return false;
                        float diffX = e2.getX() - e1.getX();
                        float diffY = e2.getY() - e1.getY();
                        if (Math.abs(diffX) > Math.abs(diffY) && Math.abs(diffX) > SWIPE_THRESHOLD && Math.abs(velocityX) > SWIPE_VELOCITY_THRESHOLD) {
                            if (diffX > 0) {
                                // Swipe Right -> Previous Visit
                                if (!activeOrdersList.isEmpty()) {
                                    currentActiveIndex = (currentActiveIndex - 1 + activeOrdersList.size()) % activeOrdersList.size();
                                    animateCardTransition(false);
                                }
                            } else {
                                // Swipe Left -> Next Visit
                                if (!activeOrdersList.isEmpty()) {
                                    currentActiveIndex = (currentActiveIndex + 1) % activeOrdersList.size();
                                    animateCardTransition(true);
                                }
                            }
                            return true;
                        }
                        return false;
                    }
                });

        binding.cardActiveOrder.setOnTouchListener((v, event) -> {
            if (v.getParent() != null) {
                v.getParent().requestDisallowInterceptTouchEvent(true);
            }
            gestureDetector.onTouchEvent(event);
            if (event.getAction() == android.view.MotionEvent.ACTION_UP || event.getAction() == android.view.MotionEvent.ACTION_CANCEL) {
                v.performClick();
                if (v.getParent() != null) {
                    v.getParent().requestDisallowInterceptTouchEvent(false);
                }
            }
            return true;
        });

        // Listen for assigned orders
        listenForIncomingOrders();
    }

    @Override
    public void onMapReady(@NonNull GoogleMap map) {
        googleMap = map;
        googleMap.getUiSettings().setMyLocationButtonEnabled(true);
        googleMap.getUiSettings().setZoomControlsEnabled(true);
        googleMap.setMapType(GoogleMap.MAP_TYPE_NORMAL);

        if (ActivityCompat.checkSelfPermission(requireContext(),
                Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            googleMap.setMyLocationEnabled(true);
            moveToCurrentLocation();
        } else {
            showProminentLocationDisclosure(() -> {
                requestPermissions(
                        new String[]{Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION},
                        LOCATION_PERMISSION_REQUEST);
            });
        }
    }

    private void moveToCurrentLocation() {
        if (ActivityCompat.checkSelfPermission(requireContext(),
                Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return;

        fusedLocationClient.getLastLocation().addOnSuccessListener(location -> {
            if (location != null && googleMap != null) {
                LatLng latLng = new LatLng(location.getLatitude(), location.getLongitude());
                googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, 15f));
            }
        });
    }

    private void toggleDuty() {
        if (isOnDuty && activeOrder != null) {
            Toast.makeText(requireContext(), "Compulsory ON DUTY during active assignment! Cannot turn off duty until shift completion.", Toast.LENGTH_LONG).show();
            return;
        }
        isOnDuty = !isOnDuty;
        session.setOnDuty(isOnDuty);
        updateDutyInFirestore(isOnDuty);
        updateDutyUI();

        if (isOnDuty) {
            checkForegroundPermissionsAndStart();
            Toast.makeText(requireContext(), "You are now ON DUTY", Toast.LENGTH_SHORT).show();
        } else {
            stopLocationService();
            Toast.makeText(requireContext(), "You are now OFF DUTY", Toast.LENGTH_SHORT).show();
        }
    }

    private void revertDutyState() {
        isOnDuty = false;
        session.setOnDuty(false);
        updateDutyInFirestore(false);
        updateDutyUI();
        stopLocationService();
    }

    @android.annotation.SuppressLint("SetJavaScriptEnabled")
    private void setupLocationAnimationInWebView(android.webkit.WebView webView) {
        if (webView == null || !isAdded()) return;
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

            String svgString = loadSvgContentFromAssets("animation_location.svg");
            if (svgString != null && !svgString.isEmpty()) {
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
        } catch (Exception e) {
            android.util.Log.e("HomeFragment", "Error loading location animation", e);
        }
    }

    private String loadSvgContentFromAssets(String fileName) {
        if (!isAdded()) return null;
        try (java.io.InputStream is = requireContext().getAssets().open(fileName)) {
            byte[] buffer = new byte[is.available()];
            int bytesRead = is.read(buffer);
            if (bytesRead > 0) {
                return new String(buffer, 0, bytesRead, java.nio.charset.StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            android.util.Log.e("HomeFragment", "Failed to load SVG asset: " + fileName, e);
        }
        return null;
    }

    private void openAppPermissionSettings() {
        if (!isAdded()) return;
        try {
            Intent intent = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            Uri uri = Uri.fromParts("package", requireContext().getPackageName(), null);
            intent.setData(uri);
            startActivity(intent);
            Toast.makeText(requireContext(), "Tap 'Permissions' ➔ 'Location' ➔ 'Allow all the time'", Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            try {
                Intent intent = new Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS);
                startActivity(intent);
            } catch (Exception ignored) {}
        }
    }

    private void showProminentLocationDisclosure(Runnable onAgreeRunnable) {
        if (!isAdded()) return;

        View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_location_disclosure, null);
        android.webkit.WebView webAnim = dialogView.findViewById(R.id.webLocationAnimation);
        setupLocationAnimationInWebView(webAnim);

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setView(dialogView)
                .setCancelable(false)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        dialogView.findViewById(R.id.btnAgree).setOnClickListener(v -> {
            dialog.dismiss();
            session.setLocationDisclosureAccepted(true);
            if (onAgreeRunnable != null) {
                onAgreeRunnable.run();
            }
        });

        dialogView.findViewById(R.id.btnDeny).setOnClickListener(v -> {
            dialog.dismiss();
            Toast.makeText(requireContext(), "Location permission denied. Duty tracking cannot function.", Toast.LENGTH_LONG).show();
            revertDutyState();
        });

        dialog.show();
    }

    private void checkForegroundPermissionsAndStart() {
        if (!isAdded()) return;

        boolean fineGranted = ActivityCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        boolean coarseGranted = ActivityCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;

        if (!fineGranted && !coarseGranted) {
            showProminentLocationDisclosure(() -> {
                locationPermissionLauncher.launch(new String[]{
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                });
            });
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (ActivityCompat.checkSelfPermission(requireContext(), Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
                    return;
                }
            }
            checkBackgroundLocationAndStartService();
        }
    }

    private void checkBackgroundLocationAndStartService() {
        if (!isAdded()) return;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            boolean bgGranted = ActivityCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED;
            if (!bgGranted) {
                View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_location_disclosure, null);

                android.webkit.WebView webAnim = dialogView.findViewById(R.id.webLocationAnimation);
                setupLocationAnimationInWebView(webAnim);

                AlertDialog dialog = new AlertDialog.Builder(requireContext())
                        .setView(dialogView)
                        .setCancelable(false)
                        .create();

                if (dialog.getWindow() != null) {
                    dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
                }

                com.google.android.material.button.MaterialButton btnAgree = dialogView.findViewById(R.id.btnAgree);
                com.google.android.material.button.MaterialButton btnDeny = dialogView.findViewById(R.id.btnDeny);

                if (btnAgree != null) {
                    btnAgree.setOnClickListener(v -> {
                        dialog.dismiss();
                        openAppPermissionSettings();
                    });
                }

                if (btnDeny != null) {
                    btnDeny.setOnClickListener(v -> {
                        dialog.dismiss();
                        Toast.makeText(requireContext(), "Background location disabled. Updates may pause when screen is off.", Toast.LENGTH_LONG).show();
                        startLocationService();
                    });
                }

                dialog.show();
                return;
            }
        }
        startLocationService();
    }

    private void loadNurseProfile() {
        // Load immediately from session
        String cachedUrl = session.getProfileImage();
        if (!cachedUrl.isEmpty()) {
            Glide.with(this)
                    .load(cachedUrl)
                    .placeholder(R.drawable.male_dp)
                    .into(binding.ivProfile);
        }

        String nurseId = session.getNurseId();
        if (nurseId.isEmpty()) return;

        db.collection(Constants.COLLECTION_NURSES)
                .document(nurseId)
                .addSnapshotListener((doc, e) -> {
                    if (doc != null && doc.exists() && binding != null) {
                        String imageUrl = doc.getString("profileImage");
                        
                        if (imageUrl != null && !imageUrl.equals(cachedUrl)) {
                            session.setProfileImage(imageUrl);
                        }

                        String gender = doc.getString("gender");
                        int placeholder = "Female".equalsIgnoreCase(gender) ? R.drawable.female_dp : R.drawable.male_dp;

                        if (imageUrl != null && !imageUrl.isEmpty()) {
                            Glide.with(this)
                                    .load(imageUrl)
                                    .placeholder(placeholder)
                                    .into(binding.ivProfile);
                        } else {
                            binding.ivProfile.setImageResource(placeholder);
                        }

                        // Also update rating from profile document immediately
                        Double rating = doc.getDouble("rating");
                        if (rating != null) {
                            binding.tvRating.setText(String.format(java.util.Locale.getDefault(), "%.1f", rating));
                            binding.rbAvgRating.setRating(rating.floatValue());
                        }

                        // Synchronize onDuty status from Firestore in real-time (e.g. toggled by Super Admin in Dashboard)
                        Boolean remoteOnDuty = doc.getBoolean(Constants.FIELD_ON_DUTY);
                        if (remoteOnDuty != null && remoteOnDuty != isOnDuty) {
                            isOnDuty = remoteOnDuty;
                            session.setOnDuty(isOnDuty);
                            updateDutyUI();
                            if (isAdded()) {
                                if (isOnDuty) {
                                    checkForegroundPermissionsAndStart();
                                    android.widget.Toast.makeText(requireContext(), "Duty switched ON by Admin", android.widget.Toast.LENGTH_SHORT).show();
                                } else {
                                    stopLocationService();
                                    android.widget.Toast.makeText(requireContext(), "Duty switched OFF by Admin", android.widget.Toast.LENGTH_SHORT).show();
                                }
                            }
                        }
                    }
                });
    }

    private void updateDutyUI() {
        if (binding == null) return;
        android.content.Context ctx = getContext();
        if (ctx == null) return;

        if (isOnDuty) {
            binding.viewDutyDot.setBackground(
                    androidx.core.content.ContextCompat.getDrawable(ctx, R.drawable.bg_circle_blue));
            binding.tvDutyStatus.setText("ON DUTY");
            binding.tvDutyStatus.setTextColor(
                    androidx.core.content.ContextCompat.getColor(ctx, R.color.on_duty_blue));
            binding.layoutDutyToggle.setBackground(
                    androidx.core.content.ContextCompat.getDrawable(ctx, R.drawable.bg_duty_toggle_on));
            binding.layoutNoOrders.setVisibility(View.GONE);
        } else {
            binding.viewDutyDot.setBackground(
                    androidx.core.content.ContextCompat.getDrawable(ctx, R.drawable.bg_circle_grey));
            binding.tvDutyStatus.setText("OFF DUTY");
            binding.tvDutyStatus.setTextColor(
                    androidx.core.content.ContextCompat.getColor(ctx, R.color.off_duty_red));
            binding.layoutDutyToggle.setBackground(
                    androidx.core.content.ContextCompat.getDrawable(ctx, R.drawable.bg_duty_toggle_off));
            binding.layoutNoOrders.setVisibility(View.VISIBLE);
            binding.cardIncomingOrder.setVisibility(View.GONE);
        }
    }

    private void updateDutyInFirestore(boolean onDuty) {
        String nurseId = session.getNurseId();
        if (nurseId.isEmpty()) return;

        Map<String, Object> update = new HashMap<>();
        update.put(Constants.FIELD_ON_DUTY, onDuty);

        db.collection(Constants.COLLECTION_NURSES)
                .document(nurseId)
                .update(update);
    }

    public static boolean isOrderActiveForToday(Order order, SessionManager session) {
        if (order == null || session == null) return false;
        String status = order.getStatus();
        if (Constants.STATUS_COMPLETED.equalsIgnoreCase(status) || Constants.STATUS_CANCELLED.equalsIgnoreCase(status)) {
            return false;
        }

        if (!Constants.STATUS_ACCEPTED.equalsIgnoreCase(status) && !Constants.STATUS_IN_PROGRESS.equalsIgnoreCase(status)) {
            return false;
        }

        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault());
        String todayStr = sdf.format(new java.util.Date());

        if (order.getDailySchedule() != null && !order.getDailySchedule().isEmpty()) {
            for (Map<String, Object> day : order.getDailySchedule()) {
                String dNurseId = String.valueOf(day.get("nurseId") != null ? day.get("nurseId") : "");
                String dNurseName = String.valueOf(day.get("nurseName") != null ? day.get("nurseName") : "");

                if (com.nivaraone.nurse.ui.orders.OrdersFragment.isNurseMatching(dNurseId, dNurseName, session)) {
                    String dDate = String.valueOf(day.get("date") != null ? day.get("date") : "");
                    String dStatus = String.valueOf(day.get("status") != null ? day.get("status") : "pending").toLowerCase();

                    if (todayStr.equals(dDate)) {
                        if ("completed".equalsIgnoreCase(dStatus) || "cancelled".equalsIgnoreCase(dStatus)) {
                            return false;
                        } else {
                            return true;
                        }
                    }
                }
            }
            return false;
        }

        return true;
    }

    private void listenForIncomingOrders() {
        String nurseId = session.getNurseId();
        if (nurseId.isEmpty()) return;

        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault());
        String todayStr = sdf.format(new java.util.Date());

        orderListener = db.collection(Constants.COLLECTION_ORDERS)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null || snapshots == null) return;

                    int totalDailyShifts = 0;
                    int todayShifts = 0;
                    int completedShifts = 0;
                    double totalRating = 0;
                    int ratedOrdersCount = 0;

                    java.util.List<Order> foundActiveOrders = new java.util.ArrayList<>();
                    Order foundIncoming = null;

                    for (DocumentSnapshot doc : snapshots.getDocuments()) {
                        try {
                            Order order = doc.toObject(Order.class);
                            if (order == null) continue;
                            order.setOrderId(doc.getId());

                            boolean hasDayRatingsForNurse = false;
                            if (order.getDailySchedule() != null && !order.getDailySchedule().isEmpty()) {
                                for (Map<String, Object> day : order.getDailySchedule()) {
                                    String dNurseId = String.valueOf(day.get("nurseId") != null ? day.get("nurseId") : "");
                                    String dNurseName = String.valueOf(day.get("nurseName") != null ? day.get("nurseName") : "");

                                    if (com.nivaraone.nurse.ui.orders.OrdersFragment.isNurseMatching(dNurseId, dNurseName, session)) {
                                        totalDailyShifts++;
                                        com.nivaraone.nurse.model.DailyAssignmentItem item = com.nivaraone.nurse.model.DailyAssignmentItem.createFromScheduleMap(order, day);
                                        if (item != null) {
                                            if (todayStr.equals(item.getDate())) {
                                                todayShifts++;
                                            }
                                            if ("completed".equalsIgnoreCase(item.getDayStatus())) {
                                                completedShifts++;
                                            }
                                            if (item.getDayRating() > 0) {
                                                totalRating += item.getDayRating();
                                                ratedOrdersCount++;
                                                hasDayRatingsForNurse = true;
                                            }
                                        }
                                    }
                                }
                            } else if (com.nivaraone.nurse.ui.orders.OrdersFragment.isNurseMatching(order.getNurseId(), order.getNurseName(), session)) {
                                totalDailyShifts++;
                                com.nivaraone.nurse.model.DailyAssignmentItem item = com.nivaraone.nurse.model.DailyAssignmentItem.createFromSingleOrder(order);
                                if (item != null) {
                                    if (todayStr.equals(item.getDate())) {
                                        todayShifts++;
                                    }
                                    if ("completed".equalsIgnoreCase(item.getDayStatus())) {
                                        completedShifts++;
                                    }
                                }
                            }

                            if (com.nivaraone.nurse.ui.orders.OrdersFragment.isNurseAssignedToOrder(order, session)) {
                                if (isOrderActiveForToday(order, session)) {
                                    foundActiveOrders.add(order);
                                } else if (Constants.STATUS_ASSIGNED.equals(order.getStatus())) {
                                    foundIncoming = order;
                                }

                                if (!hasDayRatingsForNurse) {
                                    Double rating = doc.getDouble("rating");
                                    if (rating != null && rating > 0) {
                                        totalRating += rating;
                                        ratedOrdersCount++;
                                    }
                                }
                            }
                        } catch (Exception e) {
                            android.util.Log.e("HOME_DESERIALIZE", "Error parsing order: " + doc.getId(), e);
                        }
                    }

                    double avgRating = ratedOrdersCount > 0 ? totalRating / ratedOrdersCount : 0.0;
                    updateNurseStats(nurseId, totalDailyShifts, completedShifts, avgRating);

                    if (binding != null && binding.tvTodayOrders != null) {
                        binding.tvTodayOrders.setText(String.valueOf(todayShifts));
                    }

                    activeOrdersList.clear();
                    activeOrdersList.addAll(foundActiveOrders);
                    renderActiveOrdersList();

                    if (foundIncoming != null && isOnDuty && activeOrder == null) {
                        showIncomingOrder(foundIncoming);
                    }
                });
    }

    private void updateNurseStats(String nurseId, int total, int completed, double avgRating) {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalOrders", total);
        stats.put("completedOrders", completed);
        stats.put("rating", avgRating);

        db.collection(Constants.COLLECTION_NURSES).document(nurseId)
                .update(stats)
                .addOnFailureListener(e -> android.util.Log.e("HOME_STATS_SYNC", "Error syncing stats", e));
    }

    private void showIncomingOrder(Order order) {
        if (!isOnDuty) return;
        incomingOrder = order;

        binding.cardIncomingOrder.setVisibility(View.VISIBLE);
        binding.layoutNoOrders.setVisibility(View.GONE);
        binding.tvPatientName.setText(order.getPatientName());
        binding.tvServiceType.setText(order.getServiceType());
        binding.tvPatientAddress.setText(order.getAddress());
        binding.tvDistance.setText(
                order.getDistanceKm() > 0 ? String.format("%.1f km", order.getDistanceKm()) : "");

        // Show patient on map
        if (googleMap != null && order.getLatitude() != 0) {
            LatLng patientLoc = new LatLng(order.getLatitude(), order.getLongitude());
            googleMap.clear();
            googleMap.addMarker(new MarkerOptions()
                    .position(patientLoc)
                    .title(order.getPatientName())
                    .snippet(order.getAddress())
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE)));
            googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(patientLoc, 14f));
        }

        startOrderCountdown();
    }

    private void startOrderCountdown() {
        if (orderTimer != null) orderTimer.cancel();
        orderTimer = new CountDownTimer(Constants.ORDER_ACCEPT_TIMEOUT * 1000L, 1000) {
            @Override
            public void onTick(long millisUntilFinished) {
                long seconds = millisUntilFinished / 1000;
                if (binding != null) {
                    binding.tvOrderTimer.setText(seconds + "s");
                }
            }

            @Override
            public void onFinish() {
                if (binding != null) {
                    binding.cardIncomingOrder.setVisibility(View.GONE);
                    binding.layoutNoOrders.setVisibility(View.VISIBLE);
                }
                incomingOrder = null;
            }
        }.start();
    }

    private void acceptOrder() {
        if (incomingOrder == null) return;

        // Force On Duty if accepting an order
        if (!isOnDuty) {
            isOnDuty = true;
            session.setOnDuty(true);
            updateDutyInFirestore(true);
            updateDutyUI();
            checkForegroundPermissionsAndStart();
        } else {
            checkForegroundPermissionsAndStart();
        }

        if (orderTimer != null) orderTimer.cancel();

        Map<String, Object> update = new HashMap<>();
        update.put(Constants.FIELD_STATUS, Constants.STATUS_ACCEPTED);
        update.put("acceptedAt", com.google.firebase.Timestamp.now());

        db.collection(Constants.COLLECTION_ORDERS)
                .document(incomingOrder.getOrderId())
                .update(update)
                .addOnSuccessListener(unused -> {
                    Toast.makeText(requireContext(), "Order accepted!", Toast.LENGTH_SHORT).show();
                    binding.cardIncomingOrder.setVisibility(View.GONE);
                    showActiveOrder(incomingOrder);

                    // Open detail screen
                    Intent intent = new Intent(requireContext(), OrderDetailActivity.class);
                    intent.putExtra(Constants.EXTRA_ORDER_ID, incomingOrder.getOrderId());
                    startActivity(intent);
                    incomingOrder = null;
                })
                .addOnFailureListener(e ->
                        Toast.makeText(requireContext(), "Failed to accept. Try again.", Toast.LENGTH_SHORT).show());
    }

    private void declineOrder() {
        if (incomingOrder == null) return;
        if (orderTimer != null) orderTimer.cancel();

        binding.cardIncomingOrder.setVisibility(View.GONE);
        binding.layoutNoOrders.setVisibility(View.VISIBLE);
        incomingOrder = null;
        if (googleMap != null) googleMap.clear();
    }

    private void renderActiveOrdersList() {
        if (binding == null) return;

        if (activeOrdersList.isEmpty()) {
            activeOrder = null;
            binding.tvActiveOrder.setText("None");
            binding.cardActiveOrder.setVisibility(View.GONE);
            if (!isOnDuty) binding.layoutNoOrders.setVisibility(View.VISIBLE);
            return;
        }

        binding.tvActiveOrder.setText(String.valueOf(activeOrdersList.size()));
        binding.cardActiveOrder.setVisibility(View.VISIBLE);
        binding.layoutNoOrders.setVisibility(View.GONE);
        binding.cardIncomingOrder.setVisibility(View.GONE);

        if (currentActiveIndex >= activeOrdersList.size()) {
            currentActiveIndex = 0;
        }

        activeOrder = activeOrdersList.get(currentActiveIndex);

        if (activeOrdersList.size() > 1) {
            binding.tvActiveVisitHeader.setText("ACTIVE VISIT (" + (currentActiveIndex + 1) + " of " + activeOrdersList.size() + ")");
            setupActiveVisitDots();
        } else {
            binding.tvActiveVisitHeader.setText("ACTIVE VISIT");
            if (binding.layoutActiveVisitDots != null) {
                binding.layoutActiveVisitDots.setVisibility(View.GONE);
            }
        }

        binding.tvActivePatientName.setText(activeOrder.getPatientName());
        binding.tvActiveAddress.setText(activeOrder.getAddress());
    }

    private void animateCardTransition(boolean swipeLeft) {
        if (binding == null || binding.cardActiveOrder == null) return;

        float cardWidth = binding.cardActiveOrder.getWidth() > 0 ? binding.cardActiveOrder.getWidth() : 300f;
        float exitX = swipeLeft ? -cardWidth * 0.35f : cardWidth * 0.35f;
        float enterX = swipeLeft ? cardWidth * 0.35f : -cardWidth * 0.35f;

        View[] animViews = new View[] {
                binding.tvActivePatientName,
                binding.tvActiveAddress,
                binding.btnNavigate,
                binding.btnCallPatient,
                binding.btnCompleteVisit
        };

        for (View v : animViews) {
            if (v != null) {
                v.animate()
                        .translationX(exitX)
                        .alpha(0.0f)
                        .setDuration(120)
                        .setInterpolator(new android.view.animation.AccelerateInterpolator())
                        .start();
            }
        }

        binding.cardActiveOrder.postDelayed(() -> {
            renderActiveOrdersList();
            for (View v : animViews) {
                if (v != null) {
                    v.setTranslationX(enterX);
                    v.animate()
                            .translationX(0f)
                            .alpha(1.0f)
                            .setDuration(180)
                            .setInterpolator(new android.view.animation.DecelerateInterpolator())
                            .start();
                }
            }
        }, 120);
    }

    private void setupActiveVisitDots() {
        if (binding == null || binding.layoutActiveVisitDots == null) return;
        binding.layoutActiveVisitDots.removeAllViews();
        if (activeOrdersList.size() <= 1) {
            binding.layoutActiveVisitDots.setVisibility(View.GONE);
            return;
        }

        binding.layoutActiveVisitDots.setVisibility(View.VISIBLE);
        int dotSize = (int) (8 * getResources().getDisplayMetrics().density);
        int dotMargin = (int) (4 * getResources().getDisplayMetrics().density);

        for (int i = 0; i < activeOrdersList.size(); i++) {
            View dot = new View(requireContext());
            android.widget.LinearLayout.LayoutParams params = new android.widget.LinearLayout.LayoutParams(dotSize, dotSize);
            params.setMargins(dotMargin, 0, dotMargin, 0);
            dot.setLayoutParams(params);

            if (i == currentActiveIndex) {
                dot.setBackgroundResource(R.drawable.bg_circle_blue);
            } else {
                dot.setBackgroundResource(R.drawable.bg_circle_grey);
            }
            final int index = i;
            dot.setOnClickListener(v -> {
                if (index != currentActiveIndex) {
                    boolean isNext = index > currentActiveIndex;
                    currentActiveIndex = index;
                    animateCardTransition(isNext);
                }
            });
            binding.layoutActiveVisitDots.addView(dot);
        }
    }

    private void showActiveOrder(Order order) {
        if (order == null) return;
        boolean found = false;
        for (int i = 0; i < activeOrdersList.size(); i++) {
            if (order.getOrderId() != null && order.getOrderId().equals(activeOrdersList.get(i).getOrderId())) {
                currentActiveIndex = i;
                found = true;
                break;
            }
        }
        if (!found) {
            activeOrdersList.add(order);
            currentActiveIndex = activeOrdersList.size() - 1;
        }
        renderActiveOrdersList();
    }

    private void openNavigation() {
        if (activeOrder == null) return;
        
        if (activeOrder.getLatitude() == 0 && activeOrder.getLongitude() == 0) {
            Toast.makeText(requireContext(), "Invalid patient location coordinates.", Toast.LENGTH_SHORT).show();
            return;
        }

        Uri gmmIntentUri = Uri.parse(
                "google.navigation:q=" + activeOrder.getLatitude() + "," + activeOrder.getLongitude());
        Intent mapIntent = new Intent(Intent.ACTION_VIEW, gmmIntentUri);
        mapIntent.setPackage("com.google.android.apps.maps");
        if (mapIntent.resolveActivity(requireActivity().getPackageManager()) != null) {
            startActivity(mapIntent);
        } else {
            // Fallback to web maps with destination address or coordinates
            Uri browserUri = Uri.parse("https://www.google.com/maps/dir/?api=1&destination="
                    + activeOrder.getLatitude() + "," + activeOrder.getLongitude());
            startActivity(new Intent(Intent.ACTION_VIEW, browserUri));
        }
    }

    private void callPatient() {
        if (activeOrder == null || activeOrder.getPatientPhone() == null) return;
        Intent callIntent = new Intent(Intent.ACTION_DIAL,
                Uri.parse("tel:" + activeOrder.getPatientPhone()));
        startActivity(callIntent);
    }

    private void completeVisit() {
        if (activeOrder == null) return;

        android.widget.EditText otpInput = new android.widget.EditText(requireContext());
        otpInput.setHint("Enter 4-digit OTP");
        otpInput.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        otpInput.setPadding(50, 40, 50, 40);

        new AlertDialog.Builder(requireContext())
                .setTitle("Complete Visit")
                .setMessage("Enter the OTP from the patient's app to complete the visit.")
                .setView(otpInput)
                .setPositiveButton("Verify & Complete", (d, w) -> {
                    String enteredOtp = otpInput.getText().toString().trim();
                    String actualOtp = activeOrder.getOtp();

                    if (enteredOtp.isEmpty()) {
                        Toast.makeText(requireContext(), "Please enter OTP", Toast.LENGTH_SHORT).show();
                    } else if (enteredOtp.equals(actualOtp)) {
                        performCompletionUpdate();
                    } else {
                        Toast.makeText(requireContext(), "Invalid OTP. Please try again.", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void performCompletionUpdate() {
        Map<String, Object> update = new HashMap<>();
        update.put(Constants.FIELD_STATUS, Constants.STATUS_COMPLETED);
        update.put("completedAt", com.google.firebase.Timestamp.now());

        db.collection(Constants.COLLECTION_ORDERS)
                .document(activeOrder.getOrderId())
                .update(update)
                .addOnSuccessListener(unused -> {
                    Toast.makeText(requireContext(), "Visit completed!", Toast.LENGTH_SHORT).show();
                    binding.cardActiveOrder.setVisibility(View.GONE);
                    binding.tvActiveOrder.setText("None");
                    binding.layoutNoOrders.setVisibility(View.VISIBLE);
                    if (googleMap != null) googleMap.clear();
                    activeOrder = null;
                });
    }

    private void startLocationService() {
        if (!isAdded()) return;
        Intent serviceIntent = new Intent(requireContext(), LocationTrackingService.class);
        ContextCompat.startForegroundService(requireContext(), serviceIntent);
    }

    private void stopLocationService() {
        android.content.Context ctx = getContext();
        if (ctx == null) return;
        try {
            Intent serviceIntent = new Intent(ctx, LocationTrackingService.class);
            serviceIntent.setAction(LocationTrackingService.ACTION_STOP_SERVICE);
            ctx.startService(serviceIntent);
            ctx.stopService(serviceIntent);
        } catch (Exception ignored) {}
    }

    // Map lifecycle
    @Override
    public void onResume() {
        super.onResume();
        if (binding != null && binding.mapView != null) {
            binding.mapView.onResume();
        }
        boolean currentSessionDuty = session.isOnDuty();
        if (currentSessionDuty != isOnDuty) {
            isOnDuty = currentSessionDuty;
            updateDutyUI();
        }
        if (isOnDuty) {
            checkForegroundPermissionsAndStart();
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        binding.mapView.onPause();
    }

    @Override
    public void onStart() {
        super.onStart();
        binding.mapView.onStart();
    }

    @Override
    public void onStop() {
        super.onStop();
        binding.mapView.onStop();
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        binding.mapView.onLowMemory();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (orderTimer != null) orderTimer.cancel();
        if (orderListener != null) orderListener.remove();
        binding.mapView.onDestroy();
        binding = null;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        if (requestCode == LOCATION_PERMISSION_REQUEST) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                onMapReady(googleMap);
            }
        }
    }
}

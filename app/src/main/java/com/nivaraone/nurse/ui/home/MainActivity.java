package com.nivaraone.nurse.ui.home;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.messaging.FirebaseMessaging;
import com.nivaraone.nurse.R;
import com.nivaraone.nurse.databinding.ActivityMainBinding;
import com.nivaraone.nurse.utils.Constants;
import com.nivaraone.nurse.utils.SessionManager;

import java.util.HashMap;
import java.util.Map;

public class MainActivity extends AppCompatActivity {

    public static final androidx.lifecycle.MutableLiveData<Boolean> dutyStateLiveData = new androidx.lifecycle.MutableLiveData<>();

    private ActivityMainBinding binding;
    private NavController navController;
    private com.google.firebase.firestore.ListenerRegistration dutyListener;

    private final ActivityResultLauncher<String> requestPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (!isGranted) {
                    android.widget.Toast.makeText(this, "Notifications disabled. You won't receive work alerts.", android.widget.Toast.LENGTH_LONG).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO);
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        NavHostFragment navHostFragment = (NavHostFragment)
                getSupportFragmentManager().findFragmentById(R.id.navHostFragment);

        if (navHostFragment != null) {
            navController = navHostFragment.getNavController();
            NavigationUI.setupWithNavController(binding.bottomNavigation, navController);
        }

        askNotificationPermission();
        refreshFcmToken();

        // Subscribe to topics to receive mass notifications from Admin Panel
        FirebaseMessaging.getInstance().subscribeToTopic("nurses");
        FirebaseMessaging.getInstance().subscribeToTopic("all_nurses");

        startDutySyncListener();
    }

    private void startDutySyncListener() {
        SessionManager session = new SessionManager(this);
        String nurseId = session.getNurseId();
        if ((nurseId == null || nurseId.isEmpty()) && FirebaseAuth.getInstance().getCurrentUser() != null) {
            nurseId = FirebaseAuth.getInstance().getCurrentUser().getUid();
        }
        if (nurseId == null || nurseId.isEmpty()) return;

        final String activeNurseId = nurseId;
        if (dutyListener != null) {
            dutyListener.remove();
        }

        dutyListener = FirebaseFirestore.getInstance().collection(Constants.COLLECTION_NURSES)
                .document(activeNurseId)
                .addSnapshotListener((doc, e) -> {
                    if (e != null) {
                        android.util.Log.e("DUTY_SYNC", "Listen failed", e);
                        return;
                    }
                    if (doc != null && doc.exists()) {
                        Object dutyObj = doc.get(Constants.FIELD_ON_DUTY);
                        boolean remoteOnDuty = false;
                        if (dutyObj instanceof Boolean) {
                            remoteOnDuty = (Boolean) dutyObj;
                        } else if (dutyObj instanceof String) {
                            remoteOnDuty = Boolean.parseBoolean((String) dutyObj);
                        }

                        boolean localOnDuty = session.isOnDuty();
                        session.setOnDuty(remoteOnDuty);
                        dutyStateLiveData.postValue(remoteOnDuty);

                        if (remoteOnDuty != localOnDuty) {
                            if (remoteOnDuty) {
                                try {
                                    android.content.Intent serviceIntent = new android.content.Intent(this, com.nivaraone.nurse.service.LocationTrackingService.class);
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                        startForegroundService(serviceIntent);
                                    } else {
                                        startService(serviceIntent);
                                    }
                                } catch (Exception ignored) {}
                            } else {
                                try {
                                    android.content.Intent stopIntent = new android.content.Intent(this, com.nivaraone.nurse.service.LocationTrackingService.class);
                                    stopIntent.setAction(com.nivaraone.nurse.service.LocationTrackingService.ACTION_STOP_SERVICE);
                                    startService(stopIntent);
                                } catch (Exception ignored) {}
                            }
                        }
                    }
                });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (dutyListener != null) {
            dutyListener.remove();
            dutyListener = null;
        }
    }

    private void askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            }
        }
    }

    private void refreshFcmToken() {
        FirebaseMessaging.getInstance().getToken().addOnSuccessListener(token -> {
            if (token != null) {
                saveTokenToFirestore(token);
            }
        });
    }

    private void saveTokenToFirestore(String token) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null || uid.isEmpty()) return;

        Map<String, Object> update = new HashMap<>();
        update.put(Constants.FIELD_FCM_TOKEN, token);

        FirebaseFirestore.getInstance().collection(Constants.COLLECTION_NURSES)
                .document(uid)
                .update(update)
                .addOnFailureListener(e -> android.util.Log.e("FCM_TOKEN", "Failed to update token", e));
    }

    public void navigateToAssignmentsTab() {
        if (binding != null && binding.bottomNavigation != null) {
            binding.bottomNavigation.setSelectedItemId(R.id.ordersFragment);
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        return navController.navigateUp() || super.onSupportNavigateUp();
    }
}

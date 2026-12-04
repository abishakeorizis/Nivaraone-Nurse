package com.nivaraone.nurse.service;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.location.Location;
import android.os.Build;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.nivaraone.nurse.R;
import com.nivaraone.nurse.ui.home.MainActivity;
import com.nivaraone.nurse.utils.Constants;
import com.nivaraone.nurse.utils.SessionManager;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

public class LocationTrackingService extends Service {

    private static final String TAG = "LocationService";
    public static final String ACTION_STOP_SERVICE = "com.nivaraone.nurse.STOP_LOCATION_SERVICE";

    private FusedLocationProviderClient fusedLocationClient;
    private LocationCallback locationCallback;
    private FirebaseFirestore db;
    private SessionManager session;
    private String nurseId;

    private double lastRecordedLat = 0;
    private double lastRecordedLng = 0;
    private long lastRecordedTime = 0;

    @Override
    public void onCreate() {
        super.onCreate();
        db = FirebaseFirestore.getInstance();
        session = new SessionManager(this);
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            nurseId = FirebaseAuth.getInstance().getCurrentUser().getUid();
        } else {
            nurseId = session.getNurseId();
        }

        setupLocationCallback();
        createNotificationChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP_SERVICE.equals(intent.getAction())) {
            stopTrackingAndSelf();
            return START_NOT_STICKY;
        }

        startForegroundNotification();
        startLocationUpdates();
        return START_STICKY;
    }

    private void startForegroundNotification() {
        Notification notification = buildNotification();
        if (Build.VERSION.SDK_INT >= 34 /* Build.VERSION_CODES.UPSIDE_DOWN_CAKE */) {
            startForeground(Constants.NOTIF_ID_LOCATION, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
        } else {
            startForeground(Constants.NOTIF_ID_LOCATION, notification);
        }
    }

    private void setupLocationCallback() {
        locationCallback = new LocationCallback() {
            @Override
            public void onLocationResult(@androidx.annotation.NonNull LocationResult locationResult) {
                Location location = locationResult.getLastLocation();
                if (location != null) {
                    updateLocationInFirestore(location);
                }
            }
        };
    }

    private void startLocationUpdates() {
        // Interval: 15 seconds, Fastest Interval: 10 seconds, Smallest Displacement: 10 meters
        LocationRequest locationRequest = new LocationRequest.Builder(
                Priority.PRIORITY_HIGH_ACCURACY, 15000L)
                .setMinUpdateIntervalMillis(10000L)
                .setMinUpdateDistanceMeters(10f)
                .build();

        try {
            fusedLocationClient.requestLocationUpdates(
                    locationRequest,
                    locationCallback,
                    Looper.getMainLooper());
            Log.d(TAG, "Started location updates successfully");
        } catch (SecurityException e) {
            Log.e(TAG, "Location permission missing when starting location updates", e);
        }
    }

    private void updateLocationInFirestore(Location location) {
        if (nurseId == null || nurseId.isEmpty()) {
            if (FirebaseAuth.getInstance().getCurrentUser() != null) {
                nurseId = FirebaseAuth.getInstance().getCurrentUser().getUid();
            } else {
                nurseId = session.getNurseId();
            }
        }
        if (nurseId == null || nurseId.isEmpty()) return;

        Map<String, Object> updateMap = new HashMap<>();
        updateMap.put("currentLatitude", location.getLatitude());
        updateMap.put("currentLongitude", location.getLongitude());
        updateMap.put("accuracy", location.getAccuracy());
        updateMap.put("speed", location.getSpeed());
        updateMap.put("lastLocationUpdate", FieldValue.serverTimestamp());

        // Always update live current coordinates on the nurse document
        db.collection(Constants.COLLECTION_NURSES)
                .document(nurseId)
                .update(updateMap)
                .addOnSuccessListener(aVoid -> Log.d(TAG, "Location updated in Firestore: " + location.getLatitude() + ", " + location.getLongitude()))
                .addOnFailureListener(e -> Log.e(TAG, "Failed to update location in Firestore", e));

        // Evaluate whether to record a Route History trail ping (every 60s or if moved > 15m)
        long now = System.currentTimeMillis();
        float distMeters = 999f;
        if (lastRecordedLat != 0 && lastRecordedLng != 0) {
            float[] results = new float[1];
            Location.distanceBetween(lastRecordedLat, lastRecordedLng, location.getLatitude(), location.getLongitude(), results);
            distMeters = results[0];
        }

        long timeDiffMs = now - lastRecordedTime;

        if (lastRecordedTime == 0 || distMeters >= 15f || timeDiffMs >= 60000L) {
            recordRoutePing(location, now);
        }
    }

    private void recordRoutePing(Location location, long now) {
        try {
            SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
            SimpleDateFormat isoFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
            isoFormat.setTimeZone(TimeZone.getTimeZone("UTC"));

            String todayStr = dateFormat.format(new Date(now));
            String recordedAtStr = isoFormat.format(new Date(now));
            String nurseName = session.getNurseName();
            if (nurseName == null || nurseName.isEmpty()) {
                nurseName = "Nurse";
            }

            Map<String, Object> ping = new HashMap<>();
            ping.put("nurseId", nurseId);
            ping.put("nurseName", nurseName);
            ping.put("latitude", location.getLatitude());
            ping.put("longitude", location.getLongitude());
            ping.put("speed", (double) location.getSpeed());
            ping.put("accuracy", (double) location.getAccuracy());
            ping.put("onDuty", true);
            ping.put("date", todayStr);
            ping.put("recordedAt", recordedAtStr);
            ping.put("timestamp", FieldValue.serverTimestamp());

            // 1. Add to nurse_location_history collection (7-day historical route trails)
            db.collection("nurse_location_history")
                    .add(ping)
                    .addOnSuccessListener(ref -> Log.d(TAG, "Route history ping saved: " + ref.getId()))
                    .addOnFailureListener(e -> Log.w(TAG, "Could not write to nurse_location_history", e));

            // 2. Also append to recentRoute array on the nurse document (fast single-doc trail)
            db.collection(Constants.COLLECTION_NURSES)
                    .document(nurseId)
                    .update("recentRoute", FieldValue.arrayUnion(ping))
                    .addOnFailureListener(e -> Log.w(TAG, "Could not append recentRoute to nurse doc", e));

            lastRecordedLat = location.getLatitude();
            lastRecordedLng = location.getLongitude();
            lastRecordedTime = now;
        } catch (Exception e) {
            Log.e(TAG, "Error recording route ping", e);
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    Constants.CHANNEL_ID_LOCATION,
                    "Location Tracking",
                    NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("Nivaraone nurse live location tracking for duty safety");
            channel.setShowBadge(false);
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) manager.createNotificationChannel(channel);
        }
    }

    private Bitmap getBitmapFromDrawable(int resId) {
        try {
            android.graphics.drawable.Drawable drawable = ContextCompat.getDrawable(this, resId);
            if (drawable == null) return null;
            if (drawable instanceof android.graphics.drawable.BitmapDrawable) {
                return ((android.graphics.drawable.BitmapDrawable) drawable).getBitmap();
            }
            int width = drawable.getIntrinsicWidth() > 0 ? drawable.getIntrinsicWidth() : 128;
            int height = drawable.getIntrinsicHeight() > 0 ? drawable.getIntrinsicHeight() : 128;
            Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            android.graphics.Canvas canvas = new android.graphics.Canvas(bitmap);
            drawable.setBounds(0, 0, canvas.getWidth(), canvas.getHeight());
            drawable.draw(canvas);
            return bitmap;
        } catch (Exception e) {
            return null;
        }
    }

    private Notification buildNotification() {
        Intent notificationIntent = new Intent(this, MainActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                this, 0, notificationIntent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        Bitmap largeIcon = getBitmapFromDrawable(R.mipmap.ic_launcher);
        if (largeIcon == null) {
            largeIcon = getBitmapFromDrawable(R.drawable.care_logo);
        }

        return new NotificationCompat.Builder(this, Constants.CHANNEL_ID_LOCATION)
                .setContentTitle("Nivaraone Healthcare")
                .setContentText("Duty Active - Sharing live location for safety")
                .setSmallIcon(R.drawable.ic_notification)
                .setLargeIcon(largeIcon)
                .setColor(ContextCompat.getColor(this, R.color.primary_blue))
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build();
    }

    private void stopTrackingAndSelf() {
        if (fusedLocationClient != null && locationCallback != null) {
            fusedLocationClient.removeLocationUpdates(locationCallback);
        }
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        stopTrackingAndSelf();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}

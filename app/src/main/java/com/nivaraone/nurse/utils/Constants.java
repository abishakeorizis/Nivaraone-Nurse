package com.nivaraone.nurse.utils;

public class Constants {
    // Firestore collections — all three apps share the same "bookings" collection
    public static final String COLLECTION_NURSES   = "nurses";
    public static final String COLLECTION_ORDERS   = "bookings"; // was "orders" — fixed to match Admin & Patient app
    public static final String COLLECTION_PATIENTS = "patients";

    // Firestore fields
    public static final String FIELD_NURSE_ID   = "nurseId";
    public static final String FIELD_STATUS     = "status";
    public static final String FIELD_ON_DUTY    = "onDuty";
    public static final String FIELD_LATITUDE   = "currentLatitude";
    public static final String FIELD_LONGITUDE  = "currentLongitude";
    public static final String FIELD_FCM_TOKEN  = "fcmToken";
    public static final String FIELD_CREATED_AT = "createdAt";
    public static final String FIELD_OTP        = "otp"; // Added for completion verification

    // Order statuses — must match Admin dashboard exactly
    // Admin writes "confirmed" when assigning a nurse, so nurse app triggers on "confirmed"
    public static final String STATUS_ASSIGNED    = "confirmed";    // Admin sets this when assigning nurse
    public static final String STATUS_ACCEPTED    = "accepted";
    public static final String STATUS_IN_PROGRESS = "in_progress";
    public static final String STATUS_COMPLETED   = "completed";
    public static final String STATUS_CANCELLED   = "cancelled";

    // Notification channels
    public static final String CHANNEL_ID_ORDERS   = "nivaraone_orders";
    public static final String CHANNEL_ID_LOCATION = "nivaraone_location";

    // Notification IDs
    public static final int NOTIF_ID_LOCATION  = 1001;
    public static final int NOTIF_ID_NEW_ORDER = 1002;

    // Intent extras
    public static final String EXTRA_ORDER_ID = "orderId";
    public static final String EXTRA_NURSE_ID = "nurseId";

    // Location update interval (ms)
    public static final long LOCATION_UPDATE_INTERVAL   = 10000L; // 10 seconds
    public static final long LOCATION_FASTEST_INTERVAL  = 5000L;  // 5 seconds

    // Order accept timeout (seconds)
    public static final int ORDER_ACCEPT_TIMEOUT = 30;

    // Google Drive Bridge
    public static final String DRIVE_BRIDGE_URL = "https://script.google.com/macros/s/AKfycbzEVeUwctuhYnYMi7YIW9Af2Gysz8V6nclDCnvk4AAqeZoWkgJqeOi3AEvxVpusPDwxPg/exec";
}

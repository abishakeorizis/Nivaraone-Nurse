package com.nivaraone.nurse.utils;

import android.content.Context;
import android.content.SharedPreferences;

public class SessionManager {
    private static final String PREF_NAME = "NivaraOneNurseSession";
    private static final String KEY_IS_LOGGED_IN = "isLoggedIn";
    private static final String KEY_NURSE_ID = "nurseId";
    private static final String KEY_NURSE_NAME = "nurseName";
    private static final String KEY_NURSE_PHONE = "nursePhone";
    private static final String KEY_ON_DUTY = "onDuty";
    private static final String KEY_PROFILE_IMAGE = "profileImage";
    private static final String KEY_LOCATION_DISCLOSURE = "locationDisclosureAccepted";

    private final SharedPreferences prefs;
    private final SharedPreferences.Editor editor;

    public SessionManager(Context context) {
        prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        editor = prefs.edit();
    }

    public void saveLoginSession(String nurseId, String name, String phone) {
        editor.putBoolean(KEY_IS_LOGGED_IN, true);
        editor.putString(KEY_NURSE_ID, nurseId);
        editor.putString(KEY_NURSE_NAME, name);
        editor.putString(KEY_NURSE_PHONE, phone);
        editor.apply();
    }

    public boolean isLoggedIn() {
        return prefs.getBoolean(KEY_IS_LOGGED_IN, false);
    }

    public String getNurseId() {
        return prefs.getString(KEY_NURSE_ID, "");
    }

    public String getNurseName() {
        return prefs.getString(KEY_NURSE_NAME, "");
    }

    public void setNurseName(String name) {
        editor.putString(KEY_NURSE_NAME, name);
        editor.apply();
    }

    public String getNursePhone() {
        return prefs.getString(KEY_NURSE_PHONE, "");
    }

    public void setProfileImage(String imageUrl) {
        editor.putString(KEY_PROFILE_IMAGE, imageUrl);
        editor.apply();
    }

    public String getProfileImage() {
        return prefs.getString(KEY_PROFILE_IMAGE, "");
    }

    public boolean isOnDuty() {
        return prefs.getBoolean(KEY_ON_DUTY, false);
    }

    public void setOnDuty(boolean onDuty) {
        editor.putBoolean(KEY_ON_DUTY, onDuty);
        editor.apply();
    }

    public boolean hasAcceptedLocationDisclosure() {
        return prefs.getBoolean(KEY_LOCATION_DISCLOSURE, false);
    }

    public void setLocationDisclosureAccepted(boolean accepted) {
        editor.putBoolean(KEY_LOCATION_DISCLOSURE, accepted);
        editor.apply();
    }

    public void setActiveAttendanceDocId(String docId) {
        editor.putString("activeAttendanceDocId", docId);
        editor.apply();
    }

    public String getActiveAttendanceDocId() {
        return prefs.getString("activeAttendanceDocId", "");
    }

    public void clearActiveAttendanceDocId() {
        editor.remove("activeAttendanceDocId");
        editor.apply();
    }

    public void clearSession() {
        editor.clear();
        editor.apply();
    }
}

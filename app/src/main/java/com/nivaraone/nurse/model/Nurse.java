package com.nivaraone.nurse.model;

public class Nurse {
    private String nurseId;
    private String name;
    private String phone;
    private String email;
    private String designation;
    private boolean onDuty;
    private double currentLatitude;
    private double currentLongitude;
    private double rating;

    private int totalOrders;
    private int completedOrders;
    private String fcmToken;
    private String profileImageUrl;

    public Nurse() {}

    public Nurse(String nurseId, String name, String phone) {
        this.nurseId = nurseId;
        this.name = name;
        this.phone = phone;
        this.onDuty = false;
        this.rating = 0.0;
        this.totalOrders = 0;
        this.completedOrders = 0;
    }

    public String getNurseId() { return nurseId; }
    public String getName() { return name; }
    public String getPhone() { return phone; }
    public String getEmail() { return email; }
    public String getDesignation() { return designation; }
    public boolean isOnDuty() { return onDuty; }
    public double getCurrentLatitude() { return currentLatitude; }
    public double getCurrentLongitude() { return currentLongitude; }
    public double getRating() { return rating; }
    public int getTotalOrders() { return totalOrders; }
    public int getCompletedOrders() { return completedOrders; }
    public String getFcmToken() { return fcmToken; }
    public String getProfileImageUrl() { return profileImageUrl; }

    public void setNurseId(String nurseId) { this.nurseId = nurseId; }
    public void setName(String name) { this.name = name; }
    public void setPhone(String phone) { this.phone = phone; }
    public void setEmail(String email) { this.email = email; }
    public void setDesignation(String designation) { this.designation = designation; }
    public void setOnDuty(boolean onDuty) { this.onDuty = onDuty; }
    public void setCurrentLatitude(double currentLatitude) { this.currentLatitude = currentLatitude; }
    public void setCurrentLongitude(double currentLongitude) { this.currentLongitude = currentLongitude; }
    public void setRating(double rating) { this.rating = rating; }
    public void setTotalOrders(int totalOrders) { this.totalOrders = totalOrders; }
    public void setCompletedOrders(int completedOrders) { this.completedOrders = completedOrders; }
    public void setFcmToken(String fcmToken) { this.fcmToken = fcmToken; }
    public void setProfileImageUrl(String profileImageUrl) { this.profileImageUrl = profileImageUrl; }
}

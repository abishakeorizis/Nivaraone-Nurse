package com.nivaraone.nurse.model;

import com.google.firebase.Timestamp;

public class Order {
    public static final String STATUS_ASSIGNED    = "confirmed";
    public static final String STATUS_ACCEPTED    = "accepted";
    public static final String STATUS_IN_PROGRESS = "in_progress";
    public static final String STATUS_COMPLETED   = "completed";
    public static final String STATUS_CANCELLED   = "cancelled";

    private String orderId;
    private String patientId;
    private String patientName;
    private String patientPhone;
    private String patientAge;
    private String patientGender;
    private String serviceId;     // Added missing field
    private String serviceType;   // legacy field name
    private String serviceName;   // field name used by Patient app and Admin
    private String address;
    private double latitude;
    private double longitude;
    private String nurseId;
    private String nurseName;
    private String status;
    private String notes;
    private String diagnosis;
    private String presentHistory;
    private String pastHistory;
    private Timestamp scheduledTime;
    private Timestamp createdAt;
    private Timestamp acceptedAt;
    private Timestamp startedAt;
    private Timestamp completedAt;
    private Timestamp assignedAt;
    private String updatedByNurse;   // Added missing field
    private Timestamp updatedAt;      // Added missing field
    private java.util.List<Object> assignmentHistory; // Added missing field
    private double earnings;
    private double distanceKm;
    private String otp;
    private double rating;
    private String review;

    private java.util.List<java.util.Map<String, Object>> medicationNotes;
    private String generalMedicationNotes;
    private java.util.List<java.util.Map<String, Object>> dailySchedule;

    public Order() {}

    // Getters
    public String getOrderId()     { return orderId; }
    public String getPatientId()   { return patientId; }
    public String getPatientName() { return patientName; }
    public String getPatientPhone(){ return patientPhone; }
    public String getPatientAge()  { return patientAge; }
    public String getPatientGender(){ return patientGender; }
    public String getServiceId()   { return serviceId; }

    // Returns whichever field is set — Patient/Admin use "serviceName", older code used "serviceType"
    public String getServiceType() {
        if (serviceName != null && !serviceName.isEmpty()) return serviceName;
        return serviceType;
    }
    public String getServiceName() { return serviceName; }

    public String getAddress()     { return address; }
    public double getLatitude()    { return latitude; }
    public double getLongitude()   { return longitude; }
    public String getNurseId()     { return nurseId; }
    public String getNurseName()   { return nurseName; }
    public String getStatus()      { return status; }
    public String getNotes()       { return notes; }
    public String getDiagnosis()   { return diagnosis; }
    public String getPresentHistory() { return presentHistory; }
    public String getPastHistory()    { return pastHistory; }
    public Timestamp getScheduledTime() { return scheduledTime; }
    public Timestamp getCreatedAt()     { return createdAt; }
    public Timestamp getAcceptedAt()    { return acceptedAt; }
    public Timestamp getStartedAt()     { return startedAt; }
    public Timestamp getCompletedAt()   { return completedAt; }
    public Timestamp getAssignedAt()    { return assignedAt; }
    public String getUpdatedByNurse()   { return updatedByNurse; }
    public Timestamp getUpdatedAt()     { return updatedAt; }
    public java.util.List<Object> getAssignmentHistory() { return assignmentHistory; }
    public double getEarnings()    { return earnings; }
    public double getDistanceKm()  { return distanceKm; }
    public String getOtp()         { return otp; }
    public double getRating()      { return rating; }
    public String getReview()      { return review; }

    public java.util.List<java.util.Map<String, Object>> getMedicationNotes() { return medicationNotes; }
    public String getGeneralMedicationNotes() { return generalMedicationNotes; }

    public java.util.List<MedicationItem> getParsedMedicationNotes() {
        java.util.List<MedicationItem> items = new java.util.ArrayList<>();
        if (medicationNotes != null) {
            for (java.util.Map<String, Object> map : medicationNotes) {
                MedicationItem item = MedicationItem.fromMap(map);
                if (item != null) items.add(item);
            }
        }
        return items;
    }

    // Setters
    public void setOrderId(String orderId)         { this.orderId = orderId; }
    public void setPatientId(String patientId)     { this.patientId = patientId; }
    public void setPatientName(String v)           { this.patientName = v; }
    public void setPatientPhone(Object v)          { this.patientPhone = v != null ? String.valueOf(v) : null; }
    public void setPatientAge(Object v)            { this.patientAge = v != null ? String.valueOf(v) : null; }
    public void setPatientGender(String v)         { this.patientGender = v; }
    public void setServiceId(Object v)             { this.serviceId = v != null ? String.valueOf(v) : null; }
    public void setServiceType(String v)           { this.serviceType = v; }
    public void setServiceName(String v)           { this.serviceName = v; }
    public void setAddress(String v)               { this.address = v; }
    public void setLatitude(double v)              { this.latitude = v; }
    public void setLongitude(double v)             { this.longitude = v; }
    public void setNurseId(String v)               { this.nurseId = v; }
    public void setNurseName(String v)             { this.nurseName = v; }
    public void setStatus(String v)                { this.status = v; }
    public void setNotes(String v)                 { this.notes = v; }
    public void setDiagnosis(String v)             { this.diagnosis = v; }
    public void setPresentHistory(String v)        { this.presentHistory = v; }
    public void setPastHistory(String v)           { this.pastHistory = v; }
    public void setScheduledTime(Timestamp v)      { this.scheduledTime = v; }
    public void setCreatedAt(Timestamp v)          { this.createdAt = v; }
    public void setAcceptedAt(Timestamp v)         { this.acceptedAt = v; }
    public void setStartedAt(Timestamp v)          { this.startedAt = v; }
    public void setCompletedAt(Timestamp v)        { this.completedAt = v; }
    public void setAssignedAt(Timestamp v)         { this.assignedAt = v; }
    public void setUpdatedByNurse(String v)        { this.updatedByNurse = v; }
    public void setUpdatedAt(Timestamp v)          { this.updatedAt = v; }
    public void setAssignmentHistory(java.util.List<Object> v) { this.assignmentHistory = v; }
    public void setEarnings(double v)              { this.earnings = v; }
    public void setDistanceKm(double v)            { this.distanceKm = v; }
    public void setOtp(Object v)                   { this.otp = v != null ? String.valueOf(v) : null; }
    public void setRating(double v)                { this.rating = v; }
    public void setReview(String v)                { this.review = v; }
    public void setMedicationNotes(java.util.List<java.util.Map<String, Object>> v) { this.medicationNotes = v; }
    public void setGeneralMedicationNotes(String v) { this.generalMedicationNotes = v; }
    public java.util.List<java.util.Map<String, Object>> getDailySchedule() { return dailySchedule; }
    public void setDailySchedule(java.util.List<java.util.Map<String, Object>> v) { this.dailySchedule = v; }
}

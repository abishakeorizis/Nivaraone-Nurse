package com.nivaraone.nurse.model;

import java.util.Map;

public class DailyAssignmentItem {
    private String orderId;
    private String patientName;
    private String patientPhone;
    private String patientAge;
    private String patientGender;
    private String serviceType;
    private String address;
    private double latitude;
    private double longitude;

    // Day-specific roster fields
    private int dayNumber;
    private String date;
    private String dayName;
    private String nurseId;
    private String nurseName;
    private String shiftTiming;
    private String dayOtp;
    private String dayStatus;
    private Object dayCompletedAt;
    private double dayRating;
    private String dayRatingMsg;

    private Order parentOrder;

    public DailyAssignmentItem() {}

    public static DailyAssignmentItem createFromSingleOrder(Order order) {
        if (order == null) return null;
        DailyAssignmentItem item = new DailyAssignmentItem();
        item.setOrderId(order.getOrderId());
        item.setPatientName(order.getPatientName());
        item.setPatientPhone(order.getPatientPhone());
        item.setPatientAge(order.getPatientAge());
        item.setPatientGender(order.getPatientGender());
        item.setServiceType(order.getServiceType());
        item.setAddress(order.getAddress());
        item.setLatitude(order.getLatitude());
        item.setLongitude(order.getLongitude());

        item.setDayNumber(1);
        if (order.getScheduledTime() != null) {
            java.text.SimpleDateFormat sdfDate = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault());
            java.text.SimpleDateFormat sdfDay = new java.text.SimpleDateFormat("EEE", java.util.Locale.getDefault());
            item.setDate(sdfDate.format(order.getScheduledTime().toDate()));
            item.setDayName(sdfDay.format(order.getScheduledTime().toDate()));
        } else {
            item.setDate("");
            item.setDayName("");
        }

        item.setNurseId(order.getNurseId());
        item.setNurseName(order.getNurseName());
        item.setShiftTiming("Standard Shift");
        item.setDayOtp(order.getOtp());
        item.setDayStatus(order.getStatus() != null ? order.getStatus() : "pending");
        item.setDayCompletedAt(order.getCompletedAt());
        item.setDayRating(order.getRating());
        item.setDayRatingMsg(order.getReview());

        item.setParentOrder(order);
        return item;
    }

    public static DailyAssignmentItem createFromScheduleMap(Order order, Map<String, Object> map) {
        if (order == null || map == null) return null;
        DailyAssignmentItem item = new DailyAssignmentItem();
        item.setOrderId(order.getOrderId());
        item.setPatientName(order.getPatientName());
        item.setPatientPhone(order.getPatientPhone());
        item.setPatientAge(order.getPatientAge());
        item.setPatientGender(order.getPatientGender());
        item.setServiceType(order.getServiceType());
        item.setAddress(order.getAddress());
        item.setLatitude(order.getLatitude());
        item.setLongitude(order.getLongitude());

        Object dayNumObj = map.get("dayNumber");
        int dayNum = 1;
        if (dayNumObj instanceof Number) {
            dayNum = ((Number) dayNumObj).intValue();
        } else if (dayNumObj != null) {
            try { dayNum = Integer.parseInt(dayNumObj.toString()); } catch (Exception ignored) {}
        }
        item.setDayNumber(dayNum);

        item.setDate(String.valueOf(map.get("date") != null ? map.get("date") : ""));
        item.setDayName(String.valueOf(map.get("dayName") != null ? map.get("dayName") : ""));
        item.setNurseId(String.valueOf(map.get("nurseId") != null ? map.get("nurseId") : ""));
        item.setNurseName(String.valueOf(map.get("nurseName") != null ? map.get("nurseName") : ""));
        item.setShiftTiming(String.valueOf(map.get("shiftTiming") != null ? map.get("shiftTiming") : "12h Shift"));
        item.setDayOtp(String.valueOf(map.get("otp") != null ? map.get("otp") : ""));
        item.setDayStatus(String.valueOf(map.get("status") != null ? map.get("status") : "pending"));
        item.setDayCompletedAt(map.get("completedAt"));

        double rVal = 0.0;
        Object rObj = map.get("rating");
        if (rObj instanceof Number) {
            rVal = ((Number) rObj).doubleValue();
        } else if (rObj != null) {
            try { rVal = Double.parseDouble(rObj.toString()); } catch (Exception ignored) {}
        }
        item.setDayRating(rVal);
        item.setDayRatingMsg(map.get("ratingMsg") != null ? String.valueOf(map.get("ratingMsg")) : "");

        item.setParentOrder(order);
        return item;
    }

    // Getters & Setters
    public String getOrderId() { return orderId; }
    public void setOrderId(String orderId) { this.orderId = orderId; }

    public String getPatientName() { return patientName; }
    public void setPatientName(String patientName) { this.patientName = patientName; }

    public String getPatientPhone() { return patientPhone; }
    public void setPatientPhone(String patientPhone) { this.patientPhone = patientPhone; }

    public String getPatientAge() { return patientAge; }
    public void setPatientAge(String patientAge) { this.patientAge = patientAge; }

    public String getPatientGender() { return patientGender; }
    public void setPatientGender(String patientGender) { this.patientGender = patientGender; }

    public String getServiceType() { return serviceType; }
    public void setServiceType(String serviceType) { this.serviceType = serviceType; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public double getLatitude() { return latitude; }
    public void setLatitude(double latitude) { this.latitude = latitude; }

    public double getLongitude() { return longitude; }
    public void setLongitude(double longitude) { this.longitude = longitude; }

    public int getDayNumber() { return dayNumber; }
    public void setDayNumber(int dayNumber) { this.dayNumber = dayNumber; }

    public String getDate() { return date; }
    public void setDate(String date) { this.date = date; }

    public String getDayName() { return dayName; }
    public void setDayName(String dayName) { this.dayName = dayName; }

    public String getNurseId() { return nurseId; }
    public void setNurseId(String nurseId) { this.nurseId = nurseId; }

    public String getNurseName() { return nurseName; }
    public void setNurseName(String nurseName) { this.nurseName = nurseName; }

    public String getShiftTiming() { return shiftTiming; }
    public void setShiftTiming(String shiftTiming) { this.shiftTiming = shiftTiming; }

    public String getDayOtp() { return dayOtp; }
    public void setDayOtp(String dayOtp) { this.dayOtp = dayOtp; }

    public String getDayStatus() { return dayStatus; }
    public void setDayStatus(String dayStatus) { this.dayStatus = dayStatus; }

    public Object getDayCompletedAt() { return dayCompletedAt; }
    public void setDayCompletedAt(Object dayCompletedAt) { this.dayCompletedAt = dayCompletedAt; }

    public double getDayRating() { return dayRating; }
    public void setDayRating(double dayRating) { this.dayRating = dayRating; }

    public String getDayRatingMsg() { return dayRatingMsg; }
    public void setDayRatingMsg(String dayRatingMsg) { this.dayRatingMsg = dayRatingMsg; }

    public Order getParentOrder() { return parentOrder; }
    public void setParentOrder(Order parentOrder) { this.parentOrder = parentOrder; }
}

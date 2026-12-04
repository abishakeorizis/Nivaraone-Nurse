package com.nivaraone.nurse.model;

import com.google.firebase.Timestamp;

public class TimelineEvent {
    private String type;
    private String details;
    private String careGivenTime;
    private Timestamp timestamp;

    public TimelineEvent() {}

    public TimelineEvent(String type, String details, String careGivenTime, Timestamp timestamp) {
        this.type = type;
        this.details = details;
        this.careGivenTime = careGivenTime;
        this.timestamp = timestamp;
    }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getDetails() { return details; }
    public void setDetails(String details) { this.details = details; }

    public String getCareGivenTime() { return careGivenTime; }
    public void setCareGivenTime(String careGivenTime) { this.careGivenTime = careGivenTime; }

    public Timestamp getTimestamp() { return timestamp; }
    public void setTimestamp(Timestamp timestamp) { this.timestamp = timestamp; }
}

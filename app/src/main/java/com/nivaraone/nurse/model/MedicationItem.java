package com.nivaraone.nurse.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class MedicationItem {
    private String id;
    private String category;    // "normal" or "special"
    private String type;        // "Tab", "Cap", "Inj", "Syp", "Neb", "Custom"
    private String name;
    private String dosage;
    private String dosageValue;
    private String dosageUnit;
    private List<String> timing; // ["Morning", "Afternoon", "Evening", "Night"]
    private String timingSummary; // "1-0-0-1"
    private String foodRelation;  // "After food", "Before food", "With food", "As directed / SOS"
    private String notes;
    private Object updatedAt;

    public MedicationItem() {
        this.timing = new ArrayList<>();
    }

    public static MedicationItem fromMap(Map<String, Object> map) {
        if (map == null) return null;
        MedicationItem item = new MedicationItem();
        item.setId((String) map.get("id"));
        item.setCategory((String) map.get("category"));
        item.setType((String) map.get("type"));
        item.setName((String) map.get("name"));
        item.setDosage((String) map.get("dosage"));
        item.setDosageValue((String) map.get("dosageValue"));
        item.setDosageUnit((String) map.get("dosageUnit"));

        Object timingObj = map.get("timing");
        if (timingObj instanceof List) {
            List<?> list = (List<?>) timingObj;
            List<String> timings = new ArrayList<>();
            for (Object o : list) {
                if (o != null) timings.add(o.toString());
            }
            item.setTiming(timings);
        }

        item.setTimingSummary((String) map.get("timingSummary"));
        item.setFoodRelation((String) map.get("foodRelation"));
        item.setNotes((String) map.get("notes"));
        item.setUpdatedAt(map.get("updatedAt"));
        return item;
    }

    public String computeTimingSummary() {
        if (timingSummary != null && !timingSummary.trim().isEmpty()) {
            return timingSummary;
        }
        if (timing == null || timing.isEmpty()) {
            return "0-0-0-0";
        }
        boolean m = timing.contains("Morning");
        boolean a = timing.contains("Afternoon");
        boolean e = timing.contains("Evening");
        boolean n = timing.contains("Night");
        return (m ? "1" : "0") + "-" + (a ? "1" : "0") + "-" + (e ? "1" : "0") + "-" + (n ? "1" : "0");
    }

    // Getters
    public String getId() { return id; }
    public String getCategory() { return category != null ? category : "normal"; }
    public String getType() { return type != null ? type : "Tab"; }
    public String getName() { return name != null ? name : ""; }
    public String getDosage() {
        if (dosage != null && !dosage.isEmpty()) return dosage;
        if (dosageValue != null && !dosageValue.isEmpty()) {
            return dosageValue + (dosageUnit != null ? " " + dosageUnit : "");
        }
        return "";
    }
    public String getDosageValue() { return dosageValue; }
    public String getDosageUnit() { return dosageUnit; }
    public List<String> getTiming() { return timing != null ? timing : new ArrayList<>(); }
    public String getTimingSummary() { return computeTimingSummary(); }
    public String getFoodRelation() { return foodRelation != null ? foodRelation : ""; }
    public String getNotes() { return notes != null ? notes : ""; }
    public Object getUpdatedAt() { return updatedAt; }

    // Setters
    public void setId(String id) { this.id = id; }
    public void setCategory(String category) { this.category = category; }
    public void setType(String type) { this.type = type; }
    public void setName(String name) { this.name = name; }
    public void setDosage(String dosage) { this.dosage = dosage; }
    public void setDosageValue(String dosageValue) { this.dosageValue = dosageValue; }
    public void setDosageUnit(String dosageUnit) { this.dosageUnit = dosageUnit; }
    public void setTiming(List<String> timing) { this.timing = timing; }
    public void setTimingSummary(String timingSummary) { this.timingSummary = timingSummary; }
    public void setFoodRelation(String foodRelation) { this.foodRelation = foodRelation; }
    public void setNotes(String notes) { this.notes = notes; }
    public void setUpdatedAt(Object updatedAt) { this.updatedAt = updatedAt; }
}

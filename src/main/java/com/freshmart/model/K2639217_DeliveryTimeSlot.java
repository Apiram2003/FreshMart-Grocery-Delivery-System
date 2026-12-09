package com.freshmart.model;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * Domain model representing a delivery time slot from delivery_time_slots table.
 */
public class K2639217_DeliveryTimeSlot {

    private static final DateTimeFormatter SLOT_TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");
    private static final String MOJIBAKE_EN_DASH = "\u00D4\u00C7\u00F4";
    private long id;
    private String slotName;
    private LocalTime startTime;
    private LocalTime endTime;
    private boolean active;
    private LocalDateTime createdAt;

    public K2639217_DeliveryTimeSlot() {
    }

    public K2639217_DeliveryTimeSlot(long id, String slotName, LocalTime startTime,
                                     LocalTime endTime, boolean active, LocalDateTime createdAt) {
        this.id = id;
        this.slotName = slotName;
        this.startTime = startTime;
        this.endTime = endTime;
        this.active = active;
        this.createdAt = createdAt;
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getSlotName() {
        return slotName;
    }

    public void setSlotName(String slotName) {
        this.slotName = slotName;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public void setStartTime(LocalTime startTime) {
        this.startTime = startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public void setEndTime(LocalTime endTime) {
        this.endTime = endTime;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    /** Returns canonical 'HH:mm - HH:mm' label from start/end times when available, else normalized slotName. */
    public String getFormattedSlotName() {
        if (startTime != null && endTime != null) {
            return startTime.format(SLOT_TIME_FMT) + " - " + endTime.format(SLOT_TIME_FMT);
        }
        return formatSlotLabel(slotName);
    }

    /** Normalizes corrupted mojibake, en-dash, em-dash, or hyphen separators in slot labels to ' - '. */
    public static String formatSlotLabel(String raw) {
        if (raw == null || raw.isBlank()) {
            return "";
        }
        String normalized = raw.trim()
                .replace(MOJIBAKE_EN_DASH, " - ")
                .replace("\u2013", " - ")
                .replace("\u2014", " - ");
        normalized = normalized.replaceAll("\\s*-\\s*", " - ").replaceAll("\\s{2,}", " ").trim();
        return normalized;
    }

    @Override
    public String toString() {
        String formatted = getFormattedSlotName();
        return !formatted.isEmpty() ? formatted : "Slot #" + id;
    }
}

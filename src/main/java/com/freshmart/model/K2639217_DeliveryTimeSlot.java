package com.freshmart.model;

import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Domain model representing a delivery time slot from delivery_time_slots table.
 */
public class K2639217_DeliveryTimeSlot {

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

    @Override
    public String toString() {
        return slotName != null ? slotName : "Slot #" + id;
    }
}

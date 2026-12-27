package com.kanwaljeetsm.pomodoro;

import java.time.LocalDate;
import java.util.UUID;

public class Task {
    public static final String STATUS_IN_PROGRESS = "IN_PROGRESS";
    public static final String STATUS_COMPLETED = "COMPLETED";

    private String id;
    private String title;
    private String description;
    private LocalDate startDate;
    private LocalDate expectedEndDate;
    private String colorCode;
    private String status;

    public Task() {
        this.id = UUID.randomUUID().toString();
        this.status = STATUS_IN_PROGRESS;
        this.colorCode = "#2196F3"; // Default blue
    }

    public Task(String title, String description, LocalDate startDate, LocalDate expectedEndDate, String colorCode) {
        this.id = UUID.randomUUID().toString();
        this.title = title;
        this.description = description;
        this.startDate = startDate;
        this.expectedEndDate = expectedEndDate;
        this.colorCode = colorCode != null ? colorCode : "#2196F3";
        this.status = STATUS_IN_PROGRESS;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getExpectedEndDate() {
        return expectedEndDate;
    }

    public void setExpectedEndDate(LocalDate expectedEndDate) {
        this.expectedEndDate = expectedEndDate;
    }

    public String getColorCode() {
        return colorCode;
    }

    public void setColorCode(String colorCode) {
        this.colorCode = colorCode;
    }

    public String getStatus() {
        return status != null ? status : STATUS_IN_PROGRESS;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public boolean isCompleted() {
        return STATUS_COMPLETED.equals(this.status);
    }
}

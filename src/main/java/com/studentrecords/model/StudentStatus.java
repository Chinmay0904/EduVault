package com.studentrecords.model;

/**
 * Supported student lifecycle states. Stored as VARCHAR in PostgreSQL with a CHECK constraint.
 */
public enum StudentStatus {

    ACTIVE("Active"),
    INACTIVE("Inactive"),
    GRADUATED("Graduated"),
    SUSPENDED("Suspended");

    private final String label;

    StudentStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public boolean isActive() {
        return this == ACTIVE;
    }

    /** CSS modifier used by status pills in the UI. */
    public String getCssClass() {
        return switch (this) {
            case ACTIVE -> "status-active";
            case INACTIVE -> "status-inactive";
            case GRADUATED -> "status-graduated";
            case SUSPENDED -> "status-suspended";
        };
    }

    public static StudentStatus fromValue(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Student status is required");
        }
        for (StudentStatus status : values()) {
            if (status.name().equalsIgnoreCase(value.trim())) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unsupported student status: " + value);
    }
}

package com.gldra.vehicle.domain;

public enum MaintenanceType {
    OIL_CHANGE("vidange"),
    REVISION("révision"),
    INSURANCE("assurance"),
    TECHNICAL_INSPECTION("contrôle technique");

    private final String label;

    MaintenanceType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}

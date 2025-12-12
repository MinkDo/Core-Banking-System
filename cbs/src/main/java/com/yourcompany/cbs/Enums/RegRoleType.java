package com.yourcompany.cbs.Enums;

public enum RegRoleType {
    CURRENT("Current"),
    CHILD_DEBT("Child Debt");
    
    private final String label;
    
    RegRoleType(String label) {
        this.label = label;
    }
    
    @Override
    public String toString() {
        return label;
    }
    
    public String getLabel() {
        return label;
    }
}
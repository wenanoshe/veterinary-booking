package com.deltavet.model;

public enum UserRole {
    CLIENTE,
    RECEPCIONISTA,
    DOCTOR;

    public String authority() {
        return "ROLE_" + name();
    }
}

package com.deltavet.model;

public enum UserRole {
    CLIENTE,
    RECEPCIONISTA;

    public String authority() {
        return "ROLE_" + name();
    }
}

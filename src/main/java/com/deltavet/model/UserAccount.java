package com.deltavet.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = "username"))
public class UserAccount {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String username;

    @Column(nullable = false)
    private String passwordHash;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private UserRole role;

    @OneToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "cliente_id", unique = true)
    private Cliente client;

    @OneToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "doctor_id", unique = true)
    private Doctor doctor;

    protected UserAccount() {}

    /** Account of a doctor; a doctor has no client behind it. */
    public static UserAccount paraDoctor(String username, String passwordHash, Doctor doctor) {
        UserAccount account = new UserAccount(username, passwordHash, UserRole.DOCTOR, (Cliente) null);
        account.doctor = doctor;
        return account;
    }

    public UserAccount(String username, String passwordHash, UserRole role, Cliente client) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.role = role;
        this.client = client;
    }

    public Long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public UserRole getRole() {
        return role;
    }

    public Cliente getClient() {
        return client;
    }

    public Doctor getDoctor() {
        return doctor;
    }
}

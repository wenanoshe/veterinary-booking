package com.deltavet.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;

/**
 * A time that reception published as bookable in a branch. It carries no status: it is free while no active
 * appointment sits at the same branch and time, so cancelling an appointment frees it automatically.
 */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"sede_id", "inicio"}))
public class HorarioDisponible {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sede_id", nullable = false)
    private Sede sede;

    @Column(nullable = false)
    private LocalDateTime inicio;

    protected HorarioDisponible() {}

    public HorarioDisponible(Sede sede, LocalDateTime inicio) {
        this.sede = sede;
        this.inicio = inicio;
    }

    public Long getId() {
        return id;
    }

    public Sede getSede() {
        return sede;
    }

    public LocalDateTime getInicio() {
        return inicio;
    }
}

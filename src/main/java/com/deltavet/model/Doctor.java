package com.deltavet.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import java.util.LinkedHashSet;
import java.util.Set;

/** A veterinarian who attends appointments in one or more branches. Clients never choose one: reception assigns it. */
@Entity
public class Doctor {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nombre;

    private boolean activo = true;

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(
            name = "doctor_sede",
            joinColumns = @JoinColumn(name = "doctor_id"),
            inverseJoinColumns = @JoinColumn(name = "sede_id"))
    private Set<Sede> sedes = new LinkedHashSet<>();

    protected Doctor() {}

    public Doctor(String nombre, Set<Sede> sedes) {
        this.nombre = nombre;
        this.sedes = new LinkedHashSet<>(sedes);
    }

    public Long getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public boolean isActivo() {
        return activo;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }

    public Set<Sede> getSedes() {
        return sedes;
    }

    public void setSedes(Set<Sede> sedes) {
        this.sedes = new LinkedHashSet<>(sedes);
    }

    public boolean atiendeEn(Sede sede) {
        return sedes.stream().anyMatch(propia -> propia.getId().equals(sede.getId()));
    }
}

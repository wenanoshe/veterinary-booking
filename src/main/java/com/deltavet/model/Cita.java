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
import jakarta.persistence.ManyToOne;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;
import org.springframework.format.annotation.DateTimeFormat;

@Entity
public class Cita {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    @Valid
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cliente_id", nullable = false)
    private Cliente cliente = new Cliente();

    @NotNull
    @Valid
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "mascota_id", nullable = false)
    private Mascota mascota = new Mascota();

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sede_id", nullable = false)
    private Sede sede;

    @NotNull
    @Enumerated(EnumType.STRING)
    private TipoServicio servicio;

    @NotNull
    @Future
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime fechaHora;

    @Enumerated(EnumType.STRING)
    private EstadoCita estado = EstadoCita.PENDIENTE;

    /** Date and time before the last reschedule; null while the appointment was never moved. */
    private LocalDateTime fechaHoraAnterior;

    @Column(length = 500)
    private String motivoReprogramacion;

    /** Moves the appointment and keeps what the client needs to understand the change. */
    public void reprogramar(LocalDateTime nuevaFechaHora, String motivo) {
        this.fechaHoraAnterior = this.fechaHora;
        this.fechaHora = nuevaFechaHora;
        this.motivoReprogramacion = motivo;
        this.estado = EstadoCita.REPROGRAMADA;
    }

    /** True while the appointment can still be cancelled or moved by its client: active and not yet started. */
    public boolean modificable(LocalDateTime ahora) {
        return (estado == EstadoCita.PENDIENTE || estado == EstadoCita.REPROGRAMADA) && fechaHora.isAfter(ahora);
    }

    public boolean isReprogramada() {
        return fechaHoraAnterior != null;
    }

    public LocalDateTime getFechaHoraAnterior() {
        return fechaHoraAnterior;
    }

    public String getMotivoReprogramacion() {
        return motivoReprogramacion;
    }

    public Long getId() {
        return id;
    }

    public LocalDateTime getFechaHora() {
        return fechaHora;
    }

    public void setFechaHora(LocalDateTime fechaHora) {
        this.fechaHora = fechaHora;
    }

    public Cliente getCliente() {
        return cliente;
    }

    public void setCliente(Cliente cliente) {
        this.cliente = cliente;
    }

    public Mascota getMascota() {
        return mascota;
    }

    public void setMascota(Mascota mascota) {
        this.mascota = mascota;
    }

    public Sede getSede() {
        return sede;
    }

    public void setSede(Sede sede) {
        this.sede = sede;
    }

    public TipoServicio getServicio() {
        return servicio;
    }

    public void setServicio(TipoServicio servicio) {
        this.servicio = servicio;
    }

    public EstadoCita getEstado() {
        return estado;
    }

    public void setEstado(EstadoCita estado) {
        this.estado = estado;
    }
}

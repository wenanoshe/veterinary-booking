package com.deltavet.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import java.time.LocalDateTime;

/** In-app message for a client, kept as unread until they open their appointments. */
@Entity
public class Notificacion {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cliente_id", nullable = false)
    private Cliente cliente;

    @Column(nullable = false, length = 800)
    private String mensaje;

    @Column(nullable = false)
    private LocalDateTime creadaEn = LocalDateTime.now();

    private boolean leida;

    protected Notificacion() {}

    public Notificacion(Cliente cliente, String mensaje) {
        this.cliente = cliente;
        this.mensaje = mensaje;
    }

    public Long getId() {
        return id;
    }

    public Cliente getCliente() {
        return cliente;
    }

    public String getMensaje() {
        return mensaje;
    }

    public LocalDateTime getCreadaEn() {
        return creadaEn;
    }

    public boolean isLeida() {
        return leida;
    }

    public void marcarLeida() {
        this.leida = true;
    }
}

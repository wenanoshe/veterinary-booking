package com.deltavet.model;

public enum EstadoCita {
    PENDIENTE("Pendiente"),
    REPROGRAMADA("Reprogramada"),
    CANCELADA("Cancelada"),
    FINALIZADA("Finalizada"),
    SIN_ASISTENCIA("Sin asistencia");

    private final String etiqueta;

    EstadoCita(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }
}

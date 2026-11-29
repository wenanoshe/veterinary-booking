package com.deltavet.model;

public enum TipoServicio {
    CONSULTA_GENERAL("Consulta general"),
    VACUNACION("Vacunación"),
    CIRUGIA("Cirugía"),
    CONTROL("Control");

    private final String etiqueta;

    TipoServicio(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }
}

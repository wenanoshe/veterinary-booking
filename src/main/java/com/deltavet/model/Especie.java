package com.deltavet.model;

public enum Especie {
    PERRO("Perro"),
    GATO("Gato"),
    LORO("Loro"),
    TORTUGA("Tortuga"),
    HAMSTER("Hamster");

    private final String etiqueta;

    Especie(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String getEtiqueta() {
        return etiqueta;
    }
}

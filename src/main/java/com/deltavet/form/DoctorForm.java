package com.deltavet.form;

import com.deltavet.model.Sede;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.LinkedHashSet;
import java.util.Set;

/** Data of the form that creates a doctor and their login account. */
public class DoctorForm {
    @NotBlank
    private String nombre;

    @NotBlank
    private String usuario;

    @NotBlank
    @Size(min = 8, max = 72, message = "La contraseña debe tener entre 8 y 72 caracteres.")
    private String password;

    @NotEmpty(message = "Elige al menos una sede.")
    private Set<Sede> sedes = new LinkedHashSet<>();

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getUsuario() {
        return usuario;
    }

    public void setUsuario(String usuario) {
        this.usuario = usuario;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public Set<Sede> getSedes() {
        return sedes;
    }

    public void setSedes(Set<Sede> sedes) {
        this.sedes = sedes == null ? new LinkedHashSet<>() : new LinkedHashSet<>(sedes);
    }
}

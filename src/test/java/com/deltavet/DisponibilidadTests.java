package com.deltavet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.deltavet.config.HorarioDataLoader;
import com.deltavet.model.Cita;
import com.deltavet.model.Cliente;
import com.deltavet.model.Especie;
import com.deltavet.model.EstadoCita;
import com.deltavet.model.HorarioDisponible;
import com.deltavet.model.Mascota;
import com.deltavet.model.Sede;
import com.deltavet.model.TipoServicio;
import com.deltavet.repository.CitaRepository;
import com.deltavet.repository.ClienteRepository;
import com.deltavet.repository.HorarioDisponibleRepository;
import com.deltavet.repository.MascotaRepository;
import com.deltavet.repository.SedeRepository;
import com.deltavet.service.DisponibilidadService;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.TemporalAdjusters;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class DisponibilidadTests {
    private static final RequestPostProcessor RECEPCION = user("recepcionista").roles("RECEPCIONISTA");
    private static final LocalDate LUNES =
            LocalDate.now().plusDays(10).with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private HorarioDisponibleRepository horarioRepository;

    @Autowired
    private DisponibilidadService disponibilidadService;

    @Autowired
    private SedeRepository sedeRepository;

    @Autowired
    private CitaRepository citaRepository;

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private MascotaRepository mascotaRepository;

    private Sede medellin;
    private Sede bogota;

    @BeforeEach
    void cargarSedes() {
        medellin = sedeRepository.findAll().get(0);
        bogota = sedeRepository.findAll().get(1);
    }

    /** A publishing request whose parameters can be overridden; it is sent when the first expectation is attached. */
    private final class Carga {
        private final Map<String, String[]> parametros = new LinkedHashMap<>();

        Carga param(String nombre, String... valores) {
            parametros.put(nombre, valores);
            return this;
        }

        ResultActions andExpect(ResultMatcher matcher) throws Exception {
            MockHttpServletRequestBuilder peticion =
                    post("/disponibilidad").with(RECEPCION).with(csrf());
            parametros.forEach(peticion::param);
            return mockMvc.perform(peticion).andExpect(matcher);
        }
    }

    private Carga publicar(String modo, Sede sede, LocalDate desde, LocalDate hasta) {
        Carga carga = new Carga()
                .param("modo", modo)
                .param("sede", sede.getId().toString())
                .param("desde", desde.toString())
                .param("horaInicio", "08:00")
                .param("horaFin", "10:00")
                .param("duracion", "30");
        return hasta == null ? carga : carga.param("hasta", hasta.toString());
    }

    private Cita citaEn(Sede sede, LocalDateTime hora, EstadoCita estado) {
        Cliente cliente = new Cliente();
        cliente.setNombre("Ana Pérez");
        cliente.setDni("dni-" + clienteRepository.count());
        cliente.setTelefono("555");
        Mascota mascota = new Mascota();
        mascota.setCliente(clienteRepository.save(cliente));
        mascota.setNombre("Luna");
        mascota.setRaza("Mestiza");
        mascota.setEspecie(Especie.PERRO);
        mascota.setFechaNacimiento(LocalDate.of(2020, 1, 15));
        Cita cita = new Cita();
        cita.setCliente(cliente);
        cita.setMascota(mascotaRepository.save(mascota));
        cita.setSede(sede);
        cita.setServicio(TipoServicio.CONSULTA_GENERAL);
        cita.setFechaHora(hora);
        cita.setEstado(estado);
        return citaRepository.save(cita);
    }

    private long horariosDe(Sede sede) {
        return horarioRepository.findAll().stream()
                .filter(horario -> horario.getSede().getId().equals(sede.getId()))
                .count();
    }

    @Test
    void publicaLosHorariosDeUnDia() throws Exception {
        publicar("DIA", medellin, LUNES, null)
                .andExpect(redirectedUrl("/disponibilidad?sedeId=" + medellin.getId() + "&fecha=" + LUNES))
                .andExpect(flash().attribute("mensajeExito", "4 horarios publicados."));

        assertThat(horarioRepository.findAll())
                .extracting(HorarioDisponible::getInicio)
                .containsExactlyInAnyOrder(
                        LUNES.atTime(8, 0), LUNES.atTime(8, 30), LUNES.atTime(9, 0), LUNES.atTime(9, 30));
    }

    @Test
    void publicaUnaSemanaSoloEnLosDiasElegidos() throws Exception {
        publicar("SEMANA", bogota, LUNES, LUNES.plusDays(6))
                .param("dias", "MONDAY", "WEDNESDAY", "FRIDAY")
                .andExpect(flash().attribute("mensajeExito", "12 horarios publicados."));

        assertThat(horarioRepository.findAll())
                .extracting(horario -> horario.getInicio().getDayOfWeek())
                .containsOnly(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)
                .hasSize(12);
        assertThat(horariosDe(medellin)).isZero();
    }

    @Test
    void repetirLaCargaNoDuplicaLosHorarios() throws Exception {
        publicar("DIA", medellin, LUNES, null).andExpect(status().is3xxRedirection());
        publicar("DIA", medellin, LUNES, null)
                .andExpect(flash().attribute(
                                "mensajeExito", "0 horarios publicados (4 omitidos por ser pasados o ya existir)."));

        assertThat(horarioRepository.count()).isEqualTo(4);
    }

    @Test
    void rechazaCargasInvalidasSinCrearNada() throws Exception {
        // Past date.
        publicar("DIA", medellin, LocalDate.now().minusDays(1), null)
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("La fecha no puede ser anterior a hoy.")));
        // The last turn does not fit before the closing time.
        publicar("DIA", medellin, LUNES, null)
                .param("horaFin", "08:20")
                .andExpect(content().string(containsString("La hora final debe permitir al menos un turno completo.")));
        // Duration outside the list.
        publicar("DIA", medellin, LUNES, null)
                .param("duracion", "25")
                .andExpect(content().string(containsString("Elige una duración de la lista.")));
        // Range problems.
        publicar("SEMANA", medellin, LUNES, null)
                .andExpect(content().string(containsString("Indica la fecha final del rango.")));
        publicar("SEMANA", medellin, LUNES, LUNES.minusDays(1))
                .andExpect(content().string(containsString("La fecha final no puede ser anterior a la inicial.")));
        publicar("SEMANA", medellin, LUNES, LUNES.plusDays(31))
                .andExpect(content().string(containsString("El rango no puede superar 31 días.")));
        publicar("SEMANA", medellin, LUNES, LUNES.plusDays(6))
                .param("dias", new String[0])
                .param("_dias", "on")
                .andExpect(content().string(containsString("Elige al menos un día de la semana.")));
        // Too many times in one go.
        publicar("SEMANA", medellin, LUNES, LUNES.plusDays(30))
                .param("dias", "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY")
                .param("horaFin", "20:00")
                .param("duracion", "15")
                .andExpect(content().string(containsString("Son demasiados horarios de una sola vez")));

        assertThat(horarioRepository.count()).isZero();
    }

    @Test
    void unHorarioOcupadoNoSeOfreceYVuelveAEstarLibreAlCancelar() {
        LocalDateTime hora = LUNES.atTime(9, 0);
        horarioRepository.save(new HorarioDisponible(medellin, hora));
        Cita cita = citaEn(medellin, hora, EstadoCita.PENDIENTE);

        assertThat(libres(medellin, hora)).isEmpty();
        // The same time in another branch is a different time.
        assertThat(libres(bogota, hora)).isEmpty();

        cita.setEstado(EstadoCita.CANCELADA);
        citaRepository.save(cita);
        assertThat(libres(medellin, hora)).hasSize(1);
    }

    private java.util.List<HorarioDisponible> libres(Sede sede, LocalDateTime hora) {
        return horarioRepository.libres(
                sede.getId(),
                hora.toLocalDate().atStartOfDay(),
                hora.toLocalDate().plusDays(1).atStartOfDay(),
                LocalDateTime.now(),
                EstadoCita.CANCELADA);
    }

    @Test
    void soloSeEliminanLosHorariosLibres() throws Exception {
        LocalDateTime libre = LUNES.atTime(8, 0);
        LocalDateTime ocupada = LUNES.atTime(8, 30);
        HorarioDisponible horarioLibre = horarioRepository.save(new HorarioDisponible(medellin, libre));
        HorarioDisponible horarioOcupado = horarioRepository.save(new HorarioDisponible(medellin, ocupada));
        citaEn(medellin, ocupada, EstadoCita.PENDIENTE);

        mockMvc.perform(post("/disponibilidad/{id}/eliminar", horarioOcupado.getId())
                        .with(RECEPCION)
                        .with(csrf())
                        .param("sedeId", medellin.getId().toString())
                        .param("fecha", LUNES.toString()))
                .andExpect(flash().attribute(
                                "mensajeError",
                                "No se pudo eliminar: el horario tiene una cita activa o ya no existe."));
        assertThat(horarioRepository.existsById(horarioOcupado.getId())).isTrue();

        mockMvc.perform(post("/disponibilidad/{id}/eliminar", horarioLibre.getId())
                        .with(RECEPCION)
                        .with(csrf())
                        .param("sedeId", medellin.getId().toString())
                        .param("fecha", LUNES.toString()))
                .andExpect(flash().attribute("mensajeExito", "Horario eliminado."));
        assertThat(horarioRepository.existsById(horarioLibre.getId())).isFalse();
    }

    @Test
    void quitarLosLibresDeUnDiaConservaLosOcupados() throws Exception {
        horarioRepository.save(new HorarioDisponible(medellin, LUNES.atTime(8, 0)));
        horarioRepository.save(new HorarioDisponible(medellin, LUNES.atTime(8, 30)));
        horarioRepository.save(new HorarioDisponible(medellin, LUNES.atTime(9, 0)));
        citaEn(medellin, LUNES.atTime(9, 0), EstadoCita.PENDIENTE);

        mockMvc.perform(post("/disponibilidad/eliminar-dia")
                        .with(RECEPCION)
                        .with(csrf())
                        .param("sedeId", medellin.getId().toString())
                        .param("dia", LUNES.toString())
                        .param("fecha", LUNES.toString()))
                .andExpect(flash().attribute(
                                "mensajeExito", "2 horarios sin cita eliminados. Los que tienen cita se conservan."));

        assertThat(horarioRepository.findAll())
                .extracting(HorarioDisponible::getInicio)
                .containsExactly(LUNES.atTime(9, 0));
    }

    @Test
    void laPantallaMuestraLosHorariosLibresYOcupados() throws Exception {
        horarioRepository.save(new HorarioDisponible(medellin, LUNES.atTime(8, 0)));
        horarioRepository.save(new HorarioDisponible(medellin, LUNES.atTime(8, 30)));
        citaEn(medellin, LUNES.atTime(8, 30), EstadoCita.PENDIENTE);

        mockMvc.perform(get("/disponibilidad")
                        .with(RECEPCION)
                        .param("sedeId", medellin.getId().toString())
                        .param("fecha", LUNES.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Publicar horarios")))
                .andExpect(content().string(containsString("08:00")))
                .andExpect(content().string(containsString(">Libre<")))
                .andExpect(content().string(containsString(">Reservado<")));
    }

    @Test
    void cadaHorarioMuestraLoQueTieneSegunElEstadoDeLaCita() {
        LocalDateTime ayer = LocalDate.now().minusDays(1).atTime(9, 0);
        horarioRepository.save(new HorarioDisponible(medellin, ayer));
        horarioRepository.save(new HorarioDisponible(medellin, LUNES.atTime(8, 0)));
        horarioRepository.save(new HorarioDisponible(medellin, LUNES.atTime(8, 30)));
        horarioRepository.save(new HorarioDisponible(medellin, LUNES.atTime(9, 0)));
        horarioRepository.save(new HorarioDisponible(medellin, LUNES.atTime(9, 30)));
        horarioRepository.save(new HorarioDisponible(medellin, LUNES.atTime(10, 0)));
        citaEn(medellin, LUNES.atTime(8, 30), EstadoCita.PENDIENTE);
        citaEn(medellin, LUNES.atTime(9, 0), EstadoCita.REPROGRAMADA);
        citaEn(medellin, LUNES.atTime(9, 30), EstadoCita.FINALIZADA);
        citaEn(medellin, LUNES.atTime(10, 0), EstadoCita.SIN_ASISTENCIA);
        // A cancelled appointment leaves the time free.
        citaEn(medellin, LUNES.atTime(8, 0), EstadoCita.CANCELADA);

        assertThat(situaciones(ayer.toLocalDate())).containsExactly(DisponibilidadService.Situacion.PASADO);
        assertThat(situaciones(LUNES))
                .containsExactly(
                        DisponibilidadService.Situacion.LIBRE,
                        DisponibilidadService.Situacion.RESERVADO,
                        DisponibilidadService.Situacion.RESERVADO,
                        DisponibilidadService.Situacion.ATENDIDA,
                        DisponibilidadService.Situacion.NO_ASISTIO);
    }

    private java.util.List<DisponibilidadService.Situacion> situaciones(LocalDate dia) {
        return disponibilidadService.agenda(medellin.getId(), dia, 1).stream()
                .flatMap(d -> d.horarios().stream())
                .map(DisponibilidadService.Item::situacion)
                .toList();
    }

    @Test
    void laPantallaEtiquetaAtendidosYPasadosYNoDejaQuitarLosQueTienenCita() throws Exception {
        horarioRepository.save(new HorarioDisponible(medellin, LUNES.atTime(9, 30)));
        citaEn(medellin, LUNES.atTime(9, 30), EstadoCita.FINALIZADA);

        mockMvc.perform(get("/disponibilidad")
                        .with(RECEPCION)
                        .param("sedeId", medellin.getId().toString())
                        .param("fecha", LUNES.toString()))
                .andExpect(content().string(containsString("class=\"atendida\"")))
                .andExpect(content().string(containsString(">Atendida<")))
                .andExpect(content().string(not(containsString("Quitar 09:30"))));

        // An attended time is kept when removing a whole day.
        mockMvc.perform(post("/disponibilidad/eliminar-dia")
                .with(RECEPCION)
                .with(csrf())
                .param("sedeId", medellin.getId().toString())
                .param("dia", LUNES.toString())
                .param("fecha", LUNES.toString()));
        assertThat(horarioRepository.count()).isEqualTo(1);
    }

    @Test
    void soloRecepcionAdministraLaDisponibilidad() throws Exception {
        mockMvc.perform(get("/disponibilidad")).andExpect(redirectedUrl("/acceso?loginRequired"));
        mockMvc.perform(get("/disponibilidad").with(user("123").roles("CLIENTE")))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/disponibilidad")
                        .with(user("123").roles("CLIENTE"))
                        .with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    void elFragmentoListaSoloLosHorariosLibresDelDiaYLaSede() throws Exception {
        horarioRepository.save(new HorarioDisponible(medellin, LUNES.atTime(8, 0)));
        horarioRepository.save(new HorarioDisponible(medellin, LUNES.atTime(8, 30)));
        horarioRepository.save(new HorarioDisponible(bogota, LUNES.atTime(10, 0)));
        horarioRepository.save(new HorarioDisponible(medellin, LUNES.plusDays(1).atTime(11, 0)));
        citaEn(medellin, LUNES.atTime(8, 30), EstadoCita.PENDIENTE);

        for (RequestPostProcessor usuario :
                new RequestPostProcessor[] {RECEPCION, user("123").roles("CLIENTE")}) {
            mockMvc.perform(get("/citas/horarios")
                            .with(usuario)
                            .param("sedeId", medellin.getId().toString())
                            .param("fecha", LUNES.toString()))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("Selecciona un horario")))
                    .andExpect(content().string(containsString("value=\"" + LUNES.atTime(8, 0) + "\"")))
                    .andExpect(content()
                            .string(not(containsString(LUNES.atTime(8, 30).toString()))))
                    .andExpect(content()
                            .string(not(containsString(LUNES.atTime(10, 0).toString()))))
                    .andExpect(content().string(not(containsString("<html"))));
        }
        mockMvc.perform(get("/citas/horarios")
                        .with(RECEPCION)
                        .param("sedeId", bogota.getId().toString())
                        .param("fecha", LUNES.plusDays(3).toString()))
                .andExpect(content().string(containsString("No hay horarios disponibles ese día")));
        mockMvc.perform(get("/citas/horarios")).andExpect(redirectedUrl("/acceso?loginRequired"));
        mockMvc.perform(get("/citas/horarios").with(RECEPCION)).andExpect(status().isBadRequest());
    }

    @Test
    void noSePuedeAgendarEnUnaHoraQueNoFuePublicada() throws Exception {
        horarioRepository.save(new HorarioDisponible(medellin, LUNES.atTime(8, 0)));

        mockMvc.perform(post("/citas")
                        .with(RECEPCION)
                        .with(csrf())
                        .param("customerName", "Ana Pérez")
                        .param("customerDni", "dni-1")
                        .param("customerTelephone", "555")
                        .param("petName", "Luna")
                        .param("petBreed", "Mestiza")
                        .param("species", "PERRO")
                        .param("birthDate", "2020-01-15")
                        .param("sede", medellin.getId().toString())
                        .param("service", "CONSULTA_GENERAL")
                        .param("appointmentDateTime", LUNES.atTime(8, 17).toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Elige uno de los horarios disponibles de la sede.")));

        assertThat(citaRepository.count()).isZero();
    }

    @Test
    void laCargaDeEjemploPublicaDiasHabilesEnCadaSedeYNoDuplica() {
        HorarioDataLoader cargador = new HorarioDataLoader(sedeRepository, horarioRepository, disponibilidadService);

        cargador.run(null);
        long total = horarioRepository.count();

        assertThat(total).isPositive();
        assertThat(horariosDe(medellin)).isEqualTo(horariosDe(bogota)).isPositive();
        assertThat(horarioRepository.findAll())
                .extracting(horario -> horario.getInicio().getDayOfWeek())
                .doesNotContain(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY);
        assertThat(horarioRepository.findAll())
                .extracting(horario -> horario.getInicio().toLocalTime())
                .allMatch(hora -> !hora.isBefore(LocalTime.of(8, 0)) && !hora.isAfter(LocalTime.of(16, 30)));

        cargador.run(null);
        assertThat(horarioRepository.count()).isEqualTo(total);
    }
}

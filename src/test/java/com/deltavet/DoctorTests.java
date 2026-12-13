package com.deltavet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.deltavet.config.DoctorPruebaDataLoader;
import com.deltavet.model.Cita;
import com.deltavet.model.Cliente;
import com.deltavet.model.Doctor;
import com.deltavet.model.Especie;
import com.deltavet.model.EstadoCita;
import com.deltavet.model.HorarioDisponible;
import com.deltavet.model.Mascota;
import com.deltavet.model.Sede;
import com.deltavet.model.TipoServicio;
import com.deltavet.model.UserRole;
import com.deltavet.repository.CitaRepository;
import com.deltavet.repository.ClienteRepository;
import com.deltavet.repository.DoctorRepository;
import com.deltavet.repository.HorarioDisponibleRepository;
import com.deltavet.repository.MascotaRepository;
import com.deltavet.repository.NotificacionRepository;
import com.deltavet.repository.SedeRepository;
import com.deltavet.repository.UserAccountRepository;
import com.deltavet.service.CitaService;
import com.deltavet.service.DoctorService;
import com.deltavet.service.RegistrationService;
import jakarta.persistence.EntityManager;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class DoctorTests {
    private static final RequestPostProcessor RECEPCION = user("recepcionista").roles("RECEPCIONISTA");
    private static final String CLAVE = "clave-segura";
    // Beto inside an assignment form (the filter at the top lists every doctor, so it is not what is checked).
    private static final String ASIGNACION_CON_BETO = "(?s).*class=\"asignar-doctor\"(?:(?!</form>).)*Dr[.] Beto Gil.*";

    private final LocalDateTime hora = LocalDateTime.now().plusDays(20).truncatedTo(ChronoUnit.MINUTES);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DoctorService doctorService;

    @Autowired
    private CitaService citaService;

    @Autowired
    private RegistrationService registrationService;

    @Autowired
    private DoctorRepository doctorRepository;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private CitaRepository citaRepository;

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private MascotaRepository mascotaRepository;

    @Autowired
    private SedeRepository sedeRepository;

    @Autowired
    private HorarioDisponibleRepository horarioRepository;

    @Autowired
    private NotificacionRepository notificacionRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    private Sede medellin;
    private Sede bogota;
    private Doctor ana;
    private Doctor beto;
    private Cita cita;

    @BeforeEach
    void crearDoctoresYUnaCita() {
        medellin = sedeRepository.findAll().get(0);
        bogota = sedeRepository.findAll().get(1);
        ana = doctorService.crear("Dra. Ana Ríos", "111", CLAVE, Set.of(medellin, bogota));
        beto = doctorService.crear("Dr. Beto Gil", "222", CLAVE, Set.of(medellin));
        registrationService.register("Ana Pérez", "12345678", "555123456", CLAVE);
        cita = nuevaCita("12345678", "Luna", medellin, hora);
    }

    private Cita nuevaCita(String dni, String mascota, Sede sede, LocalDateTime fecha) {
        Cliente cliente = clienteRepository.findByDniIgnoreCase(dni).orElseThrow();
        Mascota pet = new Mascota();
        pet.setCliente(cliente);
        pet.setNombre(mascota);
        pet.setRaza("Mestiza");
        pet.setEspecie(Especie.PERRO);
        pet.setFechaNacimiento(LocalDate.of(2020, 1, 15));
        Cita nueva = new Cita();
        nueva.setCliente(cliente);
        nueva.setMascota(mascotaRepository.save(pet));
        nueva.setSede(sede);
        nueva.setServicio(TipoServicio.CONSULTA_GENERAL);
        nueva.setFechaHora(fecha);
        return citaRepository.save(nueva);
    }

    private MockHttpSession iniciarSesion(String usuario) throws Exception {
        return (MockHttpSession) mockMvc.perform(
                        post("/login").with(csrf()).param("username", usuario).param("password", CLAVE))
                .andReturn()
                .getRequest()
                .getSession(false);
    }

    private Cita recargar(Cita objetivo) {
        entityManager.flush();
        entityManager.clear();
        return citaRepository.findById(objetivo.getId()).orElseThrow();
    }

    /** Appointments cannot be created in the past, so the date is moved straight in the database. */
    private void yaEmpezo(Cita objetivo) {
        entityManager.flush();
        jdbcTemplate.update(
                "update cita set fecha_hora = ? where id = ?",
                Timestamp.valueOf(LocalDateTime.now().minusHours(2)),
                objetivo.getId());
        entityManager.clear();
    }

    private ResultActions asignar(Cita objetivo, Doctor doctor) throws Exception {
        return mockMvc.perform(post("/citas/{id}/doctor", objetivo.getId())
                .with(RECEPCION)
                .with(csrf())
                .param("origen", "reportes")
                .param("doctorId", doctor == null ? "" : doctor.getId().toString()));
    }

    private ResultActions atender(MockHttpSession sesion, Cita objetivo, String accion, String observacion)
            throws Exception {
        return mockMvc.perform(post("/doctor/citas/{id}/atencion", objetivo.getId())
                .session(sesion)
                .with(csrf())
                .param("accion", accion)
                .param("observacion", observacion)
                .param("desde", "")
                .param("hasta", "")
                .param("estado", ""));
    }

    // ---------------------------------------------------------------- reception manages doctors

    @Test
    void recepcionCreaUnDoctorQueLuegoIniciaSesionEnSuAgenda() throws Exception {
        mockMvc.perform(post("/doctores")
                        .with(RECEPCION)
                        .with(csrf())
                        .param("nombre", "Dra. Carla Mora")
                        .param("usuario", "333")
                        .param("password", CLAVE)
                        .param("sedes", bogota.getId().toString()))
                .andExpect(redirectedUrl("/doctores"))
                .andExpect(flash().attribute("mensajeExito", "Doctor creado. Ya puede iniciar sesión."));

        var cuenta = userAccountRepository.findByUsername("333").orElseThrow();
        assertThat(cuenta.getRole()).isEqualTo(UserRole.DOCTOR);
        assertThat(cuenta.getDoctor().getNombre()).isEqualTo("Dra. Carla Mora");
        assertThat(cuenta.getDoctor().atiendeEn(bogota)).isTrue();
        assertThat(cuenta.getDoctor().atiendeEn(medellin)).isFalse();
        mockMvc.perform(post("/login").with(csrf()).param("username", "333").param("password", CLAVE))
                .andExpect(redirectedUrl("/doctor/citas"));
    }

    @Test
    void rechazaDatosInvalidosAlCrearUnDoctor() throws Exception {
        long antes = doctorRepository.count();
        mockMvc.perform(post("/doctores")
                        .with(RECEPCION)
                        .with(csrf())
                        .param("nombre", "Otro")
                        .param("usuario", "12345678")
                        .param("password", CLAVE)
                        .param("sedes", medellin.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Ya existe una cuenta con ese usuario.")));
        mockMvc.perform(post("/doctores")
                        .with(RECEPCION)
                        .with(csrf())
                        .param("nombre", "")
                        .param("usuario", "")
                        .param("password", "corta"))
                .andExpect(content().string(containsString("Este campo no puede estar vacío.")))
                .andExpect(content().string(containsString("La contraseña debe tener entre 8 y 72 caracteres.")))
                .andExpect(content().string(containsString("Elige al menos una sede.")));

        assertThat(doctorRepository.count()).isEqualTo(antes);
    }

    @Test
    void soloRecepcionGestionaDoctores() throws Exception {
        for (RequestPostProcessor usuario : new RequestPostProcessor[] {
            user("111").roles("DOCTOR"), user("123").roles("CLIENTE")
        }) {
            mockMvc.perform(get("/doctores").with(usuario)).andExpect(status().isForbidden());
            mockMvc.perform(post("/doctores").with(usuario).with(csrf())).andExpect(status().isForbidden());
            mockMvc.perform(post("/doctores/{id}/activo", ana.getId())
                            .with(usuario)
                            .with(csrf())
                            .param("activo", "false"))
                    .andExpect(status().isForbidden());
        }
        mockMvc.perform(get("/doctores")).andExpect(redirectedUrl("/acceso?loginRequired"));
        mockMvc.perform(get("/doctores").with(RECEPCION))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Dra. Ana Ríos")));
    }

    @Test
    void desactivarUnDoctorBloqueaSuAccesoYLiberaSusCitasProximas() throws Exception {
        asignar(cita, ana);

        mockMvc.perform(post("/doctores/{id}/activo", ana.getId())
                        .with(RECEPCION)
                        .with(csrf())
                        .param("activo", "false"))
                .andExpect(flash().attribute(
                                "mensajeExito", "Doctor desactivado. 1 citas próximas quedaron sin doctor asignado."));

        assertThat(recargar(cita).getDoctor()).isNull();
        mockMvc.perform(post("/login").with(csrf()).param("username", "111").param("password", CLAVE))
                .andExpect(redirectedUrl("/acceso?error"));

        mockMvc.perform(post("/doctores/{id}/activo", ana.getId())
                .with(RECEPCION)
                .with(csrf())
                .param("activo", "true"));
        mockMvc.perform(post("/login").with(csrf()).param("username", "111").param("password", CLAVE))
                .andExpect(redirectedUrl("/doctor/citas"));
    }

    @Test
    void cambiarLasSedesLiberaLasCitasDeLasSedesQueYaNoAtiende() throws Exception {
        asignar(cita, ana);

        mockMvc.perform(post("/doctores/{id}/sedes", ana.getId())
                        .with(RECEPCION)
                        .with(csrf())
                        .param("sedes", bogota.getId().toString()))
                .andExpect(flash().attribute(
                                "mensajeExito", "Sedes actualizadas. 1 citas próximas quedaron sin doctor asignado."));
        assertThat(recargar(cita).getDoctor()).isNull();

        mockMvc.perform(post("/doctores/{id}/sedes", ana.getId())
                        .with(RECEPCION)
                        .with(csrf()))
                .andExpect(flash().attribute("mensajeError", "El doctor debe atender en al menos una sede."));
    }

    // ---------------------------------------------------------------- reception assigns the doctor

    @Test
    void recepcionAsignaYQuitaElDoctorYElClienteRecibeUnAviso() throws Exception {
        asignar(cita, ana).andExpect(flash().attribute("mensajeExito", "Doctor asignado: Dra. Ana Ríos."));

        assertThat(recargar(cita).getDoctor().getId()).isEqualTo(ana.getId());
        assertThat(notificacionRepository.findAllByClienteIdAndLeidaFalseOrderByCreadaEnDesc(
                        cita.getCliente().getId()))
                .singleElement()
                .satisfies(aviso -> assertThat(aviso.getMensaje()).contains("será atendida por Dra. Ana Ríos"));

        asignar(cita, null).andExpect(flash().attribute("mensajeExito", "La cita quedó sin doctor asignado."));
        assertThat(recargar(cita).getDoctor()).isNull();
    }

    @Test
    void rechazaAsignacionesInvalidas() throws Exception {
        // A doctor who does not cover the branch of the appointment.
        Cita enBogota = nuevaCita("12345678", "Nube", bogota, hora.plusDays(1));
        asignar(enBogota, beto).andExpect(flash().attribute("mensajeError", "El doctor no atiende en Sede Bogotá."));

        // A deactivated doctor.
        doctorService.cambiarActivo(beto.getId(), false);
        asignar(cita, beto).andExpect(flash().attribute("mensajeError", "El doctor no está disponible."));

        // A doctor who already has an appointment at that time, even in another branch.
        asignar(cita, ana);
        Cita mismaHora = nuevaCita("12345678", "Toby", bogota, hora);
        asignar(mismaHora, ana).andExpect(flash().attribute("mensajeError", "El doctor ya tiene una cita a esa hora."));

        // An appointment that is no longer active.
        cita.setEstado(EstadoCita.FINALIZADA);
        citaRepository.save(cita);
        asignar(cita, ana)
                .andExpect(flash().attribute(
                                "mensajeError", "Solo se puede asignar doctor a citas pendientes o reprogramadas."));

        assertThat(recargar(enBogota).getDoctor()).isNull();
        assertThat(recargar(mismaHora).getDoctor()).isNull();
    }

    @Test
    void soloRecepcionAsignaDoctores() throws Exception {
        for (RequestPostProcessor usuario : new RequestPostProcessor[] {
            user("111").roles("DOCTOR"), user("123").roles("CLIENTE")
        }) {
            mockMvc.perform(post("/citas/{id}/doctor", cita.getId())
                            .with(usuario)
                            .with(csrf())
                            .param("doctorId", ana.getId().toString()))
                    .andExpect(status().isForbidden());
        }
        assertThat(recargar(cita).getDoctor()).isNull();
    }

    @Test
    void alReprogramarElDoctorSeConservaSiEstaLibreYSeSueltaSiNo() {
        horarioRepository.save(new HorarioDisponible(medellin, hora.plusDays(1)));
        horarioRepository.save(new HorarioDisponible(medellin, hora.plusDays(2)));
        citaService.asignarDoctor(cita.getId(), ana.getId());

        var libre = citaService.reprogramar(cita.getId(), null, hora.plusDays(1), "Cambio de agenda");
        assertThat(libre.mensaje()).isEqualTo("Cita reprogramada correctamente.");
        assertThat(recargar(cita).getDoctor().getId()).isEqualTo(ana.getId());

        // Ana already has an appointment in the other branch at the new time.
        nuevaCita("12345678", "Nube", bogota, hora.plusDays(2));
        Cita ocupada = citaRepository.findAll().stream()
                .filter(c -> c.getMascota().getNombre().equals("Nube"))
                .findFirst()
                .orElseThrow();
        citaService.asignarDoctor(ocupada.getId(), ana.getId());
        var ocupadaResultado = citaService.reprogramar(cita.getId(), null, hora.plusDays(2), "Otro cambio");
        assertThat(ocupadaResultado.mensaje()).contains("quedó sin doctor");
        assertThat(recargar(cita).getDoctor()).isNull();
    }

    @Test
    void elClienteVeElDoctorAsignadoOQueEstaPorAsignar() throws Exception {
        MockHttpSession cliente = iniciarSesion("12345678");
        mockMvc.perform(get("/citas/mis-citas").session(cliente))
                .andExpect(content().string(containsString("Doctor por asignar")));

        asignar(cita, ana);
        mockMvc.perform(get("/citas/mis-citas").session(cliente))
                .andExpect(content().string(containsString("Doctor: Dra. Ana Ríos")))
                .andExpect(content().string(not(containsString("Doctor por asignar"))));
    }

    // ---------------------------------------------------------------- the doctor's agenda

    @Test
    void elDoctorVeSoloLasCitasQueLeAsignaron() throws Exception {
        registrationService.register("Luis Gómez", "87654321", "555222333", CLAVE);
        Cita deBeto = nuevaCita("87654321", "Toby", medellin, hora.plusDays(1));
        nuevaCita("87654321", "SinDoctor", medellin, hora.plusDays(2));
        asignar(cita, ana);
        asignar(deBeto, beto);

        mockMvc.perform(get("/doctor/citas").session(iniciarSesion("111")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Mi agenda")))
                .andExpect(content().string(containsString("Luna")))
                .andExpect(content().string(containsString("Ana Pérez")))
                .andExpect(content().string(not(containsString("Toby"))))
                .andExpect(content().string(not(containsString("SinDoctor"))));
    }

    @Test
    void laAgendaSeFiltraPorFechaYEstado() throws Exception {
        Cita otra = nuevaCita("12345678", "Nube", medellin, hora.plusDays(5));
        asignar(cita, ana);
        asignar(otra, ana);
        otra.setEstado(EstadoCita.FINALIZADA);
        citaRepository.save(otra);
        MockHttpSession sesion = iniciarSesion("111");

        mockMvc.perform(get("/doctor/citas").session(sesion).param("estado", "FINALIZADA"))
                .andExpect(content().string(containsString("Nube")))
                .andExpect(content().string(not(containsString("Luna"))));
        mockMvc.perform(get("/doctor/citas")
                        .session(sesion)
                        .param("desde", hora.toLocalDate().toString())
                        .param("hasta", hora.toLocalDate().toString()))
                .andExpect(content().string(containsString("Luna")))
                .andExpect(content().string(not(containsString("Nube"))));
        mockMvc.perform(get("/doctor/citas")
                        .session(sesion)
                        .param("hasta", hora.toLocalDate().minusDays(1).toString()))
                .andExpect(content().string(containsString("No tienes citas asignadas con estos filtros.")));
    }

    @Test
    void elDoctorFinalizaLaAtencionConUnaObservacion() throws Exception {
        asignar(cita, ana);
        MockHttpSession sesion = iniciarSesion("111");

        // Not before the appointment starts.
        atender(sesion, cita, "FINALIZAR", "Revisión completa")
                .andExpect(flash().attribute("mensajeError", "Aún no es la hora de la cita."));

        yaEmpezo(cita);
        atender(sesion, cita, "FINALIZAR", "  ")
                .andExpect(flash().attribute("mensajeError", "Escribe la observación de la atención."));
        atender(sesion, cita, "FINALIZAR", "x".repeat(1001))
                .andExpect(flash().attribute("mensajeError", "La observación no puede superar 1000 caracteres."));
        assertThat(recargar(cita).getEstado()).isEqualTo(EstadoCita.PENDIENTE);

        atender(sesion, cita, "FINALIZAR", "  Vacunas al día, sin novedades  ")
                .andExpect(flash().attribute("mensajeExito", "Atención registrada."))
                .andExpect(redirectedUrl("/doctor/citas?desde=&hasta=&estado="));
        Cita guardada = recargar(cita);
        assertThat(guardada.getEstado()).isEqualTo(EstadoCita.FINALIZADA);
        assertThat(guardada.getObservacion()).isEqualTo("Vacunas al día, sin novedades");

        // It cannot be finalised twice, but the note can be edited (and not emptied).
        atender(sesion, cita, "FINALIZAR", "otra")
                .andExpect(flash().attribute("mensajeError", "Esta cita ya no está pendiente."));
        atender(sesion, cita, "OBSERVACION", "Se recomienda control en 6 meses")
                .andExpect(flash().attribute("mensajeExito", "Observación guardada."));
        assertThat(recargar(cita).getObservacion()).isEqualTo("Se recomienda control en 6 meses");
        atender(sesion, cita, "OBSERVACION", "")
                .andExpect(flash().attribute("mensajeError", "Escribe la observación de la atención."));
    }

    @Test
    void elDoctorRegistraLaInasistenciaSinObservacionObligatoria() throws Exception {
        asignar(cita, ana);
        yaEmpezo(cita);

        atender(iniciarSesion("111"), cita, "NO_ASISTIO", "")
                .andExpect(flash().attribute("mensajeExito", "Inasistencia registrada."));

        assertThat(recargar(cita).getEstado()).isEqualTo(EstadoCita.SIN_ASISTENCIA);
        assertThat(recargar(cita).getObservacion()).isNull();
    }

    @Test
    void noSePuedeEditarLaObservacionDeUnaCitaQueTodaviaNoSeAtendio() throws Exception {
        asignar(cita, ana);
        yaEmpezo(cita);

        atender(iniciarSesion("111"), cita, "OBSERVACION", "nota")
                .andExpect(
                        flash().attribute("mensajeError", "Primero marca la cita como atendida o como inasistencia."));
    }

    @Test
    void unDoctorNoPuedeTocarCitasAjenasNiCanceladas() throws Exception {
        asignar(cita, ana);
        yaEmpezo(cita);

        atender(iniciarSesion("222"), cita, "FINALIZAR", "nota")
                .andExpect(flash().attribute("mensajeError", "No se encontró la cita."));
        assertThat(recargar(cita).getEstado()).isEqualTo(EstadoCita.PENDIENTE);

        Cita sinDoctor = nuevaCita("12345678", "Nube", medellin, hora.plusDays(1));
        atender(iniciarSesion("111"), sinDoctor, "FINALIZAR", "nota")
                .andExpect(flash().attribute("mensajeError", "No se encontró la cita."));

        cita = recargar(cita);
        cita.setEstado(EstadoCita.CANCELADA);
        citaRepository.save(cita);
        atender(iniciarSesion("111"), cita, "FINALIZAR", "nota")
                .andExpect(flash().attribute("mensajeError", "La cita está cancelada."));
    }

    @Test
    void cadaRolSoloEntraAEsAreaYElDoctorNoUsaLasDeLosDemas() throws Exception {
        for (String ruta :
                new String[] {"/reportes", "/disponibilidad", "/citas/crear", "/doctores", "/citas/mis-citas"}) {
            mockMvc.perform(get(ruta).with(user("111").roles("DOCTOR"))).andExpect(status().isForbidden());
        }
        for (String metodo : new String[] {"cancelar", "atendido"}) {
            mockMvc.perform(post("/citas/{id}/" + metodo, cita.getId())
                            .with(user("111").roles("DOCTOR"))
                            .with(csrf()))
                    .andExpect(status().isForbidden());
        }
        mockMvc.perform(get("/doctor/citas").with(RECEPCION)).andExpect(status().isForbidden());
        mockMvc.perform(get("/doctor/citas").with(user("123").roles("CLIENTE"))).andExpect(status().isForbidden());
        mockMvc.perform(get("/doctor/citas")).andExpect(redirectedUrl("/acceso?loginRequired"));
    }

    @Test
    void laAgendaOfreceLosControlesSegunElMomentoYElEstadoDeLaCita() throws Exception {
        asignar(cita, ana);
        MockHttpSession sesion = iniciarSesion("111");

        // Before the start time there is nothing to fill in.
        mockMvc.perform(get("/doctor/citas").session(sesion))
                .andExpect(content().string(containsString("Podrás registrar la atención desde la hora de la cita.")))
                .andExpect(content().string(not(containsString("value=\"FINALIZAR\""))));

        // Once it started the doctor can finish it or mark the no-show, with a note.
        yaEmpezo(cita);
        mockMvc.perform(get("/doctor/citas").session(sesion).param("desde", ""))
                .andExpect(content().string(containsString("name=\"observacion\"")))
                .andExpect(content().string(containsString("value=\"FINALIZAR\"")))
                .andExpect(content().string(containsString("value=\"NO_ASISTIO\"")))
                .andExpect(content().string(not(containsString("value=\"OBSERVACION\""))));

        // After it is attended only the note can be edited, and it is shown filled in.
        atender(sesion, cita, "FINALIZAR", "Sin novedades");
        mockMvc.perform(get("/doctor/citas").session(sesion).param("desde", ""))
                .andExpect(content().string(containsString("Sin novedades")))
                .andExpect(content().string(containsString("value=\"OBSERVACION\"")))
                .andExpect(content().string(not(containsString("value=\"FINALIZAR\""))));
    }

    @Test
    void elMenuDelDoctorMuestraSuNombreYNoOfreceAgendar() throws Exception {
        mockMvc.perform(get("/doctor/citas").session(iniciarSesion("111")))
                .andExpect(content().string(containsString(">Dra. Ana Ríos</summary>")))
                .andExpect(content().string(containsString("Mi agenda")))
                .andExpect(content().string(not(containsString("Agendar cita"))))
                .andExpect(content().string(not(containsString("Reportes"))));
    }

    // ---------------------------------------------------------------- reception's attended button and reports

    @Test
    void recepcionYaNoMarcaAtendidoUnaCitaConDoctor() throws Exception {
        asignar(cita, ana);

        mockMvc.perform(post("/citas/{id}/atendido", cita.getId())
                        .with(RECEPCION)
                        .with(csrf())
                        .param("origen", "reportes"))
                .andExpect(flash().attribute("mensajeError", "Esta cita tiene doctor asignado: la atiende el doctor."));
        assertThat(recargar(cita).getEstado()).isEqualTo(EstadoCita.PENDIENTE);

        mockMvc.perform(get("/reportes")
                        .with(RECEPCION)
                        .param("doctorId", ana.getId().toString()))
                .andExpect(content().string(not(containsString("accion-atendido"))));

        // Without a doctor reception keeps the button.
        asignar(cita, null);
        mockMvc.perform(post("/citas/{id}/atendido", cita.getId())
                        .with(RECEPCION)
                        .with(csrf())
                        .param("origen", "reportes"))
                .andExpect(flash().attribute("mensajeExito", "Cita marcada como atendida."));
    }

    @Test
    void elReporteAsignaFiltraYExportaPorDoctor() throws Exception {
        Cita enBogota = nuevaCita("12345678", "Nube", bogota, hora.plusDays(1));
        asignar(enBogota, ana);

        // Only the doctors of each branch are offered for its appointments.
        mockMvc.perform(get("/reportes")
                        .with(RECEPCION)
                        .param("sedeId", medellin.getId().toString()))
                .andExpect(content().string(containsString("Asignar doctor")))
                .andExpect(content().string(matchesPattern(ASIGNACION_CON_BETO)));
        mockMvc.perform(get("/reportes")
                        .with(RECEPCION)
                        .param("sedeId", bogota.getId().toString()))
                .andExpect(content().string(containsString("Asignar doctor")))
                .andExpect(content().string(not(matchesPattern(ASIGNACION_CON_BETO))));
        mockMvc.perform(get("/reportes").with(RECEPCION).param("doctorId", "0"))
                .andExpect(content().string(containsString("Doctor: Sin asignar")))
                .andExpect(content().string(containsString("Total de citas: <strong>1</strong>")))
                .andExpect(content().string(containsString("Luna")))
                .andExpect(content().string(not(containsString("<td>Nube</td>"))));
        mockMvc.perform(get("/reportes")
                        .with(RECEPCION)
                        .param("doctorId", ana.getId().toString()))
                .andExpect(content().string(containsString("Doctor: Dra. Ana Ríos")))
                .andExpect(content().string(containsString("<td>Nube</td>")))
                .andExpect(content().string(not(containsString("<td>Luna</td>"))));

        mockMvc.perform(get("/reportes/descargar").with(RECEPCION))
                .andExpect(content().string(containsString("\"Estado\";\"Doctor\"")))
                .andExpect(content().string(containsString("\"Sin asignar\"")))
                .andExpect(content().string(containsString("\"Dra. Ana Ríos\"")));
        mockMvc.perform(get("/reportes/descargar")
                        .with(RECEPCION)
                        .param("doctorId", ana.getId().toString()))
                .andExpect(content().string(not(containsString("\"Sin asignar\""))));
    }

    // ---------------------------------------------------------------- demo doctor

    @Test
    void laCargaDeUnDoctorDePruebaLoCreaEnTodasLasSedesYNoSeDuplica() throws Exception {
        DoctorPruebaDataLoader cargador =
                new DoctorPruebaDataLoader(doctorService, sedeRepository, userAccountRepository);
        long antes = doctorRepository.count();

        cargador.run(null);
        cargador.run(null);

        assertThat(doctorRepository.count()).isEqualTo(antes + 1);
        Doctor prueba =
                userAccountRepository.findByUsername("987654321").orElseThrow().getDoctor();
        assertThat(prueba.getSedes()).hasSize(sedeRepository.findAll().size());
        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("username", "987654321")
                        .param("password", "prueba123"))
                .andExpect(redirectedUrl("/doctor/citas"));
    }
}

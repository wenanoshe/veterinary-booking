package com.deltavet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.deltavet.form.ReporteFiltro;
import com.deltavet.model.Cita;
import com.deltavet.model.Cliente;
import com.deltavet.model.Especie;
import com.deltavet.model.EstadoCita;
import com.deltavet.model.Mascota;
import com.deltavet.model.Sede;
import com.deltavet.model.TipoServicio;
import com.deltavet.repository.CitaRepository;
import com.deltavet.repository.ClienteRepository;
import com.deltavet.repository.MascotaRepository;
import com.deltavet.repository.SedeRepository;
import com.deltavet.service.ReporteService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ReporteTests {
    private static final LocalDate DIA = LocalDate.now().plusDays(60);
    private static final RequestPostProcessor RECEPCION = user("recepcionista").roles("RECEPCIONISTA");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ReporteService reporteService;

    @Autowired
    private CitaRepository citaRepository;

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private MascotaRepository mascotaRepository;

    @Autowired
    private SedeRepository sedeRepository;

    private Sede primera;
    private Sede segunda;
    private Cita inicio;
    private Cita fin;
    private Cita despues;

    @BeforeEach
    void crearCitas() {
        citaRepository.deleteAll();
        primera = sedeRepository.findAll().get(0);
        segunda = sedeRepository.findAll().get(1);
        inicio = cita("Ana Pérez", primera, DIA.atStartOfDay(), TipoServicio.CONSULTA_GENERAL, EstadoCita.PENDIENTE);
        fin = cita("=1+1", segunda, DIA.atTime(23, 59), TipoServicio.VACUNACION, EstadoCita.CANCELADA);
        despues = cita(
                "Luis Gómez", primera, DIA.plusDays(1).atStartOfDay(), TipoServicio.VACUNACION, EstadoCita.PENDIENTE);
    }

    private Cita cita(String nombre, Sede sede, LocalDateTime fechaHora, TipoServicio servicio, EstadoCita estado) {
        Cliente cliente = new Cliente();
        cliente.setNombre(nombre);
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
        cita.setServicio(servicio);
        cita.setFechaHora(fechaHora);
        // No screen changes the status yet, so the entity has no setter.
        ReflectionTestUtils.setField(cita, "estado", estado);
        return citaRepository.save(cita);
    }

    @Test
    void sinFiltrosListaTodoEnOrdenConSuResumen() {
        var reporte = reporteService.consultar(new ReporteFiltro());

        assertThat(reporte.citas()).containsExactly(inicio, fin, despues);
        assertThat(reporte.porSede()).containsEntry(primera.getNombre(), 2L).containsEntry(segunda.getNombre(), 1L);
        assertThat(reporte.porEstado()).containsEntry("Pendiente", 2L).containsEntry("Finalizada", 0L);
        assertThat(reporte.porServicio()).containsEntry("Vacunación", 2L);
    }

    @Test
    void filtraPorSedeEstadoYServicio() {
        ReporteFiltro porSede = new ReporteFiltro();
        porSede.setSedeId(segunda.getId());
        assertThat(reporteService.consultar(porSede).citas()).containsExactly(fin);

        ReporteFiltro porEstado = new ReporteFiltro();
        porEstado.setEstado(EstadoCita.PENDIENTE);
        assertThat(reporteService.consultar(porEstado).citas()).containsExactly(inicio, despues);

        ReporteFiltro porServicio = new ReporteFiltro();
        porServicio.setServicio(TipoServicio.VACUNACION);
        assertThat(reporteService.consultar(porServicio).citas()).containsExactly(fin, despues);

        porServicio.setSedeId(primera.getId());
        porServicio.setEstado(EstadoCita.PENDIENTE);
        assertThat(reporteService.consultar(porServicio).citas()).containsExactly(despues);
    }

    @Test
    void elPeriodoIncluyeLosDosDiasCompletos() {
        ReporteFiltro filtro = new ReporteFiltro();
        filtro.setDesde(DIA);
        filtro.setHasta(DIA);
        assertThat(reporteService.consultar(filtro).citas()).containsExactly(inicio, fin);

        filtro.setDesde(DIA.plusDays(1));
        filtro.setHasta(null);
        assertThat(reporteService.consultar(filtro).citas()).containsExactly(despues);
    }

    @Test
    void soloRecepcionPuedeEntrar() throws Exception {
        for (String ruta : new String[] {"/reportes", "/reportes/descargar"}) {
            mockMvc.perform(get(ruta)).andExpect(redirectedUrl("/acceso?loginRequired"));
            mockMvc.perform(get(ruta).with(user("123").roles("CLIENTE"))).andExpect(status().isForbidden());
        }
    }

    @Test
    void muestraResultadosYConservaLosFiltrosEnLaDescarga() throws Exception {
        mockMvc.perform(get("/reportes")
                        .with(RECEPCION)
                        .param("sedeId", segunda.getId().toString())
                        .param("desde", DIA.toString())
                        .param("hasta", "")
                        .param("estado", "")
                        .param("servicio", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Total de citas: <strong>1</strong>")))
                .andExpect(content()
                        .string(containsString("/reportes/descargar?sedeId=" + segunda.getId() + "&amp;desde=" + DIA)));
    }

    @Test
    void descargaCsvFiltradoSinFormulas() throws Exception {
        mockMvc.perform(get("/reportes/descargar").with(RECEPCION).param("servicio", "VACUNACION"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("reporte-citas.csv")))
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andExpect(content().string(containsString("\uFEFF\"Fecha y hora\";\"Sede\"")))
                .andExpect(content().string(containsString("\"'=1+1\"")))
                .andExpect(content().string(containsString("\"Luis Gómez\"")))
                .andExpect(content().string(not(containsString("Ana Pérez"))));
    }

    @Test
    void losFiltrosEstanOcultosPorDefectoYSeResumenCuandoHayAlguno() throws Exception {
        mockMvc.perform(get("/reportes").with(RECEPCION))
                .andExpect(content().string(containsString("<details class=\"filtros-reporte\"")))
                .andExpect(content().string(not(containsString("<details class=\"filtros-reporte\" open"))))
                .andExpect(content().string(not(containsString("filtros-activos"))))
                .andExpect(content().string(not(containsString("badge-filtros"))));

        mockMvc.perform(get("/reportes")
                        .with(RECEPCION)
                        .param("estado", "CANCELADA")
                        .param("desde", DIA.toString()))
                .andExpect(content().string(not(containsString("<details class=\"filtros-reporte\" open"))))
                .andExpect(content().string(containsString("badge-filtros")))
                .andExpect(content().string(containsString("Estado: Cancelada")))
                .andExpect(content().string(containsString("Desde: ")));
    }

    @Test
    void losFiltrosSeAbrenSiHayUnError() throws Exception {
        mockMvc.perform(get("/reportes")
                        .with(RECEPCION)
                        .param("desde", DIA.toString())
                        .param("hasta", DIA.minusDays(1).toString()))
                .andExpect(content().string(containsString("<details class=\"filtros-reporte\"")))
                .andExpect(content().string(containsString("open=\"open\"")));
    }

    @Test
    void alReprogramarSoloSeEligeLaFechaYLosHorariosSalenDeLaSedeDeLaCita() throws Exception {
        mockMvc.perform(get("/reportes")
                        .with(RECEPCION)
                        .param("sedeId", primera.getId().toString()))
                .andExpect(content().string(containsString("class=\"acciones-fecha fecha-reprogramar\" type=\"date\"")))
                .andExpect(content().string(containsString("data-sede=\"" + primera.getId() + "\"")))
                .andExpect(content().string(containsString("name=\"nuevaFechaHora\"")))
                .andExpect(content().string(containsString("Elige primero la fecha")))
                .andExpect(content().string(not(containsString("datetime-local"))));
    }

    @Test
    void sinResultadosNoOfreceDescarga() throws Exception {
        mockMvc.perform(get("/reportes").with(RECEPCION).param("estado", "FINALIZADA"))
                .andExpect(content().string(containsString("No hay citas que coincidan")))
                .andExpect(content().string(not(containsString("Descargar CSV"))));
        mockMvc.perform(get("/reportes/descargar").with(RECEPCION).param("estado", "FINALIZADA"))
                .andExpect(status().isNoContent());
    }

    @Test
    void rechazaPeriodosYValoresNoValidos() throws Exception {
        mockMvc.perform(get("/reportes")
                        .with(RECEPCION)
                        .param("desde", DIA.toString())
                        .param("hasta", DIA.minusDays(1).toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Revisa el periodo")));
        mockMvc.perform(get("/reportes").with(RECEPCION).param("estado", "OTRO"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("hay valores no válidos")));
        mockMvc.perform(get("/reportes/descargar").with(RECEPCION).param("desde", "ayer"))
                .andExpect(status().isBadRequest());
    }
}

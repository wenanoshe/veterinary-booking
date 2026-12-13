package com.deltavet.controller;

import com.deltavet.form.CitaForm;
import com.deltavet.model.Cita;
import com.deltavet.model.Cliente;
import com.deltavet.model.Especie;
import com.deltavet.model.EstadoCita;
import com.deltavet.model.HorarioDisponible;
import com.deltavet.model.Mascota;
import com.deltavet.model.TipoServicio;
import com.deltavet.model.UserAccount;
import com.deltavet.model.UserRole;
import com.deltavet.repository.CitaRepository;
import com.deltavet.repository.ClienteRepository;
import com.deltavet.repository.HorarioDisponibleRepository;
import com.deltavet.repository.MascotaRepository;
import com.deltavet.repository.SedeRepository;
import com.deltavet.repository.UserAccountRepository;
import com.deltavet.service.CitaService;
import com.deltavet.service.RegistrationService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/citas")
public class CitaController {

    private final CitaRepository citaRepository;
    private final ClienteRepository clienteRepository;
    private final MascotaRepository mascotaRepository;
    private final UserAccountRepository userAccountRepository;
    private final SedeRepository sedeRepository;
    private final CitaService citaService;
    private final HorarioDisponibleRepository horarioRepository;

    public CitaController(
            CitaRepository citaRepository,
            ClienteRepository clienteRepository,
            MascotaRepository mascotaRepository,
            UserAccountRepository userAccountRepository,
            SedeRepository sedeRepository,
            CitaService citaService,
            HorarioDisponibleRepository horarioRepository) {
        this.horarioRepository = horarioRepository;
        this.citaService = citaService;
        this.sedeRepository = sedeRepository;
        this.citaRepository = citaRepository;
        this.clienteRepository = clienteRepository;
        this.mascotaRepository = mascotaRepository;
        this.userAccountRepository = userAccountRepository;
    }

    @GetMapping("/")
    public String listar(Model model) {
        model.addAttribute("citas", citaRepository.findAll());
        return "citas/lista";
    }

    @GetMapping("/crear")
    public String crear(@ModelAttribute("cita") CitaForm form, @AuthenticationPrincipal UserDetails user, Model model) {
        prepareForm(form, user, model);
        return "citas/crear";
    }

    @PostMapping
    @Transactional
    public String guardar(
            @Valid @ModelAttribute("cita") CitaForm form,
            BindingResult result,
            @AuthenticationPrincipal UserDetails user,
            Model model,
            RedirectAttributes redirectAttributes) {
        boolean receptionist = isReceptionist(user);
        Cliente client = receptionist ? resolveReceptionistClient(form, result) : customerFor(user);
        if (client == null && !receptionist) {
            throw new IllegalStateException("La cuenta de cliente no está asociada a un cliente.");
        }

        Mascota pet = resolvePet(form, client, result);
        if (!result.hasErrors()) {
            validarHorario(form, result);
        }
        if (result.hasErrors()) {
            model.addAttribute("validacionRealizada", true);
            model.addAttribute("mensajeError", "No se pudo guardar la cita. Revisa los campos marcados.");
            prepareForm(form, user, model);
            return "citas/crear";
        }

        if (receptionist && "new".equals(form.getCustomerMode())) {
            client = new Cliente();
            client.setNombre(form.getCustomerName().trim());
            client.setDni(RegistrationService.normalizeUsername(form.getCustomerDni()));
            client.setTelefono(form.getCustomerTelephone().trim());
            client = clienteRepository.save(client);
        }
        if ("new".equals(form.getPetMode())) {
            assert pet != null;
            pet.setCliente(client);
            pet = mascotaRepository.save(pet);
        }

        Cita appointment = new Cita();
        appointment.setCliente(client);
        appointment.setMascota(pet);
        appointment.setSede(form.getSede());
        appointment.setServicio(form.getService());
        appointment.setFechaHora(form.getAppointmentDateTime());
        citaRepository.save(appointment);

        redirectAttributes.addFlashAttribute("mensajeExito", "La cita se agendó correctamente.");
        return receptionist ? "redirect:/citas/crear" : "redirect:/citas/mis-citas";
    }

    @PostMapping("/{id}/reprogramar")
    public String reprogramar(
            @PathVariable("id") Long id,
            @RequestParam("nuevaFechaHora") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
                    LocalDateTime nuevaFechaHora,
            @RequestParam(name = "motivo", required = false) String motivo,
            @RequestParam(name = "origen", required = false) String origen,
            RedirectAttributes redirectAttributes) {
        CitaService.Resultado resultado = citaService.reprogramar(id, null, nuevaFechaHora, motivo);
        redirectAttributes.addFlashAttribute(resultado.exito() ? "mensajeExito" : "mensajeError", resultado.mensaje());
        return destino(origen);
    }

    @PostMapping("/{id}/doctor")
    public String asignarDoctor(
            @PathVariable("id") Long id,
            @RequestParam(name = "doctorId", required = false) Long doctorId,
            @RequestParam(name = "origen", required = false) String origen,
            RedirectAttributes redirectAttributes) {
        CitaService.Resultado resultado = citaService.asignarDoctor(id, doctorId);
        redirectAttributes.addFlashAttribute(resultado.exito() ? "mensajeExito" : "mensajeError", resultado.mensaje());
        return destino(origen);
    }

    @PostMapping("/{id}/cancelar")
    public String cancelar(
            @PathVariable("id") Long id,
            @RequestParam(name = "origen", required = false) String origen,
            RedirectAttributes redirectAttributes) {
        CitaService.Resultado resultado = citaService.cancelar(id, null);
        redirectAttributes.addFlashAttribute(resultado.exito() ? "mensajeExito" : "mensajeError", resultado.mensaje());
        return destino(origen);
    }

    private static String destino(String origen) {
        return "reportes".equals(origen) ? "redirect:/reportes" : "redirect:/citas/lista";
    }

    private Cliente resolveReceptionistClient(CitaForm form, BindingResult result) {
        if ("existing".equals(form.getCustomerMode())) {
            if (form.getCustomerId() == null) {
                result.rejectValue("customerId", "obligatorio", "Selecciona un cliente.");
                return null;
            }
            Cliente client = clienteRepository.findById(form.getCustomerId()).orElse(null);
            if (client == null) {
                result.rejectValue("customerId", "invalido", "El cliente seleccionado no existe.");
            }
            return client;
        }
        if (!"new".equals(form.getCustomerMode())) {
            result.rejectValue("customerMode", "invalido", "Selecciona cliente nuevo o existente.");
            return null;
        }
        requireText(form.getCustomerName(), "customerName", "Indica el nombre del cliente.", result);
        requireText(form.getCustomerDni(), "customerDni", "Indica el DNI del cliente.", result);
        requireText(form.getCustomerTelephone(), "customerTelephone", "Indica el teléfono del cliente.", result);
        if (form.getCustomerDni() != null
                && !form.getCustomerDni().isBlank()
                && clienteRepository
                        .findByDniIgnoreCase(RegistrationService.normalizeUsername(form.getCustomerDni()))
                        .isPresent()) {
            result.rejectValue(
                    "customerDni", "duplicado", "Ese DNI ya está registrado; selecciona el cliente existente.");
        }
        return null;
    }

    @PostMapping("/{id}/atendido")
    public String marcarAtendido(
            @PathVariable("id") Long id,
            @RequestParam(name = "origen", required = false) String origen,
            RedirectAttributes redirectAttributes) {

        String destino = "reportes".equals(origen) ? "redirect:/reportes" : "redirect:/citas/lista";

        Cita cita = citaRepository.findById(id).orElse(null);
        if (cita == null) {
            redirectAttributes.addFlashAttribute("mensajeError", "No se encontró la cita.");
            return destino;
        }

        if (cita.getDoctor() != null) {
            redirectAttributes.addFlashAttribute(
                    "mensajeError", "Esta cita tiene doctor asignado: la atiende el doctor.");
            return destino;
        }

        cita.setEstado(EstadoCita.FINALIZADA); // Ajusta al nombre exacto en tu enum EstadoCita
        citaRepository.save(cita);
        redirectAttributes.addFlashAttribute("mensajeExito", "Cita marcada como atendida.");
        return destino;
    }

    private Mascota resolvePet(CitaForm form, Cliente client, BindingResult result) {
        if ("existing".equals(form.getPetMode())) {
            if (form.getPetId() == null) {
                result.rejectValue("petId", "obligatorio", "Selecciona una mascota.");
                return null;
            }
            Mascota pet = mascotaRepository.findById(form.getPetId()).orElse(null);
            if (pet == null
                    || client == null
                    || !Objects.equals(pet.getCliente().getId(), client.getId())) {
                result.rejectValue("petId", "invalido", "La mascota no pertenece al cliente seleccionado.");
                return null;
            }
            return pet;
        }
        if (!"new".equals(form.getPetMode())) {
            result.rejectValue("petMode", "invalido", "Selecciona mascota nueva o existente.");
            return null;
        }
        requireText(form.getPetName(), "petName", "Indica el nombre de la mascota.", result);
        requireText(form.getPetBreed(), "petBreed", "Indica la raza de la mascota.", result);
        if (form.getSpecies() == null) {
            result.rejectValue("species", "obligatorio", "Selecciona una especie.");
        }
        if (form.getBirthDate() == null) {
            result.rejectValue("birthDate", "obligatorio", "Indica la fecha de nacimiento.");
        }
        Mascota pet = new Mascota();
        pet.setNombre(form.getPetName() == null ? null : form.getPetName().trim());
        pet.setRaza(form.getPetBreed() == null ? null : form.getPetBreed().trim());
        pet.setEspecie(form.getSpecies());
        pet.setFechaNacimiento(form.getBirthDate());
        return pet;
    }

    /** Only a published, still free time of the chosen branch can be booked; the row lock serialises bookings. */
    private void validarHorario(CitaForm form, BindingResult result) {
        if (horarioRepository
                .bloquear(form.getSede().getId(), form.getAppointmentDateTime())
                .isEmpty()) {
            result.rejectValue(
                    "appointmentDateTime", "noDisponible", "Elige uno de los horarios disponibles de la sede.");
        } else if (citaRepository.existsByFechaHoraAndSedeAndEstadoNot(
                form.getAppointmentDateTime(), form.getSede(), EstadoCita.CANCELADA)) {
            result.rejectValue(
                    "appointmentDateTime", "ocupado", "Este horario ya está ocupado en la sede seleccionada.");
        }
    }

    @GetMapping("/horarios")
    public String horarios(
            @RequestParam("sedeId") Long sedeId,
            @RequestParam("fecha") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
            Model model) {
        model.addAttribute("horarios", horariosLibres(sedeId, fecha));
        return "citas/horarios :: opciones";
    }

    private List<HorarioDisponible> horariosLibres(Long sedeId, LocalDate fecha) {
        return horarioRepository.libres(
                sedeId,
                fecha.atStartOfDay(),
                fecha.plusDays(1).atStartOfDay(),
                LocalDateTime.now(),
                EstadoCita.CANCELADA);
    }

    private void prepareForm(CitaForm form, UserDetails user, Model model) {
        boolean receptionist = isReceptionist(user);
        model.addAttribute("esRecepcionista", receptionist);
        model.addAttribute("sedes", sedeRepository.findAll());
        model.addAttribute("servicios", TipoServicio.values());
        model.addAttribute("especies", Especie.values());
        LocalDate fechaCita = form.getAppointmentDateTime() == null
                ? null
                : form.getAppointmentDateTime().toLocalDate();
        model.addAttribute("fechaCita", fechaCita);
        model.addAttribute("seleccionado", form.getAppointmentDateTime());
        if (form.getSede() != null && fechaCita != null) {
            model.addAttribute("horarios", horariosLibres(form.getSede().getId(), fechaCita));
        }
        if (receptionist) {
            model.addAttribute("clientes", clienteRepository.findAllByOrderByNombreAsc());
            model.addAttribute("mascotas", mascotaRepository.findAll());
        } else {
            model.addAttribute(
                    "mascotas",
                    mascotaRepository.findAllByClienteIdOrderByNombreAsc(
                            customerFor(user).getId()));
        }
    }

    private Cliente customerFor(UserDetails user) {
        UserAccount account = userAccountRepository
                .findByUsername(RegistrationService.normalizeUsername(user.getUsername()))
                .orElseThrow(() -> new IllegalStateException("No se encontró la cuenta autenticada."));
        return account.getClient();
    }

    private boolean isReceptionist(UserDetails user) {
        return user.getAuthorities().stream()
                .anyMatch(authority -> UserRole.RECEPCIONISTA.authority().equals(authority.getAuthority()));
    }

    private void requireText(String value, String field, String message, BindingResult result) {
        if (value == null || value.isBlank()) {
            result.rejectValue(field, "obligatorio", message);
        }
    }
}

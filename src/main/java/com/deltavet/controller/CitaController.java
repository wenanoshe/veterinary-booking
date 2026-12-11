package com.deltavet.controller;

import com.deltavet.model.Cita;
import com.deltavet.model.Cliente;
import com.deltavet.model.Especie;
import com.deltavet.model.EstadoCita;
import com.deltavet.model.Mascota;
import com.deltavet.model.TipoServicio;
import com.deltavet.repository.CitaRepository;
import com.deltavet.repository.ClienteRepository;
import com.deltavet.repository.MascotaRepository;
import com.deltavet.repository.SedeRepository;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/citas")
public class CitaController {
    private final CitaRepository citaRepository;
    private final ClienteRepository clienteRepository;
    private final MascotaRepository mascotaRepository;

    private final SedeRepository sedeRepository;

    public CitaController(
            CitaRepository citaRepository,
            ClienteRepository clienteRepository,
            MascotaRepository mascotaRepository,
            SedeRepository sedeRepository) {
        this.sedeRepository = sedeRepository;
        this.citaRepository = citaRepository;
        this.clienteRepository = clienteRepository;
        this.mascotaRepository = mascotaRepository;
    }

    @GetMapping("/")
    public String listar(Model model) {
        model.addAttribute("citas", citaRepository.findAll());
        return "citas/lista";
    }

    @GetMapping("/crear")
    public String crear(Model model) {
        model.addAttribute("cita", new Cita());
        model.addAttribute("sedes", sedeRepository.findAll());
        model.addAttribute("servicios", TipoServicio.values());
        model.addAttribute("especies", Especie.values());
        return "citas/crear";
    }

    @PostMapping
    @Transactional
    public String guardar(
            @Valid @ModelAttribute Cita cita,
            BindingResult result,
            Model model,
            RedirectAttributes redirectAttributes) {
        if (!result.hasErrors()
                && citaRepository.existsByFechaHoraAndSedeAndEstadoNot(
                        cita.getFechaHora(), cita.getSede(), EstadoCita.CANCELADA)) {
            result.rejectValue("fechaHora", "ocupado", "Este horario ya está ocupado en la sede seleccionada");
        }
        if (result.hasErrors()) {
            model.addAttribute("validacionRealizada", true);
            model.addAttribute("mensajeError", "No se pudo guardar la cita. Revisa los campos marcados.");
            model.addAttribute("sedes", sedeRepository.findAll());
            model.addAttribute("servicios", TipoServicio.values());
            model.addAttribute("especies", Especie.values());
            return "citas/crear";
        }

        Cliente cliente = clienteRepository.save(cita.getCliente());
        cita.setCliente(cliente);
        Mascota mascota = cita.getMascota();
        mascota.setCliente(cliente);
        cita.setMascota(mascotaRepository.save(mascota));
        citaRepository.save(cita);
        redirectAttributes.addFlashAttribute("mensajeExito", "La cita se agendó correctamente.");
        return "redirect:/citas/crear";
    }
}

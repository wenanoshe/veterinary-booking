package com.deltavet.service;

import com.deltavet.model.Cita;
import com.deltavet.model.Doctor;
import com.deltavet.model.Sede;
import com.deltavet.model.UserAccount;
import com.deltavet.repository.CitaRepository;
import com.deltavet.repository.DoctorRepository;
import com.deltavet.repository.UserAccountRepository;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.function.Predicate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Creates and maintains doctors and their login accounts. Only reception manages them. */
@Service
public class DoctorService {
    private final DoctorRepository doctorRepository;
    private final UserAccountRepository userAccountRepository;
    private final CitaRepository citaRepository;
    private final PasswordEncoder passwordEncoder;

    public DoctorService(
            DoctorRepository doctorRepository,
            UserAccountRepository userAccountRepository,
            CitaRepository citaRepository,
            PasswordEncoder passwordEncoder) {
        this.doctorRepository = doctorRepository;
        this.userAccountRepository = userAccountRepository;
        this.citaRepository = citaRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public Doctor crear(String nombre, String usuario, String password, Set<Sede> sedes) {
        String username = RegistrationService.normalizeUsername(usuario);
        if (userAccountRepository.existsByUsername(username)) {
            throw new RegistrationException("Ya existe una cuenta con ese usuario.");
        }
        Doctor doctor = doctorRepository.save(new Doctor(nombre.trim(), sedes));
        userAccountRepository.save(UserAccount.paraDoctor(username, passwordEncoder.encode(password), doctor));
        return doctor;
    }

    /** Changes the branches of a doctor; upcoming appointments in a branch they no longer cover lose the doctor. */
    @Transactional
    public CitaService.Resultado actualizarSedes(Long doctorId, Set<Sede> sedes) {
        Doctor doctor = doctorRepository.findById(doctorId).orElse(null);
        if (doctor == null) {
            return CitaService.Resultado.error("No se encontró al doctor.");
        }
        if (sedes.isEmpty()) {
            return CitaService.Resultado.error("El doctor debe atender en al menos una sede.");
        }
        doctor.setSedes(sedes);
        int liberadas = liberarCitasFuturas(doctor, cita -> !doctor.atiendeEn(cita.getSede()));
        return CitaService.Resultado.ok("Sedes actualizadas." + avisoLiberadas(liberadas));
    }

    /** Deactivating also blocks the login and frees the upcoming appointments so reception can reassign them. */
    @Transactional
    public CitaService.Resultado cambiarActivo(Long doctorId, boolean activo) {
        Doctor doctor = doctorRepository.findById(doctorId).orElse(null);
        if (doctor == null) {
            return CitaService.Resultado.error("No se encontró al doctor.");
        }
        doctor.setActivo(activo);
        if (activo) {
            return CitaService.Resultado.ok("Doctor activado.");
        }
        int liberadas = liberarCitasFuturas(doctor, cita -> true);
        return CitaService.Resultado.ok("Doctor desactivado." + avisoLiberadas(liberadas));
    }

    private int liberarCitasFuturas(Doctor doctor, Predicate<Cita> condicion) {
        int liberadas = 0;
        for (Cita cita : citaRepository.findAllByDoctorIdAndFechaHoraAfter(doctor.getId(), LocalDateTime.now())) {
            if (cita.isActiva() && condicion.test(cita)) {
                cita.setDoctor(null);
                liberadas++;
            }
        }
        return liberadas;
    }

    private static String avisoLiberadas(int liberadas) {
        return liberadas == 0 ? "" : " " + liberadas + " citas próximas quedaron sin doctor asignado.";
    }
}

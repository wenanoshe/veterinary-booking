package com.deltavet.config;

import com.deltavet.repository.HorarioDisponibleRepository;
import com.deltavet.repository.SedeRepository;
import com.deltavet.service.DisponibilidadService;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.EnumSet;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Publishes sample times for every branch when enabled and none exist; meant for local demos only. */
@Component
@ConditionalOnProperty(name = "deltavet.disponibilidad.datos-ejemplo", havingValue = "true")
public class HorarioDataLoader implements ApplicationRunner {
    private static final int DIAS = 14;

    private final SedeRepository sedeRepository;
    private final HorarioDisponibleRepository horarioRepository;
    private final DisponibilidadService disponibilidadService;

    public HorarioDataLoader(
            SedeRepository sedeRepository,
            HorarioDisponibleRepository horarioRepository,
            DisponibilidadService disponibilidadService) {
        this.sedeRepository = sedeRepository;
        this.horarioRepository = horarioRepository;
        this.disponibilidadService = disponibilidadService;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (horarioRepository.count() > 0) {
            return;
        }
        LocalDate hoy = LocalDate.now();
        sedeRepository
                .findAll()
                .forEach(sede -> disponibilidadService.generar(
                        sede,
                        hoy,
                        hoy.plusDays(DIAS - 1),
                        EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY),
                        LocalTime.of(8, 0),
                        LocalTime.of(17, 0),
                        30));
    }
}

package com.deltavet.config;

import com.deltavet.model.Sede;
import com.deltavet.repository.SedeRepository;
import java.util.List;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Loads sample branches when the database has none. */
@Component
public class SedeDataLoader implements ApplicationRunner {
    private final SedeRepository sedeRepository;

    public SedeDataLoader(SedeRepository sedeRepository) {
        this.sedeRepository = sedeRepository;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (sedeRepository.count() == 0) {
            sedeRepository.saveAll(List.of(
                    new Sede("Sede Medellín", "Dirección de ejemplo, Medellín"),
                    new Sede("Sede Bogotá", "Dirección de ejemplo, Bogotá")));
        }
    }
}

package com.deltavet.config;

import com.deltavet.model.UserRole;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;

@Configuration
public class SecurityConfiguration {
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(authorize -> authorize
                .requestMatchers("/", "/registro", "/acceso", "/error")
                .permitAll()
                .requestMatchers("/css/**", "/img/**", "/js/**")
                .permitAll()
                .requestMatchers("/h2-console/**")
                .permitAll()
                .requestMatchers("/citas/")
                .hasAuthority(UserRole.RECEPCIONISTA.authority())
                .requestMatchers("/citas/*/reprogramar", "/citas/*/cancelar", "/citas/*/atendido", "/citas/*/doctor")
                .hasAuthority(UserRole.RECEPCIONISTA.authority())
                .requestMatchers("/doctores", "/doctores/**")
                .hasAuthority(UserRole.RECEPCIONISTA.authority())
                .requestMatchers("/doctor/**")
                .hasAuthority(UserRole.DOCTOR.authority())
                .requestMatchers("/disponibilidad", "/disponibilidad/**")
                .hasAuthority(UserRole.RECEPCIONISTA.authority())
                .requestMatchers("/citas/horarios")
                .hasAnyAuthority(UserRole.CLIENTE.authority(), UserRole.RECEPCIONISTA.authority())
                .requestMatchers("/reportes", "/reportes/**")
                .hasAuthority(UserRole.RECEPCIONISTA.authority())
                .requestMatchers("/citas/crear", "/citas")
                .hasAnyAuthority(UserRole.CLIENTE.authority(), UserRole.RECEPCIONISTA.authority())
                .requestMatchers("/citas/mis-citas", "/citas/mis-citas/*/reprogramar", "/citas/mis-citas/*/cancelar")
                .hasAuthority(UserRole.CLIENTE.authority())
                .anyRequest()
                .denyAll());
        http.formLogin(form -> form.loginPage("/acceso")
                .loginProcessingUrl("/login")
                .successHandler(authenticationSuccessHandler())
                .failureHandler(authenticationFailureHandler())
                .permitAll());
        http.exceptionHandling(exceptionHandling -> exceptionHandling.authenticationEntryPoint(
                (request, response, exception) -> response.sendRedirect("/acceso?loginRequired")));
        http.logout(logout -> logout.logoutSuccessUrl("/").permitAll());
        http.csrf(csrf -> csrf.ignoringRequestMatchers("/h2-console/**"));
        http.headers(headers -> headers.frameOptions(HeadersConfigurer.FrameOptionsConfig::sameOrigin));
        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    private AuthenticationSuccessHandler authenticationSuccessHandler() {
        return (request, response, authentication) -> {
            boolean receptionist = authentication.getAuthorities().stream()
                    .anyMatch(authority -> UserRole.RECEPCIONISTA.authority().equals(authority.getAuthority()));
            boolean doctor = authentication.getAuthorities().stream()
                    .anyMatch(authority -> UserRole.DOCTOR.authority().equals(authority.getAuthority()));
            if (receptionist) {
                response.sendRedirect("/reportes");
            } else if (doctor) {
                response.sendRedirect("/doctor/citas");
            } else {
                response.sendRedirect("/citas/mis-citas");
            }
        };
    }

    private AuthenticationFailureHandler authenticationFailureHandler() {
        return (request, response, exception) -> response.sendRedirect("/acceso?error");
    }
}

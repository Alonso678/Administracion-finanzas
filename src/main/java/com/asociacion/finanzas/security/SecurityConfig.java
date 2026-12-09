package com.asociacion.finanzas.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
public class SecurityConfig {

        @Bean
        public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
                http
                                .authorizeHttpRequests(auth -> auth
                                                // Recursos públicos
                                                .requestMatchers("/login", "/css/**", "/js/**", "/images/**")
                                                .permitAll()

                                                // Rutas exclusivas de SYS_ADMIN (Gestión global del sistema y
                                                // asociaciones)
                                                .requestMatchers("/sysadmin/**").hasRole("SYS_ADMIN")

                                                // Gestión de socios (SYS_ADMIN y ADMIN, acotada por asociación/rol en
                                                // controlador)
                                                .requestMatchers("/miembros/**").hasAnyRole("SYS_ADMIN", "ADMIN")

                                                // Rutas de escritura financiera (SYS_ADMIN y ADMIN)
                                                .requestMatchers("/movimientos/guardar", "/movimientos/eliminar")
                                                .hasAnyRole("SYS_ADMIN", "ADMIN")

                                                // Reportes administrativos globales o de terceros (SYS_ADMIN y ADMIN)
                                                .requestMatchers("/reportes/balance-general", "/reportes/miembro")
                                                .hasAnyRole("SYS_ADMIN", "ADMIN")

                                                // Dashboard, consultas con filtros avanzados y reporte propio (Todos
                                                // los
                                                // perfiles autenticados, incluido CONSULTA)
                                                .requestMatchers("/", "/reportes/mi-estado-cuenta",
                                                                "/reportes/filtrado")
                                                .hasAnyRole("SYS_ADMIN", "ADMIN", "CONSULTA")

                                                .anyRequest().authenticated())
                                .formLogin(form -> form
                                                .loginPage("/login")
                                                .defaultSuccessUrl("/", true)
                                                .permitAll())
                                .logout(logout -> logout
                                                .logoutSuccessUrl("/login?logout=true")
                                                .permitAll())
                                .exceptionHandling(ex -> ex
                                                .accessDeniedPage("/?error=AccesoDenegado"));

                return http.build();
        }

        @Bean
        public PasswordEncoder passwordEncoder() {
                return new BCryptPasswordEncoder();
        }
}
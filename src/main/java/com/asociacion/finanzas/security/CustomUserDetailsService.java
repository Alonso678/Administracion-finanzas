package com.asociacion.finanzas.security;

import com.asociacion.finanzas.model.Miembro;
import com.asociacion.finanzas.repository.MiembroRepository;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final MiembroRepository miembroRepository;

    public CustomUserDetailsService(MiembroRepository miembroRepository) {
        this.miembroRepository = miembroRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        Miembro miembro = miembroRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado: " + username));

        if (Boolean.FALSE.equals(miembro.getActivo())) {
            throw new UsernameNotFoundException("La cuenta del usuario está desactivada.");
        }

        if (miembro.getRole() == null || miembro.getRole().getDescripcion() == null) {
            throw new UsernameNotFoundException("El usuario no tiene un perfil/rol asignado.");
        }

        String nombreRol = miembro.getRole().getDescripcion();
        String roleConPrefijo = nombreRol.startsWith("ROLE_") ? nombreRol : "ROLE_" + nombreRol;

        return User.withUsername(miembro.getUsername())
                .password(miembro.getPassword())
                .authorities(roleConPrefijo)
                .build();
    }
}

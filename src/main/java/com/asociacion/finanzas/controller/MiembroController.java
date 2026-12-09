package com.asociacion.finanzas.controller;

import com.asociacion.finanzas.model.Asociacion;
import com.asociacion.finanzas.model.Miembro;
import com.asociacion.finanzas.model.Rol;
import com.asociacion.finanzas.repository.AsociacionRepository;
import com.asociacion.finanzas.repository.MiembroRepository;
import com.asociacion.finanzas.repository.RolRepository;
import com.asociacion.finanzas.service.FinanzasService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.Objects;
import java.util.Optional;

@Controller
@RequestMapping("/miembros")
@PreAuthorize("hasAnyRole('SYS_ADMIN', 'ADMIN')")
public class MiembroController {

    private final MiembroRepository miembroRepository;
    private final RolRepository rolRepository;
    private final AsociacionRepository asociacionRepository;
    private final FinanzasService finanzasService;
    private final PasswordEncoder passwordEncoder;

    public MiembroController(MiembroRepository miembroRepository,
            RolRepository rolRepository,
            AsociacionRepository asociacionRepository,
            FinanzasService finanzasService,
            PasswordEncoder passwordEncoder) {
        this.miembroRepository = miembroRepository;
        this.rolRepository = rolRepository;
        this.asociacionRepository = asociacionRepository;
        this.finanzasService = finanzasService;
        this.passwordEncoder = passwordEncoder;
    }

    @GetMapping("/buscar/{id}")
    @ResponseBody
    public ResponseEntity<Miembro> buscarMiembroPorId(@PathVariable("id") Long id) {
        Objects.requireNonNull(id, "El ID del miembro no puede ser nulo");
        return miembroRepository.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/guardar")
    @Transactional
    public String guardarMiembro(@ModelAttribute Miembro miembro,
            @RequestParam(value = "rolNombre", defaultValue = "ROLE_CONSULTA") String rolNombre,
            @RequestParam(value = "passwordPlano", required = false) String passwordPlano,
            @RequestParam(value = "asociacionId", required = false) Long asociacionId) {

        Miembro usuarioActivo = finanzasService.obtenerUsuarioAutenticado();
        boolean esSysAdmin = esSysAdmin(usuarioActivo);

        Asociacion asocDestino = (esSysAdmin && asociacionId != null)
                ? asociacionRepository.findById(asociacionId).orElse(usuarioActivo.getAsociacion())
                : usuarioActivo.getAsociacion();

        final String rolFinal = ("ROLE_SYS_ADMIN".equals(rolNombre) && !esSysAdmin)
                ? "ROLE_CONSULTA"
                : rolNombre;

        Rol rolAsignado = rolRepository.findByDescripcion(rolFinal)
                .orElseThrow(() -> new RuntimeException("Rol no encontrado: " + rolFinal));

        if (miembro.getId() == null) {
            if (asocDestino != null) {
                miembro.setAsociacion(asocDestino);
            }
            miembro.setRole(rolAsignado);
            miembro.setAdministrador("ROLE_ADMIN".equals(rolFinal));
            miembro.setActivo(true);
            String pass = (passwordPlano != null && !passwordPlano.isBlank()) ? passwordPlano : "12345";
            miembro.setPassword(passwordEncoder.encode(pass));
            miembroRepository.save(miembro);
        } else {
            Long idMiembro = Objects.requireNonNull(miembro.getId(), "El ID del miembro no puede ser nulo");
            Miembro existente = miembroRepository.findById(idMiembro)
                    .orElseThrow(() -> new RuntimeException("Miembro no encontrado"));

            if (!esSysAdmin && !perteneceAMismaAsociacion(usuarioActivo, existente)) {
                throw new SecurityException("No tienes permiso para modificar miembros de otra asociación");
            }

            if (!esSysAdmin && existente.getRole() != null
                    && "ROLE_SYS_ADMIN".equals(existente.getRole().getDescripcion())) {
                throw new SecurityException("No tienes permiso para modificar un usuario SYS_ADMIN");
            }

            existente.setNombre(miembro.getNombre());
            existente.setUsername(miembro.getUsername());
            existente.setTipoMembresia(miembro.getTipoMembresia());
            existente.setRole(rolAsignado);
            existente.setAdministrador("ROLE_ADMIN".equals(rolFinal));
            if (passwordPlano != null && !passwordPlano.isBlank()) {
                existente.setPassword(passwordEncoder.encode(passwordPlano));
            }
            miembroRepository.save(existente);
        }

        return (esSysAdmin && asociacionId != null) ? "redirect:/?asociacionId=" + asociacionId : "redirect:/";
    }

    @PostMapping("/heredar/{id}")
    @Transactional
    public String heredarAdministrador(@PathVariable("id") Long nuevoAdminId,
            @RequestParam(value = "asociacionId", required = false) Long asociacionId) {
        Objects.requireNonNull(nuevoAdminId, "El ID del nuevo administrador no puede ser nulo");

        Miembro usuarioActivo = finanzasService.obtenerUsuarioAutenticado();
        boolean esSysAdmin = esSysAdmin(usuarioActivo);

        Miembro nuevoAdmin = miembroRepository.findById(nuevoAdminId)
                .orElseThrow(() -> new RuntimeException("Miembro destino no encontrado"));

        if (!esSysAdmin && !perteneceAMismaAsociacion(usuarioActivo, nuevoAdmin)) {
            throw new SecurityException("No tienes permiso para transferir administración fuera de tu asociación");
        }

        Long asocId = (nuevoAdmin.getAsociacion() != null)
                ? nuevoAdmin.getAsociacion().getId()
                : usuarioActivo.getAsociacion().getId();

        Rol rolConsulta = rolRepository.findByDescripcion("ROLE_CONSULTA")
                .orElseThrow(() -> new RuntimeException("Rol ROLE_CONSULTA no encontrado"));
        Rol rolAdmin = rolRepository.findByDescripcion("ROLE_ADMIN")
                .orElseThrow(() -> new RuntimeException("Rol ROLE_ADMIN no encontrado"));

        miembroRepository.findByAsociacionIdOrderByNombreAsc(asocId).stream()
                .filter(m -> m.getRole() != null && "ROLE_ADMIN".equals(m.getRole().getDescripcion()))
                .forEach(m -> {
                    m.setRole(rolConsulta);
                    m.setAdministrador(false);
                    miembroRepository.save(m);
                });

        nuevoAdmin.setRole(rolAdmin);
        nuevoAdmin.setAdministrador(true);
        miembroRepository.save(nuevoAdmin);

        if (esSysAdmin) {
            return asociacionId != null ? "redirect:/?asociacionId=" + asociacionId : "redirect:/";
        }
        return "redirect:/login?logout=true";
    }

    @PostMapping("/eliminar/{id}")
    @Transactional
    public String eliminarMiembro(@PathVariable("id") Long id,
            @RequestParam(value = "asociacionId", required = false) Long asociacionId) {
        Objects.requireNonNull(id, "El ID del miembro no puede ser nulo");

        Miembro usuarioActivo = finanzasService.obtenerUsuarioAutenticado();
        boolean esSysAdmin = esSysAdmin(usuarioActivo);

        Optional<Miembro> miembroOpt = miembroRepository.findById(id);
        if (miembroOpt.isPresent()) {
            Miembro objetivo = miembroOpt.get();
            if (!esSysAdmin && !perteneceAMismaAsociacion(usuarioActivo, objetivo)) {
                throw new SecurityException("No tienes permiso para eliminar miembros de otra asociación");
            }
            if (objetivo.getRole() != null) {
                String rolDesc = objetivo.getRole().getDescripcion();
                if (!"ROLE_ADMIN".equals(rolDesc) && !"ROLE_SYS_ADMIN".equals(rolDesc)) {
                    miembroRepository.deleteById(id);
                }
            }
        }

        return (esSysAdmin && asociacionId != null) ? "redirect:/?asociacionId=" + asociacionId : "redirect:/";
    }

    private boolean esSysAdmin(Miembro miembro) {
        return miembro != null
                && miembro.getRole() != null
                && "ROLE_SYS_ADMIN".equals(miembro.getRole().getDescripcion());
    }

    private boolean perteneceAMismaAsociacion(Miembro usuarioActivo, Miembro objetivo) {
        return usuarioActivo != null
                && objetivo != null
                && usuarioActivo.getAsociacion() != null
                && objetivo.getAsociacion() != null
                && Objects.equals(usuarioActivo.getAsociacion().getId(), objetivo.getAsociacion().getId());
    }
}
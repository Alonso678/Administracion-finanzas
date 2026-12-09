package com.asociacion.finanzas.controller;

import com.asociacion.finanzas.model.Asociacion;
import com.asociacion.finanzas.model.Categoria;
import com.asociacion.finanzas.repository.AsociacionRepository;
import com.asociacion.finanzas.repository.CategoriaRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/sysadmin")
@PreAuthorize("hasRole('SYS_ADMIN')")
public class SysAdminController {

    private final AsociacionRepository asociacionRepository;
    private final CategoriaRepository categoriaRepository;

    public SysAdminController(AsociacionRepository asociacionRepository,
                              CategoriaRepository categoriaRepository) {
        this.asociacionRepository = asociacionRepository;
        this.categoriaRepository = categoriaRepository;
    }

    @PostMapping("/asociaciones/guardar")
    public String guardarAsociacion(@ModelAttribute Asociacion asociacion) {
        asociacionRepository.save(asociacion);
        return "redirect:/?asociacionId=" + asociacion.getId();
    }

    @PostMapping("/categorias/guardar")
    public String guardarCategoria(@ModelAttribute Categoria categoria) {
        categoriaRepository.save(categoria);
        return "redirect:/";
    }
}

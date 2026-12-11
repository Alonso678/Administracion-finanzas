package com.asociacion.finanzas.controller;

import com.asociacion.finanzas.dto.FiltroMovimientoDTO;
import com.asociacion.finanzas.model.*;
import com.asociacion.finanzas.service.FinanzasService;
import com.asociacion.finanzas.service.ReportePdfService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Controller
public class BalanceController {

    private final FinanzasService finanzasService;
    private final ReportePdfService reportePdfService;

    public BalanceController(FinanzasService finanzasService, ReportePdfService reportePdfService) {
        this.finanzasService = finanzasService;
        this.reportePdfService = reportePdfService;
    }

    @GetMapping("/")
    public String dashboard(@ModelAttribute("filtro") FiltroMovimientoDTO filtro,
            @RequestParam(value = "asociacionId", required = false) Long asociacionIdParam,
            @RequestParam(value = "page", defaultValue = "0") int page,
            Model model) {

        Miembro usuarioActivo = finanzasService.obtenerUsuarioAutenticado();
        boolean esSysAdmin = "ROLE_SYS_ADMIN".equals(usuarioActivo.getRole().getDescripcion());

        // SYS_ADMIN puede cambiar de asociación; ADMIN y CONSULTA ven estrictamente la
        // suya
        Long asociacionIdActiva = (esSysAdmin && asociacionIdParam != null)
                ? asociacionIdParam
                : usuarioActivo.getAsociacion().getId();

        // Resolver la asociación activa para mostrar su nombre en la cabecera del
        // balance en todos los roles
        Asociacion asociacionActiva = (usuarioActivo.getAsociacion() != null
                && asociacionIdActiva.equals(usuarioActivo.getAsociacion().getId()))
                        ? usuarioActivo.getAsociacion()
                        : finanzasService.obtenerTodasLasAsociaciones().stream()
                                .filter(a -> a.getId().equals(asociacionIdActiva))
                                .findFirst()
                                .orElse(usuarioActivo.getAsociacion());

        // 1. Balance General (Ingresos, Egresos, Patrimonio Neto)
        Map<String, BigDecimal> balance = finanzasService.obtenerBalanceGeneral(asociacionIdActiva);
        model.addAttribute("totalIngresos", balance.get("totalIngresos"));
        model.addAttribute("totalEgresos", balance.get("totalEgresos"));
        model.addAttribute("patrimonioNeto", balance.get("patrimonioNeto"));

        // 2. Desglose por categorías para el panel de Balance General
        model.addAttribute("ingresosPorCategoria",
                finanzasService.obtenerDesglosePorCategoria(asociacionIdActiva, TipoMovimiento.INGRESO));
        model.addAttribute("egresosPorCategoria",
                finanzasService.obtenerDesglosePorCategoria(asociacionIdActiva, TipoMovimiento.EGRESO));

        // 3. Consulta paginada con filtros avanzados
        Page<Movimiento> paginaMovimientos = finanzasService.buscarMovimientosPaginados(asociacionIdActiva, filtro,
                page, 15);
        model.addAttribute("movimientos", paginaMovimientos.getContent());
        model.addAttribute("paginaActual", page);
        model.addAttribute("totalPaginas", paginaMovimientos.getTotalPages());
        model.addAttribute("totalRegistros", paginaMovimientos.getTotalElements());

        // 4. Catálogos y datos de contexto
        List<Miembro> miembros = finanzasService.obtenerMiembrosPorAsociacion(asociacionIdActiva);
        model.addAttribute("miembros", miembros);
        model.addAttribute("categorias", finanzasService.obtenerTodasLasCategorias());
        model.addAttribute("movimientoNuevo", new Movimiento());
        model.addAttribute("asociacionIdActiva", asociacionIdActiva);
        model.addAttribute("asociacionActiva", asociacionActiva);
        model.addAttribute("nombreAsociacion", asociacionActiva != null ? asociacionActiva.getNombre() : null);
        model.addAttribute("usuarioActivo", usuarioActivo);

        if (esSysAdmin) {
            model.addAttribute("asociaciones", finanzasService.obtenerTodasLasAsociaciones());
        }

        return "dashboard";
    }

    @PostMapping("/movimientos/guardar")
    @PreAuthorize("hasAnyRole('SYS_ADMIN', 'ADMIN')")
    public String guardarMovimiento(@ModelAttribute("movimientoNuevo") Movimiento movimiento,
            @RequestParam(value = "asociacionId", required = false) Long asociacionId) {
        finanzasService.registrarMovimiento(movimiento, asociacionId);
        return asociacionId != null ? "redirect:/?asociacionId=" + asociacionId : "redirect:/";
    }

    @PostMapping("/movimientos/eliminar")
    @PreAuthorize("hasAnyRole('SYS_ADMIN', 'ADMIN')")
    public String eliminarMovimiento(@RequestParam("id") Long id,
            @RequestParam(value = "asociacionId", required = false) Long asociacionId) {
        finanzasService.eliminarMovimiento(id);
        return asociacionId != null ? "redirect:/?asociacionId=" + asociacionId : "redirect:/";
    }

    // --- REPORTES PDF ---

    @GetMapping("/reportes/balance-general")
    @PreAuthorize("hasAnyRole('SYS_ADMIN', 'ADMIN')")
    public void descargarBalanceGeneral(@RequestParam(value = "asociacionId", required = false) Long asociacionId,
            HttpServletResponse response) throws Exception {
        Miembro usuario = finanzasService.obtenerUsuarioAutenticado();
        Asociacion asoc = (asociacionId != null && "ROLE_SYS_ADMIN".equals(usuario.getRole().getDescripcion()))
                ? finanzasService.obtenerTodasLasAsociaciones().stream()
                        .filter(a -> a.getId().equals(asociacionId)).findFirst().orElse(usuario.getAsociacion())
                : usuario.getAsociacion();

        byte[] pdf = reportePdfService.generarPdfBalanceGeneral(asoc);
        escribirPdfEnRespuesta(response, pdf, "Balance_General_" + LocalDate.now() + ".pdf");
    }

    @GetMapping("/reportes/filtrado")
    @PreAuthorize("hasAnyRole('SYS_ADMIN', 'ADMIN', 'CONSULTA')")
    public void descargarReporteFiltrado(@ModelAttribute FiltroMovimientoDTO filtro,
            @RequestParam(value = "asociacionId", required = false) Long asociacionId,
            HttpServletResponse response) throws Exception {
        Miembro usuario = finanzasService.obtenerUsuarioAutenticado();
        Asociacion asoc = (asociacionId != null && "ROLE_SYS_ADMIN".equals(usuario.getRole().getDescripcion()))
                ? finanzasService.obtenerTodasLasAsociaciones().stream()
                        .filter(a -> a.getId().equals(asociacionId)).findFirst().orElse(usuario.getAsociacion())
                : usuario.getAsociacion();

        byte[] pdf = reportePdfService.generarPdfMovimientosFiltrados(asoc, filtro);
        escribirPdfEnRespuesta(response, pdf, "Movimientos_Filtrados_" + LocalDate.now() + ".pdf");
    }

    @GetMapping("/reportes/miembro")
    @PreAuthorize("hasAnyRole('SYS_ADMIN', 'ADMIN')")
    public void descargarReporteMiembro(@RequestParam("miembroId") Long miembroId,
            HttpServletResponse response) throws Exception {
        Miembro miembro = finanzasService.obtenerMiembroPorId(miembroId)
                .orElseThrow(() -> new IllegalArgumentException("Miembro no encontrado"));
        byte[] pdf = reportePdfService.generarPdfEstadoCuentaMiembro(miembro);
        escribirPdfEnRespuesta(response, pdf, "Estado_Cuenta_" + miembro.getNombre().replaceAll("\\s+", "_") + ".pdf");
    }

    @GetMapping("/reportes/mi-estado-cuenta")
    @PreAuthorize("hasAnyRole('SYS_ADMIN', 'ADMIN', 'CONSULTA')")
    public void descargarMiEstadoCuenta(HttpServletResponse response) throws Exception {
        Miembro usuario = finanzasService.obtenerUsuarioAutenticado();
        byte[] pdf = reportePdfService.generarPdfEstadoCuentaMiembro(usuario);
        escribirPdfEnRespuesta(response, pdf, "Mi_Estado_Cuenta_" + LocalDate.now() + ".pdf");
    }

    private void escribirPdfEnRespuesta(HttpServletResponse response, byte[] pdf, String filename) throws Exception {
        response.setContentType("application/pdf");
        response.setHeader("Content-Disposition", "attachment; filename=" + filename);
        response.getOutputStream().write(pdf);
        response.getOutputStream().flush();
    }
}
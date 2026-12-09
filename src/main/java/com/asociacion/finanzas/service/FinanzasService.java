package com.asociacion.finanzas.service;

import com.asociacion.finanzas.dto.FiltroMovimientoDTO;
import com.asociacion.finanzas.model.*;
import com.asociacion.finanzas.repository.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class FinanzasService {

    private final MovimientoRepository movimientoRepository;
    private final MiembroRepository miembroRepository;
    private final CategoriaRepository categoriaRepository;
    private final AsociacionRepository asociacionRepository;

    public FinanzasService(MovimientoRepository movimientoRepository,
            MiembroRepository miembroRepository,
            CategoriaRepository categoriaRepository,
            AsociacionRepository asociacionRepository) {
        this.movimientoRepository = movimientoRepository;
        this.miembroRepository = miembroRepository;
        this.categoriaRepository = categoriaRepository;
        this.asociacionRepository = asociacionRepository;
    }

    public Miembro obtenerUsuarioAutenticado() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return miembroRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("Usuario autenticado no encontrado: " + username));
    }

    public List<Miembro> obtenerMiembrosPorAsociacion(Long asociacionId) {
        return miembroRepository.findByAsociacionIdOrderByNombreAsc(asociacionId);
    }

    public List<Categoria> obtenerTodasLasCategorias() {
        return categoriaRepository.findAll();
    }

    public List<Asociacion> obtenerTodasLasAsociaciones() {
        return asociacionRepository.findAll();
    }

    public Optional<Miembro> obtenerMiembroPorId(Long id) {
        return miembroRepository.findById(id);
    }

    // --- CONSULTAS CON FILTROS AVANZADOS (PAGINADA Y COMPLETA) ---

    public Page<Movimiento> buscarMovimientosPaginados(Long asociacionId, FiltroMovimientoDTO filtro, int page,
            int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Order.desc("fecha"), Sort.Order.desc("id")));
        return movimientoRepository.findAll(MovimientoSpecification.conFiltros(asociacionId, filtro), pageable);
    }

    public List<Movimiento> buscarMovimientosSinPaginar(Long asociacionId, FiltroMovimientoDTO filtro) {
        Sort sort = Sort.by(Sort.Order.desc("fecha"), Sort.Order.desc("id"));
        return movimientoRepository.findAll(MovimientoSpecification.conFiltros(asociacionId, filtro), sort);
    }

    // --- REGISTRO Y ELIMINACIÓN DE MOVIMIENTOS ---

    @Transactional
    public Movimiento registrarMovimiento(Movimiento movimiento, Long asociacionIdObjetivo) {
        Miembro usuarioActivo = obtenerUsuarioAutenticado();
        Long idAsociacionEfectiva = asociacionIdObjetivo != null
                ? asociacionIdObjetivo
                : usuarioActivo.getAsociacion().getId();

        Asociacion asociacion = asociacionRepository.findById(idAsociacionEfectiva)
                .orElseThrow(() -> new RuntimeException("Asociación no encontrada"));

        movimiento.setAsociacion(asociacion);

        String folioExistente = null;
        if (movimiento.getId() != null) {
            folioExistente = movimientoRepository.findById(movimiento.getId())
                    .map(Movimiento::getReferenciaComprobante)
                    .orElse(null);
        }

        Categoria categoriaResuelta = null;
        if (movimiento.getCategoria() != null) {
            if (movimiento.getCategoria().getId() == null) {
                movimiento.setCategoria(null);
            } else {
                categoriaResuelta = categoriaRepository.findById(movimiento.getCategoria().getId())
                        .orElse(movimiento.getCategoria());
                movimiento.setCategoria(categoriaResuelta);
            }
        }

        boolean yaTieneFolio = (movimiento.getReferenciaComprobante() != null
                && !movimiento.getReferenciaComprobante().isBlank())
                || (folioExistente != null && !folioExistente.isBlank());

        if (!yaTieneFolio) {
            long consecutivo = calcularSiguienteConsecutivo(asociacion.getId());
            String nombreCategoria = categoriaResuelta != null ? categoriaResuelta.getNombre() : null;
            movimiento.setReferenciaComprobante(generarFolio(consecutivo, nombreCategoria));
        } else if ((movimiento.getReferenciaComprobante() == null || movimiento.getReferenciaComprobante().isBlank())
                && folioExistente != null) {
            movimiento.setReferenciaComprobante(folioExistente);
        }

        return movimientoRepository.save(movimiento);
    }

    @Transactional
    public void eliminarMovimiento(Long id) {
        movimientoRepository.deleteById(id);
    }

    // --- GENERACIÓN DE FOLIO ---

    private long calcularSiguienteConsecutivo(Long asociacionId) {
        // Usa findAll(...) ya disponible en JpaRepository para evitar depender de
        // métodos no declarados
        long totalAsociacion = movimientoRepository.findAll().stream()
                .filter(m -> m.getAsociacion() != null && asociacionId.equals(m.getAsociacion().getId()))
                .count();
        return totalAsociacion + 1;
    }

    public String generarFolio(long consecutivo, String nombreCategoria) {
        String prefijo = String.format("%04d", consecutivo);
        String abrev = abreviarCategoria(nombreCategoria);
        return prefijo + "-" + abrev;
    }

    private String abreviarCategoria(String nombreCategoria) {
        if (nombreCategoria == null || nombreCategoria.isBlank()) {
            return "GEN";
        }

        String limpio = Normalizer.normalize(nombreCategoria, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toUpperCase()
                .replaceAll("[^A-Z\\s]", " ")
                .trim();

        Set<String> stopwords = Set.of("DE", "DEL", "LA", "LAS", "EL", "LOS", "Y", "E", "EN", "PARA", "POR");

        List<String> palabras = Arrays.stream(limpio.split("\\s+"))
                .filter(p -> !p.isBlank() && !stopwords.contains(p))
                .collect(Collectors.toList());

        if (palabras.isEmpty()) {
            return "GEN";
        }

        if (palabras.size() == 1) {
            String p = palabras.get(0);
            return p.substring(0, Math.min(6, p.length()));
        }

        String p1 = palabras.get(0);
        String p2 = palabras.get(1);
        return p1.substring(0, Math.min(3, p1.length()))
                + p2.substring(0, Math.min(3, p2.length()));
    }

    // --- CÁLCULOS DE BALANCE GENERAL ---

    public Map<String, BigDecimal> obtenerBalanceGeneral(Long asociacionId) {
        BigDecimal totalIngresos = movimientoRepository.sumTotalIngresos(asociacionId);
        BigDecimal totalEgresos = movimientoRepository.sumTotalEgresos(asociacionId);
        BigDecimal patrimonioNeto = totalIngresos.subtract(totalEgresos);

        Map<String, BigDecimal> balance = new HashMap<>();
        balance.put("totalIngresos", totalIngresos);
        balance.put("totalEgresos", totalEgresos);
        balance.put("patrimonioNeto", patrimonioNeto);
        return balance;
    }

    public List<Object[]> obtenerDesglosePorCategoria(Long asociacionId, TipoMovimiento tipo) {
        return movimientoRepository.agruparPorCategoria(asociacionId, tipo);
    }

    public Map<String, BigDecimal> obtenerResumenPorMiembro(Long miembroId) {
        BigDecimal aportado = movimientoRepository.sumIngresosByMiembro(miembroId);
        BigDecimal egresosAsociados = movimientoRepository.sumEgresosByMiembro(miembroId);

        Map<String, BigDecimal> resumen = new HashMap<>();
        resumen.put("aportado", aportado);
        resumen.put("egresos", egresosAsociados);
        return resumen;
    }

    public List<Movimiento> obtenerAportacionesPorMiembro(Long miembroId) {
        return movimientoRepository.findByMiembroIdAndTipoOrderByFechaDesc(miembroId, TipoMovimiento.INGRESO);
    }

    public long contarAportadoresPorAsociacion(Long asociacionId) {
        return miembroRepository.countByAsociacionIdAndTipoMembresia(asociacionId, TipoMembresia.APORTADOR);
    }
}
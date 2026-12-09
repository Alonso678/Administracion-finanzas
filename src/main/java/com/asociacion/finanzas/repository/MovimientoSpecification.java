package com.asociacion.finanzas.repository;

import com.asociacion.finanzas.dto.FiltroMovimientoDTO;
import com.asociacion.finanzas.model.Movimiento;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

public class MovimientoSpecification {

    public static Specification<Movimiento> conFiltros(Long asociacionId, FiltroMovimientoDTO filtro) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            // Filtro obligatorio por asociacion (aislamiento multi-asociacion)
            if (asociacionId != null) {
                predicates.add(cb.equal(root.get("asociacion").get("id"), asociacionId));
            }

            if (filtro != null) {
                if (filtro.getFechaInicio() != null) {
                    predicates.add(cb.greaterThanOrEqualTo(root.get("fecha"), filtro.getFechaInicio()));
                }
                if (filtro.getFechaFin() != null) {
                    predicates.add(cb.lessThanOrEqualTo(root.get("fecha"), filtro.getFechaFin()));
                }
                if (filtro.getTipo() != null) {
                    predicates.add(cb.equal(root.get("tipo"), filtro.getTipo()));
                }
                if (filtro.getCategoriaId() != null) {
                    predicates.add(cb.equal(root.get("categoria").get("id"), filtro.getCategoriaId()));
                }
                if (filtro.getMiembroId() != null) {
                    predicates.add(cb.equal(root.get("miembro").get("id"), filtro.getMiembroId()));
                }
                if (filtro.getMontoMin() != null) {
                    predicates.add(cb.greaterThanOrEqualTo(root.get("monto"), filtro.getMontoMin()));
                }
                if (filtro.getMontoMax() != null) {
                    predicates.add(cb.lessThanOrEqualTo(root.get("monto"), filtro.getMontoMax()));
                }
                if (filtro.getTextoBusqueda() != null && !filtro.getTextoBusqueda().trim().isEmpty()) {
                    String pattern = "%" + filtro.getTextoBusqueda().trim().toLowerCase() + "%";
                    Predicate descLike = cb.like(cb.lower(root.get("descripcion")), pattern);
                    Predicate refLike = cb.like(cb.lower(root.get("referenciaComprobante")), pattern);
                    predicates.add(cb.or(descLike, refLike));
                }
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}

package com.asociacion.finanzas.repository;

import com.asociacion.finanzas.model.Movimiento;
import com.asociacion.finanzas.model.TipoMovimiento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface MovimientoRepository extends JpaRepository<Movimiento, Long>, JpaSpecificationExecutor<Movimiento> {

    @Query("SELECT COALESCE(SUM(m.monto), 0) FROM Movimiento m WHERE m.asociacion.id = :asocId AND m.tipo = 'INGRESO'")
    BigDecimal sumTotalIngresos(@Param("asocId") Long asociacionId);

    @Query("SELECT COALESCE(SUM(m.monto), 0) FROM Movimiento m WHERE m.asociacion.id = :asocId AND m.tipo = 'EGRESO'")
    BigDecimal sumTotalEgresos(@Param("asocId") Long asociacionId);

    @Query("SELECT COALESCE(SUM(m.monto), 0) FROM Movimiento m WHERE m.miembro.id = :miembroId AND m.tipo = 'INGRESO'")
    BigDecimal sumIngresosByMiembro(@Param("miembroId") Long miembroId);

    @Query("SELECT COALESCE(SUM(m.monto), 0) FROM Movimiento m WHERE m.miembro.id = :miembroId AND m.tipo = 'EGRESO'")
    BigDecimal sumEgresosByMiembro(@Param("miembroId") Long miembroId);

    List<Movimiento> findByMiembroIdAndTipoOrderByFechaDesc(Long miembroId, TipoMovimiento tipo);

    @Query("SELECT c.nombre, COALESCE(SUM(m.monto), 0) FROM Movimiento m JOIN m.categoria c " +
           "WHERE m.asociacion.id = :asocId AND m.tipo = :tipo GROUP BY c.nombre ORDER BY SUM(m.monto) DESC")
    List<Object[]> agruparPorCategoria(@Param("asocId") Long asociacionId, @Param("tipo") TipoMovimiento tipo);
}

package com.asociacion.finanzas.dto;

import com.asociacion.finanzas.model.TipoMovimiento;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class FiltroMovimientoDTO {

    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate fechaInicio;

    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate fechaFin;

    private TipoMovimiento tipo; // INGRESO, EGRESO o null (todos)

    private Long categoriaId;

    private Long miembroId;

    private BigDecimal montoMin;

    private BigDecimal montoMax;

    private String textoBusqueda; // Busca en descripcion o referenciaComprobante
}

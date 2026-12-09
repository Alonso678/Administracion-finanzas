package com.asociacion.finanzas.service;

import com.asociacion.finanzas.dto.FiltroMovimientoDTO;
import com.asociacion.finanzas.model.Asociacion;
import com.asociacion.finanzas.model.Miembro;
import com.asociacion.finanzas.model.Movimiento;
import com.asociacion.finanzas.model.TipoMovimiento;
import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

@Service
public class ReportePdfService {

    private final FinanzasService finanzasService;

    public ReportePdfService(FinanzasService finanzasService) {
        this.finanzasService = finanzasService;
    }

    // 1. REPORTE DE BALANCE GENERAL DE LA ASOCIACIÓN (INGRESOS VS EGRESOS POR CATEGORÍA)
    public byte[] generarPdfBalanceGeneral(Asociacion asociacion) throws Exception {
        Map<String, BigDecimal> balance = finanzasService.obtenerBalanceGeneral(asociacion.getId());
        List<Object[]> ingresosPorCat = finanzasService.obtenerDesglosePorCategoria(asociacion.getId(), TipoMovimiento.INGRESO);
        List<Object[]> egresosPorCat = finanzasService.obtenerDesglosePorCategoria(asociacion.getId(), TipoMovimiento.EGRESO);

        Document document = new Document(PageSize.A4, 36, 36, 36, 36);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        PdfWriter.getInstance(document, baos);
        document.open();

        Font fontTitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, new Color(25, 55, 109));
        Font fontSub = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.GRAY);
        Font fontSeccion = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, Color.BLACK);
        Font fontBold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.BLACK);
        Font fontNormal = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.BLACK);

        Paragraph titulo = new Paragraph("BALANCE GENERAL DE INGRESOS Y EGRESOS", fontTitulo);
        titulo.setAlignment(Element.ALIGN_CENTER);
        document.add(titulo);

        Paragraph entidad = new Paragraph(asociacion.getNombre() + (asociacion.getRfc() != null ? " | RFC: " + asociacion.getRfc() : ""), fontBold);
        entidad.setAlignment(Element.ALIGN_CENTER);
        document.add(entidad);

        Paragraph fecha = new Paragraph("Fecha de corte: " + LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")), fontSub);
        fecha.setAlignment(Element.ALIGN_CENTER);
        fecha.setSpacingAfter(20);
        document.add(fecha);

        // Resumen Ejecutivo
        PdfPTable tablaResumen = new PdfPTable(2);
        tablaResumen.setWidthPercentage(100);
        tablaResumen.setSpacingAfter(20);

        agregarCeldaHeader(tablaResumen, "Concepto Contable");
        agregarCeldaHeader(tablaResumen, "Importe Total ($)");

        tablaResumen.addCell(new PdfPCell(new Phrase("Total Ingresos Recaudados (Activos / Entradas)", fontNormal)));
        tablaResumen.addCell(celdaMonto("$" + balance.get("totalIngresos"), new Color(25, 135, 84), true));

        tablaResumen.addCell(new PdfPCell(new Phrase("Total Egresos Ejercidos (Gastos / Salidas)", fontNormal)));
        tablaResumen.addCell(celdaMonto("$" + balance.get("totalEgresos"), new Color(220, 53, 69), true));

        PdfPCell cellNetoLabel = new PdfPCell(new Phrase("SALDO DISPONIBLE / PATRIMONIO NETO", fontBold));
        cellNetoLabel.setBackgroundColor(new Color(232, 240, 254));
        PdfPCell cellNetoVal = celdaMonto("$" + balance.get("patrimonioNeto"), new Color(13, 110, 253), true);
        cellNetoVal.setBackgroundColor(new Color(232, 240, 254));

        tablaResumen.addCell(cellNetoLabel);
        tablaResumen.addCell(cellNetoVal);
        document.add(tablaResumen);

        // Desglose de Ingresos
        document.add(new Paragraph("1. DESGLOSE DE INGRESOS POR CATEGORÍA", fontSeccion));
        document.add(new Paragraph(" ", fontNormal));
        document.add(crearTablaCategorias(ingresosPorCat, fontBold, fontNormal));

        // Desglose de Egresos
        document.add(new Paragraph("2. DESGLOSE DE EGRESOS POR CATEGORÍA", fontSeccion));
        document.add(new Paragraph(" ", fontNormal));
        document.add(crearTablaCategorias(egresosPorCat, fontBold, fontNormal));

        document.close();
        return baos.toByteArray();
    }

    // 2. REPORTE DE CONSULTA FILTRADA (EXPORTA LOS RESULTADOS EXACTOS DE LOS FILTROS AVANZADOS)
    public byte[] generarPdfMovimientosFiltrados(Asociacion asociacion, FiltroMovimientoDTO filtro) throws Exception {
        List<Movimiento> movimientos = finanzasService.buscarMovimientosSinPaginar(asociacion.getId(), filtro);

        BigDecimal sumaIngresos = movimientos.stream()
                .filter(m -> m.getTipo() == TipoMovimiento.INGRESO)
                .map(Movimiento::getMonto)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal sumaEgresos = movimientos.stream()
                .filter(m -> m.getTipo() == TipoMovimiento.EGRESO)
                .map(Movimiento::getMonto)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Document document = new Document(PageSize.A4.rotate(), 30, 30, 30, 30);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        PdfWriter.getInstance(document, baos);
        document.open();

        Font fontTitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 15, new Color(25, 55, 109));
        Font fontSub = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.DARK_GRAY);
        Font fontNormal = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.BLACK);

        Paragraph titulo = new Paragraph("REPORTE AUXILIAR DE MOVIMIENTOS FILTRADOS - " + asociacion.getNombre().toUpperCase(), fontTitulo);
        titulo.setAlignment(Element.ALIGN_CENTER);
        document.add(titulo);

        String resumenFiltros = String.format("Emisión: %s | Ingresos filtrados: $%s | Egresos filtrados: $%s | Neto periodo: $%s",
                LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")),
                sumaIngresos, sumaEgresos, sumaIngresos.subtract(sumaEgresos));
        Paragraph sub = new Paragraph(resumenFiltros, fontSub);
        sub.setAlignment(Element.ALIGN_CENTER);
        sub.setSpacingAfter(15);
        document.add(sub);

        PdfPTable tabla = new PdfPTable(new float[]{1.2f, 1.8f, 1.1f, 1.8f, 1.3f, 2.8f, 1.3f});
        tabla.setWidthPercentage(100);

        agregarCeldaHeader(tabla, "Fecha");
        agregarCeldaHeader(tabla, "Miembro / Socio");
        agregarCeldaHeader(tabla, "Tipo");
        agregarCeldaHeader(tabla, "Categoría");
        agregarCeldaHeader(tabla, "Ref / Folio");
        agregarCeldaHeader(tabla, "Descripción");
        agregarCeldaHeader(tabla, "Monto ($)");

        if (movimientos.isEmpty()) {
            PdfPCell empty = new PdfPCell(new Phrase("No se encontraron movimientos con los filtros seleccionados.", fontNormal));
            empty.setColspan(7);
            empty.setHorizontalAlignment(Element.ALIGN_CENTER);
            empty.setPadding(10);
            tabla.addCell(empty);
        } else {
            for (Movimiento mov : movimientos) {
                tabla.addCell(new PdfPCell(new Phrase(mov.getFecha().toString(), fontNormal)));
                tabla.addCell(new PdfPCell(new Phrase(mov.getMiembro().getNombre(), fontNormal)));
                tabla.addCell(new PdfPCell(new Phrase(mov.getTipo().name(), fontNormal)));
                tabla.addCell(new PdfPCell(new Phrase(mov.getCategoria() != null ? mov.getCategoria().getNombre() : "—", fontNormal)));
                tabla.addCell(new PdfPCell(new Phrase(mov.getReferenciaComprobante() != null ? mov.getReferenciaComprobante() : "—", fontNormal)));
                tabla.addCell(new PdfPCell(new Phrase(mov.getDescripcion(), fontNormal)));
                Color colorMonto = mov.getTipo() == TipoMovimiento.INGRESO ? new Color(25, 135, 84) : new Color(220, 53, 69);
                tabla.addCell(celdaMonto("$" + mov.getMonto(), colorMonto, false));
            }
        }

        document.add(tabla);
        document.close();
        return baos.toByteArray();
    }

    // 3. REPORTE INDIVIDUAL DE ESTADO DE CUENTA POR MIEMBRO/SOCIO
    public byte[] generarPdfEstadoCuentaMiembro(Miembro miembro) throws Exception {
        Asociacion asociacion = miembro.getAsociacion();
        Map<String, BigDecimal> balanceGlobal = finanzasService.obtenerBalanceGeneral(asociacion.getId());
        BigDecimal totalEgresosGlobal = balanceGlobal.get("totalEgresos");

        long numeroAportadores = finanzasService.contarAportadoresPorAsociacion(asociacion.getId());
        BigDecimal cuotaProporcional = BigDecimal.ZERO;
        if (numeroAportadores > 0) {
            cuotaProporcional = totalEgresosGlobal.divide(new BigDecimal(numeroAportadores), 2, RoundingMode.HALF_UP);
        }

        Map<String, BigDecimal> resumenMiembro = finanzasService.obtenerResumenPorMiembro(miembro.getId());
        BigDecimal totalAportado = resumenMiembro.get("aportado");
        BigDecimal saldoPendiente = cuotaProporcional.subtract(totalAportado).max(BigDecimal.ZERO);

        List<Movimiento> aportaciones = finanzasService.obtenerAportacionesPorMiembro(miembro.getId());

        Document document = new Document(PageSize.A4, 36, 36, 36, 36);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        PdfWriter.getInstance(document, baos);
        document.open();

        Font fontTitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, Color.DARK_GRAY);
        Font fontSub = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.GRAY);
        Font fontSeccion = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, Color.BLACK);
        Font fontBold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.BLACK);
        Font fontNormal = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.BLACK);

        Paragraph titulo = new Paragraph("ESTADO DE CUENTA INDIVIDUAL - " + asociacion.getNombre().toUpperCase(), fontTitulo);
        titulo.setAlignment(Element.ALIGN_CENTER);
        document.add(titulo);

        Paragraph sub = new Paragraph("Fecha de emisión: " + LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")), fontSub);
        sub.setAlignment(Element.ALIGN_CENTER);
        sub.setSpacingAfter(20);
        document.add(sub);

        document.add(new Paragraph("Socio / Miembro: " + miembro.getNombre() + " (" + miembro.getTipoMembresia() + ")", fontSeccion));
        document.add(new Paragraph("__________________________________________________________________", fontSub));

        PdfPTable tablaResumen = new PdfPTable(2);
        tablaResumen.setWidthPercentage(100);
        tablaResumen.setSpacingAfter(20);

        agregarCeldaHeader(tablaResumen, "Concepto");
        agregarCeldaHeader(tablaResumen, "Monto ($)");

        tablaResumen.addCell(new PdfPCell(new Phrase("Total de Egresos de la Asociación:", fontNormal)));
        tablaResumen.addCell(celdaMonto("$" + totalEgresosGlobal, Color.BLACK, false));

        tablaResumen.addCell(new PdfPCell(new Phrase("Cuota Proporcional (Egresos / " + numeroAportadores + " socios aportadores):", fontBold)));
        tablaResumen.addCell(celdaMonto("$" + cuotaProporcional, Color.BLACK, true));

        tablaResumen.addCell(new PdfPCell(new Phrase("Total Aportado por el Socio a la Fecha:", fontNormal)));
        tablaResumen.addCell(celdaMonto("$" + totalAportado, new Color(25, 135, 84), true));

        PdfPCell cFaltanteTxt = new PdfPCell(new Phrase("SALDO FALTANTE POR CUBRIR:", fontBold));
        cFaltanteTxt.setBackgroundColor(new Color(255, 235, 235));
        PdfPCell cFaltanteNum = celdaMonto("$" + saldoPendiente, new Color(220, 53, 69), true);
        cFaltanteNum.setBackgroundColor(new Color(255, 235, 235));

        tablaResumen.addCell(cFaltanteTxt);
        tablaResumen.addCell(cFaltanteNum);

        document.add(tablaResumen);

        document.add(new Paragraph("HISTORIAL DE INGRESOS / APORTACIONES DEL SOCIO", fontSeccion));
        document.add(new Paragraph(" ", fontNormal));

        PdfPTable tablaHist = new PdfPTable(4);
        tablaHist.setWidthPercentage(100);
        agregarCeldaHeader(tablaHist, "Fecha");
        agregarCeldaHeader(tablaHist, "Categoría");
        agregarCeldaHeader(tablaHist, "Descripción");
        agregarCeldaHeader(tablaHist, "Monto ($)");

        if (aportaciones.isEmpty()) {
            PdfPCell vacio = new PdfPCell(new Phrase("No se registran aportaciones para este miembro.", fontNormal));
            vacio.setColspan(4);
            vacio.setHorizontalAlignment(Element.ALIGN_CENTER);
            tablaHist.addCell(vacio);
        } else {
            for (Movimiento mov : aportaciones) {
                tablaHist.addCell(new PdfPCell(new Phrase(mov.getFecha().toString(), fontNormal)));
                tablaHist.addCell(new PdfPCell(new Phrase(mov.getCategoria() != null ? mov.getCategoria().getNombre() : "—", fontNormal)));
                tablaHist.addCell(new PdfPCell(new Phrase(mov.getDescripcion(), fontNormal)));
                tablaHist.addCell(celdaMonto("$" + mov.getMonto(), new Color(25, 135, 84), false));
            }
        }

        document.add(tablaHist);
        document.close();
        return baos.toByteArray();
    }

    private PdfPTable crearTablaCategorias(List<Object[]> datos, Font fontBold, Font fontNormal) {
        PdfPTable tabla = new PdfPTable(2);
        tabla.setWidthPercentage(100);
        tabla.setSpacingAfter(18);
        agregarCeldaHeader(tabla, "Categoría");
        agregarCeldaHeader(tabla, "Total Acumulado ($)");

        if (datos.isEmpty()) {
            PdfPCell empty = new PdfPCell(new Phrase("Sin registros en este rubro.", fontNormal));
            empty.setColspan(2);
            empty.setHorizontalAlignment(Element.ALIGN_CENTER);
            tabla.addCell(empty);
        } else {
            for (Object[] row : datos) {
                tabla.addCell(new PdfPCell(new Phrase(row[0].toString(), fontNormal)));
                tabla.addCell(celdaMonto("$" + row[1].toString(), Color.BLACK, true));
            }
        }
        return tabla;
    }

    private void agregarCeldaHeader(PdfPTable tabla, String texto) {
        Font fontHeader = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.WHITE);
        PdfPCell cell = new PdfPCell(new Phrase(texto, fontHeader));
        cell.setBackgroundColor(new Color(33, 37, 41));
        cell.setPadding(6);
        tabla.addCell(cell);
    }

    private PdfPCell celdaMonto(String texto, Color color, boolean bold) {
        Font f = FontFactory.getFont(bold ? FontFactory.HELVETICA_BOLD : FontFactory.HELVETICA, 10, color);
        PdfPCell cell = new PdfPCell(new Phrase(texto, f));
        cell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        cell.setPadding(5);
        return cell;
    }
}

package com.asociacion.finanzas.service;

import com.asociacion.finanzas.dto.FiltroMovimientoDTO;
import com.asociacion.finanzas.model.Asociacion;
import com.asociacion.finanzas.model.Miembro;
import com.asociacion.finanzas.model.Movimiento;
import com.asociacion.finanzas.model.TipoMovimiento;
import com.lowagie.text.*;
import com.lowagie.text.Image;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.Font;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.IsoFields;
import java.util.*;
import java.util.List;

@Service
public class ReportePdfService {

    private final FinanzasService finanzasService;

    public ReportePdfService(FinanzasService finanzasService) {
        this.finanzasService = finanzasService;
    }

    // 1. REPORTE DE BALANCE GENERAL DE LA ASOCIACIÓN:
    //    1) Desglose de ingresos y egresos por mes
    //    2) Balance general (resumen y categorías)
    //    3) Gráfica de ingresos y egresos por año, graficado por semana (poligonal: 2025 y 2026)
    public byte[] generarPdfBalanceGeneral(Asociacion asociacion) throws Exception {
        Map<String, BigDecimal> balance = finanzasService.obtenerBalanceGeneral(asociacion.getId());
        List<Object[]> ingresosPorCat = finanzasService.obtenerDesglosePorCategoria(asociacion.getId(), TipoMovimiento.INGRESO);
        List<Object[]> egresosPorCat = finanzasService.obtenerDesglosePorCategoria(asociacion.getId(), TipoMovimiento.EGRESO);
        List<Movimiento> movimientos = finanzasService.buscarMovimientosSinPaginar(asociacion.getId(), new FiltroMovimientoDTO());

        Document document = new Document(PageSize.A4, 36, 36, 36, 36);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        PdfWriter.getInstance(document, baos);
        document.open();

        com.lowagie.text.Font fontTitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, new Color(25, 55, 109));
        com.lowagie.text.Font fontSub = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.GRAY);
        com.lowagie.text.Font fontSeccion = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, Color.BLACK);
        com.lowagie.text.Font fontBold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.BLACK);
        com.lowagie.text.Font fontNormal = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.BLACK);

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

        // 1. DESGLOSE DE INGRESOS Y EGRESOS POR MES
        document.add(new Paragraph("1. DESGLOSE DE INGRESOS Y EGRESOS POR MES", fontSeccion));
        document.add(new Paragraph(" ", fontNormal));
        document.add(crearTablaDesgloseMensual(movimientos, fontBold, fontNormal));

        // 2. BALANCE GENERAL (TAL COMO YA SE ENCUENTRA IMPLEMENTADO)
        document.add(new Paragraph("2. BALANCE GENERAL", fontSeccion));
        document.add(new Paragraph(" ", fontNormal));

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
        document.add(new Paragraph("DESGLOSE DE INGRESOS POR CATEGORÍA", fontSeccion));
        document.add(new Paragraph(" ", fontNormal));
        document.add(crearTablaCategorias(ingresosPorCat, fontBold, fontNormal));

        // Desglose de Egresos
        document.add(new Paragraph("DESGLOSE DE EGRESOS POR CATEGORÍA", fontSeccion));
        document.add(new Paragraph(" ", fontNormal));
        document.add(crearTablaCategorias(egresosPorCat, fontBold, fontNormal));

        // 3. GRÁFICA DE INGRESOS Y EGRESOS POR AÑO, GRAFICADO POR SEMANA (POLIGONAL)
        document.add(new Paragraph("3. GRÁFICA DE INGRESOS Y EGRESOS POR AÑO (GRAFICADO POR SEMANA)", fontSeccion));
        document.add(new Paragraph(" ", fontNormal));

        List<Integer> aniosAGraficar = obtenerAniosParaGraficas(movimientos);
        for (Integer anio : aniosAGraficar) {
            byte[] graficaPng = generarGraficaPoligonalAnualPorSemanaPng(movimientos, anio);
            Image imgGrafica = Image.getInstance(graficaPng);
            imgGrafica.scaleToFit(520, 285);
            imgGrafica.setAlignment(Element.ALIGN_CENTER);
            imgGrafica.setSpacingAfter(12);
            document.add(imgGrafica);
        }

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

        com.lowagie.text.Font fontTitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 15, new Color(25, 55, 109));
        com.lowagie.text.Font fontSub = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.DARK_GRAY);
        com.lowagie.text.Font fontNormal = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.BLACK);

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

        com.lowagie.text.Font fontTitulo = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, Color.DARK_GRAY);
        com.lowagie.text.Font fontSub = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.GRAY);
        com.lowagie.text.Font fontSeccion = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, Color.BLACK);
        com.lowagie.text.Font fontBold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.BLACK);
        com.lowagie.text.Font fontNormal = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.BLACK);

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

    private PdfPTable crearTablaDesgloseMensual(List<Movimiento> movimientos,
                                              com.lowagie.text.Font fontBold,
                                              com.lowagie.text.Font fontNormal) {
        PdfPTable tabla = new PdfPTable(new float[]{2.0f, 1.5f, 1.5f, 1.5f});
        tabla.setWidthPercentage(100);
        tabla.setSpacingAfter(20);

        agregarCeldaHeader(tabla, "Mes");
        agregarCeldaHeader(tabla, "Ingresos ($)");
        agregarCeldaHeader(tabla, "Egresos ($)");
        agregarCeldaHeader(tabla, "Neto Mensual ($)");

        if (movimientos == null || movimientos.isEmpty()) {
            PdfPCell empty = new PdfPCell(new Phrase("Sin movimientos mensuales registrados.", fontNormal));
            empty.setColspan(4);
            empty.setHorizontalAlignment(Element.ALIGN_CENTER);
            empty.setPadding(8);
            tabla.addCell(empty);
            return tabla;
        }

        Map<YearMonth, BigDecimal> ingresosMes = new TreeMap<>();
        Map<YearMonth, BigDecimal> egresosMes = new TreeMap<>();

        for (Movimiento mov : movimientos) {
            if (mov.getFecha() == null || mov.getMonto() == null || mov.getTipo() == null) {
                continue;
            }
            YearMonth ym = YearMonth.from(mov.getFecha());
            ingresosMes.putIfAbsent(ym, BigDecimal.ZERO);
            egresosMes.putIfAbsent(ym, BigDecimal.ZERO);

            if (mov.getTipo() == TipoMovimiento.INGRESO) {
                ingresosMes.put(ym, ingresosMes.get(ym).add(mov.getMonto()));
            } else if (mov.getTipo() == TipoMovimiento.EGRESO) {
                egresosMes.put(ym, egresosMes.get(ym).add(mov.getMonto()));
            }
        }

        Set<YearMonth> mesesOrdenados = new TreeSet<>();
        mesesOrdenados.addAll(ingresosMes.keySet());
        mesesOrdenados.addAll(egresosMes.keySet());

        if (mesesOrdenados.isEmpty()) {
            PdfPCell empty = new PdfPCell(new Phrase("Sin movimientos mensuales registrados.", fontNormal));
            empty.setColspan(4);
            empty.setHorizontalAlignment(Element.ALIGN_CENTER);
            empty.setPadding(8);
            tabla.addCell(empty);
            return tabla;
        }

        DateTimeFormatter fmtMes = DateTimeFormatter.ofPattern("MMMM yyyy", new Locale("es", "MX"));
        BigDecimal totalIngresosMes = BigDecimal.ZERO;
        BigDecimal totalEgresosMes = BigDecimal.ZERO;

        for (YearMonth ym : mesesOrdenados) {
            BigDecimal ing = ingresosMes.getOrDefault(ym, BigDecimal.ZERO);
            BigDecimal egr = egresosMes.getOrDefault(ym, BigDecimal.ZERO);
            BigDecimal neto = ing.subtract(egr);

            totalIngresosMes = totalIngresosMes.add(ing);
            totalEgresosMes = totalEgresosMes.add(egr);

            String etiquetaMes = ym.format(fmtMes);
            etiquetaMes = etiquetaMes.substring(0, 1).toUpperCase(Locale.ROOT) + etiquetaMes.substring(1);

            tabla.addCell(new PdfPCell(new Phrase(etiquetaMes, fontNormal)));
            tabla.addCell(celdaMonto("$" + ing, new Color(25, 135, 84), false));
            tabla.addCell(celdaMonto("$" + egr, new Color(220, 53, 69), false));
            tabla.addCell(celdaMonto("$" + neto, neto.compareTo(BigDecimal.ZERO) >= 0 ? new Color(13, 110, 253) : new Color(220, 53, 69), true));
        }

        BigDecimal totalNeto = totalIngresosMes.subtract(totalEgresosMes);
        PdfPCell cTotalLabel = new PdfPCell(new Phrase("TOTAL ACUMULADO", fontBold));
        cTotalLabel.setBackgroundColor(new Color(240, 244, 248));
        PdfPCell cTotalIng = celdaMonto("$" + totalIngresosMes, new Color(25, 135, 84), true);
        cTotalIng.setBackgroundColor(new Color(240, 244, 248));
        PdfPCell cTotalEgr = celdaMonto("$" + totalEgresosMes, new Color(220, 53, 69), true);
        cTotalEgr.setBackgroundColor(new Color(240, 244, 248));
        PdfPCell cTotalNeto = celdaMonto("$" + totalNeto, new Color(13, 110, 253), true);
        cTotalNeto.setBackgroundColor(new Color(240, 244, 248));

        tabla.addCell(cTotalLabel);
        tabla.addCell(cTotalIng);
        tabla.addCell(cTotalEgr);
        tabla.addCell(cTotalNeto);

        return tabla;
    }

    private List<Integer> obtenerAniosParaGraficas(List<Movimiento> movimientos) {
        Set<Integer> anios = new TreeSet<>();
        anios.add(2025);
        anios.add(2026);
        anios.add(LocalDate.now().getYear());

        if (movimientos != null) {
            for (Movimiento m : movimientos) {
                if (m.getFecha() != null) {
                    anios.add(m.getFecha().get(IsoFields.WEEK_BASED_YEAR));
                }
            }
        }
        return new ArrayList<>(anios);
    }

    private byte[] generarGraficaPoligonalAnualPorSemanaPng(List<Movimiento> movimientos, int anioObjetivo) throws Exception {
        int numSemanas = 52;
        if (movimientos != null) {
            for (Movimiento m : movimientos) {
                if (m.getFecha() != null && m.getFecha().get(IsoFields.WEEK_BASED_YEAR) == anioObjetivo) {
                    int sem = m.getFecha().get(IsoFields.WEEK_OF_WEEK_BASED_YEAR);
                    if (sem > numSemanas) {
                        numSemanas = sem;
                    }
                }
            }
        }

        double[] ingresosSem = new double[numSemanas];
        double[] egresosSem = new double[numSemanas];
        double maxValor = 100.0;

        if (movimientos != null) {
            for (Movimiento m : movimientos) {
                if (m.getFecha() == null || m.getMonto() == null || m.getTipo() == null) {
                    continue;
                }
                if (m.getFecha().get(IsoFields.WEEK_BASED_YEAR) == anioObjetivo) {
                    int idx = m.getFecha().get(IsoFields.WEEK_OF_WEEK_BASED_YEAR) - 1;
                    if (idx >= 0 && idx < numSemanas) {
                        double val = m.getMonto().doubleValue();
                        if (m.getTipo() == TipoMovimiento.INGRESO) {
                            ingresosSem[idx] += val;
                        } else if (m.getTipo() == TipoMovimiento.EGRESO) {
                            egresosSem[idx] += val;
                        }
                        maxValor = Math.max(maxValor, Math.max(ingresosSem[idx], egresosSem[idx]));
                    }
                }
            }
        }

        int width = 1040;
        int height = 520;
        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        // Fondo blanco y marco
        g2.setColor(Color.WHITE);
        g2.fillRect(0, 0, width, height);
        g2.setColor(new Color(220, 224, 230));
        g2.drawRect(10, 10, width - 20, height - 20);

        // Encabezado de gráfica poligonal
        g2.setColor(new Color(25, 55, 109));
        g2.setFont(new Font("SansSerif", Font.BOLD, 16));
        g2.drawString("Gráfica Poligonal: Ingresos vs. Egresos por Semana — Año " + anioObjetivo, 28, 38);

        // Leyenda poligonal
        Color colorIng = new Color(25, 135, 84);
        Color colorEgr = new Color(220, 53, 69);

        g2.setFont(new Font("SansSerif", Font.BOLD, 12));
        g2.setStroke(new BasicStroke(2.5f));
        g2.setColor(colorIng);
        g2.drawLine(width - 235, 32, width - 210, 32);
        g2.fillOval(width - 226, 28, 8, 8);
        g2.setColor(Color.DARK_GRAY);
        g2.drawString("Ingresos", width - 204, 37);

        g2.setColor(colorEgr);
        g2.drawLine(width - 130, 32, width - 105, 32);
        g2.fillOval(width - 121, 28, 8, 8);
        g2.setColor(Color.DARK_GRAY);
        g2.drawString("Egresos", width - 99, 37);

        int padLeft = 80;
        int padRight = 30;
        int padTop = 65;
        int padBottom = 72;
        int plotW = width - padLeft - padRight;
        int plotH = height - padTop - padBottom;
        int baseY = padTop + plotH;

        maxValor = maxValor * 1.15;

        // Líneas horizontales y etiquetas del eje Y
        g2.setFont(new Font("SansSerif", Font.PLAIN, 10));
        g2.setStroke(new BasicStroke(1.0f));
        int divisionesY = 5;
        for (int i = 0; i <= divisionesY; i++) {
            double ratio = (double) i / divisionesY;
            int y = baseY - (int) Math.round(ratio * plotH);
            g2.setColor(new Color(235, 238, 242));
            g2.drawLine(padLeft, y, padLeft + plotW, y);

            double montoEtiqueta = maxValor * ratio;
            String lbl = String.format("$%,.0f", montoEtiqueta);
            g2.setColor(Color.DARK_GRAY);
            g2.drawString(lbl, 16, y + 4);
        }

        // Ejes X y Y
        g2.setColor(new Color(70, 75, 80));
        g2.drawLine(padLeft, padTop, padLeft, baseY);
        g2.drawLine(padLeft, baseY, padLeft + plotW, baseY);

        // Coordenadas poligonales por semana
        int[] xs = new int[numSemanas];
        int[] ysIng = new int[numSemanas];
        int[] ysEgr = new int[numSemanas];

        double stepX = numSemanas > 1 ? (double) plotW / (numSemanas - 1) : 0.0;

        for (int s = 0; s < numSemanas; s++) {
            int x = padLeft + (int) Math.round(s * stepX);
            xs[s] = x;

            int hIng = (int) Math.round((ingresosSem[s] / maxValor) * plotH);
            int hEgr = (int) Math.round((egresosSem[s] / maxValor) * plotH);
            ysIng[s] = baseY - hIng;
            ysEgr[s] = baseY - hEgr;

            if ((s + 1) % 2 == 1 || s == 0 || s == numSemanas - 1) {
                String semLbl = "S" + (s + 1);
                g2.setColor(Color.DARK_GRAY);
                g2.drawString(semLbl, x - 7, baseY + 18);
            }
        }

        // Trazo poligonal de Egresos
        g2.setColor(colorEgr);
        g2.setStroke(new BasicStroke(2.2f));
        g2.drawPolyline(xs, ysEgr, numSemanas);
        for (int s = 0; s < numSemanas; s++) {
            if (egresosSem[s] > 0) {
                g2.fillOval(xs[s] - 3, ysEgr[s] - 3, 7, 7);
            }
        }

        // Trazo poligonal de Ingresos
        g2.setColor(colorIng);
        g2.setStroke(new BasicStroke(2.4f));
        g2.drawPolyline(xs, ysIng, numSemanas);
        for (int s = 0; s < numSemanas; s++) {
            if (ingresosSem[s] > 0) {
                g2.fillOval(xs[s] - 3, ysIng[s] - 3, 7, 7);
            }
        }

        g2.setFont(new Font("SansSerif", Font.BOLD, 11));
        g2.setColor(Color.DARK_GRAY);
        g2.drawString("Semanas del año (" + anioObjetivo + ")", padLeft + (plotW / 2) - 65, height - 16);

        g2.dispose();

        ByteArrayOutputStream outPng = new ByteArrayOutputStream();
        ImageIO.write(img, "png", outPng);
        return outPng.toByteArray();
    }

    private PdfPTable crearTablaCategorias(List<Object[]> datos,
                                           com.lowagie.text.Font fontBold,
                                           com.lowagie.text.Font fontNormal) {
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
        com.lowagie.text.Font fontHeader = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.WHITE);
        PdfPCell cell = new PdfPCell(new Phrase(texto, fontHeader));
        cell.setBackgroundColor(new Color(33, 37, 41));
        cell.setPadding(6);
        tabla.addCell(cell);
    }

    private PdfPCell celdaMonto(String texto, Color color, boolean bold) {
        com.lowagie.text.Font f = FontFactory.getFont(bold ? FontFactory.HELVETICA_BOLD : FontFactory.HELVETICA, 10, color);
        PdfPCell cell = new PdfPCell(new Phrase(texto, f));
        cell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        cell.setPadding(5);
        return cell;
    }
}
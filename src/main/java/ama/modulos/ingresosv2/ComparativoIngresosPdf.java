package ama.modulos.ingresosv2;

import java.io.IOException;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperExportManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.data.JRBeanCollectionDataSource;
import org.springframework.core.io.ClassPathResource;

/**
 * Genera el PDF del comparativo de cobranza con la misma agrupación, filtro y orden que la
 * pantalla: un renglón por zona o cobrador, con el total de cada período y la diferencia.
 */
public final class ComparativoIngresosPdf {

    private static final String SIN_ESPECIFICAR = "Sin especificar";
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final NumberFormat ENTERO = NumberFormat.getIntegerInstance(new Locale("es", "PY"));

    private ComparativoIngresosPdf() {
    }

    /** Un grupo (zona o cobrador) con su total en el período A y en el período B. */
    public record Grupo(String nombre, double a, double b) {
        double total() {
            return a + b;
        }

        double diferencia() {
            return a - b;
        }
    }

    /** Fila que llena la plantilla. Todos los valores ya vienen formateados como texto. */
    public static final class FilaPdf {
        private final String nombre;
        private final String a;
        private final String b;
        private final String diferencia;

        public FilaPdf(String nombre, String a, String b, String diferencia) {
            this.nombre = nombre;
            this.a = a;
            this.b = b;
            this.diferencia = diferencia;
        }

        public String getNombre() {
            return nombre;
        }

        public String getA() {
            return a;
        }

        public String getB() {
            return b;
        }

        public String getDiferencia() {
            return diferencia;
        }
    }

    /**
     * Filtra por las entidades seleccionadas (vacío = todas), suma por grupo en cada período y
     * ordena de mayor a menor total, igual que la tabla de la pantalla.
     */
    public static List<Grupo> agrupar(List<IngresoComparativoFilaV2> filas, Set<String> entidades, boolean cantidad) {
        Map<String, double[]> totales = new LinkedHashMap<>();
        if (filas != null) {
            for (IngresoComparativoFilaV2 fila : filas) {
                String nombre = fila.getNombre() == null || fila.getNombre().isBlank()
                        ? SIN_ESPECIFICAR : fila.getNombre();
                if (!entidades.isEmpty() && !entidades.contains(nombre)) {
                    continue;
                }
                double valor = cantidad
                        ? (fila.getCantidad() == null ? 0 : fila.getCantidad())
                        : (fila.getImporte() == null ? 0 : fila.getImporte());
                double[] item = totales.computeIfAbsent(nombre, clave -> new double[2]);
                item["A".equals(fila.getSerie()) ? 0 : 1] += valor;
            }
        }
        return totales.entrySet().stream()
                .map(entrada -> new Grupo(entrada.getKey(), entrada.getValue()[0], entrada.getValue()[1]))
                .sorted(Comparator.comparingDouble(Grupo::total).reversed())
                .toList();
    }

    public static byte[] generar(IngresoComparativoResponseV2 respuesta, Set<String> entidades, boolean cantidad,
            String sucursal) throws JRException, IOException {
        List<Grupo> grupos = agrupar(respuesta.getFilas(), entidades, cantidad);
        List<FilaPdf> filas = new ArrayList<>();
        double totalA = 0;
        double totalB = 0;
        for (Grupo grupo : grupos) {
            totalA += grupo.a();
            totalB += grupo.b();
            filas.add(new FilaPdf(grupo.nombre(), formato(grupo.a(), cantidad),
                    formato(grupo.b(), cantidad), formato(grupo.diferencia(), cantidad)));
        }
        if (filas.isEmpty()) {
            filas.add(new FilaPdf("Sin datos para comparar.", "", "", ""));
        }

        String periodoA = periodo(respuesta.getDesdeA(), respuesta.getHastaA());
        String periodoB = periodo(respuesta.getDesdeB(), respuesta.getHastaB());
        Map<String, Object> parametros = new HashMap<>();
        parametros.put("titulo", "Comparativo de cobranza" + (cantidad ? " (cantidad)" : " (importe)"));
        parametros.put("sucursal", sucursal == null ? "" : sucursal);
        parametros.put("seleccion", entidades.isEmpty() ? "Total general" : String.join(", ", entidades));
        parametros.put("periodoA", periodoA);
        parametros.put("periodoB", periodoB);
        parametros.put("etiquetaA", "Período A");
        parametros.put("etiquetaB", "Período B");
        parametros.put("grupo", "Zona".equalsIgnoreCase(respuesta.getAgrupacion()) ? "Zona" : "Cobrador");
        parametros.put("totalA", formato(totalA, cantidad));
        parametros.put("totalB", formato(totalB, cantidad));
        parametros.put("diferencia", formato(totalA - totalB, cantidad));

        JasperReport reporte;
        try (var plantilla = new ClassPathResource("reportes/comparativoIngresos.jasper").getInputStream()) {
            reporte = (JasperReport) net.sf.jasperreports.engine.util.JRLoader.loadObject(plantilla);
        }
        var impresion = JasperFillManager.fillReport(reporte, parametros, new JRBeanCollectionDataSource(filas));
        return JasperExportManager.exportReportToPdf(impresion);
    }

    static String formato(double valor, boolean cantidad) {
        return cantidad ? ENTERO.format(valor) : "Gs. " + ENTERO.format(valor);
    }

    private static String periodo(LocalDate desde, LocalDate hasta) {
        if (desde == null || hasta == null) {
            return "";
        }
        return desde.format(FECHA) + " al " + hasta.format(FECHA);
    }
}

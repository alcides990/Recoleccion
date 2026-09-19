package ama.servicio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import ama.dao.UsuarioSistemaDao;
import ama.dominio.Sucursal;
import ama.dominio.UsuarioSistema;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Prueba de carga explícita: crea 10 puntos y emite 10 comprobantes concurrentes
 * en cada uno (100 en total). No se ejecuta con la suite ordinaria.
 */
@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@EnabledIfSystemProperty(named = "autoimpresor.performance", matches = "true")
class AutoimpresorConcurrenciaIntegrationTest {

    private static final int CANTIDAD_PUNTOS = 10;
    private static final int EMISIONES_POR_PUNTO = 10;
    private static final int TOTAL_EMISIONES = CANTIDAD_PUNTOS * EMISIONES_POR_PUNTO;

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private UsuarioSistemaDao usuariosSistema;
    @Autowired
    private ObjectMapper objectMapper;

    private int codigoSucursal;
    private int codigoEmpresa;
    private int codigoTimbrado;
    private int numeroTimbrado;
    private int primerPunto;
    private Map<String, Object> servicioBase;
    private MockHttpSession sesion;

    @BeforeEach
    void prepararDatosFiscales() {
        UsuarioSistema usuarioSistema = usuariosSistema.listar(PageRequest.of(0, 20)).stream()
                .filter(usuario -> usuario.getSucursal() != null)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No existe usuario de sistema para la prueba"));
        codigoSucursal = usuarioSistema.getSucursal().getCodigoSucursal();
        codigoEmpresa = jdbc.queryForObject("""
                SELECT codigo_empresa FROM sucursales WHERE codigo_sucursal = ?
                """, Integer.class, codigoSucursal);
        servicioBase = jdbc.queryForMap("""
                SELECT s.cuenta_corriente, u.codigo_usuario,
                       CONCAT(u.nombre, ' ', COALESCE(u.apellido, '')) razon_social,
                       s.codigo_categoria, c.tarifa,
                       (SELECT codigo_cobrador FROM cobradores ORDER BY codigo_cobrador LIMIT 1) codigo_cobrador
                  FROM servicios s
                  JOIN usuarios u ON u.codigo_usuario = s.codigo_usuario
                  JOIN categorias c ON c.codigo_categoria = s.codigo_categoria
                                  AND c.codigo_sucursal = s.codigo_sucursal
                 WHERE s.codigo_sucursal = ? AND s.codigo_estado = 1
                 LIMIT 1
                """, codigoSucursal);

        codigoTimbrado = jdbc.queryForObject(
                "SELECT COALESCE(MAX(codigo_timbrado), 0) + 1000 FROM timbrados", Integer.class);
        numeroTimbrado = jdbc.queryForObject(
                "SELECT COALESCE(MAX(numero_timbrado), 0) + 1000 FROM timbrados", Integer.class);
        primerPunto = jdbc.queryForObject("""
                SELECT COALESCE(MAX(codigo_punto_expedicion), 0) + 1000
                  FROM puntos_expedicion WHERE codigo_sucursal = ?
                """, Integer.class, codigoSucursal);

        jdbc.update("""
                INSERT INTO timbrados
                    (codigo_timbrado, numero_timbrado, fecha_inicio, fecha_fin,
                     codigo_empresa, codigo_estado)
                VALUES (?, ?, ?, ?, ?, 1)
                """, codigoTimbrado, numeroTimbrado, LocalDate.now().minusDays(1),
                LocalDate.now().plusYears(1), codigoEmpresa);

        for (int indice = 0; indice < CANTIDAD_PUNTOS; indice++) {
            int punto = primerPunto + indice;
            jdbc.update("""
                    INSERT INTO puntos_expedicion
                        (codigo_punto_expedicion, codigo_sucursal, punto_expedicion,
                         codigo_empresa, codigo_estado)
                    VALUES (?, ?, ?, ?, 1)
                    """, punto, codigoSucursal, String.format("T%04d", indice + 1), codigoEmpresa);
            jdbc.update("""
                    INSERT INTO detalle_timbrado
                        (codigo_timbrado, codigo_punto_expedicion, codigo_sucursal,
                         codigo_serie, codigo_estado, modo_emision, numero_desde, numero_hasta)
                    VALUES (?, ?, ?, 1, 1, 'AUTOIMPRESOR', 1, 9999999)
                    """, codigoTimbrado, punto, codigoSucursal);
        }

        UsuarioSistema usuarioSesion = new UsuarioSistema(usuarioSistema.getCodigoUsuarioSistema());
        usuarioSesion.setSucursal(new Sucursal(codigoSucursal));
        sesion = new MockHttpSession();
        sesion.setAttribute("usuarioSistema", usuarioSesion);

        System.out.printf("%nAUTOIMPRESOR_FIXTURE timbrado=%d numeroTimbrado=%d "
                        + "sucursal=%d puntos=%d..%d limpiezaAutomatica=false%n",
                codigoTimbrado, numeroTimbrado, codigoSucursal, primerPunto,
                primerPunto + CANTIDAD_PUNTOS - 1);
    }

    @Test
    void registraCienComprobantesEnDiezPuntosConcurrentes() throws Exception {
        ExecutorService ejecutor = Executors.newFixedThreadPool(TOTAL_EMISIONES);
        CountDownLatch preparados = new CountDownLatch(TOTAL_EMISIONES);
        CountDownLatch inicio = new CountDownLatch(1);
        List<Future<ResultadoEmision>> futuros = new ArrayList<>();

        try {
            for (int puntoIndice = 0; puntoIndice < CANTIDAD_PUNTOS; puntoIndice++) {
                int punto = primerPunto + puntoIndice;
                for (int emision = 0; emision < EMISIONES_POR_PUNTO; emision++) {
                    futuros.add(ejecutor.submit(() -> {
                        preparados.countDown();
                        assertTrue(inicio.await(20, TimeUnit.SECONDS), "No inició la barrera concurrente");
                        long inicioSolicitud = System.nanoTime();
                        var respuesta = mockMvc.perform(post("/comprobante/guardar")
                                        .session(sesion)
                                        .contentType("application/json")
                                        .content(objectMapper.writeValueAsBytes(solicitud(punto))))
                                .andReturn().getResponse();
                        long duracionMs = Duration.ofNanos(
                                System.nanoTime() - inicioSolicitud).toMillis();
                        return new ResultadoEmision(punto, respuesta.getStatus(),
                                respuesta.getContentAsString(), duracionMs);
                    }));
                }
            }

            assertTrue(preparados.await(20, TimeUnit.SECONDS),
                    "No se prepararon las 100 solicitudes a tiempo");
            long inicioLote = System.nanoTime();
            inicio.countDown();

            List<ResultadoEmision> resultados = new ArrayList<>();
            for (Future<ResultadoEmision> futuro : futuros) {
                resultados.add(futuro.get(90, TimeUnit.SECONDS));
            }
            long totalMs = Duration.ofNanos(System.nanoTime() - inicioLote).toMillis();

            List<ResultadoEmision> errores = resultados.stream()
                    .filter(resultado -> resultado.estadoHttp() != 200)
                    .toList();
            assertTrue(errores.isEmpty(), () -> "Emisiones rechazadas: " + errores);
            verificarNumeracionFiscal();
            imprimirMetricas(resultados, totalMs);
        } finally {
            ejecutor.shutdownNow();
            ejecutor.awaitTermination(10, TimeUnit.SECONDS);
        }
    }

    private Map<String, Object> solicitud(int punto) {
        Map<String, Object> solicitud = new LinkedHashMap<>();
        solicitud.put("cuentaCorriente", servicioBase.get("cuenta_corriente"));
        solicitud.put("razonSocial", servicioBase.get("razon_social"));
        solicitud.put("codigoUsuario", servicioBase.get("codigo_usuario"));
        solicitud.put("codigoSerie", 1);
        solicitud.put("codigoTimbrado", codigoTimbrado);
        solicitud.put("numeroComprobante", 1);
        solicitud.put("codigoPuntoExpedicion", punto);
        solicitud.put("codigoTipoComprobante", 1);
        solicitud.put("codigoCobrador", servicioBase.get("codigo_cobrador"));
        solicitud.put("codigoComision", 1);
        solicitud.put("codigoCondicionVenta", 1);
        solicitud.put("fechaPago", LocalDate.now());
        solicitud.put("cantidadPago", 1);
        solicitud.put("cantidadDeuda", 0);
        solicitud.put("codigoCategoria", servicioBase.get("codigo_categoria"));
        solicitud.put("tarifa", servicioBase.get("tarifa"));
        solicitud.put("recargoPago", 0);
        solicitud.put("saldoAnterior", 0);
        solicitud.put("totalImporte", servicioBase.get("tarifa"));
        solicitud.put("detallePago", List.of(Map.of(
                "detallePagoPK", Map.of("codigoMetodoPago", 1),
                "importe", servicioBase.get("tarifa"))));
        return solicitud;
    }

    private void verificarNumeracionFiscal() {
        int total = jdbc.queryForObject("""
                SELECT COUNT(*) FROM comprobantes
                 WHERE codigo_timbrado = ? AND codigo_sucursal = ?
                """, Integer.class, codigoTimbrado, codigoSucursal);
        assertEquals(TOTAL_EMISIONES, total);

        for (int indice = 0; indice < CANTIDAD_PUNTOS; indice++) {
            int punto = primerPunto + indice;
            Map<String, Object> resumen = jdbc.queryForMap("""
                    SELECT COUNT(*) cantidad,
                           COUNT(DISTINCT numero_comprobante) distintos,
                           MIN(numero_comprobante) minimo,
                           MAX(numero_comprobante) maximo
                      FROM comprobantes
                     WHERE codigo_timbrado = ? AND codigo_sucursal = ?
                       AND codigo_punto_expedicion = ?
                    """, codigoTimbrado, codigoSucursal, punto);
            assertEquals(EMISIONES_POR_PUNTO, ((Number) resumen.get("cantidad")).intValue());
            assertEquals(EMISIONES_POR_PUNTO, ((Number) resumen.get("distintos")).intValue());
            assertEquals(1, ((Number) resumen.get("minimo")).intValue());
            assertEquals(EMISIONES_POR_PUNTO, ((Number) resumen.get("maximo")).intValue());
        }
    }

    private void imprimirMetricas(List<ResultadoEmision> resultados, long totalMs) {
        List<Long> latencias = resultados.stream().map(ResultadoEmision::duracionMs)
                .sorted().toList();
        double promedio = latencias.stream().mapToLong(Long::longValue).average().orElse(0);
        long p50 = percentil(latencias, 0.50);
        long p95 = percentil(latencias, 0.95);
        long maximo = latencias.get(latencias.size() - 1);
        double porSegundo = totalMs == 0 ? TOTAL_EMISIONES
                : TOTAL_EMISIONES * 1000.0 / totalMs;

        System.out.printf("%nAUTOIMPRESOR_CARGA puntos=%d emisionesPorPunto=%d total=%d "
                        + "loteMs=%d promedioMs=%.2f p50Ms=%d p95Ms=%d maxMs=%d throughput=%.2f/s%n",
                CANTIDAD_PUNTOS, EMISIONES_POR_PUNTO, TOTAL_EMISIONES, totalMs,
                promedio, p50, p95, maximo, porSegundo);

        IntStream.range(0, CANTIDAD_PUNTOS).forEach(indice -> {
            int punto = primerPunto + indice;
            var tiempos = resultados.stream().filter(r -> r.punto() == punto)
                    .map(ResultadoEmision::duracionMs).sorted().toList();
            System.out.printf("AUTOIMPRESOR_PUNTO punto=%d promedioMs=%.2f maxMs=%d%n",
                    punto, tiempos.stream().mapToLong(Long::longValue).average().orElse(0),
                    tiempos.get(tiempos.size() - 1));
        });
    }

    private long percentil(List<Long> valores, double percentil) {
        int indice = Math.max(0, (int) Math.ceil(percentil * valores.size()) - 1);
        return valores.get(indice);
    }

    private record ResultadoEmision(int punto, int estadoHttp, String respuesta,
            long duracionMs) {
        @Override
        public String toString() {
            return "punto=" + punto + ", HTTP=" + estadoHttp + ", respuesta=" + respuesta;
        }
    }
}

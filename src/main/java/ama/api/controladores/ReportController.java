package ama.api.controladores;

import ama.DTO.ZonaDTO;
import ama.dao.ComprobanteDao;
import ama.dao.ServicioDao;
import ama.dominio.Cobrador;
import ama.dominio.Comision;
import ama.dominio.Sucursal;
import ama.dominio.UsuarioSistema;
import ama.modulos.rg90.Rg90Archivo;
import ama.modulos.rg90.Rg90ExportService;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.Map;
import javax.sql.DataSource;
import lombok.extern.slf4j.Slf4j;
import net.sf.jasperreports.engine.*;
import net.sf.jasperreports.engine.util.JRLoader;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import ama.servicio.CobradorService;
import ama.servicio.ZonaService;
import ama.servicio.CiudadService;
import ama.servicio.SerieService;
import ama.servicio.ComisionService;
import ama.servicio.SucursalService;
import ama.servicio.TipoComprobanteService;
import ama.utilerias.NombreArchivoReporte;
import ama.utilerias.ReportGenerator;
import ama.utilerias.Reporte;
import jakarta.servlet.http.HttpSession;
import java.util.List;

@Slf4j
@Controller
@RequestMapping("/reporte")
public class ReportController {

    public static final String RUTA_COMISIONES = "reportes/comisionesPorCobrador.jasper";

    @Autowired
    private CiudadService servicioCiudad;
    @Autowired
    private ZonaService servicioZona;
    @Autowired
    private CobradorService servicioCobrador;
    @Autowired
    private HttpSession httpSession;
    @Autowired
    private DataSource dataSource;
    @Autowired
    private ComprobanteDao comprobanteDao;
    @Autowired
    private ServicioDao servicioDao;
    @Autowired
    private SerieService serieService;
    @Autowired
    private ComisionService comisionService;
    @Autowired
    private SucursalService sucursalService;
    @Autowired
    private Rg90ExportService rg90ExportService;
    @Autowired
    private TipoComprobanteService tipoComprobanteService;

    @GetMapping
    public String getReporte(Model model) {
        Sucursal sucursal = getSucursalSession();
        var cobrador = servicioCobrador.listarIsEstadoActivo(sucursal);
        model.addAttribute("cobradores", cobrador);
        model.addAttribute("totalFacturas", comprobanteDao.contarPorSucursal(sucursal.getCodigoSucursal()));
        model.addAttribute("facturasAnuladas", comprobanteDao.contarAnuladosPorSucursal(sucursal.getCodigoSucursal()));
        model.addAttribute("totalServicios", servicioDao.contarServiciosPorSucursal(sucursal.getCodigoSucursal()));
        model.addAttribute("series", serieService.listar());
        model.addAttribute("comisiones", comisionService.listar());
        model.addAttribute("tiposComprobante", tipoComprobanteService.listar());
        model.addAttribute("sucursalesRg90", esRoot(getUserSession()) ? sucursalService.listar() : List.of(sucursal));
        model.addAttribute("puedeExportarRg90Todas", esRoot(getUserSession()));

     List<ZonaDTO> zona = servicioZona.listar()
        .stream()
        .map(z -> ZonaDTO.builder()
                .codigoZona(z.getCodigoZona())
                .nombreZona(z.getNombreZona())
                .cobrador(z.getCobrador())
                .build())
        .toList();

        model.addAttribute("zonas", zona);

        return "reportes/reporte";
    }

    @GetMapping("/comisiones")
    @ResponseBody
    public ResponseEntity<?> listarComisionesReporte() {
        if (getUserSession() == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(comisionService.listar().stream().map(comision -> {
            Map<String, Object> item = new HashMap<>();
            item.put("codigoComision", comision.getCodigoComision());
            item.put("nombreComision", comision.getNombreComision() == null ? "" : comision.getNombreComision());
            item.put("comision", comision.getComision() == null ? "" : comision.getComision());
            return item;
        }).toList());
    }

    @PostMapping("/ciudad")
    public ResponseEntity<byte[]> getCiudadReport(
            Map<String, Object> parameters) throws SQLException {
        try (
                Connection conexion = dataSource.getConnection()) {
            InputStream jasperStream = new ClassPathResource("reportes/ciudades.jasper").getInputStream();
            JasperReport jasperReport = (JasperReport) JRLoader.loadObject(jasperStream);
            JasperPrint jasperPrint = JasperFillManager.fillReport(jasperReport, parameters, conexion);

            HttpHeaders headers = new HttpHeaders();
            ContentDisposition conetenDisposicion = ContentDisposition.builder("inline").filename("ciudades.pdf")
                    .build();
            // set the PDF format
            headers.setContentType(MediaType.APPLICATION_PDF);
            headers.setContentDisposition(ContentDisposition.builder("inline").build());
            // headers.setContentDispositionFormData("filename", "ciudades.pdf");
            // create the report in PDF format
            return new ResponseEntity<>(JasperExportManager.exportReportToPdf(jasperPrint), headers, HttpStatus.OK);

        } catch (IOException | SQLException | JRException e) {
            return new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    @PostMapping("/detalle_zona")
    public ResponseEntity<?> reporteDetalleZona(
            @RequestParam("codigoZona") Integer codigoZona,
            @RequestParam("codigoCobrador") Integer codigoCobrador,
            @RequestParam("desde") Integer desde,
            @RequestParam("hasta") Integer hasta) throws JRException, IOException, SQLException {
        Map<String, Object> parametro = new HashMap<>();
        parametro.put("codigoSucursal", getSucursalSession().getCodigoSucursal());
        parametro.put("codigoCobrador", codigoCobrador);
        parametro.put("codigoZona", codigoZona);
        parametro.put("desde", desde);
        parametro.put("hasta", hasta);
        Reporte reporte = Reporte.builder()
                .conexion(dataSource.getConnection())
                .nombre(NombreArchivoReporte.de("detalle-zona", String.valueOf(codigoZona)))
                .ruta("reportes/detalleZona.jasper")
                .parametros(parametro)
                .build();
        return new ReportGenerator().getReporte(reporte);
    }

    @PostMapping("/facturas_omitidas")
    public ResponseEntity<?> reporteFacturasOmitidas(
            @RequestParam("codigoSerie") Integer codigoSerie,
            @RequestParam("desde") Integer desde,
            @RequestParam("hasta") Integer hasta) throws SQLException {
        if (codigoSerie == null || codigoSerie < 0
                || desde == null || hasta == null || desde < 0 || hasta < desde) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("mensaje", "El rango de comprobantes no es válido."));
        }
        Integer codigoSucursal = getSucursalSession().getCodigoSucursal();
        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        Integer numeroMaximoRegistrado = jdbcTemplate.queryForObject("""
                SELECT MAX(c.numero_comprobante)
                  FROM comprobantes c
                 WHERE c.codigo_sucursal = ?
                   AND (? = 0 OR c.codigo_serie = ?)
                   AND c.numero_comprobante BETWEEN ? AND ?
                """, Integer.class, codigoSucursal, codigoSerie, codigoSerie, desde, hasta);

        if (numeroMaximoRegistrado == null) {
            String serie = codigoSerie == 0 ? "todas las series" : "la serie seleccionada";
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                    "mensaje", "No existen comprobantes registrados para " + serie + "."));
        }

        int hastaEfectivo = numeroMaximoRegistrado;
        if ((long) hastaEfectivo - desde > 99999) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("mensaje", "El rango efectivo no puede superar 100.000 comprobantes."));
        }

        Long comprobantesEnRango = jdbcTemplate.queryForObject("""
                SELECT COUNT(DISTINCT c.numero_comprobante)
                  FROM comprobantes c
                 WHERE c.codigo_sucursal = ?
                   AND (? = 0 OR c.codigo_serie = ?)
                   AND c.numero_comprobante BETWEEN ? AND ?
                """, Long.class, codigoSucursal, codigoSerie, codigoSerie, desde, hastaEfectivo);

        if (comprobantesEnRango == null || comprobantesEnRango == 0) {
            String serie = codigoSerie == 0 ? "todas las series" : "la serie seleccionada";
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                    "mensaje", "No existen comprobantes registrados en el rango proporcionado para " + serie + "."));
        }

        long cantidadNumerosRango = (long) hastaEfectivo - desde + 1;
        if (comprobantesEnRango >= cantidadNumerosRango) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                    "mensaje", "Sin resultados: no existen comprobantes omitidos dentro del rango proporcionado."));
        }

        Map<String, Object> parametros = new HashMap<>();
        parametros.put("codigoSucursal", codigoSucursal);
        parametros.put("codigoSerie", codigoSerie);
        parametros.put("desde", desde);
        parametros.put("hasta", hastaEfectivo);

        Reporte reporte = Reporte.builder()
                .conexion(dataSource.getConnection())
                .nombre(NombreArchivoReporte.de("facturas-omitidas", String.valueOf(codigoSerie)))
                .ruta("reportes/facturasOmitidas.jasper")
                .parametros(parametros)
                .build();
        return new ReportGenerator().getReporte(reporte);
    }

    @PostMapping("/detalle_manzana")
    public ResponseEntity<?> reporteDetalleManzana(
            @RequestParam("manzana") Integer manzana,
            @RequestParam("codigoZona") Integer codigoZona,
            @RequestParam("desde") Integer desde,
            @RequestParam("hasta") Integer hasta) throws JRException, IOException, SQLException {
        Map<String, Object> parametro = new HashMap<>();
        parametro.put("codigoSucursal", getSucursalSession().getCodigoSucursal());
        parametro.put("codigoZona", codigoZona);
        parametro.put("manzana", manzana);
        parametro.put("desde", desde);
        parametro.put("hasta", hasta);
        Reporte reporte = Reporte.builder()
                .conexion(dataSource.getConnection())
                .nombre(NombreArchivoReporte.de("detalle-manzana", String.valueOf(manzana)))
                .ruta("reportes/detalleManzana.jasper")
                .parametros(parametro)
                .build();
        return new ReportGenerator().getReporte(reporte);
    }

    @PostMapping("/ingresos")
    public ResponseEntity<?> reporteIngresosPorZona(
            @RequestParam("grupo") String grupo,
            @RequestParam("ingresos-desde") String desde,
            @RequestParam("ingresos-hasta") String hasta,
            @RequestParam(name = "codigoCobrador", required = false, defaultValue = "0") Integer codigoCobrador,
            @RequestParam(name = "codigoSerie", required = false, defaultValue = "0") Integer codigoSerie,
            @RequestParam(name = "codigoComision", required = false) String codigosComision,
            @RequestParam(name = "codigoCobradores", required = false) String codigosCobrador)
            throws JRException, IOException, SQLException {
        Map<String, Object> parametro = new HashMap<>();
        String nombre = NombreArchivoReporte.de("ingresos-zona", desde + "-" + hasta);
        parametro.put("desde", desde);
        parametro.put("hasta", hasta);
        parametro.put("codigoSucursal", getSucursalSession().getCodigoSucursal());
        String ruta = "";
        if (grupo.equals("zona")) {
            ruta = "reportes/ingresosPorZona.jasper";
        } else if (grupo.equals("cob")) {
            nombre = NombreArchivoReporte.de("ingresos-cobrador", desde + "-" + hasta);
            ruta = "reportes/ingresosPorCobrador.jasper";
        } else if (grupo.equals("comision")) {
            String comisionesSeleccionadas = "Todas las comisiones";
            if (codigosComision != null && !codigosComision.isBlank()) {
                List<Integer> codigos = java.util.Arrays.stream(codigosComision.split(","))
                        .map(String::trim).filter(s -> !s.isEmpty()).map(Integer::valueOf).toList();
                List<String> nombres = new java.util.ArrayList<>();
                for (Integer codigo : codigos) {
                    Comision comision = comisionService.encontrar(new Comision(codigo));
                    if (comision == null) {
                        return ResponseEntity.status(HttpStatus.CONFLICT)
                                .body(Map.of("mensaje", "Seleccione comisiones válidas."));
                    }
                    nombres.add(comision.getNombreComision());
                }
                comisionesSeleccionadas = String.join(", ", nombres);
                codigosComision = codigos.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(","));
            }
            String cobradoresSeleccionados = "Todos los cobradores";
            if (codigosCobrador != null && !codigosCobrador.isBlank()) {
                List<Integer> codigos = java.util.Arrays.stream(codigosCobrador.split(","))
                        .map(String::trim).filter(s -> !s.isEmpty()).map(Integer::valueOf).toList();
                List<String> nombres = new java.util.ArrayList<>();
                for (Integer codigo : codigos) {
                    Cobrador cobrador = servicioCobrador.encontrar(new Cobrador(codigo));
                    if (cobrador == null) {
                        return ResponseEntity.status(HttpStatus.CONFLICT)
                                .body(Map.of("mensaje", "Seleccione cobradores válidos."));
                    }
                    nombres.add(cobrador.getNombreCompleto());
                }
                cobradoresSeleccionados = String.join(", ", nombres);
                codigosCobrador = codigos.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(","));
            }
            nombre = NombreArchivoReporte.de("comision", null);
            ruta = RUTA_COMISIONES;
            parametro.put("codigoComisiones", codigosComision == null ? "" : codigosComision);
            parametro.put("comisionSeleccionada", comisionesSeleccionadas);
            parametro.put("codigoCobradores", codigosCobrador == null ? "" : codigosCobrador);
            parametro.put("cobradorSeleccionado", cobradoresSeleccionados);
        } else if (grupo.equals("seguimiento")) {
            String nombreCobrador = "Todos los cobradores";
            if (codigoCobrador != 0) {
                Cobrador cobrador = servicioCobrador.encontrar(new Cobrador(codigoCobrador));
                if (cobrador == null) {
                    return ResponseEntity.status(HttpStatus.CONFLICT)
                            .body(Map.of("mensaje", "Seleccione un cobrador válido."));
                }
                nombreCobrador = cobrador.getNombreCompleto();
            }
            nombre = NombreArchivoReporte.de("seguimiento", nombreCobrador);
            ruta = "reportes/seguimientoCobrador.jasper";
            parametro.put("codigoCobrador", codigoCobrador);
            parametro.put("codigoSerie", codigoSerie);
            parametro.put("cobrador", nombreCobrador);
        } else {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("mensaje", "Tipo de reporte no válido."));
        }
        Reporte reporte = Reporte.builder()
                .conexion(dataSource.getConnection())
                .nombre(nombre)
                .ruta(ruta)
                .parametros(parametro)
                .build();
        return new ReportGenerator().getReporte(reporte);
    }

    @PostMapping("/cobranza-categoria")
    public ResponseEntity<?> reporteCobranzaPorCategoria(
            @RequestParam(name = "agrupacion", defaultValue = "GENERAL") String agrupacion,
            @RequestParam("desde") String desdeTexto,
            @RequestParam("hasta") String hastaTexto) throws SQLException {
        String agrupacionNormalizada = agrupacion == null
                ? "GENERAL" : agrupacion.trim().toUpperCase();
        String descripcion = switch (agrupacionNormalizada) {
            case "GENERAL" -> "General";
            case "ZONA" -> "Por zona";
            case "COBRADOR" -> "Por cobrador";
            default -> null;
        };
        if (descripcion == null) {
            return ResponseEntity.badRequest()
                    .body(Map.of("mensaje", "La agrupación seleccionada no es válida."));
        }

        LocalDate desde;
        LocalDate hasta;
        try {
            desde = LocalDate.parse(desdeTexto);
            hasta = LocalDate.parse(hastaTexto);
        } catch (DateTimeParseException | NullPointerException ex) {
            return ResponseEntity.badRequest()
                    .body(Map.of("mensaje", "Seleccione un rango de fechas válido."));
        }
        if (hasta.isBefore(desde)) {
            return ResponseEntity.badRequest()
                    .body(Map.of("mensaje", "La fecha hasta no puede ser anterior a la fecha desde."));
        }

        Sucursal sucursal = getSucursalSession();
        Map<String, Object> parametros = new HashMap<>();
        parametros.put("codigoSucursal", sucursal.getCodigoSucursal());
        parametros.put("sucursal", sucursal.getNombreSucursal());
        parametros.put("desde", java.sql.Date.valueOf(desde));
        parametros.put("hasta", java.sql.Date.valueOf(hasta));
        parametros.put("agrupacion", agrupacionNormalizada);
        parametros.put("agrupacionDescripcion", descripcion);

        Reporte reporte = Reporte.builder()
                .conexion(dataSource.getConnection())
                .nombre(NombreArchivoReporte.de("cobranza-categoria", agrupacionNormalizada))
                .ruta("reportes/cobranzaPorCategoria.jasper")
                .parametros(parametros)
                .build();
        return new ReportGenerator().getReporte(reporte);
    }

    @PostMapping("/usuarios-servicio")
    public ResponseEntity<?> reporteUsuariosServicio(
            @RequestParam(name = "agrupacion", defaultValue = "GENERAL") String agrupacion)
            throws SQLException {
        String agrupacionNormalizada = agrupacion == null
                ? "GENERAL" : agrupacion.trim().toUpperCase();
        String descripcion = switch (agrupacionNormalizada) {
            case "GENERAL" -> "General";
            case "ZONA" -> "Por zona";
            case "COBRADOR" -> "Por cobrador";
            default -> null;
        };
        if (descripcion == null) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("mensaje", "La agrupación seleccionada no es válida."));
        }

        Sucursal sucursal = getSucursalSession();
        Map<String, Object> parametros = new HashMap<>();
        parametros.put("codigoSucursal", sucursal.getCodigoSucursal());
        parametros.put("sucursal", sucursal.getNombreSucursal());
        parametros.put("agrupacion", agrupacionNormalizada);
        parametros.put("agrupacionDescripcion", descripcion);

        Reporte reporte = Reporte.builder()
                .conexion(dataSource.getConnection())
                .nombre(NombreArchivoReporte.de("servicios-categoria", agrupacionNormalizada))
                .ruta("reportes/usuariosServicioPorCategoria.jasper")
                .parametros(parametros)
                .build();
        return new ReportGenerator().getReporte(reporte);
    }

    @PostMapping("/rg90/ventas")
    public ResponseEntity<?> exportarRg90Ventas(
            @RequestParam("desde") String desde,
            @RequestParam("hasta") String hasta,
            @RequestParam(name = "codigoTipoComprobante", defaultValue = "0") Integer codigoTipoComprobante,
            @RequestParam(name = "codigoSucursal", required = false) Integer codigoSucursal) {
        try {
            int sucursalFiltro = resolverSucursalRg90(codigoSucursal);
            Rg90Archivo archivo = rg90ExportService.exportarVentas(getSucursalSession(), sucursalFiltro,
                    LocalDate.parse(desde), LocalDate.parse(hasta), codigoTipoComprobante);
            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                    .contentLength(archivo.contenido().length)
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            ContentDisposition.attachment().filename(archivo.nombreArchivo()).build().toString())
                    .body(archivo.contenido());
        } catch (DateTimeParseException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("mensaje", "Seleccione un rango de fechas válido."));
        } catch (IllegalArgumentException | IllegalStateException ex) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("mensaje", ex.getMessage()));
        }
    }

    @GetMapping("/imprimir")
    @ResponseBody
    public void imorimir(Map<String, Object> parameters, HttpServletResponse response)
            throws JRException, IOException, SQLException {
        InputStream jasperStream = new ClassPathResource("reportes/ciudades.jasper").getInputStream();
        JasperReport jasperReport = (JasperReport) JRLoader.loadObject(jasperStream);
        JasperPrint jasperPrint = JasperFillManager.fillReport(jasperReport, parameters, dataSource.getConnection());
        response.setContentType("application/pdf");
        response.setHeader("Content-Disposition", "inline; filename=ciudades.pdf");
        final OutputStream outputStream = response.getOutputStream();
        JasperExportManager.exportReportToPdfStream(jasperPrint, outputStream);
        // JasperPrintManager.printReport(jasperPrint, false);
    }

    private UsuarioSistema getUserSession() {
        return (UsuarioSistema) httpSession.getAttribute("usuarioSistema");
    }

    private Sucursal getSucursalSession() {
        return getUserSession().getSucursal();
    }

    private int resolverSucursalRg90(Integer codigoSucursal) {
        if (esRoot(getUserSession())) {
            return codigoSucursal == null ? getSucursalSession().getCodigoSucursal() : codigoSucursal;
        }
        return getSucursalSession().getCodigoSucursal();
    }

    private boolean esRoot(UsuarioSistema usuario) {
        return usuario != null && usuario.getDetalleUsuarioSistema() != null
                && usuario.getDetalleUsuarioSistema().stream()
                        .anyMatch(detalle -> detalle.getRol() != null
                        && "ROOT".equals(detalle.getRol().getNombre()));
    }
}

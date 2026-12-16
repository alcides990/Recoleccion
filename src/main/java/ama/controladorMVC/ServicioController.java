package ama.controladorMVC;

import ama.dominio.*;
import ama.servicio.*;
import ama.utilerias.PageRender;
import ama.utilerias.ReportGenerator;
import ama.utilerias.Reporte;
import ama.modulos.comprobantesv2.DataTableResponseV2;
import jakarta.servlet.http.HttpSession;
import java.sql.SQLException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Controller
@RequestMapping("/servicio")
public class ServicioController {

    @Autowired
    private HttpSession httpSession;
    @Autowired
    private ServicioService servicioServicio;
    @Autowired
    private CategoriaService servicioCategoria;
    @Autowired
    private ParametroService parametroService;

    @Autowired
    private SucursalService servicioSucursal;

    @Autowired
    private CiudadService servicioCiudad;

    @Autowired
    private EstadoService servicioEstado;
    @Autowired
    private TipoDocumentoService servicioTipoDocumento;

    @Autowired
    private ComprobanteService comprobanteService;

    @Autowired
    private UsuarioService servicioUsuario;
    @Autowired
    private ManzanaService servicioManzana;
    @Autowired
    private DataSource dataSource;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private UbicacionServicioService ubicacionServicioService;
    @Autowired
    private GoogleMapsUbicacionService googleMapsUbicacionService;
    @Autowired
    private AuditoriaEntidadService auditoriaEntidad;
    @Autowired
    private EliminacionEntidadService eliminacionEntidadService;
    private ReportGenerator reportGenerator;

    @GetMapping("/listar")
    public String listarServicios(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "cantidadRegistro", defaultValue = "10") int cantElemento,
            Model modelo) {
        modelo.addAttribute("titulo", "Cuenta");
        modelo.addAttribute("versionDos", false);
        Pageable pageable = PageRequest.of(page, cantElemento);
        var servicios = servicioServicio.listar(pageable);
        PageRender pageRender = new PageRender("/servicio/listar", servicios);
        modelo.addAttribute("page", pageRender);
        modelo.addAttribute("cantElemento", cantElemento);
        modelo.addAttribute("servicios", servicios);

        List<Categoria> categorias = servicioCategoria.listar(getSucursalSession());
        modelo.addAttribute("categorias", categorias);

        List<Sucursal> sucursales = servicioSucursal.listar();
        modelo.addAttribute("sucursales", getSucursalSession());

        var estado = servicioEstado.findByEstadoIn(Arrays.asList("ACTIVO", "INACTIVO"));
        modelo.addAttribute("estado", estado);
        modelo.addAttribute("tipoDocumento", servicioTipoDocumento.listar());

        return "servicio/servicio";
    }

    @GetMapping("/listar-v2")
    public String listarServiciosV2(Model modelo) {
        modelo.addAttribute("titulo", "Cuentas - V2");
        modelo.addAttribute("versionDos", true);
        modelo.addAttribute("servicios", Page.empty());
        modelo.addAttribute("categorias", servicioCategoria.listar(getSucursalSession()));
        modelo.addAttribute("sucursales", getSucursalSession());
        modelo.addAttribute("estado", servicioEstado.findByEstadoIn(Arrays.asList("ACTIVO", "INACTIVO")));
        modelo.addAttribute("tipoDocumento", servicioTipoDocumento.listar());
        return "servicio/servicio";
    }

    @PostMapping("/tabla-v2")
    @ResponseBody
    public DataTableResponseV2<Map<String, Object>> listarServiciosV2(
            @RequestParam int draw,
            @RequestParam(defaultValue = "0") int start,
            @RequestParam(defaultValue = "10") int length,
            @RequestParam(name = "search[value]", required = false) String busqueda,
            @RequestParam(name = "order[0][column]", defaultValue = "0") int columna,
            @RequestParam(name = "order[0][dir]", defaultValue = "asc") String direccion) {
        int limite = Math.min(Math.max(length, 1), 100);
        Sort.Direction sentido = "desc".equalsIgnoreCase(direccion) ? Sort.Direction.DESC : Sort.Direction.ASC;
        Pageable pageable = PageRequest.of(Math.max(start, 0) / limite, limite,
                Sort.by(sentido, getOrdenServicio(columna)));
        String filtro = busqueda == null ? "" : busqueda.trim();
        Integer codigoSucursal = getSucursalSession().getCodigoSucursal();
        Page<Servicio> pagina = filtro.isBlank()
                ? servicioServicio.listarPorSucursal(pageable, codigoSucursal)
                : servicioServicio.buscarTablaPorSucursal(pageable, codigoSucursal, filtro);
        // Sin filtro, la página ya trae el total de la sucursal: no hace falta un COUNT extra.
        // Con filtro, el total de la tabla (sin filtrar) sí necesita su propio conteo.
        long total = filtro.isBlank()
                ? pagina.getTotalElements()
                : servicioServicio.contarPorSucursal(codigoSucursal);
        List<Map<String, Object>> filas = pagina.getContent().stream().map(servicio -> {
            Map<String, Object> fila = new LinkedHashMap<>();
            fila.put("cuentaCorriente", servicio.getCuentaCorriente());
            fila.put("usuario", servicio.getUsuario().getNombre() + " "
                    + (servicio.getUsuario().getApellido() == null ? "" : servicio.getUsuario().getApellido()));
            fila.put("fechaInicio", servicio.getFechaInicio());
            fila.put("ocupado", servicio.getOcupado());
            fila.put("categoria", servicio.getCategoria().getTarifa() + "-" + servicio.getCategoria().getNombreCategoria());
            fila.put("estado", servicio.getEstado().getEstado());
            return fila;
        }).toList();
        return new DataTableResponseV2<>(draw, total, pagina.getTotalElements(), filas);
    }

    private String getOrdenServicio(int columna) {
        return switch (columna) {
            case 1 -> "usuario.nombre";
            case 2 -> "fechaInicio";
            case 3 -> "ocupado";
            case 4 -> "categoria.nombreCategoria";
            case 5 -> "estado.estado";
            default -> "cuentaCorriente";
        };
    }

    @PostMapping("/buscar")
    public @ResponseBody
    Page<Servicio> listarServicios(@RequestBody Paginador paginador) {
        Pageable pageable = PageRequest.of(paginador.getNumeroPagina(), paginador.getCatidadRegistro());
        String filtro = paginador.getFiltro() == null ? "" : paginador.getFiltro().trim();
        Page<Servicio> servicios = servicioServicio.buscarPorSucursal(
                pageable, getSucursalSession().getCodigoSucursal(), filtro);
        return servicios;
    }

    @GetMapping("/agregar")
    public String agregar(Model modelo) {
        modelo.addAttribute("accion", "Agregar");
        modelo.addAttribute("titulo", "Cuenta");
        var servicio = new Servicio();
        servicio.setFechaInicio(LocalDate.now());
        modelo.addAttribute("servicio", servicio);

        var usuario = new Usuario();
        modelo.addAttribute("usuario", usuario);

        var categorias = servicioCategoria.listar();
        modelo.addAttribute("categorias", categorias);

        var sucursales = servicioSucursal.listar();
        modelo.addAttribute("sucursal", sucursales);

        var ciudades = servicioCiudad.listarCiudad();
        modelo.addAttribute("ciudad", ciudades);

        return "servicio/modificarServicio";
    }

    @GetMapping("/agregar/{codigoUsuario}")
    public String agregarSercio(Usuario usuario, Model modelo) {
        modelo.addAttribute("accion", "Agregar");

        modelo.addAttribute("titulo", "Cuenta");
        Servicio servicio = new Servicio();
        servicio.setFechaInicio(LocalDate.now());
        modelo.addAttribute("servicio", servicio);

        usuario = servicioUsuario.encontrar(usuario);
        modelo.addAttribute("usuario", usuario);

        var categorias = servicioCategoria.listar();
        modelo.addAttribute("categorias", categorias);

        var sucursales = servicioSucursal.listar();
        modelo.addAttribute("sucursal", sucursales);

        var ciudades = servicioCiudad.listarCiudad();
        modelo.addAttribute("ciudad", ciudades);

        return "servicio/modificarServicio";
    }

    @GetMapping("/estadoCuenta")
    public String getServiciosCuenta(@RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "cantidadRegistro", defaultValue = "5") int cantidadRegistro,
            @RequestParam(name = "filtro", defaultValue = "") String filtro,
            @RequestParam String cuentaCorriente,
            Model modelo) {
        modelo.addAttribute("titulo", "EstadoCuenta");
        Servicio servicio = servicioServicio.encontrar(cuentaCorriente, getSucursalSession().getCodigoSucursal());
        modelo.addAttribute("servicio", servicio);

        modelo.addAttribute("usuario", servicio.getUsuario());
        var categoria = servicio.getCategoria();
        modelo.addAttribute("categoria", categoria);
        modelo.addAttribute("estadoCuenta", getEstadoCuenta(servicio));

        var servicios = servicioServicio.listaServicioCuenta(servicio);
        var cuentas = new ArrayList<String>();
        servicios.forEach(cuenta -> {
            cuentas.add(cuenta);
        });
        modelo.addAttribute("cuentas", cuentas);

        Pageable pageable = PageRequest.of(page, cantidadRegistro);
        Page<Comprobante> comprobantes = comprobanteService.getComprobantesCuenta(pageable, servicio);
        PageRender pageRender = new PageRender("/servicio/estadoCuenta?cuentaCorriente=" + servicio.getCuentaCorriente(), comprobantes);
        modelo.addAttribute("page", pageRender);
        modelo.addAttribute("cantElemento", cantidadRegistro);

        modelo.addAttribute("comprobantes", comprobantes);

        Sucursal sucursal = servicio.getManzana().getSucursal();
        modelo.addAttribute("sucursal", sucursal);

        Ciudad ciudad = servicio.getManzana().getSucursal().getCiudad();
        modelo.addAttribute("ciudad", ciudad);

        var estado = servicio.getEstado();
        modelo.addAttribute("estado", estado);

        return "servicio/estadoCuenta";
    }

    @GetMapping("/estadoCuenta/resumen")
    public ResponseEntity<?> getResumenEstadoCuenta(@RequestParam String cuentaCorriente) {
        Servicio servicio = servicioServicio.encontrar(cuentaCorriente, getSucursalSession().getCodigoSucursal());
        if (servicio == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Cuenta no encontrada");
        }

        EstadoCuenta estadoCuenta = getEstadoCuenta(servicio);
        int cantidadPeriodos = estadoCuenta.getCantidadDeuda();
        LocalDate ultimoPago = comprobanteService
                .getUltimoComprobanteCuentaActivo(cuentaCorriente, getSucursalSession().getCodigoSucursal())
                .map(Comprobante::getFechaPago)
                .orElse(null);
        Map<String, Object> resumen = new LinkedHashMap<>();
        resumen.put("cuentaCorriente", servicio.getCuentaCorriente());
        resumen.put("usuario", servicio.getUsuario().getNombre() + " "
                + (servicio.getUsuario().getApellido() == null ? "" : servicio.getUsuario().getApellido()));
        resumen.put("ultimoPago", ultimoPago);
        resumen.put("pagoDesde", estadoCuenta.getPagoHasta() == null
                ? ""
                : estadoCuenta.getPagoHasta().format(DateTimeFormatter.ofPattern("MM-yyyy")));
        resumen.put("cantidadPeriodos", cantidadPeriodos);
        resumen.put("tarifa", estadoCuenta.getTarifa());
        resumen.put("subTotal", estadoCuenta.getSubTotal());
        resumen.put("saldoAnterior", estadoCuenta.getSaldoAnterior());
        resumen.put("recargo", estadoCuenta.getRecargo());
        resumen.put("totalDeuda", estadoCuenta.getTotalDeuda());
        return ResponseEntity.ok()
                .header("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0")
                .header("Pragma", "no-cache")
                .body(resumen);
    }

    @PostMapping("/guardar/{accion}")
    @PreAuthorize("#accion != 'editar' || hasAnyAuthority('ROOT','ADMINISTRADOR','SUPERVISOR')")
    @Transactional
    public ResponseEntity<?> guardar(@RequestBody Servicio servicio, @PathVariable String accion) {
        // TimeZone.setDefault(TimeZone.getTimeZone("America/Asuncion"));
        String mensaje = "Registro guardado correctamente ";
        // Verificar si la cuenta corriente ya se encuentra registrada
        Integer codigoSucursalServicio = servicio.getSucursal() == null ? null : servicio.getSucursal().getCodigoSucursal();
        Servicio servicioEncontrada = codigoSucursalServicio == null
                ? null
                : servicioServicio.encontrar(servicio.getCuentaCorriente(), codigoSucursalServicio);
        Map<String, Object> datosAntes = auditoriaEntidad.cuenta(servicioEncontrada);
        if (servicioEncontrada != null && !accion.equals("editar")) {
            String nombreUsuario = servicioEncontrada.getUsuario().getNombre() + " " + servicioEncontrada.getUsuario().getApellido();
            mensaje = "La cuenta ya se encuentra registrada a nombre de: " + nombreUsuario;
            return ResponseEntity.status(HttpStatus.CONFLICT).body(mensaje);
        }
        if (accion.equals("editar")) {
            mensaje = "Registro modificado correctamente";
            if (servicioEncontrada == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Registro no encontrado");
            }
            servicio.setCodigoServicio(servicioEncontrada.getCodigoServicio());
            if (servicio.getOcupado() == null) {
                servicio.setOcupado(servicioEncontrada.getOcupado());
            }
            // Compatibilidad con clientes antiguos: si el campo no fue enviado,
            // conservar el dato existente en lugar de reemplazarlo por NULL.
            if (servicio.getObservacion() == null) {
                servicio.setObservacion(servicioEncontrada.getObservacion());
            }
        }
        if (servicio.getUsuario() == null || servicio.getUsuario().getCodigoUsuario() == null) {
            return ResponseEntity.badRequest().body(
                    "Seleccione un usuario registrado antes de guardar el servicio.");
        }
        Usuario usuarioRegistrado = servicioUsuario.encontrar(
                new Usuario(servicio.getUsuario().getCodigoUsuario()));
        if (usuarioRegistrado == null) {
            return ResponseEntity.badRequest().body(
                    "El usuario seleccionado no existe. Busque y seleccione un usuario registrado.");
        }
        if (servicio.getSucursal() == null || servicio.getSucursal().getCodigoSucursal() == null) {
            return ResponseEntity.badRequest().body("Seleccione una sucursal valida para el servicio.");
        }
        if (usuarioRegistrado.getSucursal() == null
                || !usuarioRegistrado.getSucursal().getCodigoSucursal()
                        .equals(servicio.getSucursal().getCodigoSucursal())) {
            return ResponseEntity.badRequest().body(
                    "El usuario seleccionado no pertenece a la sucursal del servicio.");
        }
        servicio.setUsuario(usuarioRegistrado);
        String cuentaCorriente[] = servicio.getCuentaCorriente().split("-");
        Integer numeroManzana = Integer.parseInt(cuentaCorriente[1]);
        Integer codigoSucursal = servicio.getSucursal().getCodigoSucursal();
        Manzana manzana = servicioManzana.encontrar(new ManzanaPK(numeroManzana, codigoSucursal));
        if (manzana == null) {
            mensaje = "Manzana N° " + numeroManzana + " no se encuentra registrado ";
            return ResponseEntity.status(HttpStatus.CONFLICT).body(mensaje);
        }
        servicio.setManzana(manzana);
        try {
            servicioServicio.guardar(servicio);
            auditoriaEntidad.registrar("CUENTA",
                    "editar".equals(accion) ? "MODIFICACION" : "ALTA",
                    servicio.getCuentaCorriente(), datosAntes,
                    auditoriaEntidad.cuenta(servicio), null);
            return ResponseEntity.ok("" + mensaje);
        } catch (DataAccessException e) {
            mensaje = "Ocurrio un error";
            return ResponseEntity.status(HttpStatus.CONFLICT).body(mensaje + " " + e.getMostSpecificCause().getMessage());
        }
    }

    @GetMapping("/historial/suspensiones")
    @ResponseBody
    public List<Map<String, Object>> historialSuspensiones(@RequestParam String cuentaCorriente) {
        validarCuentaSucursal(cuentaCorriente);
        return jdbcTemplate.queryForList("""
                SELECT hs.codigo_suspension AS codigoSuspension,
                       hs.fecha_desde AS fechaDesde, hs.fecha_hasta AS fechaHasta,
                       hs.cantidad_periodos_pendientes AS cantidadPeriodosPendientes,
                       hs.motivo, us.usuario, hs.fecha_registro AS fechaRegistro
                FROM historial_suspensiones_servicio hs
                JOIN usuarios_sistema us
                  ON us.codigo_usuario_sistema = hs.codigo_usuario_sistema
                WHERE hs.cuenta_corriente = ?
                  AND hs.codigo_sucursal = ?
                ORDER BY hs.fecha_desde DESC, hs.codigo_suspension DESC
                """, cuentaCorriente, getSucursalSession().getCodigoSucursal());
    }

    @PostMapping("/historial/suspensiones")
    @ResponseBody
    @Transactional
    @PreAuthorize("hasAnyAuthority('ROOT','ADMINISTRADOR')")
    public ResponseEntity<?> registrarSuspension(@RequestBody SuspensionSolicitud solicitud) {
        Servicio servicio = validarCuentaSucursal(solicitud.cuentaCorriente());
        if (solicitud.fechaDesde() == null || solicitud.motivo() == null || solicitud.motivo().isBlank()) {
            return ResponseEntity.badRequest().body("Indique la fecha y el motivo de la suspensión");
        }
        Integer activas = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM historial_suspensiones_servicio
                WHERE cuenta_corriente = ? AND codigo_sucursal = ? AND fecha_hasta IS NULL
                """, Integer.class, solicitud.cuentaCorriente(), getSucursalSession().getCodigoSucursal());
        if (activas != null && activas > 0) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body("La cuenta ya posee una suspensión activa");
        }
        Integer periodosPendientes = jdbcTemplate.queryForObject(
                "SELECT fn_mes_deuda(?, ?)", Integer.class,
                solicitud.cuentaCorriente(), getUserSession().getSucursal().getCodigoSucursal());
        jdbcTemplate.update("""
                INSERT INTO historial_suspensiones_servicio
                    (cuenta_corriente, codigo_sucursal, fecha_desde, cantidad_periodos_pendientes,
                     motivo, codigo_usuario_sistema)
                VALUES (?, ?, ?, ?, ?, ?)
                """, solicitud.cuentaCorriente(), getSucursalSession().getCodigoSucursal(), solicitud.fechaDesde(),
                periodosPendientes == null ? 0 : periodosPendientes, solicitud.motivo().trim(),
                getUserSession().getCodigoUsuarioSistema());
        jdbcTemplate.update("UPDATE servicios SET ocupado = 'DESOCUPADO' WHERE cuenta_corriente = ? AND codigo_sucursal = ?",
                servicio.getCuentaCorriente(), getSucursalSession().getCodigoSucursal());
        return ResponseEntity.ok("Suspensión registrada correctamente");
    }

    @PostMapping("/historial/suspensiones/finalizar")
    @ResponseBody
    @Transactional
    @PreAuthorize("hasAnyAuthority('ROOT','ADMINISTRADOR')")
    public ResponseEntity<?> finalizarSuspension(@RequestBody FinalizarSuspensionSolicitud solicitud) {
        validarCuentaSucursal(solicitud.cuentaCorriente());
        if (solicitud.fechaHasta() == null) {
            return ResponseEntity.badRequest().body("Indique la fecha de finalización");
        }
        int actualizadas = jdbcTemplate.update("""
                UPDATE historial_suspensiones_servicio
                SET fecha_hasta = ?
                WHERE cuenta_corriente = ? AND codigo_sucursal = ? AND fecha_hasta IS NULL
                  AND fecha_desde <= ?
                """, solicitud.fechaHasta(), solicitud.cuentaCorriente(),
                getSucursalSession().getCodigoSucursal(), solicitud.fechaHasta());
        if (actualizadas == 0) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body("No existe una suspensión activa para finalizar");
        }
        jdbcTemplate.update("UPDATE servicios SET ocupado = 'OCUPADO' WHERE cuenta_corriente = ? AND codigo_sucursal = ?",
                solicitud.cuentaCorriente(), getSucursalSession().getCodigoSucursal());
        return ResponseEntity.ok("Suspensión finalizada; la cuenta quedó marcada como ocupada");
    }

    @GetMapping("/historial/exoneraciones")
    @ResponseBody
    public List<Map<String, Object>> historialExoneraciones(@RequestParam String cuentaCorriente) {
        validarCuentaSucursal(cuentaCorriente);
        return jdbcTemplate.queryForList("""
                SELECT he.codigo_exoneracion AS codigoExoneracion,
                       he.fecha_desde_anterior AS fechaDesdeAnterior,
                       he.fecha_desde_nueva AS fechaDesdeNueva,
                       he.cantidad_periodos AS cantidadPeriodos,
                       he.motivo, us.usuario, he.fecha_registro AS fechaRegistro
                FROM historial_exoneraciones_servicio he
                JOIN usuarios_sistema us
                  ON us.codigo_usuario_sistema = he.codigo_usuario_sistema
                WHERE he.cuenta_corriente = ?
                  AND he.codigo_sucursal = ?
                ORDER BY he.fecha_registro DESC, he.codigo_exoneracion DESC
                """, cuentaCorriente, getSucursalSession().getCodigoSucursal());
    }

    @PostMapping("/historial/exoneraciones")
    @ResponseBody
    @Transactional
    @PreAuthorize("hasAnyAuthority('ROOT','ADMINISTRADOR')")
    public ResponseEntity<?> registrarExoneracion(@RequestBody ExoneracionSolicitud solicitud) {
        Servicio servicio = validarCuentaSucursal(solicitud.cuentaCorriente());
        if (solicitud.fechaDesdeNueva() == null || solicitud.motivo() == null || solicitud.motivo().isBlank()) {
            return ResponseEntity.badRequest().body("Indique la nueva fecha desde y el motivo de la exoneración");
        }
        if (solicitud.fechaDesdeNueva().isBefore(servicio.getFechaInicio())) {
            return ResponseEntity.badRequest().body("La fecha desde no puede ser anterior al inicio del servicio");
        }
        LocalDate anterior = jdbcTemplate.queryForObject(
                "SELECT STR_TO_DATE(CONCAT(fn_pagar_desde(?), '-01'), '%m-%Y-%d')",
                LocalDate.class, solicitud.cuentaCorriente());
        if (anterior == null) anterior = servicio.getFechaInicio();
        long cantidadPeriodos = ChronoUnit.MONTHS.between(
                YearMonth.from(anterior), YearMonth.from(solicitud.fechaDesdeNueva()));
        if (cantidadPeriodos <= 0) {
            return ResponseEntity.badRequest().body(
                    "La nueva fecha desde debe avanzar al menos un período mensual");
        }
        jdbcTemplate.update("""
                INSERT INTO historial_exoneraciones_servicio
                    (cuenta_corriente, codigo_sucursal, fecha_desde_anterior, fecha_desde_nueva,
                     cantidad_periodos, motivo, codigo_usuario_sistema)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, solicitud.cuentaCorriente(), getSucursalSession().getCodigoSucursal(),
                anterior, solicitud.fechaDesdeNueva(),
                cantidadPeriodos, solicitud.motivo().trim(), getUserSession().getCodigoUsuarioSistema());
        return ResponseEntity.ok("Exoneración registrada correctamente");
    }

    @GetMapping("/historial/pagos")
    @ResponseBody
    public DataTableResponseV2<Map<String, Object>> historialPagos(
            @RequestParam int draw,
            @RequestParam(defaultValue = "0") int start,
            @RequestParam(defaultValue = "10") int length,
            @RequestParam String cuentaCorriente,
            @RequestParam(name = "search[value]", required = false) String busqueda,
            @RequestParam(name = "order[0][column]", defaultValue = "1") int columna,
            @RequestParam(name = "order[0][dir]", defaultValue = "desc") String direccion) {
        validarCuentaSucursal(cuentaCorriente);
        int limite = Math.min(Math.max(length, 1), 100);
        int inicio = Math.max(start, 0);
        String filtro = busqueda == null ? "" : busqueda.trim();
        String like = "%" + filtro + "%";
        String[] ordenes = {"c.numero_comprobante", "c.fecha_pago", "c.periodo_pago",
            "c.cantidad_pago", "c.total_importe", "e.estado"};
        String orden = ordenes[Math.max(0, Math.min(columna, ordenes.length - 1))];
        String sentido = "asc".equalsIgnoreCase(direccion) ? "ASC" : "DESC";
        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM comprobantes WHERE cuenta_corriente = ? AND codigo_sucursal = ?",
                Long.class, cuentaCorriente, getSucursalSession().getCodigoSucursal());
        Long filtrado = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM comprobantes c
                JOIN estados e ON e.codigo_estado = c.codigo_estado
                WHERE c.cuenta_corriente = ?
                  AND c.codigo_sucursal = ?
                  AND (? = '' OR CAST(c.numero_comprobante AS CHAR) LIKE ?
                       OR COALESCE(c.periodo_pago, '') LIKE ? OR e.estado LIKE ?)
                """, Long.class, cuentaCorriente, getSucursalSession().getCodigoSucursal(),
                filtro, like, like, like);
        String sqlPagos = """
                SELECT c.numero_comprobante AS numeroComprobante,
                       c.fecha_pago AS fechaPago, c.periodo_pago AS periodoPago,
                       c.cantidad_pago AS cantidadPago, c.total_importe AS totalImporte,
                       e.estado
                FROM comprobantes c
                JOIN estados e ON e.codigo_estado = c.codigo_estado
                WHERE c.cuenta_corriente = ?
                  AND c.codigo_sucursal = ?
                  AND (? = '' OR CAST(c.numero_comprobante AS CHAR) LIKE ?
                       OR COALESCE(c.periodo_pago, '') LIKE ? OR e.estado LIKE ?)
                ORDER BY %s %s
                LIMIT ? OFFSET ?
                """.formatted(orden, sentido);
        List<Map<String, Object>> filas = jdbcTemplate.queryForList(sqlPagos,
                cuentaCorriente, getSucursalSession().getCodigoSucursal(),
                filtro, like, like, like, limite, inicio);
        return new DataTableResponseV2<>(draw, total == null ? 0 : total,
                filtrado == null ? 0 : filtrado, filas);
    }

    @GetMapping("/ubicacion")
    @ResponseBody
    @PreAuthorize("isAuthenticated()")
    public UbicacionServicioService.DetalleUbicacion consultarUbicacion(
            @RequestParam String cuentaCorriente) {
        validarCuentaSucursal(cuentaCorriente);
        return ubicacionServicioService.consultar(cuentaCorriente, getSucursalSession().getCodigoSucursal());
    }

    @PostMapping("/ubicacion")
    @ResponseBody
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<?> guardarUbicacion(@RequestBody UbicacionSolicitud solicitud) {
        if (solicitud == null || solicitud.cuentaCorriente() == null
                || solicitud.cuentaCorriente().isBlank()) {
            return ResponseEntity.badRequest().body("Indique la cuenta corriente");
        }
        validarCuentaSucursal(solicitud.cuentaCorriente());
        try {
            return ResponseEntity.ok(ubicacionServicioService.guardar(
                    solicitud.cuentaCorriente().trim(),
                    solicitud.latitud(), solicitud.longitud(),
                    solicitud.precisionMetros(), solicitud.metodo(),
                    getUserSession().getCodigoUsuarioSistema(),
                    getSucursalSession().getCodigoSucursal()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @PostMapping("/ubicacion/extraer")
    @ResponseBody
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<?> extraerUbicacionGoogleMaps(
            @RequestBody UbicacionPegadaSolicitud solicitud) {
        try {
            return ResponseEntity.ok(googleMapsUbicacionService.extraer(
                    solicitud == null ? null : solicitud.valor()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    private Servicio validarCuentaSucursal(String cuentaCorriente) {
        Servicio servicio = servicioServicio.encontrar(cuentaCorriente, getSucursalSession().getCodigoSucursal());
        if (servicio == null) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Cuenta no encontrada");
        }
        return servicio;
    }

    public record SuspensionSolicitud(String cuentaCorriente, LocalDate fechaDesde, String motivo) {}
    public record FinalizarSuspensionSolicitud(String cuentaCorriente, LocalDate fechaHasta) {}
    public record ExoneracionSolicitud(String cuentaCorriente, LocalDate fechaDesdeNueva, String motivo) {}
    public record UbicacionSolicitud(String cuentaCorriente, BigDecimal latitud,
            BigDecimal longitud, BigDecimal precisionMetros, String metodo) {}
    public record UbicacionPegadaSolicitud(String valor) {}
    public record UsuarioRapidoSolicitud(Integer tipoDocumento, String numeroDocumento,
            String nombre, String apellido, String celular, String correo, String barrio,
            String direccion, String observacion, Integer sucursal, Integer estado) {}

    @PostMapping("/usuario-rapido")
    @ResponseBody
    @PreAuthorize("hasAnyAuthority('ROOT','ADMINISTRADOR','SUPERVISOR','SECRETARIO')")
    @Transactional
    public ResponseEntity<?> guardarUsuarioRapido(@RequestBody UsuarioRapidoSolicitud solicitud) {
        UsuarioSistema usuarioSesion = getUserSession();
        if (solicitud == null || solicitud.tipoDocumento() == null
                || solicitud.nombre() == null || solicitud.nombre().isBlank()
                || solicitud.sucursal() == null || solicitud.estado() == null) {
            return ResponseEntity.badRequest().body("Complete tipo de documento, nombre, sucursal y estado.");
        }
        Integer sucursalSolicitada = esRoot(usuarioSesion)
                ? solicitud.sucursal()
                : getSucursalSession().getCodigoSucursal();
        TipoDocumento tipoDocumento = servicioTipoDocumento.encontrar(tipoDocumento(solicitud.tipoDocumento()));
        Estado estado = servicioEstado.encontrar(new Estado(solicitud.estado()));
        Sucursal sucursal = servicioSucursal.encontrar(new Sucursal(sucursalSolicitada));
        if (tipoDocumento == null || estado == null || sucursal == null) {
            return ResponseEntity.badRequest().body("Tipo de documento, estado o sucursal no válido.");
        }
        Usuario usuario = new Usuario();
        Integer ultimoCodigoUsuario = servicioUsuario.getCodigoUsuario();
        usuario.setCodigoUsuario((ultimoCodigoUsuario == null ? 0 : ultimoCodigoUsuario) + 1);
        usuario.setTipoDocumento(tipoDocumento);
        usuario.setNumeroDocumento(texto(solicitud.numeroDocumento(), 40));
        usuario.setNombre(texto(solicitud.nombre(), 120));
        usuario.setApellido(texto(solicitud.apellido(), 120));
        usuario.setCelular(texto(solicitud.celular(), 60));
        String correo = texto(solicitud.correo(), 150);
        usuario.setCorreo(correo.isBlank() ? null : correo.toLowerCase());
        usuario.setBarrio(texto(solicitud.barrio(), 120));
        usuario.setDireccion(texto(solicitud.direccion(), 250));
        usuario.setObservacion(texto(solicitud.observacion(), 250));
        usuario.setSucursal(sucursal);
        usuario.setEstado(estado);
        Map<String, Object> datosAntes = auditoriaEntidad.usuario(null);
        servicioUsuario.guardar(usuario);
        auditoriaEntidad.registrar("USUARIO", "ALTA", String.valueOf(usuario.getCodigoUsuario()),
                datosAntes, auditoriaEntidad.usuario(usuario), null);
        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("codigoUsuario", usuario.getCodigoUsuario());
        respuesta.put("numeroDocumento", usuario.getNumeroDocumento());
        respuesta.put("nombre", usuario.getNombre());
        respuesta.put("apellido", usuario.getApellido());
        respuesta.put("nombreCompleto", (usuario.getNombre() + " " + (usuario.getApellido() == null
                ? "" : usuario.getApellido())).trim());
        respuesta.put("direccion", usuario.getDireccion());
        return ResponseEntity.ok(respuesta);
    }

    @PostMapping("/editar")
    @PreAuthorize("hasAnyAuthority('ROOT','ADMINISTRADOR','SUPERVISOR')")
    public ResponseEntity<?> editar(@RequestBody Servicio servicio) {
        var servicioEncontrado = servicioServicio.encontrar(servicio.getCuentaCorriente(),
                getSucursalSession().getCodigoSucursal());
        if (servicioEncontrado == null) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body("Registro no encontrado");
        }
        return ResponseEntity.ok(servicioEncontrado);
    }

    @DeleteMapping("/eliminar")
    @PreAuthorize("hasAnyAuthority('ROOT','ADMINISTRADOR','SUPERVISOR')")
    public ResponseEntity<?> eliminar(@RequestParam("id") String cuentaCorriente) {
        try {
            var respuesta = servicioServicio.encontrar(cuentaCorriente, getSucursalSession().getCodigoSucursal());
            if (respuesta == null) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Cuenta no encontrada.");
            }
            if (!respuesta.getSucursal().getCodigoSucursal()
                    .equals(getSucursalSession().getCodigoSucursal())) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body("No puede eliminar una cuenta de otra sucursal.");
            }
            Map<String, Object> datosAntes = auditoriaEntidad.cuenta(respuesta);
            eliminacionEntidadService.eliminarCuenta(respuesta, datosAntes);
            return ResponseEntity.ok("Cuenta eliminada correctamente.");
        } catch (DataIntegrityViolationException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("No se puede eliminar la cuenta " + cuentaCorriente
                            + " porque tiene comprobantes u otros registros relacionados.");
        }
    }

    @PostMapping("/extractoCuenta")
    public ResponseEntity<?> getExtractoCuenta(
            @RequestParam String cuentaCorriente
    ) throws SQLException {
        validarCuentaSucursal(cuentaCorriente);
        Map<String, Object> parametros = new HashMap<>();
        parametros.put("cuentaCorriente", cuentaCorriente);
        parametros.put("codigoSucursal", getUserSession().getSucursal().getCodigoSucursal());

        Reporte reporte = Reporte.builder()
                .conexion(dataSource.getConnection())
                .ruta("reportes/extractoCuenta.jasper")
                .nombre(ama.utilerias.NombreArchivoReporte.de("extracto", cuentaCorriente))
                .parametros(parametros)
                .build();
        return new ReportGenerator().getReporte(reporte);

    }

    private EstadoCuenta getEstadoCuenta(Servicio servicio) {
        List<Object[]> datos = comprobanteService.getEstadoCuentaMovil(
                servicio.getCuentaCorriente(), getSucursalSession().getCodigoSucursal());
        LocalDate pagoHasta = servicio.getFechaInicio();
        Double saldo = 0.0;
        Integer cantidadDeuda = null;
        if (!datos.isEmpty()) {
            for (Object[] resul : datos) {
                if (resul[0] != null) {
                    pagoHasta = YearMonth.parse(String.valueOf(resul[0]),
                            DateTimeFormatter.ofPattern("MM-yyyy")).atDay(1);
                }
                if (resul[1] instanceof Number) saldo = ((Number) resul[1]).doubleValue();
                if (resul[2] instanceof Number) cantidadDeuda = ((Number) resul[2]).intValue();
            }
        }
        EstadoCuenta estadoCuenta = new EstadoCuenta(
                servicio.getCategoria().getTarifa(),
                getParametro(),
                pagoHasta);
        estadoCuenta.setSaldoAnterior(saldo);
        if (cantidadDeuda != null) estadoCuenta.setCantidadDeuda(cantidadDeuda);
        return estadoCuenta;
    }

    private Parametro getParametro() {
        return parametroService.encontrar(getUserSession().getSucursal());
    }

    private UsuarioSistema getUserSession() {
        return (UsuarioSistema) httpSession.getAttribute("usuarioSistema");
    }

    private Sucursal getSucursalSession() {
        return getUserSession().getSucursal();
    }

    private TipoDocumento tipoDocumento(Integer codigo) {
        TipoDocumento tipoDocumento = new TipoDocumento();
        tipoDocumento.setCodigoTipoDocumento(codigo);
        return tipoDocumento;
    }

    private String texto(String valor, int maximo) {
        String limpio = valor == null ? "" : valor.trim().replaceAll("\\s+", " ");
        return limpio.length() <= maximo ? limpio : limpio.substring(0, maximo);
    }

    private boolean esRoot(UsuarioSistema usuario) {
        return usuario != null && usuario.getDetalleUsuarioSistema() != null
                && usuario.getDetalleUsuarioSistema().stream()
                        .anyMatch(detalle -> detalle.getRol() != null
                        && "ROOT".equals(detalle.getRol().getNombre()));
    }
}

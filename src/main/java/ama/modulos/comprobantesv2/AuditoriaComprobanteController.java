package ama.modulos.comprobantesv2;

import ama.dominio.UsuarioSistema;
import jakarta.servlet.http.HttpSession;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

@Controller
@RequestMapping("/comprobantes-v2/auditoria")
@PreAuthorize("hasAnyAuthority('ROOT','ADMINISTRADOR')")
public class AuditoriaComprobanteController {

    private static final List<String> ACCIONES = List.of(
            "EMISION", "IMPRESION", "REIMPRESION", "ANULACION", "INTENTO_MODIFICACION");

    private final JdbcTemplate jdbc;
    private final HttpSession session;

    public AuditoriaComprobanteController(JdbcTemplate jdbc, HttpSession session) {
        this.jdbc = jdbc;
        this.session = session;
    }

    @GetMapping
    public String pagina(@RequestParam(required = false) Integer numero,
            @RequestParam(required = false) String accion, Model model) {
        UsuarioSistema usuarioSesion = (UsuarioSistema) session.getAttribute("usuarioSistema");
        if (usuarioSesion == null || usuarioSesion.getSucursal() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        String accionNormalizada = accion == null ? "" : accion.trim().toUpperCase();
        if (!accionNormalizada.isEmpty() && !ACCIONES.contains(accionNormalizada)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Acción de auditoría inválida");
        }
        Integer sucursal = usuarioSesion.getSucursal().getCodigoSucursal();
        model.addAttribute("titulo", "Auditoría de comprobantes");
        model.addAttribute("acciones", ACCIONES);
        model.addAttribute("numero", numero);
        model.addAttribute("accionSeleccionada", accionNormalizada);
        model.addAttribute("eventos", consultar(sucursal, numero, accionNormalizada));
        return "comprobantesv2/auditoria";
    }

    private List<AuditoriaComprobanteFila> consultar(Integer sucursal, Integer numero, String accion) {
        return jdbc.query("""
            SELECT a.codigo_auditoria, a.fecha_evento, a.accion,
                   CONCAT(LPAD(a.codigo_sucursal, 3, '0'), '-',
                          LPAD(a.codigo_punto_expedicion, 3, '0'), '-',
                          LPAD(a.numero_comprobante, 7, '0')) documento,
                   COALESCE(JSON_UNQUOTE(JSON_EXTRACT(a.datos_comprobante,
                            '$.numeroTimbradoFiscal')), '') timbrado,
                   COALESCE(JSON_UNQUOTE(JSON_EXTRACT(a.datos_comprobante,
                            '$.serieFiscal')), CAST(a.codigo_serie AS CHAR)) serie,
                   COALESCE(us.usuario, CONCAT('Usuario ', a.codigo_usuario_sistema), 'Sistema') usuario,
                   COALESCE(a.motivo, '') motivo
              FROM auditoria_comprobantes a
              LEFT JOIN usuarios_sistema us
                     ON us.codigo_usuario_sistema = a.codigo_usuario_sistema
             WHERE a.codigo_sucursal = ?
               AND (? IS NULL OR a.numero_comprobante = ?)
               AND (? = '' OR a.accion = ?)
             ORDER BY a.fecha_evento DESC, a.codigo_auditoria DESC
             LIMIT 200
            """, (rs, fila) -> new AuditoriaComprobanteFila(
                rs.getLong("codigo_auditoria"),
                timestamp(rs.getTimestamp("fecha_evento")),
                rs.getString("accion"),
                rs.getString("documento"),
                rs.getString("timbrado"),
                rs.getString("serie"),
                rs.getString("usuario"),
                rs.getString("motivo")),
                sucursal, numero, numero, accion, accion);
    }

    private LocalDateTime timestamp(Timestamp valor) {
        return valor == null ? null : valor.toLocalDateTime();
    }
}

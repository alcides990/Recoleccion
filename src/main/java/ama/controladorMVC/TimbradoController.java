package ama.controladorMVC;

import ama.dominio.Empresa;
import ama.dominio.Timbrado;
import ama.dominio.UsuarioSistema;
import ama.servicio.EstadoService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import ama.servicio.TimbradoService;
import jakarta.servlet.http.HttpSession;
import java.util.Arrays;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

@Slf4j
@Controller
@RequestMapping("/timbrado")
public class TimbradoController {

    @Autowired
    private TimbradoService timbradoService;
    @Autowired
    private EstadoService estadoService;
    @Autowired
    private HttpSession httpSession;

    @GetMapping("/listar")
    public String listaCategoria(Model modelo) {
        UsuarioSistema usuario = getUserSession();
        if (usuario == null || usuario.getSucursal() == null || usuario.getSucursal().getEmpresa() == null) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        boolean root = esRoot(usuario);
        modelo.addAttribute("titulo", "Timbrados");
        modelo.addAttribute("timbrado", new Timbrado());
        modelo.addAttribute("estado", estadoService.findByEstadoIn(Arrays.asList("Activo", "Inactivo")));
        modelo.addAttribute("timbrados", timbradoService.listarVisiblesPorEmpresaYSucursal(
                usuario.getSucursal().getEmpresa().getCodigoEmpresa(),
                root ? null : usuario.getSucursal().getCodigoSucursal()));
        modelo.addAttribute("esRoot", root);
        return "timbrado/timbrados";
    }

    @GetMapping("/agregar")
    public String agregar(Model modelo) {
        validarSesionEmpresa();
        modelo.addAttribute("titulo", "Agregar Timbrado");
        modelo.addAttribute("timbrado", new Timbrado());
        modelo.addAttribute("estados", estadoService.findByEstadoIn(Arrays.asList("Activo")));
        return "timbrado/timbradoModificar";
    }

    @PostMapping("/guardar")
    @ResponseBody
    public ResponseEntity<String> guardar(@RequestBody Timbrado timbrado
    ) {
        UsuarioSistema usuario = getUserSession();
        if (!sesionEmpresaValida(usuario)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Sesión vencida o sucursal no configurada.");
        }
        if (timbrado == null || timbrado.getEstado() == null || timbrado.getEstado().getCodigoEstado() == null) {
            return ResponseEntity.badRequest().body("Seleccione un estado válido para el timbrado.");
        }
        if (timbrado.getFechaInicio() == null || timbrado.getFechaFin() == null
                || timbrado.getFechaFin().before(timbrado.getFechaInicio())) {
            return ResponseEntity.badRequest().body("La fecha fin de vigencia debe ser igual o posterior a la fecha de inicio.");
        }
        Empresa empresa = usuario.getSucursal().getEmpresa();
        if (timbrado.getCodigoTimbrado() == null) {
            timbrado.setCodigoTimbrado(timbradoService.getCodigoTimbrado() + 1);
        } else {
            Timbrado existente = timbradoService.encontrar(new Timbrado(timbrado.getCodigoTimbrado()));
            if (existente == null || !perteneceAEmpresa(existente, empresa)) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Timbrado no encontrado en su empresa.");
            }
            existente.setNumeroTimbrado(timbrado.getNumeroTimbrado());
            existente.setFechaInicio(timbrado.getFechaInicio());
            existente.setFechaFin(timbrado.getFechaFin());
            timbrado = existente;
        }
        timbrado.setEmpresa(empresa);
        try {
            timbradoService.guardar(timbrado);
            return ResponseEntity.ok("Registro guardado correctamente ");
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body("Error al guardar registro" + e.getMessage());
        }
    }

    @GetMapping("/editar")
    @ResponseBody
    public ResponseEntity<?> editar(@RequestParam Integer codigoTimbrado) {
        UsuarioSistema usuario = getUserSession();
        if (!sesionEmpresaValida(usuario)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Sesión vencida o sucursal no configurada.");
        }
        var timbradoEncontrada = timbradoService.encontrar(new Timbrado(codigoTimbrado));
        if (timbradoEncontrada == null || !perteneceAEmpresa(timbradoEncontrada, usuario.getSucursal().getEmpresa())) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Timbrado no encontrado");
        }
        return ResponseEntity.ok(timbradoEncontrada);
    }

    @PostMapping("/eliminar/{codigoTimbrado}")
    public ResponseEntity<?> eliminar(@org.springframework.web.bind.annotation.PathVariable Integer codigoTimbrado) {
        UsuarioSistema usuario = getUserSession();
        if (!sesionEmpresaValida(usuario)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Sesión vencida o sucursal no configurada.");
        }
        Timbrado timbrado = codigoTimbrado == null
                ? null : timbradoService.encontrar(new Timbrado(codigoTimbrado));
        if (timbrado == null || !perteneceAEmpresa(timbrado, usuario.getSucursal().getEmpresa())) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Timbrado no encontrado en su empresa.");
        }
        try {
            timbradoService.eliminar(timbrado);
            return ResponseEntity.ok().body("Timbrado eliminado correctamente.");
        } catch (DataIntegrityViolationException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body("No se puede eliminar el timbrado porque ya está asociado a comprobantes o detalles.");
        } catch (Exception e) {
            log.error("Error al eliminar timbrado {}", codigoTimbrado, e);
            return ResponseEntity.status(HttpStatus.CONFLICT).body("Error al eliminar el timbrado.");
        }
    }

    private boolean perteneceAEmpresa(Timbrado timbrado, Empresa empresa) {
        return timbrado != null && timbrado.getEmpresa() != null && empresa != null
                && empresa.getCodigoEmpresa() != null
                && empresa.getCodigoEmpresa().equals(timbrado.getEmpresa().getCodigoEmpresa());
    }

    private boolean sesionEmpresaValida(UsuarioSistema usuario) {
        return usuario != null && usuario.getSucursal() != null
                && usuario.getSucursal().getEmpresa() != null
                && usuario.getSucursal().getEmpresa().getCodigoEmpresa() != null;
    }

    private void validarSesionEmpresa() {
        if (!sesionEmpresaValida(getUserSession())) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
    }

    private boolean esRoot(UsuarioSistema usuario) {
        return usuario != null && usuario.getDetalleUsuarioSistema() != null
                && usuario.getDetalleUsuarioSistema().stream()
                        .anyMatch(detalle -> detalle.getRol() != null
                        && "ROOT".equalsIgnoreCase(detalle.getRol().getNombre()));
    }

    private UsuarioSistema getUserSession() {
        return (UsuarioSistema) httpSession.getAttribute("usuarioSistema");
    }
}

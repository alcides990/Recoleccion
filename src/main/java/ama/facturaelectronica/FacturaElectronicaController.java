package ama.facturaelectronica;

import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.view.RedirectView;

@RestController
@RequestMapping("/factura-electronica")
public class FacturaElectronicaController {
    private final IntegracionSifenApiService integracion;
    private final SifenProperties propiedades;
    public FacturaElectronicaController(IntegracionSifenApiService integracion, SifenProperties propiedades) {
        this.integracion=integracion; this.propiedades=propiedades;
    }

    @GetMapping("/api/conexion")
    @PreAuthorize("hasAuthority('ROOT')")
    public Map<String,Object> probarApi(){return integracion.probarConexion();}

    @GetMapping("/api/panel")
    @PreAuthorize("hasAuthority('ROOT')")
    public RedirectView abrirPanel() {
        return new RedirectView(propiedades.getApiUrl().replaceAll("/$", "") + "/documentos");
    }

    @PostMapping("/api/integrar")
    @PreAuthorize("hasAuthority('ROOT')")
    public SifenApiClient.Resultado integrar(@RequestParam Integer sucursal,@RequestParam Integer punto,
            @RequestParam Integer tipo,@RequestParam Integer serie,@RequestParam Integer numero){
        return integracion.integrar(clave(sucursal,punto,tipo,serie,numero));
    }

    private ClaveComprobanteElectronico clave(Integer sucursal,Integer punto,Integer tipo,Integer serie,Integer numero) {
        return new ClaveComprobanteElectronico(sucursal,punto,tipo,serie,numero);
    }
}

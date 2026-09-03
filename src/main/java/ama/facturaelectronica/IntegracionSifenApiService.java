package ama.facturaelectronica;
import ama.dao.ComprobanteDao;
import ama.dominio.Comprobante;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
@Service
public class IntegracionSifenApiService{
 private final ComprobanteDao comprobantes;private final SifenApiClient api;
 public IntegracionSifenApiService(ComprobanteDao comprobantes,SifenApiClient api){this.comprobantes=comprobantes;this.api=api;}
 @Transactional(readOnly=true) public SifenApiClient.Resultado integrar(ClaveComprobanteElectronico c){Comprobante d=comprobantes.getComprobante(new ama.dominio.ComprobantePK(c.numero(),new ama.dominio.PuntoExpedicionPK(c.sucursal(),c.puntoExpedicion()),c.tipoComprobante(),c.serie()));if(d==null)throw new IllegalArgumentException("Comprobante inexistente en Recoleccion");return api.integrar(d);}
 public java.util.Map<String,Object> probarConexion(){return api.probarConexion();}
}

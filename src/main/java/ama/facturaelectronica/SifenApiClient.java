package ama.facturaelectronica;

import ama.dominio.Comprobante;
import ama.dominio.Usuario;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

@Component
public class SifenApiClient {
    private final SifenProperties propiedades;
    private final RestTemplate http = new RestTemplate();
    public SifenApiClient(SifenProperties propiedades){this.propiedades=propiedades;}

    public Map<String,Object> probarConexion(){
        return http.getForObject(base()+"/actuator/health",Map.class);
    }

    public Resultado integrar(Comprobante comprobante){
        if(!propiedades.apiConfigurada())throw new IllegalStateException("Configure RECOLECCION_SIFEN_API_ENABLED y RECOLECCION_SIFEN_API_KEY");
        String referencia=referencia(comprobante);Map<String,Object> creado;
        try{creado=solicitar(HttpMethod.GET,"/api/v1/documentos/referencia/"+referencia,null);}
        catch(HttpClientErrorException e){
            if(!referenciaInexistente(e))throw e;
            creado=solicitar(HttpMethod.POST,"/api/v1/documentos",cuerpo(comprobante,referencia));
        }
        Long id=((Number)creado.get("id")).longValue();
        Map<String,Object> procesado=solicitar(HttpMethod.POST,"/api/v1/documentos/"+id+"/procesar",null);
        return new Resultado(id,referencia,texto(procesado.get("estado")),texto(procesado.get("cdc")),texto(procesado.get("codigo")),texto(procesado.get("mensaje")));
    }

    private Map<String,Object> cuerpo(Comprobante c,String referencia){
        Usuario u=c.getUsuario();BigDecimal total=BigDecimal.valueOf(c.getTotalImporte());
        Map<String,Object> cliente=mapa("naturalezaReceptor",2,"tipoDocumento","1","numeroDocumento",u.getNumeroDocumento(),"nombre",u.getNombre(),"apellido",u.getApellido(),"razonSocial",c.getRazonSocial(),"telefono",u.getCelular()!=null?u.getCelular():u.getTelefono(),"direccion",u.getDireccion(),"paisId",1,"codigoCliente",String.valueOf(u.getCodigoUsuario()));
        String descripcion="Servicio de recoleccion"+(c.getPeriodoPago()==null?"":" - "+c.getPeriodoPago());
        Map<String,Object> item=mapa("codigoInterno","RECOLECCION","descripcion",descripcion,"unidadMedida",77,"cantidad",BigDecimal.ONE,"precioUnitario",total,"descuento",BigDecimal.ZERO,"anticipo",BigDecimal.ZERO,"afectacionIva",1,"proporcionIva",100,"tasaIva",10);
        Map<String,Object> pago=mapa("medioPago",1,"descripcion","Cobro en Recoleccion","importe",total,"moneda","PYG");
        return mapa("referenciaExterna",referencia,"cliente",cliente,"puntoExpedicionId",propiedades.getPuntoExpedicionId(),"timbradoId",propiedades.getTimbradoId(),"tipoDocumento",1,"moneda","PYG","tipoTransaccion",1,"indicadorPresencia",1,"condicionOperacion",1,"items",List.of(item),"pagos",List.of(pago));
    }

    private Map<String,Object> solicitar(HttpMethod metodo,String ruta,Object cuerpo){
        HttpHeaders h=new HttpHeaders();h.set("X-API-Key",propiedades.getApiKey());h.setAccept(List.of(MediaType.APPLICATION_JSON));h.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<Map> r=http.exchange(base()+ruta,metodo,new HttpEntity<>(cuerpo,h),Map.class);return r.getBody();
    }
    private String base(){return propiedades.getApiUrl().replaceAll("/$","");}
    private boolean referenciaInexistente(HttpClientErrorException e){
        return (e.getStatusCode()==HttpStatus.NOT_FOUND || e.getStatusCode()==HttpStatus.BAD_REQUEST)
                && e.getResponseBodyAsString().contains("Documento inexistente");
    }
    private String referencia(Comprobante c){var k=ClaveComprobanteElectronico.desde(c);return "RECOLECCION-%03d-%03d-%02d-%s-%07d".formatted(k.sucursal(),k.puntoExpedicion(),k.tipoComprobante(),k.serie(),k.numero());}
    private Map<String,Object> mapa(Object... v){java.util.LinkedHashMap<String,Object> m=new java.util.LinkedHashMap<>();for(int i=0;i<v.length;i+=2)if(v[i+1]!=null)m.put(String.valueOf(v[i]),v[i+1]);return m;}
    private String texto(Object v){return v==null?null:String.valueOf(v);}
    public record Resultado(Long documentoId,String referenciaExterna,String estado,String cdc,String codigo,String mensaje){}
}

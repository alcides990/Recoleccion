package ama.facturaelectronica;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "recoleccion.sifen")
public class SifenProperties {
    private boolean apiEnabled;
    private String apiUrl = "http://127.0.0.1:8081";
    private String apiKey;
    private Long puntoExpedicionId = 1L;
    private Long timbradoId = 1L;

    public boolean apiConfigurada() {
        return apiEnabled && texto(apiUrl) && texto(apiKey)
            && puntoExpedicionId != null && timbradoId != null;
    }

    private boolean texto(String valor) { return valor != null && !valor.isBlank(); }
    public boolean isApiEnabled(){return apiEnabled;}
    public void setApiEnabled(boolean apiEnabled){this.apiEnabled=apiEnabled;}
    public String getApiUrl(){return apiUrl;}
    public void setApiUrl(String apiUrl){this.apiUrl=apiUrl;}
    public String getApiKey(){return apiKey;}
    public void setApiKey(String apiKey){this.apiKey=apiKey;}
    public Long getPuntoExpedicionId(){return puntoExpedicionId;}
    public void setPuntoExpedicionId(Long id){this.puntoExpedicionId=id;}
    public Long getTimbradoId(){return timbradoId;}
    public void setTimbradoId(Long id){this.timbradoId=id;}
}

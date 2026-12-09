package ama.modulos.ingresosv2;

import ama.dominio.Sucursal;
import ama.dominio.UsuarioSistema;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Caracterización de la página del comparativo de cobranza. Fija que el selector "Mostrar"
 * acepta varias opciones y que la página ofrece ver en PDF, antes de cambiar el frontend.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ComparativoIngresosPaginaTest {

    @Autowired
    private MockMvc mockMvc;

    private MockHttpSession sesionRoot() {
        List<SimpleGrantedAuthority> autoridades = List.of(new SimpleGrantedAuthority("ROOT"));
        User principal = new User("usuario-prueba", "N/A", autoridades);
        UsernamePasswordAuthenticationToken autenticacion =
                new UsernamePasswordAuthenticationToken(principal, "N/A", autoridades);
        UsuarioSistema usuario = new UsuarioSistema(1);
        usuario.setSucursal(new Sucursal(1));
        MockHttpSession sesion = new MockHttpSession();
        sesion.setAttribute("usuarioSistema", usuario);
        sesion.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                new SecurityContextImpl(autenticacion));
        return sesion;
    }

    @Test
    void paginaTieneDesplegableDeEntidadesConCasillas() throws Exception {
        // El selector múltiple nativo no funciona bien en móvil: se usa un desplegable con casillas.
        mockMvc.perform(get("/reporte/ingresos-v2/comparativo").session(sesionRoot()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"comparativoEntidadBoton\"")))
                .andExpect(content().string(containsString("id=\"comparativoEntidadLista\"")));
    }

    @Test
    void scriptSeCargaConVersionParaNoUsarCacheViejo() throws Exception {
        // Un módulo JS cacheado por el navegador puede seguir mostrando el PDF viejo.
        // La URL del script lleva versión para que el navegador cargue siempre la versión actual.
        mockMvc.perform(get("/reporte/ingresos-v2/comparativo").session(sesionRoot()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("comparativo-ingresos.js?v=")));
    }

    @Test
    void pdfDelComparativoSeGeneraComoPdfConSeleccion() throws Exception {
        // Abre en ventana nueva como los demás reportes: el servidor devuelve un PDF real.
        var resultado = mockMvc.perform(get("/reporte/ingresos-v2/comparativo/pdf")
                        .param("tipo", "anio").param("anioA", "2026").param("anioB", "2025")
                        .param("agrupacion", "ZONA").param("metrica", "importe")
                        .param("entidades", "Zona Norte")
                        .session(sesionRoot()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString("application/pdf")))
                .andReturn();
        byte[] contenido = resultado.getResponse().getContentAsByteArray();
        assertThat(new String(contenido, 0, 4, java.nio.charset.StandardCharsets.US_ASCII)).isEqualTo("%PDF");
    }

    @Test
    void paginaOfreceVerEnPdf() throws Exception {
        mockMvc.perform(get("/reporte/ingresos-v2/comparativo").session(sesionRoot()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"comparativoVerPdf\"")));
    }
}

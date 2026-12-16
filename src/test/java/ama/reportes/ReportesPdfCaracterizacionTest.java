package ama.reportes;

import ama.dominio.Sucursal;
import ama.dominio.UsuarioSistema;
import java.nio.charset.StandardCharsets;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.hamcrest.Matchers.containsString;

/**
 * Caracterización del comportamiento visible de los PDF que se abren en ventana emergente:
 * comisiones por cobrador y extracto de cuenta. Afirma lo que recibe el usuario (un PDF real),
 * no el texto del código, para que la refactorización de la ventana no cambie el resultado.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ReportesPdfCaracterizacionTest {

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

    private byte[] pdf(org.springframework.test.web.servlet.ResultActions accion) throws Exception {
        var resultado = accion
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString("application/pdf")))
                .andReturn();
        byte[] contenido = resultado.getResponse().getContentAsByteArray();
        assertThat(new String(contenido, 0, 4, StandardCharsets.US_ASCII)).isEqualTo("%PDF");
        return contenido;
    }

    @Test
    void comisionesSinSeleccionDevuelvePdfDeTodasLasComisiones() throws Exception {
        // Vacío = todas las comisiones y todos los cobradores (contrato de la multi-selección).
        pdf(mockMvc.perform(post("/reporte/ingresos")
                .with(csrf())
                .param("grupo", "comision")
                .param("ingresos-desde", "2026-12-01")
                .param("ingresos-hasta", "2026-12-10")
                .param("codigoComision", "")
                .param("codigoCobradores", "")
                .session(sesionRoot())));
    }

    @Test
    void comisionesConSeleccionDevuelvePdf() throws Exception {
        pdf(mockMvc.perform(post("/reporte/ingresos")
                .with(csrf())
                .param("grupo", "comision")
                .param("ingresos-desde", "2026-12-01")
                .param("ingresos-hasta", "2026-12-10")
                .param("codigoComision", "1")
                .param("codigoCobradores", "")
                .session(sesionRoot())));
    }

    @Test
    void comparativoPdfPorPostDevuelvePdf() throws Exception {
        // La ventana emergente usa POST (getReporte); debe seguir devolviendo un PDF real.
        pdf(mockMvc.perform(post("/reporte/ingresos-v2/comparativo/pdf")
                .with(csrf())
                .param("tipo", "rango")
                .param("agrupacion", "ZONA")
                .param("desdeA", "2026-12-01").param("hastaA", "2026-12-10")
                .param("desdeB", "2026-11-01").param("hastaB", "2026-11-30")
                .param("entidades", "")
                .param("metrica", "importe")
                .session(sesionRoot())));
    }

    @Test
    void extractoDeCuentaSeDescargaConNombreDeLaCuenta() throws Exception {
        // El archivo debe llamarse extracto-<cuenta>.pdf para que el usuario lo reconozca al guardarlo.
        var resultado = mockMvc.perform(post("/servicio/extractoCuenta")
                        .with(csrf())
                        .param("cuentaCorriente", "31-0001-01")
                        .session(sesionRoot()))
                .andExpect(status().isOk())
                .andReturn();
        String disposicion = resultado.getResponse().getHeader("Content-Disposition");
        assertThat(disposicion).contains("extracto-31-0001-01.pdf");
    }

    @Test
    void comisionesSeDescargaConNombreComision() throws Exception {
        // El nombre del PDF de comisiones es solo "comision", sin listar las comisiones elegidas.
        var resultado = mockMvc.perform(post("/reporte/ingresos")
                        .with(csrf())
                        .param("grupo", "comision")
                        .param("ingresos-desde", "2026-12-01")
                        .param("ingresos-hasta", "2026-12-10")
                        .param("codigoComision", "")
                        .param("codigoCobradores", "")
                        .session(sesionRoot()))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(resultado.getResponse().getHeader("Content-Disposition"))
                .contains("filename=\"comision.pdf\"");
    }

    @Test
    void extractoDeCuentaDevuelvePdf() throws Exception {
        // Cuenta real de la base de pruebas (la misma que usa la pantalla de servicio).
        pdf(mockMvc.perform(post("/servicio/extractoCuenta")
                .with(csrf())
                .param("cuentaCorriente", "31-0001-01")
                .session(sesionRoot())));
    }
}

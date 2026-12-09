package ama.modulos.comprobantesv2;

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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** La edición de comprobantes muestra la comisión para poder modificarla. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ComprobanteComisionEdicionTest {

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
    void edicionMuestraSelectorDeComision() throws Exception {
        mockMvc.perform(get("/comprobantes-v2").session(sesionRoot()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"editarComisionV2\"")))
                .andExpect(content().string(containsString("Sin comisión")));
    }
}

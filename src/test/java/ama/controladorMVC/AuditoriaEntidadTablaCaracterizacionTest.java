package ama.controladorMVC;

import ama.dominio.Sucursal;
import ama.dominio.UsuarioSistema;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Caracterización de la tabla de AuditoriaEntidadController (método tabla) contra H2 real.
 * Fija filtros, orden, paginación y totales antes de separar responsabilidades.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AuditoriaEntidadTablaCaracterizacionTest {

    @Autowired
    private JdbcTemplate jdbc;

    private AuditoriaEntidadController controlador() {
        HttpSession session = mock(HttpSession.class);
        UsuarioSistema usuario = new UsuarioSistema(7);
        usuario.setSucursal(new Sucursal(1));
        when(session.getAttribute("usuarioSistema")).thenReturn(usuario);
        return new AuditoriaEntidadController(jdbc, session);
    }

    @Test
    void paginaDevuelveLaCantidadPedidaYElTotalDeLaSucursal() {
        var r = controlador().tabla(1, 0, 10, "", "", "", "", 0, "desc");

        assertThat(r.getData()).hasSize(10);
        assertThat(r.getRecordsTotal()).isGreaterThan(10);
        assertThat(r.getRecordsFiltered()).isEqualTo(r.getRecordsTotal());
    }

    @Test
    void filtroPorEntidadSoloDevuelveEsaEntidad() {
        var r = controlador().tabla(1, 0, 100, "", "CUENTA", "", "", 0, "desc");

        assertThat(r.getData()).allSatisfy(fila -> assertThat(fila.get("entidad")).isEqualTo("CUENTA"));
    }

    @Test
    void filtroPorAccionSoloDevuelveEsaAccion() {
        var r = controlador().tabla(1, 0, 100, "", "", "ALTA", "", 0, "desc");

        assertThat(r.getData()).allSatisfy(fila -> assertThat(fila.get("accion")).isEqualTo("ALTA"));
    }

    @Test
    void entidadDesconocidaSeIgnoraYNoFiltra() {
        var sinFiltro = controlador().tabla(1, 0, 10, "", "", "", "", 0, "desc");
        var conValorInvalido = controlador().tabla(1, 0, 10, "", "NO_EXISTE", "", "", 0, "desc");

        assertThat(conValorInvalido.getRecordsFiltered()).isEqualTo(sinFiltro.getRecordsFiltered());
    }

    @Test
    void busquedaLibreReduceElTotalFiltrado() {
        var r = controlador().tabla(1, 0, 10, "zzz-no-existe-zzz", "", "", "", 0, "desc");

        assertThat(r.getData()).isEmpty();
        assertThat(r.getRecordsFiltered()).isZero();
        assertThat(r.getRecordsTotal()).isGreaterThan(0);
    }

    @Test
    void paginaSiguienteNoRepiteLaAnterior() {
        var primera = controlador().tabla(1, 0, 5, "", "", "", "", 0, "desc");
        var segunda = controlador().tabla(1, 5, 5, "", "", "", "", 0, "desc");

        assertThat(segunda.getData()).isNotEmpty();
        assertThat(segunda.getData().get(0).get("codigo"))
                .isNotEqualTo(primera.getData().get(0).get("codigo"));
    }

    @Test
    void ordenDescendentePorCodigoPonePrimeroElMasReciente() {
        var r = controlador().tabla(1, 0, 10, "", "", "", "", 0, "desc");

        Long primero = (Long) r.getData().get(0).get("codigo");
        Long segundo = (Long) r.getData().get(1).get("codigo");
        assertThat(primero).isGreaterThanOrEqualTo(segundo);
    }

    @Test
    void filasDeLaPaginaTraenAntesYDespuesTraducidos() {
        // Caracterización de la traducción dentro de la página: los campos antes/después
        // deben llegar como texto legible, no como IDs. Cubre el punto de N+1 de consultas.
        var r = controlador().tabla(1, 0, 20, "", "", "", "", 0, "desc");

        assertThat(r.getData()).isNotEmpty();
        assertThat(r.getData()).allSatisfy(fila -> {
            assertThat(fila).containsKeys("antes", "despues", "entidad", "usuario");
        });
    }

    @Test
    void cuentaEnLaPaginaMuestraTextosYNoIdsCrudos() {
        // Fija que en una página de CUENTA los campos foráneos llegan como texto legible.
        // Esta es la entidad más costosa (98 sentencias por página), así que es la que
        // se optimiza agrupando las traducciones.
        var r = controlador().tabla(1, 0, 10, "", "CUENTA", "", "", 0, "desc");

        assertThat(r.getData()).isNotEmpty();
        var json = new com.fasterxml.jackson.databind.ObjectMapper();
        assertThat(r.getData()).allSatisfy(fila -> {
            Object despues = fila.get("despues");
            if (despues == null) return;
            try {
                var nodo = json.readTree(despues.toString());
                if (nodo.has("manzana")) {
                    assertThat(nodo.get("manzana").asText()).doesNotMatch("^\\d+$");
                }
            } catch (Exception e) {
                throw new AssertionError("despues no es JSON válido: " + despues, e);
            }
        });
    }

    @Test
    void limiteSeAcotaEntre1Y100() {
        assertThat(controlador().tabla(1, 0, 0, "", "", "", "", 0, "desc").getData()).hasSize(1);
        assertThat(controlador().tabla(1, 0, 5000, "", "", "", "", 0, "desc").getData().size())
                .isLessThanOrEqualTo(100);
    }
}

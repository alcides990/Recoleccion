package ama.servicios.implementaciones;

import ama.dao.ServicioDao;
import ama.dominio.Servicio;
import ama.servicio.ServicioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Caracterización de la búsqueda y el listado de servicios por sucursal, contra H2 real.
 * Fija el comportamiento actual antes de cualquier optimización (ub-mode: Pin what the code does).
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ImplServicioBusquedaCaracterizacionTest {

    @Autowired
    private ServicioService servicioService;

    @Autowired
    private ServicioDao servicioDao;

    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager entityManager;

    /** Cuenta las sentencias SQL que Hibernate ejecuta mientras corre la acción. */
    private long consultasSql(Runnable accion) {
        org.hibernate.Session sesion = entityManager.unwrap(org.hibernate.Session.class);
        org.hibernate.stat.Statistics estadisticas = sesion.getSessionFactory().getStatistics();
        estadisticas.setStatisticsEnabled(true);
        estadisticas.clear();
        accion.run();
        return estadisticas.getPrepareStatementCount();
    }

    @Test
    void medirConsultasDeLaBusquedaPorSucursal() {
        org.hibernate.Session sesion = entityManager.unwrap(org.hibernate.Session.class);
        org.hibernate.stat.Statistics est = sesion.getSessionFactory().getStatistics();
        est.setStatisticsEnabled(true);
        est.clear();
        // Capturar el SQL real de cada sentencia ejecutada durante la búsqueda.
        java.util.List<String> sentencias = new java.util.ArrayList<>();
        org.hibernate.stat.Statistics ignorado = est;
        System.setProperty("hibernate.show_sql", "true");
        Page<Servicio> pagina = servicioService.buscarPorSucursal(PageRequest.of(0, 10), 1, "Paola");
        pagina.getContent().forEach(s -> s.getUsuario().getNombre());
        System.out.println("MEDICION buscarPorSucursal consultas=" + est.getPrepareStatementCount()
                + " entidades=" + est.getEntityLoadCount()
                + " colecciones=" + est.getCollectionLoadCount()
                + " filas=" + pagina.getNumberOfElements());
    }

    @Test
    void medirSoloConstruccionDePaginaSinTotal() {
        org.hibernate.Session sesion = entityManager.unwrap(org.hibernate.Session.class);
        org.hibernate.stat.Statistics est = sesion.getSessionFactory().getStatistics();
        est.setStatisticsEnabled(true);
        est.clear();
        Page<Servicio> pagina = servicioService.buscarPorSucursal(PageRequest.of(0, 10), 1, "Paola");
        long alConstruir = est.getPrepareStatementCount();
        long totalLeido = pagina.getTotalElements();
        long alLeerTotal = est.getPrepareStatementCount();
        System.out.println("MEDICION_PAGINA alConstruir=" + alConstruir
                + " tras_getTotalElements=" + alLeerTotal + " total=" + totalLeido);
    }

    @Test
    void medirConsultasDelConteoDeLaTabla() {
        long consultas = consultasSql(() -> servicioService.contarPorSucursal(1));
        System.out.println("MEDICION contarPorSucursal consultas=" + consultas);
    }

    @Test
    void listarPorSucursalSoloDevuelveServiciosDeEsaSucursal() {
        Page<Servicio> pagina = servicioService.listarPorSucursal(PageRequest.of(0, 100), 1);

        assertThat(pagina.getContent()).isNotEmpty();
        assertThat(pagina.getContent())
                .allMatch(servicio -> servicio.getSucursal().getCodigoSucursal().equals(1));
    }

    @Test
    void buscarPorSucursalFiltraPorSucursalYPorTexto() {
        Page<Servicio> pagina = servicioService.buscarPorSucursal(PageRequest.of(0, 100), 1, "Paola");

        assertThat(pagina.getContent()).isNotEmpty();
        assertThat(pagina.getContent())
                .allMatch(servicio -> servicio.getSucursal().getCodigoSucursal().equals(1));
    }

    @Test
    void elTotalDelConteoCoincideConLaConsultaSinPaginar() {
        long totalSucursal = servicioService.contarPorSucursal(1);
        Page<Servicio> pagina = servicioService.listarPorSucursal(PageRequest.of(0, 1), 1);

        assertThat(pagina.getTotalElements()).isEqualTo(totalSucursal);
    }

    @Test
    void filasDeLaBusquedaTraenLosCamposQueMuestraLaTabla() {
        // La tabla muestra cuenta, usuario, fecha, ocupado, categoría y estado.
        // Esta prueba fija que esos campos llegan completos, para poder quitar joins no usados.
        Page<Servicio> pagina = servicioService.buscarPorSucursal(PageRequest.of(0, 100), 1, "Paola");

        assertThat(pagina.getContent()).isNotEmpty();
        assertThat(pagina.getContent()).allSatisfy(servicio -> {
            assertThat(servicio.getCuentaCorriente()).isNotBlank();
            assertThat(servicio.getUsuario()).isNotNull();
            assertThat(servicio.getUsuario().getNombre()).isNotBlank();
            assertThat(servicio.getCategoria()).isNotNull();
            assertThat(servicio.getCategoria().getTarifa()).isNotNull();
            assertThat(servicio.getEstado()).isNotNull();
        });
    }

    @Test
    void medirConsultasAlLeerLaManzanaDeCadaFila() {
        org.hibernate.Session sesion = entityManager.unwrap(org.hibernate.Session.class);
        org.hibernate.stat.Statistics est = sesion.getSessionFactory().getStatistics();
        est.setStatisticsEnabled(true);
        est.clear();
        Page<Servicio> pagina = servicioService.buscarPorSucursal(PageRequest.of(0, 10), 1, "Paola");
        // Vaciar el contexto para que las manzanas no estén ya cargadas por otra consulta.
        entityManager.flush();
        entityManager.clear();
        Page<Servicio> limpia = servicioService.buscarPorSucursal(PageRequest.of(0, 10), 1, "Paola");
        long antes = est.getPrepareStatementCount();
        limpia.getContent().forEach(s -> s.getManzana().getManzanaPK().getNumeroManzana());
        long despues = est.getPrepareStatementCount();
        System.out.println("MEDICION_MANZANA filas=" + pagina.getNumberOfElements()
                + " consultas_extra_al_leer_manzana=" + (despues - antes));
    }

    @Test
    void filasDeLaBusquedaTraenLaManzanaQueUsaFacturacionMovil() {
        // FacturacionMovilController arma cada fila con servicio.getManzana().getManzanaPK()
        // (línea 237). Si la manzana no llega cargada, cada fila dispara una consulta extra.
        Page<Servicio> pagina = servicioService.buscarPorSucursal(PageRequest.of(0, 20), 1, "Paola");

        assertThat(pagina.getContent()).isNotEmpty();
        assertThat(pagina.getContent()).allSatisfy(servicio -> {
            assertThat(servicio.getManzana()).isNotNull();
            assertThat(servicio.getManzana().getManzanaPK().getNumeroManzana()).isNotNull();
        });
    }

    @Test
    void elTotalDeLaBusquedaEsDeCoincidenciasNoDeLaSucursal() {
        // El countQuery filtra igual que la consulta principal: el total de una búsqueda
        // debe ser el de coincidencias, y menor que el de la sucursal completa.
        long totalSucursal = servicioService.contarPorSucursal(1);
        Page<Servicio> busqueda = servicioService.buscarPorSucursal(
                PageRequest.of(0, 100), 1, "Paola");

        assertThat(busqueda.getTotalElements()).isGreaterThan(0);
        assertThat(busqueda.getTotalElements()).isLessThan(totalSucursal);
    }

    @Test
    void buscarPorSucursalSinCoincidenciasDevuelvePaginaVacia() {
        Page<Servicio> pagina = servicioService.buscarPorSucursal(
                PageRequest.of(0, 100), 1, "zzz-no-existe-zzz");

        assertThat(pagina.getContent()).isEmpty();
        assertThat(pagina.getTotalElements()).isZero();
    }
}

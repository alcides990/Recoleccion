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
        Page<Servicio> pagina = servicioService.buscarPorSucursal(PageRequest.of(0, 10), 1, "Paola");
        pagina.getContent().forEach(s -> s.getUsuario().getNombre());
        System.out.println("MEDICION buscarPorSucursal consultas=" + est.getPrepareStatementCount()
                + " entidades=" + est.getEntityLoadCount()
                + " colecciones=" + est.getCollectionLoadCount()
                + " filas=" + pagina.getNumberOfElements());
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
    void buscarPorSucursalSinCoincidenciasDevuelvePaginaVacia() {
        Page<Servicio> pagina = servicioService.buscarPorSucursal(
                PageRequest.of(0, 100), 1, "zzz-no-existe-zzz");

        assertThat(pagina.getContent()).isEmpty();
        assertThat(pagina.getTotalElements()).isZero();
    }
}

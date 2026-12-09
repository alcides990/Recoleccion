package ama.modulos.comprobantesv2;

import ama.dominio.Comprobante;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * La paginación en dos pasos debe devolver las mismas filas, en el mismo orden, que la consulta
 * original, para cualquier tamaño de página pedido.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ComprobantePaginaRapidaTest {

    @Autowired
    private ComprobanteJpaRepositoryV2 comprobantes;

    @Autowired
    private ComprobantePaginaRapidaV2 rapida;

    private ComprobanteFiltroV2 filtroSucursal(int sucursal) {
        ComprobanteFiltroV2 filtro = new ComprobanteFiltroV2();
        filtro.setSucursal(sucursal);
        return filtro;
    }

    private List<String> clavesOriginal(Specification<Comprobante> spec, int pagina, int tamano) {
        Sort orden = Sort.by(Sort.Direction.DESC, "fechaPago")
                .and(Sort.by(Sort.Direction.DESC, "comprobantePK.numeroComprobante"));
        return comprobantes.findAll(spec, PageRequest.of(pagina, tamano, orden))
                .getContent().stream().map(c -> c.getComprobantePK().toString()).collect(Collectors.toList());
    }

    private List<String> clavesRapida(Specification<Comprobante> spec, int inicio, int tamano) {
        return rapida.pagina(spec, "fechaPago", true, inicio, tamano)
                .stream().map(c -> c.getComprobantePK().toString()).collect(Collectors.toList());
    }

    @Test
    void mismasFilasYOrdenQueLaConsultaOriginalParaVariosTamanos() {
        Specification<Comprobante> spec = ComprobanteSpecificationsV2.filtrar(filtroSucursal(1));

        for (int tamano : new int[]{10, 25, 100}) {
            assertThat(clavesRapida(spec, 0, tamano)).as("tamaño " + tamano)
                    .isEqualTo(clavesOriginal(spec, 0, tamano));
        }
    }

    @Test
    void segundaPaginaCoincideConLaOriginal() {
        Specification<Comprobante> spec = ComprobanteSpecificationsV2.filtrar(filtroSucursal(1));

        assertThat(clavesRapida(spec, 10, 10)).isEqualTo(clavesOriginal(spec, 1, 10));
    }

    @Test
    void conteoCoincideConElTotalDeLaConsultaOriginal() {
        Specification<Comprobante> spec = ComprobanteSpecificationsV2.filtrar(filtroSucursal(1));

        long total = comprobantes.findAll(spec, PageRequest.of(0, 1)).getTotalElements();

        assertThat(rapida.contar(spec)).isEqualTo(total);
    }

    @Test
    void filtrosConUsuarioOCuentaDevuelvenLasMismasFilasQueLaConsultaOriginal() {
        ComprobanteFiltroV2 cuenta = filtroSucursal(1);
        cuenta.setCuenta("31");
        ComprobanteFiltroV2 documento = filtroSucursal(1);
        documento.setDocumento("1");
        ComprobanteFiltroV2 nombre = filtroSucursal(1);
        nombre.setNombre("a");

        for (ComprobanteFiltroV2 filtro : List.of(cuenta, documento, nombre)) {
            Specification<Comprobante> spec = ComprobanteSpecificationsV2.filtrar(filtro);
            assertThat(clavesRapida(spec, 0, 10)).isEqualTo(clavesOriginal(spec, 0, 10));
            assertThat(rapida.contar(spec)).isEqualTo(comprobantes.findAll(spec, PageRequest.of(0, 1)).getTotalElements());
        }
    }

    @Test
    void puntoFiscalYCuentaDeLaTablaCoincidenConLasTablasRelacionadas() {
        // La lista ya no une puntos ni servicios: estos valores deben ser iguales a los de sus tablas.
        Specification<Comprobante> spec = ComprobanteSpecificationsV2.filtrar(filtroSucursal(1));

        var pagina = rapida.pagina(spec, "fechaPago", true, 0, 100);

        assertThat(pagina).isNotEmpty();
        assertThat(pagina).allSatisfy(c -> {
            assertThat(c.getPuntoExpedicionFiscal()).isEqualTo(c.getPuntoExpedicion().getNombrePuntoExpedicion());
            assertThat(c.getCuentaCorriente()).isEqualTo(c.getServicio().getCuentaCorriente());
        });
    }

    @Test
    void ordenPropioSoloAceptaColumnasDeComprobantes() {
        assertThat(ComprobantePaginaRapidaV2.ordenPropio("fechaPago")).isTrue();
        assertThat(ComprobantePaginaRapidaV2.ordenPropio("servicio.cuentaCorriente")).isFalse();
        assertThat(ComprobantePaginaRapidaV2.ordenPropio("estado.estado")).isFalse();
    }
}

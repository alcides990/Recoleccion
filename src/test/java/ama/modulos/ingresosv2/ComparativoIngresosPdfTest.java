package ama.modulos.ingresosv2;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** Pruebas de la agrupación del PDF del comparativo: mismo filtro, suma y orden que la pantalla. */
class ComparativoIngresosPdfTest {

    private static IngresoComparativoFilaV2 fila(String serie, String nombre, double importe, long cantidad) {
        return new IngresoComparativoFilaV2(serie, 1, nombre, importe, cantidad);
    }

    private static List<IngresoComparativoFilaV2> filas() {
        return List.of(
                fila("A", "Zona Norte", 100, 2),
                fila("B", "Zona Norte", 40, 1),
                fila("A", "Zona Sur", 300, 5),
                fila("B", "Zona Sur", 50, 3),
                fila("A", "Zona Este", 10, 1));
    }

    @Test
    void sinSeleccionSumaTodosLosGruposYOrdenaPorTotal() {
        var grupos = ComparativoIngresosPdf.agrupar(filas(), Set.of(), false);

        assertThat(grupos).extracting(ComparativoIngresosPdf.Grupo::nombre)
                .containsExactly("Zona Sur", "Zona Norte", "Zona Este");
        assertThat(grupos.get(0).a()).isEqualTo(300);
        assertThat(grupos.get(0).b()).isEqualTo(50);
    }

    @Test
    void conSeleccionSoloIncluyeLasEntidadesMarcadas() {
        var grupos = ComparativoIngresosPdf.agrupar(filas(), Set.of("Zona Norte"), false);

        assertThat(grupos).extracting(ComparativoIngresosPdf.Grupo::nombre).containsExactly("Zona Norte");
        assertThat(grupos.get(0).a()).isEqualTo(100);
        assertThat(grupos.get(0).b()).isEqualTo(40);
    }

    @Test
    void conVariasSeleccionadasSumaSoloEsas() {
        var grupos = ComparativoIngresosPdf.agrupar(filas(), Set.of("Zona Norte", "Zona Este"), false);

        assertThat(grupos).extracting(ComparativoIngresosPdf.Grupo::nombre)
                .containsExactly("Zona Norte", "Zona Este");
    }

    @Test
    void metricaCantidadUsaLaCantidadDeComprobantes() {
        var grupos = ComparativoIngresosPdf.agrupar(filas(), Set.of(), true);

        assertThat(grupos.get(0).nombre()).isEqualTo("Zona Sur");
        assertThat(grupos.get(0).a()).isEqualTo(5);
        assertThat(grupos.get(0).b()).isEqualTo(3);
    }

    @Test
    void diferenciaEsElPeriodoAMenosElPeriodoB() {
        var grupos = ComparativoIngresosPdf.agrupar(filas(), Set.of("Zona Sur"), false);

        assertThat(grupos.get(0).diferencia()).isEqualTo(250);
    }

    @Test
    void nombreVacioSeAgrupaComoSinEspecificar() {
        var grupos = ComparativoIngresosPdf.agrupar(
                List.of(fila("A", "  ", 7, 1), fila("A", null, 3, 1)), Set.of(), false);

        assertThat(grupos).hasSize(1);
        assertThat(grupos.get(0).nombre()).isEqualTo("Sin especificar");
        assertThat(grupos.get(0).a()).isEqualTo(10);
    }
}

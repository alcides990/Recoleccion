package ama.utilerias;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NombreArchivoReporteTest {

    @Test
    void usaTipoGuionYDato() {
        assertEquals("extracto-31-0001-01", NombreArchivoReporte.de("extracto", "31-0001-01"));
    }

    @Test
    void quitaAcentosYPasaAMinusculas() {
        assertEquals("ingresos-zona-norte", NombreArchivoReporte.de("ingresos", "Zona Norte"));
        assertEquals("cobranza-jose-perez", NombreArchivoReporte.de("cobranza", "José Pérez"));
    }

    @Test
    void reemplazaEspaciosYCaracteresRaros() {
        assertEquals("comisiones-todas-las-comisiones", NombreArchivoReporte.de("comisiones", "Todas las comisiones"));
        assertEquals("reporte-a-b", NombreArchivoReporte.de("reporte", "a/b:"));
    }

    @Test
    void sinDatoSoloElTipo() {
        assertEquals("detalle-zona", NombreArchivoReporte.de("detalle-zona", null));
        assertEquals("detalle-zona", NombreArchivoReporte.de("detalle-zona", "  "));
    }
}

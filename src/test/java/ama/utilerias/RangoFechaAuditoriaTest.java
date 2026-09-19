package ama.utilerias;

import java.sql.Timestamp;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

class RangoFechaAuditoriaTest {
    @Test
    void incluyeDiaFinalCompletoInclusoAlCambiarDeMes() {
        var parametros = new ArrayList<Object>();
        String sql = RangoFechaAuditoria.parsear("2026-08-31", "2026-08-31")
                .agregarCondiciones(parametros);
        assertEquals(" AND a.fecha_evento >= ? AND a.fecha_evento < ?", sql);
        assertEquals(Timestamp.valueOf("2026-08-31 00:00:00"), parametros.get(0));
        assertEquals(Timestamp.valueOf("2026-09-01 00:00:00"), parametros.get(1));
    }

    @Test
    void permiteFechasVaciasYLimitesIndependientes() {
        var parametros = new ArrayList<Object>();
        assertEquals("", RangoFechaAuditoria.parsear("", null).agregarCondiciones(parametros));
        assertTrue(parametros.isEmpty());
        assertEquals(" AND a.fecha_evento >= ?",
                RangoFechaAuditoria.parsear("2026-09-01", "").agregarCondiciones(parametros));
        parametros.clear();
        assertEquals(" AND a.fecha_evento < ?",
                RangoFechaAuditoria.parsear(null, "2026-09-01").agregarCondiciones(parametros));
        assertEquals(Timestamp.valueOf("2026-09-02 00:00:00"), parametros.get(0));
    }

    @Test
    void rechazaRangosInvertidosYFechasInvalidas() {
        assertEquals(400, assertThrows(ResponseStatusException.class,
                () -> RangoFechaAuditoria.parsear("2026-09-02", "2026-09-01"))
                .getStatusCode().value());
        assertThrows(ResponseStatusException.class,
                () -> RangoFechaAuditoria.parsear("2026-02-30", null));
    }
}

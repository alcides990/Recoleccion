package ama.utilerias;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.DateTimeException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public record RangoFechaAuditoria(LocalDate desde, LocalDate hasta) {
    public static RangoFechaAuditoria parsear(String desde, String hasta) {
        try {
            LocalDate inicio = desde == null || desde.isBlank() ? null : LocalDate.parse(desde);
            LocalDate fin = hasta == null || hasta.isBlank() ? null : LocalDate.parse(hasta);
            if (inicio != null && fin != null && inicio.isAfter(fin)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "La fecha desde no puede ser posterior a la fecha hasta.");
            }
            if (fin != null) fin.plusDays(1);
            return new RangoFechaAuditoria(inicio, fin);
        } catch (DateTimeException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Fecha no válida.", ex);
        }
    }

    public String agregarCondiciones(List<Object> parametros) {
        String sql = "";
        if (desde != null) {
            sql += " AND a.fecha_evento >= ?";
            parametros.add(Timestamp.valueOf(desde.atStartOfDay()));
        }
        if (hasta != null) {
            sql += " AND a.fecha_evento < ?";
            parametros.add(Timestamp.valueOf(hasta.plusDays(1).atStartOfDay()));
        }
        return sql;
    }
}

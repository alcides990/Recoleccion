package ama.modulos.egresos;

import java.io.IOException;
import java.time.LocalDate;
import net.sf.jasperreports.engine.JRException;
import org.springframework.stereotype.Service;

@Service
public class EgresoReporteService {
    private final EgresoPdfRenderer pdf;

    public EgresoReporteService(EgresoPdfRenderer pdf) {
        this.pdf = pdf;
    }

    public byte[] generar(int sucursal, String nombreSucursal, LocalDate desde, LocalDate hasta)
            throws JRException, IOException {
        return generar(sucursal, nombreSucursal, desde, hasta, TipoReporteEgreso.RESUMIDO);
    }

    public byte[] generar(int sucursal, String nombreSucursal, LocalDate desde, LocalDate hasta, TipoReporteEgreso formato)
            throws JRException, IOException {
        return generar(sucursal, nombreSucursal, desde, hasta, formato, null);
    }

    public byte[] generar(int sucursal, String nombreSucursal, LocalDate desde, LocalDate hasta,
            TipoReporteEgreso formato, Long categoriaId)
            throws JRException, IOException {
        EgresoValidacion.rango(desde, hasta);
        return pdf.generar(formato, sucursal, nombreSucursal, desde, hasta, categoriaId);
    }
}

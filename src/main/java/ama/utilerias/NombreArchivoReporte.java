package ama.utilerias;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Nombre de archivo de los reportes PDF con el patrón {@code <tipo>-<dato>}.
 * Ejemplo: {@code extracto-31-0001-01}. Sin acentos, en minúsculas y con guiones.
 */
public final class NombreArchivoReporte {

    private NombreArchivoReporte() {
    }

    public static String de(String tipo, String dato) {
        String base = normalizar(tipo);
        if (dato == null || dato.isBlank()) {
            return base;
        }
        return base + "-" + normalizar(dato);
    }

    private static String normalizar(String texto) {
        String sinAcentos = Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return sinAcentos.trim().toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
    }
}

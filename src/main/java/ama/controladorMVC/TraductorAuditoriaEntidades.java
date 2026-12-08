package ama.controladorMVC;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Traduce los códigos guardados en la auditoría de entidades (categoría, estado, usuario, etc.)
 * a texto legible. Precarga en lote los códigos de una página y mantiene una caché por hilo.
 */
final class TraductorAuditoriaEntidades {

    private static final ObjectMapper JSON = new ObjectMapper();

    private final JdbcTemplate jdbc;
    private final ThreadLocal<Map<String, String>> cache = ThreadLocal.withInitial(HashMap::new);

    TraductorAuditoriaEntidades(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Traduce un JSON antes/después de una entidad. Si no se puede traducir, devuelve el texto original. */
    String describirRelaciones(String entidad, String datosJson, Integer sucursal) {
        if (datosJson == null || datosJson.isBlank()) return datosJson;
        try {
            JsonNode raiz = JSON.readTree(datosJson);
            if (!(raiz instanceof ObjectNode datos)) return datosJson;
            switch (entidad) {
                case "USUARIO" -> describirUsuario(datos, sucursal);
                case "CUENTA" -> describirCuenta(datos, sucursal);
                case "CATEGORIA" -> reemplazar(datos, "sucursal", """
                        SELECT sucursal FROM sucursales
                         WHERE codigo_sucursal = ? LIMIT 1
                        """);
                default -> { return datosJson; }
            }
            return JSON.writeValueAsString(datos);
        } catch (JsonProcessingException | RuntimeException excepcion) {
            return datosJson;
        }
    }

    /** Resuelve en lote los códigos de las filas de la página y los guarda en la caché del hilo. */
    void precargar(List<Map<String, Object>> filas, Integer sucursal) {
        Map<String, String> cache = this.cache.get();
        cache.clear();
        Set<Integer> categorias = new LinkedHashSet<>();
        Set<Integer> estados = new LinkedHashSet<>();
        Set<Integer> usuarios = new LinkedHashSet<>();
        Set<Integer> manzanas = new LinkedHashSet<>();
        Set<Integer> sucursales = new LinkedHashSet<>();
        Set<Integer> tiposDocumento = new LinkedHashSet<>();
        for (Map<String, Object> fila : filas) {
            String entidadFila = (String) fila.get("entidad");
            if (!"CUENTA".equals(entidadFila) && !"USUARIO".equals(entidadFila)
                    && !"CATEGORIA".equals(entidadFila)) continue;
            for (String campo : List.of("antes", "despues")) {
                Object valor = fila.get(campo);
                if (valor == null) continue;
                try {
                    JsonNode datos = JSON.readTree(valor.toString());
                    if ("CUENTA".equals(entidadFila)) {
                        agregarCodigo(categorias, datos.get("categoria"));
                        agregarCodigo(usuarios, datos.get("usuario"));
                        agregarCodigo(manzanas, datos.get("manzana"));
                    } else if ("USUARIO".equals(entidadFila)) {
                        agregarCodigo(tiposDocumento, datos.get("tipoDocumento"));
                    }
                    if (!"CATEGORIA".equals(entidadFila)) {
                        agregarCodigo(estados, datos.get("estado"));
                    }
                    agregarCodigo(sucursales, datos.get("sucursal"));
                } catch (JsonProcessingException excepcion) {
                    // JSON no válido: describirRelaciones ya lo deja como texto crudo.
                }
            }
        }
        if (!categorias.isEmpty()) {
            Object[] args = new Object[categorias.size() + 1];
            int i = 0;
            for (Integer c : categorias) args[i++] = c;
            args[categorias.size()] = sucursal;
            jdbc.query("SELECT codigo_categoria, CONCAT(categoria, ' — Gs. ', "
                    + "REPLACE(FORMAT(COALESCE(tarifa, 0), 0), ',', '.')) texto "
                    + "FROM categorias WHERE codigo_categoria IN (" + marcadores(categorias.size()) + ") "
                    + "AND codigo_sucursal = ?",
                    rs -> { cache.put("categoria:" + rs.getInt(1), rs.getString(2)); }, args);
        }
        if (!estados.isEmpty()) {
            jdbc.query("SELECT codigo_estado, estado FROM estados WHERE codigo_estado IN ("
                    + marcadores(estados.size()) + ")",
                    rs -> { cache.put("estado:" + rs.getInt(1), rs.getString(2)); }, estados.toArray());
        }
        if (!usuarios.isEmpty()) {
            Object[] args = new Object[usuarios.size() + 1];
            int i = 0;
            for (Integer u : usuarios) args[i++] = u;
            args[usuarios.size()] = sucursal;
            jdbc.query("SELECT codigo_usuario, TRIM(CONCAT_WS(' ', NULLIF(nombre, ''), NULLIF(apellido, ''))) texto "
                    + "FROM usuarios WHERE codigo_usuario IN (" + marcadores(usuarios.size()) + ") AND codigo_sucursal = ?",
                    rs -> { cache.put("usuario:" + rs.getInt(1), rs.getString(2)); }, args);
        }
        if (!tiposDocumento.isEmpty()) {
            jdbc.query("SELECT codigo_tipo_documento, tipo_documento FROM tipos_documento "
                    + "WHERE codigo_tipo_documento IN (" + marcadores(tiposDocumento.size()) + ")",
                    rs -> { cache.put("tipoDocumento:" + rs.getInt(1), rs.getString(2)); }, tiposDocumento.toArray());
        }
        if (!sucursales.isEmpty()) {
            jdbc.query("SELECT codigo_sucursal, sucursal FROM sucursales WHERE codigo_sucursal IN ("
                    + marcadores(sucursales.size()) + ")",
                    rs -> { cache.put("sucursal:" + rs.getInt(1), rs.getString(2)); }, sucursales.toArray());
        }
        if (!manzanas.isEmpty()) {
            Object[] args = new Object[manzanas.size() + 1];
            int i = 0;
            for (Integer m : manzanas) args[i++] = m;
            args[manzanas.size()] = sucursal;
            jdbc.query("SELECT m.codigo_manzana, CONCAT('Manzana ', m.codigo_manzana, ' - Zona ', "
                    + "COALESCE(NULLIF(z.zona, ''), z.codigo_zona)) texto FROM manzanas m "
                    + "LEFT JOIN zonas z ON z.codigo_zona = m.codigo_zona AND z.codigo_sucursal = m.codigo_sucursal "
                    + "WHERE m.codigo_manzana IN (" + marcadores(manzanas.size()) + ") AND m.codigo_sucursal = ?",
                    rs -> { cache.put("manzana:" + rs.getInt(1), rs.getString(2)); }, args);
        }
    }

    /** Libera la caché del hilo al terminar de traducir una página. */
    void limpiar() {
        cache.remove();
    }

    private void describirUsuario(ObjectNode datos, Integer sucursal) {
        reemplazar(datos, "tipoDocumento", """
                SELECT tipo_documento FROM tipos_documento
                 WHERE codigo_tipo_documento = ? LIMIT 1
                """);
        reemplazar(datos, "estado", """
                SELECT estado FROM estados WHERE codigo_estado = ? LIMIT 1
                """);
        reemplazar(datos, "sucursal", """
                SELECT sucursal FROM sucursales WHERE codigo_sucursal = ? LIMIT 1
                """);
    }

    private void describirCuenta(ObjectNode datos, Integer sucursal) {
        reemplazar(datos, "categoria", """
                SELECT CONCAT(categoria, ' — Gs. ',
                              REPLACE(FORMAT(COALESCE(tarifa, 0), 0), ',', '.'))
                  FROM categorias
                 WHERE codigo_categoria = ? AND codigo_sucursal = ? LIMIT 1
                """, sucursal);
        reemplazar(datos, "estado", """
                SELECT estado FROM estados WHERE codigo_estado = ? LIMIT 1
                """);
        reemplazar(datos, "usuario", """
                SELECT TRIM(CONCAT_WS(' ', NULLIF(nombre, ''), NULLIF(apellido, '')))
                  FROM usuarios
                 WHERE codigo_usuario = ? AND codigo_sucursal = ? LIMIT 1
                """, sucursal);
        reemplazar(datos, "sucursal", """
                SELECT sucursal FROM sucursales WHERE codigo_sucursal = ? LIMIT 1
                """);
        reemplazar(datos, "manzana", """
                SELECT CONCAT('Manzana ', m.codigo_manzana, ' - Zona ',
                              COALESCE(NULLIF(z.zona, ''), z.codigo_zona))
                  FROM manzanas m
                  LEFT JOIN zonas z ON z.codigo_zona = m.codigo_zona
                                   AND z.codigo_sucursal = m.codigo_sucursal
                 WHERE m.codigo_manzana = ? AND m.codigo_sucursal = ? LIMIT 1
                """, sucursal);
    }

    private void reemplazar(ObjectNode datos, String campo, String consulta,
            Object... parametrosAdicionales) {
        Integer codigo = codigo(datos.get(campo));
        if (codigo == null) return;
        String clave = clavePrecarga(campo, datos.get(campo));
        String desdeCache = clave == null ? null : cache.get().get(clave);
        if (desdeCache != null) {
            datos.put(campo, desdeCache);
            return;
        }
        Object[] parametros = new Object[parametrosAdicionales.length + 1];
        parametros[0] = codigo;
        System.arraycopy(parametrosAdicionales, 0, parametros, 1, parametrosAdicionales.length);
        List<String> valores = jdbc.query(consulta, (rs, fila) -> rs.getString(1), parametros);
        if (!valores.isEmpty() && valores.get(0) != null && !valores.get(0).isBlank()) {
            datos.put(campo, valores.get(0));
        }
    }

    private static Integer codigo(JsonNode valor) {
        if (valor == null || valor.isNull()) return null;
        if (valor.canConvertToInt()) return valor.intValue();
        if (valor.isTextual() && valor.textValue().matches("\\d+")) {
            return Integer.valueOf(valor.textValue());
        }
        return null;
    }

    /** Clave de caché para un campo que se precarga, o null si el campo no se precarga. */
    private static String clavePrecarga(String campo, JsonNode valor) {
        Integer codigo = valor == null || valor.isNull() || !valor.canConvertToInt() ? null : valor.intValue();
        if (codigo == null) return null;
        return switch (campo) {
            case "categoria", "estado", "usuario", "manzana", "sucursal", "tipoDocumento" -> campo + ":" + codigo;
            default -> null;
        };
    }

    private static void agregarCodigo(Set<Integer> destino, JsonNode valor) {
        if (valor == null || valor.isNull()) return;
        if (valor.canConvertToInt()) destino.add(valor.intValue());
    }

    private static String marcadores(int cantidad) {
        return String.join(",", java.util.Collections.nCopies(cantidad, "?"));
    }
}

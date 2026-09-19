# Configuración de la API SIFEN

Recolección no genera ni almacena localmente XML, eventos, respuestas o KUDE.
Estas responsabilidades pertenecen al servicio SIFEN desacoplado. Por ese
motivo no deben recrearse las antiguas tablas
`factura_electronica_documentos` y `factura_electronica_eventos`.

## Variables de Recolección

```properties
RECOLECCION_SIFEN_API_ENABLED=false
RECOLECCION_SIFEN_API_URL=http://127.0.0.1:8081
RECOLECCION_SIFEN_API_KEY=CAMBIAR
RECOLECCION_SIFEN_PUNTO_ID=1
RECOLECCION_SIFEN_TIMBRADO_ID=1
```

- `API_URL` identifica el servicio SIFEN.
- `API_KEY` debe mantenerse fuera del JAR y de Git.
- `PUNTO_ID` y `TIMBRADO_ID` son identificadores del catálogo administrado por
  la API, no códigos internos de las tablas de Recolección.

Mantener `RECOLECCION_SIFEN_API_ENABLED=false` hasta verificar `/actuator/health`,
las credenciales y una emisión completa en el ambiente de pruebas.

## Responsabilidad de cada sistema

### Recolección

- conserva usuarios, servicios y comprobantes de cobranza;
- construye una referencia externa idempotente;
- envía los datos de emisión a la API;
- consulta el resultado devuelto por la API.

### API SIFEN

- administra emisor, establecimientos, puntos y timbrados electrónicos;
- genera y firma el XML;
- comunica el documento con SIFEN;
- conserva CDC, estados, eventos, respuestas y KUDE;
- expone la consulta por referencia externa.

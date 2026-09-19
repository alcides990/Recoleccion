# Manual de usuario del Sistema de Recolección y Cobranzas

Versión 1.0  
Fecha de revisión: 29/08/2026  
Destinatarios: todos los usuarios autorizados del sistema

## 1. Objetivo

Este manual explica las tareas habituales del sistema: iniciar sesión, consultar usuarios y cuentas, administrar servicios, registrar cobranzas, emitir comprobantes, imprimir, generar reportes y resolver mensajes frecuentes.

Las opciones visibles dependen del rol asignado. Si una función descrita no aparece en el menú, solicite autorización al administrador; no intente acceder mediante direcciones copiadas de otro usuario.

## 2. Acceso y seguridad

1. Abra la dirección proporcionada por el administrador.
2. Ingrese su usuario y contraseña.
3. Verifique su nombre en la parte inferior del menú.
4. Para cambiar la contraseña, abra Mi cuenta y seleccione Editar clave.
5. Al terminar, use Cerrar sesión.

No comparta credenciales ni deje una sesión abierta en un equipo sin supervisión. Si sospecha un acceso indebido, cambie la contraseña y avise al administrador.

## 3. Navegación

El botón de tres líneas abre o cierra el menú lateral. Desde allí se accede a Inicio, Cobranza, Datos básicos, Cuentas, Usuarios, Cobradores, Categorías, Zonas, Reportes y Ayuda y documentación.

Las tablas permiten buscar, ordenar y cambiar de página. En listados grandes, el servidor recupera solamente la página solicitada; por eso conviene usar filtros específicos.

## 4. Usuarios del servicio

### 4.1 Buscar y consultar

1. Abra Usuarios.
2. Escriba nombre, documento, cuenta u otro dato disponible en el buscador.
3. Seleccione el registro para consultar o editar según sus permisos.

### 4.2 Registrar o modificar

Complete nombre, apellido, documento, dirección, celular y correo electrónico. Revise que el correo tenga un formato válido. Al editar, utilice el filtro del selector de categoría para localizar rápidamente la categoría correspondiente.

Los cambios de usuario quedan registrados en Auditoría operativa para ROOT y Administrador.

## 5. Cuentas y servicios

Una cuenta corriente identifica el servicio asociado a un usuario, sucursal, zona, manzana, categoría y cobrador.

### 5.1 Registrar un servicio

1. Abra Cuentas y pulse Agregar.
2. Seleccione el usuario.
3. Complete cuenta corriente, categoría, zona, manzana, cobrador, fecha y estado.
4. Verifique la tarifa correspondiente a la categoría.
5. Guarde.

### 5.2 Modificar un servicio

ROOT, Administrador y Supervisor pueden modificar según las autorizaciones configuradas. Revise especialmente categoría, estado, zona y cobrador, porque afectan cobranzas y reportes.

### 5.3 Estado y extracto de cuenta

Desde la cuenta puede consultar períodos pagados, deuda, saldo, recargo y movimientos. Pulse Generar extracto solamente después de que la pantalla recupere los datos. Si ocurre un error, el sistema debe mostrarlo sin abrir un documento vacío.

## 6. Categorías, zonas y cobradores

Las categorías definen la tarifa del servicio. Las zonas y manzanas organizan territorialmente las cuentas. El cobrador permite asignar y agrupar la gestión de cobranza.

Antes de cambiar una tarifa o reasignar cuentas, confirme la fecha efectiva y el impacto en reportes. Los cambios de categoría quedan registrados en Auditoría operativa.

## 7. Configuración fiscal para facturar

Esta sección corresponde principalmente a ROOT y Administrador.

1. Registre el timbrado con número, inicio, fin de vigencia y estado activo.
2. Registre o verifique la sucursal y el punto de expedición.
3. Abra los detalles del timbrado.
4. Seleccione sucursal, punto, tipo de comprobante y modo de emisión.
5. Para Manual, seleccione la serie e indique el rango autorizado.
6. Para Autoimpresor, la serie puede quedar vacía si la autorización no la utiliza.
7. Guarde y confirme que el detalle figure activo y vigente.

Un mismo timbrado puede configurarse para distintos establecimientos o puntos con rangos diferentes. Nunca amplíe o reutilice un rango sin respaldo fiscal.

## 8. Emitir una factura manual

1. Abra Factura Manual desde Cobranza.
2. Busque la cuenta corriente o la razón social.
3. Seleccione el tipo Factura manual.
4. Seleccione el punto de expedición.
5. El sistema cargará los timbrados compatibles con el punto y tipo elegidos.
6. Seleccione timbrado y serie.
7. Escriba el número del talonario en N.º de factura.
8. Revise fecha, condición de venta, cobrador, comisión, períodos, tarifa, recargo y total.
9. Seleccione el método de pago. Para varios métodos, pulse Configurar y distribuya el importe completo.
10. Pulse Guardar factura una sola vez.

Después de guardar, la pantalla propone localmente el número siguiente. Compárelo siempre con el talonario físico.

## 9. Emitir con autoimpresor

1. Abra Factura Manual desde Cobranza; la misma pantalla gestiona ambos modos.
2. Busque la cuenta corriente.
3. Seleccione el tipo de comprobante configurado como Autoimpresor.
4. Seleccione el punto de expedición.
5. El sistema recargará el timbrado y la serie que correspondan al tipo.
6. Verifique timbrado, vigencia, rango y serie o Sin serie.
7. El campo N.º de factura permanecerá bloqueado porque el sistema asigna el número.
8. Complete el pago y pulse Guardar factura.

Mientras se procesa, el botón queda deshabilitado. No recargue ni repita la operación. Al finalizar, verifique el número asignado.

## 10. Consultar, imprimir y reimprimir

1. Abra Comprobantes.
2. Utilice los filtros para localizar el documento.
3. Abra el detalle y confirme cuenta, receptor, importe, timbrado y numeración.
4. Elija el formato de impresión disponible: A4, ticket de 58 mm o ticket de 80 mm.

La primera impresión y las reimpresiones quedan auditadas. La impresión utiliza los datos fiscales guardados al emitir, aunque posteriormente se modifique el timbrado.

## 11. Anular un comprobante

1. Localice el comprobante.
2. Pulse Anular.
3. Verifique que sea el documento correcto.
4. Escriba un motivo claro.
5. Confirme.

No edite un autoimpreso emitido para corregirlo. La anulación queda registrada. Las notas de crédito, notas de débito y retenciones no están disponibles en la operación actual.

## 12. Auditorías

ROOT y Administrador pueden acceder a:

- Auditoría de comprobantes: emisión, impresión, reimpresión, anulación e intentos de modificación.
- Auditoría operativa: cambios de usuarios, cuentas y categorías.

Las pantallas son de solo lectura. Use los filtros por número, acción, entidad o fecha para localizar el evento.

## 13. Reportes

Abra Reportes, seleccione el informe, complete sus filtros y pulse Generar.

### 13.1 Servicios por categoría

- General: presenta una línea por categoría.
- Por zona: presenta cada zona y dentro de ella sus categorías.
- Por cobrador: presenta cada cobrador y dentro de él sus categorías.

Cada categoría muestra tarifa, cantidad de servicios y total, calculado como tarifa por cantidad.

### 13.2 Otros reportes

Según el rol, pueden estar disponibles estado o extracto de cuenta, ingresos, comisiones por cobrador, facturas omitidas y detalles por zona o manzana.

Abra o descargue el PDF solamente después de recibir la confirmación del sistema. Si aparece un mensaje de error, corrija los filtros y vuelva a intentar.

## 14. Recorridos y operación móvil

ROOT administra recorridos y dispositivos desde Recorridos. Los dispositivos autorizados pueden registrar ubicación, consultar su recorrido activo y emitir comprobantes según el perfil asignado.

Si un dispositivo pierde conexión, evite emitir repetidamente. Confirme Mis comprobantes cuando la conexión vuelva y comunique cualquier discrepancia.

## 15. Mensajes frecuentes

### Sin timbrado vigente para este punto

No existe una configuración activa, vigente y compatible. Seleccione nuevamente tipo y punto; si continúa, avise al administrador.

### El timbrado no corresponde al tipo de comprobante

El detalle seleccionado no coincide con Manual o Autoimpresor. Cambie el tipo y espere la recarga de la serie correspondiente.

### Se agotó el rango autorizado

Detenga la emisión y avise al administrador. No altere el rango sin documentación fiscal.

### El número manual está bloqueado

Confirme que seleccionó Factura manual y un timbrado manual. Espere la carga completa y, después de una actualización del sistema, use Ctrl+F5.

### El botón continúa en Guardando

No vuelva a pulsarlo. Espere la respuesta y consulte Comprobantes para confirmar si la emisión fue registrada.

### Acceso prohibido

Su perfil no está autorizado para esa función. Cierre el mensaje y solicite al administrador la revisión de su rol.

### No se genera un reporte

Revise filtros y datos requeridos. Si el error continúa, copie el mensaje, la hora, el reporte solicitado y los filtros utilizados para soporte.

## 16. Rutina recomendada

### Inicio del día

1. Inicie sesión y confirme usuario y sucursal.
2. Verifique timbrado, punto, vigencia y disponibilidad de impresión.
3. Realice una consulta de comprobantes y reportes.

### Cierre del día

1. Compare la última numeración con los comprobantes registrados.
2. Revise anulaciones y reimpresiones.
3. Verifique totales y medios de pago.
4. Registre incidentes o saltos de numeración.
5. Confirme con el responsable que el respaldo diario finalizó.

## 17. Solicitud de soporte

Informe fecha y hora, usuario, sucursal, pantalla, operación realizada y texto exacto del mensaje. Cuando corresponda, agregue número de comprobante, cuenta corriente y punto de expedición. No envíe contraseñas ni claves de integración.


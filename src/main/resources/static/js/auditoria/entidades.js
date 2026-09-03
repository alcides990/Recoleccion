$(function () {
    const escapar = valor => $('<div>').text(valor ?? '').html();
    const formatearJson = valor => {
        if (!valor) return '—';
        try { return JSON.stringify(JSON.parse(valor), null, 2); }
        catch (_) { return String(valor); }
    };
    const tabla = $('#tablaAuditoriaEntidades').DataTable({
        processing: true,
        serverSide: true,
        searchDelay: 300,
        pageLength: 10,
        order: [[0, 'desc']],
        ajax: {
            url: '/auditoria-entidades/tabla',
            type: 'POST',
            headers: {'X-CSRF-TOKEN': $('#token').val()},
            data: datos => {
                datos._csrf = $('#token').val();
                datos.entidad = $('#fEntidadAuditoria').val();
                datos.accion = $('#fAccionEntidadAuditoria').val();
            }
        },
        columns: [
            {data: 'fecha'},
            {data: 'entidad'},
            {data: 'accion'},
            {data: 'identificador'},
            {data: 'usuario'},
            {
                data: null,
                orderable: false,
                searchable: false,
                render: function (_, tipo, fila) {
                    if (tipo !== 'display') return '';
                    return '<details><summary>Ver cambios</summary>'
                            + '<div class="row g-2 mt-1"><div class="col-lg-6"><strong>Antes</strong><pre class="small bg-light p-2 border rounded">'
                            + escapar(formatearJson(fila.antes))
                            + '</pre></div><div class="col-lg-6"><strong>Después</strong><pre class="small bg-light p-2 border rounded">'
                            + escapar(formatearJson(fila.despues))
                            + '</pre></div></div>'
                            + (fila.motivo ? '<small><strong>Motivo:</strong> ' + escapar(fila.motivo) + '</small>' : '')
                            + '</details>';
                }
            }
        ],
        language: {url: '/i18n/es-ES.json'}
    });
    $('#filtrarAuditoriaEntidades').on('click', () => tabla.ajax.reload());
    $('#limpiarAuditoriaEntidades').on('click', () => {
        $('#fEntidadAuditoria,#fAccionEntidadAuditoria').val('');
        tabla.search('').ajax.reload();
    });
});

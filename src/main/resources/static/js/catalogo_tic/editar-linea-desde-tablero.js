$(document).ready(async function () {
    const clave = 'sigticEditarLineaTablero';
    const destino = sessionStorage.getItem(clave);
    if (!destino) return;
    sessionStorage.removeItem(clave);
    try {
        const {numero, cuenta, filtro} = JSON.parse(destino);
        const respuesta = await fetch(contexto + '/api/catalogo/tic/catCuentaMaestra/resumen/detalle/lineas', {
            method: 'POST',
            headers: {
                'Accept': 'application/json',
                'Content-Type': 'application/json',
                'X-CSRF-Token': $('input[name="_csrf"]').val()
            },
            body: JSON.stringify(filtro)
        });
        if (!respuesta.ok) throw new Error('HTTP ' + respuesta.status);
        const filas = await respuesta.json();
        if (!filas.some(fila => fila.editar && fila.numero === numero && fila.cuenta === cuenta))
            throw new Error('La línea ya no está disponible para editar');
        editarTelefono(numero, cuenta);
    } catch (error) {
        Toast.fire({icon: "warning", title: "No se pudo abrir la edición desde el tablero. " + error.message});
    }
});

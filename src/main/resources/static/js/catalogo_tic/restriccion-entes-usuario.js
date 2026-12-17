(function () {

    const LISTAS_ENTES = [
        {selector: '#idEntePublicoBuscarCtaMaestra', filtro: true},    // pestaña 2: filtro
        {selector: '#idEntePublicoCtaMaestra', filtro: false},         // pestaña 2: formulario de cuenta maestra
        {selector: '#idEntePublico', filtro: true},                    // pestaña 3: filtro
        {selector: '#idEntePublicoForm', filtro: false},               // pestaña 3: ventana de la línea telefónica
        {selector: '#idEntePublicoServEsp', filtro: false},            // formulario de servicios especiales (hoy oculto)
        {selector: '#idEntePublicoRep', filtro: false}                 // reportes de servicios especiales (hoy oculto)
    ];

    $(document).ready(async function () {
        let permitidos;

        try {
            const respuesta = await fetch(contexto + '/api/catalogo/tic/catCuentaMaestra/entesPermitidos', {
                headers: {"Accept": "application/json"}
            });
            if (!respuesta.ok) return;

            const datos = await respuesta.json();
            if (datos.administrador) return;          // el administrador ve todas

            permitidos = (datos.entes || []).map(function (ente) {
                return {id: String(ente.idEntePublico), nombre: ente.nombreEntePublico};
            });
        } catch (error) {
            return;                                    // si no se puede consultar, no se cambia nada
        }

        LISTAS_ENTES.forEach(function (config) {
            const lista = document.querySelector(config.selector);
            if (!lista) return;

            const aplicar = function () {
                restringirLista(lista, permitidos, config.filtro);
            };

            aplicar();
            new MutationObserver(aplicar).observe(lista, {childList: true});
        });
    });

    function restringirLista(lista, permitidos, esFiltro) {
        const ids = permitidos.map(function (ente) { return ente.id; });
        const valorAnterior = lista.value;

        // 1. Fuera las dependencias que el usuario no tiene asignadas
        Array.from(lista.options).forEach(function (opcion) {
            if (opcion.value !== '' && !ids.includes(opcion.value)) {
                opcion.remove();
            }
        });

        // 2. Se agregan las asignadas que la lista no traiga (con su nombre)
        permitidos.forEach(function (ente) {
            const existe = Array.from(lista.options).some(function (opcion) {
                return opcion.value === ente.id;
            });
            if (!existe) {
                lista.add(new Option(ente.nombre, ente.id));
            }
        });

        if (permitidos.length === 1) {
            Array.from(lista.options).forEach(function (opcion) {
                if (opcion.value === '') opcion.remove();
            });
            lista.value = ids[0];
        }

        $(lista).trigger('change.select2');

        if (esFiltro && permitidos.length === 1 && valorAnterior !== ids[0]) {
            $(lista).trigger('change');
        }
    }
})();
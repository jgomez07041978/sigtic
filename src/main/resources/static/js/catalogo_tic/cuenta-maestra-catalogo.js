// Los nombres llevan el sufijo CtaMaestra / CtaMaestraCat para no chocar con
// cuenta-maestra.js (los numeros telefonicos)
const headersCtaMaestraCat = {
    "Accept": "application/json",
    "X-CSRF-Token": $('input[name="_csrf"]').val(),
    "Content-type": "application/json; charset=UTF-8"
};

const baseCtaMaestraCat = '/api/catalogo/tic/catCuentaMaestra';

let tablaCtaMaestraCat = null;
let actualizarListadoCtaMaestra = true;
let tablaCuentasDependenciaCtaMaestra = null;
let tablaDetalleResumenCtaMaestra = null;

$(document).ready(function () {
    $('#idEntePublicoCtaMaestra').select2({
        width: '100%',
        theme: 'bootstrap-5',
        dropdownParent: $('#dlgModalFormCtaMaestra'),
        minimumResultsForSearch: 0,
        language: {
            noResults: function () {
                return 'No se encontraron dependencias';
            }
        }
    });
    jQuery.validator.addMethod("rfcMx", function (value) {
        const v = (value || '').trim().toUpperCase();
        if (v === '') return true;
        return /^[A-ZÑ&]{3,4}[0-9]{6}[A-Z0-9]{3}$/.test(v);
    }, "RFC no válido (12 o 13 caracteres, por ejemplo ABC850101AB1)");

    jQuery.validator.addMethod("cuentaFormato", function (value) {
        const v = (value || '').trim();
        if (v === '') return true;
        return /^[A-Za-z0-9._-]+$/.test(v);
    }, "Solo letras, números, punto, guion y guion bajo");

    const dependenciasListas = inicializarDependenciasCuentaMaestra();
    cargarResumenCuentaMaestra();

    const vistasCm = [
        {boton: $('#btnVistaResumenCtaMaestra'), seccion: $('#resumenCuentaMaestra')},
        {boton: $('#btnVistaListadoCtaMaestra'), seccion: $('#vistaListadoCtaMaestra')},
        {boton: $('#btnVistaLineasCtaMaestra'), seccion: $('#vistaLineasCtaMaestra')}
    ];
    const listado = $('#vistaListadoCtaMaestra');

    $('#btnVistaResumenCtaMaestra, #btnVistaListadoCtaMaestra, #btnVistaLineasCtaMaestra').on('click', async function () {
        const elegida = this;

        vistasCm.forEach(vista => {
            const activa = vista.boton[0] === elegida;
            vista.seccion.prop('hidden', !activa);
            if (activa) vista.boton.attr('aria-current', 'true').parent().addClass('active');
            else vista.boton.removeAttr('aria-current').parent().removeClass('active');
        });

        if (elegida.id === 'btnVistaListadoCtaMaestra') {
            await dependenciasListas;
            if (listado.prop('hidden')) return;
            if (actualizarListadoCtaMaestra) obtieneCuentasMaestrasCat();
            else tablaCtaMaestraCat.columns.adjust();
        }

        // La tabla de líneas se dibujó mientras estaba oculta: se reajustan sus columnas
        if (elegida.id === 'btnVistaLineasCtaMaestra' && tablaCtaMaestra) {
            tablaCtaMaestra.columns.adjust();
        }
    });

    $('#idEntePublicoBuscarCtaMaestra, #idVigenteCtaMaestra, #idHistoricoCtaMaestra').on('change', function () {
        obtieneCuentasMaestrasCat();
    });

    $('#idBtnBuscarCtaMaestra').click(function () {
        obtieneCuentasMaestrasCat();
    });

    // Nueva cuenta "Boton"
    $('#idNuevaCtaMaestra').click(async function () {
        limpiarFormularioCtaMaestraCat();
        $('#nombreClienteCtaMaestra').val('GOBIERNO DEL ESTADO DE TABASCO');
        $('#rfcClienteCtaMaestra').val('GET710101FW1');
        $('#titleFormCtaMaestra').text('Nueva cuenta maestra');
        $('#numCuentaMaestraCtaMaestra').prop('readonly', false);
        $('#dlgModalFormCtaMaestra').modal('show');
        $('#cveClienteCtaMaestra').val('E133816');


        await fillSelectGet('/api/entePublico/usuario', '#idEntePublicoCtaMaestra', 'idEntePublico', 'nombreEntePublico', null, null);

        // Si el usuario tiene una dependencia asignada, se deja seleccionada
        const idEnteAsignado = $('#idEntePublicoAsignadoCtaMaestra').val();
        if (idEnteAsignado && $('#idEntePublicoCtaMaestra option[value="' + idEnteAsignado + '"]').length) {
            $('#idEntePublicoCtaMaestra').val(idEnteAsignado).trigger('change');
        }
    });

    // ---------- Dependencia -> Unidad administrativa (árbol) y Domicilio ----------
    $('#idEntePublicoCtaMaestra').on('change', function () {
        const idEnte = $(this).val();

        $('#idUnidadAdministrativaCtaMaestra').val('');
        $('#descUnidadAdministrativaCtaMaestra').val('').removeClass('is-valid is-invalid');
        reiniciarDomicilioUbicacionCtaMaestra();

        if (idEnte !== '' && idEnte !== null) {
            obtienearbolPorInstitucion(function (data) {
                $('#idUnidadAdministrativaCtaMaestra').val(data.id);
                $('#descUnidadAdministrativaCtaMaestra').val(data.text);
                limpiarBuscarArbol();
                $('#modal_arbol_unidad').modal('hide');
                $('#descUnidadAdministrativaCtaMaestra').removeClass('is-valid is-invalid');
            }, idEnte);

            fillSelectGet('/api/catalogo/domicilioentePublico/all', '#idDomicilioEnteCtaMaestra', 'idDomicilio', 'nombreDomicilio', idEnte, null);
        }
    });

    $('#idBtnUnidadAdminCtaMaestra').click(function () {
        if (!$('#idEntePublicoCtaMaestra').val()) {
            Toast.fire({icon: "warning", title: "Seleccione una Dependencia primero"});
            return;
        }
        $('#modal_arbol_unidad').modal('show');
    });

    // Domicilio
    $('#idDomicilioEnteCtaMaestra').on('change', function () {
        const idDomicilio = $(this).val();
        $('#idUbicacionCtaMaestra').empty().append($('<option></option>').attr('value', '').text('Seleccione'));
        if (idDomicilio !== '' && idDomicilio !== null) {
            fillSelectGet('/api/catalogo/ubicacionUnidadAministrativa/all', '#idUbicacionCtaMaestra', 'idUbicacionAdaministrativa', 'nombreUbicacion', idDomicilio, null);
        }
    });

    // Detalles del formulario
    // RFC
    $('#rfcClienteCtaMaestra').on('input', function () {
        const pos = this.selectionStart;
        this.value = this.value.toUpperCase();
        this.setSelectionRange(pos, pos);
    });

    $('#descCuentaMaestraCtaMaestra').on('input', function () {
        $('#contDescCtaMaestra').text($(this).val().length);
    });

    jQuery.validator.addMethod("curpResponsableFormato", function (value) {
        return /^[A-Z0-9]{18}$/.test((value || '').trim());
    }, "Seleccione una persona con CURP de 18 letras y números");

    // Validacion
    $('#idFormCtaMaestra').validate({
        ignore: "",
        rules: {
            curpResponsableCtaMaestra: {required: true, curpResponsableFormato: true},
            numCuentaMaestraCtaMaestra: {required: true, maxlength: 30, cuentaFormato: true},
            cveClienteCtaMaestra: {maxlength: 30},
            nombreClienteCtaMaestra: {required: true, maxlength: 100},
            rfcClienteCtaMaestra: {maxlength: 13, rfcMx: true},
            atencionClienteCtaMaestra: {maxlength: 100},
            areaClienteCtaMaestra: {maxlength: 100},
            domicilioClienteCtaMaestra: {maxlength: 100},
            esPrincipalCtaMaestra: {required: true},
            cuentaPrincipalCtaMaestra: {maxlength: 10},
            idEntePublicoCtaMaestra: {required: true},
            descUnidadAdministrativaCtaMaestra: {required: true},
            descCuentaMaestraCtaMaestra: {maxlength: 4000}
        },
        messages: {
            curpResponsableCtaMaestra: {required: "Seleccione a la persona mediante Buscar responsable"},
            numCuentaMaestraCtaMaestra: {
                required: "Campo requerido",
                maxlength: $.validator.format("Máximo {0} caracteres")
            },
            cveClienteCtaMaestra: {maxlength: $.validator.format("Máximo {0} caracteres")},
            nombreClienteCtaMaestra: {
                required: "Campo requerido",
                maxlength: $.validator.format("Máximo {0} caracteres")
            },
            rfcClienteCtaMaestra: {maxlength: $.validator.format("Máximo {0} caracteres")},
            atencionClienteCtaMaestra: {maxlength: $.validator.format("Máximo {0} caracteres")},
            areaClienteCtaMaestra: {maxlength: $.validator.format("Máximo {0} caracteres")},
            domicilioClienteCtaMaestra: {maxlength: $.validator.format("Máximo {0} caracteres")},
            esPrincipalCtaMaestra: "Seleccione Sí o No",
            cuentaPrincipalCtaMaestra: {maxlength: $.validator.format("Máximo {0} caracteres")},
            idEntePublicoCtaMaestra: "Campo requerido",
            descUnidadAdministrativaCtaMaestra: "Campo requerido",
            descCuentaMaestraCtaMaestra: {maxlength: $.validator.format("Máximo {0} caracteres")}
        },
        errorElement: "span",
        errorPlacement: function (error, element) {
            error.addClass("invalid-feedback");
            element.closest('.form-floating, .input-group').append(error);
        },
        highlight: function (element) {
            $(element).addClass("is-invalid").removeClass("is-valid");
        },
        unhighlight: function (element) {
            $(element).addClass("is-valid").removeClass("is-invalid");
        },
        submitHandler: function (form, e) {
            e.preventDefault();
        }
    });

    $('#idFormCtaMaestra').submit(function (e) {
        e.preventDefault();
        if ($('#idFormCtaMaestra').valid()) {
            guardarCuentaMaestraCat();
        }
    });

    $('#idBtnBuscarPersonaCtaMaestra').on('click', function () {
        limpiarBusquedaPersonaCuenta();
        // Alternar modales evita acumular fondos y conserva el formulario capturado.
        $('#dlgModalFormCtaMaestra').one('hidden.bs.modal', function () {
            $('#dlgBuscarPersonaCtaMaestra').modal('show');
        }).modal('hide');
    });
    $('#dlgBuscarPersonaCtaMaestra').on('hidden.bs.modal', function () {
        versionBusquedaPersonaCuenta++;
        if (peticionBusquedaPersonaCuenta) peticionBusquedaPersonaCuenta.abort();
        peticionBusquedaPersonaCuenta = null;
        $('#dlgModalFormCtaMaestra').modal('show');
    });
    $('#btnLimpiarBusquedaPersonaCtaMaestra').on('click', limpiarBusquedaPersonaCuenta);
    $('#formBuscarPersonaCtaMaestra').on('submit', function (e) {
        e.preventDefault();
        buscarPersonasParaCuenta();
    });
});

// Tabla
async function inicializarDependenciasCuentaMaestra() {
    await fillSelectGet('/api/entePublico/usuario', '#idEntePublicoBuscarCtaMaestra', 'idEntePublico', 'nombreEntePublico', null, null);

    $('#idEntePublicoBuscarCtaMaestra').select2({
        width: '100%',
        theme: 'bootstrap-5',
        minimumResultsForSearch: 0,
        language: {
            noResults: function () {
                return 'No se encontraron dependencias';
            }
        }
    });

    const idEnteAsignado = $('#idEntePublicoAsignadoCtaMaestra').val();
    if (idEnteAsignado) {
        $('#idEntePublicoBuscarCtaMaestra')
            .val(idEnteAsignado)
            .trigger('change.select2');
    }
}

function obtieneCuentasMaestrasCat() {
    if (!document.getElementById('tablaCtaMaestra')) return;
    if (document.getElementById('vistaListadoCtaMaestra').hidden) {
        actualizarListadoCtaMaestra = true;
        return;
    }
    actualizarListadoCtaMaestra = false;

    const filtro = {
        idEntePublico: $('#idEntePublicoBuscarCtaMaestra').val() || null,
        isVigente: $('#idVigenteCtaMaestra').is(':checked'),
        isHistorico: $('#idHistoricoCtaMaestra').is(':checked')
    };

    const estadoTabla = $('#estadoTablaCtaMaestra').empty();
    onLoading(null);

    tablaCtaMaestraCat = new DataTable('#tablaCtaMaestra', {
        sPaginationType: "full_numbers",
        bDestroy: true,
        autoWidth: false,
        ordering: true,
        ajax: {
            url: contexto + baseCtaMaestraCat + '/tabla',
            type: 'POST',
            dataType: 'json',
            contentType: "application/json; charset=utf-8",
            data: function () {
                return JSON.stringify(filtro);
            },
            beforeSend: function (xhr) {
                xhr.setRequestHeader('X-CSRF-Token', $('input[name="_csrf"]').val());
            },
            dataSrc: function (json) {
                return json.aaData;
            },
            error: function (xhr) {
                estadoTabla.text('No se pudo cargar el listado de cuentas maestras (' +
                    (xhr.status ? 'HTTP ' + xhr.status : 'error de conexión') + ').');
                $('#tablaCtaMaestra').trigger('processing.dt', [null, false]);
            },
            complete: function () {
                offLoading(null);
            }
        },
        bProcessing: true,
        bServerSide: false,
        language: {
            "url": contexto + '/include/datatables/spanish.json'
        },
        columnDefs: [
            {targets: 8, orderable: false, className: "text-center"}
        ],
        lengthChange: true,
        select: false
    });
}


// ============================================================
// Flujo de validación de la cuenta maestra: enviar, validar y rechazar
// C = Captura, E = Enviado, R = Rechazado, V = Validado
// ============================================================
function cambiarEstadoCuentaMaestraCat(accion, numCuentaMaestra, titulo, pregunta, mensajeExito, mensajeError) {
    Swal.fire({
        title: titulo,
        text: pregunta,
        icon: 'question',
        showCancelButton: true,
        confirmButtonColor: '#3085d6',
        cancelButtonColor: '#d33',
        confirmButtonText: 'Si',
        cancelButtonText: 'No'
    }).then(async function (result) {
        if (!result.isConfirmed) return;

        try {
            onLoading(null);
            const res = await fetch(contexto + baseCtaMaestraCat + '/' + accion + '/' + encodeURIComponent(numCuentaMaestra),
                {method: "POST", headers: headersCtaMaestraCat});

            if (res.ok) {
                Toast.fire({icon: "success", title: mensajeExito});
                obtieneCuentasMaestrasCat();
                cargarResumenCuentaMaestra();
            } else {
                const respJSON = await res.json();
                Toast.fire({icon: "error", title: respJSON.message});
            }
        } catch (e) {
            Toast.fire({icon: "error", title: mensajeError});
        } finally {
            offLoading(null);
        }
    });
}

function enviarCuentaMaestraCat(numCuentaMaestra) {
    cambiarEstadoCuentaMaestraCat('enviar', numCuentaMaestra, 'Enviar cuenta maestra',
        '¿Estás seguro que deseas enviar esta cuenta maestra a validación?',
        'Cuenta maestra enviada correctamente', 'Error al enviar');
}

function validarCuentaMaestraCat(numCuentaMaestra) {
    cambiarEstadoCuentaMaestraCat('validar', numCuentaMaestra, 'Validar cuenta maestra',
        '¿Estás seguro que deseas validar esta cuenta maestra?',
        'Cuenta maestra validada correctamente', 'Error al validar');
}

function rechazarCuentaMaestraCat(numCuentaMaestra) {
    cambiarEstadoCuentaMaestraCat('rechazar', numCuentaMaestra, 'Rechazar cuenta maestra',
        '¿Estás seguro que deseas rechazar esta cuenta maestra?',
        'Cuenta maestra rechazada', 'Error al rechazar');
}

// Formulario
function reiniciarDomicilioUbicacionCtaMaestra() {
    $('#idDomicilioEnteCtaMaestra').empty()
        .append($('<option></option>').attr('value', '').text('Seleccione'));
    $('#idUbicacionCtaMaestra').empty()
        .append($('<option></option>').attr('value', '').text('Seleccione un Domicilio primero'));
}

function limpiarFormularioCtaMaestraCat() {
    const validator = $('#idFormCtaMaestra').data('validator');
    if (validator) {
        validator.resetForm();
        validator.hideErrors();
    }
    $('#idFormCtaMaestra').find('.is-invalid, .is-valid').removeClass('is-invalid is-valid');

    $('#opcionCtaMaestra').val('Nuevo');
    $('#numCuentaMaestraOriginalCtaMaestra').val('');
    $('#numCuentaMaestraCtaMaestra').val('');
    $('#cveClienteCtaMaestra').val('');
    $('#cveEstatusCtaMaestra').val('VIG');
    $('#nombreClienteCtaMaestra').val('');
    $('#rfcClienteCtaMaestra').val('');
    $('#curpResponsableCtaMaestra').val('');
    $('#atencionClienteCtaMaestra').val('');
    $('#areaClienteCtaMaestra').val('');
    $('#domicilioClienteCtaMaestra').val('');
    $('#esPrincipalCtaMaestra').val('');
    $('#cuentaPrincipalCtaMaestra').val('');
    $('#idEntePublicoCtaMaestra').empty()
        .append($('<option></option>').attr('value', '').text('Seleccione'));
    $('#idUnidadAdministrativaCtaMaestra').val('');
    $('#descUnidadAdministrativaCtaMaestra').val('');
    $('#idDomicilioEnteCtaMaestra').empty()
        .append($('<option></option>').attr('value', '').text('Seleccione una Dependencia primero'));
    $('#idUbicacionCtaMaestra').empty()
        .append($('<option></option>').attr('value', '').text('Seleccione un Domicilio primero'));
    $('#descCuentaMaestraCtaMaestra').val('');
    $('#contDescCtaMaestra').text('0');
}


// Guardar
function guardarCuentaMaestraCat() {
    let titleSave = '¿Guardar cuenta maestra?';
    let msgSave = '¿Estás seguro que deseas guardar los datos de la cuenta maestra?';
    if ($('#opcionCtaMaestra').val() === 'Editar') {
        titleSave = '¿Actualizar cuenta maestra?';
        msgSave = '¿Estás seguro que deseas actualizar los datos de la cuenta maestra?';
    }

    Swal.fire({
        title: titleSave,
        text: msgSave,
        icon: 'question',
        showCancelButton: true,
        confirmButtonColor: '#3085d6',
        cancelButtonColor: '#d33',
        confirmButtonText: 'Si',
        cancelButtonText: 'No'
    }).then(function (result) {
        if (result.isConfirmed) {
            guardarCuentaMaestraCatAsync();
        }
    });
}

const guardarCuentaMaestraCatAsync = async () => {

    const valor = (selector) => ($(selector).val() || '').trim();

    const body = {
        opcion: $('#opcionCtaMaestra').val(),
        numCuentaMaestraOriginal: $('#numCuentaMaestraOriginalCtaMaestra').val() || null,
        cuentaMaestra: {
            numCuentaMaestra: valor('#numCuentaMaestraCtaMaestra'),
            cveClienteCuentaMaestra: valor('#cveClienteCtaMaestra') || null,
            nombreClienteCuentaMaestra: valor('#nombreClienteCtaMaestra'),
            curpResponsableCuentaMaestra: valor('#curpResponsableCtaMaestra').toUpperCase(),
            atencionClienteCuentaMaestra: valor('#atencionClienteCtaMaestra') || null,
            areaClienteCuentaMaestra: valor('#areaClienteCtaMaestra') || null,
            domicilioClienteCuentaMaestra: valor('#domicilioClienteCtaMaestra') || null,
            rfcClienteCuentaMaestra: valor('#rfcClienteCtaMaestra').toUpperCase() || null,
            cuentaMaestraPrincipal: valor('#cuentaPrincipalCtaMaestra') || null,
            esCuentaMaestraPrincipal: $('#esPrincipalCtaMaestra').val(),
            entePublico: {idEntePublico: $('#idEntePublicoCtaMaestra').val()},
            unidadAdministrativa: {idUnidadAdministrativa: $('#idUnidadAdministrativaCtaMaestra').val()},
            ubicacionUnidadAdmin: $('#idUbicacionCtaMaestra').val()
                ? {idUbicacionAdmtva: $('#idUbicacionCtaMaestra').val()} : null,
            descCuentaMaestra: valor('#descCuentaMaestraCtaMaestra') || null,
            cveEstatus: $('#cveEstatusCtaMaestra').val()
        }
    };

    const options = {method: "POST", body: JSON.stringify(body), headers: headersCtaMaestraCat};

    try {
        onLoading("dlgModalFormCtaMaestra");
        const res = await fetch(contexto + baseCtaMaestraCat + '/guardar', options);
        const respJSON = await res.json();

        if (res.ok) {
            Toast.fire({
                icon: "success",
                title: $('#opcionCtaMaestra').val() === "Nuevo"
                    ? "La cuenta maestra se ha guardado"
                    : "La cuenta maestra se ha actualizado"
            });
            obtieneCuentasMaestrasCat();
            cargarResumenCuentaMaestra();
            offLoading("dlgModalFormCtaMaestra");
            $('#dlgModalFormCtaMaestra').modal('hide');
        } else {
            Toast.fire({icon: "error", title: respJSON.message});
            offLoading("dlgModalFormCtaMaestra");
        }
    } catch (e) {
        offLoading("dlgModalFormCtaMaestra");
        Toast.fire({icon: "error", title: "Error al guardar"});
    }
};


// Editar (lo llama el botón de la tabla)
function editarCuentaMaestraCat(numCuentaMaestra) {
    limpiarFormularioCtaMaestraCat();
    $('#opcionCtaMaestra').val('Editar');
    $('#numCuentaMaestraOriginalCtaMaestra').val(numCuentaMaestra);
    $('#titleFormCtaMaestra').text('Editar cuenta maestra');

    onLoading(null);

    fetch(contexto + baseCtaMaestraCat + '/get/' + encodeURIComponent(numCuentaMaestra),
        {method: "GET", headers: headersCtaMaestraCat})
        .then(async res => {
            const datos = await res.json();
            if (!res.ok) throw new Error(datos.message || 'No se pudo cargar la cuenta');
            return datos;
        })
        .then(async reg => {

            // El número es la llave: se muestra, pero no se puede cambiar
            $('#numCuentaMaestraCtaMaestra').val(reg.numCuentaMaestra).prop('readonly', true);
            $('#cveClienteCtaMaestra').val(reg.cveClienteCuentaMaestra || '');
            $('#nombreClienteCtaMaestra').val(reg.nombreClienteCuentaMaestra || '');
            $('#rfcClienteCtaMaestra').val(reg.rfcClienteCuentaMaestra || '');
            $('#curpResponsableCtaMaestra').val(reg.curpResponsableCuentaMaestra || '');
            $('#atencionClienteCtaMaestra').val(reg.atencionClienteCuentaMaestra || '');
            $('#areaClienteCtaMaestra').val(reg.areaClienteCuentaMaestra || '');
            $('#domicilioClienteCtaMaestra').val(reg.domicilioClienteCuentaMaestra || '');
            $('#cuentaPrincipalCtaMaestra').val(reg.cuentaMaestraPrincipal || '');
            // S = Sí; X = No; si viene vacío se deja sin elegir para que el usuario lo indique
            const principal = reg.esCuentaMaestraPrincipal;
            $('#esPrincipalCtaMaestra').val(principal === 'S' ? 'S' : (principal === 'X' ? 'X' : ''));
            $('#cveEstatusCtaMaestra').val(reg.cveEstatus ?? 'VIG');
            $('#descCuentaMaestraCtaMaestra').val(reg.descCuentaMaestra || '');
            $('#contDescCtaMaestra').text((reg.descCuentaMaestra || '').length);

            await fillSelectGet('/api/entePublico/usuario', '#idEntePublicoCtaMaestra', 'idEntePublico', 'nombreEntePublico', null, null);

            if (reg.unidadAdministrativa) {
                $('#idUnidadAdministrativaCtaMaestra').val(reg.unidadAdministrativa.idUnidadAdministrativa);
                $('#descUnidadAdministrativaCtaMaestra').val(reg.unidadAdministrativa.nombreUnidadAdministrativa);
            }

            if (reg.entePublico) {
                const idEnte = reg.entePublico.idEntePublico;
                $('#idEntePublicoCtaMaestra')
                    .val(idEnte)
                    .trigger('change.select2');

                obtienearbolPorInstitucion(function (data) {
                    $('#idUnidadAdministrativaCtaMaestra').val(data.id);
                    $('#descUnidadAdministrativaCtaMaestra').val(data.text);
                    limpiarBuscarArbol();
                    $('#modal_arbol_unidad').modal('hide');
                    $('#descUnidadAdministrativaCtaMaestra').removeClass('is-valid is-invalid');
                }, idEnte);

                await fillSelectGet('/api/catalogo/domicilioentePublico/all', '#idDomicilioEnteCtaMaestra', 'idDomicilio', 'nombreDomicilio', idEnte, null);

                if (reg.ubicacionUnidadAdmin && reg.ubicacionUnidadAdmin.idDomicilioEnte) {
                    $('#idDomicilioEnteCtaMaestra').val(reg.ubicacionUnidadAdmin.idDomicilioEnte);
                    await fillSelectGet('/api/catalogo/ubicacionUnidadAministrativa/all', '#idUbicacionCtaMaestra', 'idUbicacionAdaministrativa', 'nombreUbicacion', reg.ubicacionUnidadAdmin.idDomicilioEnte, null);
                    $('#idUbicacionCtaMaestra').val(reg.ubicacionUnidadAdmin.idUbicacionAdmtva);
                }
            }

            offLoading(null);
            $('#dlgModalFormCtaMaestra').modal('show');
        })
        .catch(() => {
            offLoading(null);
            Toast.fire({icon: "error", title: "Error al cargar la cuenta maestra"});
            if (retornoCuentasCm) {
                retornoCuentasCm = false;
                $('#dlgCuentasDependenciaCtaMaestra').modal('show');
            }
        });
}

// Buscador al usuario
let tablaPersonasCuenta = null;
let peticionBusquedaPersonaCuenta = null;
let versionBusquedaPersonaCuenta = 0;
let seleccionPersonaCuentaEnCurso = false;
const camposBusquedaPersonaCuenta = {
    rfc: '#personaRfcCtaMaestra', curp: '#personaCurpCtaMaestra',
    nombre: '#personaNombreCtaMaestra', segundoNombre: '#personaSegundoNombreCtaMaestra',
    apellidoPaterno: '#personaApellidoPaternoCtaMaestra', apellidoMaterno: '#personaApellidoMaternoCtaMaestra'
};

function obtenerCurpResponsableCuenta(persona) {
    const curp = String(persona.curp || '').trim().toUpperCase();
    if (!/^[A-Z0-9]{18}$/.test(curp))
        throw new Error('La persona no tiene una CURP válida de 18 letras y números');
    return curp;
}

function limpiarBusquedaPersonaCuenta() {
    versionBusquedaPersonaCuenta++;
    if (peticionBusquedaPersonaCuenta) peticionBusquedaPersonaCuenta.abort();
    peticionBusquedaPersonaCuenta = null;
    $('#btnEjecutarBusquedaPersonaCtaMaestra').prop('disabled', false);
    document.getElementById('formBuscarPersonaCtaMaestra').reset();
    if (tablaPersonasCuenta) tablaPersonasCuenta.clear().draw();
    $('#resultadosPersonaCtaMaestra').hide();
    $('#estadoBusquedaPersonaCtaMaestra').text('Ingrese al menos un criterio de búsqueda.');
}


async function buscarPersonasParaCuenta() {
    const filtro = {isVigente: true, isHistorico: true, isNoVigente: false};
    for (const [campo, selector] of Object.entries(camposBusquedaPersonaCuenta)) {
        let valor = String($(selector).val() || '').trim();
        if (campo === 'rfc' || campo === 'curp') valor = valor.toUpperCase();
        $(selector).val(valor);
        filtro[campo] = valor;
    }
    const criterios = Object.keys(camposBusquedaPersonaCuenta).filter(k => filtro[k]);
    if (!criterios.length) {
        $('#estadoBusquedaPersonaCtaMaestra').text('Ingrese al menos un criterio de búsqueda.');
        return;
    }
    for (const campo of criterios) {
        const minimo = (campo === 'rfc' || campo === 'curp') ? 4 : 3;
        if (filtro[campo].length < minimo) {
            $('#estadoBusquedaPersonaCtaMaestra').text('Use al menos 4 caracteres para RFC/CURP o 3 para nombres y apellidos.');
            return;
        }
    }
    if (peticionBusquedaPersonaCuenta) peticionBusquedaPersonaCuenta.abort();
    const version = ++versionBusquedaPersonaCuenta;
    peticionBusquedaPersonaCuenta = new AbortController();
    $('#btnEjecutarBusquedaPersonaCtaMaestra').prop('disabled', true);
    $('#resultadosPersonaCtaMaestra').hide();
    $('#estadoBusquedaPersonaCtaMaestra').text('Buscando personas…');
    try {
        const respuesta = await fetch(contexto + '/api/catalogoCatUsuario/tablaUsuarioSearch', {
            method: 'POST', headers: headersCtaMaestraCat,
            body: JSON.stringify(filtro), signal: peticionBusquedaPersonaCuenta.signal
        });
        const datos = await respuesta.json();
        if (!respuesta.ok) throw new Error(datos.message || 'No se pudo consultar el catálogo de personas');
        if (version !== versionBusquedaPersonaCuenta) return;
        const filas = datos.aaData || datos.data;
        if (!Array.isArray(filas)) throw new Error('La búsqueda no devolvió una tabla de usuarios reconocible');
        if (!tablaPersonasCuenta) {
            tablaPersonasCuenta = new DataTable('#tablaPersonasCtaMaestra', {
                data: filas, ordering: false, autoWidth: false,
                language: {url: contexto + '/include/datatables/spanish.json'},
                columnDefs: [
                    {targets: [0, 1, 2, 3], render: $.fn.dataTable.render.text()},
                    {targets: 4, orderable: false}
                ]
            });
        } else {
            tablaPersonasCuenta.clear().rows.add(filas).draw();
        }
        $('#resultadosPersonaCtaMaestra').toggle(filas.length > 0);
        $('#estadoBusquedaPersonaCtaMaestra').text(filas.length
            ? 'Seleccione una persona en la columna Acción.' : 'No se encontraron personas con esos datos.');
        if (filas.length) tablaPersonasCuenta.columns.adjust();
    } catch (error) {
        if (version === versionBusquedaPersonaCuenta && error.name !== 'AbortError')
            $('#estadoBusquedaPersonaCtaMaestra').text(error.message || 'Error al buscar personas');
    } finally {
        if (version === versionBusquedaPersonaCuenta) {
            peticionBusquedaPersonaCuenta = null;
            $('#btnEjecutarBusquedaPersonaCtaMaestra').prop('disabled', false);
        }
    }
}

async function seleccionarUsuarioResponsableCm(idUsuario) {
    if (seleccionPersonaCuentaEnCurso || !$('#dlgBuscarPersonaCtaMaestra').hasClass('show')) return;
    seleccionPersonaCuentaEnCurso = true;
    const version = versionBusquedaPersonaCuenta;
    $('#estadoBusquedaPersonaCtaMaestra').text('Cargando persona seleccionada…');
    try {
        const respuesta = await fetch(contexto + '/api/catalogoCatUsuario/getUsuario/' + encodeURIComponent(idUsuario), {
            method: 'GET', headers: headersCtaMaestraCat
        });
        const persona = await respuesta.json();
        if (!respuesta.ok) throw new Error(persona.message || 'No se pudo cargar la persona');
        if (version !== versionBusquedaPersonaCuenta || !$('#dlgBuscarPersonaCtaMaestra').hasClass('show')) return;
        const curp = obtenerCurpResponsableCuenta(persona);
        $('#curpResponsableCtaMaestra').val(curp);
        const validator = $('#idFormCtaMaestra').data('validator');
        if (validator) validator.element('#curpResponsableCtaMaestra');
        $('#dlgBuscarPersonaCtaMaestra').modal('hide');
    } catch (error) {
        if (version === versionBusquedaPersonaCuenta)
            $('#estadoBusquedaPersonaCtaMaestra').text(error.message || 'Error al seleccionar la persona');
    } finally {
        seleccionPersonaCuentaEnCurso = false;
    }
}

// TABLERO
//   Pantalla 1: tablero por dependencia (Vigente / Histórico / Total)
//   Ventana 2 : cuentas maestras
//   Ventana 3 : líneas telefónicas
let solicitudResumenCuentaMaestra;
let solicitudCuentasDependencia;
let solicitudDetalleCuentaMaestra;
let ultimaConsultaCuentasCm = null;   // {dependencia, estado} de la ventana 2
let retornoCuentasCm = false;         // el formulario se abrió desde la ventana 2
let buscandoPersonaCm = false;        // el formulario se oculta un momento al buscar responsable
let navegandoDesdeDetalleCm = false;  // la ventana 3 se oculta para abrir la ventana de una línea
let retornoLineaCm = false;           // la ventana de la línea se abrió desde la ventana 3
let buscandoContactoCm = false;       // la ventana de la línea se oculta un momento al buscar contacto
let ultimaConsultaDetalleCm = null;   // {dependencia, tipo, estado, numCuentaMaestra} de la ventana 3
let cambiosPendientesCm = false;      // se guardó algo: la ventana 2 debe refrescarse al volver
let resumenCargadoCm = false;
const graficasResumenCuentaMaestra = [];
const formatoResumenCuentaMaestra = new Intl.NumberFormat('es-MX');
const estadosResumenCuentaMaestra = ['Vigente', 'Histórico', 'Total'];

// Qué columnas muestra la ventana 3 según el tipo, y qué datos trae la ficha (ojito)
const configuracionDetalleCm = {
    lineas: {
        titulo: 'Líneas telefónicas',
        tituloFicha: 'Detalle de la línea telefónica',
        columnas: ['Número telefónico', 'Cliente', 'Unidad administrativa', 'Ubicación'],
        indices: [0, 2, 3, 4],
        ficha: ['Número telefónico', 'Cuenta maestra', 'Cliente', 'Unidad administrativa', 'Ubicación',
            'Tipo de conexión', 'Alta', 'Baja', 'Estatus', 'Validación'],
        vacio: 'No hay líneas telefónicas en esta selección.'
    },
    servicios: {
        titulo: 'Servicios especiales',
        tituloFicha: 'Detalle del servicio especial',
        columnas: ['Núm. de lote', 'Cliente', 'Unidad administrativa', 'Ubicación'],
        indices: [0, 2, 3, 4],
        ficha: ['Núm. de lote', 'Cuenta maestra', 'Cliente', 'Unidad administrativa', 'Ubicación',
            'Periodo', 'Partida', 'Artículo', 'Cantidad', 'Total', 'Estatus'],
        vacio: 'Aún no hay servicios especiales registrados para esta cuenta maestra.'
    }
};

// ---------- Utilidades ----------
function decodificarTextoHTML(texto) {
    if (texto == null) return '';

    const elemento = document.createElement('textarea');
    elemento.innerHTML = texto;

    return elemento.value;
}

function etiquetaEnteCuentaMaestra(fila) {
    const codigo = String(fila.claveEnte ?? '').trim() || String(fila.idDependencia ?? '');
    const clave = /^\d+$/.test(codigo) ? codigo.padStart(2, '0') : codigo;
    const nombre = fila.nombreAbreviadoEnte?.trim() || fila.dependencia;
    const separador = /^([^–—-]+)\s*[-–—]/.exec(nombre);
    const prefijo = separador?.[1].trim();
    const mismoCodigo = prefijo === clave || /^\d+$/.test(prefijo || '')
        && /^\d+$/.test(clave) && prefijo.padStart(2, '0') === clave;
    return clave && !mismoCodigo ? clave + ' - ' + nombre : nombre;
}

function destruirTablaCm(selector) {
    if ($.fn.DataTable.isDataTable(selector)) {
        $(selector).DataTable().destroy();
    }
    $(selector).find('thead, tbody').empty();
}

function opcionesTablaCm(extra) {
    return Object.assign({
        autoWidth: false,
        pagingType: 'full_numbers',
        pageLength: 10,
        language: {url: contexto + '/include/datatables/spanish.json'}
    }, extra || {});
}

// Paginado en la parte de arriba de la tabla
function enlazarPaginadoSuperior(tabla, contenedor) {
    const nav = $('<div class="d-flex align-items-center justify-content-end gap-1 mb-2">');
    $(contenedor).empty().append(nav);

    function boton(icono, etiqueta, accion) {
        return $('<button type="button" class="btn btn-outline-secondary btn-sm">')
            .attr({title: etiqueta, 'aria-label': etiqueta})
            .append($('<i aria-hidden="true">').addClass('bi ' + icono))
            .on('click', () => tabla.page(accion).draw('page'))
            .appendTo(nav);
    }

    const primero = boton('bi-chevron-double-left', 'Primera página', 'first');
    const anterior = boton('bi-chevron-left', 'Página anterior', 'previous');
    const estado = $('<span class="small text-muted px-2">').appendTo(nav);
    const siguiente = boton('bi-chevron-right', 'Página siguiente', 'next');
    const ultimo = boton('bi-chevron-double-right', 'Última página', 'last');

    function actualizar() {
        const info = tabla.page.info();
        const paginas = Math.max(info.pages, 1);
        estado.text('Página ' + (info.page + 1) + ' de ' + paginas +
            ' (' + formatoResumenCuentaMaestra.format(info.recordsDisplay) + ' registros)');
        primero.add(anterior).prop('disabled', info.page <= 0);
        siguiente.add(ultimo).prop('disabled', info.page >= paginas - 1);
    }

    tabla.on('draw', actualizar);
    actualizar();
}

// PANTALLA 1: tablero
async function cargarResumenCuentaMaestra() {
    if (!document.getElementById('resumenCuentaMaestra')) return;

    // Si ya se había cargado y se vuelve a cargar, es porque se guardó algo
    if (resumenCargadoCm) cambiosPendientesCm = true;
    resumenCargadoCm = true;

    if (solicitudResumenCuentaMaestra) solicitudResumenCuentaMaestra.abort();

    const solicitud = new AbortController();
    solicitudResumenCuentaMaestra = solicitud;

    const estado = $('#resumenCuentaEstado').text('Cargando resumen…');

    $('#resumenCuentaFilas').empty();
    $('#resumenTotalCuentas, #resumenTotalLineas').text('—');
    $('#resumenVigCuentas, #resumenNovCuentas, #resumenVigLineas, #resumenNovLineas').empty();

    graficasResumenCuentaMaestra.splice(0).forEach(grafica => grafica.destroy());
    $('#resumenGraficaCuentas').empty();

    try {
        const respuesta = await fetch(contexto + baseCtaMaestraCat + '/resumen', {
            headers: headersCtaMaestraCat,
            signal: solicitud.signal
        });

        if (!respuesta.ok) throw new Error('HTTP ' + respuesta.status);

        const filas = await respuesta.json();

        if (solicitud.signal.aborted) return;

        dibujarResumenCuentaMaestra(filas);
        estado.text(filas.length ? '' : 'No hay registros para las dependencias disponibles.');

    } catch (error) {
        if (!solicitud.signal.aborted) {
            estado.text('No se pudo cargar el resumen. ' + error.message);
        }
    }
}

function dibujarResumenCuentaMaestra(filas) {
    const formato = formatoResumenCuentaMaestra;
    const tbody = $('#resumenCuentaFilas');
    const totales = [0, 0, 0];
    const totalesLineas = [0, 0];

    tbody.empty();

    if (!Array.isArray(filas)) {
        throw new Error('El servidor no devolvió un resumen válido.');
    }

    // Normalizar cantidades para evitar concatenaciones o valores NaN.
    const dependencias = filas.map(fila => {
        const vigentes = Number(fila.cuentasVigentes) || 0;
        const historicas = Number(fila.cuentasHistoricas) || 0;

        const valores = [vigentes, historicas, vigentes + historicas];

        valores.forEach((valor, indice) => {
            totales[indice] += valor;
        });
        totalesLineas[0] += Number(fila.lineasVigentes) || 0;
        totalesLineas[1] += Number(fila.lineasHistoricas) || 0;

        return {fila, valores};
    });

    const grupos = new Map();

    for (const ente of dependencias) {
        const grupo = String(ente.fila.grupoEnte || '').trim();
        const tipo = String(ente.fila.tipoEnte || '').trim();
        const ejecutivo = grupo === 'Poder Ejecutivo';
        const nombre = ejecutivo
            ? grupo
            : tipo || grupo || 'Sin clasificación';

        if (!grupos.has(nombre)) {
            grupos.set(nombre, {entes: [], tipos: new Map()});
        }

        const nodo = grupos.get(nombre);
        nodo.entes.push(ente);

        if (ejecutivo) {
            const categoria = tipo || 'Sin tipo de ente público';

            if (!nodo.tipos.has(categoria)) {
                nodo.tipos.set(categoria, []);
            }

            nodo.tipos.get(categoria).push(ente);
        }
    }

    function subtotal(entes, indice) {
        return entes.reduce((suma, ente) => suma + ente.valores[indice], 0);
    }

    // Encabezados de grupo. nivel 1 = grupo principal, nivel 2 = categoría dentro de un grupo.
    function agregarGrupo(nombre, entes, nivel) {
        const renglon = $('<tr class="fw-bold">')
            .addClass('nivel-' + nivel)
            .prop('hidden', nivel > 1)
            .appendTo(tbody);

        const titulo = nombre + ' (' + entes.length + ')';

        const boton = $('<button type="button" class="btn btn-link text-start text-decoration-none p-0">')
            .attr('aria-expanded', 'false')
            .text('▸ ' + titulo);

        $('<th scope="row">').append(boton).appendTo(renglon);

        totales.forEach((_, indice) => {
            $('<td class="text-center">')
                .text(formato.format(subtotal(entes, indice)))
                .appendTo(renglon);
        });

        const hijos = [];

        function cambiarExpansion(expandido) {
            boton
                .attr('aria-expanded', String(expandido))
                .text((expandido ? '▾ ' : '▸ ') + titulo);

            hijos.forEach(hijo => {
                hijo.renglon.hidden = !expandido;

                if (!expandido) {
                    hijo.cambiarExpansion(false);
                }
            });
        }

        boton.on('click', function () {
            cambiarExpansion(boton.attr('aria-expanded') !== 'true');
        });

        return {renglon: renglon[0], hijos, cambiarExpansion};
    }

    // Cada dependencia es una fila final: sus cantidades se abren con un clic.
    function agregarEnte(ente, nivel) {
        const fila = ente.fila;
        const valores = ente.valores;
        const etiqueta = etiquetaEnteCuentaMaestra(fila);

        const renglon = $('<tr>')
            .addClass('nivel-' + nivel)
            .prop('hidden', true)
            .appendTo(tbody);

        $('<th scope="row" class="fw-normal">')
            .append($('<span>').attr('title', fila.dependencia || etiqueta).text(etiqueta))
            .appendTo(renglon);

        valores.forEach((valor, indice) => {
            const celda = $('<td class="text-center">').appendTo(renglon);

            // Las cuentas con cero registros no se pueden abrir
            if (valor <= 0) {
                celda.text('0');
                return;
            }

            $('<button type="button" class="btn btn-link p-0 fw-bold text-decoration-none">')
                .text(formato.format(valor))
                .attr('aria-label',
                    formato.format(valor) + ' cuentas maestras, ' +
                    estadosResumenCuentaMaestra[indice] + ', ' + fila.dependencia)
                .on('click', function () {
                    abrirCuentasPorDependencia(fila, indice);
                })
                .appendTo(celda);
        });

        return {renglon: renglon[0], cambiarExpansion: function () {}};
    }

    // Ordenar grupos: Poder Ejecutivo primero.
    const orden = [...grupos.entries()].sort(([a], [b]) =>
        a === 'Poder Ejecutivo' ? -1 :
            b === 'Poder Ejecutivo' ? 1 :
                a.localeCompare(b, 'es')
    );

    // Árbol: grupo -> (categoría) -> dependencia
    for (const [nombre, grupo] of orden) {
        const padre = agregarGrupo(nombre, grupo.entes, 1);

        if (grupo.tipos.size > 0) {
            for (const [tipo, entes] of grupo.tipos) {
                const categoria = agregarGrupo(tipo, entes, 2);

                padre.hijos.push(categoria);
                categoria.hijos.push(...entes.map(ente => agregarEnte(ente, 3)));
            }
        } else {
            padre.hijos.push(...grupo.entes.map(ente => agregarEnte(ente, 2)));
        }
    }

    // Tarjetas con los totales generales.
    $('#resumenTotalCuentas').text(formato.format(totales[2]));
    $('#resumenVigCuentas').text(formato.format(totales[0]) + ' vigentes');
    $('#resumenNovCuentas').text(formato.format(totales[1]) + ' históricos');

    $('#resumenTotalLineas').text(formato.format(totalesLineas[0] + totalesLineas[1]));
    $('#resumenVigLineas').text(formato.format(totalesLineas[0]) + ' vigentes');
    $('#resumenNovLineas').text(formato.format(totalesLineas[1]) + ' históricos');

    // Gráfica de cuentas maestras por grupo.
    const destino = document.getElementById('resumenGraficaCuentas');

    if (!destino) {
        return;
    }

    const conRegistros = orden.map(([nombre, grupo]) => ({
        nombre,
        total: subtotal(grupo.entes, 2)
    })).filter(grupo => grupo.total > 0);

    if (!conRegistros.length) {
        destino.textContent = 'Sin registros';
        return;
    }

    if (typeof ApexCharts === 'undefined') {
        destino.textContent = 'Gráfica no disponible';
        return;
    }

    const grafica = new ApexCharts(destino, {
        chart: {type: 'donut', height: 260},
        series: conRegistros.map(grupo => grupo.total),
        labels: conRegistros.map(grupo => grupo.nombre),
        dataLabels: {enabled: false},
        legend: {
            position: conRegistros.length > 8 ? 'bottom' : 'right',
            height: 100
        },
        tooltip: {
            y: {formatter: valor => formato.format(valor)}
        }
    });

    graficasResumenCuentaMaestra.push(grafica);
    grafica.render();
}

// VENTANA 2: cuentas maestras
// estado: 0 = vigentes, 1 = históricas, 2 = total

function cuentaCoincideConEstado(fila, estado) {
    if (estado === 0) return fila.estatus === 'VIG';
    if (estado === 1) return fila.estatus === 'HIS' || fila.estatus === 'NOV';
    return true;
}

async function abrirCuentasPorDependencia(dependencia, estado) {
    if (!dependencia) return;

    estado = Number.isInteger(estado) ? estado : 2;
    ultimaConsultaCuentasCm = {dependencia, estado};
    cambiosPendientesCm = false;

    $('#tituloCuentasDependenciaCtaMaestra').text('Cuentas maestras');
    $('#dependenciaCuentasCtaMaestra').text(decodificarTextoHTML(dependencia.dependencia));
    $('#estatusCuentasCtaMaestra').text(estadosResumenCuentaMaestra[estado]);
    $('#paginadoSuperiorCuentasCtaMaestra').empty();
    destruirTablaCm('#tablaCuentasDependenciaCtaMaestra');
    tablaCuentasDependenciaCtaMaestra = null;

    $('#estadoCuentasDependenciaCtaMaestra').text('Cargando cuentas maestras…');
    $('#dlgCuentasDependenciaCtaMaestra').modal('show');

    await cargarCuentasDependenciaCm(dependencia, estado);
}

async function cargarCuentasDependenciaCm(dependencia, estado) {
    const tabla = $('#tablaCuentasDependenciaCtaMaestra');
    const mensaje = $('#estadoCuentasDependenciaCtaMaestra');

    if (solicitudCuentasDependencia) solicitudCuentasDependencia.abort();
    const solicitud = new AbortController();
    solicitudCuentasDependencia = solicitud;

    const sinDependencia = dependencia.idDependencia == null;
    const url = contexto + baseCtaMaestraCat + '/resumen/cuentas?' +
        (sinDependencia
            ? 'sinDependencia=true'
            : 'idEntePublico=' + encodeURIComponent(dependencia.idDependencia));

    try {
        const respuesta = await fetch(url, {
            method: 'POST',
            headers: headersCtaMaestraCat,
            signal: solicitud.signal
        });

        if (!respuesta.ok) throw new Error('HTTP ' + respuesta.status);

        const resultado = await respuesta.json();
        if (solicitud.signal.aborted) return;

        // Solo las cuentas del apartado que se abrió (vigentes, históricas o total)
        const filas = (resultado.aaData || []).filter(fila => cuentaCoincideConEstado(fila, estado));

        destruirTablaCm('#tablaCuentasDependenciaCtaMaestra');
        tablaCuentasDependenciaCtaMaestra = null;

        $('#estatusCuentasCtaMaestra').text(
            estadosResumenCuentaMaestra[estado] + ': ' + formatoResumenCuentaMaestra.format(filas.length) +
            (filas.length === 1 ? ' cuenta maestra' : ' cuentas maestras'));

        const thead = tabla.find('thead');
        const tbody = tabla.find('tbody');

        const encabezado = $('<tr>').appendTo(thead);
        ['Cuenta maestra', 'Unidad administrativa', 'Responsable', 'Ubicación', 'RFC del cliente',
            'Líneas telefónicas', 'Servicios especiales'].forEach(titulo => {
            $('<th scope="col">').text(titulo).appendTo(encabezado);
        });

        for (const fila of filas) {
            const renglon = $('<tr>').appendTo(tbody);

            // 1. Cuenta maestra: al hacer clic se abre su información
            const botonCuenta = $('<button type="button" class="btn btn-link p-0 fw-bold text-decoration-none">')
                .append($('<i class="bi bi-pencil-square me-2" aria-hidden="true">'))
                .append($('<span>').text(decodificarTextoHTML(fila.numero)))
                .attr({
                    title: 'Abrir y editar la cuenta maestra',
                    'aria-label': 'Abrir y editar la cuenta maestra ' + decodificarTextoHTML(fila.numero)
                });

            botonCuenta.on('click', () => {
                retornoCuentasCm = true;
                $('#dlgCuentasDependenciaCtaMaestra')
                    .one('hidden.bs.modal', () => editarCuentaMaestraCat(fila.numero))
                    .modal('hide');
            });

            $('<td>').append(botonCuenta).appendTo(renglon);

            // 2. Unidad administrativa
            $('<td>').text(decodificarTextoHTML(fila.unidadAdministrativa) || 'No disponible').appendTo(renglon);

            // 3. Responsable
            $('<td>').text(fila.curpResponsable
                ? 'CURP: ' + decodificarTextoHTML(fila.curpResponsable)
                : 'No disponible').appendTo(renglon);

            // 4. Ubicación y referencia
            const partesUbicacion = [
                decodificarTextoHTML(fila.ubicacion),
                decodificarTextoHTML(fila.referencia)
            ].map(texto => (texto || '').trim()).filter(Boolean);
            const ubicacion = partesUbicacion
                .filter((texto, indice) => partesUbicacion.findIndex(
                    otro => otro.toLowerCase() === texto.toLowerCase()) === indice)
                .join(' - ');
            $('<td>').text(ubicacion || 'No disponible').appendTo(renglon);

            // 5. RFC del cliente
            $('<td>').text(decodificarTextoHTML(fila.rfc) || 'No disponible').appendTo(renglon);

            // 6 y 7. Cantidades de líneas telefónicas y de servicios especiales
            agregarCeldaConteosCm(renglon, dependencia, fila, 'lineas', [
                Number(fila.lineasVigentes) || 0,
                Number(fila.lineasHistoricas) || 0,
                Number(fila.lineasTotal) || 0
            ]);
            agregarCeldaConteosCm(renglon, dependencia, fila, 'servicios', [
                Number(fila.serviciosVigentes) || 0,
                Number(fila.serviciosHistoricos) || 0,
                Number(fila.serviciosTotal) || 0
            ]);
        }

        tablaCuentasDependenciaCtaMaestra = new DataTable('#tablaCuentasDependenciaCtaMaestra', opcionesTablaCm({
            columnDefs: [{targets: [5, 6], className: 'text-center'}]
        }));
        enlazarPaginadoSuperior(tablaCuentasDependenciaCtaMaestra, '#paginadoSuperiorCuentasCtaMaestra');

        mensaje.empty();

    } catch (error) {
        if (!solicitud.signal.aborted) {
            mensaje.text('No se pudieron cargar las cuentas maestras. ' + error.message);
        }
    }
}

// Celda con Vigentes / Históricos / Total. Cada cantidad mayor a cero abre la ventana 3.
function agregarCeldaConteosCm(renglon, dependencia, fila, tipo, valores) {
    const celda = $('<td class="text-center align-middle">')
        .attr('data-order', valores[2])
        .appendTo(renglon);

    const lista = $('<div class="d-flex flex-column gap-1 align-items-center">').appendTo(celda);
    const titulos = ['Vigentes', 'Históricos', 'Total'];

    valores.forEach((valor, indice) => {
        const grupo = $('<div class="d-flex align-items-center justify-content-between gap-2 conteo-cm">')
            .appendTo(lista);

        $('<small class="text-muted">').text(titulos[indice] + ':').appendTo(grupo);

        if (valor <= 0) {
            $('<span class="fw-bold text-secondary">').text('0').appendTo(grupo);
            return;
        }

        $('<button type="button" class="btn btn-link p-0 fw-bold">')
            .text(formatoResumenCuentaMaestra.format(valor))
            .on('click', () => {
                // La ventana 2 se oculta (sin perder su tabla) y se abre la 3
                $('#dlgCuentasDependenciaCtaMaestra')
                    .one('hidden.bs.modal', () => {
                        abrirDetalleResumenCuentaMaestra(dependencia, tipo, indice, fila.numero);
                    })
                    .modal('hide');
            })
            .appendTo(grupo);
    });
}

// ============================================================
// VENTANA 3: líneas telefónicas o servicios especiales de una cuenta
// tipo: 'lineas' | 'servicios'    estado: 0 vigentes, 1 históricos, 2 total
// ============================================================
function mostrarFichaDetalleCm(fila, configuracion, origen) {
    const datos = $('#datosFichaLineaCtaMaestra').empty();
    configuracion.ficha.forEach((titulo, indice) => {
        const valor = fila.datos[indice];
        $('<dt class="col-sm-5">').text(titulo).appendTo(datos);
        $('<dd class="col-sm-7">').text(valor == null || valor === '' ? '—' : valor).appendTo(datos);
    });

    $('#tituloFichaLineaCtaMaestra').text(configuracion.tituloFicha);

    const lista = $('#listaLineasCuentaMaestra');
    const ficha = $('#fichaLineaResumenCtaMaestra');
    lista.prop('hidden', true);
    ficha.prop('hidden', false);
    $('#tituloFichaLineaCtaMaestra').trigger('focus');

    $('#btnVolverLineasCtaMaestra').off('click.fichaLinea').on('click.fichaLinea', function () {
        ficha.prop('hidden', true);
        lista.prop('hidden', false);
        if (tablaDetalleResumenCtaMaestra) tablaDetalleResumenCtaMaestra.columns.adjust();
        origen.trigger('focus');
    });
}

// El ojito de una línea telefónica abre la misma ventana de la pantalla de líneas
// ("Editar Línea Telefónica"). Al cerrarla se regresa a la ventana 3.
function abrirLineaTelefonicaCm(fila) {
    navegandoDesdeDetalleCm = true;
    retornoLineaCm = true;
    $('#dlgLineasCuentaMaestra')
        .one('hidden.bs.modal', () => editarTelefono(fila.numero, fila.cuenta))
        .modal('hide');
}

async function abrirDetalleResumenCuentaMaestra(dependencia, tipo, estado, numCuentaMaestra) {
    const configuracion = configuracionDetalleCm[tipo];
    if (!configuracion) return;

    if (solicitudDetalleCuentaMaestra) solicitudDetalleCuentaMaestra.abort();
    const solicitud = new AbortController();
    solicitudDetalleCuentaMaestra = solicitud;

    ultimaConsultaDetalleCm = {dependencia, tipo, estado, numCuentaMaestra};

    const modal = $('#dlgLineasCuentaMaestra');
    const tabla = $('#tablaLineasCuentaMaestra');
    const mensaje = $('#estadoLineasCuentaMaestra').text('Cargando registros…');

    $('#fichaLineaResumenCtaMaestra').prop('hidden', true);
    $('#listaLineasCuentaMaestra').prop('hidden', false);
    $('#paginadoSuperiorLineasCtaMaestra').empty();
    destruirTablaCm('#tablaLineasCuentaMaestra');
    tablaDetalleResumenCtaMaestra = null;

    const filtro = {
        idEntePublico: dependencia.idDependencia,
        isVigente: estado !== 1,
        isHistorico: estado !== 0,
        numCuentaMaestra: numCuentaMaestra
    };

    $('#tituloLineasCuentaMaestra').text(configuracion.titulo);
    $('#dependenciaLineasCtaMaestra').text(decodificarTextoHTML(dependencia.dependencia));
    $('#numeroCuentaLineasCtaMaestra').text(numCuentaMaestra);
    $('#estatusLineasCtaMaestra').text(estadosResumenCuentaMaestra[estado]);

    modal.modal('show');

    try {
        const respuesta = await fetch(contexto + baseCtaMaestraCat + '/resumen/detalle/' + tipo, {
            method: 'POST',
            headers: headersCtaMaestraCat,
            body: JSON.stringify(filtro),
            signal: solicitud.signal
        });

        if (!respuesta.ok) throw new Error('HTTP ' + respuesta.status);

        const filas = await respuesta.json();
        if (solicitud.signal.aborted) return;

        const cabecera = $('<tr>').appendTo(tabla.find('thead'));
        [...configuracion.columnas, 'Acción'].forEach(titulo => {
            $('<th scope="col">').text(titulo).appendTo(cabecera);
        });

        for (const fila of filas) {
            const renglon = $('<tr>').appendTo(tabla.find('tbody'));

            configuracion.indices.forEach(indice => {
                const valor = fila.datos[indice];
                $('<td>').text(valor == null || valor === '' ? 'No disponible' : valor).appendTo(renglon);
            });

            const accion = $('<td class="text-center">').appendTo(renglon);
            // Las líneas telefónicas se pueden editar (lápiz); los servicios especiales solo se consultan (ojito)
            const esLinea = tipo === 'lineas';
            const boton = $('<button type="button" class="btn btn-success btn-sm">')
                .attr({
                    'aria-label': (esLinea ? 'Editar la línea ' : 'Ver datos de ') + fila.numero,
                    title: esLinea ? 'Editar línea telefónica' : 'Ver datos'
                })
                .append($('<i aria-hidden="true">').addClass(esLinea ? 'bi bi-pencil-square' : 'bi bi-eye'))
                .appendTo(accion);
            boton.on('click', () => {
                if (tipo === 'lineas') abrirLineaTelefonicaCm(fila);
                else mostrarFichaDetalleCm(fila, configuracion, boton);
            });
        }

        tablaDetalleResumenCtaMaestra = new DataTable('#tablaLineasCuentaMaestra', opcionesTablaCm({
            columnDefs: [{targets: -1, orderable: false, searchable: false}],
            language: {
                url: contexto + '/include/datatables/spanish.json',
                emptyTable: configuracion.vacio,
                zeroRecords: 'No se encontraron registros con ese dato'
            }
        }));
        enlazarPaginadoSuperior(tablaDetalleResumenCtaMaestra, '#paginadoSuperiorLineasCtaMaestra');

        mensaje.empty();
    } catch (error) {
        if (!solicitud.signal.aborted)
            mensaje.text('No se pudo cargar el detalle. ' + error.message);
    }
}

// ============================================================
// Regreso entre ventanas: al cerrar una se vuelve a la anterior
// ============================================================
$(function () {
    const ventanaCuentas = $('#dlgCuentasDependenciaCtaMaestra');
    const ventanaDetalle = $('#dlgLineasCuentaMaestra');
    const ventanaFormulario = $('#dlgModalFormCtaMaestra');

    // Ventana 3 -> vuelve a la ventana 2 (con su tabla, búsqueda y página como estaban)
    ventanaDetalle.on('hidden.bs.modal', function () {
        // Si solo se ocultó para abrir la ventana de una línea, no se regresa a la ventana 2
        if (navegandoDesdeDetalleCm) {
            navegandoDesdeDetalleCm = false;
            return;
        }
        if (solicitudDetalleCuentaMaestra) solicitudDetalleCuentaMaestra.abort();
        ventanaCuentas.modal('show');
    });

    ventanaCuentas.on('shown.bs.modal', function () {
        if (tablaCuentasDependenciaCtaMaestra) tablaCuentasDependenciaCtaMaestra.columns.adjust();
    });
    ventanaDetalle.on('shown.bs.modal', function () {
        if (tablaDetalleResumenCtaMaestra) tablaDetalleResumenCtaMaestra.columns.adjust();
    });

    // Información de la cuenta maestra (formulario) -> vuelve a la ventana 2
    $('#idBtnBuscarPersonaCtaMaestra').on('click', function () {
        buscandoPersonaCm = true;   // el formulario solo se oculta un momento
    });
    ventanaFormulario.on('shown.bs.modal', function () {
        buscandoPersonaCm = false;
    });
    ventanaFormulario.on('hidden.bs.modal', function () {
        if (buscandoPersonaCm || !retornoCuentasCm) return;
        retornoCuentasCm = false;
        ventanaCuentas.modal('show');

        // Si se guardó un cambio, la lista de la ventana 2 se vuelve a cargar
        if (cambiosPendientesCm && ultimaConsultaCuentasCm) {
            cambiosPendientesCm = false;
            cargarCuentasDependenciaCm(ultimaConsultaCuentasCm.dependencia, ultimaConsultaCuentasCm.estado);
        }
    });

    // Ventana de la línea telefónica -> vuelve a la ventana 3
    const ventanaLinea = $('#dlgModalFormCuentaMaestra');
    $('#idBtnBuscarUsuarioContacto').on('click', function () {
        buscandoContactoCm = true;   // la ventana de la línea solo se oculta un momento
    });
    ventanaLinea.on('shown.bs.modal', function () {
        buscandoContactoCm = false;
    });
    ventanaLinea.on('hidden.bs.modal', function () {
        if (buscandoContactoCm || !retornoLineaCm) return;
        retornoLineaCm = false;
        ventanaDetalle.modal('show');

        // Pudo guardarse un cambio: se vuelve a cargar la lista y la ventana 2 se refresca al regresar
        if (ultimaConsultaDetalleCm) {
            cambiosPendientesCm = true;
            const c = ultimaConsultaDetalleCm;
            abrirDetalleResumenCuentaMaestra(c.dependencia, c.tipo, c.estado, c.numCuentaMaestra);
        }
    });

    // Las dos búsquedas de personas comparten el nombre seleccionarUsuario (responsable de la
    // cuenta y usuario de contacto de la línea): según la ventana abierta se usa una u otra.
    const seleccionarUsuarioContactoLinea = window.seleccionarUsuario;
    window.seleccionarUsuario = function (idUsuario) {
        if ($('#dlgBuscarPersonaCtaMaestra').hasClass('show'))
            return seleccionarUsuarioResponsableCm(idUsuario);
        if (typeof seleccionarUsuarioContactoLinea === 'function')
            return seleccionarUsuarioContactoLinea(idUsuario);
    };
});
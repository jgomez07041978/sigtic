(function (window, $) {
    "use strict";

    const headersMiCr = {
        "X-CSRF-Token": $('input[name="_csrf"]').val() || "",
        "Content-type": "application/json; charset=UTF-8"
    };

    const contextoMiCr = (typeof window.contextoCr !== "undefined")
        ? window.contextoCr
        : (window.contexto || $("#contextSigtic").val() || "/sigtic");

    function detectarVistaMisCartas() {
        const ruta = (window.location && window.location.pathname ? window.location.pathname : "").toLowerCase();
        if (ruta.includes("miscartaresponsiva") || ruta.includes("mis-carta-responsiva")) {
            return true;
        }
        const tieneContadoresMisCartas = $("#totalMisCartas, #totalPorAceptar, #totalAceptadas, #totalConFirma").length > 0;
        const esVistaGeneral = $("#idEntePublicoSearch").length > 0 || ruta.endsWith("/carta-responsiva");
        return tieneContadoresMisCartas && !esVistaGeneral;
    }

    const esVistaMisCartas = detectarVistaMisCartas();
    const obtieneCartasResponsivasOriginal = window.obtieneCartasResponsivas;

    let idCartaResponsivaTemp = window.idCartaResponsivaTemp || null;
    let idEstatusCartaResponsivaTemp = window.idEstatusCartaResponsivaTemp || null;
    let idEstatusTemp = window.idEstatusTemp || null;
    let idSubTipoServicioTicTemp = window.idSubTipoServicioTicTemp || null;
    let idTipoServicioTicTemp = window.idTipoServicioTicTemp || null;
    let tableCartaResponsiva = window.tableCartaResponsiva || null;
    let tableCartaResponsivaDetalle = window.tableCartaResponsivaDetalle || null;
    let tableServicioDisponible = window.tableServicioDisponible || null;
    let tableCartaResponsivaSeguimiento = window.tableCartaResponsivaSeguimiento || null;

    function normalizarListaCartas(respJSON) {
        if (Array.isArray(respJSON)) return respJSON;
        if (respJSON && Array.isArray(respJSON.aaData)) return respJSON.aaData;
        if (respJSON && Array.isArray(respJSON.data)) return respJSON.data;
        if (respJSON && Array.isArray(respJSON.lista)) return respJSON.lista;
        return [];
    }

    function actualizarContadoresCartas(lista) {
        const total = lista.length;
        let porAceptar = 0;
        let aceptadas = 0;
        let conFirma = 0;

        lista.forEach(function (item) {
            if (!item || typeof item !== "object" || Array.isArray(item)) return;
            const idEstatus = item.estatusCartaResponsiva && item.estatusCartaResponsiva.idEstatusCartaResponsiva != null
                ? Number(item.estatusCartaResponsiva.idEstatusCartaResponsiva)
                : Number(item.idEstatusCartaResponsiva || 0);
            const acepto = String(item.acepto || "").toUpperCase();

            if (idEstatus === 8 || (acepto === "NO" && idEstatus !== 1 && idEstatus !== 10)) {
                porAceptar++;
            }
            if (acepto === "SI" || idEstatus === 9 || idEstatus === 11) {
                aceptadas++;
            }
            if (idEstatus === 11 || (item.fileRoute && String(item.fileRoute).trim() !== "") || (item.fileName && String(item.fileName).trim() !== "")) {
                conFirma++;
            }
        });

        const tarjetas = $(".card h3, .card h2, .card h4, [class*='metric'], [class*='stat'] h3, [class*='stat'] h2");
        if (tarjetas.length >= 4) {
            $(tarjetas[0]).text(total);$(tarjetas[1]).text(porAceptar);
            $(tarjetas[2]).text(aceptadas);$(tarjetas[3]).text(conFirma);
        }

        $("#totalMisCartas").text(total);
        $("#totalPorAceptar").text(porAceptar);
        $("#totalAceptadas").text(aceptadas);
        $("#totalConFirma").text(conFirma);
    }

    function construirFilasCartas(lista) {
        return lista.map(function (item) {
            if (Array.isArray(item)) return item;

            const idCr = item.idCartaResponsiva || "";
            const folio = item.folioCr || item.folio || "";
            const tipoServ = item.tipoServicio || (item.catSubtipoServiciosTic && item.catSubtipoServiciosTic.catTipoServiciosTic ? item.catSubtipoServiciosTic.catTipoServiciosTic.nombreTipoServicioTic : "");
            const subtipoServ = item.subtipoServicio || (item.catSubtipoServiciosTic ? item.catSubtipoServiciosTic.nombreSubtipoServicioTic : "");
            const responsable = item.nombreCompletoAcepto
                || (item.usuario ? item.usuario.nombreCompleto : "")
                || (item.catUsuarioEntePublico && item.catUsuarioEntePublico.catUsuario ? item.catUsuarioEntePublico.catUsuario.nombreCompleto : "")
                || "";
            const fechaReg = item.fechaRegistroText || item.fechaRegistro || "";
            const numServicios = item.numServicios != null ? item.numServicios : (Array.isArray(item.listaDetalle) ? item.listaDetalle.length : 0);
            const estatusSeg = item.estatusCartaResponsiva && item.estatusCartaResponsiva.descEstatusCartaResponsiva
                ? item.estatusCartaResponsiva.descEstatusCartaResponsiva
                : (item.estatusSeguimiento || "");
            const estatus = item.cveEstatus || "";
            const idEstatusCr = item.estatusCartaResponsiva && item.estatusCartaResponsiva.idEstatusCartaResponsiva != null
                ? item.estatusCartaResponsiva.idEstatusCartaResponsiva
                : (item.idEstatusCartaResponsiva || 0);

            const acciones = "<button type='button' class='btn btn-sm btn-outline-primary' onclick=\"obtieneCartasResponsivaDetalle(" + idCr + ", '" + String(folio).replace(/'/g, "\\'") + "', " + idEstatusCr + ")\">Detalle</button>";

            return [folio, tipoServ, subtipoServ, responsable, fechaReg, numServicios, estatusSeg, estatus, acciones];
        });
    }

    const obtieneMisCartasResponsivas = async () => {
        if (!esVistaMisCartas) return;

        const tablaSelector = $("#tableCartaResponsiva").length ? "#tableCartaResponsiva" : "table";
        const tieneTabla = $(tablaSelector).length > 0;

        try {
            const payload = {};
            if ($("#idEntePublicoSearch").length && $("#idEntePublicoSearch").val()) {
                payload.entePublico = { idEntePublico: $("#idEntePublicoSearch").val() };
            }

            const res = await fetch(contextoMiCr + '/api/cartaResponsiva/getMisCartaResponsiva', {
                method: "POST",
                body: JSON.stringify(payload),
                headers: headersMiCr
            });

            if (!res.ok) return;

            const respJSON = await res.json();
            const lista = normalizarListaCartas(respJSON);
            actualizarContadoresCartas(lista);

            if (tieneTabla && $.fn.DataTable) {
                const filas = construirFilasCartas(lista);
                if ($.fn.DataTable.isDataTable(tablaSelector)) {
                    const dt = $(tablaSelector).DataTable();
                    dt.clear();
                    dt.rows.add(filas);
                    dt.draw();
                } else {
                    tableCartaResponsiva = new DataTable(tablaSelector, {
                        data: filas,
                        responsive: true,
                        ordering: false,
                        language: { "url": contextoMiCr + '/include/datatables/spanish.json' }
                    });
                }
            }
        } catch (e) {
            // Evita romper la vista si algún campo de respuesta viene vacío
        }
    };

    const obtieneCartasResponsivas = function () {
        if (esVistaMisCartas) {
            return obtieneMisCartasResponsivas.apply(this, arguments);
        }
        if (typeof obtieneCartasResponsivasOriginal === "function") {
            return obtieneCartasResponsivasOriginal.apply(this, arguments);
        }
    };

    function obtenerSubtipoServicio(idTipoServicio) {
        if (idTipoServicio !== "") {
            fillSelectGet("/api/catalogo/tic/getCatSubtipoServiciosTic", "#idSubtipoServicioTic", "idSubtipoServicioTic", "nombreSubtipoServicioTic", idTipoServicio, null);
        } else {
            $("#idSubtipoServicioTic").empty();
            $("#idSubtipoServicioTic").append($('<option></option>').attr('value', '').text('Seleccione'));
        }
    }

    const inicializarDependenciasSaig = async () => {
        try {
            if (typeof onLoading === "function") onLoading(null);
            const res = await fetch(contextoMiCr + '/api/entePublico/listaCartaResponsiva', {
                method: "POST",
                headers: headersMiCr
            });
            const respJSON = await res.json();
            llenarCombo('#idEntePublicoSearch', 'idEntePublico', 'nombreEntePublicoConCve', respJSON);
            $("#idEntePublicoSearch").val(21);
            if (typeof obtieneCartasResponsivas === "function") obtieneCartasResponsivas();
            if (typeof offLoading === "function") offLoading(null);
        } catch (e) {
            if (typeof offLoading === "function") offLoading(null);
            Toast.fire({ icon: 'error', title: "Error al cargar los datos" });
        }
    };

    const inicializarDependenciasMiCr = async () => {
        try {
            if (typeof onLoading === "function") onLoading(null);
            const res = await fetch(contextoMiCr + '/api/entePublico/lista', {
                method: "POST",
                headers: headersMiCr
            });
            const respJSON = await res.json();
            llenarCombo('#idEnteseleccionado', 'idEntePublico', 'nombreEntePublicoConCve', respJSON);
            $("#idEnteseleccionado").val($("#idEntePublicoSession").val());
            getTablaCatUsuarios();
            if (typeof offLoading === "function") offLoading(null);
        } catch (e) {
            if (typeof offLoading === "function") offLoading(null);
            Toast.fire({ icon: 'error', title: "Error al cargar los datos" });
        }
    };

    function validarCamposNuevaCarta() {
        const tipoFirma = ($("#tipoFirmaCr").val() || "").trim();
        if (!tipoFirma) {
            Toast.fire({ icon: "warning", title: "Seleccione el tipo de firma (autógrafa o e.firma)" });
            return false;
        }
        return true;
    }

    const generarCartaResponsivaAsync = async () => {
        const tipoFirma = ($("#tipoFirmaCr").val() || "").trim();
        try {
            if (typeof onLoading === "function") onLoading(null);
            const res = await fetch(contextoMiCr + '/api/cartaResponsiva/guardarCartaResponsiva', {
                method: "POST",
                body: JSON.stringify({
                    entePublico: { idEntePublico: $("#idEntePublicoSearch").val() },
                    entePublicoResponsable: { idEntePublico: $("#idEntePublicoResponsable").val() },
                    catSubtipoServiciosTic: { idSubtipoServicioTic: $("#idSubtipoServicioTic").val() },
                    usuario: { idUsuario: $("#idUsuario").val() },
                    tipoFirma: tipoFirma,
                    notificacionEntrega: $("#notificacionEntrega").val()
                }),
                headers: headersMiCr
            });
            const respJSON = await res.json();
            if (typeof offLoading === "function") offLoading(null);
            if (res.ok) {
                Toast.fire({ icon: "success", title: "Carta Responsiva generada correctamente" });
                $('#dlgModalFormUsuarioCr').modal('hide');
                if (typeof obtieneCartasResponsivas === "function") obtieneCartasResponsivas();
            } else {
                Toast.fire({ icon: "error", title: respJSON.message });
            }
        } catch (e) {
            if (typeof offLoading === "function") offLoading(null);
            Toast.fire({ icon: "error", title: "Error al generar la carta responsiva" });
        }
    };

    function generarCartaResponsiva() {
        if (!validarCamposNuevaCarta()) return;
        if ($("#isAdministradorSigtic").val() === "true" \vert{}\vert{} $("#isRolEnlaceCartaResponsiva").val() === "true") {
            modalCatUsuarios();
            return;
        }
        Swal.fire({
            title: 'Carta Responsiva',
            text: '¿Estas seguro que deseas generar una carta responsiva?',
            icon: 'question',
            showCancelButton: true,
            confirmButtonColor: '#3085d6',
            cancelButtonColor: '#d33',
            confirmButtonText: 'Si',
            cancelButtonText: "No"
        }).then(function (result) {
            if (result.isConfirmed) generarCartaResponsivaAsync();
        });
    }

    function generarCartaResponsivaAdmin() {
        if (!validarCamposNuevaCarta()) return;
        if ($("#idUsuario").val() === "") {
            Toast.fire({ icon: "warning", title: "Seleccione el usuario" });
            return;
        }
        Swal.fire({
            title: 'Carta Responsiva',
            text: '¿Estas seguro que deseas generar una carta responsiva?',
            icon: 'question',
            showCancelButton: true,
            confirmButtonColor: '#3085d6',
            cancelButtonColor: '#d33',
            confirmButtonText: 'Si',
            cancelButtonText: "No"
        }).then(function (result) {
            if (result.isConfirmed) generarCartaResponsivaAsync();
        });
    }

    const getCartaResponsivaId = async (idCartaResponsiva) => {
        try {
            const res = await fetch(contextoMiCr + '/api/cartaResponsiva/getCartaResponsiva/' + idCartaResponsiva, {
                method: "GET",
                headers: headersMiCr
            });
            const respJSON = await res.json();
            if (res.ok) {
                idSubTipoServicioTicTemp = respJSON.catSubtipoServiciosTic.idSubtipoServicioTic;
                idTipoServicioTicTemp = respJSON.catSubtipoServiciosTic.catTipoServiciosTic.idTipoServicioTic;
                $("#idTipoServicioMd").val(respJSON.catSubtipoServiciosTic.catTipoServiciosTic.nombreTipoServicioTic);
                $("#idSubTipoServicioMd").val(respJSON.catSubtipoServiciosTic.nombreSubtipoServicioTic);
            } else {
                Toast.fire({ icon: "error", title: respJSON.message });
            }
        } catch (e) {
            Toast.fire({ icon: "error", title: "Error al consultar el detalle de la carta responsiva" });
        }
    };

    function obtieneCartasResponsivaDetalle(idCartaResponsiva, folio, idEstatusCartaResponsiva) {
        $("#idAddServicio").hide();
        if (idEstatusCartaResponsiva == 1 || idEstatusCartaResponsiva == 3) {
            $("#idAddServicio").show();
        }
        getCartaResponsivaId(idCartaResponsiva);
        $("#dlgModalCartaResponsiva").modal("show");
        $("#idFolioCr").text(folio);

        idCartaResponsivaTemp = idCartaResponsiva;
        idEstatusCartaResponsivaTemp = idEstatusCartaResponsiva;

        const formulario = { idCartaResponsiva: idCartaResponsiva };
        if (tableCartaResponsivaDetalle != null && $.fn.DataTable.isDataTable('#tableCartaResponsivaDetalle')) {
            tableCartaResponsivaDetalle.clear().destroy();
        }

        tableCartaResponsivaDetalle = new DataTable('#tableCartaResponsivaDetalle', {
            responsive: true,
            sPaginationType: "full_numbers",
            bDestroy: true,
            ordering: false,
            ajax: {
                url: contextoMiCr + '/api/cartaResponsiva/getCartaResponsivaDetalleMiCr',
                type: 'POST',
                dataType: 'json',
                contentType: "application/json; charset=utf-8",
                beforeSend: function (xhr) {
                    xhr.setRequestHeader('X-CSRF-Token', $('input[name="_csrf"]').val());
                },
                data: function (d) {
                    return JSON.stringify($.extend(formulario, d, {}));
                }
            },
            columnDefs: [
                { "targets": 2, "width": "90px", "className": "text-center" },
                { "targets": 3, "width": "90px", "className": "text-center" },
                { "targets": 4, "width": "70px", "className": "text-center" }
            ],
            bProcessing: true,
            bServerSide: false,
            language: { "url": contextoMiCr + '/include/datatables/spanish.json' },
            lengthChange: false,
            select: false
        });
    }

    function obtieneServiciosDisponibles() {
        $("#dlgModalAddServicio").modal("show");
        $("#idAddFolioCr").text($("#idFolioCr").text());

        const formulario = {
            idCartaResponsiva: idCartaResponsivaTemp,
            catSubtipoServiciosTic: { idSubtipoServicioTic: idSubTipoServicioTicTemp },
            idTipoServicio: idTipoServicioTicTemp
        };

        if (tableServicioDisponible != null && $.fn.DataTable.isDataTable('#tableServiciosDisponibles')) {
            tableServicioDisponible.clear().destroy();
        }

        tableServicioDisponible = new DataTable('#tableServiciosDisponibles', {
            responsive: true,
            sPaginationType: "full_numbers",
            bDestroy: true,
            ordering: false,
            ajax: {
                url: contextoMiCr + '/api/cartaResponsiva/getServiciosDisponibles',
                type: 'POST',
                dataType: 'json',
                contentType: "application/json; charset=utf-8",
                beforeSend: function (xhr) {
                    xhr.setRequestHeader('X-CSRF-Token', $('input[name="_csrf"]').val());
                },
                data: function (d) {
                    return JSON.stringify($.extend(formulario, d, {}));
                }
            },
            bProcessing: true,
            bServerSide: false,
            language: { "url": contextoMiCr + '/include/datatables/spanish.json' },
            lengthChange: false,
            select: false
        });
    }

    const addServicioCrAsync = async (idServicio, idCartaResponsiva) => {
        try {
            if (typeof onLoading === "function") onLoading(null);
            const res = await fetch(contextoMiCr + '/api/cartaResponsiva/addServicioCartaResponsiva', {
                method: "POST",
                body: JSON.stringify({
                    serviciosTic: { idServicioTic: idServicio },
                    cartaResponsiva: { idCartaResponsiva: idCartaResponsiva }
                }),
                headers: headersMiCr
            });
            const respJSON = await res.json();
            if (typeof offLoading === "function") offLoading(null);
            if (res.ok) {
                Toast.fire({ icon: "success", title: "Servicio agregado correctamente" });
                obtieneServiciosDisponibles();
                if (typeof obtieneCartasResponsivas === "function") obtieneCartasResponsivas();
                obtieneCartasResponsivaDetalle(idCartaResponsivaTemp, $("#idFolioCr").text(), idEstatusCartaResponsivaTemp);
            } else {
                Toast.fire({ icon: "error", title: respJSON.message });
            }
        } catch (e) {
            if (typeof offLoading === "function") offLoading(null);
            Toast.fire({ icon: "error", title: "Error al agregar el servicio" });
        }
    };

    function addServicioCr(idServicio, idCartaResponsiva) {
        Swal.fire({
            title: "Agregar Servicios",
            text: "¿Esta seguro que desea agregar el servicio?",
            icon: 'question',
            showCancelButton: true,
            confirmButtonColor: '#3085d6',
            cancelButtonColor: '#d33',
            confirmButtonText: 'Si',
            cancelButtonText: "No"
        }).then(function (result) {
            if (result.isConfirmed) addServicioCrAsync(idServicio, idCartaResponsiva);
        });
    }

    const eliminarServicioCartaResponsivaAsync = async (idCartaResponsivaDetalle) => {
        try {
            if (typeof onLoading === "function") onLoading(null);
            const res = await fetch(contextoMiCr + '/api/cartaResponsiva/deleteServicioCartaResponsiva', {
                method: "DELETE",
                body: JSON.stringify({ idCartaResponsivaDetalle: idCartaResponsivaDetalle }),
                headers: headersMiCr
            });
            const respJSON = await res.json();
            if (typeof offLoading === "function") offLoading(null);
            if (res.ok) {
                Toast.fire({ icon: "success", title: "Servicio eliminado correctamente" });
                if (typeof obtieneCartasResponsivas === "function") obtieneCartasResponsivas();
                obtieneCartasResponsivaDetalle(idCartaResponsivaTemp, $("#idFolioCr").text(), idEstatusCartaResponsivaTemp);
            } else {
                Toast.fire({ icon: "error", title: respJSON.message });
            }
        } catch (e) {
            if (typeof offLoading === "function") offLoading(null);
            Toast.fire({ icon: "error", title: "Error al eliminar el servicio" });
        }
    };

    function eliminarServicioCartaResponsiva(idCartaResponsivaDetalle) {
        Swal.fire({
            title: "Eliminar Servicios",
            text: "¿Esta seguro que desea elminar el servicio?",
            icon: 'question',
            showCancelButton: true,
            confirmButtonColor: '#3085d6',
            cancelButtonColor: '#d33',
            confirmButtonText: 'Si',
            cancelButtonText: "No"
        }).then(function (result) {
            if (result.isConfirmed) eliminarServicioCartaResponsivaAsync(idCartaResponsivaDetalle);
        });
    }

    function modalCatUsuarios() {
        $("#idUsuario").val("");
        $("#idEntePublicoResponsable").val("");
        $("#nombreUsuario").val("");
        $('#dlgModalCatUsuario').modal('show');
    }

    function getTablaCatUsuarios() {
        if (!document.getElementById('tableCatUsuario')) return;
        new DataTable('#tableCatUsuario', {
            sPaginationType: "full_numbers",
            bDestroy: true,
            ordering: false,
            bSort: false,
            ajax: {
                url: contextoMiCr + '/api/seguridad/tablaUsuariosDisponiblesPorEnte',
                type: 'POST',
                dataType: 'json',
                contentType: "application/json; charset=utf-8",
                beforeSend: function (xhr) {
                    xhr.setRequestHeader('X-CSRF-Token', $('input[name="_csrf"]').val());
                },
                data: function (d) {
                    return JSON.stringify($.extend({}, d, { idEntePublico: $("#idEnteseleccionado").val() }));
                }
            },
            bProcessing: true,
            bServerSide: false,
            language: { "url": contextoMiCr + '/include/datatables/spanish.json' },
            columnDefs: [
                { "targets": 1, "width": "70px", "className": "text-center" },
                { "targets": 3, "width": "40px", "className": "text-center" }
            ],
            lengthChange: false,
            select: false
        });
    }

    function seleccionarUsuario(idUsuario, curp, nombreCompleto, idEntePublicoResponsable) {
        $('#idUsuario').val(idUsuario);
        $('#idEntePublicoResponsable').val(idEntePublicoResponsable);
        $('#nombreUsuario').val(nombreCompleto);
        $('#dlgModalCatUsuario').modal('hide');
        $('#dlgModalFormUsuarioCr').modal('show');
        $("#nombreUsuario").removeClass("is-valid is-invalid");
    }

    function modalCatUsuarioSinReload() {
        $('#dlgModalCatUsuario').modal('show');
    }

    const actualizarCartaResponsivaAsync = async (idCartaResponsiva, idEstatusCartaResponsiva, msg) => {
        try {
            if (typeof onLoading === "function") onLoading(null);
            const res = await fetch(contextoMiCr + '/api/cartaResponsiva/actualizarCartaResponsiva', {
                method: "PUT",
                body: JSON.stringify({
                    idCartaResponsiva: idCartaResponsiva,
                    estatusCartaResponsiva: { idEstatusCartaResponsiva: idEstatusCartaResponsiva },
                    nota: $("#idNota").val()
                }),
                headers: headersMiCr
            });
            const respJSON = await res.json();
            if (typeof offLoading === "function") offLoading(null);
            if (res.ok) {
                Toast.fire({ icon: "success", title: msg });
                if (typeof obtieneCartasResponsivas === "function") obtieneCartasResponsivas();
                $("#idTitleCr").text("");
                $("#idTextBtEstatus").text("");
                idCartaResponsivaTemp = null;
                idEstatusTemp = null;
                $("#dlgModalSeguimientoCartaResponsiva").modal("hide");
            } else {
                Toast.fire({ icon: "error", title: respJSON.message });
            }
        } catch (e) {
            if (typeof offLoading === "function") offLoading(null);
            Toast.fire({ icon: "error", title: "Error al actualizar la carta responsiva" });
        }
    };

    function enviarCartaResponsiva(idCartaResponsiva) {
        Swal.fire({
            title: "Enviar Carta Responsiva",
            text: "¿Esta seguro que desea enviar la carta responsiva?",
            icon: 'question',
            showCancelButton: true,
            confirmButtonColor: '#3085d6',
            cancelButtonColor: '#d33',
            confirmButtonText: 'Si',
            cancelButtonText: "No"
        }).then(function (result) {
            if (result.isConfirmed) actualizarCartaResponsivaAsync(idCartaResponsiva, 2, "Carta Responsiva enviada correctamente");
        });
    }

    function confirmar() {
        const config = {
            3: ["Observar Carta Responsiva", "¿Esta seguro que desea observar la carta responsiva?", "Carta Responsiva observada correctamente", "Teclee la observación"],
            4: ["En validación Carta Responsiva", "¿Esta seguro que desea en validación la carta responsiva?", "Carta Responsiva cambio su estatus a en validacion", "Teclee la nota de en validación"],
            5: ["Validar Carta Responsiva", "¿Esta seguro que desea validar la carta responsiva?", "Carta Responsiva cambio su estatus a validado", "Teclee la nota para validar"],
            6: ["Autorizar Carta Responsiva", "¿Esta seguro que desea autorizar la carta responsiva?", "Carta Responsiva cambio su estatus a autorizado", "Teclee la nota para autorizar"],
            7: ["Finalizar Carta Responsiva", "¿Esta seguro que desea finalizar la carta responsiva?", "Carta Responsiva cambio su estatus a finalizado", "Teclee la nota para finalizar"]
        }[idEstatusTemp] || ["", "", "", ""];

        if ($("#idNota").val().trim() === "") {
            Toast.fire({ icon: "warning", title: config[3] });
            return;
        }
        Swal.fire({
            title: config[0],
            text: config[1],
            icon: 'question',
            showCancelButton: true,
            confirmButtonColor: '#3085d6',
            cancelButtonColor: '#d33',
            confirmButtonText: 'Si',
            cancelButtonText: "No"
        }).then(function (result) {
            if (result.isConfirmed) actualizarCartaResponsivaAsync(idCartaResponsivaTemp, idEstatusTemp, config[2]);
        });
    }

    function abrirModalSeguimientoAccion(idCartaResponsiva, estatus, titulo, etiqueta) {
        $("#idTitleCr").text(titulo);
        $("#idTextObservacion").text(etiqueta);
        $("#idTextBtE
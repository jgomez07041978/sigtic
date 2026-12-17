const contextoAceptar = (typeof contextoCr !== "undefined")
    ? contextoCr
    : (window.contexto || $("#contextSigtic").val() || "/sigtic");

const headersAceptarCr = {
    "X-CSRF-Token": $('input[name="_csrf"]').val() || "",
    "Content-type": "application/json; charset=UTF-8"
};

function obtenerMensajeError(error, fallback = "Ocurrió un error inesperado") {
    if (error && typeof error.message === "string" && error.message.trim() !== "") {
        return error.message;
    }
    return fallback;
}

$(document).ready(function () {
    const idCartaResponsiva = $("#idCartaResponsiva").val();

    $("#idAceptarCr").prop("checked", false);
    $("#idRechazarCr").prop("checked", false);
    $("#motivoRechazo").val("").hide();
    $("#motivoRechazoLabel").hide();

    if (idCartaResponsiva) {
        aceptarCartaResponsiva(idCartaResponsiva);
        obtieneCartasResponsivaDetalle(idCartaResponsiva);
    }

    $("#idAceptarCr").on("change", function () {
        if ($(this).is(":checked")) {
            $("#idRechazarCr").prop("checked", false);
            $("#motivoRechazo").val("").hide();
            $("#motivoRechazoLabel").hide();
        }
    });

    $("#idRechazarCr").on("change", function () {
        if ($(this).is(":checked")) {
            $("#idAceptarCr").prop("checked", false);
            $("#motivoRechazo").show();
            $("#motivoRechazoLabel").show();
        } else {
            $("#motivoRechazo").val("").hide();
            $("#motivoRechazoLabel").hide();
        }
    });
});

const aceptarCartaResponsiva = async (idCartaResponsiva) => {
    const options = {
        method: "GET",
        headers: headersAceptarCr
    };

    try {
        onLoading(null);
        const res = await fetch(`${contextoAceptar}/api/cartaResponsiva/asignarPlantillaCartaResponsivaId/${idCartaResponsiva}`, options);
        const respJSON = await res.json();

        if (res.ok) {
            idCartaResponsivaTemp = idCartaResponsiva;

            $("#idNombreReporte").html(`<h3><div class="text-center fw-bold">${respJSON.catPlantillaReporte?.nombreReporte || ""}</div></h3>`);
            $("#idTitleReporte").html(`<h3><div class="text-center fw-bold">${respJSON.catPlantillaReporte?.tituloReporte || ""}</div></h3>`);
            $("#fechaReporte").html(`<div class="text-end">Villahermosa, Tabasco a ${respJSON.fechaActualText || ""}.</div>`);
            $("#folioReporte").html(`<div class="text-start"><span class="fw-bold">Folio:</span>${respJSON.folioCr || ""}</div>`);
            $("#idCuerpoReporte").html(respJSON.plantillaReporteText || "");

            $("#idRechazarCr").prop("checked", false);
            $("#idAceptarCr").prop("checked", false);
            $("#motivoRechazo").val("").hide();
            $("#motivoRechazoLabel").hide();

            $("#dlgModalAceptarCr").modal("show");
        } else {
            Toast.fire({
                icon: "error",
                title: respJSON.message || "No se pudo cargar la carta responsiva"
            });
        }
    } catch (e) {
        Toast.fire({
            icon: "error",
            title: obtenerMensajeError(e, "Error al consultar la carta responsiva")
        });
    } finally {
        offLoading(null);
    }
};

function obtieneCartasResponsivaDetalle(idCartaResponsiva) {
    const formularioBase = {
        idCartaResponsiva: idCartaResponsiva
    };

    const csrfToken = $('input[name="_csrf"]').val();

    tableCartaResponsivaDetalle = new DataTable("#tableCartaResponsivaDetalle", {
        responsive: true,
        sPaginationType: "full_numbers",
        bDestroy: true,
        ordering: true,
        ajax: {
            url: `${contextoAceptar}/api/cartaResponsiva/getCartaResponsivaLotes`,
            type: "POST",
            dataType: "json",
            contentType: "application/json; charset=utf-8",
            beforeSend: function (xhr) {
                if (csrfToken) {
                    xhr.setRequestHeader("X-CSRF-Token", csrfToken);
                }
            },
            data: function (d) {
                return JSON.stringify($.extend({}, formularioBase, d));
            }
        },
        bProcessing: true,
        bServerSide: false,
        language: {
            url: `${contextoAceptar}/include/datatables/spanish.json`
        },
        lengthChange: false,
        select: false
    });
}

function confirmarCr() {
    const acepta = $("#idAceptarCr").is(":checked");
    const rechaza = $("#idRechazarCr").is(":checked");

    if (!acepta && !rechaza) {
        Toast.fire({
            icon: "warning",
            title: "Seleccione una de las dos opciones de confirmación"
        });
        return;
    }

    const titleSave = "Carta Responsiva";
    let msgSave = "¿Estás seguro que deseas aceptar la carta responsiva?";

    if (rechaza) {
        if ($("#motivoRechazo").val().trim() === "") {
            Toast.fire({
                icon: "warning",
                title: "Teclee el motivo de rechazo"
            });
            return;
        }
        msgSave = "¿Estás seguro que deseas rechazar la carta responsiva?";
    }

    Swal.fire({
        title: titleSave,
        text: msgSave,
        icon: "question",
        showCancelButton: true,
        confirmButtonColor: "#3085d6",
        cancelButtonColor: "#d33",
        confirmButtonText: "Si",
        cancelButtonText: "No"
    }).then(function (result) {
        if (result.isConfirmed) {
            confirmarCrAsync();
        }
    });
}

const confirmarCrAsync = async () => {
    const esRechazo = $("#idRechazarCr").is(":checked");
    const funcionConfirmar = esRechazo ? "rechazarCrFree" : "aceptarCrFree";
    const mensaje = esRechazo ? "Se realizó el rechazo correctamente" : "Se realizó la aceptación correctamente";

    const options = {
        method: "PUT",
        body: JSON.stringify({
            idCartaResponsiva: $("#idCartaResponsiva").val(),
            notaRechazo: $("#motivoRechazo").val().trim()
        }),
        headers: headersAceptarCr
    };

    try {
        onLoading(null);
        const res = await fetch(`${contextoAceptar}/api/cartaResponsiva/${funcionConfirmar}`, options);
        const respJSON = await res.json();

        if (res.ok) {
            $("#btnAceptar").hide();
            $("#rechazoText").hide();
            $("#aceptarText").hide();
            $("#motivoText").hide();

            Toast.fire({
                icon: "success",
                title: mensaje
            });

            setTimeout(() => {
                location.href = getAbsolutePath();
            }, 500);
        } else {
            Toast.fire({
                icon: "error",
                title: respJSON.message || "No se pudo procesar la confirmación"
            });
        }
    } catch (e) {
        Toast.fire({
            icon: "error",
            title: obtenerMensajeError(e, "Error al enviar la confirmación")
        });
    } finally {
        offLoading(null);
    }
};

function getAbsolutePath() {
    const loc = window.location;
    const pathName = loc.pathname.substring(0, loc.pathname.lastIndexOf("/") + 1);
    return loc.href.substring(0, loc.href.length - ((loc.pathname + loc.search + loc.hash).length - pathName.length));
}
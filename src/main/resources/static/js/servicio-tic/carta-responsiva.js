const contextoCr = $("#contextSigtic").val() || (typeof contexto !== "undefined" ? contexto : "/sigtic");
const isAdministradorCr = $("#isAdministradorCr").val() === "true";

const headers = {
    "X-CSRF-Token": $('input[name="_csrf"]').val() || "",
    "Content-type": "application/json; charset=UTF-8"
};

let tableCartaResponsiva = null;
let tableCartaResponsivaDetalle = null;
let tableCartaResponsivaSeguimiento = null;
let idCartaResponsivaTemp = null;
let idEstatusCartaResponsivaTemp = null;
let tableServicioDisponible = null;
let idEntePublicoSeleccionado = null;
let idEstatusTemp = null;

let idSubTipoServicioTicTemp = null;
let idTipoServicioTicTemp = null;

let refrescarDatosPlantilla = false;

function obtenerMensajeError(error, fallback = "Ocurrió un error inesperado") {
    if (error && typeof error.message === "string" && error.message.trim() !== "") {
        return error.message;
    }
    return fallback;
}

function getCsrfToken() {
    return $('input[name="_csrf"]').val() || "";
}

$(document).ready(function () {
    jQuery.event.special.mousewheel = {
        setup: function (_, ns, handle) {
            this.addEventListener("mousewheel", handle, { passive: true });
        }
    };

    $("#idEntePublicoSearch").select2({
        width: "100%",
        theme: "bootstrap-5",
        containerCssClass: "select2--large",
        selectionCssClass: "select2--large",
        dropdownCssClass: "select2--large"
    });

    $(".select2Se").select2({
        width: "100%",
        theme: "bootstrap-5",
        containerCssClass: "select2--large",
        selectionCssClass: "select2--large",
        dropdownCssClass: "select2--large",
        dropdownParent: $("#dlgModalCatUsuario")
    });

    $(".select2Se")
        .parent("div")
        .children("span")
        .children("span")
        .children("span")
        .css("height", " calc(3.5rem + 2px)");

    $(".select2Se")
        .parent("div")
        .children("span")
        .children("span")
        .children("span")
        .children("span")
        .css("margin-top", "18px");

    $(".select2Se")
        .parent("div")
        .find("label")
        .css("z-index", "1");

    $("#idEntePublicoSearch").on("change", function () {
        $("#idAlertReport").hide();
        obtieneCartasResponsivas();
    });

    $("#idEnteseleccionado").on("change", function () {
        idEntePublicoSeleccionado = $("#idEnteseleccionado").val();
        getTablaCatUsuarios();
    });

    inicializarDependencias();

    if (isAdministradorCr) {
        fillSelectGet("/api/catalogo/tic/getCatTipoServiciosTicCr", "#idTipoServicioTic", "idTipoServicioTic", "nombreTipoServicioTic", null, null);

        $("#idTipoServicioTic").on("change", function () {
            $("#idSubtipoServicioTic").val("");
            obtenerSubtipoServicio($("#idTipoServicioTic").val());
        });

        $("#idSubtipoServicioTic").on("change", function () {
            $("#idAlertReport").hide();
            plantillasConfiguradas();
        });

        $("#idFormGenerar").validate({
            ignore: "",
            rules: {
                idEntePublicoSearch: "required",
                idTipoServicioTic: "required",
                idSubtipoServicioTic: "required"
            },
            messages: {
                idEntePublicoSearch: "Campo requerido",
                idTipoServicioTic: "Campo requerido",
                idSubtipoServicioTic: "Campo requerido"
            },
            errorElement: "span",
            errorPlacement: function (error, element) {
                element.closest(".form-floating").append(error);
                error.addClass("invalid-feedback");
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

        $("#idFormGenerar").submit(function (e) {
            e.preventDefault();
            if ($("#idFormGenerar").valid()) {
                generarCartaResponsiva();
                return true;
            }
            return false;
        });
    }

    $("#estatusVig").change(function () {
        obtieneCartasResponsivas();
    });

    $("#estatusHis").change(function () {
        obtieneCartasResponsivas();
    });
});

function obtenerSubtipoServicio(idTipoServicio) {
    if (idTipoServicio !== "") {
        fillSelectGet("/api/catalogo/tic/getCatSubtipoServiciosTicCr", "#idSubtipoServicioTic", "idSubtipoServicioTic", "nombreSubtipoServicioTic", idTipoServicio, null);
    } else {
        $("#idSubtipoServicioTic").empty();
        const dropdown = $("#idSubtipoServicioTic");
        dropdown.append($("<option></option>").attr("value", "").text("Seleccione"));
    }
}

const inicializarDependencias = async () => {
    const options = {
        method: "POST",
        headers: {
            "X-CSRF-Token": getCsrfToken(),
            "Content-type": "application/json; charset=UTF-8"
        }
    };

    try {
        onLoading(null);
        const res = await fetch(`${contextoCr}/api/entePublico/listaEnteCr`, options);
        const respJSON = await res.json();

        llenarCombo("#idEntePublicoSearch", "idEntePublico", "nombreEntePublicoConCve", respJSON);
        llenarCombo("#idEnteseleccionado", "idEntePublico", "nombreEntePublicoConCve", respJSON);
        $("#idEntePublicoSearch").val($("#idEntePublicoSession").val());
        $("#idEntePublicoSearch").trigger("change");
        $("#idEnteseleccionado").val($("#idEntePublicoSession").val());
        getTablaCatUsuarios();
    } catch (e) {
        Toast.fire({
            icon: "error",
            title: obtenerMensajeError(e, "Error al cargar los datos")
        });
    } finally {
        offLoading(null);
    }
};

function obtieneCartasResponsivas() {
    let idEntePublico = $("#idEntePublicoSession").val() || null;

    if ($("#idEntePublicoSearch").val() != null && $("#idEntePublicoSearch").val() !== undefined && $("#idEntePublicoSearch").val() !== "") {
        idEntePublico = $("#idEntePublicoSearch").val();
    }

    const formularioBase = {
        entePublico: { idEntePublico: idEntePublico },
        isEstatusVig: $("#estatusVig").is(":checked"),
        isEstatusHis: $("#estatusHis").is(":checked")
    };

    tableCartaResponsiva = new DataTable("#tableCartaResponsiva", {
        responsive: true,
        sPaginationType: "full_numbers",
        bDestroy: true,
        ordering: false,
        autoWidth: false,
        columnDefs: [
            { targets: 0, width: "150px", className: "text-center" },
            { targets: 1, width: "180px", className: "text-left" },
            { targets: 2, width: "180px", className: "text-left" },
            { targets: 4, width: "100px", className: "text-center" },
            { targets: 5, width: "90px", className: "text-center" },
            { targets: 6, width: "90px", className: "text-center" },
            { targets: 7, width: "70px", className: "text-center" },
            { targets: 8, width: "130px", className: "text-center" }
        ],
        initComplete: function () {
            $('[data-bs-toggle="tooltip"]').tooltip();
        },
        ajax: {
            url: `${contextoCr}/api/cartaResponsiva/getCartaResponsiva`,
            type: "POST",
            dataType: "json",
            contentType: "application/json; charset=utf-8",
            beforeSend: function (xhr) {
                xhr.setRequestHeader("X-CSRF-Token", getCsrfToken());
            },
            data: function (d) {
                return JSON.stringify($.extend({}, formularioBase, d));
            }
        },
        bProcessing: true,
        bServerSide: false,
        language: {
            url: `${contextoCr}/include/datatables/spanish.json`
        },
        lengthChange: false,
        select: false
    });
}
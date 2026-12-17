const contextoDetalle = $("#contextSigtic").val() || (typeof contexto !== "undefined" ? contexto : "/sigtic");
let tableCartaResponsivaDetalleLotes = null;

$(document).ready(function () {
    const idInicial = $("#idCartaResponsiva").val();
    if (idInicial) {
        obtieneCartasResponsivaDetalleLotes(idInicial);
    }
});

function obtieneCartasResponsivaDetalleLotes(idCartaResponsiva) {
    if (!idCartaResponsiva) {
        return;
    }

    const paramsBase = {
        idCartaResponsiva: idCartaResponsiva
    };

    const csrfToken = $('input[name="_csrf"]').val() || "";

    tableCartaResponsivaDetalleLotes = new DataTable("#tableCartaResponsivaDetalle", {
        sPaginationType: "full_numbers",
        bDestroy: true,
        ordering: true,
        bProcessing: true,
        bServerSide: false,
        lengthChange: false,
        select: false,
        language: {
            url: `${contextoDetalle}/include/datatables/spanish.json`
        },
        ajax: {
            url: `${contextoDetalle}/api/cartaResponsiva/getCartaResponsivaLotes`,
            type: "POST",
            dataType: "json",
            contentType: "application/json; charset=utf-8",
            beforeSend: function (xhr) {
                if (csrfToken) {
                    xhr.setRequestHeader("X-CSRF-Token", csrfToken);
                }
            },
            data: function (d) {
                return JSON.stringify($.extend({}, paramsBase, d));
            }
        }
    });
}
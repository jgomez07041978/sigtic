const test = require("node:test");
const assert = require("node:assert/strict");
const ui = require("../../main/resources/static/js/directorio/directorio-publico.js");

function fixture(request, saved = () => {}) {
    const ids = ["Edit", "Form", "Value", "Save", "Cancel", "Status"];
    const nodes = {};
    for (const id of ids) nodes["directoryExtension" + id] = {
        events: {}, value: "", addEventListener(event, action) { this.events[event] = action; },
        focus() { this.focused = true; }
    };
    const doc = { getElementById: id => nodes[id],
        querySelector: selector => ({ content: selector.includes("token") ? "test-csrf" : "X-CSRF-TOKEN" }) };
    const editor = ui.extensionEditor(doc, "/sigtic", request, saved);
    return { editor, nodes, doc,
        submit: () => nodes.directoryExtensionForm.events.submit({ preventDefault() {} }),
        click: id => nodes["directoryExtension" + id].events.click() };
}

test("no crea editor ni envía solicitudes cuando no existe el botón autorizado", () => {
    assert.equal(ui.extensionEditor({ getElementById: () => null }, "", () => assert.fail()), null);
});

test("editar y cancelar conservan la extensión y cambiar contacto reinicia el formulario", () => {
    const f = fixture(() => assert.fail());
    const contact = { id: 12, extension: "001" };
    f.editor.open(contact);
    assert.equal(f.nodes.directoryExtensionForm.hidden, true);
    f.click("Edit");
    assert.equal(f.nodes.directoryExtensionValue.focused, true);
    f.nodes.directoryExtensionValue.value = "999";
    f.click("Cancel");
    assert.equal(contact.extension, "001");
    assert.equal(f.nodes.directoryExtensionValue.value, "001");
    assert.equal(f.nodes.directoryExtensionForm.hidden, true);
    f.editor.open({ id: 13, extension: null });
    assert.equal(f.nodes.directoryExtensionValue.value, "");
    assert.equal(f.nodes.directoryExtensionStatus.hidden, true);
});

test("guardar usa adscripción, PATCH y CSRF, impide duplicados y actualiza detalle", async () => {
    let resolve;
    const calls = [];
    const changed = [];
    const f = fixture((url, options) => {
        calls.push({ url, options });
        return new Promise(done => { resolve = done; });
    }, contact => changed.push(contact));
    const contact = { id: 12, idUsuario: 99, extension: "001" };
    f.editor.open(contact);
    f.click("Edit");
    f.nodes.directoryExtensionValue.value = "002";
    const pending = f.submit();
    assert.equal(f.editor.isSaving(), true);
    assert.equal(f.nodes.directoryExtensionSave.disabled, true);
    assert.equal(f.editor.open({ id: 13 }), false);
    f.click("Cancel");
    f.submit();
    await Promise.resolve();
    assert.equal(calls.length, 1);
    assert.equal(calls[0].url, "/sigtic/api/directorio/contactos/12/extension");
    assert.equal(calls[0].options.method, "PATCH");
    assert.equal(calls[0].options.credentials, "same-origin");
    assert.equal(calls[0].options.headers["X-CSRF-TOKEN"], "test-csrf");
    assert.deepEqual(JSON.parse(calls[0].options.body), { extension: "002" });
    resolve({ ok: true, json: () => Promise.resolve({ extension: "002" }) });
    await pending;
    assert.equal(contact.extension, "002");
    assert.deepEqual(changed, [contact]);
    assert.equal(f.editor.isSaving(), false);
    assert.equal(f.nodes.directoryExtensionSave.disabled, false);
    assert.equal(f.nodes.directoryExtensionForm.hidden, true);
    assert.equal(f.nodes.directoryExtensionStatus.textContent, "Extensión guardada.");
});

test("rechaza formato, longitud y ausencia de CSRF sin solicitar guardado", () => {
    const f = fixture(() => assert.fail());
    f.editor.open({ id: 12, extension: "001" });
    f.click("Edit");
    for (const value of ["abc", "12 3", "123456789012345678901", "<script>"]) {
        f.nodes.directoryExtensionValue.value = value;
        f.submit();
        assert.match(f.nodes.directoryExtensionStatus.textContent, /20 dígitos/);
    }
    f.nodes.directoryExtensionValue.value = "123";
    f.doc.querySelector = () => null;
    f.submit();
    assert.match(f.nodes.directoryExtensionStatus.textContent, /Recarga/);
});

test("no envía undefined ni otro identificador cuando falta el id del contrato público", () => {
    const f = fixture(() => assert.fail("No debe enviar una petición sin id válido"));
    for (const id of [undefined, null, "", 0, -1, "undefined", "abc"]) {
        f.editor.open({ id, idUsuarioEntePublico: 99, extension: "001" });
        f.click("Edit");
        f.nodes.directoryExtensionValue.value = "11111";
        f.submit();
        assert.match(f.nodes.directoryExtensionStatus.textContent, /identificar el contacto/);
        assert.equal(f.editor.isSaving(), false);
        assert.equal(f.nodes.directoryExtensionForm.hidden, false);
    }
});

test("errores y sesión expirada conservan el dato y permiten reintentar", async () => {
    for (const response of [{ ok: false, status: 403 }, { ok: false, status: 404 },
        { ok: false, status: 500 }, { ok: true, redirected: true }]) {
        const f = fixture(() => Promise.resolve(response), () => assert.fail());
        const contact = { id: 12, extension: "001" };
        f.editor.open(contact);
        f.click("Edit");
        f.nodes.directoryExtensionValue.value = "002";
        await f.submit();
        assert.equal(contact.extension, "001");
        assert.equal(f.nodes.directoryExtensionForm.hidden, false);
        assert.equal(f.nodes.directoryExtensionValue.value, "002");
        assert.match(f.nodes.directoryExtensionStatus.className, /text-danger/);
        assert.equal(f.editor.isSaving(), false);
        assert.equal(f.nodes.directoryExtensionCancel.disabled, false);
    }
});

test("puede quitar la extensión y maneja fallos de red", async () => {
    const contact = { id: 12, extension: "001" };
    const f = fixture(() => Promise.resolve({ ok: true, json: () => ({ extension: "" }) }));
    f.editor.open(contact);
    f.click("Edit");
    f.nodes.directoryExtensionValue.value = "";
    await f.submit();
    assert.equal(contact.extension, "");
    const failed = fixture(() => Promise.reject(new Error("Sin conexión")));
    failed.editor.open(contact);
    failed.click("Edit");
    await failed.submit();
    assert.equal(failed.nodes.directoryExtensionStatus.textContent, "Sin conexión");
    assert.equal(failed.editor.isSaving(), false);
});

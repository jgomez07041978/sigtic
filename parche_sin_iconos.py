import sys
F = "src/main/resources/static/js/servicio-tic/carta-responsiva.js"
s = open(F, encoding="utf-8", newline="").read()
reps = [
 ("const opcion = (valor, titulo, detalle, icono) =>", "const opcion = (valor, titulo, detalle) =>"),
 ("            '<span class=\"tipo-firma-icono\">' + icono + '</span>' +\n", ""),
 (', "&#9997;&#65039;")', ')'),
 (', "&#128273;")', ')'),
]
for a, b in reps:
    if s.count(a) != 1:
        print("ABORTADO (no se modifico nada): no encontre exactamente 1 vez:", a[:60]); sys.exit(1)
for a, b in reps:
    s = s.replace(a, b)
open(F, "w", encoding="utf-8", newline="").write(s)
print("OK")

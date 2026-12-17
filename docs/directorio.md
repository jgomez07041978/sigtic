# Organización del directorio

El directorio sigue el patrón de Catálogos: controlador, interfaz de servicio,
implementación y repositorio. Las vistas y las rutas públicas no dependen de
las implementaciones concretas.

## Flujo

`Vista / JavaScript → DirectorioPublicoRestController → interfaz de servicio → implementación → repositorio`

- `DirectorioController`: prepara la vista pública o autenticada, el menú y el
  enlace de regreso. No consulta ni modifica contactos.
- `DirectorioPublicoRestController`: recibe los filtros, valida los parámetros
  y devuelve contactos, opciones o archivos Excel.
- `DirectorioPublicoService`: define las operaciones de consulta.
- `DirectorioPublicoServiceImp`: coordina la consulta y prepara los combos.
- `DirectorioPublicoRepository`: contiene las consultas de contactos, el conteo
  de paginación y las opciones vigentes de entes y unidades.
- `DirectorioUsuariosExcelService` / `DirectorioUsuariosExcelServiceImp`:
  definen e implementan los Excel de usuarios por ente y por unidad exacta.
- `DirectorioUnidadesExcelService` / `DirectorioUnidadesExcelServiceImp`:
  definen e implementan el Excel de unidades con sus responsables.

## Funciones de consulta y combos

- `buscar(filtro)`: devuelve una página de contactos institucionales. Conserva
  el orden alfabético, la búsqueda por nombre y teléfono/extensión y los filtros
  de ente y unidad. Solo incluye registros vigentes.
- `comboEntePublico()`: convierte los entes vigentes a opciones `id` y `nombre`,
  ordenadas alfabéticamente.
- `comboUnidadAdministrativa()`: prepara las unidades vigentes con `id`,
  `nombre`, `idEntePublico`, `idPadre` y `clave`, necesarios para el árbol.
- `opciones()`: agrupa ambos combos bajo las claves `entes` y `unidades`, sin
  cambiar el contrato de `GET /api/directorio/opciones`.

El JavaScript existente filtra las unidades por el ente seleccionado, limpia
la unidad al cambiar de ente y habilita los botones de exportación. No utiliza
los endpoints privados de combos de Catálogos.

## Exportaciones

- `DirectorioUsuariosExcelService.exportar(idEntePublico)`: todos los contactos
  vigentes del ente, sin limitarse a la página visible.
- `DirectorioUsuariosExcelService.exportarUnidad(idEntePublico, idUnidadAdministrativa)`:
  todos los contactos vigentes de la unidad exacta, sin subunidades.
- `DirectorioUnidadesExcelService.exportar(idEntePublico)`: catálogo de unidades
  vigentes del ente y sus responsables.

Los servicios utilizan `catalogosTransactionManager` en modo de solo lectura.
Las consultas seleccionan información institucional; no se reutilizan los
formularios de edición ni los permisos administrativos de Catálogos.

## Edición de extensión

Solo una sesión autenticada con `ROLE_ADMIN_SIGTIC` ve «Editar extensión» en
el modal «Ver». `PATCH /api/directorio/contactos/{idUsuarioEntePublico}/extension`
recibe únicamente `{"extension":"00123"}`. El filtro de seguridad exige el rol,
el servicio vuelve a verificarlo y la petición requiere CSRF.

`DirectorioExtensionService` / `DirectorioExtensionServiceImp` utilizan una
transacción de escritura explícita con `catalogosTransactionManager`.
El repositorio actualiza solo `NUM_EXTENSION_INSTITUCIONAL` de esa adscripción,
sin guardar la entidad completa ni cambiar campos de auditoría u otros datos.
Solo permite contactos con adscripción, persona y ente vigentes, y unidad
vigente cuando existe. Un contacto inexistente o no vigente devuelve 404.
Las comprobaciones de vigencia y sus joins están dentro de una subconsulta,
para evitar joins en el `UPDATE` principal que Oracle no admite.
La prueba de regresión compila la consulta con los modelos reales y el dialecto
Oracle de Hibernate, y ejecuta el guardado inicial, edición, eliminación y
exclusión de históricos en H2 en memoria (dependencia solo de pruebas).
No requiere conexión ni escrituras en Oracle.

La validación adoptada admite de cero a 20 dígitos, conserva ceros iniciales
y permite quitar la extensión con una cadena vacía (NULL en Oracle).
El límite coincide con el filtro de extensión del directorio; el modelo y los
formularios anteriores no declaran un límite ni una regla de formato.
Guardar actualiza el detalle y vuelve a consultar la página con sus filtros;
Cancelar descarta el cambio. Durante el guardado no se puede cerrar el modal.

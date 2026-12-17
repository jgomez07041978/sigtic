package mx.gob.tabasco.cmaig.sigtic.sai.restController;

import java.util.List;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Arrays;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Map;
import mx.gob.tabasco.cmaig.sigtic.sai.model.*;
import mx.gob.tabasco.cmaig.sigtic.sai.service.CuentaMaestraCatalogoService;
import mx.gob.tabasco.cmaig.sigtic.sai.service.CuentaMaestraService;
import mx.gob.tabasco.cmaig.sigtic.sas.model.SegMenu;
import mx.gob.tabasco.cmaig.sigtic.sas.model.SegPerfilPrivilegio;
import mx.gob.tabasco.cmaig.sigtic.sas.security.UserDetailsSesion;
import mx.gob.tabasco.cmaig.sigtic.sas.service.SegPerfilPrivilegioService;
import net.minidev.json.JSONArray;
import net.minidev.json.JSONObject;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.HtmlUtils;

@RestController
@RequestMapping("/api/catalogo/tic/catCuentaMaestra")
public class CatCuentaMaestraRestController {

    private final CuentaMaestraCatalogoService cuentaMaestraCatalogoService;
    private final CuentaMaestraService cuentaMaestraService;
    private final SegPerfilPrivilegioService segPerfilPrivilegioService;

    public CatCuentaMaestraRestController(
            CuentaMaestraCatalogoService cuentaMaestraCatalogoService,
            SegPerfilPrivilegioService segPerfilPrivilegioService,
            CuentaMaestraService cuentaMaestraService) {
        this.cuentaMaestraCatalogoService = cuentaMaestraCatalogoService;
        this.cuentaMaestraService = cuentaMaestraService;
        this.segPerfilPrivilegioService = segPerfilPrivilegioService;
    }

    private SegPerfilPrivilegio getPrivilegios() {
        UserDetailsSesion usuario = (UserDetailsSesion)
                SecurityContextHolder.getContext()
                        .getAuthentication().getPrincipal();

        SegMenu menu = usuario.getListaMenu().stream()
                .filter(m -> "CUENTA_MAESTRA".equals(m.getCodigo()))
                .findFirst()
                .orElseThrow(() -> new NoSuchElementException("No tiene acceso al módulo"));

        SegPerfilPrivilegio permisos =
                segPerfilPrivilegioService.getPerfilPrivilegioMenu(
                        "SIGTIC", usuario.getUsername(), menu.getIdMenu());

        if (permisos == null)
            throw new NoSuchElementException("No tiene permisos en el módulo");

        return permisos;
    }

    private void exigir(boolean permitido) {
        if (!permitido)
            throw new NoSuchElementException("No tiene permiso para realizar esta acción");
    }

    private String texto(String valor) {
        return valor == null ? "" : HtmlUtils.htmlEscape(valor);
    }

    private String descripcionValidacion(String estado) {
        if (estado == null || estado.trim().isEmpty() || "C".equalsIgnoreCase(estado)) return "Captura";
        if ("E".equalsIgnoreCase(estado)) return "Enviado";
        if ("V".equalsIgnoreCase(estado)) return "Validado";
        if ("R".equalsIgnoreCase(estado)) return "Rechazado";
        return estado;
    }

    // Botón de acción de la tabla: llama a la función de JavaScript indicada con el número de cuenta
    private String botonAccion(String funcion, String numCuenta, String clase, String titulo, String icono) {
        // Serializa y escapa el argumento para el atributo HTML.
        String argumento = JSONArray.toJSONString(java.util.Collections.singletonList(numCuenta));
        argumento = argumento.substring(1, argumento.length() - 1);

        return "<button type=\"button\" class=\"btn " + clase + " btn-sm\" "
                + "title=\"" + titulo + "\" aria-label=\"" + titulo + "\" onclick=\""
                + HtmlUtils.htmlEscape(funcion + "(" + argumento + ")")
                + "\"><i class=\"bi " + icono + "\"></i></button>";
    }

    private String descripcionEstatus(String estatus) {
        if ("VIG".equals(estatus)) return "Vigente";
        if ("HIS".equals(estatus)) return "Histórico";
        if ("NOV".equals(estatus)) return "No vigente";
        return estatus;
    }

    @PostMapping("/tabla")
    public JSONObject getTabla(@RequestBody CuentaMaestraFiltro filtro) {
        SegPerfilPrivilegio permisos = getPrivilegios();
        exigir(Boolean.TRUE.equals(permisos.getConsultar()));

        JSONArray filas = new JSONArray();

        for (CatCuentaMaestra cuenta : cuentaMaestraCatalogoService.listar(filtro)) {
            JSONArray fila = new JSONArray();

            fila.add(texto(cuenta.getNumCuentaMaestra()));
            fila.add(texto(cuenta.getNombreClienteCuentaMaestra()));
            fila.add(texto(cuenta.getRfcClienteCuentaMaestra()));
            fila.add(cuenta.getEntePublico() == null ? ""
                    : texto(cuenta.getEntePublico().getNombreEntePublico()));
            fila.add(cuenta.getUnidadAdministrativa() == null ? ""
                    : texto(cuenta.getUnidadAdministrativa()
                    .getNombreUnidadAdministrativa()));

            String principal = cuenta.getEsCuentaMaestraPrincipal();
            fila.add("S".equals(principal) ? "Sí"
                    : ("X".equals(principal) ? "No" : ""));

            fila.add(texto(descripcionEstatus(cuenta.getCveEstatus())));

            fila.add(texto(descripcionValidacion(cuenta.getEstatusValidacion())));

            // Botones según el estado y el rol: editar, enviar, validar y rechazar
            String accion = "";
            boolean puedeEditarPerfil = Boolean.TRUE.equals(permisos.getEditar());
            if (puedeEditarPerfil && cuentaMaestraCatalogoService.puedeEditar(cuenta))
                accion += botonAccion("editarCuentaMaestraCat", cuenta.getNumCuentaMaestra(),
                        "btn-success", "Editar", "bi-pencil-square");
            if (puedeEditarPerfil && cuentaMaestraCatalogoService.puedeEnviar(cuenta))
                accion += botonAccion("enviarCuentaMaestraCat", cuenta.getNumCuentaMaestra(),
                        "btn-primary", "Enviar", "bi-send");
            if (puedeEditarPerfil && cuentaMaestraCatalogoService.puedeValidarRechazar(cuenta)) {
                accion += botonAccion("validarCuentaMaestraCat", cuenta.getNumCuentaMaestra(),
                        "btn-success", "Validar", "bi-check-circle");
                accion += botonAccion("rechazarCuentaMaestraCat", cuenta.getNumCuentaMaestra(),
                        "btn-danger", "Rechazar", "bi-x-circle");
            }
            accion = "<div class=\"btn-group\">" + accion + "</div>";

            fila.add(accion);
            filas.add(fila);
        }

        JSONObject respuesta = new JSONObject();
        respuesta.put("aaData", filas);
        respuesta.put("iTotalRecords", filas.size());
        respuesta.put("iTotalDisplayRecords", filas.size());
        return respuesta;
    }

    @GetMapping("/resumen")
    public List<CuentaMaestraResumen> resumen(
            @RequestParam(name = "idEntePublico", required = false) Long idEntePublico) {
        exigir(Boolean.TRUE.equals(getPrivilegios().getConsultar()));
        return cuentaMaestraCatalogoService.resumirPorDependencia(idEntePublico);
    }

    @PostMapping("/resumen/detalle/{tipo}")
    public List<Map<String, Object>> detalleResumen(
            @PathVariable("tipo") String tipo, @RequestBody CuentaMaestraFiltro filtro) {
        SegPerfilPrivilegio permisos = getPrivilegios();
        exigir(Boolean.TRUE.equals(permisos.getConsultar()));

        Long dependencia = filtro.getIdEntePublico();
        List<Map<String, Object>> detalle = new ArrayList<>();
        if ("cuentas".equals(tipo)) {
            for (CatCuentaMaestra cuenta : cuentaMaestraCatalogoService.listar(filtro)) {
                Long id = cuenta.getEntePublico() == null ? null : cuenta.getEntePublico().getIdEntePublico();
                if (!Objects.equals(dependencia, id))
                    continue;
                JSONObject fila = new JSONObject();
                fila.put("numero", cuenta.getNumCuentaMaestra());
                fila.put("datos", Arrays.asList(cuenta.getNumCuentaMaestra(),
                        cuenta.getNombreClienteCuentaMaestra(), cuenta.getRfcClienteCuentaMaestra(),
                        cuenta.getUnidadAdministrativa() == null ? "" :
                                cuenta.getUnidadAdministrativa().getNombreUnidadAdministrativa(),
                        descripcionEstatus(cuenta.getCveEstatus())));
                fila.put("editar", Boolean.TRUE.equals(permisos.getEditar()));
                detalle.add(fila);
            }
        } else if ("lineas".equals(tipo)) {
            UserDetailsSesion usuario = (UserDetailsSesion) SecurityContextHolder.getContext()
                    .getAuthentication().getPrincipal();
            boolean rolAdmin = usuario.getListaPerfil() != null && usuario.getListaPerfil().stream()
                    .anyMatch(p -> "ADMIN_SIGTIC".equalsIgnoreCase(p.getNombrePerfil()));
            boolean enlaceRestringido = !usuario.isAdministradorSigtic() && usuario.getListaPerfil() != null
                    && usuario.getListaPerfil().stream()
                    .anyMatch(p -> "ENLACE_TIC_CUENTA_MAESTRA".equalsIgnoreCase(p.getNombrePerfil()));
            for (NumTelefonoCuentaMaestra linea : cuentaMaestraService.obtenerTelefonosPorCuentaMaestra(filtro)) {
                if (filtro.getNumCuentaMaestra() != null
                        && !filtro.getNumCuentaMaestra().trim().isEmpty()) {

                    if (linea.getCatCuentaMaestra() == null
                            || !filtro.getNumCuentaMaestra().equals(
                            linea.getCatCuentaMaestra().getNumCuentaMaestra())) {
                        continue;
                    }
                }
                Long id = linea.getCatCuentaMaestra() == null
                        || linea.getCatCuentaMaestra().getEntePublico() == null
                        ? null
                        : linea.getCatCuentaMaestra().getEntePublico().getIdEntePublico();

                if (!Objects.equals(dependencia, id))
                    continue;
                String cuenta = linea.getCatCuentaMaestra() == null ? "" :
                        linea.getCatCuentaMaestra().getNumCuentaMaestra();
                String validacion = linea.getEstatusValidacion();
                JSONObject fila = new JSONObject();
                fila.put("numero", linea.getNumTelefono());
                fila.put("cuenta", cuenta);
                // Orden: telefono, cuenta, cliente, unidad, ubicacion, tipo de conexion, alta, baja, estatus, validacion
                fila.put("datos", Arrays.asList(linea.getNumTelefono(), cuenta,
                        linea.getCatCuentaMaestra() == null ? "" :
                                linea.getCatCuentaMaestra().getNombreClienteCuentaMaestra(),
                        linea.getUnidadAdministrativa() == null ? "" :
                                linea.getUnidadAdministrativa().getNombreUnidadAdministrativa(),
                        linea.getUbicacionUnidadAdmin() == null ? "" :
                                linea.getUbicacionUnidadAdmin().getDescUbicacion(),
                        linea.getCatTipoConexionLineaTelef() == null ? "" :
                                linea.getCatTipoConexionLineaTelef().getNombreTipoConexionLineaTelef(),
                        linea.getFechaAltaText(), linea.getFechaBajaText(), descripcionEstatus(linea.getCveEstatus()), validacion));
                fila.put("editar", Boolean.TRUE.equals(permisos.getEditar()) && !cuenta.isEmpty()
                        && ("C".equals(validacion) || "R".equals(validacion)
                        || (!enlaceRestringido && rolAdmin && ("E".equals(validacion) || "V".equals(validacion)))));
                detalle.add(fila);
            }
        } else if ("servicios".equals(tipo)) {
            boolean vigentes = Boolean.TRUE.equals(filtro.getIsVigente());
            boolean historicos = Boolean.TRUE.equals(filtro.getIsHistorico());
            String numCuenta = filtro.getNumCuentaMaestra();
            for (ServicioEspecial servicio : cuentaMaestraCatalogoService
                    .listarServiciosEspeciales(numCuenta, vigentes, historicos)) {
                CatCuentaMaestra cuenta = servicio.getCatCuentaMaestra();
                String lote = servicio.getNoLote() == null ? "" : servicio.getNoLote().toString();
                JSONObject fila = new JSONObject();
                fila.put("numero", lote);
                fila.put("cuenta", numCuenta);
                // Orden: lote, cuenta, cliente, unidad, ubicacion, periodo, partida, articulo, cantidad, total, estatus
                fila.put("datos", Arrays.asList(lote, numCuenta,
                        cuenta == null ? "" : cuenta.getNombreClienteCuentaMaestra(),
                        servicio.getUnidadAdministrativa() == null ? "" :
                                servicio.getUnidadAdministrativa().getNombreUnidadAdministrativa(),
                        cuenta == null || cuenta.getUbicacionUnidadAdmin() == null ? "" :
                                cuenta.getUbicacionUnidadAdmin().getDescUbicacion(),
                        servicio.getPeriodo() == null ? "" : servicio.getPeriodo().toString(),
                        servicio.getCvePartida(),
                        servicio.getCodigoEbs(),
                        servicio.getCantidad() == null ? "" : servicio.getCantidad().toString(),
                        servicio.getTotal() == null ? "" : servicio.getTotal().toPlainString(),
                        descripcionEstatus(servicio.getCveEstatus())));
                fila.put("editar", false);
                detalle.add(fila);
            }
        } else {
            throw new NoSuchElementException("Tipo de detalle inválido");
        }
        return detalle;
    }

    @PostMapping("/resumen/cuentas")
    public JSONObject resumenCuentasPorDependencia(
            @RequestParam(required = false) Long idEntePublico,
            @RequestParam(defaultValue = "false") boolean sinDependencia) {

        SegPerfilPrivilegio permisos = getPrivilegios();
        exigir(Boolean.TRUE.equals(permisos.getConsultar()));

        JSONArray filas = new JSONArray();

        // Servicios especiales por cuenta: [vigentes, historicos]. Sin registros quedan en cero.
        Map<String, long[]> serviciosPorCuenta = new HashMap<>();
        for (Object[] servicio : cuentaMaestraCatalogoService.contarServiciosEspecialesPorCuentaMaestra()) {
            if (servicio[0] == null)
                continue;
            long cantidad = servicio[2] == null ? 0L : ((Number) servicio[2]).longValue();
            long[] conteo = serviciosPorCuenta.computeIfAbsent(servicio[0].toString(), k -> new long[2]);
            if ("VIG".equals(servicio[1]))
                conteo[0] += cantidad;
            else
                conteo[1] += cantidad;
        }

        for (Object[] registro :
                cuentaMaestraCatalogoService.contarLineasPorCuentaMaestra(
                        idEntePublico, sinDependencia)) {

            String numeroCuenta = registro[0] == null
                    ? ""
                    : registro[0].toString();

            Long idDependencia = registro[1] == null
                    ? null
                    : ((Number) registro[1]).longValue();

            String estatus = registro[2] == null
                    ? ""
                    : registro[2].toString();

            Long lineasVigentes = registro[3] == null
                    ? 0L
                    : ((Number) registro[3]).longValue();

            Long lineasHistoricas = registro[4] == null
                    ? 0L
                    : ((Number) registro[4]).longValue();

            String unidadAdministrativa = registro[5] == null
                    ? ""
                    : registro[5].toString();

            String domicilio = registro[6] == null
                    ? ""
                    : registro[6].toString();

            String ubicacion = registro[7] == null
                    ? ""
                    : registro[7].toString();

            String referencia = registro[8] == null
                    ? ""
                    : registro[8].toString();

            String curpResponsable = registro[9] == null
                    ? ""
                    : registro[9].toString();

            String rfcCliente = registro.length > 10 && registro[10] != null
                    ? registro[10].toString()
                    : "";

            long[] servicios = serviciosPorCuenta.getOrDefault(numeroCuenta, new long[2]);
            JSONObject fila = new JSONObject();
            fila.put("numero", texto(numeroCuenta));
            fila.put("idDependencia", idDependencia);
            fila.put("estatus", estatus);
            fila.put("lineasVigentes", lineasVigentes);
            fila.put("lineasHistoricas", lineasHistoricas);
            fila.put("lineasTotal", lineasVigentes + lineasHistoricas);
            fila.put("unidadAdministrativa", texto(unidadAdministrativa));
            fila.put("domicilio", texto(domicilio));
            fila.put("ubicacion", texto(ubicacion));
            fila.put("referencia", texto(referencia));
            fila.put("curpResponsable", texto(curpResponsable));
            fila.put("rfc", texto(rfcCliente));
            fila.put("serviciosVigentes", servicios[0]);
            fila.put("serviciosHistoricos", servicios[1]);
            fila.put("serviciosTotal", servicios[0] + servicios[1]);

            filas.add(fila);
        }

        JSONObject respuesta = new JSONObject();
        respuesta.put("aaData", filas);
        respuesta.put("iTotalRecords", filas.size());
        respuesta.put("iTotalDisplayRecords", filas.size());

        return respuesta;
    }
    /**
     * Dependencias que puede usar el usuario en esta pantalla, con su nombre.
     * Administrador SIGTIC: {"administrador": true}. Los demas usuarios: solo sus dependencias asignadas.
     */
    @GetMapping("/entesPermitidos")
    public JSONObject entesPermitidos() {
        exigir(Boolean.TRUE.equals(getPrivilegios().getConsultar()));

        List<EntePublico> permitidos = cuentaMaestraCatalogoService.obtenerEntesUsuario();

        JSONObject respuesta = new JSONObject();
        respuesta.put("administrador", permitidos == null);

        JSONArray entes = new JSONArray();
        if (permitidos != null) {
            for (EntePublico ente : permitidos) {
                JSONObject fila = new JSONObject();
                fila.put("idEntePublico", ente.getIdEntePublico());
                fila.put("nombreEntePublico", ente.getNombreEntePublico());
                entes.add(fila);
            }
        }
        respuesta.put("entes", entes);
        return respuesta;
    }

    @PostMapping("/enviar/{numCuenta}")
    public CatCuentaMaestra enviar(@PathVariable("numCuenta") String numCuenta) {
        exigir(Boolean.TRUE.equals(getPrivilegios().getEditar()));
        return cuentaMaestraCatalogoService.enviar(numCuenta);
    }

    @PostMapping("/validar/{numCuenta}")
    public CatCuentaMaestra validar(@PathVariable("numCuenta") String numCuenta) {
        exigir(Boolean.TRUE.equals(getPrivilegios().getEditar()));
        return cuentaMaestraCatalogoService.validar(numCuenta);
    }

    @PostMapping("/rechazar/{numCuenta}")
    public CatCuentaMaestra rechazar(@PathVariable("numCuenta") String numCuenta) {
        exigir(Boolean.TRUE.equals(getPrivilegios().getEditar()));
        return cuentaMaestraCatalogoService.rechazar(numCuenta);
    }

    @GetMapping("/get/{numCuenta}")
    public CatCuentaMaestra obtener(
            @PathVariable("numCuenta") String numCuenta) {
        exigir(Boolean.TRUE.equals(getPrivilegios().getConsultar()));
        return cuentaMaestraCatalogoService.obtener(numCuenta);
    }

    @PostMapping("/guardar")
    public CatCuentaMaestra guardar(
            @RequestBody GuardarCuentaMaestraRequest request) {
        SegPerfilPrivilegio permisos = getPrivilegios();

        if ("Nuevo".equalsIgnoreCase(request.getOpcion())) {
            exigir(Boolean.TRUE.equals(permisos.getAgregar()));
        } else if ("Editar".equalsIgnoreCase(request.getOpcion())) {
            exigir(Boolean.TRUE.equals(permisos.getEditar()));
        } else {
            throw new NoSuchElementException("La opción debe ser Nuevo o Editar");
        }

        return cuentaMaestraCatalogoService.guardar(request);
    }
}
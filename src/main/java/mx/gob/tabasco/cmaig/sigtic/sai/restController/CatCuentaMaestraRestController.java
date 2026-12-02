package mx.gob.tabasco.cmaig.sigtic.sai.restController;

import java.util.List;
import java.util.ArrayList;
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

            String accion = "";
            if (Boolean.TRUE.equals(permisos.getEditar())) {
                // Serializa y escapa el argumento para el atributo HTML.
                String argumento = JSONArray.toJSONString(
                        java.util.Collections.singletonList(
                                cuenta.getNumCuentaMaestra()));
                argumento = argumento.substring(1, argumento.length() - 1);

                accion = "<button type=\"button\" "
                        + "class=\"btn btn-success btn-sm\" "
                        + "title=\"Editar\" onclick=\""
                        + HtmlUtils.htmlEscape(
                        "editarCuentaMaestraCat(" + argumento + ")")
                        + "\"><i class=\"bi bi-pencil-square\"></i></button>";
            }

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
            for (NumTelefonoCuentaMaestra linea : cuentaMaestraService.obtenerTelefonos(filtro)) {
                Long id = linea.getEntePublico() == null ? null : linea.getEntePublico().getIdEntePublico();
                if (!Objects.equals(dependencia, id))
                    continue;
                String cuenta = linea.getCatCuentaMaestra() == null ? "" :
                        linea.getCatCuentaMaestra().getNumCuentaMaestra();
                String validacion = linea.getEstatusValidacion();
                JSONObject fila = new JSONObject();
                fila.put("numero", linea.getNumTelefono());
                fila.put("cuenta", cuenta);
                fila.put("datos", Arrays.asList(linea.getNumTelefono(), cuenta,
                        linea.getUnidadAdministrativa() == null ? "" :
                                linea.getUnidadAdministrativa().getNombreUnidadAdministrativa(),
                        linea.getCatTipoConexionLineaTelef() == null ? "" :
                                linea.getCatTipoConexionLineaTelef().getNombreTipoConexionLineaTelef(),
                        linea.getFechaAltaText(), linea.getFechaBajaText(), descripcionEstatus(linea.getCveEstatus()), validacion));
                fila.put("editar", Boolean.TRUE.equals(permisos.getEditar()) && !cuenta.isEmpty()
                        && ("C".equals(validacion) || "R".equals(validacion)
                        || (!enlaceRestringido && rolAdmin && ("E".equals(validacion) || "V".equals(validacion)))));
                detalle.add(fila);
            }
        } else {
            throw new NoSuchElementException("Tipo de detalle inválido");
        }
        return detalle;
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
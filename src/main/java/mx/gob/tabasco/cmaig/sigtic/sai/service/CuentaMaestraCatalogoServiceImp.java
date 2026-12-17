package mx.gob.tabasco.cmaig.sigtic.sai.service;

import mx.gob.tabasco.cmaig.sigtic.sai.repository.CuentaMaestraResumenRepository;
import mx.gob.tabasco.cmaig.sigtic.sac.service.EntePublicoService;
import mx.gob.tabasco.cmaig.sigtic.sai.model.CatCuentaMaestra;
import mx.gob.tabasco.cmaig.sigtic.sai.model.CuentaMaestraFiltro;
import mx.gob.tabasco.cmaig.sigtic.sai.model.CuentaMaestraResumen;
import mx.gob.tabasco.cmaig.sigtic.sai.model.EntePublico;
import mx.gob.tabasco.cmaig.sigtic.sai.model.GuardarCuentaMaestraRequest;
import mx.gob.tabasco.cmaig.sigtic.sai.model.ServicioEspecial;
import mx.gob.tabasco.cmaig.sigtic.sai.model.UbicacionUnidadAdmin;
import mx.gob.tabasco.cmaig.sigtic.sai.model.UnidadAdministrativa;
import mx.gob.tabasco.cmaig.sigtic.sai.repository.CatCuentaMaestraRepository;
import mx.gob.tabasco.cmaig.sigtic.sai.repository.EntePublicoRepository;
import mx.gob.tabasco.cmaig.sigtic.sai.repository.ServicioEspecialRepository;
import mx.gob.tabasco.cmaig.sigtic.sai.repository.UbicacionUnidadAdminSaiRepository;
import mx.gob.tabasco.cmaig.sigtic.sai.repository.UnidadAdministrativaRepository;
import mx.gob.tabasco.cmaig.sigtic.sas.security.UserDetailsSesion;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataAccessException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Collectors;


@Service
public class CuentaMaestraCatalogoServiceImp implements CuentaMaestraCatalogoService {

    private static final Pattern PATRON_NUM_CUENTA = Pattern.compile("^[A-Za-z0-9._-]+$");
    private static final Pattern PATRON_RFC = Pattern.compile("^[A-ZÑ&]{3,4}[0-9]{6}[A-Z0-9]{3}$");

    @Autowired
    private CatCuentaMaestraRepository catCuentaMaestraRepository;

    @Autowired
    private EntePublicoService entePublicoService;

    @Autowired
    @Qualifier("entePublicoRepositorySai")
    private EntePublicoRepository entePublicoRepositorySai;

    @Autowired
    @Qualifier("unidadAdministrativaRepositorySai")
    private UnidadAdministrativaRepository unidadAdministrativaRepository;

    @Autowired
    private UbicacionUnidadAdminSaiRepository ubicacionUnidadAdminSaiRepository;

    @Autowired
    private CuentaMaestraResumenRepository resumenRepository;

    @Autowired
    private ServicioEspecialRepository servicioEspecialRepository;

    private UserDetailsSesion usuarioActual() {
        return (UserDetailsSesion) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
    }

    /** Ids de los entes que el usuario puede ver. Null significa "todos" (administrador). */
    private List<Long> entesPermitidos(UserDetailsSesion authUser) {
        if (authUser.isAdministradorSigtic())
            return null;
        return entePublicoService.getEntesPublicos(authUser.getUsername()).stream()
                .map(mx.gob.tabasco.cmaig.sigtic.sac.model.EntePublico::getIdEntePublico)
                .collect(Collectors.toList());
    }

    private List<String> resolverListaEstatus(CuentaMaestraFiltro filtro) {
        List<String> lista = new ArrayList<>();
        if (Boolean.TRUE.equals(filtro.getIsVigente()))
            lista.add("VIG");
        if (Boolean.TRUE.equals(filtro.getIsHistorico())) {
            lista.add("HIS");
            lista.add("NOV");
        }
        if (lista.isEmpty()) {
            lista.add("VIG");
            lista.add("HIS");
            lista.add("NOV");
        }
        return lista;
    }

    @Override
    public List<CatCuentaMaestra> listar(CuentaMaestraFiltro filtro) {
        if (filtro == null)
            throw new NoSuchElementException("No se recibieron los filtros");
        List<String> estatus = resolverListaEstatus(filtro);
        List<Long> permitidos = entesPermitidos(usuarioActual());
        Long idEnte = filtro.getIdEntePublico();
        if (permitidos == null) {
            if (idEnte == null)
                return catCuentaMaestraRepository.buscarPorEstatus(estatus);
            return catCuentaMaestraRepository.buscarPorEntesYEstatus(
                    Collections.singletonList(idEnte), estatus);
        }
        if (permitidos.isEmpty())
            return new ArrayList<>();
        if (idEnte != null) {
            if (!permitidos.contains(idEnte))
                throw new NoSuchElementException("No tiene permiso para consultar esa Dependencia");
            return catCuentaMaestraRepository.buscarPorEntesYEstatus(
                    Collections.singletonList(idEnte), estatus);
        }
        return catCuentaMaestraRepository.buscarPorEntesYEstatus(permitidos, estatus);
    }

    @Override
    public List<CuentaMaestraResumen> resumirPorDependencia(Long idEntePublico) {
        List<Long> permitidos = entesPermitidos(usuarioActual());
        List<CuentaMaestraResumen> resultado = new ArrayList<>();

        if (permitidos != null && permitidos.isEmpty())
            return resultado;

        for (Object[] fila : resumenRepository.contarPorDependencia()) {
            Long id = fila[0] == null ? null : ((Number) fila[0]).longValue();
            if (permitidos != null && (id == null || !permitidos.contains(id)))
                continue;
            if (idEntePublico != null && !idEntePublico.equals(id))
                continue;

            CuentaMaestraResumen resumen = new CuentaMaestraResumen();
            resumen.setIdDependencia(id);
            resumen.setDependencia(fila[1] == null ? null : fila[1].toString());
            resumen.setCuentasVigentes(((Number) fila[2]).longValue());
            resumen.setCuentasHistoricas(((Number) fila[3]).longValue());
            resumen.setLineasVigentes(((Number) fila[4]).longValue());
            resumen.setLineasHistoricas(((Number) fila[5]).longValue());
            resumen.setClaveEnte(fila[6] == null ? null : fila[6].toString());
            resumen.setNombreAbreviadoEnte(fila[7] == null ? null : fila[7].toString());
            // serviciosEspeciales queda en null: todavía no se cuenta
            resultado.add(resumen);
        }

        List<Long> ids = resultado.stream()
                .map(CuentaMaestraResumen::getIdDependencia)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());

        Map<Long, Object[]> clasificaciones = new LinkedHashMap<>();
        // Oracle limita a mil valores cada cláusula IN.
        for (int inicio = 0; inicio < ids.size(); inicio += 1000) {
            for (Object[] clasificacion : resumenRepository.consultarClasificacion(
                    ids.subList(inicio, Math.min(inicio + 1000, ids.size())))) {
                clasificaciones.put(((Number) clasificacion[0]).longValue(), clasificacion);
            }
        }

        for (CuentaMaestraResumen resumen : resultado) {
            Object[] clasificacion = clasificaciones.get(resumen.getIdDependencia());
            if (clasificacion != null) {
                resumen.setGrupoEnte(clasificacion[1] == null ? null : clasificacion[1].toString());
                resumen.setTipoEnte(clasificacion[2] == null ? null : clasificacion[2].toString());
            }
        }

        return resultado;
    }




    @Override
    public List<Object[]> contarLineasPorCuentaMaestra(
            Long idEntePublico,
            boolean sinDependencia) {

        List<Long> permitidos = entesPermitidos(usuarioActual());

        if (permitidos != null && permitidos.isEmpty()) {
            return new ArrayList<>();
        }

        // Las cuentas sin dependencia solo pueden consultarlas
        // los administradores de SIGTIC.
        if (sinDependencia && permitidos != null) {
            throw new NoSuchElementException(
                    "No tiene permiso para consultar cuentas sin dependencia asignada");
        }

        // Validar el acceso a la dependencia solicitada.
        if (!sinDependencia && permitidos != null
                && idEntePublico != null
                && !permitidos.contains(idEntePublico)) {
            throw new NoSuchElementException(
                    "No tiene permiso para consultar esa Dependencia");
        }

        List<Object[]> filas =
                resumenRepository.contarLineasPorCuentaMaestra();

        List<Object[]> resultado = new ArrayList<>();

        for (Object[] fila : filas) {

            Long idDependencia = fila[1] == null
                    ? null
                    : ((Number) fila[1]).longValue();

            // Consultar exclusivamente cuentas sin dependencia.
            if (sinDependencia) {
                if (idDependencia != null) {
                    continue;
                }
            } else {
                // Respetar las dependencias autorizadas.
                if (permitidos != null
                        && (idDependencia == null
                        || !permitidos.contains(idDependencia))) {
                    continue;
                }

                // Aplicar el filtro de dependencia seleccionada.
                if (idEntePublico != null
                        && !idEntePublico.equals(idDependencia)) {
                    continue;
                }
            }

            resultado.add(fila);
        }

        return resultado;
    }

    @Override
    public CatCuentaMaestra guardar(GuardarCuentaMaestraRequest request) {

        UserDetailsSesion authUser = usuarioActual();

        if (request == null || request.getCuentaMaestra() == null)
            throw new NoSuchElementException("No se recibieron los datos de la cuenta maestra");

        CatCuentaMaestra datos = request.getCuentaMaestra();
        String opcion = limpiar(request.getOpcion());
        if (!"Nuevo".equalsIgnoreCase(opcion) && !"Editar".equalsIgnoreCase(opcion))
            throw new NoSuchElementException("La opción debe ser Nuevo o Editar");
        boolean esNuevo = "Nuevo".equalsIgnoreCase(opcion);

        //  Limpieza de espacios
        String numCuenta = limpiar(datos.getNumCuentaMaestra());
        String cveCliente = limpiar(datos.getCveClienteCuentaMaestra());
        String nombreCliente = limpiar(datos.getNombreClienteCuentaMaestra());
        String atencion = limpiar(datos.getAtencionClienteCuentaMaestra());
        String area = limpiar(datos.getAreaClienteCuentaMaestra());
        String domicilio = limpiar(datos.getDomicilioClienteCuentaMaestra());
        String rfc = limpiar(datos.getRfcClienteCuentaMaestra());
        String cuentaPrincipal = limpiar(datos.getCuentaMaestraPrincipal());
        String descripcion = limpiar(datos.getDescCuentaMaestra());
        String esPrincipal = limpiar(datos.getEsCuentaMaestraPrincipal());
        String estatus = limpiar(datos.getCveEstatus());
        String curp = limpiar(datos.getCurpResponsableCuentaMaestra());

        if (curp == null)
            throw new NoSuchElementException(
                    "Debe seleccionar a la persona cliente");

        curp = curp.toUpperCase(Locale.ROOT);

        if (!curp.matches("[A-Z0-9]{18}"))
            throw new NoSuchElementException(
                    "La CURP debe contener 18 letras y números");

        if (rfc != null)
            rfc = rfc.toUpperCase(Locale.ROOT);

        // ---- Obligatorios ----
        if (numCuenta == null)
            throw new NoSuchElementException("El campo Número de cuenta maestra es obligatorio");
        if (nombreCliente == null)
            throw new NoSuchElementException("El campo Nombre del cliente es obligatorio");
        if (datos.getEntePublico() == null || datos.getEntePublico().getIdEntePublico() == null)
            throw new NoSuchElementException("El campo Dependencia es obligatorio");
        if (datos.getUnidadAdministrativa() == null || datos.getUnidadAdministrativa().getIdUnidadAdministrativa() == null)
            throw new NoSuchElementException("El campo Unidad Administrativa es obligatorio");

        // ---- Largos (los mismos límites de las columnas de la tabla) ----
        validarLargo(numCuenta, 30, "Número de cuenta maestra");
        validarLargo(cveCliente, 30, "Clave del cliente");
        validarLargo(nombreCliente, 100, "Nombre del cliente");
        validarLargo(atencion, 100, "Atención");
        validarLargo(area, 100, "Área");
        validarLargo(domicilio, 100, "Domicilio");
        validarLargo(rfc, 13, "RFC");
        validarLargo(cuentaPrincipal, 10, "Cuenta principal");
        validarLargo(descripcion, 4000, "Descripción");

        // ---- Formatos ----
        if (!PATRON_NUM_CUENTA.matcher(numCuenta).matches())
            throw new NoSuchElementException("El Número de cuenta maestra solo admite letras, números, punto, guion y guion bajo");
        if (rfc != null && !PATRON_RFC.matcher(rfc).matches())
            throw new NoSuchElementException("El RFC del cliente no tiene un formato válido");

        // ---- Es principal (obligatorio): S = Sí; X = No ----
        if (esPrincipal == null)
            throw new NoSuchElementException("El campo Cuenta maestra principal es obligatorio: indique Sí o No");
        esPrincipal = esPrincipal.toUpperCase(Locale.ROOT);
        if (!"S".equals(esPrincipal) && !"X".equals(esPrincipal))
            throw new NoSuchElementException("El valor de Cuenta maestra principal no es válido");

        // ---- Estatus ----
        if (estatus == null)
            estatus = "VIG";
        if (!"VIG".equals(estatus) && !"HIS".equals(estatus) && !"NOV".equals(estatus))
            throw new NoSuchElementException("El Estatus no es válido");

        // ---- Existencia de lo relacionado ----
        EntePublico entePublico = entePublicoRepositorySai
                .findById(datos.getEntePublico().getIdEntePublico())
                .orElseThrow(() -> new NoSuchElementException("El Ente Público no existe"));

        List<Long> permitidos = entesPermitidos(authUser);
        if (permitidos != null && !permitidos.contains(entePublico.getIdEntePublico()))
            throw new NoSuchElementException("No tiene permiso para registrar cuentas de esa Dependencia");

        UnidadAdministrativa unidad = unidadAdministrativaRepository
                .findById(datos.getUnidadAdministrativa().getIdUnidadAdministrativa())
                .orElseThrow(() -> new NoSuchElementException("La Unidad Administrativa no existe"));

        if (!Objects.equals(unidad.getIdEntePublico(), entePublico.getIdEntePublico()))
            throw new NoSuchElementException("La Unidad Administrativa no pertenece a la Dependencia seleccionada");

        UbicacionUnidadAdmin ubicacion = null;
        if (datos.getUbicacionUnidadAdmin() != null && datos.getUbicacionUnidadAdmin().getIdUbicacionAdmtva() != null) {
            ubicacion = ubicacionUnidadAdminSaiRepository
                    .findById(datos.getUbicacionUnidadAdmin().getIdUbicacionAdmtva())
                    .orElseThrow(() -> new NoSuchElementException("La Ubicación no existe"));
        }

        // ---- Alta o edición ----
        CatCuentaMaestra registro;
        if (esNuevo) {
            if (catCuentaMaestraRepository.findById(numCuenta).isPresent())
                throw new NoSuchElementException("Ya existe una cuenta maestra con el número " + numCuenta);

            registro = new CatCuentaMaestra();
            registro.setNumCuentaMaestra(numCuenta);
            registro.setFechaRegistro(new Timestamp(new Date().getTime()));
            registro.setEstatusValidacion("C");
        } else {
            String original = limpiar(request.getNumCuentaMaestraOriginal());
            if (original == null)
                throw new NoSuchElementException("No se indicó la cuenta maestra a editar");
            // El número es la llave y otras tablas dependen de él: no se puede cambiar al editar
            if (!original.equals(numCuenta))
                throw new NoSuchElementException("El Número de cuenta maestra no se puede modificar");

            registro = catCuentaMaestraRepository.findById(original)
                    .orElseThrow(() -> new NoSuchElementException("La cuenta maestra no existe"));
            validarAcceso(registro, permitidos);

            if (!puedeEditar(registro))
                throw new NoSuchElementException("No puede editar una cuenta maestra en estatus "
                        + descEstadoValidacion(estadoValidacion(registro)));
        }

        registro.setCveClienteCuentaMaestra(cveCliente);
        registro.setNombreClienteCuentaMaestra(nombreCliente);
        registro.setAtencionClienteCuentaMaestra(atencion);
        registro.setAreaClienteCuentaMaestra(area);
        registro.setDomicilioClienteCuentaMaestra(domicilio);
        registro.setRfcClienteCuentaMaestra(rfc);
        registro.setCurpResponsableCuentaMaestra(curp);
        registro.setCuentaMaestraPrincipal(cuentaPrincipal);
        registro.setEsCuentaMaestraPrincipal(esPrincipal);
        registro.setEntePublico(entePublico);
        registro.setUnidadAdministrativa(unidad);
        registro.setUbicacionUnidadAdmin(ubicacion);
        registro.setDescCuentaMaestra(descripcion);
        registro.setCveEstatus(estatus);

        registro.setCveUsuarioMtto(authUser.getUsername());
        registro.setNombreAplicacion("SIGTIC");
        registro.setFechaUltimoCambio(new Timestamp(new Date().getTime()));

        return catCuentaMaestraRepository.save(registro);
    }

    @Override
    public List<Object[]> contarServiciosEspecialesPorCuentaMaestra() {
        try {
            return resumenRepository.contarServiciosEspecialesPorCuenta();
        } catch (DataAccessException e) {
            // La tabla de servicios especiales aun no esta disponible: la pantalla muestra ceros
            return new ArrayList<>();
        }
    }

    @Override
    public List<ServicioEspecial> listarServiciosEspeciales(String numCuentaMaestra, boolean vigentes, boolean historicos) {

        String numero = limpiar(numCuentaMaestra);
        if (numero == null)
            return new ArrayList<>();

        // Valida que la cuenta exista y que el usuario tenga acceso a su dependencia
        CatCuentaMaestra cuenta = obtener(numero);

        List<ServicioEspecial> servicios;
        try {
            servicios = servicioEspecialRepository.findAll((root, query, cb) ->
                    cb.equal(root.get("id").get("numCuentaMaestra"), cuenta.getNumCuentaMaestra()));
        } catch (DataAccessException e) {
            return new ArrayList<>();
        }

        List<ServicioEspecial> resultado = new ArrayList<>();
        for (ServicioEspecial servicio : servicios) {
            boolean esVigente = "VIG".equals(servicio.getCveEstatus());
            if ((esVigente && vigentes) || (!esVigente && historicos))
                resultado.add(servicio);
        }
        return resultado;
    }

    @Override
    public List<EntePublico> obtenerEntesUsuario() {
        List<Long> permitidos = entesPermitidos(usuarioActual());
        if (permitidos == null)
            return null;

        List<EntePublico> entes = new ArrayList<>();
        for (Long idEntePublico : permitidos) {
            entePublicoRepositorySai.findById(idEntePublico).ifPresent(entes::add);
        }
        return entes;
    }

    // ============================================================
    // Flujo de validación: C = Captura, E = Enviado, R = Rechazado, V = Validado
    // Mismas reglas que las líneas telefónicas.
    // ============================================================

    private boolean tieneRol(UserDetailsSesion usuario, String nombreRol) {
        if (usuario.getListaPerfil() == null)
            return false;
        return usuario.getListaPerfil().stream()
                .anyMatch(p -> nombreRol.equalsIgnoreCase(p.getNombrePerfil()));
    }

    // Una cuenta sin estado se trata como Captura
    private String estadoValidacion(CatCuentaMaestra cuenta) {
        String estado = limpiar(cuenta.getEstatusValidacion());
        return estado == null ? "C" : estado.toUpperCase(Locale.ROOT);
    }

    private boolean esCapturaORechazado(String estado) {
        return "C".equals(estado) || "R".equals(estado);
    }

    private String descEstadoValidacion(String estado) {
        switch (estado) {
            case "C":
                return "Captura";
            case "E":
                return "Enviado";
            case "V":
                return "Validado";
            case "R":
                return "Rechazado";
            default:
                return estado;
        }
    }

    @Override
    public boolean puedeEditar(CatCuentaMaestra cuenta) {
        UserDetailsSesion usuario = usuarioActual();
        String estado = estadoValidacion(cuenta);
        boolean rolAdmin = tieneRol(usuario, "ADMIN_SIGTIC");
        boolean restringidoAEnlace = tieneRol(usuario, "ENLACE_TIC_CUENTA_MAESTRA") && !usuario.isAdministradorSigtic();

        boolean puede = esCapturaORechazado(estado) || (rolAdmin && ("E".equals(estado) || "V".equals(estado)));
        if (restringidoAEnlace)
            puede = puede && esCapturaORechazado(estado);
        return puede;
    }

    @Override
    public boolean puedeEnviar(CatCuentaMaestra cuenta) {
        return esCapturaORechazado(estadoValidacion(cuenta));
    }

    @Override
    public boolean puedeValidarRechazar(CatCuentaMaestra cuenta) {
        return tieneRol(usuarioActual(), "ADMIN_SIGTIC") && "E".equals(estadoValidacion(cuenta));
    }

    // Busca la cuenta y confirma que el usuario tenga acceso a su dependencia
    private CatCuentaMaestra buscarParaCambiarEstado(String numCuentaMaestra) {
        String numero = limpiar(numCuentaMaestra);
        if (numero == null)
            throw new NoSuchElementException("No se indicó el número de cuenta maestra");

        CatCuentaMaestra cuenta = catCuentaMaestraRepository.findById(numero)
                .orElseThrow(() -> new NoSuchElementException("La cuenta maestra no existe"));
        validarAcceso(cuenta, entesPermitidos(usuarioActual()));
        return cuenta;
    }

    private CatCuentaMaestra cambiarEstado(CatCuentaMaestra cuenta, String nuevoEstado) {
        cuenta.setEstatusValidacion(nuevoEstado);
        cuenta.setCveUsuarioMtto(usuarioActual().getUsername());
        cuenta.setNombreAplicacion("SIGTIC");
        cuenta.setFechaUltimoCambio(new Timestamp(new Date().getTime()));
        return catCuentaMaestraRepository.save(cuenta);
    }

    @Override
    public CatCuentaMaestra enviar(String numCuentaMaestra) {
        CatCuentaMaestra cuenta = buscarParaCambiarEstado(numCuentaMaestra);

        if (!puedeEnviar(cuenta))
            throw new NoSuchElementException("Solo se pueden enviar cuentas maestras en estatus Captura o Rechazado");

        return cambiarEstado(cuenta, "E");
    }

    @Override
    public CatCuentaMaestra validar(String numCuentaMaestra) {
        CatCuentaMaestra cuenta = buscarParaCambiarEstado(numCuentaMaestra);

        if (!"E".equals(estadoValidacion(cuenta)))
            throw new NoSuchElementException("Solo se pueden validar cuentas maestras en estatus Enviado");
        if (!puedeValidarRechazar(cuenta))
            throw new NoSuchElementException("Solo el Administrador SIGTIC puede validar cuentas maestras");

        return cambiarEstado(cuenta, "V");
    }

    @Override
    public CatCuentaMaestra rechazar(String numCuentaMaestra) {
        CatCuentaMaestra cuenta = buscarParaCambiarEstado(numCuentaMaestra);

        if (!"E".equals(estadoValidacion(cuenta)))
            throw new NoSuchElementException("Solo se pueden rechazar cuentas maestras en estatus Enviado");
        if (!puedeValidarRechazar(cuenta))
            throw new NoSuchElementException("Solo el Administrador SIGTIC puede rechazar cuentas maestras");

        return cambiarEstado(cuenta, "R");
    }

    @Override
    public CatCuentaMaestra obtener(String numCuentaMaestra) {

        String numero = limpiar(numCuentaMaestra);

        if (numero == null) {
            throw new NoSuchElementException(
                    "No se indicó el número de cuenta maestra");
        }

        CatCuentaMaestra cuenta = catCuentaMaestraRepository.findById(numero)
                .orElseThrow(() ->
                        new NoSuchElementException("La cuenta maestra no existe"));

        validarAcceso(cuenta, entesPermitidos(usuarioActual()));

        return cuenta;
    }

    private String limpiar(String valor) {
        if (valor == null) {
            return null;
        }

        String resultado = valor.trim();
        return resultado.isEmpty() ? null : resultado;
    }

    private void validarLargo(String valor, int maximo, String campo) {
        if (valor != null && valor.length() > maximo) {
            throw new NoSuchElementException(
                    "El campo " + campo + " no puede superar "
                            + maximo + " caracteres");
        }
    }

    private void validarAcceso(
            CatCuentaMaestra cuenta,
            List<Long> permitidos) {

        if (permitidos != null) {
            Long idEnte = cuenta.getEntePublico() == null
                    ? null
                    : cuenta.getEntePublico().getIdEntePublico();

            if (idEnte == null || !permitidos.contains(idEnte)) {
                throw new NoSuchElementException(
                        "No tiene permiso para consultar esa cuenta maestra");
            }
        }
    }
}
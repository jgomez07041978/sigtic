package mx.gob.tabasco.cmaig.sigtic.sai.service;

import mx.gob.tabasco.cmaig.sigtic.sai.model.CatCuentaMaestra;
import mx.gob.tabasco.cmaig.sigtic.sai.model.CuentaMaestraFiltro;
import mx.gob.tabasco.cmaig.sigtic.sai.model.EntePublico;
import mx.gob.tabasco.cmaig.sigtic.sai.model.CuentaMaestraResumen;
import mx.gob.tabasco.cmaig.sigtic.sai.model.GuardarCuentaMaestraRequest;
import mx.gob.tabasco.cmaig.sigtic.sai.model.ServicioEspecial;

import java.util.List;

public interface CuentaMaestraCatalogoService {

    List<CatCuentaMaestra> listar(CuentaMaestraFiltro filtro);

    List<CuentaMaestraResumen> resumirPorDependencia(Long idEntePublico);

    List<Object[]> contarLineasPorCuentaMaestra(
            Long idEntePublico,
            boolean sinDependencia
    );

    List<Object[]> contarServiciosEspecialesPorCuentaMaestra();

    List<ServicioEspecial> listarServiciosEspeciales(String numCuentaMaestra, boolean vigentes, boolean historicos);


    List<EntePublico> obtenerEntesUsuario();

    CatCuentaMaestra obtener(String numCuentaMaestra);

    //  Validacion: C = Captura, E = Enviado, R = Rechazado, V = Validado

    CatCuentaMaestra enviar(String numCuentaMaestra);

    CatCuentaMaestra validar(String numCuentaMaestra);

    CatCuentaMaestra rechazar(String numCuentaMaestra);

    boolean puedeEditar(CatCuentaMaestra cuenta);

    boolean puedeEnviar(CatCuentaMaestra cuenta);

    boolean puedeValidarRechazar(CatCuentaMaestra cuenta);

    CatCuentaMaestra guardar(GuardarCuentaMaestraRequest request);
}
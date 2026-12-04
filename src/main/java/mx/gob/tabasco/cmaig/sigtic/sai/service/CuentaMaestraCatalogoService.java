
package mx.gob.tabasco.cmaig.sigtic.sai.service;

import mx.gob.tabasco.cmaig.sigtic.sai.model.CatCuentaMaestra;
import mx.gob.tabasco.cmaig.sigtic.sai.model.CuentaMaestraFiltro;
import mx.gob.tabasco.cmaig.sigtic.sai.model.CuentaMaestraResumen;
import mx.gob.tabasco.cmaig.sigtic.sai.model.GuardarCuentaMaestraRequest;
import mx.gob.tabasco.cmaig.sigtic.sai.model.ServicioEspecial;

import java.util.List;

public interface CuentaMaestraCatalogoService {

    List<CatCuentaMaestra> listar(CuentaMaestraFiltro filtro);

    List<CuentaMaestraResumen> resumirPorDependencia(Long idEntePublico);

    /**
     * Devuelve las cuentas maestras con sus conteos de líneas telefónicas.
     * Si se indica una dependencia, limita el resultado a esa dependencia.
     * También permite consultar cuentas sin dependencia asignada.
     */
    List<Object[]> contarLineasPorCuentaMaestra(
            Long idEntePublico,
            boolean sinDependencia
    );

    /**
     * Cantidad de servicios especiales por cuenta maestra (numero de cuenta, estatus, cantidad).
     * Si la tabla de servicios especiales todavia no esta disponible devuelve una lista vacia.
     */
    List<Object[]> contarServiciosEspecialesPorCuentaMaestra();

    /**
     * Servicios especiales de una cuenta maestra, filtrados por vigentes y/o historicos.
     */
    List<ServicioEspecial> listarServiciosEspeciales(String numCuentaMaestra, boolean vigentes, boolean historicos);

    CatCuentaMaestra obtener(String numCuentaMaestra);

    CatCuentaMaestra guardar(GuardarCuentaMaestraRequest request);
}

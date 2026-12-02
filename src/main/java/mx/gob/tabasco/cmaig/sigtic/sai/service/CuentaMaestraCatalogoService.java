package mx.gob.tabasco.cmaig.sigtic.sai.service;

import mx.gob.tabasco.cmaig.sigtic.sai.model.CatCuentaMaestra;
import mx.gob.tabasco.cmaig.sigtic.sai.model.CuentaMaestraFiltro;
import mx.gob.tabasco.cmaig.sigtic.sai.model.CuentaMaestraResumen;
import mx.gob.tabasco.cmaig.sigtic.sai.model.GuardarCuentaMaestraRequest;

import java.util.List;

public interface CuentaMaestraCatalogoService {

    List<CatCuentaMaestra> listar(CuentaMaestraFiltro filtro);

    List<CuentaMaestraResumen> resumirPorDependencia(Long idEntePublico);

    CatCuentaMaestra obtener(String numCuentaMaestra);

    CatCuentaMaestra guardar(GuardarCuentaMaestraRequest request);
}
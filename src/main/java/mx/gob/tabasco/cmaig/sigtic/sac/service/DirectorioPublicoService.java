package mx.gob.tabasco.cmaig.sigtic.sac.service;

import mx.gob.tabasco.cmaig.sigtic.sac.pojo.DirectorioContacto;
import mx.gob.tabasco.cmaig.sigtic.sac.pojo.DirectorioFiltro;
import org.springframework.data.domain.Page;

import java.util.List;
import java.util.Map;

public interface DirectorioPublicoService {

    Map<String, Object> opciones();

    Page<DirectorioContacto> buscar(DirectorioFiltro filtro);

    List<Map<String, Object>> comboEntePublico();

    List<Map<String, Object>> comboUnidadAdministrativa();
}

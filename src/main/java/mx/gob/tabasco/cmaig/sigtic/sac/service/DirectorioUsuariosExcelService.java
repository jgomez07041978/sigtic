package mx.gob.tabasco.cmaig.sigtic.sac.service;

import java.io.IOException;

public interface DirectorioUsuariosExcelService {
    byte[] exportar(Long idEntePublico) throws IOException;

    byte[] exportarUnidad(Long idEntePublico, Long idUnidadAdministrativa) throws IOException;
}

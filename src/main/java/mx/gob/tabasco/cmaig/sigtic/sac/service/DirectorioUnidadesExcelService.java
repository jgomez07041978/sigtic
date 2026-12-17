package mx.gob.tabasco.cmaig.sigtic.sac.service;

import java.io.IOException;

public interface DirectorioUnidadesExcelService {
    byte[] exportar(Long idEntePublico) throws IOException;
}

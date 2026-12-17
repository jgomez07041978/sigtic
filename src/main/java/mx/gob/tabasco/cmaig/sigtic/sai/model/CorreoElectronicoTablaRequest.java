package mx.gob.tabasco.cmaig.sigtic.sai.model;

import lombok.Data;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class CorreoElectronicoTablaRequest {
    private Long idEntePublico;
    private Long idUnidadAdministrativa;
    private String correoSearch;
    private Integer draw;
    private Integer start;
    private Integer length;
    private Integer pagina;
}

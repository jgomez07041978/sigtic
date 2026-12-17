package mx.gob.tabasco.cmaig.sigtic.sai.model;

import lombok.Data;

@Data
public class GuardarCuentaMaestraRequest {

    private String opcion;
    private String numCuentaMaestraOriginal;
    private CatCuentaMaestra cuentaMaestra;
}

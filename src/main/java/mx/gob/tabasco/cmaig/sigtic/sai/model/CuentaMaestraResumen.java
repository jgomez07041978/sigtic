package mx.gob.tabasco.cmaig.sigtic.sai.model;

import lombok.Data;

@Data
public class CuentaMaestraResumen {

    private Long idDependencia;
    private String dependencia;
    private Long cuentasVigentes;
    private Long cuentasHistoricas;
    private Long lineasVigentes;
    private Long lineasHistoricas;
    private String claveEnte;
    private String nombreAbreviadoEnte;

    // Aún no se cuenta: queda en null y la pantalla muestra "No disponible"
    private Long serviciosEspeciales;

    private String grupoEnte;
    private String tipoEnte;
}
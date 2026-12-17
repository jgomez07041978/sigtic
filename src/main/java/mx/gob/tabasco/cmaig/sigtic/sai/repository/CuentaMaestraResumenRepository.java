
package mx.gob.tabasco.cmaig.sigtic.sai.repository;

import java.util.List;

import mx.gob.tabasco.cmaig.sigtic.sai.model.CatCuentaMaestra;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

public interface CuentaMaestraResumenRepository
        extends Repository<CatCuentaMaestra, String> {

    @Query(value = "WITH registros AS ( " +
            "SELECT ID_ENTE_PUBLICO_CUENTA_MAESTRA id_dependencia, CVE_ESTATUS estatus, 1 tipo " +
            "FROM CAT_CUENTAS_MAESTRAS WHERE CVE_ESTATUS IN ('VIG', 'HIS', 'NOV') " +
            "UNION ALL " +
            "SELECT ID_ENTE_PUBLICO_LINEA_TELEFONO, CVE_ESTATUS, 2 " +
            "FROM NUM_TELEFONOS_CUENTA_MAESTRA WHERE CVE_ESTATUS IN ('VIG', 'HIS', 'NOV') " +
            "), resumen AS ( " +
            "SELECT id_dependencia, " +
            "SUM(CASE WHEN tipo = 1 AND estatus = 'VIG' THEN 1 ELSE 0 END) cuentas_vig, " +
            "SUM(CASE WHEN tipo = 1 AND estatus IN ('HIS', 'NOV') THEN 1 ELSE 0 END) cuentas_nov, " +
            "SUM(CASE WHEN tipo = 2 AND estatus = 'VIG' THEN 1 ELSE 0 END) lineas_vig, " +
            "SUM(CASE WHEN tipo = 2 AND estatus IN ('HIS', 'NOV') THEN 1 ELSE 0 END) lineas_nov " +
            "FROM registros GROUP BY id_dependencia " +
            ") SELECT r.id_dependencia, " +
            "CASE WHEN r.id_dependencia IS NULL THEN 'Sin dependencia asignada' " +
            "ELSE COALESCE(e.DESC_ENTE_PUBLICO, 'Dependencia ID ' || TO_CHAR(r.id_dependencia)) END, " +
            "r.cuentas_vig, r.cuentas_nov, r.lineas_vig, r.lineas_nov, " +
            "e.CVE_ENTE_PUBLICO, e.DESC_ENTE_PUBLICO_ABREVIADA " +
            "FROM resumen r LEFT JOIN SIGGET_SAC_CATALOGOS.CAT_ENTES_PUBLICOS e " +
            "ON e.ID_ENTE_PUBLICO = r.id_dependencia " +
            "ORDER BY r.id_dependencia NULLS LAST",
            nativeQuery = true)
    List<Object[]> contarPorDependencia();


    @Query(value = "SELECT " +
            "c.NUM_CUENTA_MAESTRA, " +
            "c.ID_ENTE_PUBLICO_CUENTA_MAESTRA, " +
            "c.CVE_ESTATUS, " +
            "SUM(CASE WHEN l.CVE_ESTATUS = 'VIG' THEN 1 ELSE 0 END), " +
            "SUM(CASE WHEN l.CVE_ESTATUS IN ('HIS', 'NOV') THEN 1 ELSE 0 END), " +
            "u.DESC_UNIDAD_ADMINISTRATIVA, " +
            "c.DOMICILIO_CLIENTE_CTA_MAESTRA, " +
            "ub.DESC_UBICACION_UNIDAD_ADMTVA, " +
            "ub.REFERENCIA_UBICACION_UNIDADADM, " +
            "c.CURP_RESPONSABLE_CUENTA_MAESTRA, " +
            "c.RFC_CLIENTE_CUENTA_MAESTRA " +
            "FROM CAT_CUENTAS_MAESTRAS c " +
            "LEFT JOIN NUM_TELEFONOS_CUENTA_MAESTRA l " +
            "ON l.NUM_CUENTA_MAESTRA = c.NUM_CUENTA_MAESTRA " +
            "LEFT JOIN SIGGET_SAC_CATALOGOS.CAT_UNIDADES_ADMINISTRATIVAS u " +
            "ON u.ID_UNIDAD_ADMINISTRATIVA = c.ID_UNIDAD_ADMTVA_CUENTAMAESTRA " +
            "LEFT JOIN SAC_CAT_UBICACION_UNIDADADMTVA ub " +
            "ON ub.ID_UBICACION_UNIDAD_ADMTVA = c.ID_UBICACION_UA_CUENTA_MAESTRA " +
            "WHERE c.CVE_ESTATUS IN ('VIG', 'HIS', 'NOV') " +
            "GROUP BY " +
            "c.NUM_CUENTA_MAESTRA, " +
            "c.ID_ENTE_PUBLICO_CUENTA_MAESTRA, " +
            "c.CVE_ESTATUS, " +
            "u.DESC_UNIDAD_ADMINISTRATIVA, " +
            "c.DOMICILIO_CLIENTE_CTA_MAESTRA, " +
            "ub.DESC_UBICACION_UNIDAD_ADMTVA, " +
            "ub.REFERENCIA_UBICACION_UNIDADADM, " +
            "c.CURP_RESPONSABLE_CUENTA_MAESTRA, " +
            "c.RFC_CLIENTE_CUENTA_MAESTRA " +
            "ORDER BY c.NUM_CUENTA_MAESTRA",
            nativeQuery = true)
    List<Object[]> contarLineasPorCuentaMaestra();

    /**
     * Servicios especiales por cuenta maestra y estatus (numero de cuenta, estatus, cantidad).
     */
    @Query("select s.id.numCuentaMaestra, s.cveEstatus, count(s) " +
            "from ServicioEspecial s " +
            "group by s.id.numCuentaMaestra, s.cveEstatus")
    List<Object[]> contarServiciosEspecialesPorCuenta();



    /**
     * Clasificación institucional de las dependencias.
     */
    @Query("select e.idEntePublico, t.nombreGrupoTipoEntePublico, t.nombreTipoEntePublico " +
            "from EntePublico e " +
            "join e.tipoEntePublico t " +
            "where e.idEntePublico in :ids")
    List<Object[]> consultarClasificacion(@Param("ids") List<Long> ids);
}

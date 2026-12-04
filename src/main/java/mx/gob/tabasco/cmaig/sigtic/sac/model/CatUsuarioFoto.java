package mx.gob.tabasco.cmaig.sigtic.sac.model;

import lombok.Getter;
import lombok.Setter;

import javax.persistence.*;
import java.io.Serializable;
import java.sql.Timestamp;

@Getter
@Setter
@Entity
@Table(name = "CAT_USUARIO_FOTO")
public class CatUsuarioFoto implements Serializable {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "SEQ_USUARIO_FOTO_APP")
    @SequenceGenerator(sequenceName = "SEQ_CAT_USUARIO_FOTO", allocationSize = 1, name = "SEQ_USUARIO_FOTO_APP")
    @Column(name = "ID_USUARIO_FOTO")
    private Long idUsuarioFoto;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ID_USUARIO", nullable = false)
    private CatUsuario catUsuario;

    @Column(name = "NOMBRE_FOTO", nullable = false, length = 255)
    private String nombreFoto;

    @Column(name = "NOMBRE_INTERNO", nullable = false, length = 255, unique = true)
    private String nombreInterno;

    @Column(name = "RUTA_FOTO", nullable = false, length = 500)
    private String rutaFoto;

    @Column(name = "ANCHO", nullable = false)
    private Integer ancho;

    @Column(name = "ALTO", nullable = false)
    private Integer alto;

    @Column(name = "CVE_ESTATUS", nullable = false, length = 3)
    private String cveEstatus;

    @Column(name = "CVE_USUARIO_MTTO", length = 100)
    private String cveUsuarioMtto;

    @Column(name = "FECHA_REGISTRO", nullable = false)
    private Timestamp fechaRegistro;

    @Column(name = "FECHA_ULTIMO_CAMBIO", nullable = false)
    private Timestamp fechaUltimoCambio;
}

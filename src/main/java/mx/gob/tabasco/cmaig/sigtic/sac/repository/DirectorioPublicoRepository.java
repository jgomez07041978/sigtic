package mx.gob.tabasco.cmaig.sigtic.sac.repository;

import mx.gob.tabasco.cmaig.sigtic.Utileria.Utileria;
import mx.gob.tabasco.cmaig.sigtic.sac.model.CatUsuarioEntePublico;
import mx.gob.tabasco.cmaig.sigtic.sac.pojo.DirectorioContacto;
import mx.gob.tabasco.cmaig.sigtic.sac.pojo.DirectorioFiltro;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import javax.persistence.criteria.*;
import java.util.*;

@Repository
@Transactional(value = "catalogosTransactionManager", readOnly = true)
public class DirectorioPublicoRepository {
    @PersistenceContext(unitName = "catalogo")
    private EntityManager entityManager;

    public Page<DirectorioContacto> buscar(DirectorioFiltro filtro) {
        Specification<CatUsuarioEntePublico> specification = (root, query, cb) -> {
            boolean contentQuery = query.getResultType() != Long.class && query.getResultType() != long.class;
            Join<Object, Object> usuario = root.join("catUsuario", JoinType.INNER);
            Join<Object, Object> ente = root.join("entePublico", JoinType.INNER);
            Join<Object, Object> unidad = root.join("unidadAdministrativa", JoinType.LEFT);
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("cveEstatus"), "VIG"));
            predicates.add(cb.equal(usuario.get("cveEstatus"), "VIG"));
            predicates.add(cb.equal(ente.get("cveEstatus"), "VIG"));
            predicates.add(cb.or(cb.isNull(unidad.get("idUnidadAdministrativa")),
                    cb.equal(unidad.get("estatus"), "VIG")));
            if (filtro.getEstado() != null) predicates.add(cb.equal(root.get("cveEstatus"), filtro.getEstado()));
            if (filtro.getIdEntePublico() != null)
                predicates.add(cb.equal(ente.get("idEntePublico"), filtro.getIdEntePublico()));
            if (filtro.getIdUnidadAdministrativa() != null)
                predicates.add(cb.equal(unidad.get("idUnidadAdministrativa"), filtro.getIdUnidadAdministrativa()));
            Expression<String> nombre = cb.trim(cb.concat(cb.concat(cb.concat(
                    cb.coalesce(usuario.get("nombre"), ""), cb.concat(" ", cb.coalesce(usuario.get("segundoNombre"), ""))),
                    cb.concat(" ", cb.coalesce(usuario.get("apellidoPaterno"), ""))),
                    cb.concat(" ", cb.coalesce(usuario.get("apellidoMaterno"), ""))));
            nombre = cb.function("REGEXP_REPLACE", String.class, nombre, cb.literal("[[:space:]]+"), cb.literal(" "));
            if (StringUtils.hasText(filtro.getNombre())) {
                Expression<String> normalized = cb.function("TRANSLATE", String.class, cb.upper(nombre),
                        cb.literal("ÁÀÂÄÉÈÊËÍÌÎÏÓÒÔÖÚÙÛÜÑ"), cb.literal("AAAAEEEEIIIIOOOOUUUUN"));
                String input = Utileria.quitarAcentos(filtro.getNombre().trim().toUpperCase(Locale.ROOT))
                        .replace('Ñ', 'N');
                // Match all words, even when second names intervene or surnames come first.
                for (String word : input.split("(?U)\\s+")) {
                    if (!word.isEmpty()) predicates.add(cb.like(normalized, pattern(word), '\\'));
                }
            }
            if (StringUtils.hasText(filtro.getTelefonoExtension())) {
                String input = pattern(filtro.getTelefonoExtension().trim());
                predicates.add(cb.or(
                        cb.like(root.get("numTelefonoInstitucional"), input, '\\'),
                        cb.like(root.get("numeroExtensionInstitucional"), input, '\\')));
            }
            if (StringUtils.hasText(filtro.getTelefono()))
                predicates.add(cb.like(root.get("numTelefonoInstitucional"), pattern(filtro.getTelefono().trim()), '\\'));
            if (StringUtils.hasText(filtro.getExtension()))
                predicates.add(cb.like(root.get("numeroExtensionInstitucional"), pattern(filtro.getExtension().trim()), '\\'));
            if (contentQuery) {
                // Select public scalars directly, without hydrating the eager entity graph.
                query.multiselect(root.get("idUsuarioEntePublico"), usuario.get("nombre"),
                        usuario.get("segundoNombre"), usuario.get("apellidoPaterno"),
                        usuario.get("apellidoMaterno"), root.get("puesto"),
                        ente.get("idEntePublico"), ente.get("nombreEntePublico"),
                        unidad.get("idUnidadAdministrativa"), unidad.get("nombreUnidadAdministrativa"),
                        root.get("numTelefonoInstitucional"), root.get("numeroExtensionInstitucional"),
                        root.get("correoInstitucional"), root.get("cveEstatus"));
                query.orderBy(cb.asc(cb.function("NLSSORT", String.class, nombre, cb.literal("NLS_SORT=SPANISH_AI"))),
                        cb.asc(root.get("idUsuarioEntePublico")));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        PageRequest pageable = PageRequest.of(filtro.getPagina(), filtro.getSize());
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<DirectorioContacto> query = cb.createQuery(DirectorioContacto.class);
        Root<CatUsuarioEntePublico> root = query.from(CatUsuarioEntePublico.class);
        query.where(specification.toPredicate(root, query, cb));
        List<DirectorioContacto> content = entityManager.createQuery(query)
                .setFirstResult((int) pageable.getOffset()).setMaxResults(pageable.getPageSize()).getResultList();
        return PageableExecutionUtils.getPage(content, pageable, () -> {
            CriteriaQuery<Long> count = cb.createQuery(Long.class);
            Root<CatUsuarioEntePublico> countRoot = count.from(CatUsuarioEntePublico.class);
            count.select(cb.count(countRoot));
            count.where(specification.toPredicate(countRoot, count, cb));
            return entityManager.createQuery(count).getSingleResult();
        });
    }

    private static String pattern(String value) {
        return "%" + value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }

    @Transactional(value = "catalogosTransactionManager")
    public int actualizarExtension(Long idUsuarioEntePublico, String extension) {
        // Keep association joins in the subquery: Hibernate can emit an invalid top-level join in an Oracle UPDATE.
        return entityManager.createQuery("UPDATE CatUsuarioEntePublico c "
                + "SET c.numeroExtensionInstitucional = :extension "
                + "WHERE c.idUsuarioEntePublico IN "
                + "(SELECT a.idUsuarioEntePublico FROM CatUsuarioEntePublico a "
                + "JOIN a.catUsuario p JOIN a.entePublico e LEFT JOIN a.unidadAdministrativa u "
                + "WHERE a.idUsuarioEntePublico = :id AND a.cveEstatus = 'VIG' "
                + "AND p.cveEstatus = 'VIG' AND e.cveEstatus = 'VIG' "
                + "AND (u.idUnidadAdministrativa IS NULL OR u.estatus = 'VIG'))")
                .setParameter("id", idUsuarioEntePublico)
                .setParameter("extension", extension.isEmpty() ? null : extension)
                .executeUpdate();
    }

    public List<Object[]> findEntesVigentes() {
        return entityManager.createQuery("SELECT e.idEntePublico, e.nombreEntePublico FROM EntePublico e "
                + "WHERE e.cveEstatus = 'VIG' AND e.idEntePublico <> 0", Object[].class)
                .setHint("org.hibernate.fetchSize", 500).getResultList();
    }

    public List<Object[]> findUnidadesVigentes() {
        return entityManager.createQuery("SELECT u.idUnidadAdministrativa, u.nombreUnidadAdministrativa, "
                + "u.idEntePublico, u.idUnidadAdministrativaPadre, u.cveUnidadAdministrativa "
                + "FROM UnidadAdministrativa u, EntePublico e "
                + "WHERE u.estatus = 'VIG' AND e.idEntePublico = u.idEntePublico "
                + "AND e.cveEstatus = 'VIG' AND e.idEntePublico <> 0", Object[].class)
                .setHint("org.hibernate.fetchSize", 500).getResultList();
    }
}

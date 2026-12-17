package mx.gob.tabasco.cmaig.sigtic.sac.service;

import mx.gob.tabasco.cmaig.sigtic.sac.model.CatUsuarioEntePublico;
import mx.gob.tabasco.cmaig.sigtic.sac.pojo.DirectorioContacto;
import mx.gob.tabasco.cmaig.sigtic.sac.pojo.DirectorioFiltro;
import mx.gob.tabasco.cmaig.sigtic.sac.repository.CatUsuarioEntePublicoRepository;
import mx.gob.tabasco.cmaig.sigtic.sac.repository.DirectorioPublicoRepository;
import org.hibernate.hql.internal.ast.HqlParser;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.Query;
import org.springframework.test.util.ReflectionTestUtils;

import javax.persistence.EntityManager;
import javax.persistence.TypedQuery;
import javax.persistence.criteria.*;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DirectorioVigenciaTest {
    @Test
    @SuppressWarnings("unchecked")
    void filtersHistoricalContactsInBothRowsAndPaginationCountEvenWhenRequested() {
        EntityManager em = mock(EntityManager.class);
        CriteriaBuilder cb = mock(CriteriaBuilder.class, RETURNS_DEEP_STUBS);
        CriteriaQuery<DirectorioContacto> content = mock(CriteriaQuery.class, RETURNS_DEEP_STUBS);
        CriteriaQuery<Long> count = mock(CriteriaQuery.class, RETURNS_DEEP_STUBS);
        when(em.getCriteriaBuilder()).thenReturn(cb);
        when(cb.createQuery(DirectorioContacto.class)).thenReturn(content);
        when(cb.createQuery(Long.class)).thenReturn(count);
        when(content.getResultType()).thenReturn(DirectorioContacto.class);
        when(count.getResultType()).thenReturn(Long.class);
        TypedQuery<DirectorioContacto> result = mock(TypedQuery.class, RETURNS_SELF);
        TypedQuery<Long> total = mock(TypedQuery.class);
        when(em.createQuery(content)).thenReturn(result);
        when(em.createQuery(count)).thenReturn(total);
        when(result.getResultList()).thenReturn(Collections.nCopies(20, mock(DirectorioContacto.class)));
        when(total.getSingleResult()).thenReturn(21L);
        DirectorioPublicoRepository repository = new DirectorioPublicoRepository();
        ReflectionTestUtils.setField(repository, "entityManager", em);
        DirectorioPublicoService service = new DirectorioPublicoServiceImp(repository);
        DirectorioFiltro filtro = new DirectorioFiltro();
        filtro.setEstado("HIS");
        assertEquals(21, service.buscar(filtro).getTotalElements());
        for (CriteriaQuery<?> query : Arrays.asList(content, count)) {
            Root<CatUsuarioEntePublico> root = query.from(CatUsuarioEntePublico.class);
            verify(cb).equal(root.get("cveEstatus"), "VIG");
            verify(cb).equal(root.get("cveEstatus"), "HIS");
            verify(cb).equal(root.join("catUsuario", JoinType.INNER).get("cveEstatus"), "VIG");
            verify(cb).equal(root.join("entePublico", JoinType.INNER).get("cveEstatus"), "VIG");
            verify(cb).equal(root.join("unidadAdministrativa", JoinType.LEFT).get("estatus"), "VIG");
            verify(cb).isNull(root.join("unidadAdministrativa", JoinType.LEFT).get("idUnidadAdministrativa"));
        }
        verify(result).setMaxResults(20);
    }

    @Test
    @SuppressWarnings("unchecked")
    void optionsRestrictEntesAndUnitsToCurrentRecordsWithoutGroupingDifferentIdsByName() {
        EntityManager em = mock(EntityManager.class);
        TypedQuery<Object[]> entes = mock(TypedQuery.class, RETURNS_SELF);
        TypedQuery<Object[]> unidades = mock(TypedQuery.class, RETURNS_SELF);
        String entesQuery = "SELECT e.idEntePublico, e.nombreEntePublico FROM EntePublico e "
                + "WHERE e.cveEstatus = 'VIG' AND e.idEntePublico <> 0";
        String unidadesQuery = "SELECT u.idUnidadAdministrativa, u.nombreUnidadAdministrativa, "
                + "u.idEntePublico, u.idUnidadAdministrativaPadre, u.cveUnidadAdministrativa "
                + "FROM UnidadAdministrativa u, EntePublico e "
                + "WHERE u.estatus = 'VIG' AND e.idEntePublico = u.idEntePublico "
                + "AND e.cveEstatus = 'VIG' AND e.idEntePublico <> 0";
        when(em.createQuery(entesQuery, Object[].class)).thenReturn(entes);
        when(em.createQuery(unidadesQuery, Object[].class)).thenReturn(unidades);
        when(entes.getResultList()).thenReturn(Collections.singletonList(new Object[]{21L, "Junta Estatal de Caminos"}));
        when(unidades.getResultList()).thenReturn(Collections.singletonList(new Object[]{11L, "Unidad", 21L, null, "001"}));
        DirectorioPublicoRepository repository = new DirectorioPublicoRepository();
        ReflectionTestUtils.setField(repository, "entityManager", em);
        DirectorioPublicoService service = new DirectorioPublicoServiceImp(repository);
        Map<String, Object> options = service.opciones();
        assertEquals(1, ((List<?>) options.get("entes")).size());
        assertEquals(1, ((List<?>) options.get("unidades")).size());
        verify(em).createQuery(entesQuery, Object[].class);
        verify(em).createQuery(unidadesQuery, Object[].class);
    }

    @Test
    void bothExcelQueriesExcludeHistoricalAssignmentsUsersEntesAndUnits() throws Exception {
        for (String method : Arrays.asList("findUsuariosDirectorioPorEnte", "findUsuariosDirectorioPorUnidad")) {
            Class<?>[] parameters = method.endsWith("Unidad")
                    ? new Class<?>[]{Long.class, Long.class} : new Class<?>[]{Long.class};
            String query = CatUsuarioEntePublicoRepository.class.getMethod(method, parameters).getAnnotation(Query.class).value();
            for (String predicate : Arrays.asList("c.cveEstatus = 'VIG'", "p.cveEstatus = 'VIG'",
                    "e.cveEstatus = 'VIG'", "u.estatus = 'VIG'"))
                assertTrue(query.contains(predicate), predicate);
            assertFalse(query.contains("'HIS'"));
        }
    }

    @Test
    void excelQueriesParseWithTheSameHibernateParserUsedAtStartup() throws Exception {
        for (String method : Arrays.asList("findUsuariosDirectorioPorEnte", "findUsuariosDirectorioPorUnidad")) {
            Class<?>[] parameters = method.endsWith("Unidad")
                    ? new Class<?>[]{Long.class, Long.class} : new Class<?>[]{Long.class};
            String query = CatUsuarioEntePublicoRepository.class.getMethod(method, parameters).getAnnotation(Query.class).value();
            HqlParser parser = HqlParser.getInstance(query);
            parser.statement();
            assertDoesNotThrow(() -> parser.getParseErrorHandler().throwQueryException(), method);
        }
    }
}

package mx.gob.tabasco.cmaig.sigtic.sac.service;

import mx.gob.tabasco.cmaig.sigtic.sac.pojo.DirectorioContacto;
import mx.gob.tabasco.cmaig.sigtic.sac.pojo.DirectorioFiltro;
import mx.gob.tabasco.cmaig.sigtic.sac.repository.DirectorioPublicoRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DirectorioPublicoServiceTest {
    @Test
    void delegatesSearchWithoutChangingFiltersResultsOrPagination() {
        DirectorioPublicoRepository repository = mock(DirectorioPublicoRepository.class);
        DirectorioFiltro filtro = new DirectorioFiltro();
        filtro.setNombre("Ána López");
        filtro.setIdEntePublico(21L);
        filtro.setIdUnidadAdministrativa(11L);
        filtro.setTelefonoExtension("001");
        filtro.setPagina(2);
        filtro.setSize(10);
        Page<DirectorioContacto> expected = new PageImpl<>(
                Collections.singletonList(mock(DirectorioContacto.class)), PageRequest.of(2, 10), 21);
        when(repository.buscar(filtro)).thenReturn(expected);
        DirectorioPublicoService service = new DirectorioPublicoServiceImp(repository);
        assertSame(expected, service.buscar(filtro));
        verify(repository).buscar(same(filtro));
        verifyNoMoreInteractions(repository);
    }

    @Test
    void combosPreservePublicKeysHierarchyNullsAndSpanishSorting() {
        DirectorioPublicoRepository repository = mock(DirectorioPublicoRepository.class);
        when(repository.findEntesVigentes()).thenReturn(Arrays.asList(
                new Object[]{30L, "Zeta"}, new Object[]{21L, "Álamos"}, new Object[]{22L, "Álamos"},
                new Object[]{40L, null}));
        when(repository.findUnidadesVigentes()).thenReturn(Arrays.asList(
                new Object[]{12L, "Zeta", 21L, 11L, "002"},
                new Object[]{11L, "Áreas", 21L, null, null}));
        DirectorioPublicoService service = new DirectorioPublicoServiceImp(repository);
        Map<String, Object> options = service.opciones();
        assertEquals(Arrays.asList("entes", "unidades"), new ArrayList<>(options.keySet()));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> entes = (List<Map<String, Object>>) options.get("entes");
        assertEquals(Arrays.asList(40L, 21L, 22L, 30L),
                Arrays.asList(entes.get(0).get("id"), entes.get(1).get("id"), entes.get(2).get("id"), entes.get(3).get("id")));
        assertEquals("", entes.get(0).get("nombre"));
        assertEquals(new LinkedHashSet<>(Arrays.asList("id", "nombre")), entes.get(1).keySet());
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> unidades = (List<Map<String, Object>>) options.get("unidades");
        assertEquals(11L, unidades.get(0).get("id"));
        assertEquals("Áreas", unidades.get(0).get("nombre"));
        assertEquals(21L, unidades.get(0).get("idEntePublico"));
        assertNull(unidades.get(0).get("idPadre"));
        assertEquals("", unidades.get(0).get("clave"));
        assertEquals(11L, unidades.get(1).get("idPadre"));
        assertEquals("002", unidades.get(1).get("clave"));
        assertEquals(new LinkedHashSet<>(Arrays.asList("id", "nombre", "idEntePublico", "idPadre", "clave")),
                unidades.get(1).keySet());
        verify(repository).findEntesVigentes();
        verify(repository).findUnidadesVigentes();
        verifyNoMoreInteractions(repository);
    }

    @Test
    void emptyCombosReturnBothListsWithoutInventingRecords() {
        DirectorioPublicoService service = new DirectorioPublicoServiceImp(mock(DirectorioPublicoRepository.class));
        Map<String, Object> options = service.opciones();
        assertEquals(Collections.emptyList(), options.get("entes"));
        assertEquals(Collections.emptyList(), options.get("unidades"));
        assertEquals(Collections.emptyList(), service.comboEntePublico());
        assertEquals(Collections.emptyList(), service.comboUnidadAdministrativa());
    }
}

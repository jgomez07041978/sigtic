package mx.gob.tabasco.cmaig.sigtic.sac.service;

import mx.gob.tabasco.cmaig.sigtic.sac.pojo.DirectorioContacto;
import mx.gob.tabasco.cmaig.sigtic.sac.pojo.DirectorioFiltro;
import mx.gob.tabasco.cmaig.sigtic.sac.repository.DirectorioPublicoRepository;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Collator;
import java.util.*;

@Service
@Transactional(value = "catalogosTransactionManager", readOnly = true)
public class DirectorioPublicoServiceImp implements DirectorioPublicoService {
    private final DirectorioPublicoRepository repository;

    public DirectorioPublicoServiceImp(DirectorioPublicoRepository repository) {
        this.repository = repository;
    }

    @Override
    public Page<DirectorioContacto> buscar(DirectorioFiltro filtro) {
        return repository.buscar(filtro);
    }

    @Override
    public Map<String, Object> opciones() {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("entes", comboEntePublico());
        response.put("unidades", comboUnidadAdministrativa());
        return response;
    }

    @Override
    public List<Map<String, Object>> comboEntePublico() {
        List<Map<String, Object>> entes = new ArrayList<>();
        repository.findEntesVigentes().forEach(ente ->
                entes.add(opcion((Long) ente[0], (String) ente[1], null)));
        ordenar(entes);
        return entes;
    }

    @Override
    public List<Map<String, Object>> comboUnidadAdministrativa() {
        List<Map<String, Object>> unidades = new ArrayList<>();
        repository.findUnidadesVigentes().forEach(unidad -> {
            Map<String, Object> item = opcion((Long) unidad[0], (String) unidad[1], (Long) unidad[2]);
            item.put("idPadre", unidad[3]);
            item.put("clave", unidad[4] == null ? "" : unidad[4]);
            unidades.add(item);
        });
        ordenar(unidades);
        return unidades;
    }

    private static void ordenar(List<Map<String, Object>> opciones) {
        Collator collator = Collator.getInstance(new Locale("es", "MX"));
        opciones.sort((a, b) -> collator.compare(a.get("nombre"), b.get("nombre")));
    }

    private static Map<String, Object> opcion(Long id, String nombre, Long ente) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", id);
        result.put("nombre", nombre == null ? "" : nombre);
        if (ente != null) result.put("idEntePublico", ente);
        return result;
    }
}

package mx.gob.tabasco.cmaig.sigtic.sac.repository;

import mx.gob.tabasco.cmaig.sigtic.sac.model.CatUsuarioFoto;
import org.springframework.data.repository.CrudRepository;

import java.util.Optional;

public interface CatUsuarioFotoRepository extends CrudRepository<CatUsuarioFoto, Long> {
    Optional<CatUsuarioFoto> findFirstByCatUsuario_IdUsuarioAndCveEstatusOrderByFechaUltimoCambioDesc(
            Long idUsuario, String cveEstatus);
}

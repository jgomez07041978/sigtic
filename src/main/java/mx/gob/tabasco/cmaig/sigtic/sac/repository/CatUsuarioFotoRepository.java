package mx.gob.tabasco.cmaig.sigtic.sac.repository;

import mx.gob.tabasco.cmaig.sigtic.sac.model.CatUsuarioFoto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CatUsuarioFotoRepository extends JpaRepository<CatUsuarioFoto, Long> {

    List<CatUsuarioFoto> findAllByCatUsuario_IdUsuarioAndCveEstatusOrderByIdUsuarioFotoDesc(Long idUsuario, String cveEstatus);

    Optional<CatUsuarioFoto> findFirstByCatUsuario_IdUsuarioAndCveEstatusOrderByFechaUltimoCambioDesc(Long idUsuario, String cveEstatus);
}
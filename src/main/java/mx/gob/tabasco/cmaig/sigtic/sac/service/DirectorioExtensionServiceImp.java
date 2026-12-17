package mx.gob.tabasco.cmaig.sigtic.sac.service;

import mx.gob.tabasco.cmaig.sigtic.sac.repository.DirectorioPublicoRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DirectorioExtensionServiceImp implements DirectorioExtensionService {
    private final DirectorioPublicoRepository repository;

    public DirectorioExtensionServiceImp(DirectorioPublicoRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(value = "catalogosTransactionManager")
    public String actualizar(Long idUsuarioEntePublico, String extension) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken
                || authentication.getAuthorities().stream()
                    .noneMatch(authority -> "ROLE_ADMIN_SIGTIC".equals(authority.getAuthority())))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo ADMIN_SIGTIC puede editar la extensión.");
        if (idUsuarioEntePublico == null || idUsuarioEntePublico <= 0
                || extension == null || !extension.matches("[0-9]{0,20}"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La extensión debe contener hasta 20 dígitos, o quedar vacía.");
        if (repository.actualizarExtension(idUsuarioEntePublico, extension) != 1)
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Contacto vigente no encontrado.");
        return extension;
    }
}

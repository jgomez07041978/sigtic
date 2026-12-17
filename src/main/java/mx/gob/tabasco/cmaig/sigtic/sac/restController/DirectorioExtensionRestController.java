package mx.gob.tabasco.cmaig.sigtic.sac.restController;

import mx.gob.tabasco.cmaig.sigtic.sac.pojo.DirectorioExtension;
import mx.gob.tabasco.cmaig.sigtic.sac.service.DirectorioExtensionService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import javax.validation.Valid;
import java.util.Collections;
import java.util.Map;

@RestController
@RequestMapping("/api/directorio/contactos")
public class DirectorioExtensionRestController {
    private final DirectorioExtensionService service;

    public DirectorioExtensionRestController(DirectorioExtensionService service) {
        this.service = service;
    }

    @PatchMapping("/{idUsuarioEntePublico}/extension")
    public ResponseEntity<Map<String, String>> actualizar(@PathVariable Long idUsuarioEntePublico,
            @Valid @RequestBody DirectorioExtension request) {
        return ResponseEntity.ok().header("Cache-Control", "no-store")
                .body(Collections.singletonMap("extension",
                        service.actualizar(idUsuarioEntePublico, request.getExtension())));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> error(ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatus())
                .body(Collections.singletonMap("message", exception.getReason()));
    }
}

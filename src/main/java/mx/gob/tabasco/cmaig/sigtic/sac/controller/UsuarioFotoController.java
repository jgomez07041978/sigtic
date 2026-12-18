package mx.gob.tabasco.cmaig.sigtic.sac.controller;

import mx.gob.tabasco.cmaig.sigtic.sac.service.UsuarioFotoService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Objects;

@RestController
@RequestMapping("/api/directorio/fotos")
public class UsuarioFotoController {

    private final UsuarioFotoService usuarioFotoService;

    public UsuarioFotoController(UsuarioFotoService usuarioFotoService) {
        this.usuarioFotoService = usuarioFotoService;
    }

    @GetMapping("/usuario/{idUsuario}")
    public ResponseEntity<List<HashMap<String, Object>>> listar(@PathVariable Long idUsuario) {
        return ResponseEntity.ok(usuarioFotoService.listarFotos(idUsuario));
    }

    @PostMapping("/usuario/{idUsuario}")
    public ResponseEntity<HashMap<String, String>> subir(@PathVariable Long idUsuario,
                                                         @RequestParam("archivo") MultipartFile archivo) {
        String url = usuarioFotoService.guardar(idUsuario, archivo);
        HashMap<String, String> resp = new HashMap<>();
        resp.put("url", url);
        return ResponseEntity.ok(resp);
    }

    @PostMapping("/usuario/{idUsuario}/asignar/{idUsuarioFoto}")
    public ResponseEntity<HashMap<String, Object>> asignar(@PathVariable Long idUsuario,
                                                           @PathVariable Long idUsuarioFoto) {
        return ResponseEntity.ok((HashMap<String, Object>) usuarioFotoService.asignarFotoPerfil(idUsuario, idUsuarioFoto));
    }

    @DeleteMapping("/usuario/{idUsuario}/{idUsuarioFoto}")
    public ResponseEntity<HashMap<String, Object>> eliminar(@PathVariable Long idUsuario,
                                                            @PathVariable Long idUsuarioFoto) {
        return ResponseEntity.ok((HashMap<String, Object>) usuarioFotoService.eliminarFoto(idUsuario, idUsuarioFoto));
    }

    @GetMapping("/{idUsuario}")
    public ResponseEntity<byte[]> fotoPerfilActual(@PathVariable Long idUsuario) {
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .body(usuarioFotoService.obtener(idUsuario));
    }

    @GetMapping("/ver/{idUsuarioFoto}")
    public ResponseEntity<byte[]> verFotoFila(@PathVariable Long idUsuarioFoto) {
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .body(usuarioFotoService.obtenerPorId(idUsuarioFoto));
    }
}
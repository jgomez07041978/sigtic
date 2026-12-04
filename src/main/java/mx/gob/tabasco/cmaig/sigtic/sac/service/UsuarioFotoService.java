package mx.gob.tabasco.cmaig.sigtic.sac.service;

import mx.gob.tabasco.cmaig.sigtic.sac.model.CatUsuario;
import mx.gob.tabasco.cmaig.sigtic.sac.model.CatUsuarioFoto;
import mx.gob.tabasco.cmaig.sigtic.sac.repository.CatUsuarioFotoRepository;
import mx.gob.tabasco.cmaig.sigtic.sac.repository.CatUsuarioRepository;
import mx.gob.tabasco.cmaig.sigtic.sas.security.UserDetailsSesion;
import org.springframework.http.HttpStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Timestamp;
import java.sql.SQLException;
import java.util.Iterator;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
public class UsuarioFotoService {
    private static final Logger LOGGER = LoggerFactory.getLogger(UsuarioFotoService.class);
    private static final int FOTO_ANCHO = 800;
    private static final int FOTO_ALTO = 600;
    private static final long MAX_BYTES = 10L * 1024L * 1024L;
    private static final long MAX_PIXELS = 40000000L;

    private final CatUsuarioFotoRepository fotoRepository;
    private final CatUsuarioRepository usuarioRepository;
    private final Path carpetaFotos;

    public UsuarioFotoService(CatUsuarioFotoRepository fotoRepository,
            CatUsuarioRepository usuarioRepository) {
        this.fotoRepository = fotoRepository;
        this.usuarioRepository = usuarioRepository;
        this.carpetaFotos = Paths.get(System.getProperty("user.dir"), "archivos_sigtic", "usuarios", "fotos")
                .toAbsolutePath().normalize();
    }

    @Transactional(value = "catalogosTransactionManager")
    public String guardar(Long idUsuario, MultipartFile archivo) {
        validarPermiso(idUsuario);
        BufferedImage imagen = leerImagen(archivo);
        String nombreOriginal = limpiarNombre(archivo.getOriginalFilename());
        String nombreInterno = UUID.randomUUID().toString().replace("-", "") + ".jpg";
        Path archivoDestino = carpetaFotos.resolve(nombreInterno).normalize();
        if (!archivoDestino.startsWith(carpetaFotos)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nombre de archivo no válido.");
        }

        BufferedImage imagenAjustada = ajustarA800x600(imagen);
        try {
            Files.createDirectories(carpetaFotos);
            if (!ImageIO.write(imagenAjustada, "jpg", archivoDestino.toFile())) {
                throw new IOException("No hay un codificador JPEG disponible.");
            }
        } catch (IOException | SecurityException e) {
            borrarSilenciosamente(archivoDestino);
            LOGGER.error("No fue posible escribir la foto de usuario en {}", archivoDestino, e);
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "No se pudo escribir en la carpeta " + carpetaFotos + ". Verifica que exista y que Windows permita escribir ahí.", e);
        }

        try {
            CatUsuario usuario = usuarioRepository.findById(idUsuario)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No se encontró el usuario."));
            Timestamp ahora = new Timestamp(System.currentTimeMillis());
            Optional<CatUsuarioFoto> fotoActual = fotoRepository
                    .findFirstByCatUsuario_IdUsuarioAndCveEstatusOrderByFechaUltimoCambioDesc(idUsuario, "VIG");
            if (fotoActual.isPresent()) {
                CatUsuarioFoto anterior = fotoActual.get();
                anterior.setCveEstatus("NOV");
                anterior.setFechaUltimoCambio(ahora);
                anterior.setCveUsuarioMtto(usuarioSesion().getUsername());
                fotoRepository.save(anterior);
            }

            CatUsuarioFoto foto = new CatUsuarioFoto();
            foto.setCatUsuario(usuario);
            foto.setNombreFoto(nombreOriginal);
            foto.setNombreInterno(nombreInterno);
            foto.setRutaFoto(archivoDestino.toString());
            foto.setAncho(FOTO_ANCHO);
            foto.setAlto(FOTO_ALTO);
            foto.setCveEstatus("VIG");
            foto.setCveUsuarioMtto(usuarioSesion().getUsername());
            foto.setFechaRegistro(ahora);
            foto.setFechaUltimoCambio(ahora);
            fotoRepository.save(foto);
            return "/api/directorio/fotos/" + idUsuario;
        } catch (ResponseStatusException e) {
            borrarSilenciosamente(archivoDestino);
            throw e;
        } catch (RuntimeException e) {
            LOGGER.error("La imagen fue escrita, pero no se pudo registrar en CAT_USUARIO_FOTO para ID_USUARIO={}", idUsuario, e);
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "No se pudo insertar en CAT_USUARIO_FOTO. Diagnóstico: " + diagnosticoOracle(e)
                            + ". Revisa la consola de IntelliJ para ver el detalle.", e);
        }
    }

    private String diagnosticoOracle(Throwable error) {
        Throwable causa = error;
        while (causa != null) {
            if (causa instanceof SQLException) {
                SQLException sql = (SQLException) causa;
                if (sql.getErrorCode() != 0) {
                    return String.format(Locale.ROOT, "ORA-%05d (SQLState %s)", sql.getErrorCode(), sql.getSQLState());
                }
                if (StringUtils.hasText(sql.getSQLState())) return "SQLState " + sql.getSQLState();
            }
            causa = causa.getCause();
        }
        return error.getClass().getSimpleName();
    }

    @Transactional(value = "catalogosTransactionManager", readOnly = true)
    public byte[] obtener(Long idUsuario) {
        CatUsuarioFoto foto = fotoRepository
                .findFirstByCatUsuario_IdUsuarioAndCveEstatusOrderByFechaUltimoCambioDesc(idUsuario, "VIG")
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Este usuario aún no tiene foto."));
        Path archivo = Paths.get(foto.getRutaFoto()).toAbsolutePath().normalize();
        if (!archivo.startsWith(carpetaFotos)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No se encontró la foto.");
        }
        try {
            return Files.readAllBytes(archivo);
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No se encontró el archivo de la foto.");
        }
    }

    private void validarPermiso(Long idUsuarioDestino) {
        UserDetailsSesion usuario = usuarioSesion();
        if (usuario.isAdministradorSigtic()) return;
        Long idUsuarioActual = null;
        if (usuario.getCatUsuarioEntePublico() != null && usuario.getCatUsuarioEntePublico().getCatUsuario() != null) {
            idUsuarioActual = usuario.getCatUsuarioEntePublico().getCatUsuario().getIdUsuario();
        }
        if (idUsuarioActual == null && StringUtils.hasText(usuario.getRfc())) {
            idUsuarioActual = usuarioRepository.findByRfc(usuario.getRfc())
                    .map(CatUsuario::getIdUsuario).orElse(null);
        }
        if (idUsuarioActual == null || !idUsuarioActual.equals(idUsuarioDestino)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Solo puedes cargar tu propia foto; una cuenta administradora puede cargar fotos de otros usuarios.");
        }
    }

    private UserDetailsSesion usuarioSesion() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserDetailsSesion)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Inicia sesión para cargar una foto.");
        }
        return (UserDetailsSesion) authentication.getPrincipal();
    }

    private BufferedImage leerImagen(MultipartFile archivo) {
        if (archivo == null || archivo.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selecciona una imagen.");
        }
        if (archivo.getSize() > MAX_BYTES) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "La imagen no debe superar 10 MB.");
        }
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(archivo.getBytes()))) {
            if (input == null) throw new IOException("No se pudo leer la imagen.");
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw new IOException("Formato de imagen no compatible.");
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                String formato = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!"jpeg".equals(formato) && !"jpg".equals(formato) && !"png".equals(formato)) {
                    throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Solo se aceptan imágenes JPG, JPEG o PNG.");
                }
                int ancho = reader.getWidth(0);
                int alto = reader.getHeight(0);
                if (ancho <= 0 || alto <= 0 || (long) ancho * alto > MAX_PIXELS) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La resolución de la imagen es demasiado grande.");
                }
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        } catch (ResponseStatusException e) {
            throw e;
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El archivo no es una imagen JPG o PNG válida.");
        }
    }

    private BufferedImage ajustarA800x600(BufferedImage original) {
        double proporcionObjetivo = (double) FOTO_ANCHO / FOTO_ALTO;
        double proporcionOriginal = (double) original.getWidth() / original.getHeight();
        int x = 0;
        int y = 0;
        int ancho = original.getWidth();
        int alto = original.getHeight();
        if (proporcionOriginal > proporcionObjetivo) {
            ancho = (int) Math.round(original.getHeight() * proporcionObjetivo);
            x = (original.getWidth() - ancho) / 2;
        } else if (proporcionOriginal < proporcionObjetivo) {
            alto = (int) Math.round(original.getWidth() / proporcionObjetivo);
            y = (original.getHeight() - alto) / 2;
        }
        BufferedImage salida = new BufferedImage(FOTO_ANCHO, FOTO_ALTO, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = salida.createGraphics();
        try {
            graphics.setColor(Color.WHITE);
            graphics.fillRect(0, 0, FOTO_ANCHO, FOTO_ALTO);
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.drawImage(original, 0, 0, FOTO_ANCHO, FOTO_ALTO,
                    x, y, x + ancho, y + alto, null);
        } finally {
            graphics.dispose();
        }
        return salida;
    }

    private String limpiarNombre(String original) {
        String nombre = original == null ? "foto" : original.replace('\\', '/');
        nombre = nombre.substring(nombre.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}]", "").trim();
        if (nombre.isEmpty()) nombre = "foto";
        return nombre.length() > 255 ? nombre.substring(nombre.length() - 255) : nombre;
    }

    private void borrarSilenciosamente(Path archivo) {
        try { Files.deleteIfExists(archivo); } catch (IOException ignored) { }
    }
}

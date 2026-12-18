package mx.gob.tabasco.cmaig.sigtic.Utileria;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.Normalizer;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.Period;
import java.util.Base64;
import java.util.Calendar;
import java.util.Date;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

public class Utileria {

    public static String getFileExtension(String pFileName) {
        if (pFileName == null) {
            return "";
        }
        int lastDot = pFileName.lastIndexOf(".");
        if (lastDot != -1 && lastDot != 0) {
            return pFileName.substring(lastDot + 1);
        }
        return "";
    }

    public static void writeFile(byte[] pFile, String nombre, String path) throws IOException {
        Path destino = Paths.get(path).resolve(nombre);
        try (BufferedOutputStream streamKey = new BufferedOutputStream(new FileOutputStream(destino.toFile()))) {
            streamKey.write(pFile);
        }
    }

    public static String capitalize(String texto) {
        if (texto == null || texto.isEmpty()) {
            return texto;
        }
        return texto.substring(0, 1).toUpperCase() + texto.substring(1).toLowerCase();
    }

    public static String encodeImgBase64(String fileRuta) throws IOException {
        if (fileRuta == null) {
            return null;
        }
        File file = new File(fileRuta);
        if (!file.exists()) {
            return null;
        }
        byte[] bytes = Files.readAllBytes(file.toPath());
        return Base64.getEncoder().encodeToString(bytes);
    }

    public static boolean reducirImagen(File file, String path, String nombreArchivoNew,
                                        int ancho, int alto, String formato) {
        try {
            if (file == null || !file.exists()) {
                return false;
            }

            BufferedImage imgOriginal = ImageIO.read(file);
            if (imgOriginal == null) {
                return false;
            }

            int anchoDestino = ancho > 0 ? ancho : imgOriginal.getWidth();
            int altoDestino = alto > 0 ? alto : imgOriginal.getHeight();

            String fmt = (formato == null || formato.trim().isEmpty())
                    ? "jpg"
                    : formato.trim().toLowerCase(Locale.ROOT);
            if ("jpeg".equals(fmt)) {
                fmt = "jpg";
            }
            boolean esPng = "png".equals(fmt);

            int tipoImagen = esPng ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;
            BufferedImage resizedImage = new BufferedImage(anchoDestino, altoDestino, tipoImagen);

            Graphics2D g2d = resizedImage.createGraphics();
            try {
                if (!esPng) {
                    g2d.setColor(Color.WHITE);
                    g2d.fillRect(0, 0, anchoDestino, altoDestino);
                }
                g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2d.drawImage(imgOriginal, 0, 0, anchoDestino, altoDestino, null);
            } finally {
                g2d.dispose();
            }

            Path dirPath = Paths.get(path);
            Files.createDirectories(dirPath);
            File output = dirPath.resolve(nombreArchivoNew).toFile();

            Iterator<ImageWriter> writers = ImageIO.getImageWritersByFormatName(fmt);
            if (!writers.hasNext()) {
                return ImageIO.write(resizedImage, esPng ? "png" : "jpg", output);
            }

            ImageWriter writer = writers.next();
            try (FileOutputStream fos = new FileOutputStream(output);
                 ImageOutputStream ios = ImageIO.createImageOutputStream(fos)) {

                writer.setOutput(ios);
                ImageWriteParam param = writer.getDefaultWriteParam();
                if (param.canWriteCompressed() && !esPng) {
                    param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                    param.setCompressionQuality(0.82f);
                }
                writer.write(null, new IIOImage(resizedImage, null, null), param);
            } finally {
                writer.dispose();
            }

            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    public static String sexoCurp(String curp) {
        char sexoChar = curp.charAt(10);
        return String.valueOf(sexoChar);
    }

    public static Integer edadCurp(String curp) {
        String fechaCurp = curp.substring(4, 10);
        int anio = Integer.parseInt(fechaCurp.substring(0, 2));
        int mes = Integer.parseInt(fechaCurp.substring(2, 4));
        int dia = Integer.parseInt(fechaCurp.substring(4, 6));

        int anioActual = LocalDate.now().getYear() % 100;
        int siglo = (anio > anioActual) ? 1900 : 2000;
        anio = siglo + anio;

        LocalDate fechaNac = LocalDate.of(anio, mes, dia);
        return Period.between(fechaNac, LocalDate.now()).getYears();
    }

    public static Date truncarFecha(Date fecha) {
        Calendar cal = Calendar.getInstance();
        cal.setTime(fecha);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTime();
    }

    public static String generateQrBase64(String text, int size) throws Exception {
        QRCodeWriter qrWriter = new QRCodeWriter();

        Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
        hints.put(EncodeHintType.CHARACTER_SET, StandardCharsets.UTF_8.name());
        hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
        hints.put(EncodeHintType.MARGIN, 1);

        BitMatrix bitMatrix;
        try {
            bitMatrix = qrWriter.encode(text, BarcodeFormat.QR_CODE, size, size, hints);
        } catch (WriterException e) {
            throw new RuntimeException("Error al codificar QR", e);
        }

        BufferedImage qrImage = MatrixToImageWriter.toBufferedImage(bitMatrix);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(qrImage, "PNG", baos);
        return Base64.getEncoder().encodeToString(baos.toByteArray());
    }

    public static void generarQR(String texto, int size, String rutaArchivo)
            throws WriterException, IOException {
        Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
        hints.put(EncodeHintType.CHARACTER_SET, StandardCharsets.UTF_8.name());
        hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.H);
        hints.put(EncodeHintType.MARGIN, 1);

        QRCodeWriter qrWriter = new QRCodeWriter();
        BitMatrix bitMatrix = qrWriter.encode(texto, BarcodeFormat.QR_CODE, size, size, hints);

        Path targetPath = FileSystems.getDefault().getPath(rutaArchivo);
        if (targetPath.getParent() != null) {
            Files.createDirectories(targetPath.getParent());
        }
        try (OutputStream out = Files.newOutputStream(targetPath)) {
            MatrixToImageWriter.writeToStream(bitMatrix, "PNG", out);
        }
    }

    public static String quitarAcentos(String texto) {
        if (texto == null) {
            return null;
        }
        String normalized = Normalizer.normalize(texto, Normalizer.Form.NFD);
        return normalized.replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
    }

    public static boolean isLong(BigDecimal valor) {
        if (valor == null) {
            return false;
        }
        try {
            valor.longValueExact();
            return true;
        } catch (ArithmeticException ex) {
            return false;
        }
    }

    public static boolean isLong(String valor) {
        if (valor == null || valor.trim().isEmpty()) {
            return false;
        }
        try {
            Long.parseLong(valor.trim());
            return true;
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    public static boolean isBigDecimal(String valor) {
        if (valor == null || valor.trim().isEmpty()) {
            return false;
        }
        try {
            new BigDecimal(valor.trim());
            return true;
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    public static boolean validarFecha(String fecha, String mascara) {
        if (fecha == null || mascara == null || fecha.trim().isEmpty() || mascara.trim().isEmpty()) {
            return false;
        }
        try {
            SimpleDateFormat sdf = new SimpleDateFormat(mascara.trim());
            sdf.setLenient(false);
            sdf.parse(fecha.trim());
            return true;
        } catch (ParseException ex) {
            return false;
        }
    }

    public static boolean validarExpresionRegular(String valor, String expresion) {
        if (valor == null || expresion == null) {
            return false;
        }
        try {
            return Pattern.matches(expresion, valor);
        } catch (Exception ex) {
            return false;
        }
    }

    public static int longitudExtension(String valor) {
        if (valor == null || !valor.contains(".")) {
            return 0;
        }
        String[] partes = valor.split("\\.");
        return partes.length > 1 ? partes[1].length() : 0;
    }

    public static boolean validaTipoValor(String tipo, String valor, String mascara) {
        if (tipo == null) {
            return false;
        }
        if (valor == null || valor.trim().isEmpty()) {
            return true;
        }
        String val = valor.trim();
        switch (tipo) {
            case "D":
                return mascara != null && validarFecha(val, mascara);
            case "N":
                return isBigDecimal(val);
            case "I":
                return isLong(val);
            case "V":
                return mascara == null || mascara.trim().isEmpty() || validarExpresionRegular(val, mascara);
            default:
                return true;
        }
    }
}
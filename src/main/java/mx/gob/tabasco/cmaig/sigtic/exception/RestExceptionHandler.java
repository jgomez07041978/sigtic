package mx.gob.tabasco.cmaig.sigtic.exception;


import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.Date;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.stream.Collectors;

@Slf4j
@ControllerAdvice
public class RestExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(NoSuchElementException.class)
    protected ResponseEntity<ErrorResponse> handleException(NoSuchElementException exc) {
        log.warn("Recurso no encontrado (NoSuchElement): {}", exc.getMessage());
        return buildResponseEntity(HttpStatus.BAD_REQUEST, exc);
    }

    @ExceptionHandler(NotFoundException.class)
    protected ResponseEntity<ErrorResponse> handleException(NotFoundException exc) {
        log.warn("NotFoundException: {}", exc.getMessage());
        return buildResponseEntity(HttpStatus.NOT_FOUND, exc);
    }

    @ExceptionHandler(BadRequestException.class)
    protected ResponseEntity<ErrorResponse> handleException(BadRequestException exc) {
        log.warn("BadRequestException: {}", exc.getMessage());
        return buildResponseEntity(HttpStatus.BAD_REQUEST, exc);
    }

    @ExceptionHandler(DuplicateKeyException.class)
    protected ResponseEntity<ErrorResponse> handleException(DuplicateKeyException exc) {
        log.warn("DuplicateKeyException: {}", exc.getMessage());
        return buildResponseEntity(HttpStatus.BAD_REQUEST, exc);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    protected ResponseEntity<ErrorResponse> handleException(IllegalArgumentException exc) {
        log.warn("IllegalArgumentException: {}", exc.getMessage());
        return buildResponseEntity(HttpStatus.BAD_REQUEST, exc);
    }

    @ExceptionHandler(InvalidDataException.class)
    protected ResponseEntity<ErrorResponse> handleException(InvalidDataException exc) {
        List<String> errors = exc.getResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.toList());
        log.warn("Datos inválidos: {}", errors);
        return buildResponseEntity(HttpStatus.BAD_REQUEST, new RuntimeException("Los datos enviados son invalidos"), errors);
    }

    /* Aplica cuando se envia un argumento invalido. Ejemplo String por Integer */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    protected ResponseEntity<ErrorResponse> handleException(MethodArgumentTypeMismatchException exc) {
        log.warn("Tipo de argumento inválido: {}", exc.getMessage());
        return buildResponseEntity(HttpStatus.BAD_REQUEST, new RuntimeException("Tipo de Argumento Invalido"));
    }

    @ExceptionHandler(Exception.class)
    protected ResponseEntity<ErrorResponse> handleException(Exception exc) {
        // Aquí es donde se perdía el error: ahora sí imprime la causa completa en consola/log
        log.error("Error interno no controlado: ", exc);
        return buildResponseEntity(
                HttpStatus.INTERNAL_SERVER_ERROR,
                new RuntimeException("Se presento un problema, reportelo e intente luego")
        );
    }

    private ResponseEntity<ErrorResponse> buildResponseEntity(HttpStatus httpStatus, Exception exc) {
        return buildResponseEntity(httpStatus, exc, null);
    }

    private ResponseEntity<ErrorResponse> buildResponseEntity(HttpStatus httpStatus, Exception exc, List<String> errors) {
        ErrorResponse error = new ErrorResponse();
        error.setMessage(exc.getMessage());
        error.setStatus(httpStatus.value());
        error.setTimestamp(new Date());
        error.setErrors(errors);

        return new ResponseEntity<>(error, httpStatus);
    }
}
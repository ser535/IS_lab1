package ru.itmo.khlopensky.controller;

import com.fasterxml.jackson.core.exc.InputCoercionException;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import jakarta.persistence.OptimisticLockException;
import jakarta.validation.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;
import java.util.Map;
import java.util.stream.Collectors;

@RestControllerAdvice
public class ApiExceptionHandler {
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<?> validation(MethodArgumentNotValidException exception) {
        String message = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage()).collect(Collectors.joining("; "));
        return error(HttpStatus.BAD_REQUEST, message);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<?> status(ResponseStatusException exception) {
        return error(exception.getStatusCode(), exception.getReason());
    }

    @ExceptionHandler({IllegalArgumentException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<?> argument(Exception exception) {
        return error(HttpStatus.BAD_REQUEST, "Некорректное значение параметра: " + exception.getMessage());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<?> unreadable(HttpMessageNotReadableException exception) {
        String field = "";
        Class<?> type = null;
        for (Throwable cause = exception.getCause(); cause != null; cause = cause.getCause()) {
            if (cause instanceof JsonMappingException mapping && field.isEmpty()) {
                field = mapping.getPath().stream()
                        .map(reference -> reference.getFieldName() == null
                                ? "[" + reference.getIndex() + "]" : reference.getFieldName())
                        .collect(Collectors.joining("."));
            }
            if (cause instanceof MismatchedInputException mismatch) type = mismatch.getTargetType();
            if (cause instanceof InputCoercionException coercion) type = coercion.getTargetType();
        }
        String message = "Некорректное значение в JSON";
        if (type == Long.class || type == long.class) {
            message = "Ожидается целое число от " + Long.MIN_VALUE + " до " + Long.MAX_VALUE;
        } else if (type == Integer.class || type == int.class) {
            message = "Ожидается целое число от " + Integer.MIN_VALUE + " до " + Integer.MAX_VALUE;
        } else if (type == Float.class || type == float.class) {
            message = "Ожидается конечное число в диапазоне Float";
        } else if (type == Double.class || type == double.class) {
            message = "Ожидается конечное число в диапазоне Double";
        }
        return error(HttpStatus.BAD_REQUEST, field.isEmpty() ? "Не удалось прочитать JSON запроса" : field + ": " + message);
    }

    @ExceptionHandler({OptimisticLockException.class, ObjectOptimisticLockingFailureException.class})
    public ResponseEntity<?> conflict() {
        return error(HttpStatus.CONFLICT, "Объект уже изменён другим пользователем. Откройте его заново.");
    }

    @ExceptionHandler({DataIntegrityViolationException.class, ConstraintViolationException.class, TransactionSystemException.class})
    public ResponseEntity<?> integrity() {
        return error(HttpStatus.CONFLICT, "Изменение не сохранено: проверьте ограничения полей и существование выбранных объектов. Обновите данные.");
    }

    private ResponseEntity<?> error(HttpStatusCode status, String message) {
        return ResponseEntity.status(status).body(Map.of("message", message == null ? "Ошибка запроса" : message));
    }
}

package com.gradeflow.server.api;

import com.gradeflow.exception.DuplicateRollNumberException;
import com.gradeflow.exception.ExportException;
import com.gradeflow.exception.GradeFlowException;
import com.gradeflow.exception.StudentNotFoundException;
import com.gradeflow.exception.ValidationException;
import com.gradeflow.server.api.ApiModels.ErrorDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.Map;

/**
 * Turns exceptions into plain-language JSON errors: {@code {"message": "...", "fieldErrors": {...}}}.
 * Technical details go to the server log only.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(ValidationException.class)
    public ResponseEntity<ErrorDto> validation(ValidationException e) {
        Map<String, String> errors = e.getFieldErrors();
        String message = errors.size() == 1 ? errors.values().iterator().next()
                : "Please correct the highlighted fields.";
        return error(HttpStatus.BAD_REQUEST, message, errors);
    }

    @ExceptionHandler(StudentNotFoundException.class)
    public ResponseEntity<ErrorDto> notFound(StudentNotFoundException e) {
        return error(HttpStatus.NOT_FOUND, e.getMessage(), Map.of());
    }

    @ExceptionHandler(DuplicateRollNumberException.class)
    public ResponseEntity<ErrorDto> duplicate(DuplicateRollNumberException e) {
        return error(HttpStatus.CONFLICT, e.getMessage(), Map.of());
    }

    @ExceptionHandler(ExportException.class)
    public ResponseEntity<ErrorDto> export(ExportException e) {
        LOG.warn("Export failed", e);
        return error(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage(), Map.of());
    }

    @ExceptionHandler(GradeFlowException.class)
    public ResponseEntity<ErrorDto> gradeflow(GradeFlowException e) {
        LOG.error("Request failed", e);
        return error(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage(), Map.of());
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ErrorDto> conflict(IllegalStateException e) {
        return error(HttpStatus.CONFLICT, e.getMessage(), Map.of());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorDto> badRequest(IllegalArgumentException e) {
        return error(HttpStatus.BAD_REQUEST, e.getMessage(), Map.of());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorDto> unreadable(HttpMessageNotReadableException e) {
        return error(HttpStatus.BAD_REQUEST, "The request could not be read.", Map.of());
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorDto> tooLarge(MaxUploadSizeExceededException e) {
        return error(HttpStatus.PAYLOAD_TOO_LARGE, "The file is too large (5 MB at most).", Map.of());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorDto> unexpected(Exception e) {
        if (e instanceof ErrorResponse response) { // Spring's own errors (404, 405, ...) keep their status
            HttpStatusCode status = response.getStatusCode();
            return ResponseEntity.status(status).body(new ErrorDto(response.getBody().getTitle(), Map.of()));
        }
        LOG.error("Unexpected error", e);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong on the server. Please try again.",
                Map.of());
    }

    private static ResponseEntity<ErrorDto> error(HttpStatus status, String message, Map<String, String> fieldErrors) {
        return ResponseEntity.status(status).body(new ErrorDto(message, fieldErrors));
    }
}

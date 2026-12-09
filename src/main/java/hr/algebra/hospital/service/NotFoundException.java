package hr.algebra.hospital.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class NotFoundException extends RuntimeException {
    public NotFoundException(String entity, Long id) {
        super(entity + " " + id + " was not found");
    }

    public NotFoundException(String message) {
        super(message);
    }
}

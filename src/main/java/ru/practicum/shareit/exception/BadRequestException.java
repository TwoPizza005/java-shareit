package ru.practicum.shareit.exception;

/** Некорректные входные данные, которые нельзя проверить аннотациями (400). */
public class BadRequestException extends RuntimeException {
    public BadRequestException(String message) {
        super(message);
    }
}

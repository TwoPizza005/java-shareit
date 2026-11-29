package ru.practicum.shareit.booking;

import ru.practicum.shareit.exception.BadRequestException;

/**
 * Значения параметра state в слое представления.
 * Отличаются от BookingStatus: это не статус брони, а фильтр выборки.
 */
public enum BookingState {
    ALL,
    CURRENT,
    PAST,
    FUTURE,
    WAITING,
    REJECTED;

    public static BookingState from(String value) {
        if (value == null || value.isBlank()) {
            return ALL;
        }
        for (BookingState state : values()) {
            if (state.name().equalsIgnoreCase(value.trim())) {
                return state;
            }
        }
        throw new BadRequestException("Неизвестное состояние бронирования: " + value
                + ". Допустимы: ALL, CURRENT, PAST, FUTURE, WAITING, REJECTED");
    }
}

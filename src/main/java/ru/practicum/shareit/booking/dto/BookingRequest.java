package ru.practicum.shareit.booking.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

/** Тело POST /bookings. Статус клиент задать не может — только владелец через PATCH. */
@Data
public class BookingRequest {

    @NotNull(message = "Не указан id вещи")
    private Long itemId;

    @NotNull(message = "Не указано время начала бронирования")
    private LocalDateTime start;

    @NotNull(message = "Не указано время окончания бронирования")
    private LocalDateTime end;
}

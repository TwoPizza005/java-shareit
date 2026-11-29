package ru.practicum.shareit.booking.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Краткая сводка о бронировании: попадать в ответ целиком нельзя,
 * иначе ItemDto и BookingDto зациклятся друг на друге.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class BookingShortDto {
    private Long id;

    private LocalDateTime start;

    private LocalDateTime end;

    private Long bookerId;
}

package ru.practicum.shareit.booking.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.time.Duration;
import java.time.LocalDateTime;

@Data
public class BookItemRequestDto {

    private static final Duration MAX_START_SKEW = Duration.ofSeconds(30);

    @Positive(message = "itemId должен быть положительным")
    private long itemId;

    @NotNull(message = "Не указано время начала бронирования")
    private LocalDateTime start;

    @NotNull(message = "Не указано время окончания бронирования")
    private LocalDateTime end;

    @JsonIgnore
    @AssertTrue(message = "Время окончания бронирования должно быть позже времени начала")
    public boolean isRangeValid() {
        return start == null || end == null || end.isAfter(start);
    }

    @JsonIgnore
    @AssertTrue(message = "Нельзя забронировать вещь на прошедшее время")
    public boolean isStartNotInThePast() {
        return start == null || !start.isBefore(LocalDateTime.now().minus(MAX_START_SKEW));
    }
}

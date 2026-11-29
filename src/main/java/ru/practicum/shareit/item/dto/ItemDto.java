package ru.practicum.shareit.item.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import ru.practicum.shareit.booking.dto.BookingShortDto;

import java.util.List;

@Data
public class ItemDto {
    private Long id;

    @NotBlank(message = "Название не может быть пустым")
    private String name;

    @NotBlank(message = "Описание не может быть пустым")
    private String description;

    @NotNull(message = "Поле available обязательно")
    private Boolean available;

    /** запрос, в ответ на который появилась вещь (null, если вещь создана сама по себе) */
    private Long requestId;

    /** заполняются только для владельца вещи */
    private BookingShortDto lastBooking;

    private BookingShortDto nextBooking;

    private List<BookingShortDto> bookings;

    private List<CommentDto> comments;
}

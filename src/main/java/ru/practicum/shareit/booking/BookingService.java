package ru.practicum.shareit.booking;

import ru.practicum.shareit.booking.dto.BookingDto;
import ru.practicum.shareit.booking.dto.BookingRequest;

import java.util.List;

public interface BookingService {

    BookingDto create(Long userId, BookingRequest request);

    BookingDto approve(Long userId, Long bookingId, boolean approved);

    BookingDto getById(Long userId, Long bookingId);

    /** бронирования пользователя как арендатора */
    List<BookingDto> getAllByBooker(Long userId, String state);

    /** бронирования всех вещей пользователя как владельца */
    List<BookingDto> getAllByItemOwner(Long userId, String state);
}

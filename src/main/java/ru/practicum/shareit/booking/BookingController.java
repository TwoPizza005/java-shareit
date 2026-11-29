package ru.practicum.shareit.booking;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ru.practicum.shareit.booking.dto.BookingDto;
import ru.practicum.shareit.booking.dto.BookingRequest;

import java.util.List;

@RestController
@RequestMapping("/bookings")
@RequiredArgsConstructor
public class BookingController {

    private static final String USER_HEADER = "X-Sharer-User-Id";

    private final BookingService service;

    /** создать бронирование (статус WAITING) */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookingDto create(@RequestHeader(USER_HEADER) Long userId,
                             @Valid @RequestBody BookingRequest request) {
        return service.create(userId, request);
    }

    /** подтвердить или отклонить бронирование — только владелец вещи */
    @PatchMapping("/{bookingId}")
    public BookingDto approve(@RequestHeader(USER_HEADER) Long userId,
                              @PathVariable Long bookingId,
                              @RequestParam boolean approved) {
        return service.approve(userId, bookingId, approved);
    }

    @GetMapping("/{bookingId}")
    public BookingDto get(@RequestHeader(USER_HEADER) Long userId,
                          @PathVariable Long bookingId) {
        return service.getById(userId, bookingId);
    }

    /** мои бронирования (я — арендатор) */
    @GetMapping
    public List<BookingDto> getAll(@RequestHeader(USER_HEADER) Long userId,
                                   @RequestParam(required = false, defaultValue = "ALL") String state) {
        return service.getAllByBooker(userId, state);
    }

    /** бронирования всех моих вещей (я — владелец) */
    @GetMapping("/owner")
    public List<BookingDto> getAllForOwner(@RequestHeader(USER_HEADER) Long userId,
                                           @RequestParam(required = false, defaultValue = "ALL") String state) {
        return service.getAllByItemOwner(userId, state);
    }
}

package ru.practicum.shareit.booking;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.practicum.shareit.booking.dto.BookingDto;
import ru.practicum.shareit.booking.dto.BookingRequest;
import ru.practicum.shareit.exception.BadRequestException;
import ru.practicum.shareit.exception.ForbiddenException;
import ru.practicum.shareit.exception.NotFoundException;
import ru.practicum.shareit.item.ItemRepository;
import ru.practicum.shareit.item.model.Item;
import ru.practicum.shareit.user.User;
import ru.practicum.shareit.user.UserRepository;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class BookingServiceImpl implements BookingService {
    private static final Duration MAX_START_SKEW = Duration.ofSeconds(30);

    private final BookingRepository bookingRepository;
    private final ItemRepository itemRepository;
    private final UserRepository userRepository;

    @Override
    @Transactional
    public BookingDto create(Long userId, BookingRequest request) {
        User booker = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("Пользователь не найден: " + userId));
        Item item = itemRepository.findById(request.getItemId())
                .orElseThrow(() -> new NotFoundException("Вещь не найдена: " + request.getItemId()));

        if (userId.equals(item.getOwner())) {
            throw new ForbiddenException("Нельзя забронировать собственную вещь: " + item.getId());
        }
        if (!Boolean.TRUE.equals(item.getAvailable())) {
            throw new BadRequestException("Вещь недоступна для бронирования: " + item.getId());
        }

        LocalDateTime start = request.getStart();
        LocalDateTime end = request.getEnd();
        if (start == null || end == null) {
            throw new BadRequestException("Не заданы время начала и/или окончания бронирования");
        }
        if (!end.isAfter(start)) {
            throw new BadRequestException("Время окончания бронирования должно быть позже времени начала");
        }
        if (start.isBefore(LocalDateTime.now().minus(MAX_START_SKEW))) {
            throw new BadRequestException("Нельзя забронировать вещь на прошедшее время: " + start);
        }

        Booking booking = new Booking();
        booking.setStart(start);
        booking.setEnd(end);
        booking.setItem(item);
        booking.setBooker(booker);
        booking.setStatus(BookingStatus.WAITING);
        booking.setCreated(LocalDateTime.now());

        return BookingMapper.toDto(bookingRepository.save(booking));
    }

    @Override
    @Transactional
    public BookingDto approve(Long userId, Long bookingId, boolean approved) {
        Booking booking = getBookingOrThrow(bookingId);
        if (!booking.isOwner(userId)) {
            throw new ForbiddenException("Изменить статус бронирования может только владелец вещи");
        }
        if (booking.getStatus() != BookingStatus.WAITING) {
            throw new BadRequestException("Бронирование с id=" + bookingId
                    + " уже обработано, подтвердить или отклонить можно только WAITING");
        }
        booking.setStatus(approved ? BookingStatus.APPROVED : BookingStatus.REJECTED);
        return BookingMapper.toDto(bookingRepository.save(booking));
    }

    @Override
    @Transactional(readOnly = true)
    public BookingDto getById(Long userId, Long bookingId) {
        Booking booking = getBookingOrThrow(bookingId);
        checkBooker(booking, userId);
        return BookingMapper.toDto(booking);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookingDto> getAllByBooker(Long userId, String state) {
        BookingState bookingState = BookingState.from(state);
        LocalDateTime now = LocalDateTime.now();
        List<Booking> bookings = switch (bookingState) {
            case CURRENT -> bookingRepository.findCurrentByBooker(userId, BookingStatus.APPROVED, now);
            case PAST -> bookingRepository.findPastByBooker(userId, BookingStatus.APPROVED, now);
            case FUTURE -> bookingRepository.findFutureByBooker(userId, BookingStatus.APPROVED, now);
            case WAITING -> bookingRepository.findByBookerAndStatus(userId, BookingStatus.WAITING);
            case REJECTED -> bookingRepository.findByBookerAndStatus(userId, BookingStatus.REJECTED);
            case ALL -> bookingRepository.findAllByBooker(userId);
        };
        return BookingMapper.toDtoList(bookings);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookingDto> getAllByItemOwner(Long userId, String state) {
        BookingState bookingState = BookingState.from(state);
        if (!itemRepository.existsByOwner(userId)) {
            throw new NotFoundException("У пользователя " + userId + " нет ни одной вещи");
        }
        LocalDateTime now = LocalDateTime.now();
        List<Booking> bookings = switch (bookingState) {
            case CURRENT -> bookingRepository.findCurrentByItemOwner(userId, BookingStatus.APPROVED, now);
            case PAST -> bookingRepository.findPastByItemOwner(userId, BookingStatus.APPROVED, now);
            case FUTURE -> bookingRepository.findFutureByItemOwner(userId, BookingStatus.APPROVED, now);
            case WAITING -> bookingRepository.findByItemOwnerAndStatus(userId, BookingStatus.WAITING);
            case REJECTED -> bookingRepository.findByItemOwnerAndStatus(userId, BookingStatus.REJECTED);
            case ALL -> bookingRepository.findAllByItemOwner(userId);
        };
        return BookingMapper.toDtoList(bookings);
    }

    private Booking getBookingOrThrow(Long bookingId) {
        return bookingRepository.findById(bookingId)
                .orElseThrow(() -> new NotFoundException("Бронирование не найдено: " + bookingId));
    }

    private void checkBooker(Booking booking, Long userId) {
        if (!booking.isBooker(userId) && !booking.isOwner(userId)) {
            throw new ForbiddenException("Бронирование " + booking.getId()
                    + " доступно только автору бронирования и владельцу вещи");
        }
    }
}

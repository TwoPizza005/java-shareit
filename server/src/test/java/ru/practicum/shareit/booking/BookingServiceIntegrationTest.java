package ru.practicum.shareit.booking;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import ru.practicum.shareit.booking.dto.BookingDto;
import ru.practicum.shareit.booking.dto.BookingRequest;
import ru.practicum.shareit.exception.BadRequestException;
import ru.practicum.shareit.exception.ForbiddenException;
import ru.practicum.shareit.exception.NotFoundException;
import ru.practicum.shareit.item.dto.ItemDto;
import ru.practicum.shareit.item.ItemRepository;
import ru.practicum.shareit.item.ItemService;
import ru.practicum.shareit.user.UserRepository;
import ru.practicum.shareit.user.UserService;
import ru.practicum.shareit.user.dto.UserDto;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Transactional
@SpringBootTest
class BookingServiceIntegrationTest {

    @Autowired
    private BookingService service;

    @Autowired
    private ItemService itemService;

    @Autowired
    private UserService userService;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private ItemRepository itemRepository;

    @Autowired
    private UserRepository userRepository;

    private Long owner;
    private Long renter;
    private Long stranger;
    private Long itemId;

    @BeforeEach
    void setUp() {
        owner = createUser("Хозяин", "own@b16.ru");
        renter = createUser("Снимаю", "rent@b16.ru");
        stranger = createUser("Прохожий", "pass@b16.ru");
        itemId = createItem();
    }

    @Test
    void createStoresWaitingBookingAndReservesNothing() {
        BookingDto dto = service.create(renter, request(itemId, plusHours(2), plusHours(4)));

        assertThat(dto.getId()).isNotNull();
        assertThat(dto.getStatus()).isEqualTo(BookingStatus.WAITING);
        assertThat(dto.getItem().getId()).isEqualTo(itemId);
        assertThat(dto.getBooker().getId()).isEqualTo(renter);
    }

    @Test
    void createValidatesItemOwnerAvailabilityAndDates() {
        assertThatThrownBy(() -> service.create(owner, request(itemId, plusHours(1), plusHours(2))))
                .isInstanceOf(ForbiddenException.class);

        assertThatThrownBy(() -> service.create(renter, request(98_765L, plusHours(1), plusHours(2))))
                .isInstanceOf(NotFoundException.class);

        assertThatThrownBy(() -> service.create(42_4242L, request(itemId, plusHours(1), plusHours(2))))
                .isInstanceOf(NotFoundException.class);

        LocalDateTime past = LocalDateTime.now().minusMinutes(10);
        assertThatThrownBy(() -> service.create(renter, request(itemId, past, past.plusHours(1))))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("прошедшее");

        LocalDateTime start = plusHours(3);
        assertThatThrownBy(() -> service.create(renter, request(itemId, start, start)))
                .isInstanceOf(BadRequestException.class);

        assertThatThrownBy(() -> service.create(renter, request(itemId, null, plusHours(2))))
                .isInstanceOf(BadRequestException.class);

        ItemDto off = new ItemDto();
        off.setAvailable(false);
        itemService.update(owner, itemId, off);
        assertThatThrownBy(() -> service.create(renter, request(itemId, plusHours(1), plusHours(2))))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("недоступна");
    }

    @Test
    void approveOnlyByOwnerAndOnlyFromWaiting() {
        long id = service.create(renter, request(itemId, plusHours(1), plusHours(2))).getId();

        assertThatThrownBy(() -> service.approve(renter, id, true))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.approve(stranger, id, true))
                .isInstanceOf(ForbiddenException.class);
        assertThat(service.approve(owner, id, true).getStatus()).isEqualTo(BookingStatus.APPROVED);
        assertThatThrownBy(() -> service.approve(owner, id, false))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("WAITING");
        assertThatThrownBy(() -> service.approve(owner, 98_765L, true))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void rejectKeepsBookingHistory() {
        long id = service.create(renter, request(itemId, plusHours(1), plusHours(2))).getId();

        assertThat(service.approve(owner, id, false).getStatus()).isEqualTo(BookingStatus.REJECTED);
        assertThat(service.getAllByBooker(renter, "rejected")).hasSize(1);
        assertThat(service.getAllByBooker(renter, "waiting")).isEmpty();
    }

    @Test
    void getByIdAccessMatrix() {
        long id = service.create(renter, request(itemId, plusHours(1), plusHours(2))).getId();

        assertThat(service.getById(renter, id).getId()).isEqualTo(id);
        assertThat(service.getById(owner, id).getId()).isEqualTo(id);
        assertThatThrownBy(() -> service.getById(stranger, id)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.getById(renter, 98_765L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void stateFiltersOnBothSides() {
        long waiting = service.create(renter, request(itemId, plusHours(30), plusHours(31))).getId();
        long future = service.create(renter, request(itemId, plusHours(5), plusHours(6))).getId();
        approveAll(future);
        long current = seed(plusHours(-1), plusHours(1), BookingStatus.APPROVED);
        long past = seed(plusHours(-8), plusHours(-7), BookingStatus.APPROVED);
        long rejected = seed(plusHours(-20), plusHours(-19), BookingStatus.REJECTED);

        assertThat(ids(service.getAllByBooker(renter, "all")))
                .containsExactly(waiting, future, current, past, rejected);
        assertThat(ids(service.getAllByBooker(renter, "CURRENT"))).containsExactly(current);
        assertThat(ids(service.getAllByBooker(renter, "future"))).containsExactly(future);
        assertThat(ids(service.getAllByBooker(renter, "past"))).containsExactly(past);
        assertThat(ids(service.getAllByBooker(renter, "waiting"))).containsExactly(waiting);
        assertThat(ids(service.getAllByBooker(renter, "rejected"))).containsExactly(rejected);

        assertThat(ids(service.getAllByItemOwner(owner, "all")))
                .containsExactly(waiting, future, current, past, rejected);
        assertThat(ids(service.getAllByItemOwner(owner, "waiting"))).containsExactly(waiting);

        assertThatThrownBy(() -> service.getAllByBooker(renter, "somehow"))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.getAllByItemOwner(stranger, "all"))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void ownerWithoutItemsAndUnknownUser() {
        assertThatThrownBy(() -> service.getAllByItemOwner(renter, "all"))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.getAllByItemOwner(42_4242L, "all"))
                .isInstanceOf(NotFoundException.class);
    }

    private long seed(LocalDateTime start, LocalDateTime end, BookingStatus status) {
        Booking booking = new Booking();
        booking.setItem(itemRepository.findById(itemId).orElseThrow());
        booking.setBooker(userRepository.findById(renter).orElseThrow());
        booking.setStart(start);
        booking.setEnd(end);
        booking.setStatus(status);
        booking.setCreated(LocalDateTime.now());
        return bookingRepository.save(booking).getId();
    }

    private void approveAll(long... bookingIds) {
        for (long id : bookingIds) {
            service.approve(owner, id, true);
        }
    }

    private List<Long> ids(List<BookingDto> bookings) {
        return bookings.stream().map(BookingDto::getId).toList();
    }

    private Long createUser(String name, String email) {
        UserDto dto = new UserDto();
        dto.setName(name);
        dto.setEmail(email);
        return userService.create(dto).getId();
    }

    private Long createItem() {
        ItemDto dto = new ItemDto();
        dto.setName("Лестница");
        dto.setDescription("Приставная");
        dto.setAvailable(true);
        return itemService.create(owner, dto).getId();
    }

    private BookingRequest request(Long itemId, LocalDateTime start, LocalDateTime end) {
        BookingRequest request = new BookingRequest();
        request.setItemId(itemId);
        request.setStart(start);
        request.setEnd(end);
        return request;
    }

    private LocalDateTime plusHours(long hours) {
        return LocalDateTime.now().plusHours(hours);
    }
}

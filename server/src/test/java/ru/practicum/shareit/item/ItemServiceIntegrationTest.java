package ru.practicum.shareit.item;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import ru.practicum.shareit.booking.Booking;
import ru.practicum.shareit.booking.BookingRepository;
import ru.practicum.shareit.booking.BookingStatus;
import ru.practicum.shareit.exception.BadRequestException;
import ru.practicum.shareit.exception.ForbiddenException;
import ru.practicum.shareit.exception.NotFoundException;
import ru.practicum.shareit.item.dto.CommentDto;
import ru.practicum.shareit.item.dto.ItemDto;
import ru.practicum.shareit.item.model.Item;
import ru.practicum.shareit.request.ItemRequestService;
import ru.practicum.shareit.request.dto.ItemRequestDto;
import ru.practicum.shareit.user.User;
import ru.practicum.shareit.user.UserRepository;
import ru.practicum.shareit.user.UserService;
import ru.practicum.shareit.user.dto.UserDto;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Transactional
@SpringBootTest
class ItemServiceIntegrationTest {

    @Autowired
    private ItemService service;

    @Autowired
    private UserService userService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ItemRepository itemRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private ItemRequestService requestService;

    private Long owner;
    private Long renter;
    private Long stranger;
    private Long itemId;

    @BeforeEach
    void setUp() {
        owner = createUser("Владелец", "owner@sprint16.ru");
        renter = createUser("Арендатор", "renter@sprint16.ru");
        stranger = createUser("Посторонний", "stranger@sprint16.ru");
        itemId = createItem(owner, "Дрель-интегр", "Интеграционное описание");
    }

    @Test
    void createAssignsOwnerAndRejectsUnknownUser() {
        ItemDto dto = itemDto("Перфоратор", " тяжёлый ", true);

        ItemDto created = service.create(renter, dto);

        assertThat(created.getId()).isNotNull();
        assertThat(itemRepository.findById(created.getId()).orElseThrow().getOwner()).isEqualTo(renter);

        assertThatThrownBy(() -> service.create(42_4242L, itemDto("X", "Y", true)))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void createWithUnknownRequestIsRejected() {
        ItemDto dto = itemDto("Станок", "точильный", true);
        dto.setRequestId(98_765L);

        assertThatThrownBy(() -> service.create(owner, dto))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("98765");
    }

    @Test
    void getByIdHidesOwnerFieldsFromForeigner() {
        ItemDto visible = service.getById(stranger, itemId);

        assertThat(visible.getName()).isEqualTo("Дрель-интегр");
        assertThat(visible.getLastBooking()).isNull();
        assertThat(visible.getNextBooking()).isNull();
        assertThat(visible.getComments()).isEmpty();

        assertThatThrownBy(() -> service.getById(null, 123_456L))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void getByIdShowsLastAndNextBookingToOwner() {
        seedBooking(itemId, renter, BookingStatus.APPROVED, LocalDateTime.now().minusDays(5),
                LocalDateTime.now().minusDays(3));
        seedBooking(itemId, stranger, BookingStatus.APPROVED, LocalDateTime.now().plusDays(1),
                LocalDateTime.now().plusDays(2));
        seedBooking(itemId, renter, BookingStatus.WAITING, LocalDateTime.now().minusDays(9),
                LocalDateTime.now().minusDays(8));

        ItemDto ownerView = service.getById(owner, itemId);

        assertThat(ownerView.getLastBooking()).isNotNull();
        assertThat(ownerView.getLastBooking().getBookerId()).isEqualTo(renter);
        assertThat(ownerView.getNextBooking()).isNotNull();
        assertThat(ownerView.getNextBooking().getBookerId()).isEqualTo(stranger);

        List<ItemDto> list = service.getAllByOwner(owner);
        assertThat(list).hasSize(1);
        assertThat(list.get(0).getLastBooking().getId()).isEqualTo(ownerView.getLastBooking().getId());
    }

    @Test
    void updateOnlyByOwnerAndPartially() {
        ItemDto patch = new ItemDto();
        patch.setDescription("новое описание");

        ItemDto updated = service.update(owner, itemId, patch);

        assertThat(updated.getDescription()).isEqualTo("новое описание");
        assertThat(updated.getName()).isEqualTo("Дрель-интегр");
        assertThat(updated.getAvailable()).isTrue();

        assertThatThrownBy(() -> service.update(stranger, itemId, patch))
                .isInstanceOf(ForbiddenException.class);

        ItemDto blankName = new ItemDto();
        blankName.setName("   ");
        assertThatThrownBy(() -> service.update(owner, itemId, blankName))
                .isInstanceOf(BadRequestException.class);

        ItemRequestDto request = new ItemRequestDto();
        request.setDescription("Нужен инструмент-интегр");
        Long requestId = requestService.create(owner, request).getId();

        ItemDto answered = itemDto("Инструмент", "ответ на запрос", true);
        answered.setRequestId(requestId);
        Long answeredId = service.create(renter, answered).getId();

        ItemDto rename = new ItemDto();
        rename.setName("Инструмент после правки");

        assertThat(service.update(renter, answeredId, rename).getRequestId()).isEqualTo(requestId);

        ItemDto relink = new ItemDto();
        relink.setRequestId(98_765L);

        assertThat(service.update(renter, answeredId, relink).getRequestId()).isEqualTo(requestId);

        assertThatThrownBy(() -> service.update(42_4242L, itemId, patch))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.update(owner, 98_765L, patch))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void getAllByOwnerReturnsOnlyOwnItems() {
        createItem(renter, "Отвертка-интегр", "шуруповёрт");

        assertThat(service.getAllByOwner(owner)).extracting(ItemDto::getName).containsExactly("Дрель-интегр");
        assertThat(service.getAllByOwner(renter)).extracting(ItemDto::getName).containsExactly("Отвертка-интегр");
        assertThat(service.getAllByOwner(stranger)).isEmpty();
        assertThatThrownBy(() -> service.getAllByOwner(98_765L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void searchIsCaseInsensitiveAndSkipsUnavailable() {
        createItem(owner, "Триммер-интегр", "для сада-интегр");
        itemRepository.findById(itemId).ifPresent(i -> {
            i.setAvailable(false);
            itemRepository.save(i);
        });

        assertThat(service.search("дрел-интегр")).isEmpty();
        assertThat(service.search("несуществующее-слово-9f3a")).isEmpty();
        assertThat(service.search("ТРИММЕР-интегр")).extracting(ItemDto::getName).containsExactly("Триммер-интегр");
        assertThat(service.search("САДА-интегр")).extracting(ItemDto::getName).containsExactly("Триммер-интегр");
        assertThat(service.search("")).isEmpty();
        assertThat(service.search(null)).isEmpty();
    }

    @Test
    void addCommentRequiresFinishedRental() {
        CommentDto text = new CommentDto();
        text.setText("  Поработала отлично  ");

        assertThatThrownBy(() -> service.addComment(renter, itemId, text))
                .isInstanceOf(ForbiddenException.class);

        seedBooking(itemId, renter, BookingStatus.APPROVED, LocalDateTime.now().minusDays(2),
                LocalDateTime.now().plusDays(2));
        assertThatThrownBy(() -> service.addComment(renter, itemId, text))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("завершения");

        seedBooking(itemId, renter, BookingStatus.APPROVED, LocalDateTime.now().minusDays(6),
                LocalDateTime.now().minusDays(4));
        CommentDto saved = service.addComment(renter, itemId, text);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getText()).isEqualTo("Поработала отлично");
        assertThat(saved.getAuthorName()).isEqualTo("Арендатор");
        assertThat(saved.getItemId()).isEqualTo(itemId);
        assertThat(service.getById(stranger, itemId).getComments()).hasSize(1);
        assertThat(service.getAllByOwner(owner).get(0).getComments()).hasSize(1);
    }

    @Test
    void addCommentValidatesUserItemAndBlankText() {
        CommentDto text = new CommentDto();
        text.setText("   ");

        assertThatThrownBy(() -> service.addComment(renter, itemId, text))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> service.addComment(owner, itemId, comment("Себе Нельзя")))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.addComment(42_4242L, itemId, comment("чужой")))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.addComment(renter, 98_765L, comment("нет такой")))
                .isInstanceOf(NotFoundException.class);
    }

    private CommentDto comment(String text) {
        CommentDto dto = new CommentDto();
        dto.setText(text);
        return dto;
    }

    private Long createUser(String name, String email) {
        UserDto dto = new UserDto();
        dto.setName(name);
        dto.setEmail(email);
        return userService.create(dto).getId();
    }

    private Long createItem(Long ownerId, String name, String description) {
        return service.create(ownerId, itemDto(name, description, true)).getId();
    }

    private ItemDto itemDto(String name, String description, boolean available) {
        ItemDto dto = new ItemDto();
        dto.setName(name);
        dto.setDescription(description);
        dto.setAvailable(available);
        return dto;
    }

    private void seedBooking(Long itemId, Long bookerId, BookingStatus status,
                             LocalDateTime start, LocalDateTime end) {
        Item item = itemRepository.findById(itemId).orElseThrow();
        User booker = userRepository.findById(bookerId).orElseThrow();
        Booking booking = new Booking();
        booking.setItem(item);
        booking.setBooker(booker);
        booking.setStatus(status);
        booking.setStart(start);
        booking.setEnd(end);
        booking.setCreated(LocalDateTime.now());
        bookingRepository.save(booking);
    }
}

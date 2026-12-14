package ru.practicum.shareit.request;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import ru.practicum.shareit.exception.NotFoundException;
import ru.practicum.shareit.item.ItemService;
import ru.practicum.shareit.item.dto.ItemDto;
import ru.practicum.shareit.request.dto.ItemRequestDto;
import ru.practicum.shareit.user.UserService;
import ru.practicum.shareit.user.dto.UserDto;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Transactional
@SpringBootTest
class ItemRequestServiceIntegrationTest {

    @Autowired
    private ItemRequestService service;

    @Autowired
    private ItemService itemService;

    @Autowired
    private UserService userService;

    private Long first;
    private Long second;

    @BeforeEach
    void setUp() {
        first = createUser("Первый", "first@r16.ru");
        second = createUser("Второй", "second@r16.ru");
    }

    @Test
    void createStoresDescriptionAndCreationTime() {
        ItemRequestDto dto = new ItemRequestDto();
        dto.setDescription("  Нужна исправная дрель  ");

        ItemRequestDto created = service.create(first, dto);

        assertThat(created.getId()).isNotNull();
        assertThat(created.getDescription()).isEqualTo("Нужна исправная дрель");
        assertThat(created.getCreated()).isNotNull();
        assertThat(created.getItems()).isEmpty();

        ItemRequestDto loaded = service.getById(second, created.getId());
        assertThat(loaded.getDescription()).isEqualTo("Нужна исправная дрель");
    }

    @Test
    void createRequiresExistingRequestor() {
        ItemRequestDto dto = new ItemRequestDto();
        dto.setDescription("что-нибудь");

        assertThatThrownBy(() -> service.create(42_4242L, dto))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void ownRequestsAreSortedNewestFirstAndCarryAnswers() {
        ItemRequestDto old = create(first, "Старый запрос");
        create(second, "Чужой запрос");
        ItemRequestDto fresh = create(first, "Новый запрос");

        ItemDto answer = new ItemDto();
        answer.setName("Отвертка");
        answer.setDescription("Крестовая");
        answer.setAvailable(true);
        answer.setRequestId(fresh.getId());
        itemService.create(second, answer);

        List<ItemRequestDto> own = service.getAllByRequestor(first);

        assertThat(own).extracting(ItemRequestDto::getId).containsExactly(fresh.getId(), old.getId());
        assertThat(own.get(0).getItems()).hasSize(1);
        assertThat(own.get(0).getItems().get(0).getName()).isEqualTo("Отвертка");
        assertThat(own.get(0).getItems().get(0).getOwnerId()).isEqualTo(second);
        assertThat(own.get(1).getItems()).isEmpty();
    }

    @Test
    void allEndpointHidesOwnRequests() {
        create(first, "Мой запрос");
        ItemRequestDto other = create(second, "Чужой запрос");

        List<ItemRequestDto> asFirst = service.getAllOther(first);

        assertThat(asFirst).extracting(ItemRequestDto::getId).containsExactly(other.getId());
        assertThat(service.getAllOther(second)).extracting(ItemRequestDto::getDescription)
                .contains("Мой запрос");
    }

    @Test
    void getByIdVisibleToAnyoneAndNotFoundForMissing() {
        ItemRequestDto created = create(first, "Нужен велосипед");

        assertThat(service.getById(second, created.getId()).getId()).isEqualTo(created.getId());
        assertThatThrownBy(() -> service.getById(second, 98_765L)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.getById(42_4242L, created.getId())).isInstanceOf(NotFoundException.class);
    }

    private ItemRequestDto create(Long userId, String description) {
        ItemRequestDto dto = new ItemRequestDto();
        dto.setDescription(description);
        return service.create(userId, dto);
    }

    private Long createUser(String name, String email) {
        UserDto dto = new UserDto();
        dto.setName(name);
        dto.setEmail(email);
        return userService.create(dto).getId();
    }
}

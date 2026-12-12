package ru.practicum.shareit.user;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import ru.practicum.shareit.exception.ConflictException;
import ru.practicum.shareit.exception.NotFoundException;
import ru.practicum.shareit.user.dto.UserDto;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Transactional
@SpringBootTest
class UserServiceIntegrationTest {

    @Autowired
    private UserService service;

    private UserDto dto(String name, String email) {
        UserDto dto = new UserDto();
        dto.setName(name);
        dto.setEmail(email);
        return dto;
    }

    @Test
    void createPersistsUserAndAssignsId() {
        UserDto created = service.create(dto("Иван", "ivan@int.ru"));

        assertThat(created.getId()).isNotNull();
        assertThat(service.getById(created.getId()).getEmail()).isEqualTo("ivan@int.ru");
        assertThat(service.exists(created.getId())).isTrue();
    }

    @Test
    void createWithExistingEmailConflicts() {
        service.create(dto("Первый", "dup@int.ru"));

        assertThatThrownBy(() -> service.create(dto("Второй", "DUP@int.ru")))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("DUP@int.ru");
    }

    @Test
    void updateChangesOnlyProvidedFields() {
        UserDto created = service.create(dto("Кот", "kot@int.ru"));

        UserDto patch = new UserDto();
        patch.setName("Пёс");
        UserDto updated = service.update(created.getId(), patch);

        assertThat(updated.getName()).isEqualTo("Пёс");
        assertThat(updated.getEmail()).isEqualTo("kot@int.ru");
    }

    @Test
    void updateToTakenEmailConflicts() {
        UserDto first = service.create(dto("А", "a@int.ru"));
        UserDto second = service.create(dto("Б", "b@int.ru"));

        UserDto patch = new UserDto();
        patch.setEmail("a@int.ru");

        assertThatThrownBy(() -> service.update(second.getId(), patch))
                .isInstanceOf(ConflictException.class);
        assertThat(first.getId()).isNotEqualTo(second.getId());
    }

    @Test
    void missingUserNotFoundEverywhere() {
        assertThatThrownBy(() -> service.getById(99_999L))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.delete(99_999L))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.getEntity(99_999L))
                .isInstanceOf(NotFoundException.class);
        assertThat(service.exists(99_999L)).isFalse();
    }

    @Test
    void getAllAndDelete() {
        UserDto created = service.create(dto("Удалить", "del@int.ru"));
        List<UserDto> all = service.getAll();

        assertThat(all).extracting(UserDto::getId).contains(created.getId());

        service.delete(created.getId());

        assertThat(service.getAll()).extracting(UserDto::getId).doesNotContain(created.getId());
    }
}

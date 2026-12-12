package ru.practicum.shareit.user;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import ru.practicum.shareit.exception.ConflictException;
import ru.practicum.shareit.exception.NotFoundException;
import ru.practicum.shareit.user.dto.UserDto;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserController.class)
class UserControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockBean
    private UserService service;

    private UserDto user(long id, String name, String email) {
        UserDto dto = new UserDto();
        dto.setId(id);
        dto.setName(name);
        dto.setEmail(email);
        return dto;
    }

    @Test
    void createReturnsCreatedAndBody() throws Exception {
        when(service.create(any(UserDto.class))).thenReturn(user(1, "Kot", "kot@mail.ru"));

        mvc.perform(post("/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Kot\",\"email\":\"kot@mail.ru\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Kot"))
                .andExpect(jsonPath("$.email").value("kot@mail.ru"));
    }

    @Test
    void createConflictsOnExistingEmail() throws Exception {
        when(service.create(any(UserDto.class))).thenThrow(new ConflictException("Email уже занят: kot@mail.ru"));

        mvc.perform(post("/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Kot\",\"email\":\"kot@mail.ru\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Email уже занят: kot@mail.ru"));
    }

    @Test
    void updateReturnsOk() throws Exception {
        when(service.update(eq(2L), any(UserDto.class))).thenReturn(user(2, "Pes", "pes@mail.ru"));

        mvc.perform(patch("/users/2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Pes\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("pes@mail.ru"));

        verify(service).update(eq(2L), any(UserDto.class));
    }

    @Test
    void getReturnsNotFoundWhenServiceThrows() throws Exception {
        when(service.getById(anyLong())).thenThrow(new NotFoundException("Пользователь не найден: 7"));

        mvc.perform(get("/users/7"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Пользователь не найден: 7"));
    }

    @Test
    void getAllReturnsList() throws Exception {
        when(service.getAll()).thenReturn(List.of(user(1, "A", "a@mail.ru"), user(2, "B", "b@mail.ru")));

        mvc.perform(get("/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].id").value(2));
    }

    @Test
    void deleteReturnsNoContent() throws Exception {
        mvc.perform(delete("/users/3"))
                .andExpect(status().isNoContent());

        verify(service).delete(3L);
    }

    @Test
    void deletePropagatesNotFound() throws Exception {
        doThrow(new NotFoundException("Пользователь не найден: 9")).when(service).delete(9L);

        mvc.perform(delete("/users/9"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").exists());
    }
}

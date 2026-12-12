package ru.practicum.shareit.user;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import ru.practicum.shareit.user.dto.UserDto;
import ru.practicum.shareit.user.dto.UserUpdateDto;

import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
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
    private UserClient client;

    @Test
    void createPassesValidBodyAndPropagatesServerStatus() throws Exception {
        when(client.create(any(UserDto.class)))
                .thenReturn(new ResponseEntity<>(Map.of("id", 1, "name", "Kot"), HttpStatus.CREATED));

        mvc.perform(post("/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Kot\",\"email\":\"kot@mail.ru\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void createWithoutEmailIsBadRequestAndNeverSent() throws Exception {
        mvc.perform(post("/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Kot\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("email")))
                .andExpect(jsonPath("$.error", containsString("Email не может быть пустым")));

        verify(client, never()).create(any(UserDto.class));
    }

    @Test
    void createWithMalformedEmailIsBadRequest() throws Exception {
        mvc.perform(post("/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Kot\",\"email\":\"kot.example.com\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("Некорректный формат email")));
    }

    @Test
    void createWithBlankNameIsBadRequest() throws Exception {
        mvc.perform(post("/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"   \",\"email\":\"kot@mail.ru\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateAcceptsPartialBody() throws Exception {
        when(client.update(eq(3L), any(UserUpdateDto.class)))
                .thenReturn(new ResponseEntity<>(Map.of("id", 3), HttpStatus.OK));

        mvc.perform(patch("/users/3")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Новое имя\"}"))
                .andExpect(status().isOk());

        verify(client).update(eq(3L), any(UserUpdateDto.class));
    }

    @Test
    void updateRejectsBlankAndMalformedValues() throws Exception {
        mvc.perform(patch("/users/3")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("nameValid: Имя не может быть пустым"));

        mvc.perform(patch("/users/3")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"  \"}"))
                .andExpect(status().isBadRequest());

        mvc.perform(patch("/users/3")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"bad-email\"}"))
                .andExpect(status().isBadRequest());

        verify(client, never()).update(eq(3L), any(UserUpdateDto.class));
    }

    @Test
    void getAndDeleteDoNotRequireHeader() throws Exception {
        when(client.get(5L)).thenReturn(new ResponseEntity<>(Map.of("id", 5), HttpStatus.OK));
        mvc.perform(get("/users/5")).andExpect(status().isOk());

        when(client.delete(5L)).thenReturn(new ResponseEntity<>(HttpStatus.NO_CONTENT));
        mvc.perform(delete("/users/5")).andExpect(status().isNoContent());
    }

    @Test
    void getAllPropagatesErrorBodyFromServer() throws Exception {
        when(client.getAll()).thenReturn(
                new ResponseEntity<>(Map.of("error", "Сервер недоступен"), HttpStatus.BAD_GATEWAY));

        mvc.perform(get("/users"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.error").value("Сервер недоступен"));
    }
}

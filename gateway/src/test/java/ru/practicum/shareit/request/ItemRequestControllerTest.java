package ru.practicum.shareit.request;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import ru.practicum.shareit.request.dto.ItemRequestDto;

import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ItemRequestController.class)
class ItemRequestControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockBean
    private ItemRequestClient client;

    private static final String HEADER = "X-Sharer-User-Id";

    @Test
    void createForwardsValidDescription() throws Exception {
        when(client.create(eq(1L), any(ItemRequestDto.class)))
                .thenReturn(new ResponseEntity<>(Map.of("id", 4, "description", "Нужна дрель"),
                        HttpStatus.CREATED));

        mvc.perform(post("/requests")
                        .header(HEADER, 1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"Нужна дрель\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(4));
    }

    @Test
    void createWithBlankDescriptionIsBadRequestAndNotForwarded() throws Exception {
        mvc.perform(post("/requests")
                        .header(HEADER, 1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(containsString("Описание запроса не может быть пустым")));

        verify(client, never()).create(eq(1L), any(ItemRequestDto.class));
    }

    @Test
    void createWithoutDescriptionIsBadRequest() throws Exception {
        mvc.perform(post("/requests")
                        .header(HEADER, 1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void everyEndpointRequiresSharerHeader() throws Exception {
        mvc.perform(post("/requests").contentType(MediaType.APPLICATION_JSON)
                .content("{\"description\":\"текст\"}")).andExpect(status().isBadRequest());
        mvc.perform(get("/requests")).andExpect(status().isBadRequest());
        mvc.perform(get("/requests/all")).andExpect(status().isBadRequest());
        mvc.perform(get("/requests/1")).andExpect(status().isBadRequest());
    }

    @Test
    void listEndpointsForwardServerPayload() throws Exception {
        when(client.getAllByRequestor(5L)).thenReturn(
                new ResponseEntity<>(Map.of("message", "ok"), HttpStatus.OK));
        when(client.getAllOther(5L)).thenReturn(
                new ResponseEntity<>(Map.of("message", "ok"), HttpStatus.OK));

        mvc.perform(get("/requests").header(HEADER, 5))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("ok"));
        mvc.perform(get("/requests/all").header(HEADER, 5))
                .andExpect(status().isOk());

        verify(client).getAllByRequestor(5L);
        verify(client).getAllOther(5L);
    }

    @Test
    void getByIdPropagatesNotFoundFromServer() throws Exception {
        when(client.get(eq(3L), eq(404L)))
                .thenReturn(new ResponseEntity<>("{}".getBytes(), HttpStatus.NOT_FOUND));

        mvc.perform(get("/requests/404").header(HEADER, 3))
                .andExpect(status().isNotFound());
    }

    @Test
    void nonPositiveRequestIdIsRejected() throws Exception {
        mvc.perform(get("/requests/0").header(HEADER, 3))
                .andExpect(status().isBadRequest());
    }
}

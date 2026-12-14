package ru.practicum.shareit.item;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import ru.practicum.shareit.item.dto.CommentDto;
import ru.practicum.shareit.item.dto.ItemDto;
import ru.practicum.shareit.item.dto.ItemUpdateDto;

import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ItemController.class)
class ItemControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockBean
    private ItemClient client;

    private static final String HEADER = "X-Sharer-User-Id";
    private static final String VALID_BODY =
            "{\"name\":\"Дрель\",\"description\":\"Мощная\",\"available\":true}";

    @Test
    void createForwardsToServer() throws Exception {
        when(client.create(eq(1L), any(ItemDto.class)))
                .thenReturn(new ResponseEntity<>(Map.of("id", 5), HttpStatus.CREATED));

        mvc.perform(post("/items")
                        .header(HEADER, 1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(5));
    }

    @Test
    void createWithoutNameIsBadRequestWithErrorField() throws Exception {
        mvc.perform(post("/items")
                        .header(HEADER, 1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"Мощная\",\"available\":true}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(containsString("Название не может быть пустым")));

        verify(client, never()).create(eq(1L), any(ItemDto.class));
    }

    @Test
    void createWithoutDescriptionIsBadRequest() throws Exception {
        mvc.perform(post("/items")
                        .header(HEADER, 1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Дрель\",\"available\":true}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void createWithoutAvailableIsBadRequest() throws Exception {
        mvc.perform(post("/items")
                        .header(HEADER, 1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Дрель\",\"description\":\"Мощная\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(containsString("available")));
    }

    @Test
    void createWithBlankNameIsBadRequest() throws Exception {
        mvc.perform(post("/items")
                        .header(HEADER, 1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"   \",\"description\":\"Мощная\",\"available\":true}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createWithNegativeRequestIdIsBadRequest() throws Exception {
        mvc.perform(post("/items")
                        .header(HEADER, 1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Дрель\",\"description\":\"Мощная\",\"available\":true,\"requestId\":-2}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(containsString("requestId")));
    }

    @Test
    void createWithoutHeaderIsBadRequest() throws Exception {
        mvc.perform(post("/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void createWithNonPositiveUserIdIsBadRequest() throws Exception {
        mvc.perform(post("/items")
                        .header(HEADER, 0)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateAllowsPartialAndRejectsBlank() throws Exception {
        when(client.update(eq(1L), eq(7L), any(ItemUpdateDto.class)))
                .thenReturn(new ResponseEntity<>(Map.of("id", 7), HttpStatus.OK));

        mvc.perform(patch("/items/7")
                        .header(HEADER, 1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"Новое\"}"))
                .andExpect(status().isOk());

        mvc.perform(patch("/items/7")
                        .header(HEADER, 1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("descriptionValid: Описание не может быть пустым"));
    }

    @Test
    void getDelegatesWithAndWithoutHeader() throws Exception {
        when(client.get(eq(3L), eq(7L))).thenReturn(new ResponseEntity<>(Map.of("id", 7), HttpStatus.OK));
        when(client.get(eq(null), eq(7L))).thenReturn(new ResponseEntity<>(Map.of("id", 7), HttpStatus.OK));

        mvc.perform(get("/items/7").header(HEADER, 3)).andExpect(status().isOk());
        mvc.perform(get("/items/7")).andExpect(status().isOk());

        verify(client).get(3L, 7L);
        verify(client).get(null, 7L);
    }

    @Test
    void getPropagatesServerNotFound() throws Exception {
        when(client.get(any(), eq(404L))).thenReturn(
                new ResponseEntity<>(Map.of("error", "Вещь не найдена: 404").toString(), HttpStatus.NOT_FOUND));

        mvc.perform(get("/items/404").header(HEADER, 1))
                .andExpect(status().isNotFound());
    }

    @Test
    void allItemsRequireHeader() throws Exception {
        when(client.getAllByOwner(1L)).thenReturn(new ResponseEntity<>("[]", HttpStatus.OK));

        mvc.perform(get("/items").header(HEADER, 1)).andExpect(status().isOk());
        mvc.perform(get("/items")).andExpect(status().isBadRequest());
    }

    @Test
    void searchPassesTextOrNull() throws Exception {
        when(client.search(any())).thenReturn(new ResponseEntity<>("[]", HttpStatus.OK));

        mvc.perform(get("/items/search").param("text", "дрель")).andExpect(status().isOk());
        verify(client).search("дрель");

        mvc.perform(get("/items/search")).andExpect(status().isOk());
        verify(client).search(null);
    }

    @Test
    void commentRequiresText() throws Exception {
        when(client.addComment(eq(2L), eq(7L), any(CommentDto.class)))
                .thenReturn(new ResponseEntity<>(Map.of("id", 1), HttpStatus.CREATED));

        mvc.perform(post("/items/7/comment")
                        .header(HEADER, 2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"Брал в аренду\"}"))
                .andExpect(status().isCreated());

        mvc.perform(post("/items/7/comment")
                        .header(HEADER, 2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(containsString("отзыв")));

        mvc.perform(post("/items/7/comment")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"без заголовка\"}"))
                .andExpect(status().isBadRequest());
    }
}

package ru.practicum.shareit.item;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import ru.practicum.shareit.exception.ForbiddenException;
import ru.practicum.shareit.exception.NotFoundException;
import ru.practicum.shareit.item.dto.CommentDto;
import ru.practicum.shareit.item.dto.ItemDto;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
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
    private ItemService service;

    private static final String HEADER = "X-Sharer-User-Id";

    private ItemDto item(long id, String name) {
        ItemDto dto = new ItemDto();
        dto.setId(id);
        dto.setName(name);
        dto.setDescription("описание");
        dto.setAvailable(true);
        return dto;
    }

    @Test
    void createReturnsCreated() throws Exception {
        when(service.create(eq(1L), any(ItemDto.class))).thenReturn(item(5, "Дрель"));

        mvc.perform(post("/items")
                        .header(HEADER, 1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Дрель\",\"description\":\"описание\",\"available\":true}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.name").value("Дрель"));
    }

    @Test
    void createPassesRequestIdToService() throws Exception {
        ItemDto created = item(6, "Станок");
        created.setRequestId(3L);
        when(service.create(eq(2L), any(ItemDto.class))).thenReturn(created);

        mvc.perform(post("/items")
                        .header(HEADER, 2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Станок\",\"description\":\"описание\",\"available\":true,\"requestId\":3}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.requestId").value(3));
    }

    @Test
    void createWithoutHeaderIsBadRequest() throws Exception {
        mvc.perform(post("/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Дрель\",\"description\":\"описание\",\"available\":true}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void createPropagatesNotFoundFromService() throws Exception {
        when(service.create(anyLong(), any(ItemDto.class)))
                .thenThrow(new NotFoundException("Пользователь не найден: 42"));

        mvc.perform(post("/items")
                        .header(HEADER, 42)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Дрель\",\"description\":\"описание\",\"available\":true}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void updateReturnsOkAndRejectsNonOwner() throws Exception {
        when(service.update(eq(1L), eq(5L), any(ItemDto.class))).thenReturn(item(5, "Новое имя"));
        mvc.perform(patch("/items/5")
                        .header(HEADER, 1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Новое имя\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Новое имя"));

        when(service.update(eq(9L), eq(5L), any(ItemDto.class)))
                .thenThrow(new ForbiddenException("Редактировать вещь может только её владелец"));
        mvc.perform(patch("/items/5")
                        .header(HEADER, 9)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Чужое\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void getWorksWithoutHeaderAndEnrichesForOwner() throws Exception {
        when(service.getById(null, 5L)).thenReturn(item(5, "Дрель"));
        mvc.perform(get("/items/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5));

        ItemDto ownerView = item(5, "Дрель");
        CommentDto comment = new CommentDto();
        comment.setId(1L);
        comment.setText("Отлично");
        comment.setAuthorName("Иван");
        ownerView.setComments(List.of(comment));
        when(service.getById(1L, 5L)).thenReturn(ownerView);

        mvc.perform(get("/items/5").header(HEADER, 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.comments[0].authorName").value("Иван"));
    }

    @Test
    void getByIdNotFound() throws Exception {
        when(service.getById(any(), anyLong())).thenThrow(new NotFoundException("Вещь не найдена: 404"));

        mvc.perform(get("/items/404").header(HEADER, 1))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Вещь не найдена: 404"));
    }

    @Test
    void getAllByOwnerReturnsList() throws Exception {
        when(service.getAllByOwner(1L)).thenReturn(List.of(item(1, "A"), item(2, "B")));

        mvc.perform(get("/items").header(HEADER, 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void searchDelegatesText() throws Exception {
        when(service.search(anyString())).thenReturn(List.of(item(3, "Дрель")));

        mvc.perform(get("/items/search").param("text", "дрел"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(3));

        verify(service).search("дрел");
    }

    @Test
    void searchWithoutTextIsBadRequest() throws Exception {
        mvc.perform(get("/items/search"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void addCommentReturnsCreated() throws Exception {
        CommentDto saved = new CommentDto();
        saved.setId(7L);
        saved.setText("Брал в аренду");
        saved.setItemId(5L);
        saved.setAuthorName("Петр");
        when(service.addComment(eq(2L), eq(5L), any(CommentDto.class))).thenReturn(saved);

        mvc.perform(post("/items/5/comment")
                        .header(HEADER, 2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"Брал в аренду\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.authorName").value("Петр"));
    }

    @Test
    void addCommentForbiddenForNonRenter() throws Exception {
        when(service.addComment(anyLong(), anyLong(), any(CommentDto.class)))
                .thenThrow(new ForbiddenException("Отзыв может оставить только пользователь, бравший вещь в аренду"));

        mvc.perform(post("/items/5/comment")
                        .header(HEADER, 3)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"Как-то так\"}"))
                .andExpect(status().isForbidden());
    }
}

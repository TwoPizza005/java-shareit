package ru.practicum.shareit.request;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import ru.practicum.shareit.exception.NotFoundException;
import ru.practicum.shareit.request.dto.ItemRequestDto;
import ru.practicum.shareit.request.dto.ItemRequestItemDto;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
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
    private ItemRequestService service;

    private static final String HEADER = "X-Sharer-User-Id";

    private ItemRequestDto request(long id, String description, List<ItemRequestItemDto> items) {
        return new ItemRequestDto(id, description, LocalDateTime.of(2030, 5, 1, 12, 0, 0), items);
    }

    @Test
    void createReturnsCreated() throws Exception {
        when(service.create(eq(1L), any(ItemRequestDto.class))).thenReturn(request(7, "Нужна дрель", List.of()));

        mvc.perform(post("/requests")
                        .header(HEADER, 1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"Нужна дрель\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.description").value("Нужна дрель"))
                .andExpect(jsonPath("$.created").value("2030-05-01T12:00:00"));
    }

    @Test
    void createWithoutHeaderIsBadRequest() throws Exception {
        mvc.perform(post("/requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"Нужна дрель\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void getOwnRequestsExcludesItemsOfOthers() throws Exception {
        when(service.getAllByRequestor(1L)).thenReturn(List.of(
                request(2, "Второй", List.of(new ItemRequestItemDto(10L, "Отвертка", 5L))),
                request(1, "Первый", List.of())));

        mvc.perform(get("/requests").header(HEADER, 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].items[0].id").value(10))
                .andExpect(jsonPath("$[0].items[0].name").value("Отвертка"))
                .andExpect(jsonPath("$[0].items[0].ownerId").value(5))
                .andExpect(jsonPath("$[1].items.length()").value(0));

        verify(service).getAllByRequestor(1L);
    }

    @Test
    void getAllOtherDelegates() throws Exception {
        when(service.getAllOther(3L)).thenReturn(List.of(request(4, "Чужой запрос", List.of())));

        mvc.perform(get("/requests/all").header(HEADER, 3))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].description").value("Чужой запрос"));
    }

    @Test
    void getByIdReturnsItemsAndPropagatesNotFound() throws Exception {
        when(service.getById(eq(9L), eq(4L)))
                .thenReturn(request(4, "Нужен инструмент", List.of(new ItemRequestItemDto(1L, "Пила", 2L))));

        mvc.perform(get("/requests/4").header(HEADER, 9))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].name").value("Пила"));

        when(service.getById(anyLong(), eq(404L))).thenThrow(new NotFoundException("Запрос не найден: 404"));
        mvc.perform(get("/requests/404").header(HEADER, 9))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Запрос не найден: 404"));
    }
}

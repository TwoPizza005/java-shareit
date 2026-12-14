package ru.practicum.shareit.booking;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import ru.practicum.shareit.booking.dto.BookingDto;
import ru.practicum.shareit.booking.dto.BookingRequest;
import ru.practicum.shareit.exception.BadRequestException;
import ru.practicum.shareit.exception.ForbiddenException;
import ru.practicum.shareit.exception.NotFoundException;
import ru.practicum.shareit.item.dto.ItemDto;
import ru.practicum.shareit.user.dto.UserDto;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(BookingController.class)
class BookingControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockBean
    private BookingService service;

    private static final String HEADER = "X-Sharer-User-Id";

    private BookingDto booking(long id, BookingStatus status) {
        ItemDto item = new ItemDto();
        item.setId(11L);
        item.setName("Дрель");
        UserDto booker = new UserDto();
        booker.setId(2L);
        booker.setName("Арендатор");
        return new BookingDto(id, LocalDateTime.of(2030, 1, 1, 8, 0, 0),
                LocalDateTime.of(2030, 1, 2, 8, 0, 0), item, booker, status);
    }

    @Test
    void createReturnsCreatedWithWaitingStatus() throws Exception {
        when(service.create(eq(2L), any(BookingRequest.class))).thenReturn(booking(1, BookingStatus.WAITING));

        mvc.perform(post("/bookings")
                        .header(HEADER, 2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"itemId\":11,\"start\":\"2030-01-01T08:00:00\",\"end\":\"2030-01-02T08:00:00\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.status").value("WAITING"))
                .andExpect(jsonPath("$.start").value("2030-01-01T08:00:00"))
                .andExpect(jsonPath("$.item.name").value("Дрель"))
                .andExpect(jsonPath("$.booker.id").value(2));
    }

    @Test
    void createForOwnItemIsForbidden() throws Exception {
        when(service.create(anyLong(), any(BookingRequest.class)))
                .thenThrow(new ForbiddenException("Нельзя забронировать собственную вещь: 11"));

        mvc.perform(post("/bookings")
                        .header(HEADER, 1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"itemId\":11,\"start\":\"2030-01-01T08:00:00\",\"end\":\"2030-01-02T08:00:00\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void createWithUnavailableItemIsBadRequest() throws Exception {
        when(service.create(anyLong(), any(BookingRequest.class)))
                .thenThrow(new BadRequestException("Вещь недоступна для бронирования: 11"));

        mvc.perform(post("/bookings")
                        .header(HEADER, 2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"itemId\":11,\"start\":\"2030-01-01T08:00:00\",\"end\":\"2030-01-02T08:00:00\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createWithoutHeaderIsBadRequest() throws Exception {
        mvc.perform(post("/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"itemId\":11}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void approveReturnsApprovedAndRejectsWrongUser() throws Exception {
        when(service.approve(eq(1L), eq(1L), eq(true))).thenReturn(booking(1, BookingStatus.APPROVED));
        mvc.perform(patch("/bookings/1").header(HEADER, 1).param("approved", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        when(service.approve(eq(5L), eq(1L), eq(true)))
                .thenThrow(new ForbiddenException("Изменить статус бронирования может только владелец вещи"));
        mvc.perform(patch("/bookings/1").header(HEADER, 5).param("approved", "true"))
                .andExpect(status().isForbidden());

        when(service.approve(eq(1L), eq(2L), eq(false)))
                .thenThrow(new BadRequestException("Бронирование с id=2 уже обработано"));
        mvc.perform(patch("/bookings/2").header(HEADER, 1).param("approved", "false"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void approveWithoutParamIsBadRequest() throws Exception {
        mvc.perform(patch("/bookings/1").header(HEADER, 1))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getReturnsBookingAndPropagatesErrors() throws Exception {
        when(service.getById(eq(2L), eq(1L))).thenReturn(booking(1, BookingStatus.WAITING));
        mvc.perform(get("/bookings/1").header(HEADER, 2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("WAITING"));

        when(service.getById(eq(9L), eq(1L)))
                .thenThrow(new ForbiddenException("Бронирование 1 доступно только автору бронирования и владельцу вещи"));
        mvc.perform(get("/bookings/1").header(HEADER, 9))
                .andExpect(status().isForbidden());

        when(service.getById(anyLong(), eq(77L))).thenThrow(new NotFoundException("Бронирование не найдено: 77"));
        mvc.perform(get("/bookings/77").header(HEADER, 2))
                .andExpect(status().isNotFound());
    }

    @Test
    void listEndpointsPassStateThrough() throws Exception {
        when(service.getAllByBooker(eq(2L), eq("ALL"))).thenReturn(List.of(booking(1, BookingStatus.WAITING)));
        mvc.perform(get("/bookings").header(HEADER, 2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1));

        when(service.getAllByBooker(eq(2L), eq("future"))).thenReturn(List.of());
        mvc.perform(get("/bookings").header(HEADER, 2).param("state", "future"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        verify(service).getAllByBooker(2L, "future");

        when(service.getAllByItemOwner(eq(1L), eq("WAITING"))).thenReturn(List.of(booking(3, BookingStatus.WAITING)));
        mvc.perform(get("/bookings/owner").header(HEADER, 1).param("state", "WAITING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(3));

        when(service.getAllByItemOwner(anyLong(), eq("ALL")))
                .thenThrow(new NotFoundException("У пользователя 4 нет ни одной вещи"));
        mvc.perform(get("/bookings/owner").header(HEADER, 4))
                .andExpect(status().isNotFound());
    }

    @Test
    void unknownStateIsBadRequest() throws Exception {
        when(service.getAllByBooker(anyLong(), any()))
                .thenThrow(new BadRequestException("Неизвестное состояние бронирования: somehow"));

        mvc.perform(get("/bookings").header(HEADER, 2).param("state", "somehow"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Неизвестное состояние бронирования: somehow"));
    }
}

package ru.practicum.shareit.booking;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import ru.practicum.shareit.booking.dto.BookItemRequestDto;
import ru.practicum.shareit.booking.dto.BookingState;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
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

@WebMvcTest(BookingController.class)
class BookingControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockBean
    private BookingClient client;

    private static final String HEADER = "X-Sharer-User-Id";
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private String body(LocalDateTime start, LocalDateTime end) {
        return "{\"itemId\":7,\"start\":\"" + (start == null ? "" : ISO.format(start)) + "\","
                + "\"end\":\"" + (end == null ? "" : ISO.format(end)) + "\"}"
                .replace("\"\"", "null");
    }

    @Test
    void validBookingIsForwarded() throws Exception {
        when(client.bookItem(eq(2L), any(BookItemRequestDto.class)))
                .thenReturn(new ResponseEntity<>(Map.of("id", 1, "status", "WAITING"), HttpStatus.CREATED));

        mvc.perform(post("/bookings")
                        .header(HEADER, 2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(LocalDateTime.now().plusDays(1), LocalDateTime.now().plusDays(2))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("WAITING"));
    }

    @Test
    void bookingStartingSecondsAgoIsStillAccepted() throws Exception {
        when(client.bookItem(eq(2L), any(BookItemRequestDto.class)))
                .thenReturn(new ResponseEntity<>(Map.of("id", 1), HttpStatus.CREATED));

        LocalDateTime truncatedNow = LocalDateTime.now().withNano(0);

        mvc.perform(post("/bookings")
                        .header(HEADER, 2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(truncatedNow, truncatedNow.plusMinutes(10))))
                .andExpect(status().isCreated());
    }

    @Test
    void bookingFarInPastIsRejected() throws Exception {
        LocalDateTime past = LocalDateTime.now().minusMinutes(5);

        mvc.perform(post("/bookings")
                        .header(HEADER, 2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(past, past.plusHours(1))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(containsString("прошедшее")));

        verify(client, never()).bookItem(eq(2L), any(BookItemRequestDto.class));
    }

    @Test
    void missingStartDateIsRejected() throws Exception {
        mvc.perform(post("/bookings")
                        .header(HEADER, 2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"itemId\":7,\"end\":\"2030-01-02T08:00:00\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(containsString("начала")));
    }

    @Test
    void missingEndDateIsRejected() throws Exception {
        mvc.perform(post("/bookings")
                        .header(HEADER, 2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"itemId\":7,\"start\":\"2030-01-01T08:00:00\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(containsString("окончания")));
    }

    @Test
    void endNotAfterStartIsRejected() throws Exception {
        LocalDateTime start = LocalDateTime.now().plusDays(1);

        mvc.perform(post("/bookings")
                        .header(HEADER, 2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(start, start)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(containsString("позже времени начала")));
    }

    @Test
    void nonPositiveItemIdIsRejected() throws Exception {
        mvc.perform(post("/bookings")
                        .header(HEADER, 2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"itemId\":0,\"start\":\"2030-01-01T08:00:00\",\"end\":\"2030-01-02T08:00:00\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void bookingWithoutHeaderIsRejected() throws Exception {
        mvc.perform(post("/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(LocalDateTime.now().plusDays(1), LocalDateTime.now().plusDays(2))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void approveForwardsFlagAndRequiresIt() throws Exception {
        when(client.approve(eq(1L), eq(9L), eq(true)))
                .thenReturn(new ResponseEntity<>(Map.of("id", 9, "status", "APPROVED"), HttpStatus.OK));

        mvc.perform(patch("/bookings/9").header(HEADER, 1).param("approved", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        mvc.perform(patch("/bookings/9").header(HEADER, 1))
                .andExpect(status().isBadRequest());

        mvc.perform(patch("/bookings/9").header(HEADER, 1).param("approved", "maybe"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listsValidateStateAndDefaultToAll() throws Exception {
        when(client.getAll(eq(2L), any(BookingState.class))).thenReturn(new ResponseEntity<>("[]", HttpStatus.OK));
        when(client.getAllByOwner(eq(2L), any(BookingState.class))).thenReturn(new ResponseEntity<>("[]", HttpStatus.OK));

        mvc.perform(get("/bookings").header(HEADER, 2)).andExpect(status().isOk());
        verify(client).getAll(2L, BookingState.ALL);

        mvc.perform(get("/bookings").header(HEADER, 2).param("state", "waiting")).andExpect(status().isOk());
        verify(client).getAll(2L, BookingState.WAITING);

        mvc.perform(get("/bookings/owner").header(HEADER, 2).param("state", "PAST")).andExpect(status().isOk());
        verify(client).getAllByOwner(2L, BookingState.PAST);
    }

    @Test
    void unknownStateIsBadRequestWithMessage() throws Exception {
        mvc.perform(get("/bookings").header(HEADER, 2).param("state", "somehow"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value(containsString("somehow")));
    }

    @Test
    void getBookingPassesThroughServerError() throws Exception {
        when(client.get(eq(4L), eq(99L)))
                .thenReturn(new ResponseEntity<>("{}".getBytes(), HttpStatus.NOT_FOUND));

        mvc.perform(get("/bookings/99").header(HEADER, 4))
                .andExpect(status().isNotFound());
    }
}

package ru.practicum.shareit.booking.dto;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.json.JsonTest;
import org.springframework.boot.test.json.JacksonTester;
import ru.practicum.shareit.booking.BookingStatus;
import ru.practicum.shareit.item.dto.ItemDto;
import ru.practicum.shareit.user.dto.UserDto;

import java.io.IOException;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@JsonTest
class BookingDtoJsonTest {

    @Autowired
    private JacksonTester<BookingDto> json;

    @Autowired
    private JacksonTester<BookingShortDto> shortJson;

    private BookingDto booking() {
        ItemDto item = new ItemDto();
        item.setId(11L);
        item.setName("Дрель");
        UserDto booker = new UserDto();
        booker.setId(2L);
        return new BookingDto(7L, LocalDateTime.of(2030, 1, 1, 8, 0),
                LocalDateTime.of(2030, 1, 2, 8, 30), item, booker, BookingStatus.APPROVED);
    }

    @Test
    void writesDatesWithSecondsAndStatusByName() throws IOException {
        assertThat(json.write(booking()))
                .hasJsonPathNumberValue("$.id", 7)
                .hasJsonPathValue("$.start", "2030-01-01T08:00:00")
                .hasJsonPathValue("$.end", "2030-01-02T08:30:00")
                .hasJsonPathValue("$.status", "APPROVED")
                .hasJsonPathNumberValue("$.item.id", 11)
                .hasJsonPathNumberValue("$.booker.id", 2);
    }

    @Test
    void keepsZeroSecondsInOutput() throws IOException {
        BookingDto dto = booking();
        dto.setEnd(LocalDateTime.of(2030, 1, 2, 8, 0, 0));

        assertThat(json.write(dto)).extractingJsonPathStringValue("$.end")
                .isEqualTo("2030-01-02T08:00:00");
    }

    @Test
    void readsBookingBodyBack() throws IOException {
        String content = "{\"id\":1,\"status\":\"WAITING\","
                + "\"start\":\"2030-01-01T08:00:00\",\"end\":\"2030-01-02T08:00:00\"}";

        BookingDto parsed = json.parse(content).getObject();

        assertThat(parsed.getId()).isEqualTo(1L);
        assertThat(parsed.getStatus()).isEqualTo(BookingStatus.WAITING);
        assertThat(parsed.getStart()).isEqualTo(LocalDateTime.of(2030, 1, 1, 8, 0));
        assertThat(parsed.getItem()).isNull();
    }

    @Test
    void shortDtoWritesOnlyBookingSummary() throws IOException {
        BookingShortDto dto = new BookingShortDto(3L, LocalDateTime.of(2030, 5, 1, 12, 0),
                LocalDateTime.of(2030, 5, 1, 18, 0), 9L);

        assertThat(shortJson.write(dto))
                .hasJsonPathNumberValue("$.id", 3)
                .hasJsonPathNumberValue("$.bookerId", 9)
                .hasJsonPathValue("$.start", "2030-05-01T12:00:00");
    }
}

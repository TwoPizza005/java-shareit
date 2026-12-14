package ru.practicum.shareit.item.dto;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.json.JsonTest;
import org.springframework.boot.test.json.JacksonTester;
import ru.practicum.shareit.booking.dto.BookingShortDto;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@JsonTest
class ItemDtoJsonTest {

    @Autowired
    private JacksonTester<ItemDto> json;

    @Autowired
    private JacksonTester<CommentDto> commentJson;

    @Test
    void writesServiceFieldsAsNullKeysForForeigner() throws IOException {
        ItemDto dto = new ItemDto();
        dto.setId(1L);
        dto.setName("Дрель");
        dto.setDescription("Описание");
        dto.setAvailable(true);

        String written = json.write(dto).getJson();

        assertThat(written).contains("\"lastBooking\":null", "\"nextBooking\":null", "\"requestId\":null");
        assertThat(written).doesNotContain("\"bookings\"");
    }

    @Test
    void writesOwnerViewWithBookingDatesAndComments() throws IOException {
        ItemDto dto = new ItemDto();
        dto.setId(2L);
        dto.setLastBooking(new BookingShortDto(5L, LocalDateTime.of(2030, 3, 1, 9, 0),
                LocalDateTime.of(2030, 3, 2, 9, 0), 7L));
        CommentDto comment = new CommentDto();
        comment.setId(1L);
        comment.setText("Брал в аренду");
        comment.setAuthorName("Иван");
        dto.setComments(List.of(comment));

        assertThat(json.write(dto))
                .hasJsonPathValue("$.lastBooking.start", "2030-03-01T09:00:00")
                .hasJsonPathNumberValue("$.lastBooking.bookerId", 7)
                .extractingJsonPathStringValue("$.comments[0].authorName")
                .isEqualTo("Иван");
        assertThat(json.write(dto).getJson()).contains("\"nextBooking\":null");
    }

    @Test
    void commentCarriesFlatAuthorFields() throws IOException {
        CommentDto dto = new CommentDto();
        dto.setId(4L);
        dto.setItemId(2L);
        dto.setAuthorId(9L);
        dto.setAuthorName("Пётр");
        dto.setText("Годная вещь");
        dto.setCreated(LocalDateTime.of(2030, 4, 1, 10, 0));

        assertThat(commentJson.write(dto))
                .hasJsonPathValue("$.authorName", "Пётр")
                .hasJsonPathNumberValue("$.authorId", 9)
                .hasJsonPathValue("$.created", "2030-04-01T10:00:00");
        assertThat(commentJson.write(dto).getJson()).doesNotContain("\"author\":");
    }
}

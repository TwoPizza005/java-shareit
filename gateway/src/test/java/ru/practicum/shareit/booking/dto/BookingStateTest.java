package ru.practicum.shareit.booking.dto;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BookingStateTest {

    @Test
    void resolvesAnyCase() {
        assertThat(BookingState.from("all")).contains(BookingState.ALL);
        assertThat(BookingState.from("Current")).contains(BookingState.CURRENT);
        assertThat(BookingState.from("REJECTED")).contains(BookingState.REJECTED);
        assertThat(BookingState.from("past")).contains(BookingState.PAST);
        assertThat(BookingState.from("future")).contains(BookingState.FUTURE);
        assertThat(BookingState.from("waiting")).contains(BookingState.WAITING);
    }

    @Test
    void leavesUnknownStateEmpty() {
        assertThat(BookingState.from("somehow")).isEmpty();
        assertThat(BookingState.values()).hasSize(6);
    }
}

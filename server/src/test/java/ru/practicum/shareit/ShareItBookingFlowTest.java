package ru.practicum.shareit;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import ru.practicum.shareit.booking.BookingStatus;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ShareItBookingFlowTest {
    private static final String HEADER = "X-Sharer-User-Id";
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ObjectMapper mapper;

    private long owner;
    private long booker;
    private long stranger;
    private long itemId;

    @BeforeEach
    @AfterEach
    void cleanDatabase() {
        jdbc.execute("DELETE FROM comments");
        jdbc.execute("DELETE FROM bookings");
        jdbc.execute("DELETE FROM items");
        jdbc.execute("DELETE FROM users");
    }

    @BeforeEach
    void setUp() throws Exception {
        owner = createUser("Владелец", "owner@mail.ru");
        booker = createUser("Арендатор", "booker@mail.ru");
        stranger = createUser("Посторонний", "stranger@mail.ru");
        itemId = createItem(owner, "Дрель", "Мощная дрель", true);
    }

    @Test
    @DisplayName("Users: уникальность email и поиск по id (валидация формата — на gateway)")
    void usersValidation() throws Exception {
        mvc.perform(post("/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "Дубль", "email", "owner@mail.ru"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error", containsString("owner@mail.ru")));

        mvc.perform(post("/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "Кривой", "email", "not-an-email"))))
                .andExpect(status().isCreated());

        mvc.perform(patch("/users/" + owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", "other@mail.ru"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("other@mail.ru"));

        mvc.perform(get("/users/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error", containsString("999999")));
    }

    @Test
    @DisplayName("Items: PATCH только владельцем, поиск доступных без регистра")
    void itemsRules() throws Exception {
        mvc.perform(patch("/items/" + itemId)
                        .header(HEADER, stranger)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "Перфоратор"))))
                .andExpect(status().isForbidden());

        mvc.perform(patch("/items/" + itemId)
                        .header(HEADER, owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "Перфоратор"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Перфоратор"))
                .andExpect(jsonPath("$.description").value("Мощная дрель"));

        mvc.perform(get("/items/search").param("text", "перфо"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(itemId));

        mvc.perform(patch("/items/" + itemId)
                        .header(HEADER, owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Перфоратор"));

        mvc.perform(patch("/items/" + itemId)
                        .header(HEADER, owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "   "))))
                .andExpect(status().isBadRequest());

        mvc.perform(post("/items")
                        .header(HEADER, 424242)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "X", "description", "Y", "available", true))))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("POST /bookings: WAITING, чужая и недоступная вещь, даты")
    void createBooking() throws Exception {
        mvc.perform(post("/bookings")
                        .header(HEADER, owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookingBody(itemId, plusHours(2), plusHours(4))))
                .andExpect(status().isForbidden());

        mvc.perform(post("/bookings")
                        .header(HEADER, booker)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookingBody(itemId, plusHours(-5), plusHours(1))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("прошедшее")));

        mvc.perform(post("/bookings")
                        .header(HEADER, booker)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookingBody(itemId, plusHours(5), plusHours(1))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("окончания")));

        mvc.perform(post("/bookings")
                        .header(HEADER, booker)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("itemId", itemId, "start", ISO.format(plusHours(1))))))
                .andExpect(status().isBadRequest());

        LocalDateTime truncated = LocalDateTime.now().withNano(0);
        mvc.perform(post("/bookings")
                        .header(HEADER, stranger)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookingBody(itemId, truncated.plusSeconds(1), truncated.plusSeconds(2))))
                .andExpect(status().isCreated());

        mvc.perform(post("/bookings")
                        .header(HEADER, booker)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookingBody(itemId, plusHours(1), plusHours(3))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("WAITING"))
                .andExpect(jsonPath("$.item.id").value(itemId))
                .andExpect(jsonPath("$.booker.id").value(booker));

        mvc.perform(patch("/items/" + itemId)
                        .header(HEADER, owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("available", false))))
                .andExpect(status().isOk());

        mvc.perform(post("/bookings")
                        .header(HEADER, stranger)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookingBody(itemId, plusHours(1), plusHours(3))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("недоступна")));
    }

    @Test
    @DisplayName("PATCH /bookings/{id}: подтверждение только владельцем и только из WAITING")
    void approveBooking() throws Exception {
        long bookingId = createBooking(booker, itemId, plusHours(1), plusHours(3));

        mvc.perform(patch("/bookings/" + bookingId)
                        .header(HEADER, booker)
                        .param("approved", "true"))
                .andExpect(status().isForbidden());

        mvc.perform(patch("/bookings/" + bookingId)
                        .header(HEADER, stranger)
                        .param("approved", "true"))
                .andExpect(status().isForbidden());

        mvc.perform(patch("/bookings/" + bookingId)
                        .header(HEADER, owner)
                        .param("approved", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        mvc.perform(patch("/bookings/" + bookingId)
                        .header(HEADER, owner)
                        .param("approved", "false"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("WAITING")));

        mvc.perform(patch("/bookings/" + bookingId)
                        .header(HEADER, owner)
                        .param("approved", "может-быть"))
                .andExpect(status().isBadRequest());

        mvc.perform(patch("/bookings/424242")
                        .header(HEADER, owner)
                        .param("approved", "true"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /bookings/{id}: только арендатор и владелец вещи")
    void getBooking() throws Exception {
        long bookingId = createBooking(booker, itemId, plusHours(1), plusHours(3));

        mvc.perform(get("/bookings/" + bookingId).header(HEADER, stranger))
                .andExpect(status().isForbidden());
        mvc.perform(get("/bookings/" + bookingId).header(HEADER, booker))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(bookingId));
        mvc.perform(get("/bookings/" + bookingId).header(HEADER, owner))
                .andExpect(status().isOk());
        mvc.perform(get("/bookings/424242").header(HEADER, owner))
                .andExpect(status().isNotFound());
        mvc.perform(get("/bookings/" + bookingId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString(HEADER)));
    }

    @Test
    @DisplayName("GET /bookings и /bookings/owner: фильтр state и сортировка")
    void listBookings() throws Exception {
        long waiting = createBooking(booker, itemId, plusHours(10), plusHours(12));
        long future = createBooking(stranger, itemId, plusHours(1), plusHours(2));
        approve(future);
        long seedFinished = seedFinishedBooking(booker, itemId);

        mvc.perform(get("/bookings").header(HEADER, booker))
                .andExpect(status().isOk())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(waiting))
                .andExpect(jsonPath("$[1].id").value(seedFinished));

        mvc.perform(get("/bookings").header(HEADER, booker).param("state", "waiting"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(waiting));

        mvc.perform(get("/bookings").header(HEADER, booker).param("state", "past"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));

        mvc.perform(get("/bookings").header(HEADER, stranger).param("state", "future"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(future));

        mvc.perform(get("/bookings").header(HEADER, booker).param("state", "current"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mvc.perform(get("/bookings").header(HEADER, booker).param("state", "somehow"))
                .andExpect(status().isBadRequest());

        mvc.perform(get("/bookings/owner").header(HEADER, owner).param("state", "ALL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)));

        mvc.perform(get("/bookings/owner").header(HEADER, booker).param("state", "ALL"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error", containsString("нет ни одной вещи")));
    }

    @Test
    @DisplayName("GET /items: lastBooking / nextBooking для владельца")
    void itemOwnerSeesBookings() throws Exception {
        long future = createBooking(booker, itemId, plusHours(6), plusHours(8));
        approve(future);
        long finished = seedFinishedBooking(stranger, itemId);

        mvc.perform(get("/items").header(HEADER, owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].lastBooking.id").value(finished))
                .andExpect(jsonPath("$[0].nextBooking.id").value(future))
                .andExpect(jsonPath("$[0].lastBooking.bookerId").value(stranger));

        mvc.perform(get("/items").header(HEADER, booker))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mvc.perform(get("/items/" + itemId).header(HEADER, stranger))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastBooking").doesNotExist())
                .andExpect(jsonPath("$.nextBooking").doesNotExist());
    }

    @Test
    @DisplayName("POST /items/{id}/comment: только после завершённой аренды")
    void comments() throws Exception {
        mvc.perform(post("/items/" + itemId + "/comment")
                        .header(HEADER, stranger)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("text", "Хорошая дрель"))))
                .andExpect(status().isForbidden());

        mvc.perform(post("/items/" + itemId + "/comment")
                        .header(HEADER, owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("text", "Себе не пишу"))))
                .andExpect(status().isForbidden());

        long active = createBooking(booker, itemId, plusHours(1), plusHours(5));
        approve(active);
        mvc.perform(post("/items/" + itemId + "/comment")
                        .header(HEADER, booker)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("text", "Ещё не вернул"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error", containsString("завершения")));

        long finished = seedFinishedBooking(booker, itemId);

        long secondItem = createItem(owner, "Точило", "Станок для заточки", true);
        long rejected = seedFinishedBooking(booker, secondItem);
        jdbc.update("UPDATE bookings SET status = 'REJECTED' WHERE id = ?", rejected);
        mvc.perform(post("/items/" + secondItem + "/comment")
                        .header(HEADER, booker)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("text", "Отклонена — отзыва нет"))))
                .andExpect(status().isForbidden());

        mvc.perform(post("/items/" + itemId + "/comment")
                        .header(HEADER, booker)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("text", "  Брал в аренду — работает отлично  "))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.text").value("Брал в аренду — работает отлично"))
                .andExpect(jsonPath("$.itemId").value(itemId))
                .andExpect(jsonPath("$.authorName").value("Арендатор"))
                .andExpect(jsonPath("$.authorId").value(booker));

        mvc.perform(post("/items/" + itemId + "/comment")
                        .header(HEADER, booker)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("text", "   "))))
                .andExpect(status().isBadRequest());

        mvc.perform(get("/items/" + itemId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.comments", hasSize(1)))
                .andExpect(jsonPath("$.comments[0].text").value("Брал в аренду — работает отлично"));

        mvc.perform(get("/items").header(HEADER, owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].comments", hasSize(1)));
    }

    @Test
    @DisplayName("Бронирования переживают перезапуск: статус хранится в БД как строка")
    void statusIsPersistedAsString() throws Exception {
        long bookingId = createBooking(booker, itemId, plusHours(1), plusHours(2));
        String status = jdbc.queryForObject("SELECT status FROM bookings WHERE id = ?", String.class, bookingId);
        org.junit.jupiter.api.Assertions.assertEquals(BookingStatus.WAITING.name(), status);
    }

    private long createUser(String name, String email) throws Exception {
        String body = mvc.perform(post("/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", name, "email", email))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(body).get("id").asLong();
    }

    private long createItem(long userId, String name, String description, boolean available) throws Exception {
        String body = mvc.perform(post("/items")
                        .header(HEADER, userId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", name, "description", description, "available", available))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(body).get("id").asLong();
    }

    private long createBooking(long userId, long itemId, LocalDateTime start, LocalDateTime end) throws Exception {
        String body = mvc.perform(post("/bookings")
                        .header(HEADER, userId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookingBody(itemId, start, end)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(body).get("id").asLong();
    }

    private void approve(long bookingId) throws Exception {
        mvc.perform(patch("/bookings/" + bookingId)
                        .header(HEADER, owner)
                        .param("approved", "true"))
                .andExpect(status().isOk());
    }

    private long seedFinishedBooking(long userId, long itemId) {
        jdbc.update("INSERT INTO bookings (item_id, booker_id, status, start_time, end_time, created) "
                        + "VALUES (?, ?, 'APPROVED', ?, ?, ?)",
                itemId, userId, LocalDateTime.now().minusDays(4), LocalDateTime.now().minusDays(2),
                LocalDateTime.now().minusDays(5));
        return jdbc.queryForObject("SELECT MAX(id) FROM bookings", Long.class);
    }

    private LocalDateTime plusHours(long hours) {
        return LocalDateTime.now().plusHours(hours).withNano(0);
    }

    private String bookingBody(long itemId, LocalDateTime start, LocalDateTime end) {
        return json(Map.of("itemId", itemId, "start", ISO.format(start), "end", ISO.format(end)));
    }

    private String json(Map<String, ?> values) {
        try {
            return mapper.writeValueAsString(values);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}

package ru.practicum.shareit.item;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.practicum.shareit.booking.Booking;
import ru.practicum.shareit.booking.BookingRepository;
import ru.practicum.shareit.booking.BookingStatus;
import ru.practicum.shareit.booking.dto.BookingShortDto;
import ru.practicum.shareit.exception.BadRequestException;
import ru.practicum.shareit.exception.ForbiddenException;
import ru.practicum.shareit.exception.NotFoundException;
import ru.practicum.shareit.item.dto.CommentDto;
import ru.practicum.shareit.item.dto.ItemDto;
import ru.practicum.shareit.item.model.Comment;
import ru.practicum.shareit.item.model.Item;
import ru.practicum.shareit.user.User;
import ru.practicum.shareit.user.UserService;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ItemServiceImpl implements ItemService {

    private final ItemRepository itemRepository;
    private final BookingRepository bookingRepository;
    private final CommentRepository commentRepository;
    private final UserService userService;

    @Override
    @Transactional
    public ItemDto create(Long userId, ItemDto dto) {
        if (!userService.exists(userId)) {
            throw new NotFoundException("Пользователь не найден: " + userId);
        }
        Item item = ItemMapper.toItem(dto);
        item.setOwner(userId);
        return ItemMapper.toItemDto(itemRepository.save(item));
    }

    @Override
    @Transactional
    public ItemDto update(Long userId, Long itemId, ItemDto dto) {
        if (!userService.exists(userId)) {
            throw new NotFoundException("Пользователь не найден: " + userId);
        }
        Item item = getItemOrThrow(itemId);
        if (!userId.equals(item.getOwner())) {
            throw new ForbiddenException("Редактировать вещь может только её владелец");
        }
        validatePatch(dto);
        ItemMapper.updateItem(item, dto);
        return ItemMapper.toItemDto(itemRepository.save(item));
    }

    @Override
    @Transactional(readOnly = true)
    public ItemDto getById(Long userId, Long itemId) {
        Item item = getItemOrThrow(itemId);
        return enrich(List.of(item), userId).get(0);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ItemDto> getAllByOwner(Long userId) {
        if (!userService.exists(userId)) {
            throw new NotFoundException("Пользователь не найден: " + userId);
        }
        return enrich(itemRepository.findAllByOwnerOrderByIdAsc(userId), userId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ItemDto> search(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        return itemRepository.search(text.strip()).stream()
                .map(ItemMapper::toItemDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public CommentDto addComment(Long userId, Long itemId, CommentDto dto) {
        if (dto.getText() == null || dto.getText().isBlank()) {
            throw new BadRequestException("Текст отзыва не может быть пустым");
        }
        User author = userService.getEntity(userId);
        Item item = getItemOrThrow(itemId);
        if (userId.equals(item.getOwner())) {
            throw new ForbiddenException("Нельзя оставить отзыв на собственную вещь");
        }
        LocalDateTime now = LocalDateTime.now();
        List<Booking> mine = bookingRepository.findAllByItem_IdAndBooker_Id(itemId, userId);
        boolean returned = mine.stream().anyMatch(b -> b.getStatus() == BookingStatus.APPROVED
                && b.getEnd().isBefore(now));
        if (!returned) {
            boolean stillRented = mine.stream().anyMatch(b -> b.getStatus() == BookingStatus.APPROVED);
            if (stillRented) {
                throw new BadRequestException("Отзыв можно оставить только после завершения аренды");
            }
            throw new ForbiddenException("Отзыв может оставить только пользователь, бравший вещь в аренду");
        }
        Comment comment = commentRepository.save(new Comment(dto.getText().strip(), item, author));
        return ItemMapper.toCommentDto(comment);
    }

    private Item getItemOrThrow(Long itemId) {
        return itemRepository.findById(itemId)
                .orElseThrow(() -> new NotFoundException("Вещь не найдена: " + itemId));
    }

    /**
     * Дополняет выдачу отзывами, а для владельца вещи — ещё и датами последней
     * и ближайшей брони. Брони и отзывы читаются одним запросом на весь список.
     */
    private List<ItemDto> enrich(List<Item> items, Long userId) {
        if (items.isEmpty()) {
            return List.of();
        }
        List<Long> ids = items.stream().map(Item::getId).collect(Collectors.toList());
        Map<Long, List<Comment>> comments = commentRepository.findAllByItemIds(ids).stream()
                .collect(Collectors.groupingBy(c -> c.getItem().getId()));
        Map<Long, List<Booking>> bookings = bookingRepository.findAllByItemIds(ids).stream()
                .collect(Collectors.groupingBy(b -> b.getItem().getId()));
        LocalDateTime now = LocalDateTime.now();

        List<ItemDto> result = new ArrayList<>(items.size());
        for (Item item : items) {
            ItemDto dto = ItemMapper.toItemDto(item);
            dto.setComments(comments.getOrDefault(item.getId(), List.of()).stream()
                    .map(ItemMapper::toCommentDto)
                    .collect(Collectors.toList()));
            if (userId != null && userId.equals(item.getOwner())) {
                List<Booking> itemBookings = bookings.getOrDefault(item.getId(), List.of());
                dto.setLastBooking(findLast(itemBookings, now));
                dto.setNextBooking(findNext(itemBookings, now));
                dto.setBookings(ItemMapper.toBookingShortDtoList(itemBookings));
            }
            result.add(dto);
        }
        return result;
    }

    /** самая поздняя из завершившихся подтверждённых бронирований */
    private BookingShortDto findLast(List<Booking> bookings, LocalDateTime now) {
        return bookings.stream()
                .filter(b -> b.getStatus() == BookingStatus.APPROVED)
                .filter(b -> !b.getEnd().isAfter(now))
                .max(Comparator.comparing(Booking::getEnd))
                .map(ItemMapper::toBookingShortDto)
                .orElse(null);
    }

    /** самая ранняя из ещё не начавшихся подтверждённых бронирований */
    private BookingShortDto findNext(List<Booking> bookings, LocalDateTime now) {
        return bookings.stream()
                .filter(b -> b.getStatus() == BookingStatus.APPROVED)
                .filter(b -> b.getStart().isAfter(now))
                .min(Comparator.comparing(Booking::getStart))
                .map(ItemMapper::toBookingShortDto)
                .orElse(null);
    }

    /** PATCH присылает только изменяемое поле, поэтому аннотации DTO не срабатывают */
    private void validatePatch(ItemDto dto) {
        if (dto.getName() != null && dto.getName().isBlank()) {
            throw new BadRequestException("Название не может быть пустым");
        }
        if (dto.getDescription() != null && dto.getDescription().isBlank()) {
            throw new BadRequestException("Описание не может быть пустым");
        }
    }
}

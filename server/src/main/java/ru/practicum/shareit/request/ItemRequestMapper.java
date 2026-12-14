package ru.practicum.shareit.request;

import ru.practicum.shareit.item.model.Item;
import ru.practicum.shareit.request.dto.ItemRequestDto;
import ru.practicum.shareit.request.dto.ItemRequestItemDto;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public final class ItemRequestMapper {

    private ItemRequestMapper() {
    }

    public static ItemRequestDto toDto(ItemRequest request, List<Item> items) {
        ItemRequestDto dto = new ItemRequestDto();
        dto.setId(request.getId());
        dto.setDescription(request.getDescription());
        dto.setCreated(request.getCreated());
        dto.setItems(items.stream()
                .map(i -> new ItemRequestItemDto(i.getId(), i.getName(), i.getOwner()))
                .collect(Collectors.toList()));
        return dto;
    }

    public static List<ItemRequestDto> toDtoList(List<ItemRequest> requests, List<Item> items) {
        Map<Long, List<Item>> byRequest = items.stream()
                .filter(i -> i.getRequestId() != null)
                .collect(Collectors.groupingBy(Item::getRequestId));
        return requests.stream()
                .map(r -> toDto(r, byRequest.getOrDefault(r.getId(), List.of())))
                .collect(Collectors.toList());
    }
}

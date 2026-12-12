package ru.practicum.shareit.request;

import ru.practicum.shareit.request.dto.ItemRequestDto;

import java.util.List;

public interface ItemRequestService {

    ItemRequestDto create(Long userId, ItemRequestDto dto);

    List<ItemRequestDto> getAllByRequestor(Long userId);

    List<ItemRequestDto> getAllOther(Long userId);

    ItemRequestDto getById(Long userId, Long requestId);
}

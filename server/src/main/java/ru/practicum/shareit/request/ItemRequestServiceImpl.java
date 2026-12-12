package ru.practicum.shareit.request;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.practicum.shareit.exception.NotFoundException;
import ru.practicum.shareit.item.ItemRepository;
import ru.practicum.shareit.item.model.Item;
import ru.practicum.shareit.request.dto.ItemRequestDto;
import ru.practicum.shareit.user.User;
import ru.practicum.shareit.user.UserService;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ItemRequestServiceImpl implements ItemRequestService {

    private final ItemRequestRepository requestRepository;
    private final ItemRepository itemRepository;
    private final UserService userService;

    @Override
    @Transactional
    public ItemRequestDto create(Long userId, ItemRequestDto dto) {
        User requestor = userService.getEntity(userId);
        ItemRequest saved = requestRepository.save(
                new ItemRequest(strip(dto.getDescription()), requestor, LocalDateTime.now()));
        return ItemRequestMapper.toDto(saved, List.of());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ItemRequestDto> getAllByRequestor(Long userId) {
        userService.getEntity(userId);
        return withItems(requestRepository.findAllByRequestor_IdOrderByCreatedDesc(userId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ItemRequestDto> getAllOther(Long userId) {
        userService.getEntity(userId);
        return withItems(requestRepository.findAllByOther(userId));
    }

    @Override
    @Transactional(readOnly = true)
    public ItemRequestDto getById(Long userId, Long requestId) {
        userService.getEntity(userId);
        ItemRequest request = requestRepository.findById(requestId)
                .orElseThrow(() -> new NotFoundException("Запрос не найден: " + requestId));
        return ItemRequestMapper.toDto(request, itemRepository.findAllByRequestId(requestId));
    }

    private List<ItemRequestDto> withItems(List<ItemRequest> requests) {
        List<Long> ids = requests.stream().map(ItemRequest::getId).collect(Collectors.toList());
        List<Item> items = ids.isEmpty() ? List.of() : itemRepository.findAllByRequestIdIn(ids);
        return ItemRequestMapper.toDtoList(requests, items);
    }

    private String strip(String description) {
        return description == null ? null : description.strip();
    }
}

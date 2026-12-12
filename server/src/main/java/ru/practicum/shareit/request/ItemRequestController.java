package ru.practicum.shareit.request;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ru.practicum.shareit.request.dto.ItemRequestDto;

import java.util.List;

@RestController
@RequestMapping("/requests")
@RequiredArgsConstructor
public class ItemRequestController {

    private static final String USER_HEADER = "X-Sharer-User-Id";

    private final ItemRequestService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ItemRequestDto create(@RequestHeader(USER_HEADER) Long userId,
                                @RequestBody ItemRequestDto dto) {
        return service.create(userId, dto);
    }

    @GetMapping
    public List<ItemRequestDto> getAllByRequestor(@RequestHeader(USER_HEADER) Long userId) {
        return service.getAllByRequestor(userId);
    }

    @GetMapping("/all")
    public List<ItemRequestDto> getAllOther(@RequestHeader(USER_HEADER) Long userId) {
        return service.getAllOther(userId);
    }

    @GetMapping("/{requestId}")
    public ItemRequestDto get(@RequestHeader(USER_HEADER) Long userId,
                              @PathVariable Long requestId) {
        return service.getById(userId, requestId);
    }
}

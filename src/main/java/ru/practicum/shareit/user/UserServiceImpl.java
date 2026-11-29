package ru.practicum.shareit.user;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.practicum.shareit.exception.BadRequestException;
import ru.practicum.shareit.exception.ConflictException;
import ru.practicum.shareit.exception.NotFoundException;
import ru.practicum.shareit.user.dto.UserDto;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private static final String EMAIL_PATTERN = "^[A-Za-z0-9_+&*-]+(?:\\.[A-Za-z0-9_+&*-]+)*@"
            + "(?:[A-Za-z0-9-]+\\.)+[A-Za-z]{2,7}$";

    private final UserRepository repository;

    @Override
    @Transactional
    public UserDto create(UserDto dto) {
        if (repository.existsByEmailIgnoreCase(dto.getEmail())) {
            throw new ConflictException("Email уже занят: " + dto.getEmail());
        }
        try {
            User saved = repository.save(UserMapper.toUser(dto));
            return UserMapper.toUserDto(saved);
        } catch (DataIntegrityViolationException e) {
            // гонка двух параллельных create с одним email: уникальный индекс спасает ситуацию
            throw new ConflictException("Email уже занят: " + dto.getEmail());
        }
    }

    @Override
    @Transactional
    public UserDto update(Long id, UserDto dto) {
        User user = getEntity(id);
        validatePatch(dto);
        if (dto.getEmail() != null
                && repository.existsByEmailIgnoreCaseAndIdNot(dto.getEmail(), id)) {
            throw new ConflictException("Email уже занят: " + dto.getEmail());
        }
        UserMapper.updateUser(user, dto);
        return UserMapper.toUserDto(repository.save(user));
    }

    @Override
    @Transactional(readOnly = true)
    public UserDto getById(Long id) {
        return UserMapper.toUserDto(getEntity(id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserDto> getAll() {
        return repository.findAll().stream()
                .map(UserMapper::toUserDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void delete(Long id) {
        getEntity(id);
        repository.deleteById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public User getEntity(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Пользователь не найден: " + id));
    }

    /** PATCH присылает только изменяемое поле, поэтому аннотации DTO не срабатывают */
    private void validatePatch(UserDto dto) {
        if (dto.getName() != null && dto.getName().isBlank()) {
            throw new BadRequestException("Имя не может быть пустым");
        }
        if (dto.getEmail() != null
                && (dto.getEmail().isBlank() || !dto.getEmail().matches(EMAIL_PATTERN))) {
            throw new BadRequestException("Некорректный формат email: " + dto.getEmail());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public boolean exists(Long id) {
        return repository.existsById(id);
    }
}

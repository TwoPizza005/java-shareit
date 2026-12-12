package ru.practicum.shareit.user.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import lombok.Data;

@Data
public class UserUpdateDto {

    private String name;

    @Email(message = "Некорректный формат email")
    private String email;

    @JsonIgnore
    @AssertTrue(message = "Имя не может быть пустым")
    public boolean isNameValid() {
        return name == null || !name.isBlank();
    }

    @JsonIgnore
    @AssertTrue(message = "Email не может быть пустым")
    public boolean isEmailValid() {
        return email == null || !email.isBlank();
    }
}

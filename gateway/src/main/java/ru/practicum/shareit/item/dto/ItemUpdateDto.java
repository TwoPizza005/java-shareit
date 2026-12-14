package ru.practicum.shareit.item.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import lombok.Data;

@Data
public class ItemUpdateDto {

    private String name;

    private String description;

    private Boolean available;

    @JsonIgnore
    @AssertTrue(message = "Название не может быть пустым")
    public boolean isNameValid() {
        return name == null || !name.isBlank();
    }

    @JsonIgnore
    @AssertTrue(message = "Описание не может быть пустым")
    public boolean isDescriptionValid() {
        return description == null || !description.isBlank();
    }
}

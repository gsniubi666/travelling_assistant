package com.gaoshang.travelling_assistant.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import org.hibernate.validator.constraints.URL;

@Data
public class AvatarDTO {
    @NotBlank(message = "头像地址不能为空")
    @URL
    private String avatar;
}

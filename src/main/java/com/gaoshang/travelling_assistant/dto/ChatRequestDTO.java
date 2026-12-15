package com.gaoshang.travelling_assistant.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ChatRequestDTO {
    //不传表示新建会话，传了表示继续该会话
    private Long sessionId;
    @NotBlank(message = "消息不能为空")
    private String message;
}

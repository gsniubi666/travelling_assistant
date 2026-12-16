package com.gaoshang.travelling_assistant.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

@Data
public class ShareCreateDTO {
    private String title;

    @NotEmpty(message = "请至少选择一条对话内容")
    private List<ShareMessageItem> messages;

    @Data
    public static class ShareMessageItem {
        private String role;
        private String content;
    }
}

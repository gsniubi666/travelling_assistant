package com.gaoshang.travelling_assistant.vo;

import com.gaoshang.travelling_assistant.dto.ShareCreateDTO;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class ChatShareVO {
    private String shareKey;
    private String title;
    private List<ShareCreateDTO.ShareMessageItem> messages;
    private LocalDateTime createTime;
}

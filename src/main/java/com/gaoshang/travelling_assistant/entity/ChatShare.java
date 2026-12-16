package com.gaoshang.travelling_assistant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("chat_share")
public class ChatShare {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String shareKey;
    private Long userId;
    private String title;
    private String contentJson;
    private LocalDateTime createTime;
}

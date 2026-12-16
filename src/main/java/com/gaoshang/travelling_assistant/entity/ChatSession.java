package com.gaoshang.travelling_assistant.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;

import java.time.LocalDateTime;

@Data
//会话实体类
public class ChatSession {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String title;
    // 会话摘要
    private String summary;
    // 最后一次摘要消息 ID,用于增量压缩，记录“已经摘要到哪条消息了
    private Long lastSummaryMsgId;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}

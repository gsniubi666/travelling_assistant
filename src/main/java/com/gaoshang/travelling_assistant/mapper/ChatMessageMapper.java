package com.gaoshang.travelling_assistant.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.gaoshang.travelling_assistant.entity.ChatMessage;
import com.gaoshang.travelling_assistant.entity.ChatSession;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ChatMessageMapper extends BaseMapper<ChatMessage> {
}

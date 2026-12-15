package com.gaoshang.travelling_assistant.controller;

import com.gaoshang.travelling_assistant.entity.ChatMessage;
import com.gaoshang.travelling_assistant.entity.ChatSession;
import com.gaoshang.travelling_assistant.service.ChatHistoryService;
import com.gaoshang.travelling_assistant.vo.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/chat/sessions")
@RequiredArgsConstructor
public class ChatHistoryController {
    private final ChatHistoryService chatHistoryService;
    /**
     * 获取当前登录用户的历史会话列表
     */
    @GetMapping
    public Result<List<ChatSession>> listSessions() {
        return Result.ok(chatHistoryService.listSessions());
    }

    /**
     * 获取某个会话下的聊天记录
     */
    @GetMapping("/{sessionId}/messages")
    public Result<List<ChatMessage>> listMessages(@PathVariable("sessionId") Long sessionId) {
        return Result.ok(chatHistoryService.listMessages(sessionId));
    }

    /**
     * 删除某个历史会话
     */
    @DeleteMapping("/{sessionId}")
    public Result<Void> deleteSession(@PathVariable("sessionId") Long sessionId) {
        chatHistoryService.deleteSession(sessionId);
        return Result.ok();
    }
}

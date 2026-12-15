package com.gaoshang.travelling_assistant.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.gaoshang.travelling_assistant.entity.ChatMessage;
import com.gaoshang.travelling_assistant.entity.ChatSession;
import com.gaoshang.travelling_assistant.mapper.ChatMessageMapper;
import com.gaoshang.travelling_assistant.mapper.ChatSessionMapper;
import com.gaoshang.travelling_assistant.utils.ThreadLocalUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ChatHistoryService {
    private final ChatSessionMapper chatSessionMapper;
    private final ChatMessageMapper chatMessageMapper;
    /**
     * 从 ThreadLocal 中获取当前登录用户 ID
     */
    public Long getCurrentUserId() {
        Map<String, Object> claims = ThreadLocalUtil.get();
        return Long.valueOf(claims.get("id").toString());
    }

    /**
     * 查询当前用户的所有历史会话（按最后更新时间倒序）
     */
    public List<ChatSession> listSessions() {
        Long userId = getCurrentUserId();
        return chatSessionMapper.selectList(
                new LambdaQueryWrapper<ChatSession>()
                        .eq(ChatSession::getUserId, userId)
                        .orderByDesc(ChatSession::getUpdateTime)
        );
    }
    /**
     * 查询指定会话下的全部消息（校验归属权，按 ID 升序）
     */
    public List<ChatMessage> listMessages(Long sessionId) {
        Long userId = getCurrentUserId();
        ChatSession session = chatSessionMapper.selectById(sessionId);
        if (session == null || !session.getUserId().equals(userId)) {
            throw new RuntimeException("会话不存在或无权访问");
        }
        return chatMessageMapper.selectList(
                new LambdaQueryWrapper<ChatMessage>()
                        .eq(ChatMessage::getSessionId, sessionId)
                        .orderByAsc(ChatMessage::getId)
        );
    }
    /**
     * 删除指定会话及其全部消息（校验归属权 + 事务保护）
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteSession(Long sessionId) {
        Long userId = getCurrentUserId();
        ChatSession session = chatSessionMapper.selectById(sessionId);
        if (session == null || !session.getUserId().equals(userId)) {
            throw new RuntimeException("会话不存在或无权删除");
        }
        chatMessageMapper.delete(
                new LambdaQueryWrapper<ChatMessage>().eq(ChatMessage::getSessionId, sessionId)
        );
        chatSessionMapper.deleteById(sessionId);
    }

    /**
     * 创建新会话或校验已有会话（供TravelService 调用）
     */
    public Long createOrVerifySession(Long userId, Long sessionId, String firstMessage) {
        if (sessionId != null) {
            ChatSession existing = chatSessionMapper.selectById(sessionId);
            if (existing == null || !existing.getUserId().equals(userId)) {
                throw new RuntimeException("会话不存在或无权继续该对话");
            }
            return existing.getId();
        }

        ChatSession session = new ChatSession();
        session.setUserId(userId);
        String trimmed = firstMessage == null ? "新对话" : firstMessage.trim();
        session.setTitle(trimmed.length() > 20 ? trimmed.substring(0, 20) + "..." : trimmed);
        chatSessionMapper.insert(session);
        return session.getId();
    }

    /**
     * 保存单条对话消息并刷新会话更新时间（供TravelService 调用）
     */
    public void saveMessage(Long sessionId, String role, String content) {
        ChatMessage msg = new ChatMessage();
        msg.setSessionId(sessionId);
        msg.setRole(role);
        msg.setContent(content);
        chatMessageMapper.insert(msg);

        // 更新会话的 update_time，保证最近聊过的会话排在最前
        ChatSession update = new ChatSession();
        update.setId(sessionId);
        update.setUpdateTime(LocalDateTime.now());
        chatSessionMapper.updateById(update);
    }
}

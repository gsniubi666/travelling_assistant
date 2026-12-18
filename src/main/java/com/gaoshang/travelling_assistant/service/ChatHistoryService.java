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
import java.util.*;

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

    /**
     * 获取用于大模型上下文的滑动窗口消息列表（含本次最新提问）
     *
     * @param sessionId 会话 ID
     * @param maxCount  最多携带的消息条数（建议 8~10 条，即 4~5 轮,目前是20）
     * @param maxChars  历史消息总字数上限（建议 5000 字，防止单条长攻略导致 Token 过大）
     * @return 按时间从早到晚排列的 {role, content} 列表
     */
    public List<Map<String, String>> getContextMessages(Long sessionId, Long lastSummaryMsgId,int maxCount, int maxChars) {
        // 1. 按 id 倒序取出 lastSummaryMsgId 之后、尚未被摘要的消息（最多 maxCount 条兜底）
        List<ChatMessage> descList = chatMessageMapper.selectList(
                new LambdaQueryWrapper<ChatMessage>()
                        .eq(ChatMessage::getSessionId, sessionId)
                        .gt(lastSummaryMsgId != null && lastSummaryMsgId > 0, ChatMessage::getId, lastSummaryMsgId)
                        .orderByDesc(ChatMessage::getId)
                        .last("LIMIT " + maxCount)
        );

        // 2. 从最新一条往回累加字数，做字符上限截断（第 0 条当前提问无条件保留 ）
        List<Map<String, String>> window = new ArrayList<>();
        int totalChars = 0;
        for (int i = 0; i < descList.size(); i++) {
            ChatMessage msg = descList.get(i);
            String content = msg.getContent() == null ? "" : msg.getContent();
            if (i > 0 && totalChars + content.length() > maxChars) {
                break;
            }
            totalChars += content.length();

            Map<String, String> item = new HashMap<>();
            item.put("role", msg.getRole());
            item.put("content", content);
            window.add(item);
        }

        // 3. 反转回时间正序（由早到晚），符合大模型 messages 格式要求
        Collections.reverse(window);
        return window;
    }

    /**
     * 根据会话 ID 查询会话详情（用于读取 summary 和 lastSummaryMsgId）
     */
    public ChatSession getSessionById(Long sessionId) {
        return chatSessionMapper.selectById(sessionId);
    }

    /**
     * 查询已滑出滑动窗口、且尚未被增量摘要的旧消息列表
     *
     * @param sessionId        会话 ID
     * @param windowSize       当前滑动窗口大小（如 10）
     * @param lastSummaryMsgId 上次已摘要到的最后一条消息 ID
     * @return 按时间正序排列的待压缩旧消息
     */
    public List<ChatMessage> getPendingSummaryMessages(Long sessionId, int windowSize, Long lastSummaryMsgId) {
        // 1. 取出当前窗口内的最新 windowSize 条消息
        List<ChatMessage> windowList = chatMessageMapper.selectList(
                new LambdaQueryWrapper<ChatMessage>()
                        .select(ChatMessage::getId)
                        .eq(ChatMessage::getSessionId, sessionId)
                        .orderByDesc(ChatMessage::getId)
                        .last("LIMIT " + windowSize)
        );
        // 会话消息还没超过窗口大小，无需摘要
        if (windowList.size() < windowSize) {
            return Collections.emptyList();
        }

        // 2. 窗口内最老那条消息的 ID（即窗口左边界）
        Long minWindowId = windowList.get(windowList.size() - 1).getId();
        long startId = lastSummaryMsgId == null ? 0L : lastSummaryMsgId;

        // 3. 查出 (startId, minWindowId) 区间内尚未压缩的旧消息
        return chatMessageMapper.selectList(
                new LambdaQueryWrapper<ChatMessage>()
                        .eq(ChatMessage::getSessionId, sessionId)
                        .gt(ChatMessage::getId, startId)
                        .lt(ChatMessage::getId, minWindowId)
                        .orderByAsc(ChatMessage::getId)
        );
    }

    /**
     * 更新会话的长期记忆摘要与已摘要边界 ID
     */
    public void updateSummary(Long sessionId, String summary, Long lastSummaryMsgId) {
        ChatSession update = new ChatSession();
        update.setId(sessionId);
        update.setSummary(summary);
        update.setLastSummaryMsgId(lastSummaryMsgId);
        chatSessionMapper.updateById(update);
    }
}

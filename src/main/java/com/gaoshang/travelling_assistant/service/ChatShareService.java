package com.gaoshang.travelling_assistant.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gaoshang.travelling_assistant.dto.ShareCreateDTO;
import com.gaoshang.travelling_assistant.entity.ChatShare;
import com.gaoshang.travelling_assistant.mapper.ChatShareMapper;
import com.gaoshang.travelling_assistant.vo.ChatShareVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

/**
 * AI 对话分享业务层：负责生成分享快照短链与公开详情查询
 */
@Service
@RequiredArgsConstructor
public class ChatShareService {
    private final ChatShareMapper chatShareMapper;
    private final ChatHistoryService chatHistoryService;
    // Jackson 序列化工具，用于将勾选的消息列表转成 JSON 快照存入数据库
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 创建对话分享快照并生成唯一短码
     *
     * @param dto 分享请求参数（含可选标题及勾选的消息列表）
     * @return 12 位随机分享短码 shareKey（用于拼接前端公开访问链接）
     */
    public String createShare(ShareCreateDTO dto) {
        // 获取当前登录用户 ID，记录分享创建人
        Long userId = chatHistoryService.getCurrentUserId();
        // 生成 12 位随机短码替代自增主键，避免外部通过修改 URL 数字遍历他人的对话
        String shareKey = UUID.randomUUID().toString().replace("-", "").substring(0, 12);

        // 若前端未传标题，则默认截取第一条选中消息的前 20 个字符作为标题
        String title = dto.getTitle();
        if (title == null || title.isBlank()) {
            String firstContent = dto.getMessages().get(0).getContent();
            String trimmed = firstContent == null ? "AI 旅游对话分享" : firstContent.trim();
            title = trimmed.length() > 20 ? trimmed.substring(0, 20) + "..." : trimmed;
        }

        try {
            // 持久化消息快照 JSON（即使原历史会话后续被删除，已分享的链接依然有效）
            ChatShare share = new ChatShare();
            share.setShareKey(shareKey);
            share.setUserId(userId);
            share.setTitle(title);
            share.setContentJson(objectMapper.writeValueAsString(dto.getMessages()));
            chatShareMapper.insert(share);
            return shareKey;
        } catch (Exception e) {
            throw new RuntimeException("生成分享链接失败：" + e.getMessage(), e);
        }
    }

    /**
     * 根据分享短码查询公开的对话快照详情（免登录接口调用）
     *
     * @param shareKey URL 中的 12 位分享短码
     * @return 脱敏后的分享展示数据（不包含 userId 等隐私信息）
     */
    public ChatShareVO getShareDetail(String shareKey) {
        ChatShare share = chatShareMapper.selectOne(
                new LambdaQueryWrapper<ChatShare>().eq(ChatShare::getShareKey, shareKey)
        );
        if (share == null) {
            throw new RuntimeException("分享内容不存在或已失效");
        }

        try {
            // 将数据库中的快照 JSON 反序列化回消息列表
            List<ShareCreateDTO.ShareMessageItem> items = objectMapper.readValue(
                    share.getContentJson(),
                    new TypeReference<List<ShareCreateDTO.ShareMessageItem>>() {}
            );
            ChatShareVO vo = new ChatShareVO();
            vo.setShareKey(share.getShareKey());
            vo.setTitle(share.getTitle());
            vo.setMessages(items);
            vo.setCreateTime(share.getCreateTime());
            return vo;
        } catch (Exception e) {
            throw new RuntimeException("解析分享内容失败", e);
        }
    }
}

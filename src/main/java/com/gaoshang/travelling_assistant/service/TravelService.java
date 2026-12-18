package com.gaoshang.travelling_assistant.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gaoshang.travelling_assistant.entity.ChatMessage;
import com.gaoshang.travelling_assistant.entity.ChatSession;
import jakarta.annotation.PostConstruct;
import com.gaoshang.travelling_assistant.utils.LLMutils;
import com.gaoshang.travelling_assistant.vo.StreamChunkVO;
import com.gaoshang.travelling_assistant.vo.StreamDoneVO;
import com.gaoshang.travelling_assistant.vo.StreamErrorVO;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import com.gaoshang.travelling_assistant.vo.TravelRecommendVO;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.DigestUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;


@Slf4j
@Service
public class TravelService {
    @Value("${llm.api-key}")
    private String apiKey;
    @Value("${llm.base-url}")
    private String baseUrl;
    @Value("${llm.model}")
    private String model;

    private LLMutils llmUtils;
    private ObjectMapper objectMapper = new ObjectMapper();

    @PostConstruct
    public void init() {
        this.llmUtils = new LLMutils(apiKey, baseUrl, model);
    }

    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    @Autowired
    private ChatHistoryService chatHistoryService;

    @Resource(name = "chatExecutor")
    private ThreadPoolExecutor chatExecutor;

    @Resource(name = "summaryExecutor")
    private ThreadPoolExecutor summaryExecutor;

    private static final Set<String> HOT_FAQ_SET = Set.of(
            "北京有哪些必去的景点",
            "上海美食推荐",
            "成都三日游攻略",
            "如何选择旅行保险",
            "冬季国内有哪些暖冬旅游城市推荐",
            "春节出游怎么规划才能避开人潮",
            "带老人和小孩出行有什么实用建议",
            "自由行出发前必带物品清单"
    );


    public TravelRecommendVO recommend(String city, Integer days, Double budget) {
        TravelRecommendVO result = new TravelRecommendVO();
        String prompt = buildTravelPrompt(city, budget, days);
        try {
            String response = llmUtils.chat(null, prompt);
            return parseTravelResponse(response);
        } catch (Exception e) {
            result.setSuccess(false);
            result.setError("旅游推荐失败");
            return result;
        }
    }

    // service旅游推荐返回数据处理
    private TravelRecommendVO parseTravelResponse(String response) {
        TravelRecommendVO result = new TravelRecommendVO();

        try {
            String jsonContent = extractJson(response);
            if (jsonContent != null) {
                result = objectMapper.readValue(jsonContent, TravelRecommendVO.class);
            } else {
                result.setSuccess(false);
                result.setError("未能从响应中提取JSON");
                result.setRawResponse(response);
            }
        } catch (Exception e) {
            result.setSuccess(false);
            result.setError("JSON解析失败");
            result.setRawResponse(response);
        }

        return result;
    }

    private String extractJson(String response) {
        if (response == null || response.isEmpty()) {
            return null;
        }

        String[] patterns = {
                "```json\\n([\\s\\S]*?)\\n```",
                "```\\n([\\s\\S]*?)\\n```"
        };

        for (String pattern : patterns) {
            java.util.regex.Pattern p = java.util.regex.Pattern.compile(pattern);
            java.util.regex.Matcher m = p.matcher(response);
            if (m.find()) {
                return m.group(1);
            }
        }

        int start = response.indexOf('{');
        int end = response.lastIndexOf('}');
        if (start != -1 && end != -1 && end > start) {
            return response.substring(start, end + 1);
        }

        return null;
    }

    private String buildTravelPrompt(String city, Double budget, Integer days) {
        return "你是一个专业的旅游规划师，擅长根据用户的需求生成详细的旅行行程。\n\n" +
                "请根据以下信息为用户生成一份详细的旅游规划：\n" +
                "- 目的地城市：" + city + "\n" +
                "- 预算：" + budget + "元\n" +
                "- 旅行天数：" + days + "天\n\n" +
                "要求：\n" +
                "1. 每天的行程安排（上午、下午、晚上）\n" +
                "2. 每个景点的详细介绍\n" +
                "3. 交通建议\n" +
                "4. 预算分配明细\n" +
                "5. 注意事项\n\n" +
                "请以JSON格式输出，结构如下：\n" +
                "{\n" +
                "  \"success\": true,\n" +
                "  \"city\": \"城市名\",\n" +
                "  \"days\": 天数,\n" +
                "  \"totalBudget\": 总预算,\n" +
                "  \"dailyItinerary\": [\n" +
                "    {\n" +
                "      \"day\": 1,\n" +
                "      \"date\": \"第1天\",\n" +
                "      \"morning\": {\n" +
                "        \"spot\": \"景点名称\",\n" +
                "        \"duration\": \"游览时长\",\n" +
                "        \"ticket\": \"门票价格\",\n" +
                "        \"transportation\": \"交通方式\",\n" +
                "        \"description\": \"景点介绍\"\n" +
                "      },\n" +
                "      \"afternoon\": {\n" +
                "        \"spot\": \"景点名称\",\n" +
                "        \"duration\": \"游览时长\",\n" +
                "        \"ticket\": \"门票价格\",\n" +
                "        \"transportation\": \"交通方式\",\n" +
                "        \"description\": \"景点介绍\"\n" +
                "      },\n" +
                "      \"evening\": {\n" +
                "        \"spot\": \"活动名称\",\n" +
                "        \"duration\": \"活动时长\",\n" +
                "        \"ticket\": \"费用\",\n" +
                "        \"transportation\": \"交通方式\",\n" +
                "        \"description\": \"活动介绍\"\n" +
                "      }\n" +
                "    }\n" +
                "  ],\n" +
                "  \"budgetBreakdown\": {\n" +
                "    \"accommodation\": 住宿费用,\n" +
                "    \"food\": 餐饮费用,\n" +
                "    \"transportation\": 交通费用,\n" +
                "    \"tickets\": 门票费用,\n" +
                "    \"other\": 其他费用\n" +
                "  },\n" +
                "  \"tips\": [\"提示1\", \"提示2\", \"提示3\"],\n" +
                "  \"warnings\": [\"注意事项1\", \"注意事项2\"]\n" +
                "}\n\n" +
                "请确保JSON格式正确，可以被解析。";
    }

    public SseEmitter chat(Long userId, Long sessionId, String message) {
        SseEmitter emitter = new SseEmitter(180000L);

        // 1. 创建新会话或校验已有会话归属权，并先将用户提问写入 MySQL
        Long realSessionId = chatHistoryService.createOrVerifySession(userId, sessionId, message);
        chatHistoryService.saveMessage(realSessionId, "user", message);

        ChatSession currentSession = chatHistoryService.getSessionById(realSessionId);
        Long lastSummaryMsgId = currentSession != null ? currentSession.getLastSummaryMsgId() : null;
        // 读取 lastSummaryMsgId 之后的全部未摘要消息（最多 20 条兜底，总字数不超过 8000 字）
        List<Map<String, String>> contextMessages = chatHistoryService.getContextMessages(realSessionId, lastSummaryMsgId, 20, 15000);
        boolean isFirstTurn = contextMessages.size() <= 1;

        // 2. 归一化提问文本，仅对固定的常见问题 / 季节热榜做 Redis 缓存保护
        String normalized = normalizeQuestion(message);
        //只有当当前会话是首轮提问（没有更早的历史消息）时，才走 HOT_FAQ_SET 的 Redis 固定缓存，防止热点问题缓存造成上下文失去连贯性
        boolean isHotFaq = isFirstTurn && HOT_FAQ_SET.contains(normalized);
        String cacheKey = "travel:chat:faq:" + DigestUtils.md5DigestAsHex(normalized.getBytes(StandardCharsets.UTF_8));

        // 发送的处理逻辑
        /*
        1.如果只在主线程里调用 chatStream，代码会一直卡在 chatStream 里出不来，return emitter 根本执行不到，也就无法实现“边生成边推送
        2.避免占死Tomcat请求线程：Tomcat 用来接收 HTTP 请求的线程池大小是有限的。把耗时的“等大模型 + 读流”放到异步子线程里，
            Tomcat主线程把 emitter 返回后就立刻被释放去处理别人的请求了，不会因为几十个用户同时聊天就把服务器线程耗尽
         */
        try {
            //把这个 Runnable 塞进线程池队列，有空闲线程就跑，没有就排队
            chatExecutor.execute(() -> {
                try {
                    // 3. 先把真实 sessionId 推给前端保存  避免后续后端每发一句话都新建一条会话，无法把多轮问答合并成同一条历史记录
                    //前端的 currentSessionId 是由前端自己维护的变量，数据库自增生成了 15 这件事，后端不说，前端是不知道的
                    String metaJson = objectMapper.writeValueAsString(
                            Map.of("type", "meta", "sessionId", realSessionId)
                    );
                    emitter.send(SseEmitter.event().data(metaJson));

                    String finalAnswer = null;

                    // 4. 命中固定热门问题缓存时，分片推送给前端
                    if (isHotFaq) {
                        try {
                            String cachedAnswer = stringRedisTemplate.opsForValue().get(cacheKey);
                            if (cachedAnswer != null && !cachedAnswer.isBlank()) {
                                sendCachedChunks(emitter, cachedAnswer);
                                finalAnswer = cachedAnswer;
                            }
                        } catch (Exception cacheEx) {
                            log.warn("读取常见问题缓存失败，降级请求大模型, cacheKey={}, err={}", cacheKey, cacheEx.getMessage());
                        }
                    }

                    // 5. 未命中缓存，正常调用大模型流式接口
                    if (finalAnswer == null) {
                        String systemPrompt = "你是一个友好的旅游助手，请用中文回答用户关于旅游的问题。";
                        // 如果该会话已有压缩摘要，拼入 systemPrompt 作为长期记忆
                        if (currentSession != null && currentSession.getSummary() != null && !currentSession.getSummary().isBlank()) {
                            systemPrompt += "\n\n【历史对话关键摘要（供参考）】：\n" + currentSession.getSummary();
                        }
                        Consumer<String> callback = content -> {
                            try {
                                String json = objectMapper.writeValueAsString(StreamChunkVO.of(content));
                                emitter.send(SseEmitter.event().data(json));
                            } catch (Exception e) {
                                log.warn("SSE推送消息片段失败, sessionId={}, err={}", realSessionId, e.getMessage());
                            }
                        };
                        finalAnswer = llmUtils.chatStreamWithHistory(systemPrompt, contextMessages, callback);

                        // 热门问题回写 Redis（缓存 7 天）
                        if (isHotFaq && finalAnswer != null && !finalAnswer.isBlank()) {
                            try {
                                stringRedisTemplate.opsForValue().set(cacheKey, finalAnswer, 7, TimeUnit.DAYS);
                            } catch (Exception cacheEx) {
                                log.warn("写入常见问题缓存失败, cacheKey={}, err={}", cacheKey, cacheEx.getMessage());
                            }
                        }
                    }

                    // 6. 将 AI 完整回复持久化到 MySQL
                    if (finalAnswer != null && !finalAnswer.isBlank()) {
                        chatHistoryService.saveMessage(realSessionId, "assistant", finalAnswer);
                        // 异步检查并压缩滑出窗口的旧消息，不阻塞后续 SSE 完成事件推送
                        //DiscardPolicy，队列满时会自动静默丢弃，不会抛出异常影响主对话
                        summaryExecutor.execute(() -> compressSummaryIfNeeded(realSessionId));
                    }

                    // 7. 发送完成事件并关闭连接
                    String doneJson = objectMapper.writeValueAsString(StreamDoneVO.of());
                    emitter.send(SseEmitter.event().data(doneJson));
                    emitter.complete();
                } catch (Exception e) {
                    try {
                        String errorJson = objectMapper.writeValueAsString(StreamErrorVO.of(e.getMessage()));
                        emitter.send(SseEmitter.event().data(errorJson));
                    } catch (Exception e1) {
                        log.warn("SSE推送错误消息失败, sessionId={}, err={}", realSessionId, e1.getMessage());
                    }
                    emitter.completeWithError(e);
                }
            });
        } catch (RejectedExecutionException ex) {
            log.warn("对话线程池已满，拒绝请求, userId={}, sessionId={}", userId, realSessionId);
            try {
                String errorJson = objectMapper.writeValueAsString(StreamErrorVO.of("当前咨询人数过多，请稍后再试"));
                emitter.send(SseEmitter.event().data(errorJson));
                emitter.complete();
            } catch (Exception ignored) {
                emitter.completeWithError(ex);
            }
        }
        return emitter;
    }

    private String normalizeQuestion(String message) {
        if (message == null) {
            return "";
        }
        return message.trim().replaceAll("[？?！!。.]+$", "");
    }

    //把 Redis 里缓存的整段文本“切碎”成小片段，按前端能识别的 SSE 格式模拟流式推过去
    private void sendCachedChunks(SseEmitter emitter, String fullContent) throws Exception {
        int chunkSize = 12;
        for (int i = 0; i < fullContent.length(); i += chunkSize) {
            String chunk = fullContent.substring(i, Math.min(i + chunkSize, fullContent.length()));
            String json = objectMapper.writeValueAsString(StreamChunkVO.of(chunk));
            emitter.send(SseEmitter.event().data(json));
            Thread.sleep(15);
        }
    }

    /**
     * 增量摘要压缩：当滑出最近 10 条窗口、且尚未摘要的消息达到 6 条（3 轮）时，
     * 调用大模型将旧摘要与新滑出消息合并浓缩，写回 chat_session.summary
     */
    private void compressSummaryIfNeeded(Long sessionId) {
        try {
            ChatSession session = chatHistoryService.getSessionById(sessionId);
            if (session == null) {
                return;
            }

            // 查出滑出最近 10 条窗口且尚未被摘要过的消息
            List<ChatMessage> pending = chatHistoryService.getPendingSummaryMessages(
                    sessionId, 10, session.getLastSummaryMsgId()
            );
            // 攒够 6条（3 轮）再压缩一次，避免每轮都调大模型浪费 token
            if (pending == null || pending.size() < 6) {
                return;
            }

            StringBuilder sb = new StringBuilder();
            if (session.getSummary() != null && !session.getSummary().isBlank()) {
                sb.append("【已有摘要】：\n").append(session.getSummary()).append("\n\n");
            }
            sb.append("【新增需要合并的早期对话】：\n");
            for (ChatMessage msg : pending) {
                String roleName = "user".equals(msg.getRole()) ? "用户" : "助手";
                sb.append(roleName).append("：").append(msg.getContent()).append("\n");
            }

            String summarySystemPrompt = "你是一个对话记忆压缩助手。请把【已有摘要】和【新增需要合并的早期对话】合并浓缩为一段不超过200字的客观摘要。"
                    + "务必保留用户的核心约束与偏好（例如：目的地、天数、预算、同行人群、禁忌或偏好等），去掉寒暄和冗长描述，直接输出摘要文本。";

            String newSummary = llmUtils.chat(summarySystemPrompt, sb.toString());
            if (newSummary != null && !newSummary.isBlank()) {
                Long latestMsgId = pending.get(pending.size() - 1).getId();
                chatHistoryService.updateSummary(sessionId, newSummary.trim(), latestMsgId);
                log.info("增量摘要压缩完成, sessionId={}, compressedCount={}, latestMsgId={}",
                        sessionId, pending.size(), latestMsgId);
            }
        } catch (Exception e) {
            // 摘要压缩属于后台增强逻辑，失败仅记录日志，不影响主流程
            log.error("增量摘要压缩失败, sessionId={}, err={}", sessionId, e.getMessage(), e);
        }
    }
}

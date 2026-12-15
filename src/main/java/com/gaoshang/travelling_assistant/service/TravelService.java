package com.gaoshang.travelling_assistant.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import com.gaoshang.travelling_assistant.utils.LLMutils;
import com.gaoshang.travelling_assistant.vo.StreamChunkVO;
import com.gaoshang.travelling_assistant.vo.StreamDoneVO;
import com.gaoshang.travelling_assistant.vo.StreamErrorVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import com.gaoshang.travelling_assistant.vo.TravelRecommendVO;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.DigestUtils;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;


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


    public TravelRecommendVO recommend (String city, Integer days, Double budget) {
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

        // 2. 归一化提问文本，仅对固定的常见问题 / 季节热榜做 Redis 缓存保护
        String normalized = normalizeQuestion(message);
        boolean isHotFaq = HOT_FAQ_SET.contains(normalized);
        String cacheKey = "travel:chat:faq:" + DigestUtils.md5DigestAsHex(normalized.getBytes(StandardCharsets.UTF_8));

        // 发送的处理逻辑
        /*
        1.如果只在主线程里调用 chatStream，代码会一直卡在 chatStream 里出不来，return emitter 根本执行不到，也就无法实现“边生成边推送
        2.避免占死Tomcat请求线程：Tomcat 用来接收 HTTP 请求的线程池大小是有限的。把耗时的“等大模型 + 读流”放到异步子线程里，
            Tomcat主线程把 emitter 返回后就立刻被释放去处理别人的请求了，不会因为几十个用户同时聊天就把服务器线程耗尽
         */

        new Thread(() -> {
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
                        System.out.println("读取常见问题缓存失败，降级请求大模型：" + cacheEx.getMessage());
                    }
                }

                // 5. 未命中缓存，正常调用大模型流式接口
                if (finalAnswer == null) {
                    String systemPrompt = "你是一个友好的旅游助手，请用中文回答用户关于旅游的问题。";
                    Consumer<String> callback = content -> {
                        try {
                            String json = objectMapper.writeValueAsString(StreamChunkVO.of(content));
                            emitter.send(SseEmitter.event().data(json));
                        } catch (Exception e) {
                            System.out.println("发送消息失败：" + e);
                        }
                    };
                    finalAnswer = llmUtils.chatStream(systemPrompt, message, callback);

                    // 热门问题回写 Redis（缓存 7 天）
                    if (isHotFaq && finalAnswer != null && !finalAnswer.isBlank()) {
                        try {
                            stringRedisTemplate.opsForValue().set(cacheKey, finalAnswer, 7, TimeUnit.DAYS);
                        } catch (Exception cacheEx) {
                            System.out.println("写入常见问题缓存失败：" + cacheEx.getMessage());
                        }
                    }
                }

                // 6. 将 AI 完整回复持久化到 MySQL
                if (finalAnswer != null && !finalAnswer.isBlank()) {
                    chatHistoryService.saveMessage(realSessionId, "assistant", finalAnswer);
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
                    System.out.println("发送错误消息失败：" + e1);
                }
                emitter.completeWithError(e);
            }
        }).start();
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
}

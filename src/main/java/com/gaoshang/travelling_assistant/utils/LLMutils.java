package com.gaoshang.travelling_assistant.utils;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import okhttp3.*;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

@Slf4j
public class LLMutils {
    private String apiKey;
    private String baseUrl;
    private String model;
    private OkHttpClient client;
    //Jackson 的核心工具类，负责 JSON 字符串与 Java 数据之间的转换
    private ObjectMapper objectMapper = new ObjectMapper();

    public LLMutils(String apiKey, String baseUrl, String model) {
        this.apiKey = apiKey;
        this.baseUrl = baseUrl;
        this.model = model;
        this.client = new OkHttpClient.Builder()
                .connectTimeout(60, TimeUnit.SECONDS)
                .readTimeout(120, TimeUnit.SECONDS)
                .writeTimeout(60, TimeUnit.SECONDS)
                .build();
    }

    // 旅游推荐接口..
    public String chat(String systemPrompt, String userPrompt) {
        String requestBody = buildRequestBody(systemPrompt, userPrompt, false);
//        System.out.println(requestBody);
        // 创建一个post请求
        Request request = new Request.Builder()
                .url(baseUrl + "/chat/completions")
                .addHeader("Content-Type", "application/json")
                .addHeader("Authorization", "Bearer " + apiKey)
                .post(RequestBody.create(requestBody, MediaType.parse("application/json; charset=utf-8")))
                .build();
        long startTime = System.currentTimeMillis();
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                log.error("LLM同步调用失败, model={}, code={}", model, response.code());
                throw new IOException("LLM调用异常：" + response.code());
            }
            String responseBody = response.body().string();
            log.info("LLM同步调用完成, model={}, costMs={}", model, System.currentTimeMillis() - startTime);
            return extractContent(responseBody);
        } catch (IOException e) {
            log.error("LLM同步调用IO异常, model={}, err={}", model, e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    // 模型返回数据处理
    //用 Jackson 把大模型返回的 JSON 字符串解析成“树状结构”，并安全地取出里面的 choices 字段
    private String extractContent(String responseBody) throws IOException {
        JsonNode root = objectMapper.readTree(responseBody);
        //从根节点root里按按字段名 "choices" 找到对应的子节点，找不到不会返回null，而是返回一个安全的 MissingNode
        JsonNode choices = root.path("choices");
        //一层层取出 choices[0].message.content 里的真实文本内容
        if (choices.isArray() && choices.size() > 0) {
            return choices.get(0).path("message").path("content").asText();
        }
        return "";
    }
    //拼接成符合 OpenAI 接口规范的 JSON 请求体
    public String buildRequestBody(String systemPrompt, String userPrompt, Boolean stream) {
        StringBuilder str = new StringBuilder();
        str.append("{");
        str.append("\"model\":\"" + model + "\",");
        str.append("\"stream\":" + stream + ",");
        str.append("\"messages\":[");
        if (systemPrompt != null && !systemPrompt.isEmpty()) {
            str.append("{\"role\":\"system\",\"content\":\"" + systemPrompt + "\"},");
        }
        str.append("{\"role\":\"user\",\"content\":\"" + escapeJson(userPrompt) + "\"}");
        str.append("],");
        str.append("\"temperature\":0.7");
        str.append("}");
        return str.toString();
    }

    // JSON字符串转义方法
    //作用：把用户输入里的反斜杠 \、双引号 "、换行 \n、回车 \r、制表符 \t 转义掉，防止直接拼 JSON 字符串时破坏格式导致请求报错
    private String escapeJson(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("\\", "\\\\")      // 转义反斜杠
                .replace("\"", "\\\"")      // 转义双引号
                .replace("\n", "\\n")       // 转义换行符
                .replace("\r", "\\r")       // 转义回车符
                .replace("\t", "\\t");      // 转义制表符
    }

    /**
     *向大模型发送流式请求（stream = true），用 BufferedReader 一行行读取模型吐出的 SSE 数据（data: ...），
     * 每读到一段文字就立刻通过 callback.accept(content) 回调给调用方（TravelService 里再通过 SseEmitter 推给前端），
     * 读到 [DONE] 结束，最后也会返回拼接好的完整文本
     */
    public String chatStream(String systemPrompt, String userPrompt, Consumer<String> callback) throws IOException {
        String requestBody = buildRequestBody(systemPrompt, userPrompt, true);
        // 创建请求
        Request request = new Request.Builder()
                .url(baseUrl + "/chat/completions")
                .addHeader("Content-Type", "application/json")
                .addHeader("Authorization", "Bearer " + apiKey)
                .addHeader("Accept", "text/event-stream")
                .post(RequestBody.create(requestBody, MediaType.parse("application/json; charset=utf-8")))
                .build();
        // 记录完整的内容
        StringBuilder fullContent = new StringBuilder();

        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new IOException("LLM调用异常：" + response.code());
            }
            try(BufferedReader reader = new BufferedReader(new InputStreamReader(response.body().byteStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.startsWith("data: ")) {
                        // 截取字符串
                        String data = line.substring(6);
                        if ("[DONE]".equals(data)) {
                            break;
                        }
                        String content = parseStreamContent(data);
                        if (content != null && !content.isEmpty()) {
                            fullContent.append(content);
                            if (callback != null) {
                                callback.accept(content);
                            }
                        }
                    }
                }
            }
        }
        return fullContent.toString();
    }

    /**
     * 使用 Jackson ObjectMapper 构造多轮对话请求体，自动处理特殊字符转义
     */
    private String buildHistoryRequestBody(String systemPrompt, List<Map<String, String>> historyMessages, Boolean stream) throws IOException {
        List<Map<String, String>> allMessages = new ArrayList<>();
        // system 提示词永远放在第 1 条，不参与滑动淘汰
        if (systemPrompt != null && !systemPrompt.isEmpty()) {
            allMessages.add(Map.of("role", "system", "content", systemPrompt));
        }
        if (historyMessages != null && !historyMessages.isEmpty()) {
            allMessages.addAll(historyMessages);
        }

        Map<String, Object> body = new HashMap<>();
        body.put("model", model);
        body.put("stream", stream);
        body.put("messages", allMessages);
        body.put("temperature", 0.7);
        return objectMapper.writeValueAsString(body);
    }

    /**
     * 支持多轮上下文记忆的流式对话接口
     *
     * @param systemPrompt    系统角色设定（置顶）
     * @param historyMessages 滑动窗口裁剪后的历史消息（含本次最新提问）
     * @param callback        每收到一小段回复时的实时回调
     * @return 本次 AI 完整回复文本
     */
    public String chatStreamWithHistory(String systemPrompt, List<Map<String, String>> historyMessages, Consumer<String> callback) throws IOException {
        String requestBody = buildHistoryRequestBody(systemPrompt, historyMessages, true);
        Request request = new Request.Builder()
                .url(baseUrl + "/chat/completions")
                .addHeader("Content-Type", "application/json")
                .addHeader("Authorization", "Bearer " + apiKey)
                .addHeader("Accept", "text/event-stream")
                .post(RequestBody.create(requestBody, MediaType.parse("application/json; charset=utf-8")))
                .build();

        long startTime = System.currentTimeMillis();
        StringBuilder fullContent = new StringBuilder();
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                log.error("LLM流式调用失败, model={}, code={}", model, response.code());
                throw new IOException("LLM调用异常：" + response.code());
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(response.body().byteStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.startsWith("data: ")) {
                        String data = line.substring(6);
                        if ("[DONE]".equals(data)) {
                            break;
                        }
                        String content = parseStreamContent(data);
                        if (content != null && !content.isEmpty()) {
                            fullContent.append(content);
                            if (callback != null) {
                                callback.accept(content);
                            }
                        }
                    }
                }
            }
        }
        log.info("LLM多轮流式调用完成, model={}, historySize={}, replyLength={}, costMs={}",
                model, historyMessages == null ? 0 : historyMessages.size(), fullContent.length(), System.currentTimeMillis() - startTime);
        return fullContent.toString();
    }

    // 大模型返回对话流数据处理函数
    //流式接口（chatStream）返回的是增量片段，路径是 choices[0].delta.content（delta 就是“增量”的意思）
    private String parseStreamContent(String data) {
        try {
            JsonNode root = objectMapper.readTree(data);
            JsonNode choices = root.path("choices");
            if (choices.isArray() && choices.size() > 0) {
                //提取大模型流式响应时这一小步新生成的增量数据
                JsonNode delta = choices.get(0).path("delta");
                return delta.path("content").asText("");
            }
        } catch (Exception e) {
            log.warn("解析流式数据失败, err={}", e.getMessage());
        }
        return null;
    }


}

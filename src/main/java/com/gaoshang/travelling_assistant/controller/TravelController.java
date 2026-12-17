package com.gaoshang.travelling_assistant.controller;

import com.gaoshang.travelling_assistant.annotation.RateLimit;
import com.gaoshang.travelling_assistant.service.ChatHistoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.gaoshang.travelling_assistant.dto.ChatRequestDTO;
import com.gaoshang.travelling_assistant.service.TravelService;
import com.gaoshang.travelling_assistant.vo.TravelRecommendVO;
import org.springframework.web.bind.annotation.*;
import com.gaoshang.travelling_assistant.vo.Result;
import com.gaoshang.travelling_assistant.dto.TravelRequestDTO;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Slf4j
@RestController
@RequestMapping("/api/travel")
@RequiredArgsConstructor
public class TravelController {
    private final TravelService travelService;
    private final ChatHistoryService chatHistoryService;


    @GetMapping("/hello")
    public Result<String> hello () {
        return  Result.ok("hello world");
    }

    @RateLimit(windowSeconds = 60, maxCount = 3)
    @PostMapping("/recommend")
    public Result<TravelRecommendVO> recommend (@Valid @RequestBody TravelRequestDTO travelRequestDTO) {
        log.info("生成旅游推荐, city={}, days={}, budget={}",
                travelRequestDTO.getCity(), travelRequestDTO.getDays(), travelRequestDTO.getBudget());
        TravelRecommendVO travelRecommendVO = travelService.recommend(travelRequestDTO.getCity(), travelRequestDTO.getDays(), travelRequestDTO.getBudget());
        return Result.ok(travelRecommendVO);
    }
    //`produces = "text/event-stream"` 告诉 Spring MVC，这个接口返回的响应数据类型是 SSE（Server-Sent Events）流式文本
    //Spring 收到它后不会马上关闭连接，而是保持一条最长 180 秒（3 分钟）的 HTTP 长连接
    @RateLimit(windowSeconds = 60, maxCount = 3)
    @PostMapping(value ="/chat", produces = "text/event-stream")
    public SseEmitter chat(@Valid @RequestBody ChatRequestDTO chatRequestDTO) {
        //建立长连接 → 子线程调用 LLMutils.chatStream 阻塞读取大模型流 → 大模型每吐出一段字就触发 回调函数
        // → emitter.send 把 StreamChunkVO 实时推给前端 fetch 的 ReadableStream → 全部读完推 StreamDoneVO 并 complete() 关闭连接
        Long userId = chatHistoryService.getCurrentUserId();
        log.info("发起AI流式对话, userId={}, sessionId={}", userId, chatRequestDTO.getSessionId());
        //ThreadLocal不能跨线程，每个线程拿到的是自己线程里独立的副本
        return travelService.chat(userId, chatRequestDTO.getSessionId(),chatRequestDTO.getMessage());
    }
}

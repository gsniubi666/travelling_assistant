package com.gaoshang.travelling_assistant.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import com.gaoshang.travelling_assistant.dto.ChatRequestDTO;
import com.gaoshang.travelling_assistant.service.TravelService;
import com.gaoshang.travelling_assistant.vo.TravelRecommendVO;
import org.springframework.web.bind.annotation.*;
import com.gaoshang.travelling_assistant.vo.Result;
import com.gaoshang.travelling_assistant.dto.TravelRequestDTO;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/travel")
@RequiredArgsConstructor
public class TravelController {
    private final TravelService travelService;

//    public TravelController(TravelService travelService) {
//        this.travelService = travelService;
//    }

    @GetMapping("/hello")
    public Result<String> hello () {
        return  Result.ok("hello world");
    }

    @PostMapping("/recommend")
    public Result<TravelRecommendVO> recommend (@Valid @RequestBody TravelRequestDTO travelRequestDTO) {

        System.out.println(travelRequestDTO.getCity());
        System.out.println(travelRequestDTO.getDays());
        System.out.println(travelRequestDTO.getBudget());
        TravelRecommendVO travelRecommendVO = travelService.recommend(travelRequestDTO.getCity(), travelRequestDTO.getDays(), travelRequestDTO.getBudget());
        return Result.ok(travelRecommendVO);
    }
    //`produces = "text/event-stream"` 告诉 Spring MVC，这个接口返回的响应数据类型是 SSE（Server-Sent Events）流式文本
    @PostMapping(value ="/chat", produces = "text/event-stream")
    public SseEmitter chat(@Valid @RequestBody ChatRequestDTO chatRequestDTO) {
        return travelService.chat(chatRequestDTO.getMessage());
    }
}

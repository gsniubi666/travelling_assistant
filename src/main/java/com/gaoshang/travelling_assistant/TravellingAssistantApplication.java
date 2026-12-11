package com.gaoshang.travelling_assistant;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
@MapperScan("com.gaoshang.travelling_assistant.mapper")
@SpringBootApplication
public class TravellingAssistantApplication {

    public static void main(String[] args) {
        SpringApplication.run(TravellingAssistantApplication.class, args);
    }

}

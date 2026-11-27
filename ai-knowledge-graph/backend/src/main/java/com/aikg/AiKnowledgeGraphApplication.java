package com.aikg;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class AiKnowledgeGraphApplication {

    public static void main(String[] args) {
        SpringApplication.run(AiKnowledgeGraphApplication.class, args);
    }
}

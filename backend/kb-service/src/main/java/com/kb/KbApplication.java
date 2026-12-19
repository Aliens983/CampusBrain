package com.kb;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * 知识库平台 —— 应用启动入口
 *
 * <p>基于 RAG（检索增强生成）的企业级智能问答平台，
 * 支持对私有企业文档进行语义搜索并给出
 * 精准回答.</p>
 * @author forever-king
 */
@SpringBootApplication
@EnableAsync
@EnableFeignClients(basePackages = "com.kb.infrastructure.client")
@ComponentScan(basePackages = {"com.kb", "com.laoliu.auth"})
public class KbApplication {

    public static void main(String[] args) {
        SpringApplication.run(KbApplication.class, args);
    }
}

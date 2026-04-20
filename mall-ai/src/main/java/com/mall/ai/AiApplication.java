package com.mall.ai;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

//springboot程序的启动类
@SpringBootApplication(scanBasePackages = {"com.mall.ai", "com.mall.common"})
@MapperScan("com.mall.common.log")
@EnableFeignClients(basePackages = "com.mall.api.client")
public class AiApplication {
    public static void main(String[] args) {
        SpringApplication.run(AiApplication.class);
    }
}

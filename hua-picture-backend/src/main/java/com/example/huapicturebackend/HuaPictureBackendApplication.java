package com.example.huapicturebackend;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@MapperScan("com.example.huapicturebackend.mapper")
@EnableAspectJAutoProxy(proxyTargetClass = true)
@EnableScheduling
public class HuaPictureBackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(HuaPictureBackendApplication.class, args);
    }

}

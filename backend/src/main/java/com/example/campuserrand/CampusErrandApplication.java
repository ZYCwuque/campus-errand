package com.example.campuserrand;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@MapperScan("com.example.campuserrand.mapper")
@EnableScheduling
/**
 * 校园跑腿系统后端启动入口。
 *
 * 启用 Spring Boot 自动配置，并开启定时任务用于信用分恢复、订单超时扫描等系统级任务。
 */
@SpringBootApplication
public class CampusErrandApplication {
    public static void main(String[] args) {
        SpringApplication.run(CampusErrandApplication.class, args);
    }
}

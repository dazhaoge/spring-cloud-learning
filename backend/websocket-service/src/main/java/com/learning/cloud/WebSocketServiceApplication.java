package com.learning.cloud;

import com.learning.cloud.client.AccountRbacClient;
import com.learning.cloud.web.LearningServiceSecurityConfiguration;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Import;

/** Owns the notification inbox, one-time WebSocket tickets, and live user connections. */
@SpringBootApplication
@EnableRabbit
@EnableFeignClients(basePackageClasses = AccountRbacClient.class)
@MapperScan("com.learning.cloud.mapper")
@Import(LearningServiceSecurityConfiguration.class)
public class WebSocketServiceApplication {
  public static void main(String[] args) {
    SpringApplication.run(WebSocketServiceApplication.class, args);
  }
}

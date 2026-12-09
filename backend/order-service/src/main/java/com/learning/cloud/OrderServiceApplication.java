package com.learning.cloud;

import com.learning.cloud.web.LearningServiceSecurityConfiguration;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.annotation.EnableScheduling;

/** 订单服务编排库存预占、支付期限、确认与取消，不直接改其他服务的表。 */
@SpringBootApplication
@EnableRabbit
@EnableFeignClients
@EnableScheduling
@MapperScan("com.learning.cloud.mapper")
@Import(LearningServiceSecurityConfiguration.class)
public class OrderServiceApplication {
  public static void main(String[] args) { SpringApplication.run(OrderServiceApplication.class, args); }
}

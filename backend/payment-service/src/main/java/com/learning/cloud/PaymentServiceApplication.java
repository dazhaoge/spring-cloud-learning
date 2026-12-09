package com.learning.cloud;

import com.learning.cloud.web.LearningServiceSecurityConfiguration;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.annotation.EnableScheduling;

/** 支付服务拥有演示钱包和复式流水；生产支付通道通过 provider adapter 接入。 */
@SpringBootApplication
@EnableRabbit
@EnableFeignClients
@EnableScheduling
@MapperScan("com.learning.cloud.mapper")
@Import(LearningServiceSecurityConfiguration.class)
public class PaymentServiceApplication {
  public static void main(String[] args) { SpringApplication.run(PaymentServiceApplication.class, args); }
}

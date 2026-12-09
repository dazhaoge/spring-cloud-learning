package com.learning.cloud;

import com.learning.cloud.web.LearningServiceSecurityConfiguration;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.annotation.EnableScheduling;

/** 库存服务单独拥有可售、预占与已售数量，接收订单事件完成库存状态流转。 */
@SpringBootApplication
@EnableFeignClients
@EnableRabbit
@EnableScheduling
@MapperScan("com.learning.cloud.mapper")
@Import(LearningServiceSecurityConfiguration.class)
public class InventoryServiceApplication {
  public static void main(String[] args) { SpringApplication.run(InventoryServiceApplication.class, args); }
}

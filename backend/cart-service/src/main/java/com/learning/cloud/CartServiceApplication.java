package com.learning.cloud;

import com.learning.cloud.web.LearningServiceSecurityConfiguration;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Import;

/** 购物车只保存用户选择，不作为商品价格或库存的权威数据。 */
@SpringBootApplication
@EnableFeignClients
@EnableRabbit
@MapperScan("com.learning.cloud.mapper")
@Import(LearningServiceSecurityConfiguration.class)
public class CartServiceApplication {
  public static void main(String[] args) { SpringApplication.run(CartServiceApplication.class, args); }
}

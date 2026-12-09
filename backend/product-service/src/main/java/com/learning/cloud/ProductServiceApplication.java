package com.learning.cloud;

import com.learning.cloud.web.LearningServiceSecurityConfiguration;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Import;

/** 商品服务拥有商品资料与上下架状态，不持有库存或订单数据。 */
@SpringBootApplication
@EnableFeignClients
@MapperScan("com.learning.cloud.mapper")
@Import(LearningServiceSecurityConfiguration.class)
public class ProductServiceApplication {
  public static void main(String[] args) { SpringApplication.run(ProductServiceApplication.class, args); }
}

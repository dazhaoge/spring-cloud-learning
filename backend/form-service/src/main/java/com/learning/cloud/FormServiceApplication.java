package com.learning.cloud;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/** 表单示例服务：演示独立部署与调用账号服务加载实时 RBAC 权限。 */
@SpringBootApplication
@EnableFeignClients
@EnableScheduling
@MapperScan("com.learning.cloud.mapper")
public class FormServiceApplication {
  public static void main(String[] args) { SpringApplication.run(FormServiceApplication.class, args); }
}

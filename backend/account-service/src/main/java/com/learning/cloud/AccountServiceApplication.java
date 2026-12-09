package com.learning.cloud;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/** 用户、认证和 RBAC 服务：负责身份数据与当前权限。 */
@SpringBootApplication
@MapperScan("com.learning.cloud.mapper")
@EnableScheduling
public class AccountServiceApplication {
  public static void main(String[] args) { SpringApplication.run(AccountServiceApplication.class, args); }
}

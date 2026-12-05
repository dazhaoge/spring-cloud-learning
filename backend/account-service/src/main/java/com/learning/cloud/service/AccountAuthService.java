package com.learning.cloud.service;

/** 账号凭证校验；原始密码只在登录请求中短暂存在，不落库。 */
public interface AccountAuthService {
  boolean authenticate(String username, String rawPassword);
}

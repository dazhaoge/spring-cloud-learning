package com.learning.cloud.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.learning.cloud.entity.DemoUser;
import com.learning.cloud.mapper.DemoUserMapper;
import com.learning.cloud.service.AccountAuthService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/** 登录时从数据库读取 BCrypt 哈希，并使用 PasswordEncoder.matches 校验。 */
@Service
public class AccountAuthServiceImpl implements AccountAuthService {
  private final DemoUserMapper users;
  private final PasswordEncoder passwordEncoder;

  public AccountAuthServiceImpl(DemoUserMapper users, PasswordEncoder passwordEncoder) {
    this.users = users;
    this.passwordEncoder = passwordEncoder;
  }

  @Override
  public boolean authenticate(String username, String rawPassword) {
    DemoUser user = users.selectOne(Wrappers.<DemoUser>lambdaQuery()
        .eq(DemoUser::getUsername, username));
    return user != null && user.getPasswordHash() != null
        && passwordEncoder.matches(rawPassword, user.getPasswordHash());
  }
}

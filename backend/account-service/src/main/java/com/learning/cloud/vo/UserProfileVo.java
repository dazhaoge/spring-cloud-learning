package com.learning.cloud.vo;

import com.learning.cloud.entity.DemoUser;

public record UserProfileVo(Long id, String username, String displayName, String email, String avatar) {
  public static UserProfileVo from(DemoUser user) {
    return new UserProfileVo(user.getId(), user.getUsername(), user.getDisplayName(), user.getEmail(), user.getAvatar());
  }
}

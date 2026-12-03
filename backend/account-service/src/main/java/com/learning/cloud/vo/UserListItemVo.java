package com.learning.cloud.vo;

import com.learning.cloud.entity.DemoUser;

public record UserListItemVo(Long id, String username, String displayName, String email, String avatar) {
  public static UserListItemVo from(DemoUser user) {
    return new UserListItemVo(user.getId(), user.getUsername(), user.getDisplayName(), user.getEmail(), user.getAvatar());
  }
}

package com.learning.cloud.service;

import com.learning.cloud.dto.UpdateUserProfileDto;
import com.learning.cloud.entity.DemoUser;
import com.learning.cloud.vo.UserProfileVo;

public interface UserProfileService {
  UserProfileVo findProfile(long id);
  UserProfileVo updateProfile(long id, UpdateUserProfileDto request);
  void updateAvatar(long id, String avatarUrl);
}

package com.learning.cloud.service;

import com.learning.cloud.dto.UpdateUserProfileDto;
import com.learning.cloud.entity.DemoUser;
import com.learning.cloud.api.PageResult;
import com.learning.cloud.api.PageQuery;
import com.learning.cloud.vo.UserListItemVo;
import com.learning.cloud.vo.UserProfileVo;

public interface UserProfileService {
  PageResult<UserListItemVo> pageUsers(PageQuery page);
  UserProfileVo findProfile(long id);
  UserProfileVo updateProfile(long id, UpdateUserProfileDto request);
  void updateAvatar(long id, String avatarUrl);
}

package com.learning.cloud.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.learning.cloud.dto.UpdateUserProfileDto;
import com.learning.cloud.entity.DemoUser;
import com.learning.cloud.vo.PageVo;
import com.learning.cloud.vo.UserListItemVo;
import com.learning.cloud.vo.UserProfileVo;

public interface UserProfileService extends IService<DemoUser> {
  PageVo<UserListItemVo> pageUsers(int page, int size);
  UserProfileVo findProfile(long id);
  UserProfileVo updateProfile(long id, UpdateUserProfileDto request);
  void updateAvatar(long id, String avatarUrl);
}

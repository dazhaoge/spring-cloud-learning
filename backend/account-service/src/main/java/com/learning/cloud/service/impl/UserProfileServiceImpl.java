package com.learning.cloud.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.learning.cloud.dto.UpdateUserProfileDto;
import com.learning.cloud.entity.DemoUser;
import com.learning.cloud.mapper.DemoUserMapper;
import com.learning.cloud.service.UserProfileService;
import com.learning.cloud.vo.PageVo;
import com.learning.cloud.vo.UserListItemVo;
import com.learning.cloud.vo.UserProfileVo;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UserProfileServiceImpl implements UserProfileService {
  private final DemoUserMapper mapper;
  public UserProfileServiceImpl(DemoUserMapper mapper) { this.mapper = mapper; }
  @Override
  public PageVo<UserListItemVo> pageUsers(int page, int size) {
    int pageNumber = Math.max(1, page);
    int pageSize = Math.min(100, Math.max(1, size));
    Page<DemoUser> result = mapper.selectPage(new Page<>(pageNumber, pageSize),
        Wrappers.<DemoUser>lambdaQuery().orderByAsc(DemoUser::getId));
    List<UserListItemVo> users = result.getRecords().stream().map(UserListItemVo::from).toList();
    return new PageVo<>(users, result.getTotal(), pageNumber, pageSize);
  }

  @Override
  public UserProfileVo findProfile(long id) { return UserProfileVo.from(requireById(id)); }

  @Override
  @Transactional
  public UserProfileVo updateProfile(long id, UpdateUserProfileDto request) {
    DemoUser user = requireById(id);
    user.setDisplayName(request.displayName().trim());
    user.setEmail(request.email() == null ? "" : request.email().trim());
    mapper.updateById(user);
    return UserProfileVo.from(user);
  }

  @Override
  @Transactional
  public void updateAvatar(long id, String avatarUrl) {
    DemoUser user = requireById(id);
    user.setAvatar(avatarUrl);
    mapper.updateById(user);
  }

  private DemoUser requireById(long id) {
    DemoUser user = mapper.selectById(id);
    if (user == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "用户不存在");
    return user;
  }
}

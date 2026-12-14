package com.learning.cloud.service.impl;

import com.learning.cloud.dto.UpdateUserProfileDto;
import com.learning.cloud.entity.DemoUser;
import com.learning.cloud.mapper.DemoUserMapper;
import com.learning.cloud.mapper.SysDepartmentMapper;
import com.learning.cloud.mapper.SysOrganizationMapper;
import com.learning.cloud.entity.SysDepartment;
import com.learning.cloud.entity.SysOrganization;
import com.learning.cloud.service.UserProfileService;
import com.learning.cloud.vo.UserProfileVo;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UserProfileServiceImpl implements UserProfileService {
  private final DemoUserMapper mapper;
  private final SysOrganizationMapper organizations;
  private final SysDepartmentMapper departments;
  public UserProfileServiceImpl(DemoUserMapper mapper, SysOrganizationMapper organizations, SysDepartmentMapper departments) {
    this.mapper = mapper;
    this.organizations = organizations;
    this.departments = departments;
  }
  @Override
  public UserProfileVo findProfile(long id) { return toProfile(requireById(id)); }

  @Override
  @Transactional
  public UserProfileVo updateProfile(long id, UpdateUserProfileDto request) {
    DemoUser user = requireById(id);
    user.setDisplayName(request.displayName().trim());
    user.setEmail(request.email() == null ? "" : request.email().trim());
    mapper.updateById(user);
    return toProfile(user);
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

  private UserProfileVo toProfile(DemoUser user) {
    SysOrganization organization = user.getOrganizationId() == null ? null : organizations.selectById(user.getOrganizationId());
    SysDepartment department = user.getDepartmentId() == null ? null : departments.selectById(user.getDepartmentId());
    return UserProfileVo.from(user, organization == null ? null : organization.getName(),
        department == null ? null : department.getName());
  }
}

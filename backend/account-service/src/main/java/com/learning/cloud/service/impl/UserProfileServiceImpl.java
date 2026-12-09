package com.learning.cloud.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.learning.cloud.api.PageResult;
import com.learning.cloud.api.PageQuery;
import com.learning.cloud.dto.UpdateUserProfileDto;
import com.learning.cloud.entity.DemoUser;
import com.learning.cloud.mapper.DemoUserMapper;
import com.learning.cloud.mapper.SysDepartmentMapper;
import com.learning.cloud.mapper.SysOrganizationMapper;
import com.learning.cloud.mybatis.MybatisPageHelper;
import com.learning.cloud.entity.SysDepartment;
import com.learning.cloud.entity.SysOrganization;
import com.learning.cloud.service.UserProfileService;
import com.learning.cloud.vo.UserListItemVo;
import com.learning.cloud.vo.UserProfileVo;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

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
  public PageResult<UserListItemVo> pageUsers(PageQuery page) {
    PageResult<DemoUser> userPage = MybatisPageHelper.<DemoUser>select(page,
        current -> mapper.selectPage(current, Wrappers.<DemoUser>lambdaQuery().orderByAsc(DemoUser::getId)));
    Set<Long> organizationIds = userPage.items().stream().map(DemoUser::getOrganizationId)
        .filter(id -> id != null).collect(Collectors.toSet());
    Set<Long> departmentIds = userPage.items().stream().map(DemoUser::getDepartmentId)
        .filter(id -> id != null).collect(Collectors.toSet());
    Map<Long, String> organizationNames = (organizationIds.isEmpty() ? java.util.List.<SysOrganization>of()
        : organizations.selectBatchIds(organizationIds)).stream()
        .collect(Collectors.toMap(SysOrganization::getId, SysOrganization::getName));
    Map<Long, String> departmentNames = (departmentIds.isEmpty() ? java.util.List.<SysDepartment>of()
        : departments.selectBatchIds(departmentIds)).stream()
        .collect(Collectors.toMap(SysDepartment::getId, SysDepartment::getName));
    return userPage.map(user -> UserListItemVo.from(user, organizationNames.get(user.getOrganizationId()),
        departmentNames.get(user.getDepartmentId())));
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

package com.learning.cloud.service;

import com.learning.cloud.entity.DemoUser;
import java.util.List;
import java.util.Map;

public interface RbacService {
  boolean userExists(String username);
  List<String> roles(String username);
  List<String> permissions(String username);
  List<String> authorities(String username);
  long userId(String username);
  DemoUser userByUsername(String username);
  Map<String, Object> userInfo(String username);
}

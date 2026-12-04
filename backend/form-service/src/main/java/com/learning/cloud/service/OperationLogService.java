package com.learning.cloud.service;

import com.learning.cloud.vo.OperationLogVo;
import com.learning.cloud.vo.PageVo;

public interface OperationLogService {
  PageVo<OperationLogVo> page(int page, int size, String keyword);
  void record(String username, String action, String detail, String result);
}

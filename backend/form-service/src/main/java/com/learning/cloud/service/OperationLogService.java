package com.learning.cloud.service;

import com.learning.cloud.vo.OperationLogVo;
import com.learning.cloud.api.PageResult;
import com.learning.cloud.api.PageQuery;

public interface OperationLogService {
  PageResult<OperationLogVo> page(PageQuery page, String keyword);
  void record(String username, String action, String detail, String result);
}

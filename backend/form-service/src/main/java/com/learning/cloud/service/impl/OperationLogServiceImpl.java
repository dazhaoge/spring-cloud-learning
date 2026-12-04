package com.learning.cloud.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.learning.cloud.entity.OperationLog;
import com.learning.cloud.mapper.OperationLogMapper;
import com.learning.cloud.service.OperationLogService;
import com.learning.cloud.vo.OperationLogVo;
import com.learning.cloud.vo.PageVo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class OperationLogServiceImpl implements OperationLogService {
  private static final Logger log = LoggerFactory.getLogger(OperationLogServiceImpl.class);
  private final OperationLogMapper mapper;
  public OperationLogServiceImpl(OperationLogMapper mapper) { this.mapper = mapper; }

  @Override public PageVo<OperationLogVo> page(int page, int size, String keyword) {
    LambdaQueryWrapper<OperationLog> query = new LambdaQueryWrapper<OperationLog>().orderByDesc(OperationLog::getCreatedAt);
    if (keyword != null && !keyword.isBlank()) {
      query.and(q -> q.like(OperationLog::getUsername, keyword).or().like(OperationLog::getAction, keyword)
          .or().like(OperationLog::getDetail, keyword).or().like(OperationLog::getResult, keyword));
    }
    Page<OperationLog> result = mapper.selectPage(new Page<>(page, size), query);
    return new PageVo<>(result.getRecords().stream().map(row -> new OperationLogVo(row.getId(), row.getUsername(),
        row.getAction(), row.getDetail(), row.getResult(), row.getCreatedAt())).toList(),
        result.getTotal(), (int) result.getCurrent(), (int) result.getSize());
  }

  /** 审计写入失败写入服务日志，不改变秒杀主流程结果。 */
  @Override public void record(String username, String action, String detail, String result) {
    try {
      OperationLog row = new OperationLog();
      row.setUsername(username); row.setAction(action); row.setDetail(detail); row.setResult(result);
      mapper.insert(row);
    } catch (RuntimeException ex) {
      log.warn("Could not persist operation audit log: action={}, user={}", action, username, ex);
    }
  }
}

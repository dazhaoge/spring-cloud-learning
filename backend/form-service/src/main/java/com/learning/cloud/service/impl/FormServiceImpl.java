package com.learning.cloud.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.learning.cloud.api.PageResult;
import com.learning.cloud.api.PageQuery;
import com.learning.cloud.dto.FormPageQueryDto;
import com.learning.cloud.dto.FormSaveDto;
import com.learning.cloud.entity.DemoForm;
import com.learning.cloud.mapper.DemoFormMapper;
import com.learning.cloud.mybatis.MybatisPageHelper;
import com.learning.cloud.service.FormService;
import com.learning.cloud.vo.FormItemVo;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** 表单业务层：用 MyBatis-Plus Wrapper 和分页插件完成常用 CRUD。 */
@Service
public class FormServiceImpl implements FormService {
  private final DemoFormMapper mapper;
  public FormServiceImpl(DemoFormMapper mapper) { this.mapper = mapper; }
  @Override
  public PageResult<FormItemVo> pageForms(FormPageQueryDto query) {
    PageQuery page = PageQuery.of(query.getPage(), query.getSize());
    String keyword = query.getKeyword() == null ? "" : query.getKeyword().trim();
    LocalDate startDate = query.getStartDate();
    LocalDate endDate = query.getEndDate();
    if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "开始日期不能晚于结束日期");
    }
    LocalDateTime startInclusive = startDate == null ? null : startDate.atStartOfDay();
    LocalDateTime endExclusive = endDate == null ? null : endDate.plusDays(1).atStartOfDay();
    var conditions = Wrappers.<DemoForm>lambdaQuery()
        .like(!keyword.isBlank(), DemoForm::getName, keyword)
        .ge(startInclusive != null, DemoForm::getCreatedAt, startInclusive)
        .lt(endExclusive != null, DemoForm::getCreatedAt, endExclusive)
        .orderByDesc(DemoForm::getCreatedAt)
        .orderByDesc(DemoForm::getId);
    return MybatisPageHelper.<DemoForm>select(page, current -> mapper.selectPage(current, conditions))
        .map(FormItemVo::from);
  }

  @Override
  @Transactional
  public long createForm(FormSaveDto request) {
    DemoForm form = new DemoForm();
    form.setName(request.name().trim());
    form.setDescription(request.description() == null ? "" : request.description());
    mapper.insert(form);
    return form.getId();
  }

  @Override
  @Transactional
  public boolean updateForm(long id, FormSaveDto request) {
    DemoForm form = new DemoForm();
    form.setId(id);
    form.setName(request.name().trim());
    form.setDescription(request.description() == null ? "" : request.description());
    return mapper.updateById(form) > 0;
  }

  @Override
  @Transactional
  public boolean deleteForm(long id) { return mapper.deleteById(id) > 0; }
}

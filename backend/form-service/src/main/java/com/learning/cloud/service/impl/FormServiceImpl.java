package com.learning.cloud.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.learning.cloud.dto.FormPageQueryDto;
import com.learning.cloud.dto.FormSaveDto;
import com.learning.cloud.entity.DemoForm;
import com.learning.cloud.mapper.DemoFormMapper;
import com.learning.cloud.service.FormService;
import com.learning.cloud.vo.FormItemVo;
import com.learning.cloud.vo.PageVo;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 表单业务层：用 MyBatis-Plus Wrapper 和分页插件完成常用 CRUD。 */
@Service
public class FormServiceImpl implements FormService {
  private final DemoFormMapper mapper;
  public FormServiceImpl(DemoFormMapper mapper) { this.mapper = mapper; }
  @Override
  public PageVo<FormItemVo> pageForms(FormPageQueryDto query) {
    int pageNumber = Math.max(1, query.getPage());
    int pageSize = Math.min(100, Math.max(1, query.getSize()));
    String keyword = query.getKeyword() == null ? "" : query.getKeyword().trim();
    Page<DemoForm> result = mapper.selectPage(new Page<>(pageNumber, pageSize),
        Wrappers.<DemoForm>lambdaQuery()
            .like(!keyword.isBlank(), DemoForm::getName, keyword)
            .orderByDesc(DemoForm::getId));
    List<FormItemVo> items = result.getRecords().stream().map(FormItemVo::from).toList();
    return new PageVo<>(items, result.getTotal(), pageNumber, pageSize);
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

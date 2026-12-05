package com.learning.cloud.service;

import com.learning.cloud.dto.FormPageQueryDto;
import com.learning.cloud.dto.FormSaveDto;
import com.learning.cloud.entity.DemoForm;
import com.learning.cloud.api.PageResult;
import com.learning.cloud.vo.FormItemVo;

public interface FormService {
  PageResult<FormItemVo> pageForms(FormPageQueryDto query);
  long createForm(FormSaveDto request);
  boolean updateForm(long id, FormSaveDto request);
  boolean deleteForm(long id);
}

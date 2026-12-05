package com.learning.cloud.controller;

import com.learning.cloud.dto.FormPageQueryDto;
import com.learning.cloud.dto.FormSaveDto;
import com.learning.cloud.api.PageResult;
import com.learning.cloud.service.FormService;
import com.learning.cloud.vo.FormItemVo;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** API 层只处理 HTTP 权限和 DTO/VO 转换；业务与持久化位于 Service/Mapper。 */
@RestController
@RequestMapping("/api/forms")
public class FormController {
  private final FormService forms;

  public FormController(FormService forms) { this.forms = forms; }

  @GetMapping
  @PreAuthorize("hasAuthority('form:read')")
  public PageResult<FormItemVo> page(@ModelAttribute FormPageQueryDto query) {
    return forms.pageForms(query);
  }

  @PostMapping
  @PreAuthorize("hasAuthority('form:create')")
  public Map<String, Object> create(@Valid @RequestBody FormSaveDto request) {
    return Map.of("ok", forms.createForm(request) > 0);
  }

  @PutMapping("/{id}")
  @PreAuthorize("hasAuthority('form:update')")
  public Map<String, Object> update(@PathVariable long id, @Valid @RequestBody FormSaveDto request) {
    return Map.of("updated", forms.updateForm(id, request));
  }

  @DeleteMapping("/{id}")
  @PreAuthorize("hasAuthority('form:delete')")
  public Map<String, Object> delete(@PathVariable long id) {
    return Map.of("deleted", forms.deleteForm(id));
  }
}

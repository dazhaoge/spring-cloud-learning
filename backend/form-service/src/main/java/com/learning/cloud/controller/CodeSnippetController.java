package com.learning.cloud.controller;

import com.learning.cloud.api.PageResult;
import com.learning.cloud.dto.CodeSnippetPageQueryDto;
import com.learning.cloud.dto.CodeSnippetSaveDto;
import com.learning.cloud.service.CodeSnippetService;
import com.learning.cloud.vo.CodeSnippetVo;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** HTTP 边界：身份从已经验证的 JWT 主体读取，禁止客户端指定记录归属人。 */
@RestController
@RequestMapping("/api/code-snippets")
@PreAuthorize("hasAuthority('code:snippet')")
public class CodeSnippetController {
  private final CodeSnippetService snippets;

  public CodeSnippetController(CodeSnippetService snippets) {
    this.snippets = snippets;
  }

  @GetMapping
  public PageResult<CodeSnippetVo> page(@AuthenticationPrincipal String username,
      @ModelAttribute CodeSnippetPageQueryDto query) {
    return snippets.page(username, query);
  }

  @GetMapping("/{id}")
  public CodeSnippetVo get(@AuthenticationPrincipal String username, @PathVariable long id) {
    return snippets.get(username, id);
  }

  @PostMapping
  public CodeSnippetVo create(@AuthenticationPrincipal String username,
      @Valid @RequestBody CodeSnippetSaveDto request) {
    return snippets.create(username, request);
  }

  @PutMapping("/{id}")
  public CodeSnippetVo update(@AuthenticationPrincipal String username, @PathVariable long id,
      @Valid @RequestBody CodeSnippetSaveDto request) {
    return snippets.update(username, id, request);
  }

  @DeleteMapping("/{id}")
  public boolean delete(@AuthenticationPrincipal String username, @PathVariable long id) {
    return snippets.delete(username, id);
  }
}

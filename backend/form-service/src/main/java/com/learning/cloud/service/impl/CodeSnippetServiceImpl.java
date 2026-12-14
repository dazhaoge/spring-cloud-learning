package com.learning.cloud.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.learning.cloud.api.PageQuery;
import com.learning.cloud.api.PageResult;
import com.learning.cloud.dto.CodeSnippetPageQueryDto;
import com.learning.cloud.dto.CodeSnippetSaveDto;
import com.learning.cloud.entity.CodeSnippet;
import com.learning.cloud.mapper.CodeSnippetMapper;
import com.learning.cloud.mybatis.MybatisPageHelper;
import com.learning.cloud.service.CodeSnippetService;
import com.learning.cloud.vo.CodeSnippetVo;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** 负责个人代码记录的分页、归属校验、保存和逻辑删除。 */
@Service
public class CodeSnippetServiceImpl implements CodeSnippetService {
  private final CodeSnippetMapper mapper;

  public CodeSnippetServiceImpl(CodeSnippetMapper mapper) {
    this.mapper = mapper;
  }

  @Override
  public PageResult<CodeSnippetVo> page(String ownerUsername, CodeSnippetPageQueryDto request) {
    PageQuery page = PageQuery.of(request.page() == null ? PageQuery.DEFAULT_PAGE : request.page(),
        request.size() == null ? 20 : request.size());
    String keyword = request.keyword() == null ? "" : request.keyword().trim();
    String language = request.language() == null ? "" : request.language().trim();
    var conditions = Wrappers.<CodeSnippet>lambdaQuery()
        .eq(CodeSnippet::getOwnerUsername, ownerUsername)
        .and(!keyword.isBlank(), group -> group.like(CodeSnippet::getTitle, keyword)
            .or().like(CodeSnippet::getDescription, keyword))
        .eq(!language.isBlank(), CodeSnippet::getLanguage, language)
        .orderByDesc(CodeSnippet::getUpdatedAt)
        .orderByDesc(CodeSnippet::getId);

    return MybatisPageHelper.<CodeSnippet>select(page, current -> mapper.selectPage(current, conditions))
        .map(CodeSnippetVo::from);
  }

  @Override
  public CodeSnippetVo get(String ownerUsername, long id) {
    return CodeSnippetVo.from(requireOwned(ownerUsername, id));
  }

  @Override
  @Transactional
  public CodeSnippetVo create(String ownerUsername, CodeSnippetSaveDto request) {
    CodeSnippet snippet = new CodeSnippet();
    snippet.setOwnerUsername(ownerUsername);
    apply(snippet, request);
    mapper.insert(snippet);
    return CodeSnippetVo.from(snippet);
  }

  @Override
  @Transactional
  public CodeSnippetVo update(String ownerUsername, long id, CodeSnippetSaveDto request) {
    CodeSnippet snippet = requireOwned(ownerUsername, id);
    apply(snippet, request);
    mapper.updateById(snippet);
    return CodeSnippetVo.from(requireOwned(ownerUsername, id));
  }

  @Override
  @Transactional
  public boolean delete(String ownerUsername, long id) {
    return mapper.delete(Wrappers.<CodeSnippet>lambdaQuery()
        .eq(CodeSnippet::getId, id)
        .eq(CodeSnippet::getOwnerUsername, ownerUsername)) > 0;
  }

  private CodeSnippet requireOwned(String ownerUsername, long id) {
    CodeSnippet snippet = mapper.selectOne(Wrappers.<CodeSnippet>lambdaQuery()
        .eq(CodeSnippet::getId, id)
        .eq(CodeSnippet::getOwnerUsername, ownerUsername));
    if (snippet == null) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "代码记录不存在");
    }
    return snippet;
  }

  private void apply(CodeSnippet snippet, CodeSnippetSaveDto request) {
    snippet.setTitle(request.title().trim());
    snippet.setDescription(request.description() == null ? "" : request.description().trim());
    snippet.setLanguage(request.language());
    snippet.setSourceCode(request.sourceCode());
  }
}

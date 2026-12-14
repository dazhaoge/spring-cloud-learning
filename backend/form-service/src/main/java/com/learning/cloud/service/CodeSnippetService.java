package com.learning.cloud.service;

import com.learning.cloud.api.PageResult;
import com.learning.cloud.dto.CodeSnippetPageQueryDto;
import com.learning.cloud.dto.CodeSnippetSaveDto;
import com.learning.cloud.vo.CodeSnippetVo;

public interface CodeSnippetService {
  PageResult<CodeSnippetVo> page(String ownerUsername, CodeSnippetPageQueryDto query);
  CodeSnippetVo get(String ownerUsername, long id);
  CodeSnippetVo create(String ownerUsername, CodeSnippetSaveDto request);
  CodeSnippetVo update(String ownerUsername, long id, CodeSnippetSaveDto request);
  boolean delete(String ownerUsername, long id);
}

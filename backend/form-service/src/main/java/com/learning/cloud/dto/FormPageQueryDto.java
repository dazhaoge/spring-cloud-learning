package com.learning.cloud.dto;

/** GET /api/forms 的查询条件；页码边界由 Service 统一限制。 */
public class FormPageQueryDto {
  private int page = 1;
  private int size = 10;
  private String keyword;

  public int getPage() { return page; }
  public void setPage(int page) { this.page = page; }
  public int getSize() { return size; }
  public void setSize(int size) { this.size = size; }
  public String getKeyword() { return keyword; }
  public void setKeyword(String keyword) { this.keyword = keyword; }
}

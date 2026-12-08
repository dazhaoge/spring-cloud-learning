package com.learning.cloud.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.learning.cloud.entity.KnowledgeSource;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;

public interface KnowledgeSourceMapper extends BaseMapper<KnowledgeSource> {
  /** Let MySQL's unique indexes arbitrate concurrent duplicate submissions without returning HTTP 500. */
  @Insert("""
      INSERT IGNORE INTO knowledge_source (
        id, dataset_id, source_type, external_id, title, canonical_url, content_hash,
        dify_document_id, published_at, imported_at, expires_at, status
      ) VALUES (
        #{source.id}, #{source.datasetId}, #{source.sourceType}, #{source.externalId}, #{source.title},
        #{source.canonicalUrl}, #{source.contentHash}, #{source.difyDocumentId}, #{source.publishedAt},
        #{source.importedAt}, #{source.expiresAt}, #{source.status}
      )
      """)
  int insertIgnore(@Param("source") KnowledgeSource source);
}

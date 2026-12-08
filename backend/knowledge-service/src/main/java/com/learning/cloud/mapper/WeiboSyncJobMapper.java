package com.learning.cloud.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.learning.cloud.entity.WeiboSyncJob;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;

public interface WeiboSyncJobMapper extends BaseMapper<WeiboSyncJob> {
  /** The unique sync_key coalesces duplicate manual clicks and concurrent scheduler replicas. */
  @Insert("""
      INSERT IGNORE INTO knowledge_weibo_sync_job (
        id, owner_username, dataset_id, sync_key, since_at, until_at, current_page, current_cursor,
        accepted_count, duplicate_count, status, error_message, created_at, updated_at
      ) VALUES (
        #{job.id}, #{job.ownerUsername}, #{job.datasetId}, #{job.syncKey}, #{job.sinceAt}, #{job.untilAt},
        #{job.currentPage}, #{job.currentCursor}, #{job.acceptedCount}, #{job.duplicateCount},
        #{job.status}, #{job.errorMessage},
        #{job.createdAt}, #{job.updatedAt}
      )
      """)
  int insertIgnore(@Param("job") WeiboSyncJob job);
}

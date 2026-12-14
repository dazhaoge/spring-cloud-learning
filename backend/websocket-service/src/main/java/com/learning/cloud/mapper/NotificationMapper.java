package com.learning.cloud.mapper;

import com.learning.cloud.vo.NotificationVo;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface NotificationMapper {
  @Insert("INSERT IGNORE INTO notification_inbox(event_id,username,title,message,link) "
      + "VALUES(#{eventId},#{username},#{title},#{message},#{link})")
  int insertIfAbsent(@Param("eventId") String eventId, @Param("username") String username,
      @Param("title") String title, @Param("message") String message, @Param("link") String link);

  @Select("SELECT id,event_id AS eventId,title,message,link,is_read AS isRead,created_at AS createdAt "
      + "FROM notification_inbox WHERE event_id=#{eventId} AND username=#{username}")
  NotificationVo findByEventId(@Param("eventId") String eventId, @Param("username") String username);

  @Select("SELECT id,event_id AS eventId,title,message,link,is_read AS isRead,created_at AS createdAt "
      + "FROM notification_inbox WHERE username=#{username} ORDER BY created_at DESC,id DESC LIMIT #{limit} OFFSET #{offset}")
  List<NotificationVo> findPage(@Param("username") String username, @Param("limit") int limit,
      @Param("offset") long offset);

  @Select("SELECT COUNT(*) FROM notification_inbox WHERE username=#{username}")
  long countByUser(@Param("username") String username);

  @Update("UPDATE notification_inbox SET is_read=TRUE,read_at=CURRENT_TIMESTAMP "
      + "WHERE username=#{username} AND id=#{id} AND is_read=FALSE")
  int markRead(@Param("username") String username, @Param("id") long id);

  @Update("UPDATE notification_inbox SET is_read=TRUE,read_at=CURRENT_TIMESTAMP "
      + "WHERE username=#{username} AND is_read=FALSE")
  int markAllRead(@Param("username") String username);

  @Delete("DELETE FROM notification_inbox WHERE username=#{username} AND id=#{id}")
  int deleteByUser(@Param("username") String username, @Param("id") long id);

  @Delete("DELETE FROM notification_inbox WHERE username=#{username}")
  int deleteAllByUser(@Param("username") String username);
}

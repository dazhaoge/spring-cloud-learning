package com.learning.cloud.mapper;

import java.sql.Timestamp;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** Account database token revocation lookup. The raw bearer token is never persisted. */
@Mapper
public interface RevokedTokenMapper {
  @Select("SELECT COUNT(*) FROM jwt_revoked_token WHERE token_hash=#{tokenHash} AND expires_at>CURRENT_TIMESTAMP")
  int countActive(@Param("tokenHash") String tokenHash);

  @Insert("INSERT INTO jwt_revoked_token(token_hash,expires_at) VALUES(#{tokenHash},#{expiresAt}) "
      + "ON DUPLICATE KEY UPDATE expires_at=GREATEST(expires_at,VALUES(expires_at))")
  int revoke(@Param("tokenHash") String tokenHash, @Param("expiresAt") Timestamp expiresAt);

  @Delete("DELETE FROM jwt_revoked_token WHERE expires_at<=CURRENT_TIMESTAMP")
  int deleteExpired();
}

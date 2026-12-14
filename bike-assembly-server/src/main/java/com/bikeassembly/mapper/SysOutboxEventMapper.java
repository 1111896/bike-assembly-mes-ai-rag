package com.bikeassembly.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bikeassembly.entity.SysOutboxEvent;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Mapper
public interface SysOutboxEventMapper extends BaseMapper<SysOutboxEvent> {
    @Select("SELECT * FROM sys_outbox_event WHERE status IN ('PENDING','RETRY') "
            + "AND next_retry_at <= #{now} ORDER BY create_time LIMIT #{limit}")
    List<SysOutboxEvent> selectDue(@Param("now") LocalDateTime now, @Param("limit") int limit);

    @Update("UPDATE sys_outbox_event SET status='PUBLISHING', attempts=attempts+1 "
            + "WHERE event_id=#{eventId} AND status IN ('PENDING','RETRY')")
    int claim(@Param("eventId") String eventId);

    @Update("UPDATE sys_outbox_event SET status='PUBLISHED', published_at=#{now}, last_error=NULL "
            + "WHERE event_id=#{eventId} AND status='PUBLISHING'")
    int markPublished(@Param("eventId") String eventId, @Param("now") LocalDateTime now);

    @Update("UPDATE sys_outbox_event SET status=#{status}, next_retry_at=#{nextRetry}, last_error=#{error} "
            + "WHERE event_id=#{eventId} AND status='PUBLISHING'")
    int markFailed(@Param("eventId") String eventId, @Param("status") String status,
                   @Param("nextRetry") LocalDateTime nextRetry, @Param("error") String error);

    @Update("UPDATE sys_outbox_event SET status='RETRY', next_retry_at=#{now} "
            + "WHERE status='PUBLISHING' AND create_time < #{staleBefore}")
    int recoverStale(@Param("now") LocalDateTime now, @Param("staleBefore") LocalDateTime staleBefore);

    @Select("SELECT status, COUNT(*) AS total FROM sys_outbox_event GROUP BY status")
    List<Map<String, Object>> selectStatusCounts();
}

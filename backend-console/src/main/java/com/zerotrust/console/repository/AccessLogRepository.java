package com.zerotrust.console.repository;

import com.zerotrust.console.entity.AccessLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface AccessLogRepository extends JpaRepository<AccessLog, Long> {

    @Query("SELECT a FROM AccessLog a WHERE " +
           "(:username IS NULL OR a.username = :username) AND " +
           "(:appName IS NULL OR a.appName = :appName) AND " +
           "(:startTime IS NULL OR a.timestamp >= :startTime) AND " +
           "(:endTime IS NULL OR a.timestamp <= :endTime) AND " +
           "(:allowed IS NULL OR a.allowed = :allowed)")
    Page<AccessLog> findByFilters(
            @Param("username") String username,
            @Param("appName") String appName,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime,
            @Param("allowed") Boolean allowed,
            Pageable pageable);

    @Query("SELECT a FROM AccessLog a WHERE " +
           "(:username IS NULL OR a.username = :username) AND " +
           "(:appName IS NULL OR a.appName = :appName) AND " +
           "(:startTime IS NULL OR a.timestamp >= :startTime) AND " +
           "(:endTime IS NULL OR a.timestamp <= :endTime) AND " +
           "(:allowed IS NULL OR a.allowed = :allowed)")
    List<AccessLog> findAllByFilters(
            @Param("username") String username,
            @Param("appName") String appName,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime,
            @Param("allowed") Boolean allowed,
            Sort sort);

    long countByTimestampAfter(LocalDateTime since);
    long countByAllowedFalseAndTimestampAfter(LocalDateTime since);
    long countByTimestampBetween(LocalDateTime start, LocalDateTime end);
    long countByAllowedFalseAndTimestampBetween(LocalDateTime start, LocalDateTime end);
    List<AccessLog> findByAllowedFalseOrderByTimestampDesc(Pageable pageable);
}

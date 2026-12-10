package com.gachi.content.repository;

import com.gachi.content.entity.Content;
import com.gachi.content.repository.qdsl.ContentQDSLRepository;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ContentRepository extends JpaRepository<Content, UUID>, ContentQDSLRepository {

  List<Content> findAllByExternalApiIdIn(Collection<String> externalApiIds);

  List<Content> findAllByIdIn(Collection<UUID> ids);

  @EntityGraph(attributePaths = "contentImg")
  @Query("select c from Content c where c.id = :id")
  Optional<Content> findByIdWithContentImg(@Param("id") UUID id);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @EntityGraph(attributePaths = "contentImg")
  @Query("select c from Content c where c.id = :id")
  Optional<Content> findByIdWithContentImgForUpdate(@Param("id") UUID id);

  //주기적 시청자수 반영. 바뀐 행수 반환(업데이트시간 변경  x)
  @Modifying
  @Query("update Content c set c.watcherCount = :count where c.id = :id "
      + "and c.watcherCount <> :count")
  int updateWatcherCount(@Param("id") UUID id, @Param("count") long count);

}

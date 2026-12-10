package com.gachi.watching.scheduler;

import com.gachi.content.repository.ContentRepository;
import com.gachi.watching.repository.WatchingSessionRepository;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class WatcherCountSyncScheduler {

  private final WatchingSessionRepository watchingSessionRepository;
  private final ContentRepository contentRepository;

  @Scheduled(fixedDelay = 30_000)
  @Transactional
  public void sync(){
    Set<UUID> changed = watchingSessionRepository.popChangedContentIds();
    if (changed.isEmpty()) {
      return;
    }
    Map<UUID, Long> counts = watchingSessionRepository.countByContentIds(changed);
    int updated = 0;
    for(UUID contentId : changed) {
      updated += contentRepository.updateWatcherCount(contentId, counts.getOrDefault(contentId,0L));
    }
    log.info("[시청자 수 동기화] 변경 콘텐츠 {}개 중 {}개 갱신", changed.size(), updated);
  }
}

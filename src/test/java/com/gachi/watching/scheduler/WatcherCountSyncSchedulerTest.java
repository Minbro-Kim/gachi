package com.gachi.watching.scheduler;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.gachi.content.repository.ContentRepository;
import com.gachi.watching.repository.WatchingSessionRepository;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class WatcherCountSyncSchedulerTest {

  @Mock
  private WatchingSessionRepository watchingSessionRepository;

  @Mock
  private ContentRepository contentRepository;

  @InjectMocks
  private WatcherCountSyncScheduler watcherCountSyncScheduler;

  @Test
  @DisplayName("변경된 콘텐츠가 없으면 시청자 수를 업데이트하지 않는다.")
  void does_not_update_watcher_count_when_no_content_changed() {
    given(watchingSessionRepository.popChangedContentIds()).willReturn(Set.of());

    watcherCountSyncScheduler.sync();

    verifyNoInteractions(contentRepository);
  }

  @Test
  @DisplayName("Redis에 콘텐츠가 없어 시청자가 0명이면 0으로 업데이트한다.")
  void updates_watcher_count_to_zero_when_content_is_absent_from_redis() {
    UUID contentId = UUID.randomUUID();
    given(watchingSessionRepository.popChangedContentIds()).willReturn(Set.of(contentId));
    given(watchingSessionRepository.countByContentIds(Set.of(contentId)))
        .willReturn(Map.of());

    watcherCountSyncScheduler.sync();

    verify(contentRepository).updateWatcherCount(contentId, 0L);
  }

  @Test
  @DisplayName("조회된 시청자 수와 Redis에서 누락된 콘텐츠의 0명을 각각 업데이트한다.")
  void updates_counts_for_present_and_missing_contents() {
    UUID contentA = UUID.randomUUID();
    UUID contentB = UUID.randomUUID();
    Set<UUID> changedContentIds = Set.of(contentA, contentB);
    given(watchingSessionRepository.popChangedContentIds()).willReturn(changedContentIds);
    given(watchingSessionRepository.countByContentIds(changedContentIds))
        .willReturn(Map.of(contentA, 5L));

    watcherCountSyncScheduler.sync();

    verify(contentRepository).updateWatcherCount(contentA, 5L);
    verify(contentRepository).updateWatcherCount(contentB, 0L);
  }
}

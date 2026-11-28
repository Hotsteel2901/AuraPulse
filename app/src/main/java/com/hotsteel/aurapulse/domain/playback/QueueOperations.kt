package com.hotsteel.aurapulse.domain.playback

import androidx.media3.common.Player

/**
 * Pure queue helper functions shared by PlaybackController and unit tests.
 */
object QueueOperations {
  /**
   * Resolves which index to resume after missing tracks have been filtered out
   * of a persisted queue snapshot. Following the saved track id ensures we
   * resume the exact same track even when earlier items were deleted.
   */
  fun resolveRestoredIndex(
    savedIds: List<String>,
    savedIndex: Int,
    availableIds: List<String>,
  ): Int {
    if (availableIds.isEmpty()) return -1
    val savedCurrentId = savedIds.getOrNull(savedIndex)
    return availableIds.indexOfFirst { it == savedCurrentId }
      .takeIf { it >= 0 } ?: savedIndex.coerceIn(0, availableIds.lastIndex)
  }

  /**
   * Clears every queue item except the one currently playing.
   *
   * Removes items from the end down to [keep + 1] first, then from [keep - 1]
   * down to 0 so indices never shift underneath the loop.
   */
  fun clearKeepingCurrent(player: Player) {
    val keep = player.currentMediaItemIndex
    val count = player.mediaItemCount
    if (keep < 0 || count <= 1) return
    for (index in count - 1 downTo keep + 1) player.removeMediaItem(index)
    for (index in keep - 1 downTo 0) player.removeMediaItem(index)
  }
}

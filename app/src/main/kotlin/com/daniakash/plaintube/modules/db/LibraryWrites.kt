package com.daniakash.plaintube.modules.db

import androidx.room.withTransaction

/**
 * Removes a creator from PlainTube: their folder places and unsaved videos go; videos kept in a playlist, pinned to a
 * folder, queued or in the history stay. Importing them again brings the creator back.
 */
suspend fun PlainTubeDatabase.removeCreator(creatorId: String) = withTransaction {
  videos().deleteUnsavedBy(creatorId)
  creators().delete(creatorId)
}

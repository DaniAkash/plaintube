package com.daniakash.plaintube.modules.channels

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.modules.db.CreatorEntity
import com.daniakash.plaintube.modules.db.PlainTubeDatabase
import com.daniakash.plaintube.modules.feeds.ChannelFetch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AddChannelTest {
  private val db =
    Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), PlainTubeDatabase::class.java)
      .allowMainThreadQueries()
      .build()
  private val asked = mutableListOf<String>()

  @After fun close() = db.close()

  private fun source(answer: ChannelFetch?): suspend (String) -> ChannelFetch? = { id -> answer.also { asked += id } }

  private fun creator(id: String, followed: Boolean = true, hidden: Boolean = false) =
    CreatorEntity(id, "Known $id", "", "Sky", 1, "takeout", followed = followed, hidden = hidden)

  @Test
  fun aNewChannelIsCheckedOnceAndLandsInUnsortedUnderItsFeedName() = runTest {
    val result = db.addChannel("UCnew", source(ChannelFetch.Videos(emptyList(), channelName = "Synthetic Workshop")), 5)

    assertEquals(AddChannelResult.Added("Synthetic Workshop"), result)
    assertEquals(listOf("UCnew"), asked)
    val added = db.creators().get("UCnew")!!
    assertTrue(added.followed)
    assertEquals("https://www.youtube.com/channel/UCnew", added.url)
    assertEquals("link", added.source)
    assertEquals(listOf("UCnew"), db.creators().observeUnsorted().first().map { it.id })
  }

  @Test
  fun aChannelKnownOnlyFromHistoryBecomesFollowed() = runTest {
    db.creators().upsert(listOf(creator("UCseen", followed = false)))
    db.addChannel("UCseen", source(ChannelFetch.Videos(emptyList())), 5)
    assertTrue(db.creators().get("UCseen")!!.followed)
    assertEquals("Known UCseen", db.creators().get("UCseen")!!.name)
  }

  @Test
  fun aFollowedChannelIsNotAskedForAgainAndAHiddenOneIsShown() = runTest {
    db.creators().upsert(listOf(creator("UCfollowed"), creator("UChidden", hidden = true)))
    val never = source(ChannelFetch.Failed("should not be asked"))

    assertEquals(AddChannelResult.AlreadyFollowed("Known UCfollowed"), db.addChannel("UCfollowed", never, 5))
    assertEquals(AddChannelResult.Shown("Known UChidden"), db.addChannel("UChidden", never, 5))
    assertFalse(db.creators().get("UChidden")!!.hidden)
    assertEquals(emptyList<String>(), asked)
  }

  @Test
  fun aMissingOrUnreachableChannelAddsNothing() = runTest {
    assertEquals(AddChannelResult.NotFound, db.addChannel("UCgone", source(ChannelFetch.NotFound), 5))
    assertEquals(AddChannelResult.Unreachable, db.addChannel("UCgone", source(ChannelFetch.Failed("offline")), 5))
    assertEquals(AddChannelResult.Paused, db.addChannel("UCgone", source(ChannelFetch.Refused(429)), 5))
    assertEquals(AddChannelResult.Paused, db.addChannel("UCgone", source(null), 5))
    assertEquals(null, db.creators().get("UCgone"))
  }
}

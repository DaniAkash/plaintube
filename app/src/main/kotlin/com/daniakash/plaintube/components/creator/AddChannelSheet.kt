package com.daniakash.plaintube.components.creator

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.daniakash.plaintube.app.appGraph
import com.daniakash.plaintube.components.controls.Key
import com.daniakash.plaintube.components.controls.KeyStyle
import com.daniakash.plaintube.components.controls.NameField
import com.daniakash.plaintube.components.feedback.LocalSnackbars
import com.daniakash.plaintube.components.sheets.LocalSheets
import com.daniakash.plaintube.modules.channels.AddChannelResult
import com.daniakash.plaintube.modules.channels.ChannelLink
import com.daniakash.plaintube.modules.channels.addChannel
import com.daniakash.plaintube.modules.channels.parseChannelLink
import com.daniakash.plaintube.ui.theme.plainTubeColors
import kotlinx.coroutines.launch

private const val LINK_MAX = 200

/** Why a pasted link cannot be added, or null when it can. */
fun linkProblem(link: ChannelLink): String? =
  when (link) {
    is ChannelLink.Id -> null
    ChannelLink.Handle ->
      "Handle links can't be added. On youtube.com, open the channel, tap its description, then Share channel and " +
        "Copy channel ID."
    ChannelLink.Video -> "That's a video link. Paste the channel's link."
    ChannelLink.NotAChannel -> "That isn't a YouTube channel link."
  }

/** The message for an add that did not go through, or null when it did. */
fun addProblem(result: AddChannelResult): String? =
  when (result) {
    is AddChannelResult.AlreadyFollowed -> "You already follow ${result.name}."
    AddChannelResult.NotFound -> "No channel found with that ID."
    AddChannelResult.Unreachable -> "Couldn't reach YouTube. Try again."
    AddChannelResult.Paused -> "Checking is paused. Try again later."
    is AddChannelResult.Added,
    is AddChannelResult.Shown -> null
  }

/** Paste a channel link or ID to follow that channel; it lands in Unsorted. */
@Composable
fun ColumnScope.AddChannelSheet(onCancel: () -> Unit, onAdd: (String) -> Unit, problem: String?, busy: Boolean) {
  val colors = plainTubeColors
  var text by remember { mutableStateOf("") }
  var local by remember { mutableStateOf<String?>(null) }
  val add = {
    when (val link = parseChannelLink(text)) {
      is ChannelLink.Id -> {
        local = null
        onAdd(link.id)
      }
      else -> local = linkProblem(link)
    }
  }
  Text(
    "Add a channel",
    style = MaterialTheme.typography.titleLarge,
    color = colors.text,
    modifier = Modifier.semantics { heading() },
  )
  Text(
    "Paste a link with /channel/UC in it, or the channel ID.",
    style = MaterialTheme.typography.bodyMedium,
    color = colors.muted,
    modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
  )
  NameField(
    text,
    {
      text = it
      local = null
    },
    label = "Channel link",
    placeholder = "youtube.com/channel/UC…",
    modifier = Modifier.fillMaxWidth(),
    maxLength = LINK_MAX,
    onDone = { if (text.isNotBlank() && !busy) add() },
    keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.None, keyboardType = KeyboardType.Uri),
  )
  val message = local ?: problem
  if (message != null) {
    Text(
      message,
      style = MaterialTheme.typography.bodyMedium,
      color = colors.warn,
      modifier = Modifier.padding(top = 10.dp).semantics { liveRegion = LiveRegionMode.Polite },
    )
  }
  Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Key("Cancel", onClick = onCancel, modifier = Modifier.weight(1f))
    Key(
      "Add",
      onClick = add,
      style = KeyStyle.Primary,
      enabled = text.isNotBlank() && !busy,
      modifier = Modifier.weight(1f),
    )
  }
}

/** Opens the Add a channel sheet; an added channel gets a snackbar and its videos come with the next refresh. */
@Composable
fun rememberOpenAddChannel(now: () -> Long = System::currentTimeMillis): () -> Unit {
  val graph = appGraph
  val sheets = LocalSheets.current
  val snackbars = LocalSnackbars.current
  val scope = rememberCoroutineScope()
  return {
    sheets.open {
      var problem by remember { mutableStateOf<String?>(null) }
      var busy by remember { mutableStateOf(false) }
      AddChannelSheet(
        onCancel = sheets.close,
        onAdd = { id ->
          busy = true
          problem = null
          scope.launch {
            val result = graph.library.addChannel(id, graph.feeds.checkOne, now())
            busy = false
            problem = addProblem(result)
            when (result) {
              is AddChannelResult.Added -> {
                sheets.close()
                snackbars.show("${result.name} added to Unsorted", null)
                graph.feeds.refreshIfStale()
              }
              is AddChannelResult.Shown -> {
                sheets.close()
                snackbars.show("${result.name} is back", null)
              }
              else -> Unit
            }
          }
        },
        problem = problem,
        busy = busy,
      )
    }
  }
}

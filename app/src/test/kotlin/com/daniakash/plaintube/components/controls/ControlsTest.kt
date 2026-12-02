package com.daniakash.plaintube.components.controls

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.daniakash.plaintube.ui.icons.LucideSearch
import com.daniakash.plaintube.ui.theme.PlainTubeTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ControlsTest {
  @get:Rule val compose = createComposeRule()

  private val isSwitch = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch)

  @Test
  fun switchRowTogglesFromAnywhereOnTheRow() {
    compose.setContent {
      PlainTubeTheme {
        var on by remember { mutableStateOf(false) }
        SwitchRow(title = "Use wallpaper colours", checked = on, onCheckedChange = { on = it })
      }
    }

    val row = compose.onNode(isSwitch)
    row.assertIsOff()
    compose.onNodeWithText("Use wallpaper colours").performClick()
    row.assertIsOn()
    row.performClick()
    row.assertIsOff()
  }

  @Test
  fun keyRunsItsActionAndADisabledKeyDoesNot() {
    var presses = 0
    compose.setContent {
      PlainTubeTheme {
        Column {
          Key("Agree and continue", onClick = { presses++ }, style = KeyStyle.Primary, size = KeySize.Wide)
          Key("Continue", onClick = { presses += 10 }, enabled = false)
        }
      }
    }

    compose.onNodeWithText("Agree and continue").performClick()
    compose.onNodeWithText("Continue").assertIsNotEnabled().performClick()
    assertEquals(1, presses)
  }

  @Test
  fun chipShowsWhichFilterIsSelected() {
    compose.setContent {
      PlainTubeTheme {
        var selected by remember { mutableStateOf("All") }
        Column {
          listOf("All", "Curiosity").forEach { name ->
            PlainChip(name, selected = selected == name, onClick = { selected = name })
          }
        }
      }
    }

    compose.onNodeWithText("All").assertIsSelected()
    compose.onNodeWithText("Curiosity").performClick().assertIsSelected()
    compose.onNodeWithText("All").assertIsNotSelected()
  }

  @Test
  fun chipsInAScrollingRowShowTheirWholeText() {
    compose.setContent {
      PlainTubeTheme {
        Row(Modifier.horizontalScroll(rememberScrollState())) {
          PlainChip("Curiosity", selected = false, onClick = {})
          PlainChip("Queue", selected = true, onClick = {}, count = 12)
        }
      }
    }

    compose.onNodeWithText("Curiosity", useUnmergedTree = true).assertWidthIsAtLeast(1.dp)
    compose.onNodeWithText("Queue", useUnmergedTree = true).assertWidthIsAtLeast(1.dp)
    compose.onNodeWithText("12", useUnmergedTree = true).assertWidthIsAtLeast(1.dp)
  }

  @Test
  fun iconButtonIsFoundByItsLabel() {
    val taps = mutableIntStateOf(0)
    compose.setContent {
      PlainTubeTheme {
        PlainIconButton(LucideSearch, "Search your library", onClick = { taps.intValue++ }, bare = true)
      }
    }

    compose.onNodeWithContentDescription("Search your library").performClick()
    assertEquals(1, taps.intValue)
  }
}

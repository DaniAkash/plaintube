package com.daniakash.plaintube.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.daniakash.plaintube.R

// Browsers set Bricolage's optical size axis from the font size, so each size gets its own family.
private fun display(weight: Int, size: Float) =
  FontFamily(
    Font(
      R.font.bricolage_grotesque,
      FontWeight(weight),
      variationSettings = FontVariation.Settings(FontVariation.weight(weight), FontVariation.Setting("opsz", size)),
    ),
  )

private fun body(weight: Int) =
  Font(
    R.font.instrument_sans,
    FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
  )

val BodyFamily = FontFamily(body(400), body(500), body(600), body(700))

val MonoFamily =
  FontFamily(Font(R.font.dm_mono_regular, FontWeight.Normal), Font(R.font.dm_mono_medium, FontWeight.Medium))

/** Bricolage Grotesque at [size] sp with its optical size set to match. */
fun displayStyle(weight: Int, size: Float, lineHeight: Float, tracking: TextUnit) =
  TextStyle(
    fontFamily = display(weight, size),
    fontWeight = FontWeight(weight),
    fontSize = size.sp,
    lineHeight = (size * lineHeight).sp,
    letterSpacing = tracking,
  )

private fun bodyStyle(weight: Int, size: Float, lineHeight: Float = 1.45f) =
  TextStyle(
    fontFamily = BodyFamily,
    fontWeight = FontWeight(weight),
    fontSize = size.sp,
    lineHeight = (size * lineHeight).sp,
  )

/** Onboarding headline, 800 34. */
val HeroTitleStyle = displayStyle(800, 34f, 1.03f, (-0.03).em)

/** Folder hero title, 800 30. */
val FolderTitleStyle = displayStyle(800, 30f, 1.05f, (-0.025).em)

/** Stat tiles, 800 25. */
val StatStyle = displayStyle(800, 25f, 1f, (-0.02).em)

/** Wordmark next to the brand mark, 700 16. */
val WordmarkStyle = displayStyle(700, 16f, 1f, (-0.02).em)

/** File names and the Takeout tree, DM Mono 11.5. */
val MonoStyle = TextStyle(fontFamily = MonoFamily, fontSize = 11.5.sp, lineHeight = 19.sp)

val PlainTubeTypography =
  Typography(
    displaySmall = HeroTitleStyle,
    headlineMedium = FolderTitleStyle,
    headlineSmall = StatStyle,
    titleLarge = displayStyle(700, 20f, 1.15f, (-0.01).em),
    titleMedium = displayStyle(700, 19f, 1.1f, (-0.015).em),
    titleSmall = displayStyle(700, 18f, 1.15f, (-0.01).em),
    bodyLarge = bodyStyle(400, 15f),
    bodyMedium = bodyStyle(400, 13.5f),
    bodySmall = bodyStyle(400, 12.5f),
    labelLarge = bodyStyle(600, 15f, 1.2f),
    labelMedium = bodyStyle(600, 13f, 1.2f),
    labelSmall = bodyStyle(600, 11f, 1.2f),
  )

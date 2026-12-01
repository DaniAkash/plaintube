package com.daniakash.plaintube.ui.theme

import androidx.compose.ui.graphics.Color

// Kept apart from PlainTubeColors.kt: FolderColor reads these while that file's own initialiser reads FolderColor,
// and sharing one file class made whichever was touched first fail to initialise.
internal val SunflowerBase = Color(0xFFFFD45C)
internal val SkyBase = Color(0xFF7CC4FA)
internal val SageBase = Color(0xFF9AD7A8)
internal val TangerineBase = Color(0xFFFFA94D)
internal val PeriwinkleBase = Color(0xFFA5ADFF)
internal val CoralBase = Color(0xFFFF8B7B)
internal val BlushBase = Color(0xFFF9A8D4)

// Lucide icons (lucide-static 1.84.0), ISC licence: assets/licenses/icons/Lucide-LICENSE.txt
package com.daniakash.plaintube.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

private const val VIEWPORT = 24f
private const val STROKE = 2f

private fun build(name: String, filled: Boolean, paths: Array<out String>): ImageVector {
  val builder =
    ImageVector.Builder(
      name = name,
      defaultWidth = VIEWPORT.dp,
      defaultHeight = VIEWPORT.dp,
      viewportWidth = VIEWPORT,
      viewportHeight = VIEWPORT,
    )
  paths.forEach { d ->
    builder.addPath(
      pathData = addPathNodes(d),
      fill = if (filled) SolidColor(Color.Black) else null,
      stroke = SolidColor(Color.Black),
      strokeLineWidth = STROKE,
      strokeLineCap = StrokeCap.Round,
      strokeLineJoin = StrokeJoin.Round,
    )
  }
  return builder.build()
}

private fun lucide(name: String, vararg paths: String) = build(name, filled = false, paths = paths)

private fun lucideFilled(name: String, vararg paths: String) = build(name, filled = true, paths = paths)

val LucideHome: ImageVector by lazy {
  lucide(
    "Home",
    "M15 21v-8a1 1 0 0 0-1-1h-4a1 1 0 0 0-1 1v8",
    "M3 10a2 2 0 0 1 .709-1.528l7-6a2 2 0 0 1 2.582 0l7 6A2 2 0 0 1 21 10v9a2 2 0 0 1-2 2H5" + "a2 2 0 0 1-2-2z",
  )
}

val LucideFolder: ImageVector by lazy {
  lucide(
    "Folder",
    "M20 20a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.9a2 2 0 0 1-1.69-.9L9.6 3.9A2 2 0 0 0 7.93 3H4" +
      "a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2Z",
  )
}

val LucideListPlay: ImageVector by lazy {
  lucide(
    "ListPlay",
    "M21 5H3",
    "M10 12H3",
    "M10 19H3",
    "M15 12.003a1 1 0 0 1 1.517-.859l4.997 2.997a1 1 0 0 1 0 1.718l-4.997 2.997a1 1 0 0 1-1.517-.86z",
  )
}

val LucideLibrary: ImageVector by lazy {
  lucide(
    "Library",
    "m16 6 4 14",
    "M12 6v14",
    "M8 8v12",
    "M4 4v16",
  )
}

val LucideSearch: ImageVector by lazy {
  lucide(
    "Search",
    "m21 21-4.34-4.34",
    "M3 11a8 8 0 1 0 16 0a8 8 0 1 0 -16 0",
  )
}

val LucideSettings: ImageVector by lazy {
  lucide(
    "Settings",
    "M9.671 4.136" +
      "a2.34 2.34 0 0 1 4.659 0 2.34 2.34 0 0 0 3.319 1.915 2.34 2.34 0 0 1 2.33 4.033 2.34 2.34 " +
      "0 0 0 0 3.831 2.34 2.34 0 0 1-2.33 4.033 2.34 2.34 0 0 0-3.319 1.915 2.34 2.34 0 0 " +
      "1-4.659 0 2.34 2.34 0 0 0-3.32-1.915 2.34 2.34 0 0 1-2.33-4.033 2.34 2.34 0 0 0 0-3.831" +
      "A2.34 2.34 0 0 1 6.35 6.051a2.34 2.34 0 0 0 3.319-1.915",
    "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0",
  )
}

val LucideSun: ImageVector by lazy {
  lucide(
    "Sun",
    "M8 12a4 4 0 1 0 8 0a4 4 0 1 0 -8 0",
    "M12 2v2",
    "M12 20v2",
    "m4.93 4.93 1.41 1.41",
    "m17.66 17.66 1.41 1.41",
    "M2 12h2",
    "M20 12h2",
    "m6.34 17.66-1.41 1.41",
    "m19.07 4.93-1.41 1.41",
  )
}

val LucideMoon: ImageVector by lazy {
  lucide(
    "Moon",
    "M20.985 12.486a9 9 0 1 1-9.473-9.472c.405-.022.617.46.402.803a6 6 0 0 0 8.268 8.268" +
      "c.344-.215.825-.004.803.401",
  )
}

val LucideChevronLeft: ImageVector by lazy {
  lucide(
    "ChevronLeft",
    "m15 18-6-6 6-6",
  )
}

val LucideChevronDown: ImageVector by lazy {
  lucide(
    "ChevronDown",
    "m6 9 6 6 6-6",
  )
}

val LucideChevronUp: ImageVector by lazy {
  lucide(
    "ChevronUp",
    "m18 15-6-6-6 6",
  )
}

val LucideChevronRight: ImageVector by lazy {
  lucide(
    "ChevronRight",
    "m9 18 6-6-6-6",
  )
}

val LucidePlus: ImageVector by lazy {
  lucide(
    "Plus",
    "M5 12h14",
    "M12 5v14",
  )
}

val LucideCheck: ImageVector by lazy {
  lucide(
    "Check",
    "M20 6 9 17l-5-5",
  )
}

val LucideInfo: ImageVector by lazy {
  lucide(
    "Info",
    "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0",
    "M12 16v-4",
    "M12 8h.01",
  )
}

val LucidePictureInPicture: ImageVector by lazy {
  lucide(
    "PictureInPicture",
    "M21 9V6a2 2 0 0 0-2-2H4a2 2 0 0 0-2 2v10c0 1.1.9 2 2 2h4",
    "M14 13h6a2 2 0 0 1 2 2v3a2 2 0 0 1 -2 2h-6a2 2 0 0 1 -2 -2v-3a2 2 0 0 1 2 -2z",
  )
}

val LucideScale: ImageVector by lazy {
  lucide(
    "Scale",
    "m16 16 3-8 3 8c-.87.65-1.92 1-3 1s-2.13-.35-3-1Z",
    "m2 16 3-8 3 8c-.87.65-1.92 1-3 1s-2.13-.35-3-1Z",
    "M7 21h10",
    "M12 3v18",
    "M3 7h2c2 0 5-1 7-2 2 1 5 2 7 2h2",
  )
}

val LucideRotateCcw: ImageVector by lazy {
  lucide(
    "RotateCcw",
    "M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8",
    "M3 3v5h5",
  )
}

val LucideX: ImageVector by lazy {
  lucide(
    "X",
    "M18 6 6 18",
    "m6 6 12 12",
  )
}

val LucideMoreVertical: ImageVector by lazy {
  lucide(
    "MoreVertical",
    "M11 12a1 1 0 1 0 2 0a1 1 0 1 0 -2 0",
    "M11 5a1 1 0 1 0 2 0a1 1 0 1 0 -2 0",
    "M11 19a1 1 0 1 0 2 0a1 1 0 1 0 -2 0",
  )
}

val LucidePlay: ImageVector by lazy {
  lucideFilled(
    "Play",
    "M5 5a2 2 0 0 1 3.008-1.728l11.997 6.998a2 2 0 0 1 .003 3.458l-12 7A2 2 0 0 1 5 19z",
  )
}

val LucidePause: ImageVector by lazy {
  lucideFilled(
    "Pause",
    "M15 3h3a1 1 0 0 1 1 1v16a1 1 0 0 1 -1 1h-3a1 1 0 0 1 -1 -1v-16a1 1 0 0 1 1 -1z",
    "M6 3h3a1 1 0 0 1 1 1v16a1 1 0 0 1 -1 1h-3a1 1 0 0 1 -1 -1v-16a1 1 0 0 1 1 -1z",
  )
}

val LucideSkipForward: ImageVector by lazy {
  lucideFilled(
    "SkipForward",
    "M21 4v16",
    "M6.029 4.285A2 2 0 0 0 3 6v12a2 2 0 0 0 3.029 1.715l9.997-5.998a2 2 0 0 0 .003-3.432z",
  )
}

val LucideSkipBack: ImageVector by lazy {
  lucideFilled(
    "SkipBack",
    "M17.971 4.285A2 2 0 0 1 21 6v12a2 2 0 0 1-3.029 1.715l-9.997-5.998a2 2 0 0 1-.003-3.432z",
    "M3 20V4",
  )
}

val LucideShuffle: ImageVector by lazy {
  lucide(
    "Shuffle",
    "m18 14 4 4-4 4",
    "m18 2 4 4-4 4",
    "M2 18h1.973a4 4 0 0 0 3.3-1.7l5.454-8.6a4 4 0 0 1 3.3-1.7H22",
    "M2 6h1.972a4 4 0 0 1 3.6 2.2",
    "M22 18h-6.041a4 4 0 0 1-3.3-1.8l-.359-.45",
  )
}

val LucideClock: ImageVector by lazy {
  lucide(
    "Clock",
    "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0",
    "M12 6v6l4 2",
  )
}

val LucideFileText: ImageVector by lazy {
  lucide(
    "FileText",
    "M6 22a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h8a2.4 2.4 0 0 1 1.704.706l3.588 3.588" +
      "A2.4 2.4 0 0 1 20 8v12a2 2 0 0 1-2 2z",
    "M14 2v5a1 1 0 0 0 1 1h5",
    "M10 9H8",
    "M16 13H8",
    "M16 17H8",
  )
}

val LucideLock: ImageVector by lazy {
  lucide(
    "Lock",
    "M5 11h14a2 2 0 0 1 2 2v7a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-7a2 2 0 0 1 2 -2z",
    "M7 11V7a5 5 0 0 1 10 0v4",
  )
}

val LucideBan: ImageVector by lazy {
  lucide(
    "Ban",
    "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0",
    "M4.929 4.929 19.07 19.071",
  )
}

val LucidePencil: ImageVector by lazy {
  lucide(
    "Pencil",
    "M21.174 6.812a1 1 0 0 0-3.986-3.987L3.842 16.174a2 2 0 0 0-.5.83l-1.321 4.352" +
      "a.5.5 0 0 0 .623.622l4.353-1.32a2 2 0 0 0 .83-.497z",
    "m15 5 4 4",
  )
}

val LucideTrash: ImageVector by lazy {
  lucide(
    "Trash",
    "M10 11v6",
    "M14 11v6",
    "M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6",
    "M3 6h18",
    "M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2",
  )
}

val LucideUser: ImageVector by lazy {
  lucide(
    "User",
    "M19 21v-2a4 4 0 0 0-4-4H9a4 4 0 0 0-4 4v2",
    "M8 7a4 4 0 1 0 8 0a4 4 0 1 0 -8 0",
  )
}

val LucideDownload: ImageVector by lazy {
  lucide(
    "Download",
    "M12 15V3",
    "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4",
    "m7 10 5 5 5-5",
  )
}

val LucideExternalLink: ImageVector by lazy {
  lucide(
    "ExternalLink",
    "M15 3h6v6",
    "M10 14 21 3",
    "M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6",
  )
}

val LucideHistory: ImageVector by lazy {
  lucide(
    "History",
    "M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8",
    "M3 3v5h5",
    "M12 7v5l4 2",
  )
}

val LucideListPlus: ImageVector by lazy {
  lucide(
    "ListPlus",
    "M16 5H3",
    "M11 12H3",
    "M16 19H3",
    "M18 9v6",
    "M21 12h-6",
  )
}

val LucideGripVertical: ImageVector by lazy {
  lucide(
    "GripVertical",
    "M9 11a1 1 0 1 0 0 2a1 1 0 1 0 0 -2z",
    "M9 4a1 1 0 1 0 0 2a1 1 0 1 0 0 -2z",
    "M9 18a1 1 0 1 0 0 2a1 1 0 1 0 0 -2z",
    "M15 11a1 1 0 1 0 0 2a1 1 0 1 0 0 -2z",
    "M15 4a1 1 0 1 0 0 2a1 1 0 1 0 0 -2z",
    "M15 18a1 1 0 1 0 0 2a1 1 0 1 0 0 -2z",
  )
}

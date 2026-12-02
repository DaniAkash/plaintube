package com.daniakash.plaintube.modules.takeout

private val BOM = Char(0xFEFF)

/** RFC 4180 CSV as Takeout writes it: quoted cells with doubled quotes, LF or CRLF, an optional BOM; blank rows go. */
fun parseCsv(text: String): List<List<String>> {
  val reader = CsvReader()
  var i = if (text.firstOrNull() == BOM) 1 else 0
  while (i < text.length) i += reader.take(text[i], text.getOrNull(i + 1))
  return reader.finish().filter { r -> r.any { it.isNotBlank() } }
}

/** The state of one pass over a CSV text. */
private class CsvReader {
  private val rows = mutableListOf<List<String>>()
  private var row = mutableListOf<String>()
  private val cell = StringBuilder()
  private var quoted = false

  /** Reads [c] and returns how many characters it used (two for a doubled quote). */
  fun take(c: Char, next: Char?): Int {
    if (quoted) return takeQuoted(c, next)
    when (c) {
      '"' -> quoted = true
      ',' -> endCell()
      '\n' -> endRow()
      '\r' -> Unit
      else -> cell.append(c)
    }
    return 1
  }

  private fun takeQuoted(c: Char, next: Char?): Int {
    if (c == '"' && next == '"') {
      cell.append('"')
      return 2
    }
    if (c == '"') quoted = false else cell.append(c)
    return 1
  }

  private fun endCell() {
    row += cell.toString()
    cell.clear()
  }

  private fun endRow() {
    endCell()
    rows += row
    row = mutableListOf()
  }

  fun finish(): List<List<String>> {
    if (cell.isNotEmpty() || row.isNotEmpty()) endRow()
    return rows
  }
}

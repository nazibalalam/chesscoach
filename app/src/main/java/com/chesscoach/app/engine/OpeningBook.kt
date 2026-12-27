package com.chesscoach.app.engine

data class BookEntry(
    var eco: String = "",
    var name: String = "",
    var ply: Int = 0,
    val next: MutableList<String> = mutableListOf(),
)

/** Position-keyed opening book recognizing transpositions. */
object OpeningBook {
    private val map: Map<String, BookEntry> by lazy { buildBook() }

    private fun buildBook(): Map<String, BookEntry> {
        val out = HashMap<String, BookEntry>(1600)
        val parsed = ArrayList<Triple<OpeningLineDef, List<String>, List<String>>>(BookData.LINES.size)
        val endName = HashMap<String, Pair<String, String>>()

        for (line in BookData.LINES) {
            val tokens = line.moves.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            val p = Position.start()
            val keys = ArrayList<String>(tokens.size + 1)
            val sans = ArrayList<String>(tokens.size)
            keys.add(p.key())
            var ok = true
            for (tok in tokens) {
                var t = tok
                if (t[0].isDigit()) {
                    val d = t.lastIndexOf('.')
                    if (d < 0) continue
                    t = t.substring(d + 1)
                }
                if (t.isEmpty()) continue
                val m = p.parseSan(t)
                if (m == null) { ok = false; break }
                sans.add(p.san(m))
                val nextP = p.after(m)
                p.b.indices.forEach { p.b[it] = nextP.b[it] }
                p.stm = nextP.stm; p.castle = nextP.castle; p.ep = nextP.ep
                p.half = nextP.half; p.full = nextP.full
                keys.add(p.key())
            }
            if (!ok || keys.size < 2) continue
            endName[keys.last()] = line.name to line.eco
            parsed.add(Triple(line, keys, sans))
        }

        for ((line, keys, sans) in parsed) {
            val nm = Array(keys.size) { line.name to line.eco }
            var lastName = line.name
            var lastEco = line.eco
            var have = false
            for (i in keys.indices) {
                val found = endName[keys[i]]
                if (found != null) { lastName = found.first; lastEco = found.second; have = true }
                if (have) nm[i] = lastName to lastEco
            }
            for (i in 1 until keys.size) {
                val e = out.getOrPut(keys[i]) { BookEntry() }
                if (e.name.isEmpty()) {
                    e.name = nm[i].first
                    e.eco = nm[i].second
                    e.ply = i
                }
                if (i < keys.size - 1) {
                    val mv = sans[i]
                    if (mv !in e.next) e.next.add(mv)
                }
            }
            val st = out.getOrPut(keys[0]) { BookEntry(name = "Starting position") }
            if (sans[0] !in st.next) st.next.add(sans[0])
        }
        return out
    }

    fun find(pos: Position): BookEntry? = map[pos.key()]
    fun isBook(pos: Position): Boolean {
        val e = find(pos)
        return e != null && e.ply > 0
    }

    fun openingIdea(name: String): String {
        if (name.isEmpty()) return ""
        return BookData.IDEAS.firstOrNull { (k, _) -> name.contains(k, ignoreCase = false) }?.second ?: ""
    }
}

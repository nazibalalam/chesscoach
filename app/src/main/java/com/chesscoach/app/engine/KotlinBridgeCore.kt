package com.chesscoach.app.engine

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Pure-Kotlin thread-safe coaching core implementing the exact JSON contract
 * previously provided by native C++17 `bridge_core.hpp`.
 */
class KotlinBridgeCore {
    private val lock = Any()
    private val progress = ProgressStore()

    @Volatile
    private var cancelled = false

    private var reviewProgressListener: ((Int, Int) -> Unit)? = null

    // Session state
    private var sessionId = 1
    private var gameId = "default"
    private var gameTitle = "Analysis"
    private var mode = "free" // "free" or "play"
    private var human = WHITE
    private var analyseAs = -1
    private var flipped = false
    private var isVariation = false
    private var branchPly = -1
    private var assisted = false
    private var excludedFromProgress = false
    private var resigned = false
    private var whiteName = ""
    private var blackName = ""
    private var eventName = ""
    private var resultStr = "*"

    private var level = 0
    private var oppElo = 1400
    private var depth = 12
    private var liveCoaching = true
    private var showArrows = true
    private var explainTerms = true
    private var showBestArrow = true

    private var startFen = START_FEN
    private val positions = ArrayList<Position>().apply { add(Position.start()) }
    private val moves = ArrayList<Move>()
    private val reviews = ArrayList<MoveReview?>()
    private val evalW = ArrayList<Score?>().apply { add(Score(0)) }
    private var cursor = 0

    // Preview state
    private var previewing = false
    private var prevPos = ArrayList<Position>()
    private var prevMv = ArrayList<Move>()
    private var prevSan = ArrayList<String>()
    private var prevIdx = 0

    // Hints
    private var hintLevel = 0
    private var hintSq = -1
    private var hintPly = -1

    private val engineName = "ChessCoach Core"

    fun setReviewProgressListener(listener: ((Int, Int) -> Unit)?) {
        reviewProgressListener = listener
    }

    fun init(filesDir: String) = synchronized(lock) {
        progress.init(filesDir)
        level = progress.level
    }

    fun reloadProgressJson(): String = synchronized(lock) {
        progress.load()
        progress.toJson().toString()
    }

    fun startEngines(ignoredPath: String): String = synchronized(lock) {
        JSONObject()
            .put("ok", true)
            .put("coachReady", true)
            .put("oppReady", true)
            .put("engineName", engineName)
            .put("coachName", engineName)
            .put("oppName", engineName)
            .put("error", "")
            .toString()
    }

    fun stopEngines() {
        cancelled = true
    }

    fun engineStatusJson(): String = synchronized(lock) {
        JSONObject()
            .put("ok", true)
            .put("coachReady", true)
            .put("oppReady", true)
            .put("coachName", engineName)
            .put("oppName", engineName)
            .toString()
    }

    fun cancelActiveWork() {
        cancelled = true
    }

    private fun shownPos(): Position =
        if (previewing && prevIdx in prevPos.indices) prevPos[prevIdx]
        else positions.getOrElse(cursor) { positions.last() }

    private fun shownLastMove(): Move? =
        if (previewing) {
            if (prevIdx > 0 && prevIdx - 1 in prevMv.indices) prevMv[prevIdx - 1] else null
        } else {
            if (cursor > 0 && cursor - 1 in moves.indices) moves[cursor - 1] else null
        }

    private fun isThreefold(): Boolean {
        if (positions.size < 5) return false
        val k = positions.last().key()
        return positions.count { it.key() == k } >= 3
    }

    private fun currentOpeningName(): String {
        for (i in minOf(cursor, positions.size - 1) downTo 1) {
            val e = OpeningBook.find(positions[i])
            if (e != null && e.name.isNotEmpty() && e.name != "Starting position") return e.name
        }
        return ""
    }

    private fun serializeReview(r: MoveReview, includeTerms: Boolean): JSONObject {
        val termsArr = JSONArray()
        if (includeTerms) {
            for (t in r.terms) {
                val g = KnowledgeData.findTerm(t) ?: continue
                termsArr.put(JSONObject().put("title", g.title).put("text", g.text))
            }
        }
        val altsArr = JSONArray()
        r.alts.take(3).forEachIndexed { idx, al ->
            altsArr.put(
                JSONObject()
                    .put("index", idx)
                    .put("san", al.san)
                    .put("eval", al.score.whitePov(r.mover).fmt())
                    .put("idea", al.idea)
                    .put("line", al.line)
            )
        }
        return JSONObject()
            .put("ply", r.ply)
            .put("label", TacticsCoach.moveLabel(r.ply, r.mover, r.san))
            .put("san", r.san)
            .put("mover", r.mover)
            .put("cls", r.cls)
            .put("theme", r.theme)
            .put("symbol", TacticsCoach.clsSymbol(r.cls))
            .put("badge", TacticsCoach.clsBadgeText(r.cls))
            .put("color", TacticsCoach.clsHexColor(r.cls))
            .put("isBest", r.isBest)
            .put("confirmed", r.confirmed)
            .put("drop", r.drop)
            .put("wpBest", r.wpBest)
            .put("wpPlayed", r.wpPlayed)
            .put("bestSan", r.bestSan)
            .put("bestUci", if (r.best.isNull()) "" else r.best.uci())
            .put("beforeFen", r.before.fen())
            .put("hasBest", !r.best.isNull())
            .put("hasAfterPv", r.afterPv.isNotEmpty())
            .put("hasBestPv", r.bestPv.isNotEmpty())
            .put("summary", r.summary)
            .put("special", r.special)
            .put("what", JSONArray(r.what))
            .put("why", JSONArray(r.why))
            .put("fix", JSONArray(r.fix))
            .put("idea", JSONArray(r.idea))
            .put("threatsBefore", JSONArray(r.threatsBefore))
            .put("threatsAfter", JSONArray(r.threatsAfter))
            .put("lesson", r.lesson)
            .put("think", r.think)
            .put("evalBeforePlain", r.evalBeforePlain)
            .put("evalAfterPlain", r.evalAfterPlain)
            .put("openingName", r.openingName)
            .put("eco", r.eco)
            .put("openingIdea", r.openingIdea)
            .put("book", r.book)
            .put("leftBook", r.leftBook)
            .put("theoryMoves", JSONArray(r.theoryMoves))
            .put("terms", termsArr)
            .put("alts", altsArr)
    }

    private fun buildArrows(): JSONArray {
        val arr = JSONArray()
        if (!showArrows) return arr
        if (previewing) {
            if (prevIdx > 0 && prevIdx - 1 in prevMv.indices) {
                val mv = prevMv[prevIdx - 1]
                arr.put(JSONObject().put("from", mv.from).put("to", mv.to).put("color", "#4A90FF"))
            }
            return arr
        }
        val rPly = cursor - 1
        val rv = reviews.getOrNull(rPly)
        if (showBestArrow && rv != null && !rv.best.isNull() && rv.move != rv.best &&
            rv.cls in listOf("Inaccuracy", "Mistake", "Blunder")
        ) {
            arr.put(JSONObject().put("from", rv.best.from).put("to", rv.best.to).put("color", "#43B860"))
        }
        return arr
    }

    private fun snapshotLocked(statusNote: String = ""): String {
        val shown = shownPos()
        val last = shownLastMove()
        val movesArr = JSONArray()
        for (i in moves.indices) {
            val rv = reviews.getOrNull(i)
            movesArr.put(
                JSONObject()
                    .put("ply", i)
                    .put("fullmove", positions[i].full)
                    .put("stm", positions[i].stm)
                    .put("san", positions[i].san(moves[i]))
                    .put("uci", moves[i].uci())
                    .put("reviewed", rv != null)
                    .put("cls", rv?.cls ?: "")
                    .put("symbol", rv?.let { TacticsCoach.clsSymbol(it.cls) } ?: "")
                    .put("color", rv?.let { TacticsCoach.clsHexColor(it.cls) } ?: "")
                    .put("theme", rv?.theme ?: "")
                    .put("drop", rv?.drop ?: 0.0)
                    .put("bestSan", rv?.bestSan ?: "")
                    .put("bestUci", rv?.takeIf { !it.best.isNull() }?.best?.uci() ?: "")
                    .put("leftBook", rv?.leftBook ?: false)
                    .put("theoryMoves", JSONArray(rv?.theoryMoves ?: emptyList<String>()))
                    .put("beforeFen", rv?.before?.fen() ?: "")
            )
        }
        val evalArr = JSONArray()
        for (sc in evalW) {
            if (sc != null) evalArr.put(winPct(sc)) else evalArr.put(JSONObject.NULL)
        }
        val curEval = evalW.getOrNull(cursor)
        val rPly = cursor - 1
        val rv = if (!previewing) reviews.getOrNull(rPly) else null
        val prevUserRv = if (!previewing && mode == "play" && rPly > 0 && positions.getOrNull(rPly)?.stm != human) {
            reviews.getOrNull(rPly - 1)?.takeIf { it.mover == human }
        } else null

        var badgeSq = -1
        var badgeText = ""
        var badgeColor = ""
        if (rv != null) {
            val bt = TacticsCoach.clsBadgeText(rv.cls)
            if (bt.isNotEmpty()) {
                badgeSq = rv.move.to
                badgeText = bt
                badgeColor = TacticsCoach.clsHexColor(rv.cls)
            }
        }

        val st = positions.last().status()
        val gameStatus = when {
            resigned -> "resigned"
            st == GameStatus.Checkmate -> "checkmate"
            st == GameStatus.Stalemate -> "stalemate"
            st == GameStatus.FiftyMove -> "fifty_move"
            st == GameStatus.Insufficient -> "insufficient"
            isThreefold() -> "repetition"
            else -> "ongoing"
        }

        val prevMovesArr = JSONArray()
        if (previewing && prevPos.isNotEmpty()) {
            var p = prevPos[0]
            for (i in prevSan.indices) {
                val num = if (p.stm == WHITE) "${p.full}. " else if (i == 0) "${p.full}... " else ""
                prevMovesArr.put(JSONObject().put("index", i + 1).put("label", num + prevSan[i]))
                p = p.after(prevMv[i])
            }
        }

        val oppWarnings = JSONArray()
        var oppOpportunity = ""
        if (!previewing && mode == "play" && rPly in moves.indices && positions[rPly].stm != human && reviews.getOrNull(rPly) == null) {
            val a = positions[rPly + 1]
            if (a.inCheck()) oppWarnings.put("Your king is in check.")
            TacticsCoach.threatsAgainst(a, human, 2).forEach { oppWarnings.put("Opponent ${it.text}.") }
            val lo = TacticsCoach.loosePieces(a, 1 - human)
            if (lo.isNotEmpty()) oppOpportunity = "Opportunity: opponent's ${pieceOn(a, lo[0])} is loose."
        }

        val allRev = moves.isNotEmpty() && reviews.size >= moves.size && reviews.all { it != null }
        val inCheck = shown.inCheck()

        return JSONObject()
            .put("ok", true)
            .put("sessionId", sessionId)
            .put("gameId", gameId)
            .put("gameTitle", gameTitle)
            .put("isVariation", isVariation)
            .put("branchPly", branchPly)
            .put("assisted", assisted)
            .put("excludedFromProgress", excludedFromProgress)
            .put("resigned", resigned)
            .put("allReviewed", allRev)
            .put("openingName", currentOpeningName())
            .put("whiteName", whiteName)
            .put("blackName", blackName)
            .put("eventName", eventName)
            .put("startFen", startFen)
            .put("fen", shown.fen())
            .put("board", shown.boardString())
            .put("stm", shown.stm)
            .put("inCheck", inCheck)
            .put("inCheckSq", if (inCheck) shown.kingSq(shown.stm) else -1)
            .put("lastFrom", last?.from ?: -1)
            .put("lastTo", last?.to ?: -1)
            .put("mode", mode)
            .put("human", human)
            .put("analyseAs", analyseAs)
            .put("flipped", flipped)
            .put("cursor", cursor)
            .put("totalPlies", moves.size)
            .put("gameOver", gameStatus != "ongoing")
            .put("gameStatus", gameStatus)
            .put("result", resultStr)
            .put("level", level)
            .put("oppElo", oppElo)
            .put("depth", depth)
            .put("threads", 1)
            .put("hashMb", 16)
            .put("oppMs", 350)
            .put("liveCoaching", liveCoaching)
            .put("showArrows", showArrows)
            .put("explainTerms", explainTerms)
            .put("coachReady", true)
            .put("oppReady", true)
            .put("statusNote", statusNote)
            .put("evalText", curEval?.fmt() ?: "")
            .put("evalWinPct", if (curEval != null) winPct(curEval) else 50.0)
            .put("hintSq", if (hintPly == cursor) hintSq else -1)
            .put("badgeSq", badgeSq)
            .put("badgeText", badgeText)
            .put("badgeColor", badgeColor)
            .put("previewing", previewing)
            .put("previewIdx", prevIdx)
            .put("previewMoves", prevMovesArr)
            .put("arrows", buildArrows())
            .put("moves", movesArr)
            .put("evalGraph", evalArr)
            .put("review", if (rv != null) serializeReview(rv, explainTerms && level != 2) else JSONObject.NULL)
            .put("prevUserReview", if (prevUserRv != null) serializeReview(prevUserRv, explainTerms && level != 2) else JSONObject.NULL)
            .put("oppWarnings", oppWarnings)
            .put("oppOpportunity", oppOpportunity)
            .toString()
    }

    fun snapshotJson(): String = synchronized(lock) { snapshotLocked() }

    fun exportGameJson(): String = synchronized(lock) {
        val st = positions.last().status()
        val isGameOver = resigned || st != GameStatus.Ongoing || isThreefold()
        JSONObject()
            .put("ok", true)
            .put("id", gameId)
            .put("title", gameTitle)
            .put("mode", mode)
            .put("human", human)
            .put("analyseAs", analyseAs)
            .put("startFen", startFen)
            .put("uciMoves", JSONArray(moves.map { it.uci() }))
            .put("result", resultStr)
            .put("gameOver", isGameOver)
            .put("resigned", resigned)
            .put("isVariation", isVariation)
            .put("branchPly", branchPly)
            .put("assisted", assisted)
            .put("excludedFromProgress", excludedFromProgress)
            .put("whiteName", whiteName)
            .put("blackName", blackName)
            .put("eventName", eventName)
            .put("openingName", currentOpeningName())
            .put("updatedAtMs", System.currentTimeMillis())
            .put("cursorPly", cursor)
            .toString()
    }

    private fun resetSessionLocked(fen: String, id: String, title: String, newMode: String, hum: Int, asSide: Int, elo: Int, assist: Boolean, excl: Boolean): Boolean {
        val p = Position.fromFen(fen) ?: return false
        sessionId++
        gameId = id
        gameTitle = title
        mode = newMode
        human = hum
        analyseAs = asSide
        oppElo = elo
        flipped = (newMode == "play" && hum == BLACK)
        isVariation = false
        branchPly = -1
        assisted = assist
        excludedFromProgress = excl
        resigned = false
        resultStr = "*"
        whiteName = if (newMode == "play") (if (hum == WHITE) "You" else "Coach ($elo)") else ""
        blackName = if (newMode == "play") (if (hum == BLACK) "You" else "Coach ($elo)") else ""
        eventName = ""
        startFen = p.fen()
        positions.clear(); positions.add(p)
        moves.clear()
        reviews.clear()
        evalW.clear(); evalW.add(Score(0))
        cursor = 0
        previewing = false; prevPos.clear(); prevMv.clear(); prevSan.clear(); prevIdx = 0
        hintSq = -1; hintLevel = 0; hintPly = -1
        return true
    }

    fun newGameJson(id: String, title: String, playMode: Boolean, humanColor: Int, elo: Int, assist: Boolean, excl: Boolean): String =
        synchronized(lock) {
            resetSessionLocked(START_FEN, id, title, if (playMode) "play" else "free", humanColor, if (playMode) humanColor else -1, elo, assist, excl)
            snapshotLocked()
        }

    fun startFromPositionJson(id: String, title: String, fen: String, humanColor: Int, elo: Int, assist: Boolean, excl: Boolean): String =
        synchronized(lock) {
            if (!resetSessionLocked(fen, id, title, "play", humanColor, humanColor, elo, assist, excl)) {
                return@synchronized errJson("Invalid FEN position")
            }
            snapshotLocked()
        }

    fun restoreGameJson(
        id: String, title: String, m: String, hum: Int, asSide: Int, sFen: String,
        uciMoves: Array<String>, res: String, resig: Boolean, isVar: Boolean, bPly: Int,
        assist: Boolean, excl: Boolean, wName: String, bName: String, eName: String, curPly: Int
    ): String = synchronized(lock) {
        val base = sFen.ifBlank { START_FEN }
        if (!resetSessionLocked(base, id, title, m.ifBlank { "free" }, hum, asSide, oppElo, assist, excl)) {
            resetSessionLocked(START_FEN, id, title, "free", WHITE, -1, oppElo, assist, excl)
        }
        isVariation = isVar
        branchPly = bPly
        resigned = resig
        resultStr = res.ifBlank { "*" }
        whiteName = wName
        blackName = bName
        eventName = eName
        flipped = (mode == "play" && hum == BLACK) || asSide == BLACK
        for (u in uciMoves) {
            val cur = positions.last()
            val mv = cur.findLegal(u) ?: break
            moves.add(mv)
            positions.add(cur.after(mv))
            reviews.add(null)
            evalW.add(null)
        }
        cursor = curPly.coerceIn(0, moves.size)
        snapshotLocked()
    }

    fun setGameMetaJson(id: String, title: String, assist: Boolean, excl: Boolean): String = synchronized(lock) {
        gameId = id; gameTitle = title; assisted = assist; excludedFromProgress = excl
        snapshotLocked()
    }

    fun setSettingsJson(d: Int, elo: Int, live: Boolean, arrows: Boolean, terms: Boolean): String = synchronized(lock) {
        depth = d.coerceIn(4, 24)
        oppElo = elo.coerceIn(400, 2600)
        liveCoaching = live
        showArrows = arrows
        explainTerms = terms
        snapshotLocked()
    }

    fun setLevelJson(lvl: Int): String = synchronized(lock) {
        level = lvl.coerceIn(0, 2)
        progress.level = level
        progress.save()
        snapshotLocked()
    }

    private fun legalMovesArray(p: Position, filterFrom: Int = -1): JSONArray {
        val arr = JSONArray()
        for (m in p.legal()) {
            if (filterFrom >= 0 && m.from != filterFrom) continue
            arr.put(JSONObject().put("from", m.from).put("to", m.to).put("promo", m.promo).put("uci", m.uci()))
        }
        return arr
    }

    fun legalMovesFromJson(sq: Int): String = synchronized(lock) {
        JSONObject().put("ok", true).put("moves", legalMovesArray(shownPos(), sq)).toString()
    }

    fun legalMovesForFenAndMovesJson(sFen: String, uciMoves: Array<String>): String {
        val p = Position.fromFen(sFen.ifBlank { START_FEN }) ?: return errJson("Bad FEN")
        var cur = p
        for (u in uciMoves) {
            val mv = cur.findLegal(u) ?: break
            cur = cur.after(mv)
        }
        val inChk = cur.inCheck()
        return JSONObject()
            .put("ok", true)
            .put("fen", cur.fen())
            .put("board", cur.boardString())
            .put("stm", cur.stm)
            .put("inCheck", inChk)
            .put("inCheckSq", if (inChk) cur.kingSq(cur.stm) else -1)
            .put("moves", legalMovesArray(cur))
            .toString()
    }

    fun applyUciMoveJson(uci: String, user: Boolean): String = synchronized(lock) {
        if (previewing) { previewing = false; prevPos.clear(); prevMv.clear(); prevSan.clear(); prevIdx = 0 }
        if (cursor < moves.size) {
            if (mode == "free" && user) {
                val p = positions[cursor]
                val mv = p.findLegal(uci) ?: return@synchronized errJson("Illegal move")
                val existing = moves.take(cursor).map { it.uci() } + mv.uci()
                return@synchronized JSONObject()
                    .put("ok", true)
                    .put("needsVariation", true)
                    .put("branchPly", cursor)
                    .put("parentTitle", gameTitle)
                    .put("startFen", startFen)
                    .put("newMoves", JSONArray(existing))
                    .put("analyseAs", analyseAs)
                    .toString()
            } else {
                // truncate forward in play mode
                while (moves.size > cursor) moves.removeAt(moves.lastIndex)
                while (positions.size > cursor + 1) positions.removeAt(positions.lastIndex)
                while (reviews.size > cursor) reviews.removeAt(reviews.lastIndex)
                while (evalW.size > cursor + 1) evalW.removeAt(evalW.lastIndex)
            }
        }
        val cur = positions.last()
        val mv = cur.findLegal(uci) ?: return@synchronized errJson("Illegal move")
        val next = cur.after(mv)
        moves.add(mv)
        positions.add(next)
        reviews.add(null)
        evalW.add(null)
        cursor = moves.size
        hintSq = -1; hintLevel = 0; hintPly = -1
        updateResultLocked()
        snapshotLocked()
    }

    private fun updateResultLocked() {
        val last = positions.last()
        resultStr = when {
            resigned -> if (human == WHITE) "0-1" else "1-0"
            last.status() == GameStatus.Checkmate -> if (last.stm == WHITE) "0-1" else "1-0"
            last.status() != GameStatus.Ongoing || isThreefold() -> "1/2-1/2"
            else -> "*"
        }
    }

    fun resignJson(): String = synchronized(lock) {
        resigned = true
        updateResultLocked()
        snapshotLocked()
    }

    fun undoJson(): String = synchronized(lock) {
        previewing = false
        val steps = if (mode == "play" && moves.size >= 2) 2 else 1
        repeat(steps) {
            if (moves.isNotEmpty()) {
                moves.removeAt(moves.lastIndex)
                positions.removeAt(positions.lastIndex)
                if (reviews.isNotEmpty()) reviews.removeAt(reviews.lastIndex)
                if (evalW.size > 1) evalW.removeAt(evalW.lastIndex)
            }
        }
        cursor = moves.size
        resigned = false
        updateResultLocked()
        snapshotLocked()
    }

    fun goToJson(ply: Int): String = synchronized(lock) {
        previewing = false
        cursor = ply.coerceIn(0, moves.size)
        hintSq = -1; hintLevel = 0; hintPly = -1
        snapshotLocked()
    }

    fun stepBackJson(): String = goToJson(cursor - 1)
    fun stepFwdJson(): String = goToJson(cursor + 1)

    fun flipJson(): String = synchronized(lock) {
        flipped = !flipped
        snapshotLocked()
    }

    fun toggleBestArrowJson(): String = synchronized(lock) {
        showBestArrow = !showBestArrow
        snapshotLocked()
    }

    fun startPreviewJson(kind: String, ply: Int, altIndex: Int): String = synchronized(lock) {
        val rv = reviews.getOrNull(ply) ?: return@synchronized snapshotLocked()
        val (basePos, seq) = when (kind) {
            "best" -> rv.before to rv.bestPv
            "after" -> rv.before to rv.afterPv
            "alt" -> {
                val al = rv.alts.getOrNull(altIndex) ?: return@synchronized snapshotLocked()
                rv.before to al.pv
            }
            else -> return@synchronized snapshotLocked()
        }
        prevPos.clear(); prevMv.clear(); prevSan.clear()
        var p = basePos.copy()
        prevPos.add(p)
        for (u in seq.take(10)) {
            val mv = p.findLegal(u) ?: break
            prevSan.add(p.san(mv))
            prevMv.add(mv)
            p = p.after(mv)
            prevPos.add(p)
        }
        if (prevMv.isNotEmpty()) {
            previewing = true
            prevIdx = 1
        }
        snapshotLocked()
    }

    fun stepPreviewJson(delta: Int): String = synchronized(lock) {
        if (previewing) prevIdx = (prevIdx + delta).coerceIn(0, prevPos.lastIndex)
        snapshotLocked()
    }

    fun endPreviewJson(): String = synchronized(lock) {
        previewing = false
        prevPos.clear(); prevMv.clear(); prevSan.clear(); prevIdx = 0
        snapshotLocked()
    }

    fun checkSafetyNetJson(prevFen: String, userUci: String): String {
        val before = Position.fromFen(prevFen) ?: return errJson("Bad FEN")
        val mv = before.findLegal(userUci) ?: return errJson("Illegal move")
        val after = before.after(mv)
        val threats = TacticsCoach.threatsAgainst(after, before.stm, 3)
        val warn = threats.isNotEmpty()
        return JSONObject()
            .put("ok", true)
            .put("unsafe", warn)
            .put("kind", if (threats.any { it.kind == "mate" }) "mate" else if (warn) "win" else "none")
            .put("maxGain", threats.maxOfOrNull { it.gain } ?: 0)
            .put("summary", threats.firstOrNull()?.let { "Opponent ${it.text}." } ?: "")
            .toString()
    }

    fun getThreatsAgainstJson(fen: String, victimColor: Int): String {
        val p = Position.fromFen(fen) ?: return errJson("Bad FEN")
        val th = TacticsCoach.threatsAgainst(p, victimColor, 4)
        val arr = JSONArray()
        th.forEach { t ->
            arr.put(
                JSONObject()
                    .put("uci", t.uci)
                    .put("from", t.from)
                    .put("to", t.to)
                    .put("kind", t.kind)
                    .put("gain", t.gain)
                    .put("san", t.san)
                    .put("text", t.text)
            )
        }
        return JSONObject()
            .put("ok", true)
            .put("kind", when {
                th.any { it.kind == "mate" } -> "mate"
                th.isNotEmpty() -> "win"
                else -> "none"
            })
            .put("victimColor", victimColor)
            .put("maxGain", th.maxOfOrNull { it.gain } ?: 0)
            .put("threats", arr)
            .toString()
    }

    fun requestOpponentMoveJson(sid: Int): String {
        cancelled = false
        val (pos, elo) = synchronized(lock) {
            if (sid != sessionId || mode != "play" || positions.last().stm == human || positions.last().status() != GameStatus.Ongoing) {
                return errJson("Not opponent's turn")
            }
            positions.last().copy() to oppElo
        }
        val mv = ChessEngine.pickOpponentMove(pos, elo, maxMs = 360L) { cancelled }
            ?: return errJson("No legal move")
        return synchronized(lock) {
            if (sid != sessionId) return@synchronized errJson("Stale session")
            val cur = positions.last()
            val legalMv = cur.findLegal(mv.uci()) ?: return@synchronized errJson("Illegal move")
            val next = cur.after(legalMv)
            moves.add(legalMv)
            positions.add(next)
            reviews.add(null)
            evalW.add(null)
            cursor = moves.size
            updateResultLocked()
            snapshotLocked()
        }
    }

    fun reviewPlyJson(sid: Int, ply: Int): String {
        cancelled = false
        val (before, mv, prevBook, lvl, d) = synchronized(lock) {
            if (sid != sessionId || ply !in moves.indices) return errJson("Invalid ply")
            Quint(positions[ply].copy(), moves[ply], OpeningBook.find(positions[ply]), level, depth)
        }
        val rv = TacticsCoach.reviewMove(ply, before, mv, lvl, prevBook, d)
        return synchronized(lock) {
            if (sid != sessionId) return@synchronized errJson("Stale session")
            while (reviews.size <= ply) reviews.add(null)
            reviews[ply] = rv
            while (evalW.size <= ply + 1) evalW.add(null)
            if (ply == 0 || evalW[ply] == null) evalW[ply] = rv.evalBeforeWhite
            evalW[ply + 1] = rv.evalAfterWhite
            snapshotLocked()
        }
    }

    fun runFullReviewJson(sid: Int): String {
        cancelled = false
        val total = synchronized(lock) {
            if (sid != sessionId) return errJson("Stale session")
            moves.size
        }
        if (total == 0) return snapshotJson()
        val results = ArrayList<MoveReview>(total)
        for (i in 0 until total) {
            if (cancelled) return errJson("Review cancelled")
            reviewProgressListener?.invoke(i + 1, total)
            val (before, mv, prevBook, lvl, d) = synchronized(lock) {
                if (sid != sessionId) return errJson("Stale session")
                Quint(positions[i].copy(), moves[i], OpeningBook.find(positions[i]), level, depth)
            }
            results.add(TacticsCoach.reviewMove(i, before, mv, lvl, prevBook, d))
        }
        return synchronized(lock) {
            if (sid != sessionId) return@synchronized errJson("Stale session")
            reviews.clear()
            reviews.addAll(results)
            // Update eval graph with exact searched scores from reviews
            for (i in results.indices) {
                val r = results[i]
                while (evalW.size <= i + 1) evalW.add(null)
                if (i == 0 || evalW[i] == null) evalW[i] = r.evalBeforeWhite
                evalW[i + 1] = r.evalAfterWhite
            }
            // Record player game stats if side is known & not excluded
            if (!excludedFromProgress && analyseAs in 0..1) {
                val sideRvs = results.filter { it.mover == analyseAs }
                if (sideRvs.isNotEmpty()) {
                    val acc = sideRvs.map { accForDrop(it.drop) }.average()
                    val mistakeThemes = sideRvs.filter { it.cls in listOf("Mistake", "Blunder") }.map { it.theme }
                    val phaseAcc = doubleArrayOf(
                        phaseAccuracy(sideRvs, 0),
                        phaseAccuracy(sideRvs, 1),
                        phaseAccuracy(sideRvs, 2),
                    )
                    progress.recordGame(
                        SavedGameStat(
                            ts = System.currentTimeMillis(),
                            white = whiteName.ifBlank { "White" },
                            black = blackName.ifBlank { "Black" },
                            result = resultStr,
                            opening = currentOpeningName(),
                            userColor = analyseAs,
                            accuracy = acc,
                            moves = (total + 1) / 2,
                        ),
                        mistakeThemes,
                        phaseAcc,
                    )
                }
            }
            snapshotLocked("Review complete")
        }
    }

    private fun accForDrop(drop: Double): Double = (100.0 - drop * 1.9).coerceIn(10.0, 100.0)

    private fun phaseAccuracy(list: List<MoveReview>, phase: Int): Double {
        val sub = list.filter { rv ->
            val npm = nonPawnMaterial(rv.before)
            when (phase) {
                0 -> rv.before.full <= 10
                1 -> rv.before.full > 10 && npm > 20
                else -> npm <= 20
            }
        }
        return if (sub.isEmpty()) -1.0 else sub.map { accForDrop(it.drop) }.average()
    }

    fun getHintJson(sid: Int): String {
        cancelled = false
        val pos = synchronized(lock) {
            if (sid != sessionId) return errJson("Stale session")
            if (hintPly != cursor) { hintLevel = 0; hintPly = cursor }
            hintLevel = (hintLevel + 1).coerceAtMost(3)
            shownPos().copy()
        }
        val lines = ChessEngine.analyze(pos, maxDepth = 3, multiPv = 1, timeLimitMs = 200L) { cancelled }
        val best = lines.firstOrNull() ?: return errJson("No moves")
        val san = pos.san(best.move)
        val idea = TacticsCoach.describeMoveIdea(pos, best.move)
        val pv = TacticsCoach.pvText(pos, best.pv, 5)
        synchronized(lock) { hintSq = best.move.from }
        return JSONObject()
            .put("ok", true)
            .put("level", hintLevel)
            .put("highlightSq", best.move.from)
            .put("san", if (hintLevel >= 2) san else "")
            .put("evalText", best.score.whitePov(pos.stm).fmt())
            .put("reason", if (hintLevel == 1) "Look at the highlighted piece — try to find a move that $idea." else "Consider $san — it $idea.")
            .put("line", if (hintLevel >= 3) pv else "")
            .toString()
    }

    fun analyzePositionJson(sid: Int): String {
        cancelled = false
        val pos = synchronized(lock) {
            if (sid != sessionId) return errJson("Stale session")
            shownPos().copy()
        }
        val lines = ChessEngine.analyze(pos, maxDepth = 3, multiPv = 3, timeLimitMs = 260L) { cancelled }
        val topScore = lines.firstOrNull()?.score?.whitePov(pos.stm) ?: Score(0)
        synchronized(lock) {
            if (sid == sessionId && cursor in positions.indices && !previewing) {
                while (evalW.size <= cursor) evalW.add(null)
                evalW[cursor] = topScore
            }
        }
        val arr = JSONArray()
        lines.forEach { ln ->
            arr.put(
                JSONObject()
                    .put("san", pos.san(ln.move))
                    .put("uci", ln.move.uci())
                    .put("evalText", ln.score.whitePov(pos.stm).fmt())
                    .put("pvText", TacticsCoach.pvText(pos, ln.pv, 5))
                    .put("idea", TacticsCoach.describeMoveIdea(pos, ln.move))
            )
        }
        val pWhite = JSONArray(TacticsCoach.attackedPieces(pos, WHITE).map { pieceOn(pos, it) })
        val pBlack = JSONArray(TacticsCoach.attackedPieces(pos, BLACK).map { pieceOn(pos, it) })
        return JSONObject()
            .put("ok", true)
            .put("evalText", topScore.fmt())
            .put("words", TacticsCoach.evalWords(topScore))
            .put("sideToMove", pos.stm)
            .put("pressureWhite", pWhite)
            .put("pressureBlack", pBlack)
            .put("lines", arr)
            .toString()
    }

    fun getThreatsJson(): String = synchronized(lock) {
        val pos = shownPos()
        val th = TacticsCoach.threatsAgainst(pos, pos.stm, 4)
        val html = if (th.isEmpty()) {
            "<p>No immediate tactical captures or mate threats against ${colorName(pos.stm)} right now.</p>"
        } else {
            "<p><b>Immediate threats:</b></p><ul>" + th.joinToString("") { "<li>Opponent ${it.text}.</li>" } + "</ul>"
        }
        JSONObject().put("ok", true).put("html", html).toString()
    }

    fun getSummaryJson(): String = synchronized(lock) {
        val reviewed = reviews.filterNotNull()
        if (reviewed.isEmpty()) return@synchronized JSONObject().put("ok", true).put("hasAnyReview", false).toString()
        val sides = JSONArray()
        for (c in 0..1) {
            val sr = reviewed.filter { it.mover == c }
            if (sr.isEmpty()) continue
            val counts = IntArray(9)
            val clsOrder = listOf("Brilliant", "Great", "Best", "Excellent", "Good", "Book", "Inaccuracy", "Mistake", "Blunder")
            sr.forEach { r ->
                val idx = clsOrder.indexOf(r.cls)
                if (idx >= 0) counts[idx]++
            }
            val acc = sr.map { accForDrop(it.drop) }.average()
            val avgLoss = sr.map { (it.drop * 5.0).roundToInt() }.average().roundToInt()
            val crit = JSONArray()
            sr.filter { it.cls in listOf("Blunder", "Mistake", "Brilliant") }.sortedByDescending { it.drop }.take(3).forEach { r ->
                crit.put(
                    JSONObject()
                        .put("ply", r.ply)
                        .put("label", TacticsCoach.moveLabel(r.ply, r.mover, r.san))
                        .put("cls", r.cls)
                        .put("color", TacticsCoach.clsHexColor(r.cls))
                        .put("colorName", colorName(r.mover))
                        .put("summary", r.summary)
                        .put("wpBest", r.wpBest.roundToInt())
                        .put("wpPlayed", r.wpPlayed.roundToInt())
                )
            }
            val advice = JSONArray()
            sr.map { it.theme }.filter { it.isNotEmpty() }.groupingBy { it }.eachCount()
                .entries.sortedByDescending { it.value }.take(3).forEach { (th, cnt) ->
                    advice.put(JSONObject().put("text", KnowledgeData.themeAdvice(th).ifEmpty { th }).put("count", cnt))
                }
            sides.put(
                JSONObject()
                    .put("color", c)
                    .put("playerName", if (c == WHITE) whiteName.ifBlank { "White" } else blackName.ifBlank { "Black" })
                    .put("accuracy", acc)
                    .put("avgCpLoss", avgLoss)
                    .put("counts", JSONArray(counts.toList()))
                    .put("openingAcc", phaseAccuracy(sr, 0))
                    .put("middlegameAcc", phaseAccuracy(sr, 1))
                    .put("endgameAcc", phaseAccuracy(sr, 2))
                    .put("critical", crit)
                    .put("advice", advice)
                    .put("drills", JSONArray())
            )
        }
        val turning = JSONArray()
        reviewed.sortedByDescending { it.drop }.take(3).forEach { r ->
            if (r.drop >= 8.0) {
                turning.put(
                    JSONObject()
                        .put("ply", r.ply)
                        .put("label", TacticsCoach.moveLabel(r.ply, r.mover, r.san))
                        .put("cls", r.cls)
                        .put("color", TacticsCoach.clsHexColor(r.cls))
                        .put("colorName", colorName(r.mover))
                        .put("summary", r.summary)
                        .put("wpBest", r.wpBest.roundToInt())
                        .put("wpPlayed", r.wpPlayed.roundToInt())
                )
            }
        }
        val story = JSONObject()
            .put("resultText", resultStr)
            .put("decisivePly", turning.optJSONObject(0)?.optInt("ply", -1) ?: -1)
            .put("decisiveLabel", turning.optJSONObject(0)?.optString("label", "") ?: "")
            .put("decisiveWinner", "")
            .put("turningPoints", turning)
            .put("missedChances", JSONArray())
        JSONObject()
            .put("ok", true)
            .put("hasAnyReview", true)
            .put("story", story)
            .put("sides", sides)
            .put("recommendations", progress.recommendationsJson())
            .toString()
    }

    fun loadPgnJson(id: String, title: String, pgnText: String, asSide: Int): String = synchronized(lock) {
        val parsed = parsePgn(pgnText).getOrElse { return@synchronized errJson(it.message ?: "Invalid PGN") }
        val w = parsed.tags["White"]?.ifBlank { null } ?: "White"
        val b = parsed.tags["Black"]?.ifBlank { null } ?: "Black"
        val label = title.ifBlank {
            if (parsed.moves.isEmpty() && parsed.tags.containsKey("FEN")) "Custom position"
            else "$w vs $b"
        }
        resetSessionLocked(parsed.start.fen(), id, label, "free", WHITE, asSide, oppElo, false, asSide !in 0..1)
        whiteName = w; blackName = b; eventName = parsed.tags["Event"] ?: ""
        resultStr = parsed.result
        flipped = (asSide == BLACK)
        var p = parsed.start.copy()
        for (mv in parsed.moves) {
            moves.add(mv)
            p = p.after(mv)
            positions.add(p)
            reviews.add(null)
            evalW.add(null)
        }
        cursor = moves.size
        updateResultLocked()
        val note = if (moves.isEmpty()) "Loaded position" else "Imported ${moves.size} plies"
        snapshotLocked(note)
    }

    fun loadFenJson(id: String, title: String, fen: String): String = synchronized(lock) {
        if (!resetSessionLocked(fen, id, title.ifBlank { "Custom position" }, "free", WHITE, -1, oppElo, false, true)) {
            return@synchronized errJson("Invalid FEN")
        }
        snapshotLocked()
    }

    fun exportPgnJson(annotated: Boolean): String = synchronized(lock) {
        val sb = StringBuilder()
        sb.append("[Event \"${eventName.ifBlank { "Chess Coach Game" }}\"]\n")
        sb.append("[White \"${whiteName.ifBlank { "White" }}\"]\n")
        sb.append("[Black \"${blackName.ifBlank { "Black" }}\"]\n")
        sb.append("[Result \"$resultStr\"]\n")
        if (startFen != START_FEN) sb.append("[FEN \"$startFen\"]\n")
        sb.append("\n")
        for (i in moves.indices) {
            val p = positions[i]
            if (p.stm == WHITE) sb.append("${p.full}. ")
            else if (i == 0) sb.append("${p.full}... ")
            sb.append(p.san(moves[i]))
            if (annotated) {
                val rv = reviews.getOrNull(i)
                if (rv != null) {
                    val sym = TacticsCoach.clsSymbol(rv.cls)
                    if (sym.isNotEmpty() && sym != "B" && sym != "★") sb.append(sym)
                    if (rv.summary.isNotEmpty()) sb.append(" {${rv.summary}}")
                }
            }
            sb.append(' ')
        }
        sb.append(resultStr)
        JSONObject().put("ok", true).put("pgn", sb.toString().trim()).toString()
    }

    fun getLessonsJson(): String = synchronized(lock) {
        val arr = JSONArray()
        LessonsData.ALL.forEach { l ->
            arr.put(
                JSONObject()
                    .put("id", l.id)
                    .put("title", l.title)
                    .put("blurb", l.blurb)
                    .put("level", l.level)
                    .put("pageCount", l.pages.size)
                    .put("done", l.id in progress.completedLessons)
            )
        }
        JSONObject().put("ok", true).put("lessons", arr).toString()
    }

    fun getLessonDetailJson(id: String): String = synchronized(lock) {
        val l = LessonsData.ALL.firstOrNull { it.id == id } ?: return@synchronized errJson("Lesson not found")
        val pages = JSONArray()
        l.pages.forEach { pg ->
            pages.put(
                JSONObject()
                    .put("kind", pg.kind)
                    .put("title", pg.title)
                    .put("body", pg.body)
                    .put("fen", pg.fen)
                    .put("demo", JSONArray(pg.demo))
                    .put("arrows", JSONArray(pg.arrows))
                    .put("marks", JSONArray(pg.marks))
                    .put("theme", pg.theme)
                    .put("count", pg.count)
            )
        }
        JSONObject()
            .put("ok", true)
            .put("id", l.id)
            .put("title", l.title)
            .put("blurb", l.blurb)
            .put("level", l.level)
            .put("done", l.id in progress.completedLessons)
            .put("pages", pages)
            .toString()
    }

    fun completeLessonJson(id: String): String = synchronized(lock) {
        progress.completedLessons.add(id)
        progress.save()
        JSONObject().put("ok", true).toString()
    }

    private fun themeLabel(id: String): String = when (id) {
        "any" -> "All tactics"
        "mate" -> "Checkmate"
        "mateIn1" -> "Mate in 1"
        "mateIn2" -> "Mate in 2"
        "hangingPiece" -> "Hanging piece"
        "fork" -> "Fork"
        "pin" -> "Pin"
        "discovered" -> "Discovered attack"
        "backRank" -> "Back rank"
        "smothered" -> "Smothered mate"
        "promotion" -> "Promotion"
        "endgame" -> "Endgame"
        "tactic" -> "Tactics"
        "doubleCheck" -> "Double check"
        else -> id.replaceFirstChar { it.uppercase() }
    }

    fun getPuzzleThemesJson(): String {
        val ids = linkedSetOf("any")
        PuzzlesData.ROWS.forEach { r ->
            r.themes.split(",").map { it.trim() }.filter { it.isNotEmpty() }.forEach { ids.add(it) }
        }
        val arr = JSONArray()
        ids.forEach { id -> arr.put(JSONObject().put("id", id).put("label", themeLabel(id))) }
        return JSONObject().put("ok", true).put("totalCount", PuzzlesData.ROWS.size).put("themes", arr).toString()
    }

    private fun puzzleToJson(r: PuzzleRow, fromGame: Boolean = false): JSONObject {
        val sol = r.solution.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val th = r.themes.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val pos = Position.fromFen(r.fen)
        val exp = ArrayList<String>()
        if (pos != null && sol.isNotEmpty()) {
            val mv = pos.findLegal(sol[0])
            if (mv != null) {
                exp.add("${pos.san(mv)} ${TacticsCoach.describeMoveIdea(pos, mv)}.")
            }
        }
        return JSONObject()
            .put("id", r.id)
            .put("fen", r.fen)
            .put("title", th.firstOrNull()?.let { themeLabel(it) } ?: "Tactic")
            .put("note", "Find the best move for ${if (pos?.stm == BLACK) "Black" else "White"}.")
            .put("rating", r.rating)
            .put("fromGame", fromGame)
            .put("sol", JSONArray(sol))
            .put("accepted", JSONArray(sol.firstOrNull()?.let { listOf(it) } ?: emptyList<String>()))
            .put("themes", JSONArray(th))
            .put("themeLabels", JSONArray(th.map { themeLabel(it) }))
            .put("explanation", JSONArray(exp))
    }

    fun pickPuzzleJson(theme: String, excludeId: String): String = synchronized(lock) {
        val pool = PuzzlesData.ROWS.filter { r ->
            (theme == "any" || theme.isBlank() || r.themes.split(",").map { it.trim() }.contains(theme)) &&
                r.id != excludeId
        }.ifEmpty { PuzzlesData.ROWS }
        val target = progress.puzzleRating
        val near = pool.filter { abs(it.rating - target) <= 350 }.ifEmpty { pool }
        val pick = near.filter { it.id !in progress.solvedPuzzles }.ifEmpty { near }.random()
        JSONObject().put("ok", true).put("puzzle", puzzleToJson(pick)).toString()
    }

    fun getMistakePuzzlesJson(): String = synchronized(lock) {
        val arr = JSONArray()
        reviews.filterNotNull()
            .filter { it.cls in listOf("Mistake", "Blunder") && !it.best.isNull() }
            .forEach { rv ->
                arr.put(
                    JSONObject()
                        .put("id", "game_${rv.ply}")
                        .put("fen", rv.before.fen())
                        .put("title", "Your mistake (${TacticsCoach.moveLabel(rv.ply, rv.mover, rv.san)})")
                        .put("note", "Find a stronger move than ${rv.san}.")
                        .put("rating", progress.puzzleRating)
                        .put("fromGame", true)
                        .put("sol", JSONArray(listOf(rv.best.uci())))
                        .put("accepted", JSONArray(listOf(rv.best.uci())))
                        .put("themes", JSONArray(listOf(rv.theme.ifEmpty { "tactic" })))
                        .put("themeLabels", JSONArray(listOf(KnowledgeData.themeTitle(rv.theme.ifEmpty { "missed_tactic" }))))
                        .put("explanation", JSONArray(rv.fix))
                )
            }
        JSONObject().put("ok", true).put("puzzles", arr).toString()
    }

    fun recordPuzzleResultJson(id: String, themes: Array<String>, solved: Boolean, rating: Int, hintsUsed: Int): String =
        synchronized(lock) {
            progress.recordPuzzle(id, themes.toList(), solved, rating, hintsUsed)
            JSONObject().put("ok", true).put("puzzleRating", progress.puzzleRating).put("streak", progress.streak).toString()
        }

    fun generateQuizJson(kind: String, count: Int): String {
        val n = count.coerceIn(1, 15)
        val out = ArrayList<QuizQ>()
        if (kind == "positions") {
            val shuffled = PuzzlesData.ROWS.shuffled()
            for (r in shuffled) {
                if (out.size >= n) break
                val pos = Position.fromFen(r.fen) ?: continue
                val sol = r.solution.trim().split(Regex("\\s+")).firstOrNull() ?: continue
                val bestMv = pos.findLegal(sol) ?: continue
                val bestSan = pos.san(bestMv)
                val wrong = pos.legal().filter { it != bestMv }.shuffled().take(3).map { pos.san(it) }
                if (wrong.size < 3) continue
                val opts = (wrong + bestSan).shuffled()
                val correct = opts.indexOf(bestSan)
                out.add(
                    QuizQ(
                        topic = "Tactics",
                        prompt = "What is the best move for ${if (pos.stm == WHITE) "White" else "Black"}?",
                        fen = r.fen,
                        options = opts,
                        correct = correct,
                        explain = "$bestSan ${TacticsCoach.describeMoveIdea(pos, bestMv)}.",
                        lesson = "i1-tactics2",
                        level = if (r.rating < 1000) 0 else 1,
                    )
                )
            }
        } else {
            val lvl = synchronized(lock) { level }
            val preferred = ConceptQuizData.QUESTIONS.filter { it.level <= lvl }.shuffled()
            val rest = ConceptQuizData.QUESTIONS.filter { it.level > lvl }.shuffled()
            out.addAll((preferred + rest).take(n))
        }
        val arr = JSONArray()
        out.forEach { q ->
            arr.put(
                JSONObject()
                    .put("topic", q.topic)
                    .put("prompt", q.prompt)
                    .put("fen", q.fen)
                    .put("options", JSONArray(q.options))
                    .put("correct", q.correct)
                    .put("explain", q.explain)
                    .put("lesson", q.lesson)
                    .put("level", q.level)
            )
        }
        return JSONObject().put("ok", true).put("questions", arr).toString()
    }

    fun recordQuizResultJson(kind: String, score: Int, total: Int): String = synchronized(lock) {
        progress.recordQuiz(score, total)
        JSONObject().put("ok", true).toString()
    }

    fun askNeedsEngine(question: String): Boolean = AskCoachEngine.needsEngine(question)

    fun askCoachJson(sid: Int, question: String): String {
        val (pos, lastRv, d) = synchronized(lock) {
            if (sid != sessionId) return errJson("Stale session")
            Triple(shownPos().copy(), reviews.getOrNull(cursor - 1), depth)
        }
        return AskCoachEngine.answer(question, pos, lastRv, progress, d).toString()
    }

    fun getProgressJson(): String = synchronized(lock) { progress.toJson().toString() }

    fun saveProgressJson(): String = synchronized(lock) {
        progress.save()
        JSONObject().put("ok", true).toString()
    }

    private fun errJson(msg: String): String =
        JSONObject().put("ok", false).put("error", msg).toString()

    private data class Quint<A, B, C, D, E>(val a: A, val b: B, val c: C, val d: D, val e: E)
}

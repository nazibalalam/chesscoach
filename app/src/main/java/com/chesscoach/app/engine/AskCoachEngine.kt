package com.chesscoach.app.engine

import org.json.JSONArray
import org.json.JSONObject

object AskCoachEngine {
    fun needsEngine(question: String): Boolean {
        val q = question.lowercase()
        val offline = listOf("what is", "teach me", "explain", "definition", "work on", "weakness", "progress", "checklist")
        if (offline.any { q.contains(it) }) return false
        return true
    }

    fun answer(
        question: String,
        pos: Position,
        lastReview: MoveReview?,
        progress: ProgressStore,
        depth: Int,
    ): JSONObject {
        val q = question.trim().lowercase()
        val arrows = JSONArray()
        var action = ""
        var arg = ""

        // 1. Glossary / concept questions ("what is a fork", "teach me about pins")
        val term = KnowledgeData.GLOSSARY.firstOrNull { g ->
            q.contains(g.title.lowercase()) || g.triggers.any { q.contains(it.trim()) }
        }
        if (term != null && (q.contains("what is") || q.contains("what are") || q.contains("teach") || q.contains("define") || q.contains("mean"))) {
            val html = "<p><b>${term.title}</b></p><p>${term.text}</p>"
            if (term.lesson.isNotEmpty()) {
                action = "lesson"
                arg = term.lesson
            }
            return wrap(html, action, arg, arrows)
        }

        // 2. Weaknesses / study plan
        if (q.contains("work on") || q.contains("improve") || q.contains("weakness") || q.contains("study")) {
            val top = progress.topWeaknesses().firstOrNull()
            val html = if (top != null) {
                val info = KnowledgeData.findTheme(top.first)
                action = "puzzle"
                arg = info?.puzzleTheme ?: "any"
                "<p>Your most frequent theme to sharpen is <b>${info?.title ?: top.first}</b> (${top.second}×).</p><p>${info?.advice ?: ""}</p>"
            } else {
                action = "puzzle"
                arg = "hangingPiece"
                "<p>Start with the <b>5-question blunder check</b> and solve 5 hanging-piece puzzles a day to build rock-solid habits.</p>"
            }
            return wrap(html, action, arg, arrows)
        }

        // 3. Why was my last move bad?
        if ((q.contains("last move") || q.contains("why was") || q.contains("mistake") || q.contains("blunder")) && lastReview != null) {
            val sb = StringBuilder()
            sb.append("<p><b>${lastReview.summary}</b></p>")
            lastReview.what.forEach { sb.append("<p>$it</p>") }
            lastReview.why.forEach { sb.append("<p>$it</p>") }
            lastReview.fix.forEach { sb.append("<p>$it</p>") }
            if (!lastReview.best.isNull()) arrows.put(lastReview.best.uci())
            return wrap(sb.toString(), action, arg, arrows)
        }

        // 4. Threats question
        if (q.contains("threat") || q.contains("attack") || q.contains("watch out") || q.contains("danger")) {
            val th = TacticsCoach.threatsAgainst(pos, pos.stm, 4)
            val html = if (th.isEmpty()) {
                "<p>No immediate tactical captures or mate threats against ${colorName(pos.stm)} right now.</p>"
            } else {
                th.forEach { if (it.uci.isNotEmpty()) arrows.put(it.uci) }
                val items = th.joinToString("") { "<li>Opponent ${it.text}.</li>" }
                "<p><b>Watch out for:</b></p><ul>$items</ul>"
            }
            return wrap(html, action, arg, arrows)
        }

        // 5. Evaluate a specific move ("is Nf3 good?")
        val moveMatch = Regex("""\bis\s+([a-hpnbrqkox0-9=+!?#-]{2,7})\b""", RegexOption.IGNORE_CASE).find(question)
        if (moveMatch != null) {
            val candSan = moveMatch.groupValues[1]
            val mv = pos.parseSan(candSan)
            if (mv != null) {
                val lines = ChessEngine.analyze(pos, maxDepth = if (depth >= 14) 3 else 2, multiPv = 4, timeLimitMs = 200L)
                val best = lines.firstOrNull()
                val after = pos.after(mv)
                val reply = ChessEngine.analyze(after, maxDepth = 2, multiPv = 1, timeLimitMs = 120L).firstOrNull()
                val mvScore = reply?.score?.neg() ?: Score(-ChessEngine.evaluate(after))
                val drop = if (best != null) (winPct(best.score) - winPct(mvScore)).coerceAtLeast(0.0) else 0.0
                arrows.put(mv.uci())
                val verdict = when {
                    best != null && mv == best.move -> "is the <b>best move</b> here!"
                    drop < 4.0 -> "looks <b>solid</b>."
                    drop < 10.0 -> "is a slight <b>inaccuracy</b>."
                    else -> "looks <b>risky</b> — it drops significant winning chances."
                }
                val bestNote = if (best != null && mv != best.move) " Consider <b>${pos.san(best.move)}</b> instead." else ""
                val idea = TacticsCoach.describeMoveIdea(pos, mv)
                return wrap("<p><b>${pos.san(mv)}</b> $verdict It $idea.$bestNote</p>", action, arg, arrows)
            }
        }

        // 6. Who is better / evaluation
        if (q.contains("who is better") || q.contains("eval") || q.contains("winning") || q.contains("score")) {
            val sc = ChessEngine.quickEvalWhite(pos)
            val mat = matDiff(pos, WHITE)
            val matNote = when {
                mat > 0 -> "White is up +$mat in material."
                mat < 0 -> "Black is up +${-mat} in material."
                else -> "Material is equal."
            }
            return wrap("<p><b>${TacticsCoach.evalWords(sc)}</b> (${sc.fmt()}).</p><p>$matNote</p>", action, arg, arrows)
        }

        // 7. Default: best move / plan
        val book = OpeningBook.find(pos)
        val lines = ChessEngine.analyze(pos, maxDepth = if (depth >= 14) 3 else 2, multiPv = 2, timeLimitMs = 200L)
        val best = lines.firstOrNull()
        val sb = StringBuilder()
        if (best != null) {
            val san = pos.san(best.move)
            arrows.put(best.move.uci())
            val pv = TacticsCoach.pvText(pos, best.pv, 5)
            sb.append("<p>Consider <b>$san</b> (${best.score.whitePov(pos.stm).fmt()}) — it ${TacticsCoach.describeMoveIdea(pos, best.move)}.</p>")
            if (pv.isNotEmpty()) sb.append("<p>Sample line: <i>$pv</i></p>")
        }
        if (book != null && book.name.isNotEmpty() && book.name != "Starting position") {
            val idea = OpeningBook.openingIdea(book.name)
            sb.append("<p><b>${book.name}</b>: ${if (idea.isNotEmpty()) idea else "focus on central control, development, and castling early."}</p>")
        } else {
            val th = TacticsCoach.threatsAgainst(pos, pos.stm, 2)
            if (th.isNotEmpty()) {
                sb.append("<p>First watch out: opponent ${th.first().text}.</p>")
            }
        }
        return wrap(sb.toString(), action, arg, arrows)
    }

    private fun wrap(html: String, action: String, arg: String, arrows: JSONArray): JSONObject =
        JSONObject()
            .put("ok", true)
            .put("html", html)
            .put("action", action)
            .put("arg", arg)
            .put("arrows", arrows)
}

package com.chesscoach.app.engine

import kotlin.math.abs
import kotlin.math.max

data class ThreatItem(
    val text: String,
    val from: Int = -1,
    val to: Int = -1,
    val san: String = "",
    val uci: String = "",
    val kind: String = "win", // "mate" or "win"
    val gain: Int = 0,
)

data class AltLine(
    val san: String,
    val score: Score,
    val pv: List<String>,
    val idea: String,
    val line: String,
)

data class MoveReview(
    val ply: Int,
    val mover: Int,
    val before: Position,
    val move: Move,
    val san: String,
    val cls: String,
    val theme: String,
    val isBest: Boolean,
    val confirmed: Boolean,
    val drop: Double,
    val wpBest: Double,
    val wpPlayed: Double,
    val best: Move,
    val bestSan: String,
    val bestPv: List<String>,
    val afterPv: List<String>,
    val summary: String,
    val special: String,
    val what: List<String>,
    val why: List<String>,
    val fix: List<String>,
    val idea: List<String>,
    val threatsBefore: List<String>,
    val threatsAfter: List<String>,
    val lesson: String,
    val think: String,
    val evalBeforePlain: String,
    val evalAfterPlain: String,
    val evalBeforeWhite: Score = Score(0),
    val evalAfterWhite: Score = Score(0),
    val openingName: String,
    val eco: String,
    val openingIdea: String,
    val book: Boolean,
    val leftBook: Boolean,
    val theoryMoves: List<String>,
    val terms: List<String>,
    val alts: List<AltLine>,
)

object TacticsCoach {
    fun clsSymbol(cls: String): String = when (cls) {
        "Brilliant" -> "!!"
        "Great" -> "!"
        "Best" -> "★"
        "Excellent" -> ""
        "Good" -> ""
        "Book" -> "B"
        "Inaccuracy" -> "?!"
        "Mistake" -> "?"
        "Blunder" -> "??"
        else -> ""
    }

    fun clsBadgeText(cls: String): String = when (cls) {
        "Brilliant" -> "!!"
        "Great" -> "!"
        "Book" -> "B"
        "Inaccuracy" -> "?!"
        "Mistake" -> "?"
        "Blunder" -> "??"
        else -> ""
    }

    fun clsHexColor(cls: String): String = when (cls) {
        "Brilliant" -> "#1BC5DE"
        "Great" -> "#4A90FF"
        "Best" -> "#43B860"
        "Excellent" -> "#87CF42"
        "Good" -> "#4BB8A6"
        "Book" -> "#D4A862"
        "Inaccuracy" -> "#F0BE28"
        "Mistake" -> "#F28320"
        "Blunder" -> "#EA4B42"
        else -> "#B3BCC7"
    }

    fun asIfToMove(p: Position, side: Int): Position = p.copy().apply {
        if (stm != side) { stm = side; ep = -1 }
    }

    fun loosePieces(p: Position, victim: Int): List<Int> {
        val out = ArrayList<Int>()
        val q = asIfToMove(p, 1 - victim)
        val ck = q.kingSq(victim)
        if (ck >= 0 && q.attacked(ck, 1 - victim)) return out
        for (m in q.legal()) {
            val ct = capturedType(q, m)
            if (ct == 0 || ct == KING) continue
            if (see(q, m) >= 1 && m.to !in out) out.add(m.to)
        }
        return out
    }

    fun attackedPieces(p: Position, color: Int): List<Int> {
        val out = ArrayList<Int>()
        for (sq in 0 until 64) {
            val pc = p.b[sq]
            if (pc == 0 || colorOf(pc) != color || typeOf(pc) == KING) continue
            if (p.attackersOf(sq, 1 - color).isNotEmpty()) out.add(sq)
        }
        return out
    }

    fun threatsAgainst(p: Position, victim: Int, maxCount: Int = 4): List<ThreatItem> {
        val q = asIfToMove(p, 1 - victim)
        val out = ArrayList<ThreatItem>()
        for (m in q.legal()) {
            val after = q.after(m)
            if (after.inCheck() && after.legal().isEmpty()) {
                val san = q.san(m)
                out.add(ThreatItem("threatens checkmate with $san", m.from, m.to, san, m.uci(), "mate", 100))
                continue
            }
            val ct = capturedType(q, m)
            if (ct != 0 && ct != KING) {
                val g = see(q, m)
                if (g >= 1) {
                    val san = q.san(m)
                    val target = pieceName(ct)
                    val msg = if (g >= pieceValue(ct)) {
                        "can win your $target on ${sqName(m.to)} ($san)"
                    } else {
                        "can win material on ${sqName(m.to)} ($san)"
                    }
                    out.add(ThreatItem(msg, m.from, m.to, san, m.uci(), "win", g))
                }
            }
        }
        return out
            .sortedWith(compareByDescending<ThreatItem> { it.kind == "mate" }.thenByDescending { it.gain })
            .distinctBy { it.to to it.kind }
            .take(maxCount)
    }

    fun isForkMove(p: Position, m: Move): Boolean {
        val mover = colorOf(p.b[m.from])
        val after = p.after(m)
        val pt = if (m.promo != 0) m.promo else typeOf(p.b[m.from])
        var valuableAttacked = 0
        for (sq in 0 until 64) {
            val pc = after.b[sq]
            if (pc == 0 || colorOf(pc) == mover) continue
            val t = typeOf(pc)
            if (t == PAWN) continue
            val atk = after.attackersOf(sq, mover)
            if (m.to in atk && (t == KING || pieceValue(t) > pieceValue(pt) || after.attackersOf(sq, 1 - mover).isEmpty())) {
                valuableAttacked++
            }
        }
        return valuableAttacked >= 2
    }

    /**
     * Returns the enemy piece square attacked with genuine tempo (forcing a response),
     * or -1 if the move does NOT gain a tempo. Avoids calling quiet/book moves "tempo".
     */
    fun tempoTarget(p: Position, m: Move): Int {
        val movedPc = p.b[m.from]
        if (movedPc == 0) return -1
        val mover = colorOf(movedPc)
        val pt = if (m.promo != 0) m.promo else typeOf(movedPc)
        val after = p.after(m)
        if (after.inCheck()) return -1 // checks handled separately
        // Ignore pure recaptures/captures unless attacking a bigger piece afterward
        var bestSq = -1
        var bestGain = 0
        for (sq in 0 until 64) {
            val pc = after.b[sq]
            if (pc == 0 || colorOf(pc) == mover) continue
            val t = typeOf(pc)
            if (t == KING || t == PAWN) continue
            // Did the moved piece newly attack this enemy piece?
            if (m.to !in after.attackersOf(sq, mover)) continue
            val valMoved = pieceValue(pt)
            val valTarget = pieceValue(t)
            val wasLoose = p.attackersOf(sq, mover).isNotEmpty() && p.attackersOf(sq, 1 - mover).isEmpty()
            val undefendedNow = after.attackersOf(sq, 1 - mover).isEmpty()
            val hitsHigher = valTarget > valMoved
            if (hitsHigher && valTarget > bestGain) {
                bestGain = valTarget
                bestSq = sq
            } else if (!wasLoose && undefendedNow && valTarget >= 3 && valTarget > bestGain) {
                // Only count as tempo if our moving piece itself isn't simply hanging
                if (see(after, Move(sq, m.to, 0)) < 1) {
                    bestGain = valTarget
                    bestSq = sq
                }
            }
        }
        return bestSq
    }

    fun evalBand(wp: Double): Int = when {
        wp >= 85.0 -> 3 // clearly winning
        wp >= 62.0 -> 2 // better
        wp >= 38.0 -> 1 // equal
        wp >= 15.0 -> 0 // worse
        else -> -1      // lost
    }

    fun evalWords(scoreWhite: Score): String {
        if (scoreWhite.isMate) {
            val side = if (scoreWhite.mate > 0) "White" else "Black"
            return "$side has forced mate in ${abs(scoreWhite.mate)}"
        }
        val cp = scoreWhite.cp
        return when {
            cp >= 450 -> "White is winning"
            cp >= 200 -> "White has a clear advantage"
            cp >= 85 -> "White is better"
            cp >= 40 -> "White is slightly better"
            cp <= -450 -> "Black is winning"
            cp <= -200 -> "Black has a clear advantage"
            cp <= -85 -> "Black is better"
            cp <= -40 -> "Black is slightly better"
            else -> "Roughly equal"
        }
    }

    private fun evalDeltaText(cpLoss: Int, best: Score, played: Score): String {
        if (best.mate > 0 && played.mate <= 0) return "gave up mate in ${best.mate}"
        if (played.mate < 0 && best.mate >= 0) return "allowed mate in ${abs(played.mate)}"
        if (best.isMate || played.isMate) return "shifted a mating position"
        val pawns = cpLoss / 100.0
        return if (pawns < 0.15) "almost no eval change"
        else "−%.2f pawns".format(pawns)
    }

    private fun comparisonPhrase(cpLoss: Int, drop: Double, best: Score, played: Score): String = when {
        played.mate < 0 && best.mate >= 0 -> "essential to avoid mate"
        best.mate > 0 && played.mate <= 0 -> "winning by forced mate"
        cpLoss >= 320 || drop >= 20.0 -> "decisively stronger"
        cpLoss >= 165 || drop >= 11.0 -> "much stronger"
        cpLoss >= 85 || drop >= 5.5 -> "clearly stronger"
        cpLoss >= 40 || drop >= 2.5 -> "slightly stronger"
        else -> "marginally sharper"
    }

    fun pvText(start: Position, pv: List<String>, maxPlies: Int = 6): String {
        val sb = StringBuilder()
        var p = start.copy()
        var n = 0
        for (u in pv) {
            if (n >= maxPlies) break
            val m = p.findLegal(u) ?: break
            if (p.stm == WHITE) sb.append(p.full).append(". ")
            else if (n == 0) sb.append(p.full).append("... ")
            sb.append(p.san(m)).append(' ')
            p = p.after(m)
            n++
        }
        return sb.toString().trim()
    }

    fun describeMoveIdea(p: Position, m: Move, nextLine: List<String> = emptyList()): String {
        val after = p.after(m)
        val t = typeOf(p.b[m.from])
        val cap = capturedType(p, m)
        val tSq = tempoTarget(p, m)
        val tempoText = if (tSq >= 0) "with tempo against the ${pieceName(typeOf(after.b[tSq]))} on ${sqName(tSq)}" else ""
        return when {
            after.inCheck() && after.legal().isEmpty() -> "delivers checkmate"
            isCastle(p, m) -> "tucks the king away and activates the rook"
            m.promo != 0 -> "promotes the pawn to a ${pieceName(m.promo)}"
            after.inCheck() && isForkMove(p, m) -> "gives check while forking a second target"
            isForkMove(p, m) -> "creates a double attack (fork)"
            cap != 0 && see(p, m) > 0 -> {
                if (tempoText.isNotEmpty()) "wins a ${pieceName(cap)} on ${sqName(m.to)} $tempoText"
                else "wins a ${pieceName(cap)} on ${sqName(m.to)}"
            }
            cap != 0 -> "captures the ${pieceName(cap)} on ${sqName(m.to)}"
            after.inCheck() -> "gives check with tempo, forcing a response"
            (t == KNIGHT || t == BISHOP) && rankOf(m.from) == (if (p.stm == WHITE) 0 else 7) -> {
                if (tempoText.isNotEmpty()) "develops the ${pieceName(t)} $tempoText"
                else "develops the ${pieceName(t)} toward the centre"
            }
            tSq >= 0 -> "attacks the ${pieceName(typeOf(after.b[tSq]))} on ${sqName(tSq)} with tempo"
            t == PAWN && fileOf(m.to) in 3..4 && rankOf(m.to) in 3..4 -> "fights for central space"
            t == PAWN && (fileOf(m.to) in 2..5) -> "supports the centre and opens lines"
            t == ROOK && fileOf(m.to) in 3..4 -> "places the rook on a central file"
            else -> "improves piece coordination"
        }
    }

    fun moveLabel(ply: Int, mover: Int, san: String): String {
        val full = ply / 2 + 1
        return if (mover == WHITE) "$full. $san" else "$full... $san"
    }

    fun detectTheme(
        before: Position,
        after: Position,
        played: Move,
        best: Move,
        cls: String,
        scoreBefore: Score,
        scoreAfter: Score,
    ): String {
        val mover = before.stm
        if (scoreBefore.mate > 0 && scoreAfter.mate <= 0) return "missed_mate"
        if (scoreAfter.mate < 0 && scoreBefore.mate >= 0) return "allowed_mate"
        val looseAfter = loosePieces(after, mover)
        if (looseAfter.isNotEmpty() && cls in listOf("Inaccuracy", "Mistake", "Blunder")) {
            return if (played.to in looseAfter) "hung_piece" else "ignored_threat"
        }
        val cap = capturedType(before, played)
        if (cap != 0 && see(before, played) < 0) return "bad_trade"
        if (isForkMove(before, best)) return "missed_tactic"
        val npm = nonPawnMaterial(before)
        if (npm <= 22) return "endgame"
        if (before.full <= 10) return "opening"
        if (scoreBefore.toCpClamped() >= 300 && cls in listOf("Mistake", "Blunder")) return "conversion"
        if (before.inCheck() || after.inCheck()) return "king_safety"
        return if (cls == "Inaccuracy") "positional" else "allowed_tactic"
    }

    fun reviewMove(
        ply: Int,
        before: Position,
        played: Move,
        level: Int,
        prevBook: BookEntry?,
        depth: Int,
    ): MoveReview {
        val mover = before.stm
        val san = before.san(played)
        val after = before.after(played)
        val postBook = OpeningBook.find(after)
        val isBookMove = postBook != null && postBook.ply > 0
        val leftBook = (prevBook != null && prevBook.ply > 0 && prevBook.next.isNotEmpty() && !isBookMove)
        val theoryMoves = if (prevBook != null && prevBook.next.isNotEmpty()) prevBook.next.take(4) else emptyList()
        val openingEntry = postBook ?: prevBook
        val openingName = openingEntry?.name?.takeIf { it != "Starting position" } ?: ""
        val eco = openingEntry?.eco ?: ""
        val openingIdea = OpeningBook.openingIdea(openingName)

        // Compare top moves and played move with guaranteed searched evaluation
        val searchDepth = if (depth >= 12) 3 else 2
        val analyzeMs = if (depth >= 16) 650L else if (depth >= 12) 480L else 360L
        val lines = ChessEngine.analyze(before, maxDepth = searchDepth, multiPv = 4, timeLimitMs = analyzeMs)
        val bestLine = lines.firstOrNull() ?: EngineLine(played, Score(0), listOf(played.uci()))
        val bestMove = bestLine.move
        val bestSan = before.san(bestMove)
        val bestScore = bestLine.score
        val wpBest = winPct(bestScore)

        val afterStatus = after.status()
        val playedLine = lines.firstOrNull { it.move == played }
        val replyLine = if (playedLine == null && afterStatus == GameStatus.Ongoing) {
            ChessEngine.analyze(
                after,
                maxDepth = 2,
                multiPv = 1,
                timeLimitMs = max(320L, analyzeMs * 3 / 4),
            ).firstOrNull()
        } else null
        val playedScore = when (afterStatus) {
            GameStatus.Checkmate -> Score(cp = 0, mate = 1)
            GameStatus.Stalemate, GameStatus.FiftyMove, GameStatus.Insufficient -> Score(0, 0)
            else -> playedLine?.score
                ?: replyLine?.score?.neg()
                ?: Score(-ChessEngine.evaluate(after))
        }
        val afterPv = playedLine?.pv
            ?: if (replyLine != null) listOf(played.uci()) + replyLine.pv else listOf(played.uci())
        val oppReplyMove = afterPv.getOrNull(1)?.let { after.findLegal(it) }
        val oppReplySan = oppReplyMove?.let { after.san(it) } ?: ""

        val wpPlayed = winPct(playedScore)
        val drop = max(0.0, wpBest - wpPlayed)
        val cpLoss = (bestScore.toCpClamped() - playedScore.toCpClamped()).coerceAtLeast(0)
        val isBest = played == bestMove || (drop < 1.0 && cpLoss < 20 && bestScore.mate == playedScore.mate)
        val allowsMate = playedScore.mate < 0 && bestScore.mate >= 0
        val missesMate = bestScore.mate > 0 && playedScore.mate <= 0

        val runnerUpWp = if (lines.size > 1) winPct(lines[1].score) else wpBest
        val isSac = capturedType(before, played) == 0 && see(before, played) <= -2
        val onlyMove = lines.size >= 2 && bestMove == played && (wpBest - runnerUpWp) >= 20.0 &&
            (evalBand(wpBest) - evalBand(runnerUpWp)) >= 2

        val cls = when {
            isBookMove -> "Book"
            allowsMate -> "Blunder"
            missesMate -> if (playedScore.toCpClamped() >= 300) "Mistake" else "Blunder"
            isBest && isSac && wpBest >= 48.0 -> "Brilliant"
            onlyMove && wpBest >= 45.0 && before.legal().size > 2 -> "Great"
            isBest -> "Best"
            drop < 2.5 && cpLoss < 40 -> "Excellent"
            drop < 5.5 && cpLoss < 85 -> "Good"
            drop < 11.0 && cpLoss < 165 -> "Inaccuracy"
            drop < 20.0 && cpLoss < 320 -> if (playedScore.toCpClamped() >= 500) "Inaccuracy" else "Mistake"
            else -> if (playedScore.toCpClamped() >= 600) "Mistake" else "Blunder"
        }

        val theme = if (cls in listOf("Inaccuracy", "Mistake", "Blunder")) {
            detectTheme(before, after, played, bestMove, cls, bestScore, playedScore)
        } else ""

        val threatsBefore = threatsAgainst(before, mover, 3).map { "Opponent ${it.text}." }
        val threatsAfter = threatsAgainst(after, mover, 3).map { "Opponent ${it.text}." }
        val capPlayed = capturedType(before, played)
        val moveIdeaStr = describeMoveIdea(before, played)
        val bestIdeaStr = describeMoveIdea(before, bestMove)
        val evalBeforeWhite = bestScore.whitePov(mover)
        val evalAfterWhite = playedScore.whitePov(mover)
        val bestEvalFmt = evalBeforeWhite.fmt()
        val playedEvalFmt = evalAfterWhite.fmt()
        val deltaFmt = evalDeltaText(cpLoss, bestScore, playedScore)
        val comp = comparisonPhrase(cpLoss, drop, bestScore, playedScore)

        val what = mutableListOf<String>()
        val why = mutableListOf<String>()
        val fix = mutableListOf<String>()
        val idea = mutableListOf<String>()

        val label = moveLabel(ply, mover, san)
        val summary: String
        val special: String

        when (cls) {
            "Book" -> {
                summary = if (openingName.isNotEmpty()) "$label — $openingName${if (eco.isNotEmpty()) " ($eco)" else ""}."
                    else "$label follows opening theory."
                special = if (tempoTarget(before, played) >= 0) {
                    "Opening theory · gains a tempo."
                } else {
                    "Opening theory."
                }
                idea.add("It $moveIdeaStr.")
                if (openingIdea.isNotEmpty()) idea.add(openingIdea)
            }
            "Brilliant" -> {
                summary = "$label is a brilliant sacrifice ($playedEvalFmt)!"
                special = "Gives up material for a concrete tactical advantage."
                what.add("${colorName(mover)} sacrifices material with $san.")
                idea.add("It $moveIdeaStr.")
            }
            "Great" -> {
                summary = "$label is the only move that keeps the advantage ($playedEvalFmt)."
                special = "Every alternative loses significant ground."
                what.add("Engine finds $san as clearly the top choice here.")
                idea.add("It $moveIdeaStr.")
            }
            "Best" -> {
                summary = "$label is the engine's top move ($playedEvalFmt)."
                special = ""
                idea.add("It $moveIdeaStr.")
            }
            "Excellent" -> {
                summary = "$label is virtually as good as the top move ($playedEvalFmt)."
                special = ""
                idea.add("It $moveIdeaStr.")
                if (played != bestMove && level >= 1) {
                    fix.add("$bestSan ($bestEvalFmt) is $comp — it $bestIdeaStr.")
                }
            }
            "Good" -> {
                summary = "$label is playable, though $bestSan is $comp ($bestEvalFmt vs $playedEvalFmt)."
                special = ""
                idea.add("It $moveIdeaStr.")
                if (played != bestMove && cpLoss >= 35) {
                    fix.add("$bestSan ($bestEvalFmt, $deltaFmt) $bestIdeaStr.")
                }
            }
            "Inaccuracy" -> {
                summary = "$label is an inaccuracy ($bestEvalFmt → $playedEvalFmt)."
                special = if (leftBook && theoryMoves.isNotEmpty()) {
                    "Leaves book theory (main line: ${theoryMoves.joinToString(", ")})."
                } else ""
                what.add("Eval shifts from $bestEvalFmt to $playedEvalFmt ($deltaFmt; win chance ${wpBest.toInt()}% → ${wpPlayed.toInt()}%).")
                if (oppReplySan.isNotEmpty()) {
                    why.add("Best reply is $oppReplySan, which challenges your position.")
                } else if (threatsAfter.isNotEmpty()) {
                    why.add(threatsAfter.first())
                } else {
                    why.add("Concedes a measurable edge compared with the top move.")
                }
                if (played != bestMove) {
                    fix.add("$bestSan ($bestEvalFmt) was $comp — it $bestIdeaStr.")
                    val lineStr = pvText(before, bestLine.pv, 5)
                    if (lineStr.isNotEmpty() && level >= 1) fix.add("Line: $lineStr")
                }
            }
            else -> {
                summary = when {
                    allowsMate -> "$label is a blunder — allows forced checkmate in ${abs(playedScore.mate)}!"
                    missesMate -> "$label misses forced checkmate in ${bestScore.mate} ($bestEvalFmt → $playedEvalFmt)."
                    cls == "Blunder" -> "$label is a serious blunder ($bestEvalFmt → $playedEvalFmt)."
                    else -> "$label is a mistake ($bestEvalFmt → $playedEvalFmt)."
                }
                special = if (leftBook && theoryMoves.isNotEmpty()) {
                    "Leaves book theory (main line: ${theoryMoves.joinToString(", ")})."
                } else ""
                what.add("Eval drops from $bestEvalFmt to $playedEvalFmt ($deltaFmt; win chance ${wpBest.toInt()}% → ${wpPlayed.toInt()}%).")
                when {
                    allowsMate && oppReplySan.isNotEmpty() ->
                        why.add("Opponent plays $oppReplySan, starting a forced mating attack.")
                    missesMate ->
                        why.add("$bestSan led to a forced mate in ${bestScore.mate}.")
                    capPlayed != 0 && see(before, played) < 0 ->
                        why.add("Capturing on ${sqName(played.to)} loses material after recaptures.")
                    oppReplySan.isNotEmpty() && threatsAfter.isNotEmpty() ->
                        why.add("${threatsAfter.first()} Best refutation: $oppReplySan.")
                    threatsAfter.isNotEmpty() ->
                        why.add(threatsAfter.first())
                    oppReplySan.isNotEmpty() ->
                        why.add("After $oppReplySan, the opponent takes control of the position.")
                    else ->
                        why.add("It loses substantial value relative to $bestSan.")
                }
                if (played != bestMove) {
                    fix.add("Play $bestSan ($bestEvalFmt) — it was $comp and $bestIdeaStr.")
                    val lineStr = pvText(before, bestLine.pv, 5)
                    if (lineStr.isNotEmpty() && level >= 1) fix.add("Line: $lineStr")
                }
                idea.add("Before committing, check opponent checks, captures, and forcing replies.")
            }
        }

        val termLines = what + why + fix + idea + listOf(special, summary)
        val terms = KnowledgeData.termsIn(termLines)
        val alts = lines.filter { it.move != played }.take(3).map { ln ->
            AltLine(
                san = before.san(ln.move),
                score = ln.score,
                pv = ln.pv,
                idea = describeMoveIdea(before, ln.move, ln.pv),
                line = pvText(before, ln.pv, 5),
            )
        }
        val lessonText = if (theme.isNotEmpty()) KnowledgeData.lessonFor(theme) else ""
        val think = if (theme.isNotEmpty()) KnowledgeData.thinkPrompt(theme) else ""

        return MoveReview(
            ply = ply,
            mover = mover,
            before = before,
            move = played,
            san = san,
            cls = cls,
            theme = theme,
            isBest = isBest,
            confirmed = true,
            drop = drop,
            wpBest = wpBest,
            wpPlayed = wpPlayed,
            best = bestMove,
            bestSan = bestSan,
            bestPv = bestLine.pv,
            afterPv = afterPv,
            summary = summary,
            special = special,
            what = what,
            why = why,
            fix = fix,
            idea = idea,
            threatsBefore = threatsBefore,
            threatsAfter = threatsAfter,
            lesson = lessonText,
            think = think,
            evalBeforePlain = if (level == 0) evalWords(evalBeforeWhite) else "${evalWords(evalBeforeWhite)} ($bestEvalFmt)",
            evalAfterPlain = if (level == 0) evalWords(evalAfterWhite) else "${evalWords(evalAfterWhite)} ($playedEvalFmt)",
            evalBeforeWhite = evalBeforeWhite,
            evalAfterWhite = evalAfterWhite,
            openingName = openingName,
            eco = eco,
            openingIdea = openingIdea,
            book = isBookMove,
            leftBook = leftBook,
            theoryMoves = theoryMoves,
            terms = terms,
            alts = alts,
        )
    }
}

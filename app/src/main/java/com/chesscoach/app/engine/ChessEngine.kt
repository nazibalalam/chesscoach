package com.chesscoach.app.engine

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.random.Random

data class Score(val cp: Int = 0, val mate: Int = 0) {
    val isMate: Boolean get() = mate != 0
    fun neg(): Score = Score(-cp, -mate)
    fun whitePov(stm: Int): Score = if (stm == WHITE) this else neg()
    fun toCpClamped(): Int = when {
        mate > 0 -> 10000 - mate * 100
        mate < 0 -> -10000 - mate * 100
        else -> cp
    }
    fun fmt(): String = when {
        mate > 0 -> "#$mate"
        mate < 0 -> "#$mate"
        else -> {
            val p = cp / 100.0
            if (p >= 0) "+%.2f".format(p) else "%.2f".format(p)
        }
    }
}

fun winPct(s: Score): Double {
    if (s.isMate) return if (s.mate > 0) 100.0 else 0.0
    val clamped = s.cp.coerceIn(-4000, 4000)
    return 100.0 / (1.0 + exp(-0.00368208 * clamped))
}

data class EngineLine(
    val move: Move,
    val score: Score,
    val pv: List<String>,
)

/**
 * Embedded pure-Kotlin Alpha-Beta + Quiescence + PST tactical chess engine.
 * Runs fully offline inside the app with zero NDK/Stockfish binary dependency.
 */
object ChessEngine {
    private val MAT_CP = intArrayOf(0, 100, 320, 330, 500, 900, 20000)

    // Piece-square tables from White's perspective (rank 8 at index 0, rank 1 at index 56)
    private val PST_PAWN = intArrayOf(
         0,  0,  0,  0,  0,  0,  0,  0,
        50, 50, 50, 50, 50, 50, 50, 50,
        10, 10, 20, 30, 30, 20, 10, 10,
         5,  5, 10, 27, 27, 10,  5,  5,
         0,  0,  0, 24, 24,  0,  0,  0,
         5, -5,-10,  0,  0,-10, -5,  5,
         5, 10, 10,-20,-20, 10, 10,  5,
         0,  0,  0,  0,  0,  0,  0,  0
    )
    private val PST_KNIGHT = intArrayOf(
        -50,-40,-30,-30,-30,-30,-40,-50,
        -40,-20,  0,  0,  0,  0,-20,-40,
        -30,  0, 12, 16, 16, 12,  0,-30,
        -30,  5, 16, 22, 22, 16,  5,-30,
        -30,  0, 16, 22, 22, 16,  0,-30,
        -30,  5, 12, 16, 16, 12,  5,-30,
        -40,-20,  0,  5,  5,  0,-20,-40,
        -50,-40,-30,-30,-30,-30,-40,-50
    )
    private val PST_BISHOP = intArrayOf(
        -20,-10,-10,-10,-10,-10,-10,-20,
        -10,  0,  0,  0,  0,  0,  0,-10,
        -10,  0,  8, 12, 12,  8,  0,-10,
        -10,  6,  6, 12, 12,  6,  6,-10,
        -10,  0, 10, 12, 12, 10,  0,-10,
        -10, 10, 10, 10, 10, 10, 10,-10,
        -10,  6,  0,  0,  0,  0,  6,-10,
        -20,-10,-10,-10,-10,-10,-10,-20
    )
    private val PST_ROOK = intArrayOf(
          0,  0,  0,  0,  0,  0,  0,  0,
          6, 12, 12, 12, 12, 12, 12,  6,
         -5,  0,  0,  0,  0,  0,  0, -5,
         -5,  0,  0,  0,  0,  0,  0, -5,
         -5,  0,  0,  0,  0,  0,  0, -5,
         -5,  0,  0,  0,  0,  0,  0, -5,
         -5,  0,  0,  0,  0,  0,  0, -5,
          0,  0,  0,  6,  6,  0,  0,  0
    )
    private val PST_QUEEN = intArrayOf(
        -20,-10,-10, -5, -5,-10,-10,-20,
        -10,  0,  0,  0,  0,  0,  0,-10,
        -10,  0,  5,  5,  5,  5,  0,-10,
         -5,  0,  5,  5,  5,  5,  0, -5,
          0,  0,  5,  5,  5,  5,  0, -5,
        -10,  5,  5,  5,  5,  5,  0,-10,
        -10,  0,  5,  0,  0,  0,  0,-10,
        -20,-10,-10, -5, -5,-10,-10,-20
    )
    private val PST_KING_MID = intArrayOf(
        -30,-40,-40,-50,-50,-40,-40,-30,
        -30,-40,-40,-50,-50,-40,-40,-30,
        -30,-40,-40,-50,-50,-40,-40,-30,
        -30,-40,-40,-50,-50,-40,-40,-30,
        -20,-30,-30,-40,-40,-30,-30,-20,
        -10,-20,-20,-20,-20,-20,-20,-10,
         20, 20,  0,  0,  0,  0, 20, 20,
         20, 32, 10,  0,  0, 10, 32, 20
    )
    private val PST_KING_END = intArrayOf(
        -50,-40,-30,-20,-20,-30,-40,-50,
        -30,-20,-10,  0,  0,-10,-20,-30,
        -30,-10, 20, 30, 30, 20,-10,-30,
        -30,-10, 30, 40, 40, 30,-10,-30,
        -30,-10, 30, 40, 40, 30,-10,-30,
        -30,-10, 20, 30, 30, 20,-10,-30,
        -30,-30,  0,  0,  0,  0,-30,-30,
        -50,-30,-30,-30,-30,-30,-30,-50
    )

    private const val INF = 30000
    private const val MATE_SCORE = 29000

    fun evaluate(pos: Position): Int {
        var score = 0
        var wBishops = 0
        var bBishops = 0
        val npm = nonPawnMaterial(pos)
        val isEndgame = npm <= 26
        for (sq in 0 until 64) {
            val pc = pos.b[sq]
            if (pc == 0) continue
            val t = typeOf(pc)
            val isW = pc > 0
            val r = rankOf(sq)
            val f = fileOf(sq)
            val pstIdx = if (isW) (7 - r) * 8 + f else r * 8 + f
            val pst = when (t) {
                PAWN -> PST_PAWN[pstIdx]
                KNIGHT -> PST_KNIGHT[pstIdx]
                BISHOP -> {
                    if (isW) wBishops++ else bBishops++
                    PST_BISHOP[pstIdx]
                }
                ROOK -> PST_ROOK[pstIdx]
                QUEEN -> PST_QUEEN[pstIdx]
                KING -> if (isEndgame) PST_KING_END[pstIdx] else PST_KING_MID[pstIdx]
                else -> 0
            }
            val v = MAT_CP[t] + pst
            score += if (isW) v else -v
        }
        if (wBishops >= 2) score += 28
        if (bBishops >= 2) score -= 28
        return if (pos.stm == WHITE) score else -score
    }

    private fun scoreMoveOrder(p: Position, m: Move): Int {
        val cap = capturedType(p, m)
        var s = 0
        if (cap != 0) s += 1000 + MAT_CP[cap] * 10 - MAT_CP[typeOf(p.b[m.from])]
        if (m.promo != 0) s += 900 + MAT_CP[m.promo]
        if (isCastle(p, m)) s += 80
        // Slight central preference
        val toF = fileOf(m.to)
        val toR = rankOf(m.to)
        if (toF in 2..5 && toR in 2..5) s += 15
        return s
    }

    private fun toScore(raw: Int): Score {
        return when {
            raw > MATE_SCORE - 200 -> {
                val plies = MATE_SCORE - raw
                Score(cp = 0, mate = max(1, (plies + 1) / 2))
            }
            raw < -MATE_SCORE + 200 -> {
                val plies = MATE_SCORE + raw
                Score(cp = 0, mate = -max(1, (plies + 1) / 2))
            }
            else -> Score(cp = raw, mate = 0)
        }
    }

    private class SearchCtx(val deadlineMs: Long, val cancelCheck: () -> Boolean) {
        var nodes = 0
        var aborted = false
        var allowTimeout = true
        fun shouldStop(): Boolean {
            if (aborted) return true
            if ((++nodes and 1023) == 0) {
                if (cancelCheck() || (allowTimeout && System.currentTimeMillis() >= deadlineMs)) {
                    aborted = true
                    return true
                }
            }
            return false
        }
    }

    private fun quiesce(pos: Position, alphaIn: Int, beta: Int, ply: Int, ctx: SearchCtx): Int {
        if (ctx.shouldStop()) return 0
        val inCheck = pos.inCheck()
        var alpha = alphaIn
        if (!inCheck) {
            val stand = evaluate(pos)
            if (stand >= beta) return beta
            if (stand > alpha) alpha = stand
            if (ply >= 8) return stand
        } else if (ply >= 10) {
            return if (pos.legal().isEmpty()) -MATE_SCORE + ply else evaluate(pos)
        }

        val moves = pos.legal()
        if (moves.isEmpty()) return if (inCheck) -MATE_SCORE + ply else 0

        val candidates = if (inCheck) {
            moves.sortedByDescending { scoreMoveOrder(pos, it) }
        } else {
            moves.filter { capturedType(pos, it) != 0 || it.promo != 0 }
                .sortedByDescending { scoreMoveOrder(pos, it) }
        }
        for (m in candidates) {
            if (!inCheck && m.promo == 0 && see(pos, m) < 0) continue
            val v = -quiesce(pos.after(m), -beta, -alpha, ply + 1, ctx)
            if (ctx.aborted) return 0
            if (v >= beta) return beta
            if (v > alpha) alpha = v
        }
        return alpha
    }

    private fun negamax(
        pos: Position,
        depth: Int,
        alphaIn: Int,
        beta: Int,
        ply: Int,
        pvOut: MutableList<String>,
        ctx: SearchCtx,
    ): Int {
        if (ctx.shouldStop()) return 0
        if (depth <= 0) {
            pvOut.clear()
            return quiesce(pos, alphaIn, beta, ply, ctx)
        }
        if (pos.half >= 100 || pos.insufficient()) {
            pvOut.clear()
            return 0
        }
        val moves = pos.legal()
        if (moves.isEmpty()) {
            pvOut.clear()
            return if (pos.inCheck()) -MATE_SCORE + ply else 0
        }
        val ordered = moves.sortedByDescending { scoreMoveOrder(pos, it) }
        var alpha = alphaIn
        var best = -INF
        var bestPv = emptyList<String>()
        val childPv = ArrayList<String>(6)
        for (m in ordered) {
            val next = pos.after(m)
            val ext = if (next.inCheck() && ply < 3) 1 else 0
            childPv.clear()
            val v = -negamax(next, depth - 1 + ext, -beta, -alpha, ply + 1, childPv, ctx)
            if (ctx.aborted) return 0
            if (v > best) {
                best = v
                bestPv = listOf(m.uci()) + childPv
            }
            if (v > alpha) alpha = v
            if (alpha >= beta) break
        }
        pvOut.clear()
        pvOut.addAll(bestPv)
        return best
    }

    fun analyze(
        pos: Position,
        maxDepth: Int = 3,
        multiPv: Int = 3,
        timeLimitMs: Long = 220L,
        cancelCheck: () -> Boolean = { false },
    ): List<EngineLine> {
        val legal = pos.legal()
        if (legal.isEmpty()) return emptyList()
        var ordered = legal.sortedByDescending { scoreMoveOrder(pos, it) }
        val ctx = SearchCtx(System.currentTimeMillis() + timeLimitMs.coerceIn(80L, 1500L), cancelCheck)
        val effDepth = maxDepth.coerceIn(1, 3)
        val k = multiPv.coerceIn(1, ordered.size)

        var lastGood: List<EngineLine> = emptyList()

        for (d in 1..effDepth) {
            // Always finish depth 1 (with full check-aware quiescence) unless explicitly cancelled,
            // so we never return misleading 0-ply static material+PST scores after a blunder.
            ctx.allowTimeout = d >= 2
            val scored = ArrayList<Pair<Int, EngineLine>>(ordered.size)
            var threshold = -INF
            for (idx in ordered.indices) {
                val m = ordered[idx]
                val childPv = ArrayList<String>(6)
                val alpha = if (idx >= k && threshold > -INF) threshold - 1 else -INF
                val v = -negamax(pos.after(m), d - 1, -INF, -alpha, 1, childPv, ctx)
                if (ctx.aborted) {
                    if (lastGood.isNotEmpty()) return lastGood
                    return emptyList()
                }
                val line = EngineLine(m, toScore(v), listOf(m.uci()) + childPv)
                scored.add(v to line)
                if (scored.size >= k) {
                    if (scored.size == k) {
                        scored.sortByDescending { it.first }
                    } else if (v > threshold) {
                        scored.sortByDescending { it.first }
                    }
                    threshold = scored[k - 1].first
                }
            }
            scored.sortByDescending { it.first }
            lastGood = scored.take(k).map { it.second }
            ordered = scored.map { it.second.move }
            if (d >= 2 && System.currentTimeMillis() >= ctx.deadlineMs) break
        }
        return lastGood
    }

    fun pickOpponentMove(pos: Position, elo: Int, maxMs: Long = 350L, cancelCheck: () -> Boolean = { false }): Move? {
        val legal = pos.legal()
        if (legal.isEmpty()) return null
        if (legal.size == 1) return legal[0]

        // Prefer opening book moves early for natural human-like play
        val bookEntry = OpeningBook.find(pos)
        if (bookEntry != null && bookEntry.next.isNotEmpty() && pos.full <= 7) {
            val bookMoves = bookEntry.next.mapNotNull { pos.parseSan(it) }
            if (bookMoves.isNotEmpty() && Random.nextDouble() < (if (elo >= 1200) 0.8 else 0.5)) {
                return bookMoves.random()
            }
        }

        val depth = when {
            elo < 900 -> 1
            elo < 1500 -> 2
            else -> 3
        }
        val lines = analyze(pos, maxDepth = depth, multiPv = 4, timeLimitMs = maxMs, cancelCheck = cancelCheck)
        if (lines.isEmpty()) return legal.random()

        // Smooth strength scaling based on target Elo
        val best = lines[0]
        if (best.score.mate == 1) return best.move
        val mistakeProb = when {
            elo <= 700 -> 0.45
            elo <= 1000 -> 0.30
            elo <= 1300 -> 0.16
            elo <= 1600 -> 0.08
            else -> 0.02
        }
        if (lines.size > 1 && Random.nextDouble() < mistakeProb) {
            val maxLoss = when {
                elo <= 700 -> 450
                elo <= 1000 -> 260
                elo <= 1300 -> 140
                else -> 80
            }
            val pool = lines.drop(1).filter { abs(best.score.toCpClamped() - it.score.toCpClamped()) <= maxLoss }
            if (pool.isNotEmpty()) return pool.random().move
        }
        return best.move
    }

    fun quickEvalWhite(pos: Position): Score {
        val status = pos.status()
        if (status == GameStatus.Checkmate) {
            return Score(cp = 0, mate = if (pos.stm == WHITE) -1 else 1)
        }
        if (status != GameStatus.Ongoing) return Score(0, 0)
        val best = analyze(pos, maxDepth = 2, multiPv = 1, timeLimitMs = 90L).firstOrNull()
        return best?.score?.whitePov(pos.stm) ?: Score(cp = evaluate(pos)).whitePov(pos.stm)
    }
}

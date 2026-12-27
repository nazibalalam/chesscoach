package com.chesscoach.app.engine

import kotlin.math.abs
import kotlin.math.max

const val EMPTY = 0
const val PAWN = 1
const val KNIGHT = 2
const val BISHOP = 3
const val ROOK = 4
const val QUEEN = 5
const val KING = 6

const val WHITE = 0
const val BLACK = 1

const val START_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

fun fileOf(s: Int): Int = s and 7
fun rankOf(s: Int): Int = s shr 3
fun mkSq(f: Int, r: Int): Int = r * 8 + f
fun onBoard(f: Int, r: Int): Boolean = f in 0..7 && r in 0..7
fun sqName(s: Int): String = "${('a' + fileOf(s))}${('1' + rankOf(s))}"

fun sqFromName(n: String): Int {
    if (n.length < 2) return -1
    val f = n[0] - 'a'
    val r = n[1] - '1'
    return if (onBoard(f, r)) mkSq(f, r) else -1
}

fun typeOf(p: Int): Int = if (p < 0) -p else p
fun colorOf(p: Int): Int = if (p > 0) WHITE else BLACK

private val PIECE_VALS = intArrayOf(0, 1, 3, 3, 5, 9, 0)
private val SEE_VALS = intArrayOf(0, 1, 3, 3, 5, 9, 100)
private val PIECE_NAMES = arrayOf("", "pawn", "knight", "bishop", "rook", "queen", "king")
private const val PIECE_LETTERS = " PNBRQK"

fun pieceValue(t: Int): Int = if (t in 0..6) PIECE_VALS[t] else 0
fun seeVal(t: Int): Int = if (t in 0..6) SEE_VALS[t] else 0
fun pieceName(t: Int): String = if (t in 0..6) PIECE_NAMES[t] else ""
fun pieceLetter(t: Int): Char = if (t in 0..6) PIECE_LETTERS[t] else ' '
fun colorName(c: Int): String = if (c == WHITE) "White" else "Black"

val KNIGHT_DIRS = arrayOf(
    intArrayOf(1, 2), intArrayOf(2, 1), intArrayOf(2, -1), intArrayOf(1, -2),
    intArrayOf(-1, -2), intArrayOf(-2, -1), intArrayOf(-2, 1), intArrayOf(-1, 2)
)
// even index = orthogonal, odd index = diagonal
val KING_DIRS = arrayOf(
    intArrayOf(1, 0), intArrayOf(1, 1), intArrayOf(0, 1), intArrayOf(-1, 1),
    intArrayOf(-1, 0), intArrayOf(-1, -1), intArrayOf(0, -1), intArrayOf(1, -1)
)

data class Move(val from: Int = 0, val to: Int = 0, val promo: Int = 0) {
    fun isNull(): Boolean = from == to
    fun uci(): String {
        if (isNull()) return "0000"
        val p = if (promo != 0) pieceLetter(promo).lowercaseChar().toString() else ""
        return sqName(from) + sqName(to) + p
    }
    companion object {
        val NONE = Move(0, 0, 0)
        fun fromUci(s: String): Move {
            if (s.length < 4) return NONE
            val a = sqFromName(s.substring(0, 2))
            val b = sqFromName(s.substring(2, 4))
            if (a < 0 || b < 0) return NONE
            val promo = if (s.length >= 5) when (s[4].lowercaseChar()) {
                'q' -> QUEEN
                'r' -> ROOK
                'b' -> BISHOP
                'n' -> KNIGHT
                else -> 0
            } else 0
            return Move(a, b, promo)
        }
    }
}

enum class GameStatus { Ongoing, Checkmate, Stalemate, FiftyMove, Insufficient }

class Position(
    val b: IntArray = IntArray(64),
    var stm: Int = WHITE,
    var castle: Int = 15, // 1=K 2=Q 4=k 8=q
    var ep: Int = -1,
    var half: Int = 0,
    var full: Int = 1,
) {
    fun copy(): Position = Position(b.copyOf(), stm, castle, ep, half, full)

    fun setFen(fen: String): Boolean {
        val cleaned = fen
            .replace('\uFEFF', ' ')
            .replace('\u00A0', ' ')
            .replace(Regex("[\u200B-\u200D\u2060]"), "")
            .trim()
        val parts = cleaned.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (parts.isEmpty()) return false
        val pl = parts[0]
        if (pl.count { it == '/' } != 7) return false
        val side = parts.getOrElse(1) { "w" }.lowercase()
        val cas = parts.getOrElse(2) { "-" }
        val eps = parts.getOrElse(3) { "-" }
        val h = parts.getOrNull(4)?.toIntOrNull() ?: 0
        val f = parts.getOrNull(5)?.toIntOrNull() ?: 1
        b.fill(0)
        var r = 7
        var fl = 0
        for (c in pl) {
            when {
                c == '/' -> { r--; fl = 0 }
                c.isDigit() -> fl += c - '0'
                else -> {
                    if (!onBoard(fl, r)) return false
                    val t = when (c.lowercaseChar()) {
                        'p' -> PAWN; 'n' -> KNIGHT; 'b' -> BISHOP
                        'r' -> ROOK; 'q' -> QUEEN; 'k' -> KING
                        else -> return false
                    }
                    b[mkSq(fl, r)] = if (c.isUpperCase()) t else -t
                    fl++
                }
            }
        }
        stm = if (side == "b") BLACK else WHITE
        castle = 0
        for (c in cas) {
            when (c) {
                'K' -> castle = castle or 1
                'Q' -> castle = castle or 2
                'k' -> castle = castle or 4
                'q' -> castle = castle or 8
            }
        }
        ep = if (eps == "-") -1 else sqFromName(eps)
        half = h.coerceAtLeast(0)
        full = if (f < 1) 1 else f
        return kingSq(WHITE) >= 0 && kingSq(BLACK) >= 0
    }

    fun fen(): String {
        val sb = StringBuilder(72)
        for (r in 7 downTo 0) {
            var e = 0
            for (f in 0..7) {
                val p = b[mkSq(f, r)]
                if (p == 0) { e++; continue }
                if (e > 0) { sb.append(e); e = 0 }
                val c = pieceLetter(typeOf(p))
                sb.append(if (p > 0) c else c.lowercaseChar())
            }
            if (e > 0) sb.append(e)
            if (r > 0) sb.append('/')
        }
        sb.append(if (stm == WHITE) " w " else " b ")
        val cs = StringBuilder(4)
        if ((castle and 1) != 0) cs.append('K')
        if ((castle and 2) != 0) cs.append('Q')
        if ((castle and 4) != 0) cs.append('k')
        if ((castle and 8) != 0) cs.append('q')
        sb.append(if (cs.isEmpty()) "-" else cs)
        sb.append(' ')
        sb.append(if (ep >= 0) sqName(ep) else "-")
        sb.append(' ').append(half).append(' ').append(full)
        return sb.toString()
    }

    fun boardString(): String {
        val sb = StringBuilder(64)
        for (sq in 0 until 64) {
            val pc = b[sq]
            if (pc == 0) sb.append('.')
            else {
                val c = pieceLetter(typeOf(pc))
                sb.append(if (pc > 0) c else c.lowercaseChar())
            }
        }
        return sb.toString()
    }

    fun at(s: Int): Int = b[s]

    fun kingSq(c: Int): Int {
        val k = if (c == WHITE) KING else -KING
        for (i in 0 until 64) if (b[i] == k) return i
        return -1
    }

    fun attackersOf(sq: Int, by: Int): List<Int> {
        val r = ArrayList<Int>(4)
        val f = fileOf(sq)
        val rk = rankOf(sq)
        val sg = if (by == WHITE) 1 else -1
        val pr = rk - sg
        if (pr in 0..7) {
            if (f > 0 && b[mkSq(f - 1, pr)] == sg * PAWN) r.add(mkSq(f - 1, pr))
            if (f < 7 && b[mkSq(f + 1, pr)] == sg * PAWN) r.add(mkSq(f + 1, pr))
        }
        for (k in 0..7) {
            val nf = f + KNIGHT_DIRS[k][0]; val nr = rk + KNIGHT_DIRS[k][1]
            if (onBoard(nf, nr) && b[mkSq(nf, nr)] == sg * KNIGHT) r.add(mkSq(nf, nr))
            val kf = f + KING_DIRS[k][0]; val kr = rk + KING_DIRS[k][1]
            if (onBoard(kf, kr) && b[mkSq(kf, kr)] == sg * KING) r.add(mkSq(kf, kr))
        }
        for (d in 0..7) {
            var nf = f + KING_DIRS[d][0]; var nr = rk + KING_DIRS[d][1]
            val slider = sg * if ((d and 1) != 0) BISHOP else ROOK
            val qn = sg * QUEEN
            while (onBoard(nf, nr)) {
                val p = b[mkSq(nf, nr)]
                if (p != 0) {
                    if (p == qn || p == slider) r.add(mkSq(nf, nr))
                    break
                }
                nf += KING_DIRS[d][0]; nr += KING_DIRS[d][1]
            }
        }
        return r
    }

    fun attacked(sq: Int, by: Int): Boolean {
        val f = fileOf(sq)
        val rk = rankOf(sq)
        val sg = if (by == WHITE) 1 else -1
        val pr = rk - sg
        if (pr in 0..7) {
            if (f > 0 && b[mkSq(f - 1, pr)] == sg * PAWN) return true
            if (f < 7 && b[mkSq(f + 1, pr)] == sg * PAWN) return true
        }
        for (k in 0..7) {
            val nf = f + KNIGHT_DIRS[k][0]; val nr = rk + KNIGHT_DIRS[k][1]
            if (onBoard(nf, nr) && b[mkSq(nf, nr)] == sg * KNIGHT) return true
            val kf = f + KING_DIRS[k][0]; val kr = rk + KING_DIRS[k][1]
            if (onBoard(kf, kr) && b[mkSq(kf, kr)] == sg * KING) return true
        }
        for (d in 0..7) {
            var nf = f + KING_DIRS[d][0]; var nr = rk + KING_DIRS[d][1]
            val slider = sg * if ((d and 1) != 0) BISHOP else ROOK
            val qn = sg * QUEEN
            while (onBoard(nf, nr)) {
                val p = b[mkSq(nf, nr)]
                if (p != 0) {
                    if (p == qn || p == slider) return true
                    break
                }
                nf += KING_DIRS[d][0]; nr += KING_DIRS[d][1]
            }
        }
        return false
    }

    fun inCheck(): Boolean {
        val k = kingSq(stm)
        return k >= 0 && attacked(k, 1 - stm)
    }

    fun pseudo(out: MutableList<Move>) {
        val sg = if (stm == WHITE) 1 else -1
        val isWhite = stm == WHITE
        for (s in 0 until 64) {
            val p = b[s]
            if (p == 0 || (p > 0) != isWhite) continue
            val t = typeOf(p)
            val f = fileOf(s)
            val r = rankOf(s)
            when (t) {
                PAWN -> {
                    val startR = if (isWhite) 1 else 6
                    val promoR = if (isWhite) 7 else 0
                    val nr = r + sg
                    if (nr !in 0..7) continue
                    fun add(to: Int) {
                        if (rankOf(to) == promoR) {
                            out.add(Move(s, to, QUEEN))
                            out.add(Move(s, to, ROOK))
                            out.add(Move(s, to, BISHOP))
                            out.add(Move(s, to, KNIGHT))
                        } else out.add(Move(s, to, 0))
                    }
                    if (b[mkSq(f, nr)] == 0) {
                        add(mkSq(f, nr))
                        if (r == startR && b[mkSq(f, r + 2 * sg)] == 0) {
                            out.add(Move(s, mkSq(f, r + 2 * sg), 0))
                        }
                    }
                    for (df in intArrayOf(-1, 1)) {
                        val nf = f + df
                        if (nf !in 0..7) continue
                        val to = mkSq(nf, nr)
                        val target = b[to]
                        if (target != 0 && (target > 0) != isWhite) add(to)
                        else if (target == 0 && to == ep) add(to)
                    }
                }
                KNIGHT, KING -> {
                    val dirs = if (t == KNIGHT) KNIGHT_DIRS else KING_DIRS
                    for (k in 0..7) {
                        val nf = f + dirs[k][0]
                        val nr = r + dirs[k][1]
                        if (!onBoard(nf, nr)) continue
                        val to = mkSq(nf, nr)
                        val q = b[to]
                        if (q == 0 || (q > 0) != isWhite) out.add(Move(s, to, 0))
                    }
                    if (t == KING && s == (if (isWhite) 4 else 60) && !attacked(s, 1 - stm)) {
                        val ks = if (isWhite) 1 else 4
                        val qs = if (isWhite) 2 else 8
                        if ((castle and ks) != 0 && b[s + 1] == 0 && b[s + 2] == 0 &&
                            b[s + 3] == sg * ROOK && !attacked(s + 1, 1 - stm) && !attacked(s + 2, 1 - stm)
                        ) out.add(Move(s, s + 2, 0))
                        if ((castle and qs) != 0 && b[s - 1] == 0 && b[s - 2] == 0 && b[s - 3] == 0 &&
                            b[s - 4] == sg * ROOK && !attacked(s - 1, 1 - stm) && !attacked(s - 2, 1 - stm)
                        ) out.add(Move(s, s - 2, 0))
                    }
                }
                else -> {
                    val d0 = if (t == BISHOP) 1 else 0
                    val step = if (t == QUEEN) 1 else 2
                    var d = d0
                    while (d < 8) {
                        var nf = f + KING_DIRS[d][0]
                        var nr = r + KING_DIRS[d][1]
                        while (onBoard(nf, nr)) {
                            val to = mkSq(nf, nr)
                            val q = b[to]
                            if (q == 0) out.add(Move(s, to, 0))
                            else {
                                if ((q > 0) != isWhite) out.add(Move(s, to, 0))
                                break
                            }
                            nf += KING_DIRS[d][0]
                            nr += KING_DIRS[d][1]
                        }
                        d += step
                    }
                }
            }
        }
    }

    fun after(m: Move): Position {
        val p = copy()
        val pc = b[m.from]
        val t = typeOf(pc)
        val sg = if (pc > 0) 1 else -1
        val cap = b[m.to] != 0
        if (t == PAWN && ep >= 0 && m.to == ep && !cap && fileOf(m.from) != fileOf(m.to)) {
            p.b[mkSq(fileOf(m.to), rankOf(m.from))] = 0
        }
        p.b[m.from] = 0
        p.b[m.to] = if (m.promo != 0) sg * m.promo else pc
        if (t == KING && abs(fileOf(m.to) - fileOf(m.from)) == 2) {
            if (m.to > m.from) {
                p.b[m.from + 1] = p.b[m.from + 3]
                p.b[m.from + 3] = 0
            } else {
                p.b[m.from - 1] = p.b[m.from - 4]
                p.b[m.from - 4] = 0
            }
        }
        fun upd(s: Int) {
            when (s) {
                0 -> p.castle = p.castle and 2.inv()
                7 -> p.castle = p.castle and 1.inv()
                56 -> p.castle = p.castle and 8.inv()
                63 -> p.castle = p.castle and 4.inv()
                4 -> p.castle = p.castle and 3.inv()
                60 -> p.castle = p.castle and 12.inv()
            }
        }
        upd(m.from); upd(m.to)
        p.ep = if (t == PAWN && abs(m.to - m.from) == 16) (m.from + m.to) / 2 else -1
        p.half = if (t == PAWN || cap) 0 else half + 1
        if (stm == BLACK) p.full = full + 1
        p.stm = 1 - stm
        return p
    }

    fun legal(): List<Move> {
        val ps = ArrayList<Move>(36)
        pseudo(ps)
        val out = ArrayList<Move>(ps.size)
        for (m in ps) {
            val p = after(m)
            val k = p.kingSq(stm)
            if (k >= 0 && !p.attacked(k, 1 - stm)) out.add(m)
        }
        return out
    }

    fun insufficient(): Boolean {
        var minors = 0
        var bishops = 0
        var knights = 0
        var shade0 = 0
        var shade1 = 0
        for (i in 0 until 64) {
            val t = typeOf(b[i])
            if (t == PAWN || t == ROOK || t == QUEEN) return false
            if (t == KNIGHT) { minors++; knights++ }
            if (t == BISHOP) {
                minors++; bishops++
                if (((fileOf(i) + rankOf(i)) and 1) == 0) shade0++ else shade1++
            }
        }
        if (minors <= 1) return true
        return knights == 0 && bishops == minors && (shade0 == 0 || shade1 == 0)
    }

    fun key(): String {
        val sb = StringBuilder(68)
        for (r in 7 downTo 0) {
            var e = 0
            for (f in 0..7) {
                val p = b[mkSq(f, r)]
                if (p == 0) { e++; continue }
                if (e > 0) { sb.append(e); e = 0 }
                val c = pieceLetter(typeOf(p))
                sb.append(if (p > 0) c else c.lowercaseChar())
            }
            if (e > 0) sb.append(e)
            if (r > 0) sb.append('/')
        }
        sb.append(if (stm == WHITE) " w " else " b ")
        val cs = StringBuilder(4)
        if ((castle and 1) != 0) cs.append('K')
        if ((castle and 2) != 0) cs.append('Q')
        if ((castle and 4) != 0) cs.append('k')
        if ((castle and 8) != 0) cs.append('q')
        sb.append(if (cs.isEmpty()) "-" else cs)
        sb.append(' ')
        var canEp = false
        if (ep >= 0) {
            for (m in legal()) {
                if (typeOf(b[m.from]) == PAWN && m.to == ep && b[m.to] == 0) {
                    canEp = true; break
                }
            }
        }
        sb.append(if (canEp) sqName(ep) else "-")
        return sb.toString()
    }

    fun status(): GameStatus {
        if (legal().isEmpty()) return if (inCheck()) GameStatus.Checkmate else GameStatus.Stalemate
        if (half >= 100) return GameStatus.FiftyMove
        if (insufficient()) return GameStatus.Insufficient
        return GameStatus.Ongoing
    }

    fun san(m: Move): String {
        val p = b[m.from]
        val t = typeOf(p)
        val sb = StringBuilder(8)
        if (t == KING && abs(fileOf(m.to) - fileOf(m.from)) == 2) {
            sb.append(if (m.to > m.from) "O-O" else "O-O-O")
        } else {
            val cap = b[m.to] != 0 || (t == PAWN && fileOf(m.from) != fileOf(m.to))
            if (t != PAWN) {
                sb.append(pieceLetter(t))
                var amb = false
                var sameF = false
                var sameR = false
                for (o in legal()) {
                    if (o.to == m.to && o.from != m.from && typeOf(b[o.from]) == t) {
                        amb = true
                        if (fileOf(o.from) == fileOf(m.from)) sameF = true
                        if (rankOf(o.from) == rankOf(m.from)) sameR = true
                    }
                }
                if (amb) {
                    when {
                        !sameF -> sb.append('a' + fileOf(m.from))
                        !sameR -> sb.append('1' + rankOf(m.from))
                        else -> sb.append(sqName(m.from))
                    }
                }
            } else if (cap) sb.append('a' + fileOf(m.from))
            if (cap) sb.append('x')
            sb.append(sqName(m.to))
            if (m.promo != 0) sb.append('=').append(pieceLetter(m.promo))
        }
        val a = after(m)
        if (a.inCheck()) sb.append(if (a.legal().isEmpty()) '#' else '+')
        return sb.toString()
    }

    fun parseSan(s: String): Move? {
        val norm = normalizeMoveToken(s)
        if (norm.isEmpty()) return null
        val ms = legal()

        // Direct castling checks (supports O-O, 0-0, o-o, e1g1/e8g8/e1-g1/Ke1g1)
        val castlingTarget = when (norm.uppercase()) {
            "O-O", "OO" -> if (stm == WHITE) Move(4, 6, 0) else Move(60, 62, 0)
            "O-O-O", "OOO" -> if (stm == WHITE) Move(4, 2, 0) else Move(60, 58, 0)
            else -> null
        }
        if (castlingTarget != null) {
            return ms.firstOrNull { it == castlingTarget && typeOf(b[it.from]) == KING }
        }

        // Direct UCI / LAN check (e.g. e2e4, e2-e4, g1f3, e7e8q, Ke1-g1, Nb1-d2)
        val stripped = norm.filter { it != '+' && it != '#' && it != '!' && it != '?' && it != '=' && it != '-' && it != 'x' && it != 'X' && it != '(' && it != ')' && it != ' ' }
        val uciCandidate = if (stripped.length in 5..6 && stripped[0] in "NBRQK") stripped.substring(1) else stripped
        if (uciCandidate.length in 4..5) {
            val from = sqFromName(uciCandidate.substring(0, 2).lowercase())
            val to = sqFromName(uciCandidate.substring(2, 4).lowercase())
            val pr = if (uciCandidate.length == 5) when (uciCandidate[4].uppercaseChar()) {
                'Q' -> QUEEN; 'R' -> ROOK; 'B' -> BISHOP; 'N' -> KNIGHT; else -> 0
            } else 0
            if (from in 0..63 && to in 0..63) {
                val uciHit = ms.firstOrNull { it.from == from && it.to == to && (it.promo == pr || (pr == 0 && it.promo == QUEEN && uciCandidate.length == 4)) }
                if (uciHit != null && (uciCandidate.length == 5 || uciHit.promo == 0)) return uciHit
            }
        }

        // Standard SAN matching
        val c = buildString {
            for (ch in norm) {
                when (ch) {
                    '+', '#', '!', '?', '=', '(', ')', ' ', ',', ';', '.' -> Unit
                    '0' -> append('O')
                    else -> append(ch)
                }
            }
        }
        if (c.isEmpty()) return null
        val ci = ArrayList<Move>(2)
        for (m in ms) {
            val x = san(m).filter { it != '+' && it != '#' && it != '=' }
            if (x == c) return m
            if (x.equals(c, ignoreCase = true)) ci.add(m)
        }
        if (ci.size == 1) return ci[0]
        if (c.equals("O-O", ignoreCase = true) || c.equals("O-O-O", ignoreCase = true)) return null

        var n = c.length
        var promo = 0
        if (n >= 2 && c[n - 1].isLetter() && c[n - 2].isDigit()) {
            promo = when (c[n - 1].uppercaseChar()) {
                'Q' -> QUEEN; 'R' -> ROOK; 'B' -> BISHOP; 'N' -> KNIGHT; else -> 0
            }
            if (promo != 0) n--
        }
        if (n < 2) return null
        val to = sqFromName(c.substring(n - 2, n).lowercase())
        if (to < 0) return null
        var i = 0
        val pt = when (c[0]) {
            'N' -> { i = 1; KNIGHT }
            'B' -> { i = 1; BISHOP }
            'R' -> { i = 1; ROOK }
            'Q' -> { i = 1; QUEEN }
            'K' -> { i = 1; KING }
            'P' -> { i = 1; PAWN }
            else -> PAWN
        }
        var df = -1
        var dr = -1
        while (i + 2 < n) {
            val ch = c[i]
            if (ch == 'x' || ch == 'X' || ch == '-') { i++; continue }
            when (ch.lowercaseChar()) {
                in 'a'..'h' -> df = ch.lowercaseChar() - 'a'
                in '1'..'8' -> dr = ch - '1'
                else -> return null
            }
            i++
        }
        val hits = ms.filter { m ->
            m.to == to && typeOf(b[m.from]) == pt && m.promo == promo &&
                (df < 0 || fileOf(m.from) == df) && (dr < 0 || rankOf(m.from) == dr)
        }
        if (hits.size == 1) return hits[0]
        // Case-insensitive piece fallback (e.g. "nf3")
        if (pt == PAWN && c[0] in "nrqk") {
            val altPt = when (c[0]) {
                'n' -> KNIGHT; 'r' -> ROOK; 'q' -> QUEEN; 'k' -> KING; else -> PAWN
            }
            val altHits = ms.filter { m -> m.to == to && typeOf(b[m.from]) == altPt && m.promo == promo }
            if (altHits.size == 1) return altHits[0]
        }
        return null
    }

    fun findLegal(uci: String): Move? {
        val m = Move.fromUci(uci)
        if (m.isNull()) return null
        return legal().firstOrNull { it == m }
    }

    companion object {
        fun start(): Position = Position().apply { setFen(START_FEN) }
        fun fromFen(fen: String): Position? = Position().takeIf { it.setFen(fen) }
    }
}

fun material(p: Position, c: Int): Int {
    var s = 0
    for (i in 0 until 64) {
        val pc = p.b[i]
        if (pc != 0 && colorOf(pc) == c) s += pieceValue(typeOf(pc))
    }
    return s
}

fun matDiff(p: Position, c: Int): Int = material(p, c) - material(p, 1 - c)

fun nonPawnMaterial(p: Position): Int {
    var s = 0
    for (i in 0 until 64) {
        val t = typeOf(p.b[i])
        if (t != PAWN && t != KING) s += pieceValue(t)
    }
    return s
}

fun capturedType(p: Position, m: Move): Int {
    val t = typeOf(p.b[m.from])
    if (p.b[m.to] != 0) return typeOf(p.b[m.to])
    if (t == PAWN && p.ep >= 0 && m.to == p.ep && fileOf(m.from) != fileOf(m.to)) return PAWN
    return 0
}

fun isCastle(p: Position, m: Move): Boolean =
    typeOf(p.b[m.from]) == KING && abs(fileOf(m.to) - fileOf(m.from)) == 2

fun pieceOn(p: Position, s: Int): String = "${pieceName(typeOf(p.b[s]))} on ${sqName(s)}"

fun see(p: Position, m: Move): Int {
    val mover = colorOf(p.b[m.from])
    val to = m.to
    var got = 0
    val bd = p.copy()
    if (p.b[to] != 0) got = seeVal(typeOf(p.b[to]))
    else if (typeOf(p.b[m.from]) == PAWN && p.ep >= 0 && to == p.ep && fileOf(m.from) != fileOf(to)) {
        got = 1
        bd.b[mkSq(fileOf(to), rankOf(m.from))] = 0
    }
    var piece = typeOf(p.b[m.from])
    if (m.promo != 0) {
        got += seeVal(m.promo) - 1
        piece = m.promo
    }
    val gain = IntArray(40)
    var d = 0
    gain[0] = got
    bd.b[m.from] = 0
    bd.b[to] = (if (mover == WHITE) 1 else -1) * piece
    var occupant = seeVal(piece)
    var side = 1 - mover
    while (d < 38) {
        val atk = bd.attackersOf(to, side)
        if (atk.isEmpty()) break
        var best = -1
        var bv = 1000
        for (a in atk) {
            val v = seeVal(typeOf(bd.b[a]))
            if (v < bv) { bv = v; best = a }
        }
        if (bv == 100 && bd.attackersOf(to, 1 - side).isNotEmpty()) break
        d++
        gain[d] = occupant - gain[d - 1]
        occupant = bv
        bd.b[to] = bd.b[best]
        bd.b[best] = 0
        side = 1 - side
    }
    while (d > 0) {
        gain[d - 1] = -max(-gain[d - 1], gain[d])
        d--
    }
    return gain[0]
}

data class ParsedPgn(
    val tags: Map<String, String>,
    val start: Position,
    val moves: List<Move>,
    val result: String,
)

private fun normalizeMoveToken(raw: String): String = buildString(raw.length) {
    val src = raw.replace("e.p.", "", ignoreCase = true).trim()
    for (ch in src) {
        when (ch) {
            '\u2013', '\u2014', '\u2212', '\u2011' -> append('-')
            '\u00D7', ':' -> append('x')
            '\u2654', '\u265A' -> append('K')
            '\u2655', '\u265B' -> append('Q')
            '\u2656', '\u265C' -> append('R')
            '\u2657', '\u265D' -> append('B')
            '\u2658', '\u265E' -> append('N')
            '\u2659', '\u265F' -> Unit
            '\u2020' -> append('+') // dagger check symbol in some old books
            '\u2021' -> append('#') // double dagger mate symbol
            else -> append(ch)
        }
    }
}.trim(',', ';', '.', ' ', '\t')

fun looksLikeFen(text: String): Boolean {
    val t = text
        .replace('\uFEFF', ' ')
        .replace('\u00A0', ' ')
        .replace(Regex("[\u200B-\u200D\u2060]"), "")
        .trim()
    if (t.isEmpty() || t.contains('\n') || t.startsWith("[")) return false
    val parts = t.split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (parts.isEmpty() || parts.size > 6) return false
    val placement = parts[0]
    if (placement.count { it == '/' } != 7) return false
    if (!placement.all { it in "pnbrqkPNBRQK12345678/" }) return false
    return Position.fromFen(t) != null
}

private val RESULT_REGEX = Regex("""(1/2-1/2|½-½|1-0|0-1|\*)$""")
private val TAG_REGEX = Regex("""^\[\s*([A-Za-z0-9_]+)\s+"(.*)"\s*\]\s*$""")
private val MOVE_START_REGEX = Regex("""^\s*\d+\s*\.+(\s|$|[a-zA-Z0O\u2654-\u265F])""")

fun parsePgn(text: String): Result<ParsedPgn> {
    val normalized = text
        .replace('\uFEFF', ' ')
        .replace('\u00A0', ' ')
        .replace(Regex("[\u200B-\u200D\u2060]"), "")
        .replace("\r\n", "\n")
        .replace('\r', '\n')
        .replace('\u201C', '"')
        .replace('\u201D', '"')
        .replace('\u201E', '"')
        .replace('\u00BD', '½')
        .replace(Regex("""\s*½\s*[-–—−]\s*½\s*"""), " 1/2-1/2 ")
        .replace(Regex("""1/2\s*[-–—−]\s*1/2"""), "1/2-1/2")
        .trim()

    if (normalized.isEmpty()) {
        return Result.failure(IllegalArgumentException("Paste a PGN or FEN first."))
    }

    // Direct raw FEN support inside PGN importer
    if (looksLikeFen(normalized)) {
        val pos = Position.fromFen(normalized)
            ?: return Result.failure(IllegalArgumentException("Invalid FEN position."))
        return Result.success(ParsedPgn(mapOf("FEN" to pos.fen()), pos, emptyList(), "*"))
    }

    val tags = LinkedHashMap<String, String>()
    val mt = StringBuilder()
    var inTagsOrMoves = false
    var haveMoves = false
    for (line in normalized.lineSequence()) {
        val t = line.trim()
        if (t.isEmpty()) {
            if (haveMoves) mt.append('\n')
            continue
        }
        val tagMatch = TAG_REGEX.matchEntire(t)
        if (tagMatch != null) {
            if (haveMoves) break // stop at the start of a second game
            inTagsOrMoves = true
            tags[tagMatch.groupValues[1]] = tagMatch.groupValues[2].trim()
            continue
        }
        if (t.startsWith("[") && t.contains('"') && t.endsWith("]")) {
            if (haveMoves) break
            inTagsOrMoves = true
            val sp = t.indexOfFirst { it.isWhitespace() }
            val q1 = t.indexOf('"')
            val q2 = t.lastIndexOf('"')
            if (sp > 1 && q1 > sp && q2 > q1) {
                tags[t.substring(1, sp)] = t.substring(q1 + 1, q2).trim()
            }
            continue
        }
        // Skip leading chatter/URLs before tags or move 1
        if (!inTagsOrMoves && !haveMoves) {
            if (t.startsWith("http://", ignoreCase = true) ||
                t.startsWith("https://", ignoreCase = true) ||
                (t.startsWith("PGN", ignoreCase = true) && t.contains(':')) ||
                t.startsWith("Event:", ignoreCase = true) ||
                t.startsWith("Site:", ignoreCase = true)
            ) {
                continue
            }
            if (MOVE_START_REGEX.containsMatchIn(t)) {
                inTagsOrMoves = true
                haveMoves = true
            } else {
                // Still append if it looks like a move list without move numbers (e.g. "e4 e5 Nf3 Nc6")
                val firstTok = t.split(Regex("\\s+")).firstOrNull() ?: ""
                if (Position.start().parseSan(firstTok) != null) {
                    inTagsOrMoves = true
                    haveMoves = true
                } else {
                    continue
                }
            }
        } else {
            haveMoves = true
        }
        mt.append(line).append('\n')
    }

    val start = Position.start()
    val fenTag = tags.entries.firstOrNull { it.key.equals("FEN", ignoreCase = true) }?.value
    if (fenTag != null && !start.setFen(fenTag)) {
        return Result.failure(IllegalArgumentException("Bad FEN tag in PGN."))
    }

    // Strip comments {...}, ;...\n, variations (...), and HTML tags <...> replacing each with a space
    val clean = StringBuilder(mt.length)
    var depth = 0
    var brace = 0
    var angle = false
    var i = 0
    val raw = mt.toString()
    while (i < raw.length) {
        val c = raw[i]
        when {
            brace > 0 -> {
                if (c == '{') brace++
                else if (c == '}') {
                    brace--
                    if (brace == 0) clean.append(' ')
                }
            }
            angle -> {
                if (c == '>') {
                    angle = false
                    clean.append(' ')
                }
            }
            c == '{' -> {
                brace = 1
                clean.append(' ')
            }
            c == '<' -> {
                angle = true
                clean.append(' ')
            }
            c == ';' -> {
                while (i < raw.length && raw[i] != '\n') i++
                clean.append(' ')
            }
            c == '(' -> {
                depth++
                clean.append(' ')
            }
            c == ')' -> {
                if (depth > 0) depth--
                clean.append(' ')
            }
            depth == 0 -> clean.append(c)
        }
        i++
    }

    // Normalize punctuation spacing around move numbers and dashes
    val moveStream = clean.toString()
        .replace('\u2013', '-')
        .replace('\u2014', '-')
        .replace('\u2212', '-')
        .replace(Regex("""(\d+)\s*\.\s*\.\s*\.\s*"""), "$1... ")
        .replace(Regex("""(\d+)\s*\.\s*"""), "$1. ")
        .replace(Regex("""([a-zA-Z+#!?])(1/2-1/2|1-0|0-1|\*)$"""), "$1 $2")
        .replace(Regex("""([a-zA-Z+#!?])(1/2-1/2|1-0|0-1)(\s)"""), "$1 $2$3")
        .trim()

    val moves = ArrayList<Move>()
    var result = "*"
    var p = start.copy()
    val tokens = moveStream.split(Regex("\\s+")).filter { it.isNotEmpty() }
    for (rawTok in tokens) {
        var tok = rawTok.trim()
        if (tok.isEmpty()) continue
        if (tok == "1-0" || tok == "0-1" || tok == "1/2-1/2" || tok == "*" || tok == "½-½") {
            result = if (tok == "½-½") "1/2-1/2" else tok
            break
        }
        if (tok.startsWith("$") || tok == "..." || tok == ".." || tok == "." ||
            tok.equals("e.p.", ignoreCase = true) ||
            tok.all { it == '!' || it == '?' || it == '+' || it == '#' || it == '=' || it == '.' || it == ',' }
        ) continue
        if (tok[0].isDigit()) {
            // Skip plain move numbers like "1." or "12..." or "5"
            val d = tok.lastIndexOf('.')
            if (d < 0) {
                if (tok.all { it.isDigit() }) continue
                // Otherwise fall through (could be "0-0" or "0-0-0"!)
            } else {
                tok = tok.substring(d + 1).trim()
                if (tok.isEmpty()) continue
            }
        }
        // Check if a result token is glued to the end (e.g. "Qh7#1-0")
        val gluedResult = RESULT_REGEX.find(tok)
        var endAfterThis = false
        if (gluedResult != null && gluedResult.range.first > 0 && tok != "0-0" && tok != "0-0-0" && tok != "1-0" && tok != "0-1") {
            val prefix = tok.substring(0, gluedResult.range.first)
            if (prefix.any { it.isLetter() }) {
                result = if (gluedResult.value == "½-½") "1/2-1/2" else gluedResult.value
                tok = prefix
                endAfterThis = true
            }
        }
        if (tok.isEmpty()) {
            if (endAfterThis) break else continue
        }
        val m = p.parseSan(tok)
            ?: return Result.failure(IllegalArgumentException("Cannot parse move '$tok' at move ${p.full}."))
        moves.add(m)
        p = p.after(m)
        if (endAfterThis) break
    }
    if (moves.isEmpty() && fenTag == null) {
        return Result.failure(IllegalArgumentException("No valid chess moves found in pasted text."))
    }
    if (result == "*") {
        val tagResult = tags.entries.firstOrNull { it.key.equals("Result", ignoreCase = true) }?.value
        if (!tagResult.isNullOrBlank()) result = tagResult
    }
    val normTags = LinkedHashMap<String, String>(tags)
    tags.entries.firstOrNull { it.key.equals("White", ignoreCase = true) }?.value?.let { normTags["White"] = it }
    tags.entries.firstOrNull { it.key.equals("Black", ignoreCase = true) }?.value?.let { normTags["Black"] = it }
    tags.entries.firstOrNull { it.key.equals("Event", ignoreCase = true) }?.value?.let { normTags["Event"] = it }
    return Result.success(ParsedPgn(normTags, start, moves, result))
}

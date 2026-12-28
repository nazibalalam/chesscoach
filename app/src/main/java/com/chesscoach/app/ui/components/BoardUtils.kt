package com.chesscoach.app.ui.components

/**
 * Lightweight visual board updater for instant 0ms lesson demo stepping and
 * verified puzzle playback (legality is already enforced by C++17 core).
 */
fun applyUciToBoard(board: String, uci: String): String {
    if (board.length != 64 || uci.length < 4) return board
    val from = sqFromName(uci.substring(0, 2))
    val to = sqFromName(uci.substring(2, 2 + 2))
    if (from !in 0..63 || to !in 0..63) return board
    val chars = board.toCharArray()
    val moving = chars[from]
    if (moving == '.') return board
    val isWhite = moving.isUpperCase()
    val fFile = from and 7
    val fRank = from shr 3
    val tFile = to and 7
    val tRank = to shr 3

    // En passant capture visual removal
    if (moving.uppercaseChar() == 'P' && fFile != tFile && chars[to] == '.') {
        val capSq = fRank * 8 + tFile
        if (capSq in 0..63) chars[capSq] = '.'
    }

    // Castling visual rook move
    if (moving.uppercaseChar() == 'K' && kotlin.math.abs(tFile - fFile) == 2) {
        if (tFile == 6) { // kingside
            chars[fRank * 8 + 5] = chars[fRank * 8 + 7]
            chars[fRank * 8 + 7] = '.'
        } else if (tFile == 2) { // queenside
            chars[fRank * 8 + 3] = chars[fRank * 8 + 0]
            chars[fRank * 8 + 0] = '.'
        }
    }

    val promo = if (uci.length >= 5) {
        val p = uci[4].lowercaseChar()
        if (isWhite) p.uppercaseChar() else p
    } else moving

    chars[from] = '.'
    chars[to] = promo
    return String(chars)
}

fun sideToMoveFromFen(fen: String): Int {
    val parts = fen.split(' ')
    return if (parts.getOrNull(1) == "b") 1 else 0
}

fun isPieceColor(ch: Char, color: Int): Boolean {
    if (ch == '.') return false
    return if (color == 0) ch.isUpperCase() else ch.isLowerCase()
}

fun isPromotionMove(board: String, from: Int, to: Int): Boolean {
    if (from !in 0..63 || to !in 0..63 || board.length != 64) return false
    val pc = board[from]
    if (pc != 'P' && pc != 'p') return false
    val toRank = to shr 3
    return (pc == 'P' && toRank == 7) || (pc == 'p' && toRank == 0)
}

fun kingSqOfColor(board: String, color: Int): Int {
    val target = if (color == 0) 'K' else 'k'
    return board.indexOf(target)
}

fun moveLabelForPly(ply: Int, san: String): String {
    val moveNum = (ply / 2) + 1
    return if ((ply and 1) == 0) "$moveNum. $san" else "$moveNum... $san"
}

fun isFlaggedCls(cls: String): Boolean =
    cls == "Inaccuracy" || cls == "Mistake" || cls == "Miss" || cls == "Blunder"

/**
 * Lightweight FEN detector for routing pasted text to FEN import vs PGN import.
 * Strict legality parsing is performed by the native C++17 core.
 */
fun looksLikeFen(text: String): Boolean {
    val t = text
        .replace('\uFEFF', ' ')
        .replace('\u00A0', ' ')
        .replace(Regex("[\u200B-\u200D\u2060]"), "")
        .trim()
    if (t.isEmpty() || t.contains('\n') || t.startsWith("[")) return false
    val parts = t.split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (parts.isEmpty() || parts.size > 6) return false
    val ranks = parts[0].split('/')
    if (ranks.size != 8) return false
    for (rank in ranks) {
        var count = 0
        for (ch in rank) {
            when (ch) {
                in '1'..'8' -> count += ch - '0'
                in "pnbrqkPNBRQK" -> count += 1
                else -> return false
            }
        }
        if (count != 8) return false
    }
    if (parts.size >= 2 && parts[1] != "w" && parts[1] != "b") return false
    return true
}


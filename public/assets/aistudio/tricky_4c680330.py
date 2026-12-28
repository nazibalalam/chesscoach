"""Reference check for the "Tricky" label. Needs python-chess and a UCI engine."""
import math

import chess
import chess.engine

DEPTH = 18             # main search
SHALLOW_DEPTH = 4      # "would a quick look find the reply?"
MIN_LOSS, MAX_LOSS = 3, 12
ONLY_MOVE_GAP = 25


def win_prob(info, color):
    """Win chance (0-100) for color, using the Lichess formula."""
    cp = info["score"].pov(color).score(mate_score=100_000)
    cp = max(-1000, min(1000, cp))
    return 100 / (1 + math.exp(-0.00368208 * cp))


def faces_mate(info, color):
    score = info["score"].pov(color)
    return score.is_mate() and score.mate() < 0


def is_obvious(engine, board, move, after, reply):
    # Recapture on the square where the mover just captured
    if board.is_capture(move) and reply.to_square == move.to_square:
        return True
    # Taking an undefended piece
    victim = after.piece_at(reply.to_square)
    if (victim and victim.piece_type != chess.PAWN
            and not after.is_attacked_by(victim.color, reply.to_square)):
        return True
    # A new game object clears the hash, so the deep search can't leak in
    shallow = engine.analyse(after, chess.engine.Limit(depth=SHALLOW_DEPTH),
                             game=object())
    return shallow["pv"][0] == reply


def is_tricky(engine, board, move):
    """Call only after Forced, Book, Brilliant, Great, Best and Miss fail."""
    mover = board.turn
    after = board.copy()
    after.push(move)
    if after.legal_moves.count() < 2:
        return False

    deep = chess.engine.Limit(depth=DEPTH)
    before = engine.analyse(board, deep)
    if before["pv"][0] == move:
        return False

    # Two lines are enough: if the 2nd reply is bad, so are all the others
    best, second = engine.analyse(after, deep, multipv=2)

    loss = win_prob(before, mover) - win_prob(best, mover)
    if not MIN_LOSS <= loss <= MAX_LOSS:
        return False
    if faces_mate(best, mover) and not faces_mate(before, mover):
        return False
    if win_prob(best, not mover) - win_prob(second, not mover) < ONLY_MOVE_GAP:
        return False

    return not is_obvious(engine, board, move, after, best["pv"][0])

import { Chess, type Move, type PieceSymbol } from 'chess.js';
import { CONCEPT_ANSWERS } from '../data/askData';

export interface BoardArrow {
  from: string;
  to: string;
  color: string;
}

export interface MoveReview {
  ply: number;
  label: string;
  san: string;
  cls: 'Brilliant' | 'Great' | 'Best' | 'Good' | 'Inaccuracy' | 'Mistake' | 'Blunder';
  symbol: string;
  color: string;
  summary: string;
  what: string[];
  why: string[];
  fix: string[];
  bestSan: string;
  bestFrom: string;
  bestTo: string;
  evalBefore: string;
  evalAfter: string;
  dropPct: number;
  lesson?: string;
}

const PIECE_VAL: Record<PieceSymbol, number> = { p: 100, n: 320, b: 330, r: 500, q: 900, k: 0 };
const PIECE_WORD: Record<PieceSymbol, string> = {
  p: 'pawn',
  n: 'knight',
  b: 'bishop',
  r: 'rook',
  q: 'queen',
  k: 'king',
};

const CENTER = new Set(['d4', 'e4', 'd5', 'e5']);
const EXT_CENTER = new Set(['c3', 'd3', 'e3', 'f3', 'c4', 'f4', 'c5', 'f5', 'c6', 'd6', 'e6', 'f6']);

/** Fast material + positional score in centipawns from White's perspective. */
export function evaluateWhiteCp(chess: Chess): number {
  if (chess.isCheckmate()) return chess.turn() === 'w' ? -9999 : 9999;
  if (chess.isDraw()) return 0;

  let score = 0;
  const board = chess.board();
  for (let r = 0; r < 8; r++) {
    for (let f = 0; f < 8; f++) {
      const sq = board[r][f];
      if (!sq) continue;
      const sign = sq.color === 'w' ? 1 : -1;
      let val = PIECE_VAL[sq.type];
      const rank = 8 - r;
      const file = 'abcdefgh'[f];
      const name = `${file}${rank}`;
      if (sq.type === 'p') {
        const adv = sq.color === 'w' ? rank - 2 : 7 - rank;
        val += adv * 8;
        if (CENTER.has(name)) val += 28;
      } else if (sq.type === 'n' || sq.type === 'b') {
        if (CENTER.has(name)) val += 24;
        else if (EXT_CENTER.has(name)) val += 14;
        const developed = sq.color === 'w' ? rank > 1 : rank < 8;
        if (developed) val += 15;
      } else if (sq.type === 'k') {
        if (sq.color === 'w' && rank === 1 && (file === 'g' || file === 'c')) val += 35;
        if (sq.color === 'b' && rank === 8 && (file === 'g' || file === 'c')) val += 35;
      }
      score += sign * val;
    }
  }
  return score;
}

export function cpToWinPct(whiteCp: number): number {
  if (whiteCp >= 9000) return 99;
  if (whiteCp <= -9000) return 1;
  const clamped = Math.max(-1800, Math.min(1800, whiteCp));
  return 50 + 50 * (2 / (1 + Math.exp(-0.00368 * clamped)) - 1);
}

export function formatEval(whiteCp: number): string {
  if (whiteCp >= 9000) return '#';
  if (whiteCp <= -9000) return '-#';
  const v = whiteCp / 100;
  if (Math.abs(v) < 0.05) return '0.0';
  return (v > 0 ? '+' : '') + v.toFixed(1);
}

export function pickEngineMove(chess: Chess, elo = 1400): Move | null {
  const moves = chess.moves({ verbose: true });
  if (moves.length === 0) return null;
  const wantMax = chess.turn() === 'w';
  const scored = moves.map((m) => {
    const clone = new Chess(chess.fen());
    clone.move(m);
    let s = evaluateWhiteCp(clone);
    // Prefer forcing captures/checks lightly at lower depth
    if (clone.isCheckmate()) s += wantMax ? 2000 : -2000;
    else if (m.captured) s += wantMax ? 20 : -20;
    // Slight Elo-scaled randomness so beginner levels feel human
    const noise = elo < 1200 ? 180 : elo < 1600 ? 90 : elo < 2000 ? 40 : 12;
    s += (Math.random() - 0.5) * noise;
    return { m, s };
  });
  scored.sort((a, b) => (wantMax ? b.s - a.s : a.s - b.s));
  return scored[0].m;
}

export function computeBestHint(chess: Chess): {
  move: Move;
  evalText: string;
  reason: string;
  arrows: BoardArrow[];
} | null {
  const moves = chess.moves({ verbose: true });
  if (moves.length === 0) return null;
  const wantMax = chess.turn() === 'w';
  let best = moves[0];
  let bestScore = wantMax ? -99999 : 99999;

  for (const m of moves) {
    const c = new Chess(chess.fen());
    c.move(m);
    // 1-ply opponent capture reply penalty so we don't hang pieces in hints
    const replies = c.moves({ verbose: true });
    let worstReply = evaluateWhiteCp(c);
    if (replies.length > 0 && !c.isCheckmate()) {
      for (const r of replies) {
        if (!r.captured && !c.isCheck()) continue;
        const c2 = new Chess(c.fen());
        c2.move(r);
        const s2 = evaluateWhiteCp(c2);
        if (wantMax ? s2 < worstReply : s2 > worstReply) worstReply = s2;
      }
    }
    if (wantMax ? worstReply > bestScore : worstReply < bestScore) {
      bestScore = worstReply;
      best = m;
    }
  }

  const parts: string[] = [];
  if (best.san.includes('#')) parts.push('forces immediate checkmate');
  else if (best.captured) parts.push(`captures the ${PIECE_WORD[best.captured]} on ${best.to}`);
  else if (best.flags.includes('k') || best.flags.includes('q')) parts.push('tucks your king safely and activates a rook');
  else if (CENTER.has(best.to)) parts.push(`fights for the center square ${best.to}`);
  else if (best.piece === 'n' || best.piece === 'b') parts.push(`develops your ${PIECE_WORD[best.piece]} actively to ${best.to}`);
  else parts.push(`improves your position toward ${best.to}`);

  if (best.san.includes('+') && !best.san.includes('#')) parts.push('with check');

  return {
    move: best,
    evalText: formatEval(bestScore),
    reason: `${best.san} ${parts.join(' ')}.`,
    arrows: [{ from: best.from, to: best.to, color: '#4FB864' }],
  };
}

export function reviewMoveAtPly(history: Move[], plyIdx: number): MoveReview | null {
  if (plyIdx < 0 || plyIdx >= history.length) return null;
  const replay = new Chess();
  for (let i = 0; i < plyIdx; i++) replay.move(history[i]);
  const beforeCp = evaluateWhiteCp(replay);
  const beforeWp = cpToWinPct(beforeCp);
  const hint = computeBestHint(replay);
  const played = history[plyIdx];
  const mover = played.color;
  const moveNum = Math.floor(plyIdx / 2) + 1;
  const label = `${moveNum}${mover === 'w' ? '. ' : '… '}${played.san}`;

  replay.move(played);
  const afterCp = evaluateWhiteCp(replay);
  const afterWp = cpToWinPct(afterCp);

  const moverBefore = mover === 'w' ? beforeWp : 100 - beforeWp;
  const moverAfter = mover === 'w' ? afterWp : 100 - afterWp;
  const drop = Math.max(0, moverBefore - moverAfter);
  const isBest = hint?.move.san === played.san;

  let cls: MoveReview['cls'] = 'Good';
  let symbol = '';
  let color = '#5FA2F8';
  if (played.san.includes('#')) {
    cls = 'Brilliant';
    symbol = '!!';
    color = '#26B8CE';
  } else if (isBest || drop < 1.5) {
    cls = 'Best';
    symbol = '';
    color = '#4FB864';
  } else if (drop < 5) {
    cls = 'Good';
    symbol = '';
    color = '#5FA2F8';
  } else if (drop < 11) {
    cls = 'Inaccuracy';
    symbol = '?!';
    color = '#E5B83B';
  } else if (drop < 20) {
    cls = 'Mistake';
    symbol = '?';
    color = '#EF8A24';
  } else {
    cls = 'Blunder';
    symbol = '??';
    color = '#E5534B';
  }

  const what: string[] = [];
  const why: string[] = [];
  const fix: string[] = [];

  if (played.san.includes('#')) {
    what.push('Delivering checkmate ends the game immediately.');
  } else if (played.captured) {
    what.push(`Captured a ${PIECE_WORD[played.captured]} on ${played.to}.`);
  } else if (played.flags.includes('k') || played.flags.includes('q')) {
    what.push('Castled to shelter the king and connect the rooks.');
  } else if (CENTER.has(played.to)) {
    what.push(`Placed a ${PIECE_WORD[played.piece]} in the center (${played.to}).`);
  }

  if (cls === 'Blunder' || cls === 'Mistake') {
    why.push(`This gives the opponent a sharper reply, dropping evaluation from ${formatEval(beforeCp)} to ${formatEval(afterCp)}.`);
    if (hint && !isBest) {
      fix.push(`Consider ${hint.move.san} instead — it ${hint.reason.replace(`${hint.move.san} `, '').replace(/\.$/, '')}.`);
    }
  } else if (cls === 'Inaccuracy') {
    why.push('Playable, though a slightly more active option was available.');
    if (hint && !isBest) fix.push(hint.reason);
  } else if (isBest) {
    why.push(hint ? hint.reason : 'Keeps solid coordination and initiative.');
  } else {
    why.push('Maintains a healthy balance without weakening key squares.');
  }

  const summary =
    cls === 'Brilliant'
      ? `${played.san} finishes the attack decisively.`
      : cls === 'Best'
      ? `${played.san} is the sharpest continuation here.`
      : cls === 'Good'
      ? `${played.san} keeps things steady.`
      : cls === 'Inaccuracy'
      ? `${played.san} lets a small edge slip.`
      : `${played.san} misses a tactical resource — review the better line.`;

  return {
    ply: plyIdx,
    label,
    san: played.san,
    cls,
    symbol,
    color,
    summary,
    what,
    why,
    fix,
    bestSan: hint?.move.san ?? played.san,
    bestFrom: hint?.move.from ?? played.from,
    bestTo: hint?.move.to ?? played.to,
    evalBefore: formatEval(beforeCp),
    evalAfter: formatEval(afterCp),
    dropPct: drop,
    lesson: cls === 'Blunder' || cls === 'Mistake' ? 'b7-safety' : undefined,
  };
}

export function findThreats(chess: Chess): { html: string; arrows: BoardArrow[] } {
  const oppTurn = chess.turn() === 'w' ? 'b' : 'w';
  const parts = chess.fen().split(' ');
  parts[1] = oppTurn;
  parts[3] = '-';
  let temp: Chess;
  try {
    temp = new Chess(parts.join(' '));
  } catch {
    return { html: '<p>Cannot analyze threats while a king is in check.</p>', arrows: [] };
  }
  const caps = temp
    .moves({ verbose: true })
    .filter((m) => m.captured)
    .sort((a, b) => PIECE_VAL[b.captured!] - PIECE_VAL[a.captured!])
    .slice(0, 3);

  if (caps.length === 0) {
    return {
      html: '<p>No immediate free captures are on the board for your opponent. Focus on improving your worst-placed piece.</p>',
      arrows: [],
    };
  }
  const list = caps
    .map((m) => `<li><b>${m.san}</b> threatens your ${PIECE_WORD[m.captured!]} on ${m.to}.</li>`)
    .join('');
  return {
    html: `<b>Immediate opponent threats</b><ul>${list}</ul>`,
    arrows: caps.map((m) => ({ from: m.from, to: m.to, color: '#E5534B' })),
  };
}

export function answerCoachQuestion(
  question: string,
  chess: Chess,
  lastReview: MoveReview | null,
): { html: string; action?: 'lesson' | 'puzzles' | 'quiz'; arg?: string } {
  const q = question.toLowerCase();

  if (q.includes('best') || q.includes('should i play') || q.includes('hint')) {
    const h = computeBestHint(chess);
    if (!h) return { html: '<p>The game is already over.</p>' };
    return {
      html: `<b>Recommended move: ${h.move.san}</b><p>${h.reason} (Eval: ${h.evalText})</p>`,
      action: 'puzzles',
      arg: 'any',
    };
  }

  if (q.includes('threat') || q.includes('attack')) {
    const t = findThreats(chess);
    return { html: t.html, action: 'lesson', arg: 'b7-safety' };
  }

  if (q.includes('last move') || q.includes('why was') || q.includes('mistake')) {
    if (lastReview) {
      const fixLine = lastReview.fix[0] ? `<p><b>Suggestion:</b> ${lastReview.fix[0]}</p>` : '';
      return {
        html: `<b>${lastReview.label} · ${lastReview.cls}</b><p>${lastReview.summary}</p>${fixLine}`,
        action: lastReview.lesson ? 'lesson' : undefined,
        arg: lastReview.lesson,
      };
    }
    return { html: '<p>Play a move first or load a sample game, then ask about any move.</p>' };
  }

  if (q.includes('plan')) {
    const mvCount = chess.history().length;
    if (mvCount < 14) {
      return {
        html: '<b>Opening plan</b><ul><li>Control the center squares (d4, e4, d5, e5).</li><li>Develop knights and bishops toward active squares.</li><li>Castle early to protect your king.</li></ul>',
        action: 'lesson',
        arg: 'b5-opening',
      };
    }
    return {
      html: '<b>Middlegame plan</b><ul><li>Check your opponent’s threats first.</li><li>Improve your least active piece.</li><li>Target undefended pieces or open files for your rooks.</li></ul>',
      action: 'lesson',
      arg: 'i10-planning',
    };
  }

  if (q.includes('weakness')) {
    return {
      html: '<b>Common checks to sharpen</b><p>Watch for undefended pieces after every opponent move, verify checks before moving pawns, and practice short tactical puzzles daily.</p>',
      action: 'puzzles',
      arg: 'hangingPiece',
    };
  }

  for (const item of CONCEPT_ANSWERS) {
    if (item.keys.some((k) => q.includes(k))) {
      return {
        html: item.html,
        action: item.lesson ? 'lesson' : undefined,
        arg: item.lesson,
      };
    }
  }

  const h = computeBestHint(chess);
  return {
    html: h
      ? `<p>In this position (${chess.turn() === 'w' ? 'White' : 'Black'} to move), check safety first and consider <b>${h.move.san}</b> — it ${h.reason.replace(`${h.move.san} `, '')}</p>`
      : '<p>Try asking about the best move, opponent threats, opening principles, forks, pins, or endgames.</p>',
    action: 'quiz',
    arg: 'mixed',
  };
}

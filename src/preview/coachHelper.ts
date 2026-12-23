import { Chess, type Move, type PieceSymbol } from 'chess.js';
import { CONCEPT_ANSWERS } from '../data/askData';
import {
  describeMove,
  describePosition,
  features,
  findForkTargets,
  findPins,
  loosePieces,
  matePattern,
  phaseOf,
  see,
  threatsAgainst,
} from '../chess/tactics';

export interface BoardArrow {
  from: string;
  to: string;
  color: string;
}

export type MoveClass =
  | 'Brilliant'
  | 'Great'
  | 'Best'
  | 'Excellent'
  | 'Good'
  | 'Book'
  | 'Inaccuracy'
  | 'Mistake'
  | 'Blunder';

export const MOVE_CLASS_COLORS: Record<MoveClass, string> = {
  Brilliant: '#1BC5DE',
  Great: '#4A90FF',
  Best: '#43B860',
  Excellent: '#87CF42',
  Good: '#4BB8A6',
  Book: '#D4A862',
  Inaccuracy: '#F0BE28',
  Mistake: '#F28320',
  Blunder: '#EA4B42',
};

export const MOVE_CLASS_LEGEND: { cls: MoveClass; color: string; symbol: string }[] = [
  { cls: 'Brilliant', color: MOVE_CLASS_COLORS.Brilliant, symbol: '!!' },
  { cls: 'Great', color: MOVE_CLASS_COLORS.Great, symbol: '!' },
  { cls: 'Best', color: MOVE_CLASS_COLORS.Best, symbol: '★' },
  { cls: 'Excellent', color: MOVE_CLASS_COLORS.Excellent, symbol: '✓' },
  { cls: 'Good', color: MOVE_CLASS_COLORS.Good, symbol: '' },
  { cls: 'Book', color: MOVE_CLASS_COLORS.Book, symbol: '≡' },
  { cls: 'Inaccuracy', color: MOVE_CLASS_COLORS.Inaccuracy, symbol: '?!' },
  { cls: 'Mistake', color: MOVE_CLASS_COLORS.Mistake, symbol: '?' },
  { cls: 'Blunder', color: MOVE_CLASS_COLORS.Blunder, symbol: '??' },
];

export interface MoveAlternative {
  san: string;
  from: string;
  to: string;
  evalText: string;
  reason: string;
}

export interface TermNote {
  term: string;
  explain: string;
}

export interface MoveReview {
  ply: number;
  mover: 'w' | 'b';
  label: string;
  san: string;
  cls: MoveClass;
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
  alternatives: MoveAlternative[];
  terms: TermNote[];
  lesson?: string;
}

export const CHESS_GLOSSARY: Record<string, { title: string; explain: string; lesson?: string }> = {
  fork: {
    title: 'Fork',
    explain: 'One piece attacks two or more enemy targets at the same time so only one can be saved.',
    lesson: 'b8-forks',
  },
  pin: {
    title: 'Pin',
    explain: 'A piece cannot safely move because doing so would expose a more valuable piece (or king) behind it.',
    lesson: 'b9-pins',
  },
  hanging: {
    title: 'Hanging piece',
    explain: 'An attacked piece that has no defender (or loses material if captured). Always check piece safety first.',
    lesson: 'b7-safety',
  },
  backRank: {
    title: 'Back-rank mate',
    explain: 'A rook or queen mates a king trapped behind its own pawns on the first or eighth rank.',
    lesson: 'b10-discovered',
  },
  smothered: {
    title: 'Smothered mate',
    explain: 'Checkmate where the king is completely surrounded by its own pieces and cannot escape.',
    lesson: 'b6-mates',
  },
  passed: {
    title: 'Passed pawn',
    explain: 'A pawn with no enemy pawns blocking or able to capture it on adjacent files — dangerous in endgames.',
    lesson: 'i8-kpk',
  },
  openFile: {
    title: 'Open file',
    explain: 'A file with no pawns on it. Rooks thrive on open files because they control long lines.',
    lesson: 'i5-files',
  },
  castle: {
    title: 'Castling',
    explain: 'A special move that tucks the king to safety behind pawns while bringing a rook into the game.',
    lesson: 'b4-special',
  },
  enPassant: {
    title: 'En passant',
    explain: 'Capturing an enemy pawn that just moved two squares past yours, available only on the very next turn.',
    lesson: 'b4-special',
  },
  development: {
    title: 'Development',
    explain: 'Bringing knights and bishops off the back rank toward active squares early in the game.',
    lesson: 'b5-opening',
  },
  promotion: {
    title: 'Promotion',
    explain: 'When a pawn reaches the last rank, it transforms into a queen, rook, bishop, or knight.',
    lesson: 'b4-special',
  },
};

export function lessonForTheme(theme?: string): string {
  switch (theme) {
    case 'fork':
      return 'b8-forks';
    case 'pin':
    case 'skewer':
      return 'b9-pins';
    case 'discovered':
    case 'doubleCheck':
    case 'backRank':
      return 'b10-discovered';
    case 'mateIn1':
    case 'mateIn2':
    case 'mateIn3':
    case 'mate':
    case 'smothered':
      return 'b6-mates';
    case 'hangingPiece':
      return 'b7-safety';
    case 'endgame':
      return 'i8-kpk';
    case 'promotion':
      return 'b4-special';
    case 'sacrifice':
      return 'a3-exsac';
    case 'tactic':
      return 'i1-tactics2';
    default:
      return 'b7-safety';
  }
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
  let wBishops = 0;
  let bBishops = 0;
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
        else if (EXT_CENTER.has(name)) val += 8;
      } else if (sq.type === 'n' || sq.type === 'b') {
        if (sq.type === 'b') {
          if (sq.color === 'w') wBishops++;
          else bBishops++;
        }
        if (CENTER.has(name)) val += 24;
        else if (EXT_CENTER.has(name)) val += 14;
        const developed = sq.color === 'w' ? rank > 1 : rank < 8;
        if (developed) val += 15;
      } else if (sq.type === 'r') {
        if (sq.color === 'w' && rank === 7) val += 20;
        if (sq.color === 'b' && rank === 2) val += 20;
      } else if (sq.type === 'k') {
        if (sq.color === 'w' && rank === 1 && (file === 'g' || file === 'c')) val += 35;
        if (sq.color === 'b' && rank === 8 && (file === 'g' || file === 'c')) val += 35;
      }
      score += sign * val;
    }
  }
  if (wBishops >= 2) score += 28;
  if (bBishops >= 2) score -= 28;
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

function searchDepthFromSetting(settingDepth: number): number {
  if (settingDepth >= 16) return 2;
  return 1;
}

function orderMoves(moves: Move[]): Move[] {
  return [...moves].sort((a, b) => {
    const sa =
      (a.promotion ? 900 : 0) +
      (a.captured ? PIECE_VAL[a.captured] * 2 - PIECE_VAL[a.piece] : 0) +
      (a.san.includes('#') ? 5000 : a.san.includes('+') ? 120 : 0) +
      (CENTER.has(a.to) ? 20 : 0);
    const sb =
      (b.promotion ? 900 : 0) +
      (b.captured ? PIECE_VAL[b.captured] * 2 - PIECE_VAL[b.piece] : 0) +
      (b.san.includes('#') ? 5000 : b.san.includes('+') ? 120 : 0) +
      (CENTER.has(b.to) ? 20 : 0);
    return sb - sa;
  });
}

function alphaBeta(
  chess: Chess,
  depth: number,
  alpha: number,
  beta: number,
  maximizing: boolean,
): number {
  if (chess.isCheckmate()) {
    return chess.turn() === 'w' ? -9900 - depth : 9900 + depth;
  }
  if (chess.isDraw()) return 0;

  if (depth === 0) {
    // Minimal 1-ply tactical safety check on captures/checks so pieces aren't left hanging
    const base = evaluateWhiteCp(chess);
    const forcing = chess
      .moves({ verbose: true })
      .filter((m) => m.captured || m.promotion)
      .sort((a, b) => (b.captured ? PIECE_VAL[b.captured] : 0) - (a.captured ? PIECE_VAL[a.captured] : 0))
      .slice(0, 4);
    let best = base;
    for (const m of forcing) {
      chess.move(m);
      const val = evaluateWhiteCp(chess);
      chess.undo();
      if (maximizing) {
        if (val > best) best = val;
      } else {
        if (val < best) best = val;
      }
    }
    return best;
  }

  const ordered = orderMoves(chess.moves({ verbose: true })).slice(0, depth >= 2 ? 12 : 18);
  if (maximizing) {
    let best = -99999;
    for (const m of ordered) {
      chess.move(m);
      const val = alphaBeta(chess, depth - 1, alpha, beta, false);
      chess.undo();
      if (val > best) best = val;
      if (val > alpha) alpha = val;
      if (beta <= alpha) break;
    }
    return best;
  }
  let best = 99999;
  for (const m of ordered) {
    chess.move(m);
    const val = alphaBeta(chess, depth - 1, alpha, beta, true);
    chess.undo();
    if (val < best) best = val;
    if (val < beta) beta = val;
    if (beta <= alpha) break;
  }
  return best;
}

export function scoreCandidateMoves(
  chess: Chess,
  settingDepth = 12,
  limit = 4,
): { move: Move; scoreCp: number }[] {
  const legal = chess.moves({ verbose: true });
  if (legal.length === 0) return [];
  const wantMax = chess.turn() === 'w';
  const depth = searchDepthFromSetting(settingDepth);
  const work = new Chess(chess.fen());
  const ordered = orderMoves(legal);

  const scored: { move: Move; scoreCp: number }[] = [];
  for (const m of ordered) {
    work.move(m);
    const scoreCp = alphaBeta(work, depth - 1, -99999, 99999, !wantMax);
    work.undo();
    scored.push({ move: m, scoreCp });
  }
  scored.sort((a, b) => (wantMax ? b.scoreCp - a.scoreCp : a.scoreCp - b.scoreCp));
  return scored.slice(0, limit);
}

export function pickEngineMove(chess: Chess, elo = 1400, settingDepth = 12): Move | null {
  const effectiveDepth = elo >= 1800 ? Math.max(settingDepth, 16) : settingDepth;
  const top = scoreCandidateMoves(chess, effectiveDepth, 10);
  if (top.length === 0) return null;
  if (top.length === 1) return top[0].move;

  const wantMax = chess.turn() === 'w';
  const noise = elo < 1100 ? 220 : elo < 1400 ? 120 : elo < 1700 ? 60 : elo < 2100 ? 24 : 6;
  const noisy = top.map((item) => ({
    move: item.move,
    s: item.scoreCp + (Math.random() - 0.5) * noise,
  }));
  noisy.sort((a, b) => (wantMax ? b.s - a.s : a.s - b.s));
  return noisy[0].move;
}

function summarizeMoveReason(fen: string, m: Move): string {
  const descs = describeMove(fen, m);
  if (descs.length > 0) return `${m.san} ${descs[0]}.`;
  if (m.san.includes('#')) return `${m.san} forces immediate checkmate.`;
  if (m.captured) return `${m.san} captures the ${PIECE_WORD[m.captured]} on ${m.to}.`;
  if (m.flags.includes('k') || m.flags.includes('q')) {
    return `${m.san} tucks your king safely and activates a rook.`;
  }
  if (CENTER.has(m.to)) return `${m.san} fights for the center square ${m.to}.`;
  if (m.piece === 'n' || m.piece === 'b') {
    return `${m.san} develops your ${PIECE_WORD[m.piece]} actively to ${m.to}.`;
  }
  return `${m.san} improves your coordination toward ${m.to}.`;
}

export function computeBestHint(
  chess: Chess,
  settingDepth = 12,
): {
  move: Move;
  evalText: string;
  reason: string;
  arrows: BoardArrow[];
  alternatives: MoveAlternative[];
} | null {
  const top = scoreCandidateMoves(chess, settingDepth, 4);
  if (top.length === 0) return null;
  const fen = chess.fen();
  const best = top[0];
  const alternatives: MoveAlternative[] = top.slice(0, 3).map((item) => ({
    san: item.move.san,
    from: item.move.from,
    to: item.move.to,
    evalText: formatEval(item.scoreCp),
    reason: summarizeMoveReason(fen, item.move),
  }));

  return {
    move: best.move,
    evalText: formatEval(best.scoreCp),
    reason: summarizeMoveReason(fen, best.move),
    arrows: [{ from: best.move.from, to: best.move.to, color: '#4FB864' }],
    alternatives,
  };
}

function collectTermNotes(
  beforeFen: string,
  afterFen: string,
  played: Move,
  descs: string[],
): TermNote[] {
  const seen = new Set<string>();
  const out: TermNote[] = [];
  const add = (key: keyof typeof CHESS_GLOSSARY) => {
    if (seen.has(key)) return;
    seen.add(key);
    const entry = CHESS_GLOSSARY[key];
    out.push({ term: entry.title, explain: entry.explain });
  };

  const joined = descs.join(' ').toLowerCase();
  if (joined.includes('fork')) add('fork');
  if (joined.includes('pin')) add('pin');
  if (joined.includes('back-rank')) add('backRank');
  if (joined.includes('smothered')) add('smothered');
  if (joined.includes('passed pawn')) add('passed');
  if (joined.includes('open ')) add('openFile');
  if (played.flags.includes('k') || played.flags.includes('q')) add('castle');
  if (played.flags.includes('e')) add('enPassant');
  if (played.promotion) add('promotion');
  if (joined.includes('develop')) add('development');
  if (loosePieces(afterFen, played.color).length > 0) add('hanging');
  if (findPins(beforeFen, played.color === 'w' ? 'b' : 'w').length < findPins(afterFen, played.color === 'w' ? 'b' : 'w').length) {
    add('pin');
  }
  return out.slice(0, 3);
}

export function reviewMoveAtPly(
  history: Move[],
  plyIdx: number,
  initialFen?: string,
  options?: { depth?: number; level?: 0 | 1 | 2 },
): MoveReview | null {
  if (plyIdx < 0 || plyIdx >= history.length) return null;
  const level = options?.level ?? 0;
  const depth = options?.depth ?? 12;

  const replay = initialFen ? new Chess(initialFen) : new Chess();
  for (let i = 0; i < plyIdx; i++) replay.move(history[i]);
  const beforeFen = replay.fen();
  const beforeCp = evaluateWhiteCp(replay);
  const beforeWp = cpToWinPct(beforeCp);
  const hint = computeBestHint(replay, depth);
  const played = history[plyIdx];
  const mover = played.color;
  const startMoveNum = initialFen ? Number(initialFen.split(' ')[5] || '1') || 1 : 1;
  const startWhite = initialFen ? (initialFen.split(' ')[1] || 'w') === 'w' : true;
  const absOffset = (startMoveNum - 1) * 2 + (startWhite ? 0 : 1) + plyIdx;
  const moveNum = Math.floor(absOffset / 2) + 1;
  const label = `${moveNum}${mover === 'w' ? '. ' : '… '}${played.san}`;

  const tacticsBefore = describeMove(beforeFen, played);
  const forks = findForkTargets(beforeFen, played);
  const pinsBeforeCount = findPins(beforeFen, mover === 'w' ? 'b' : 'w').length;

  replay.move(played);
  const afterFen = replay.fen();
  const afterCp = evaluateWhiteCp(replay);
  const afterWp = cpToWinPct(afterCp);
  const mp = replay.isCheckmate() ? matePattern(afterFen) : { name: '', detail: '' };
  const pinsAfterCount = findPins(afterFen, mover === 'w' ? 'b' : 'w').length;
  const newlyHanging = loosePieces(afterFen, mover).filter(
    (sq) => !loosePieces(beforeFen, mover).includes(sq),
  );
  const oppThreats = threatsAgainst(afterFen, mover, 2);

  const moverBefore = mover === 'w' ? beforeWp : 100 - beforeWp;
  const moverAfter = mover === 'w' ? afterWp : 100 - afterWp;
  const drop = Math.max(0, moverBefore - moverAfter);
  const gain = moverAfter - moverBefore;
  const isBest = hint?.move.san === played.san;

  const isEarlyBook =
    !initialFen &&
    plyIdx < 6 &&
    drop < 4.5 &&
    [
      'e4', 'e5', 'd4', 'd5', 'c4', 'c5',
      'Nf3', 'Nc6', 'Nf6', 'Nc3', 'Bc4', 'Bb5',
      'e6', 'c6', 'g6', 'Bg7', 'Be7', 'Bf5',
    ].includes(played.san);

  let cls: MoveClass = 'Good';
  let symbol = '';
  if (
    played.san.includes('#') ||
    (played.san.includes('+') && gain >= 14 && played.captured) ||
    (forks.length >= 2 && gain >= 10)
  ) {
    cls = 'Brilliant';
    symbol = '!!';
  } else if (isBest && (played.captured || played.san.includes('+') || forks.length >= 2) && gain >= 4) {
    cls = 'Great';
    symbol = '!';
  } else if (isEarlyBook) {
    cls = 'Book';
    symbol = '≡';
  } else if (isBest || drop < 0.8) {
    cls = 'Best';
    symbol = '★';
  } else if (drop < 2.8) {
    cls = 'Excellent';
    symbol = '✓';
  } else if (drop < 6.0) {
    cls = 'Good';
    symbol = '';
  } else if (drop < 12) {
    cls = 'Inaccuracy';
    symbol = '?!';
  } else if (drop < 21) {
    cls = 'Mistake';
    symbol = '?';
  } else {
    cls = 'Blunder';
    symbol = '??';
  }
  const color = MOVE_CLASS_COLORS[cls];

  const what: string[] = [];
  const why: string[] = [];
  const fix: string[] = [];

  if (tacticsBefore.length > 0) {
    what.push(
      tacticsBefore[0].charAt(0).toUpperCase() + tacticsBefore[0].slice(1) + '.',
    );
    if (level >= 1 && tacticsBefore.length > 1) {
      what.push(
        tacticsBefore[1].charAt(0).toUpperCase() + tacticsBefore[1].slice(1) + '.',
      );
    }
  } else if (played.captured) {
    const capGain = see(beforeFen, played);
    what.push(
      capGain >= 1
        ? `Won a ${PIECE_WORD[played.captured]} on ${played.to}.`
        : `Captured a ${PIECE_WORD[played.captured]} on ${played.to}.`,
    );
  }

  if (mp.detail) {
    why.push(mp.detail);
  } else if (cls === 'Blunder' || cls === 'Mistake') {
    if (newlyHanging.length > 0) {
      why.push(`Leaves piece${newlyHanging.length > 1 ? 's' : ''} hanging on ${newlyHanging.join(', ')}.`);
    } else if (oppThreats.length > 0) {
      why.push(`Opponent now ${oppThreats[0].text}.`);
    } else {
      why.push(
        `This gives the opponent a sharper reply, shifting evaluation from ${formatEval(beforeCp)} to ${formatEval(afterCp)}.`,
      );
    }
    if (hint && !isBest) {
      fix.push(
        `Consider ${hint.move.san} instead — ${hint.reason.replace(`${hint.move.san} `, '').replace(/\.$/, '')}.`,
      );
    }
  } else if (cls === 'Inaccuracy') {
    why.push(
      level === 0
        ? 'Okay move, though there was an easier, stronger option.'
        : 'Playable, though a slightly more accurate continuation was available.',
    );
    if (hint && !isBest) fix.push(hint.reason);
  } else if (cls === 'Book') {
    why.push('A standard opening move fighting for center space and rapid development.');
  } else if (cls === 'Great' || cls === 'Brilliant') {
    why.push(
      forks.length >= 2
        ? 'Creates a decisive double attack that wins material or forces mate.'
        : 'Creates immediate forcing pressure that shifts the balance decisively.',
    );
  } else if (isBest || cls === 'Excellent') {
    why.push(hint ? hint.reason : 'Keeps solid coordination and initiative.');
  } else {
    why.push('Maintains a healthy balance without weakening key squares.');
  }

  if (level >= 2 && oppThreats.length > 0 && cls !== 'Blunder' && cls !== 'Mistake') {
    why.push(`Watch opponent idea: ${oppThreats[0].text}.`);
  }

  const summary =
    cls === 'Brilliant'
      ? `${played.san} finishes the tactic decisively.`
      : cls === 'Great'
      ? `${played.san} seizes a critical tactical chance.`
      : cls === 'Book'
      ? `${played.san} follows sound opening theory.`
      : cls === 'Best'
      ? `${played.san} is the strongest continuation here.`
      : cls === 'Excellent'
      ? `${played.san} is very strong and keeps the pressure on.`
      : cls === 'Good'
      ? `${played.san} keeps things steady.`
      : cls === 'Inaccuracy'
      ? `${played.san} lets a small edge slip.`
      : `${played.san} misses a tactical resource — review the better line.`;

  // Match lesson accurately to the tactic or mistake
  let lesson: string | undefined;
  if (mp.name.includes('back-rank')) lesson = 'b10-discovered';
  else if (mp.name.includes('smothered')) lesson = 'b6-mates';
  else if (forks.length >= 2) lesson = 'b8-forks';
  else if (pinsAfterCount > pinsBeforeCount) lesson = 'b9-pins';
  else if (cls === 'Blunder' || cls === 'Mistake') {
    if (newlyHanging.length > 0) lesson = 'b7-safety';
    else if (phaseOf(beforeFen) === 2) lesson = 'i8-kpk';
    else if (phaseOf(beforeFen) === 0) lesson = 'b5-opening';
    else lesson = 'b7-safety';
  }

  const alternatives = (hint?.alternatives ?? []).filter((a) => a.san !== played.san).slice(0, 3);
  const terms = collectTermNotes(beforeFen, afterFen, played, tacticsBefore);

  return {
    ply: plyIdx,
    mover,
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
    alternatives,
    terms,
    lesson,
  };
}

export function findThreats(chess: Chess): { html: string; arrows: BoardArrow[] } {
  const defender = chess.turn();
  const fen = chess.fen();
  const threats = threatsAgainst(fen, defender, 3);

  if (threats.length === 0) {
    const loose = loosePieces(fen, defender);
    if (loose.length > 0) {
      return {
        html: `<b>Watch piece safety</b><p>Pieces on <b>${loose.join(', ')}</b> look loosely defended. Check your opponent's forcing moves before committing.</p>`,
        arrows: [],
      };
    }
    return {
      html: '<p>No immediate mate threats, forks, or hanging captures are on the board for your opponent. Focus on improving your worst-placed piece.</p>',
      arrows: [],
    };
  }
  const list = threats
    .map((t) => `<li><b>${t.san}</b> ${t.text.replace(/^threatens\s+/, '')}.</li>`)
    .join('');
  return {
    html: `<b>Immediate opponent threats</b><ul>${list}</ul>`,
    arrows: threats.map((t) => ({
      from: t.from,
      to: t.to,
      color: t.isMate ? '#FF3B30' : '#E5534B',
    })),
  };
}

export function answerCoachQuestion(
  question: string,
  chess: Chess,
  lastReview: MoveReview | null,
  options?: { depth?: number; level?: 0 | 1 | 2 },
): { html: string; action?: 'lesson' | 'puzzles' | 'quiz'; arg?: string } {
  const q = question.toLowerCase();
  const level = options?.level ?? 0;
  const depth = options?.depth ?? 12;
  const fen = chess.fen();

  if (q.includes('best') || q.includes('should i play') || q.includes('hint')) {
    const h = computeBestHint(chess, depth);
    if (!h) return { html: '<p>The game is already over.</p>' };
    const altText =
      h.alternatives.length > 1
        ? `<p><b>Also consider:</b> ${h.alternatives
            .slice(1)
            .map((a) => `${a.san} (${a.evalText})`)
            .join(', ')}.</p>`
        : '';
    return {
      html: `<b>Recommended move: ${h.move.san}</b><p>${h.reason} (Eval: ${h.evalText})</p>${altText}`,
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
      const whyLine = lastReview.why[0] ? `<p>${lastReview.why[0]}</p>` : '';
      return {
        html: `<b>${lastReview.label} · ${lastReview.cls}</b><p>${lastReview.summary}</p>${whyLine}${fixLine}`,
        action: lastReview.lesson ? 'lesson' : undefined,
        arg: lastReview.lesson,
      };
    }
    return { html: '<p>Play a move first or load a sample game, then ask about any move.</p>' };
  }

  if (q.includes('who is better') || q.includes('eval') || q.includes('winning')) {
    const desc = describePosition(fen, level);
    const cp = evaluateWhiteCp(chess);
    return {
      html: `<b>Evaluation: ${formatEval(cp)}</b><p>${desc}</p>`,
      action: 'lesson',
      arg: 'i10-planning',
    };
  }

  if (q.includes('plan')) {
    const phase = phaseOf(fen);
    const desc = describePosition(fen, level);
    const side = chess.turn();
    const f = features(fen, side);
    if (phase === 0) {
      return {
        html: `<b>Opening plan</b><p>${desc}</p><ul><li>Control the center squares (d4, e4, d5, e5).</li><li>Develop knights and bishops toward active squares.</li>${f.castled ? '<li>Connect your rooks now that your king is safe.</li>' : '<li>Castle early to protect your king.</li>'}</ul>`,
        action: 'lesson',
        arg: 'b5-opening',
      };
    }
    if (phase === 2) {
      return {
        html: `<b>Endgame plan</b><p>${desc}</p><ul><li>Activate your king toward the center.</li><li>Push passed pawns and keep rooks active.</li><li>Trade pieces if ahead, pawns if behind.</li></ul>`,
        action: 'lesson',
        arg: 'i8-kpk',
      };
    }
    return {
      html: `<b>Middlegame plan</b><p>${desc}</p><ul><li>Check your opponent’s threats first.</li><li>Improve your least active piece.</li><li>Target undefended pieces or open files for your rooks.</li></ul>`,
      action: 'lesson',
      arg: 'i10-planning',
    };
  }

  if (q.includes('weakness') || q.includes('hanging')) {
    const loose = loosePieces(fen, chess.turn());
    const extra =
      loose.length > 0
        ? `<p>Right now, check your pieces on <b>${loose.join(', ')}</b>.</p>`
        : '<p>No glaring hanging pieces right now — keep running a blunder check before each move.</p>';
    return {
      html: `<b>Piece safety check</b>${extra}<p>Practice spotting loose targets with hanging-piece puzzles.</p>`,
      action: 'puzzles',
      arg: 'hangingPiece',
    };
  }

  if (q.includes('pin')) {
    const pins = findPins(fen, chess.turn());
    const note =
      pins.length > 0
        ? `<p>There ${pins.length === 1 ? 'is a pin' : 'are pins'} against you right now: <b>${pins[0].pinned}</b> is pinned to <b>${pins[0].behind}</b>.</p>`
        : '';
    return {
      html: `<b>Pins</b>${note}<p>A pin traps a piece against a more valuable piece (or the king) behind it. Look for ways to pile up pressure on pinned pieces or break the pin safely.</p>`,
      action: 'lesson',
      arg: 'b9-pins',
    };
  }

  if (q.includes('fork')) {
    return {
      html: `<b>Forks</b><p>${CHESS_GLOSSARY.fork.explain} Knights are especially sneaky at forks because their jump cannot be blocked.</p>`,
      action: 'puzzles',
      arg: 'fork',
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

  const h = computeBestHint(chess, depth);
  const posSummary = describePosition(fen, level);
  return {
    html: h
      ? `<p>${posSummary} Consider <b>${h.move.san}</b> (${h.evalText}) — ${h.reason.replace(`${h.move.san} `, '')}</p>`
      : '<p>Try asking about the best move, opponent threats, opening principles, forks, pins, or endgames.</p>',
    action: 'quiz',
    arg: 'mixed',
  };
}

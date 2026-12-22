export type Color = 'w' | 'b';
export type PieceType = 'p' | 'n' | 'b' | 'r' | 'q' | 'k';
export type Level = 0 | 1 | 2; // 0 = Beginner, 1 = Intermediate, 2 = Advanced

export const LEVEL_NAMES = ['Beginner', 'Intermediate', 'Advanced'] as const;

export interface Score {
  /** Centipawns (positive = good for side whose POV this score is in) or mate distance */
  v: number;
  mate: boolean;
}

export function negScore(s: Score): Score {
  return { v: -s.v, mate: s.mate };
}

export function cpValue(s: Score): number {
  if (!s.mate) return s.v;
  return s.v > 0 ? 10000 - Math.min(999, s.v) : -10000 + Math.min(999, -s.v);
}

export function whitePov(s: Score, stm: Color): Score {
  return stm === 'w' ? s : negScore(s);
}

/** Lichess-style win probability (0..100) from a Score */
export function winPct(s: Score): number {
  if (s.mate) return s.v > 0 ? 100 : s.v < 0 ? 0 : 50;
  const c = Math.max(-2000, Math.min(2000, s.v));
  return 50 + 50 * (2 / (1 + Math.exp(-0.00368208 * c)) - 1);
}

export function moveAccuracy(drop: number): number {
  const a = 103.1668 * Math.exp(-0.04354 * Math.max(0, drop)) - 3.1669;
  return Math.max(0, Math.min(100, a));
}

export function fmtEval(w: Score): string {
  if (w.mate) {
    const abs = Math.abs(w.v);
    const n = abs >= 1000 ? '' : String(abs);
    return (w.v < 0 ? '-#' : '#') + n;
  }
  const val = w.v / 100;
  if (Math.abs(val) < 0.005) return '0.00';
  return (val > 0 ? '+' : '') + val.toFixed(2);
}

export function fmtEvalShort(w: Score): string {
  if (w.mate) {
    const abs = Math.abs(w.v);
    const n = abs >= 1000 ? '' : String(abs);
    return (w.v < 0 ? '-M' : 'M') + n;
  }
  const val = w.v / 100;
  if (Math.abs(val) < 0.05) return '0.0';
  return (val > 0 ? '+' : '') + val.toFixed(1);
}

export function evalWords(wpForSide: number, side: string, other: string): string {
  if (wpForSide >= 80) return `${side} is winning`;
  if (wpForSide >= 65) return `${side} is clearly better`;
  if (wpForSide >= 55) return `${side} is slightly better`;
  if (wpForSide > 45) return 'the position is roughly equal';
  if (wpForSide > 35) return `${other} is slightly better`;
  if (wpForSide > 20) return `${other} is clearly better`;
  return `${other} is winning`;
}

export const CLS_BRILLIANT = 'Brilliant';
export const CLS_GREAT = 'Great';
export const CLS_BEST = 'Best';
export const CLS_EXCELLENT = 'Excellent';
export const CLS_GOOD = 'Good';
export const CLS_BOOK = 'Book';
export const CLS_INACC = 'Inaccuracy';
export const CLS_MISTAKE = 'Mistake';
export const CLS_BLUNDER = 'Blunder';

export const CLS_ORDER = [
  CLS_BRILLIANT,
  CLS_GREAT,
  CLS_BEST,
  CLS_EXCELLENT,
  CLS_GOOD,
  CLS_BOOK,
  CLS_INACC,
  CLS_MISTAKE,
  CLS_BLUNDER,
] as const;

export type Classification = (typeof CLS_ORDER)[number];

export function isBadCls(c: string): boolean {
  return c === CLS_INACC || c === CLS_MISTAKE || c === CLS_BLUNDER;
}

export function clsColor(c: string): string {
  switch (c) {
    case CLS_BRILLIANT: return '#1bb3c9';
    case CLS_GREAT: return '#5c9bf5';
    case CLS_BEST: return '#6cbf3c';
    case CLS_EXCELLENT: return '#8cc152';
    case CLS_GOOD: return '#5aa0d8';
    case CLS_BOOK: return '#c8a46e';
    case CLS_INACC: return '#e6b800';
    case CLS_MISTAKE: return '#ef8a17';
    default: return '#e0443a';
  }
}

export function clsSymbol(c: string): string {
  switch (c) {
    case CLS_BRILLIANT: return '!!';
    case CLS_GREAT: return '!';
    case CLS_INACC: return '?!';
    case CLS_MISTAKE: return '?';
    case CLS_BLUNDER: return '??';
    default: return '';
  }
}

export function clsBadge(c: string): string {
  switch (c) {
    case CLS_BRILLIANT: return '!!';
    case CLS_GREAT: return '!';
    case CLS_BEST: return '★';
    case CLS_EXCELLENT: return '✓';
    case CLS_BOOK: return '≡';
    case CLS_GOOD: return '';
    default: return clsSymbol(c);
  }
}

export function clsIndex(c: string): number {
  const i = (CLS_ORDER as readonly string[]).indexOf(c);
  return i >= 0 ? i : 2;
}

export interface EngineLine {
  score: Score; // side-to-move POV
  pv: string[]; // UCI moves
  depth: number;
}

export interface Analysis {
  lines: EngineLine[];
  depth: number;
}

export interface AltLine {
  uci: string;
  from: string;
  to: string;
  san: string;
  idea: string;
  line: string;
  score: Score; // mover's POV
  wp: number;
  pv: string[];
}

export interface Review {
  ply: number;
  mover: Color;
  fullmove: number;
  from: string;
  to: string;
  uci: string;
  san: string;
  bestUci: string;
  bestFrom: string;
  bestTo: string;
  bestSan: string;
  cls: string;
  theme: string;
  themes: string[];
  bestLinePv: string;
  sBest: Score;   // mover's POV
  sPlayed: Score; // mover's POV
  wpBest: number;
  wpPlayed: number;
  drop: number;
  wpSecond: number;
  isBest: boolean;
  onlyLegal: boolean;
  missedMate: boolean;
  cpLoss: number;
  legalCount: number;
  sacPoints: number;
  summary: string;
  special: string;
  what: string[];
  why: string[];
  fix: string[];
  threatsBefore: string[];
  threatsAfter: string[];
  idea: string[];
  lesson: string;
  think: string;
  evalBeforePlain: string;
  evalAfterPlain: string;
  terms: string[];
  bestPv: string[];
  afterPv: string[];
  alts: AltLine[];
  book: boolean;
  leftBook: boolean;
  openingName: string;
  eco: string;
  openingIdea: string;
  theoryMoves: string[];
  beforeFen: string;
  accuracy: number;
}

export interface Arrow {
  from: string;
  to: string;
  color: string;
}

export interface Voice {
  S: string;
  P: string;
  O: string;
  lvl: Level;
  you: boolean;
}

export function voiceYou(lvl: Level = 1): Voice {
  return { S: 'You', P: 'your', O: 'your opponent', lvl, you: true };
}

export function voiceSide(c: Color, lvl: Level = 1): Voice {
  const name = c === 'w' ? 'White' : 'Black';
  const opp = c === 'w' ? 'Black' : 'White';
  return { S: name, P: `${name}'s`, O: opp, lvl, you: false };
}

export function cap(s: string): string {
  return s ? s[0].toUpperCase() + s.slice(1) : s;
}

export function joinAnd(v: string[]): string {
  if (v.length === 0) return '';
  if (v.length === 1) return v[0];
  if (v.length === 2) return `${v[0]} and ${v[1]}`;
  return `${v.slice(0, -1).join(', ')} and ${v[v.length - 1]}`;
}

export function colorName(c: Color): string {
  return c === 'w' ? 'White' : 'Black';
}

export function pieceName(t: PieceType): string {
  switch (t) {
    case 'p': return 'pawn';
    case 'n': return 'knight';
    case 'b': return 'bishop';
    case 'r': return 'rook';
    case 'q': return 'queen';
    case 'k': return 'king';
  }
}

export function pieceValue(t: PieceType): number {
  switch (t) {
    case 'p': return 1;
    case 'n': return 3;
    case 'b': return 3;
    case 'r': return 5;
    case 'q': return 9;
    case 'k': return 0;
  }
}

export function matWords(d: number): string {
  const a = Math.abs(d);
  switch (a) {
    case 0: return 'no material';
    case 1: return 'a pawn';
    case 2: return "two pawns' worth of material";
    case 3: return 'a knight or bishop (3 points)';
    case 4: return 'four points of material';
    case 5: return 'a rook (5 points)';
    case 6: return 'six points of material';
    case 9: return 'a queen (9 points)';
    default: return `${a} points of material`;
  }
}

export function moveLabel(r: Pick<Review, 'mover' | 'fullmove' | 'san'>): string {
  return `${r.fullmove}${r.mover === 'w' ? '. ' : '... '}${r.san}`;
}

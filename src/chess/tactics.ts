import { Chess, Move, Square } from 'chess.js';
import {
  Color,
  PieceType,
  cap,
  joinAnd,
  pieceName,
  pieceValue,
} from './types';

export interface Threat {
  from: string;
  to: string;
  uci: string;
  san: string;
  text: string;
  gain: number;
  isMate: boolean;
}

export interface PinInfo {
  pinner: string;
  pinned: string;
  behind: string;
  absolute: boolean;
}

export interface PosFeatures {
  castled: boolean;
  develop: number;
  mobility: number;
  pair: boolean;
  passed: number;
  kingRank: number;
  pawnShield: number;
}

export function uciOf(m: Pick<Move, 'from' | 'to' | 'promotion'>): string {
  return m.from + m.to + (m.promotion || '');
}

export function parseUciMove(chess: Chess, uci: string): Move | null {
  if (!uci || uci.length < 4) return null;
  try {
    return chess.move({
      from: uci.slice(0, 2) as Square,
      to: uci.slice(2, 4) as Square,
      promotion: uci[4] as PieceType | undefined,
    });
  } catch {
    return null;
  }
}

export function findLegalMove(fen: string, uci: string): Move | null {
  const chess = new Chess(fen);
  const legal = chess.moves({ verbose: true });
  return legal.find((m) => uciOf(m) === uci) ?? null;
}

export function matTotal(chess: Chess, c: Color): number {
  let t = 0;
  for (const row of chess.board()) {
    for (const pc of row) {
      if (pc && pc.color === c) t += pieceValue(pc.type);
    }
  }
  return t;
}

export function matDiff(fenOrChess: string | Chess, c: Color): number {
  const chess = typeof fenOrChess === 'string' ? new Chess(fenOrChess) : fenOrChess;
  const opp: Color = c === 'w' ? 'b' : 'w';
  return matTotal(chess, c) - matTotal(chess, opp);
}

export function nonPawnMaterial(fenOrChess: string | Chess): number {
  const chess = typeof fenOrChess === 'string' ? new Chess(fenOrChess) : fenOrChess;
  let t = 0;
  for (const row of chess.board()) {
    for (const pc of row) {
      if (pc && pc.type !== 'p' && pc.type !== 'k') t += pieceValue(pc.type);
    }
  }
  return t;
}

export function phaseOf(fen: string): 0 | 1 | 2 {
  const chess = new Chess(fen);
  const full = parseInt(fen.split(' ')[5] || '1', 10);
  const npm = nonPawnMaterial(chess);
  if (full <= 10 && npm > 24) return 0; // opening
  if (npm <= 20) return 2;              // endgame
  return 1;                             // middlegame
}

export function asIfToMove(fen: string, side: Color): string {
  const parts = fen.split(' ');
  if (parts[1] === side) return fen;
  parts[1] = side;
  parts[3] = '-'; // clear ep when flipping turn
  return parts.join(' ');
}

export function sqFile(sq: string): number { return sq.charCodeAt(0) - 97; }
export function sqRank(sq: string): number { return sq.charCodeAt(1) - 49; }
export function mkSq(f: number, r: number): Square { return (String.fromCharCode(97 + f) + String(r + 1)) as Square; }

export function pieceOn(chess: Chess, sq: string): string {
  const p = chess.get(sq as Square);
  if (!p) return `square ${sq}`;
  return `${pieceName(p.type)} on ${sq}`;
}

export function pawnOnFile(chess: Chess, file: number, side: Color): boolean {
  for (let r = 0; r < 8; r++) {
    const p = chess.get(mkSq(file, r));
    if (p && p.color === side && p.type === 'p') return true;
  }
  return false;
}

export function passedPawn(chess: Chess, sq: string, side: Color): boolean {
  const f = sqFile(sq);
  const r = sqRank(sq);
  const opp: Color = side === 'w' ? 'b' : 'w';
  for (let df = -1; df <= 1; df++) {
    const nf = f + df;
    if (nf < 0 || nf > 7) continue;
    if (side === 'w') {
      for (let nr = r + 1; nr < 8; nr++) {
        const p = chess.get(mkSq(nf, nr));
        if (p && p.color === opp && p.type === 'p') return false;
      }
    } else {
      for (let nr = r - 1; nr >= 0; nr--) {
        const p = chess.get(mkSq(nf, nr));
        if (p && p.color === opp && p.type === 'p') return false;
      }
    }
  }
  return true;
}

export function features(fen: string, side: Color): PosFeatures {
  const chess = new Chess(fen);
  const backRank = side === 'w' ? 0 : 7;
  let kingSq = '';
  let bishops = 0;
  let develop = 0;
  let passed = 0;
  let pawnShield = 0;

  for (let r = 0; r < 8; r++) {
    for (let f = 0; f < 8; f++) {
      const sq = mkSq(f, r);
      const p = chess.get(sq);
      if (!p || p.color !== side) continue;
      if (p.type === 'k') kingSq = sq;
      if (p.type === 'b') bishops++;
      if ((p.type === 'n' || p.type === 'b') && r !== backRank) develop++;
      if (p.type === 'p' && passedPawn(chess, sq, side)) passed++;
    }
  }

  const kf = kingSq ? sqFile(kingSq) : 4;
  const kr = kingSq ? sqRank(kingSq) : backRank;
  const castled = kr === backRank && (kf === 6 || kf === 2);

  const shieldRank = side === 'w' ? kr + 1 : kr - 1;
  if (shieldRank >= 0 && shieldRank <= 7) {
    for (let df = -1; df <= 1; df++) {
      const nf = kf + df;
      if (nf >= 0 && nf <= 7) {
        const p = chess.get(mkSq(nf, shieldRank));
        if (p && p.color === side && p.type === 'p') pawnShield++;
      }
    }
  }

  const mobChess = new Chess(asIfToMove(fen, side));
  const mobility = mobChess.moves().length;

  return { castled, develop, mobility, pair: bishops >= 2, passed, kingRank: kr, pawnShield };
}

/** Static Exchange Evaluation on a move (returns net pawn-value gain for mover) */
export function see(fen: string, m: Move): number {
  const chess = new Chess(fen);
  const target = chess.get(m.to);
  if (!target && !m.flags.includes('e')) return 0;
  const initialGain = m.flags.includes('e') ? 1 : pieceValue(target!.type);
  const promoGain = m.promotion ? pieceValue(m.promotion) - 1 : 0;

  const after = new Chess(fen);
  const mv = parseUciMove(after, uciOf(m));
  if (!mv) return 0;

  const gain: number[] = [initialGain + promoGain];
  let curValue = m.promotion ? pieceValue(m.promotion) : pieceValue(m.piece);

  for (let depth = 1; depth < 12; depth++) {
    const recaptures = after
      .moves({ verbose: true })
      .filter((x) => x.to === m.to && x.captured);
    if (recaptures.length === 0) break;
    recaptures.sort((a, b) => pieceValue(a.piece) - pieceValue(b.piece));
    const best = recaptures[0];
    gain.push(curValue - gain[depth - 1]);
    curValue = best.promotion ? pieceValue(best.promotion) : pieceValue(best.piece);
    after.move(best);
  }

  for (let i = gain.length - 1; i > 0; i--) {
    gain[i - 1] = -Math.max(-gain[i - 1], gain[i]);
  }
  return gain[0];
}

/** Pieces of color `c` that the opponent could win by capturing right now (SEE >= 1) */
export function loosePieces(fen: string, c: Color): string[] {
  const chess = new Chess(fen);
  if (chess.isCheck() && chess.turn() === c) return [];
  const opp: Color = c === 'w' ? 'b' : 'w';
  const oppFen = asIfToMove(fen, opp);
  const oppChess = new Chess(oppFen);
  // Check opponent's king safety in hypothetical position
  if (oppChess.isCheck()) return [];

  const found = new Set<string>();
  const moves = oppChess.moves({ verbose: true });
  for (const m of moves) {
    if (!m.captured) continue;
    const victim = oppChess.get(m.to);
    if (!victim || victim.color !== c || victim.type === 'k') continue;
    if (see(oppFen, m) >= 1) found.add(m.to);
  }
  return Array.from(found);
}

/** Find absolute and relative pins against color `victim` */
export function findPins(fen: string, victim: Color): PinInfo[] {
  const chess = new Chess(fen);
  const opp: Color = victim === 'w' ? 'b' : 'w';
  const dirs = [
    [1, 0], [-1, 0], [0, 1], [0, -1],
    [1, 1], [1, -1], [-1, 1], [-1, -1],
  ];
  const out: PinInfo[] = [];

  for (let r = 0; r < 8; r++) {
    for (let f = 0; f < 8; f++) {
      const sq = mkSq(f, r);
      const p = chess.get(sq);
      if (!p || p.color !== opp) continue;
      if (p.type !== 'r' && p.type !== 'b' && p.type !== 'q') continue;
      for (const [df, dr] of dirs) {
        const diag = df !== 0 && dr !== 0;
        if (p.type === 'r' && diag) continue;
        if (p.type === 'b' && !diag) continue;
        let nf = f + df, nr = r + dr;
        let first = '';
        while (nf >= 0 && nf < 8 && nr >= 0 && nr < 8) {
          const curSq = mkSq(nf, nr);
          const cp = chess.get(curSq);
          if (cp) {
            if (cp.color === opp) break;
            if (!first) {
              first = curSq;
            } else {
              const firstP = chess.get(first as Square)!;
              if (cp.type === 'k') {
                out.push({ pinner: sq, pinned: first, behind: curSq, absolute: true });
              } else if (pieceValue(cp.type) > pieceValue(firstP.type) && pieceValue(cp.type) >= 5) {
                out.push({ pinner: sq, pinned: first, behind: curSq, absolute: false });
              }
              break;
            }
          }
          nf += df;
          nr += dr;
        }
      }
    }
  }
  return out;
}

/** Find immediate forks created by move `m` played from `fen` */
export function findForkTargets(fen: string, m: Move): string[] {
  const after = new Chess(fen);
  const mv = parseUciMove(after, uciOf(m));
  if (!mv) return [];
  const mover = mv.color;
  const opp: Color = mover === 'w' ? 'b' : 'w';
  const movedSq = mv.to;
  const movedPiece = after.get(movedSq);
  if (!movedPiece) return [];

  const afterMoverTurn = new Chess(asIfToMove(after.fen(), mover));
  const attacks = afterMoverTurn
    .moves({ verbose: true, square: movedSq })
    .filter((x) => {
      const target = afterMoverTurn.get(x.to);
      if (!target || target.color !== opp) return false;
      if (target.type === 'k') return true;
      return pieceValue(target.type) >= pieceValue(movedPiece.type) || see(afterMoverTurn.fen(), x) >= 1;
    });

  const uniqueTargets = new Map<string, string>();
  for (const a of attacks) {
    const t = afterMoverTurn.get(a.to)!;
    uniqueTargets.set(a.to, `${pieceName(t.type)} on ${a.to}`);
  }

  // Also detect check directly
  if (after.isCheck()) {
    for (let r = 0; r < 8; r++) {
      for (let f = 0; f < 8; f++) {
        const s = mkSq(f, r);
        const p = after.get(s);
        if (p && p.color === opp && p.type === 'k') {
          if (after.isAttacked(s, mover)) {
            uniqueTargets.set(s, `king on ${s}`);
          }
        }
      }
    }
  }

  return uniqueTargets.size >= 2 ? Array.from(uniqueTargets.values()).slice(0, 3) : [];
}

/** Immediate threats the opponent would have if it were their turn in `fen` */
export function threatsAgainst(fen: string, defender: Color, max = 3): Threat[] {
  const opp: Color = defender === 'w' ? 'b' : 'w';
  const oppFen = asIfToMove(fen, opp);
  const oppChess = new Chess(oppFen);
  if (oppChess.isCheck()) return [];

  const threats: Threat[] = [];
  const moves = oppChess.moves({ verbose: true });

  for (const m of moves) {
    const copy = new Chess(oppFen);
    copy.move(m);
    if (copy.isCheckmate()) {
      threats.push({
        from: m.from,
        to: m.to,
        uci: uciOf(m),
        san: m.san,
        text: `threatens checkmate with ${m.san}`,
        gain: 100,
        isMate: true,
      });
      continue;
    }
    if (m.captured) {
      const gain = see(oppFen, m);
      if (gain >= 1) {
        const victim = oppChess.get(m.to);
        const vName = victim ? pieceName(victim.type) : 'pawn';
        threats.push({
          from: m.from,
          to: m.to,
          uci: uciOf(m),
          san: m.san,
          text: `threatens to win the ${vName} on ${m.to} with ${m.san}`,
          gain,
          isMate: false,
        });
      }
    } else {
      const forks = findForkTargets(oppFen, m);
      if (forks.length >= 2) {
        threats.push({
          from: m.from,
          to: m.to,
          uci: uciOf(m),
          san: m.san,
          text: `threatens ${m.san}, forking ${joinAnd(forks)}`,
          gain: 3,
          isMate: false,
        });
      }
    }
  }

  threats.sort((a, b) => (b.isMate ? 1 : 0) - (a.isMate ? 1 : 0) || b.gain - a.gain);
  const dedup: Threat[] = [];
  const seen = new Set<string>();
  for (const t of threats) {
    if (seen.has(t.to) && !t.isMate) continue;
    seen.add(t.to);
    dedup.push(t);
    if (dedup.length >= max) break;
  }
  return dedup;
}

/** Identify a recognizable checkmate pattern in a checkmated position */
export function matePattern(fen: string): { name: string; detail: string } {
  const chess = new Chess(fen);
  if (!chess.isCheckmate()) return { name: '', detail: '' };
  const loser = chess.turn();
  const opp: Color = loser === 'w' ? 'b' : 'w';
  let kSq = '';
  for (let r = 0; r < 8; r++) {
    for (let f = 0; f < 8; f++) {
      const s = mkSq(f, r);
      const p = chess.get(s);
      if (p && p.color === loser && p.type === 'k') kSq = s;
    }
  }
  if (!kSq) return { name: '', detail: '' };
  const kr = sqRank(kSq);
  const kf = sqFile(kSq);
  const backRank = loser === 'w' ? 0 : 7;

  // Check if surrounded by own pieces (smothered)
  let adjOwn = 0, adjTotal = 0;
  for (let df = -1; df <= 1; df++) {
    for (let dr = -1; dr <= 1; dr++) {
      if (!df && !dr) continue;
      const nf = kf + df, nr = kr + dr;
      if (nf < 0 || nf > 7 || nr < 0 || nr > 7) continue;
      adjTotal++;
      const p = chess.get(mkSq(nf, nr));
      if (p && p.color === loser) adjOwn++;
    }
  }
  if (adjTotal > 0 && adjOwn === adjTotal) {
    return { name: 'a smothered mate.', detail: 'The king is completely trapped by its own pieces.' };
  }

  // Back-rank mate check
  if (kr === backRank) {
    const fwd = loser === 'w' ? 1 : -1;
    let pawnWall = 0;
    for (let df = -1; df <= 1; df++) {
      const nf = kf + df;
      if (nf >= 0 && nf < 8) {
        const p = chess.get(mkSq(nf, kr + fwd));
        if (p && p.color === loser && p.type === 'p') pawnWall++;
      }
    }
    if (pawnWall >= 2) {
      return { name: 'a back-rank mate.', detail: 'The king had no flight square (luft) behind its own pawns.' };
    }
  }

  const oppRooks = chess.board().flat().filter((p) => p && p.color === opp && p.type === 'r').length;
  const oppQueens = chess.board().flat().filter((p) => p && p.color === opp && p.type === 'q').length;
  if (oppRooks >= 2 && oppQueens === 0) {
    return { name: 'a ladder mate.', detail: 'Two rooks push the king to the edge.' };
  }
  return { name: '', detail: '' };
}

/** Human-readable, verified descriptions of what a move does */
export function describeMove(fen: string, m: Move): string[] {
  const out: string[] = [];
  const chess = new Chess(fen);
  const after = new Chess(fen);
  after.move(m);
  const mover = m.color;
  const opp: Color = mover === 'w' ? 'b' : 'w';
  const backRank = mover === 'w' ? 0 : 7;

  if (after.isCheckmate()) {
    const mp = matePattern(after.fen());
    out.push(`delivers checkmate${mp.name ? ` (${mp.name.replace(/\.$/, '')})` : ''}`);
    return out;
  }

  if (m.flags.includes('k')) out.push('castles kingside, tucking the king away and bringing the rook out');
  else if (m.flags.includes('q')) out.push('castles queenside, protecting the king and activating the rook');

  if (m.promotion) out.push(`promotes the pawn to a ${pieceName(m.promotion)}`);

  if (m.captured) {
    const capName = m.flags.includes('e') ? 'pawn' : pieceName(m.captured);
    const gain = see(fen, m);
    if (gain >= 2) out.push(`wins a ${capName} on ${m.to}`);
    else out.push(`captures the ${capName} on ${m.to}`);
  }

  if (after.isCheck()) out.push('gives check');

  const forks = findForkTargets(fen, m);
  if (forks.length >= 2) {
    out.push(`forks the ${joinAnd(forks)}`);
  }

  // New pins created
  const pinsBefore = findPins(fen, opp).length;
  const pinsAfter = findPins(after.fen(), opp);
  if (pinsAfter.length > pinsBefore) {
    const p = pinsAfter[pinsAfter.length - 1];
    out.push(`pins the ${pieceOn(after, p.pinned)} to the ${pieceOn(after, p.behind)}`);
  }

  // Development
  if ((m.piece === 'n' || m.piece === 'b') && sqRank(m.from) === backRank && sqRank(m.to) !== backRank) {
    out.push(`develops the ${pieceName(m.piece)} to ${m.to}`);
  }

  // Central pawn push
  if (m.piece === 'p' && ['d4', 'e4', 'd5', 'e5'].includes(m.to)) {
    out.push(`claims space in the centre on ${m.to}`);
  }

  // Passed pawn push
  if (m.piece === 'p' && passedPawn(after, m.to, mover)) {
    const r = sqRank(m.to);
    const adv = mover === 'w' ? r >= 4 : r <= 3;
    if (adv) out.push(`pushes the passed pawn to ${m.to}`);
  }

  // Open file rook move
  if (m.piece === 'r') {
    const fl = sqFile(m.to);
    if (!pawnOnFile(chess, fl, mover) && !pawnOnFile(chess, fl, opp)) {
      out.push(`places the rook on the open ${m.to[0]}-file`);
    }
  }

  // Checks if this move defends a previously loose piece
  const looseB = loosePieces(fen, mover);
  if (looseB.includes(m.from) && !loosePieces(after.fen(), mover).includes(m.to)) {
    out.push(`saves the ${pieceName(m.piece)} from capture`);
  }

  return out;
}

export function pvLine(fen: string, pv: string[], maxPlies = 6): string {
  const chess = new Chess(fen);
  const parts: string[] = [];
  for (let i = 0; i < pv.length && i < maxPlies; i++) {
    const mv = parseUciMove(chess, pv[i]);
    if (!mv) break;
    const moveNum = chess.moveNumber() - (mv.color === 'b' ? 0 : 0);
    if (mv.color === 'w') {
      parts.push(`${moveNum}. ${mv.san}`);
    } else if (i === 0) {
      parts.push(`${moveNum}... ${mv.san}`);
    } else {
      parts.push(mv.san);
    }
  }
  return parts.join(' ');
}

export function playPv(fen: string, pv: string[], maxPlies = 8): string {
  const chess = new Chess(fen);
  for (let i = 0; i < pv.length && i < maxPlies; i++) {
    if (!parseUciMove(chess, pv[i])) break;
  }
  return chess.fen();
}

export function describePosition(fen: string, lvl: 0 | 1 | 2): string {
  const chess = new Chess(fen);
  const md = matDiff(chess, 'w');
  const fw = features(fen, 'w');
  const fb = features(fen, 'b');
  const bits: string[] = [];
  if (md === 0) bits.push('material is equal');
  else bits.push(`${md > 0 ? 'White' : 'Black'} is up ${Math.abs(md)} point${Math.abs(md) === 1 ? '' : 's'}`);
  if (fw.castled !== fb.castled) {
    bits.push(`${fw.castled ? 'White' : 'Black'} has castled`);
  }
  if (lvl >= 1 && Math.abs(fw.develop - fb.develop) >= 2) {
    bits.push(`${fw.develop > fb.develop ? 'White' : 'Black'} leads in development`);
  }
  return cap(joinAnd(bits)) + '.';
}

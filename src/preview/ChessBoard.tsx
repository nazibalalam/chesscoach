import React from 'react';
import type { BoardPalette, CoachPalette } from './themes';
import type { BoardArrow } from './coachHelper';
import wP from '../assets/pieces/wP.svg';
import wN from '../assets/pieces/wN.svg';
import wB from '../assets/pieces/wB.svg';
import wR from '../assets/pieces/wR.svg';
import wQ from '../assets/pieces/wQ.svg';
import wK from '../assets/pieces/wK.svg';
import bP from '../assets/pieces/bP.svg';
import bN from '../assets/pieces/bN.svg';
import bB from '../assets/pieces/bB.svg';
import bR from '../assets/pieces/bR.svg';
import bQ from '../assets/pieces/bQ.svg';
import bK from '../assets/pieces/bK.svg';

const FILES = 'abcdefgh';

const PIECE_IMG: Record<string, string> = {
  P: wP,
  N: wN,
  B: wB,
  R: wR,
  Q: wQ,
  K: wK,
  p: bP,
  n: bN,
  b: bB,
  r: bR,
  q: bQ,
  k: bK,
};

export function parseFenGrid(fen: string): string[][] {
  const placement = fen.split(' ')[0] ?? '';
  const rows = placement.split('/');
  if (rows.length !== 8) return Array.from({ length: 8 }, () => Array(8).fill(''));
  return rows.map((row) => {
    const out: string[] = [];
    for (const ch of row) {
      if (ch >= '1' && ch <= '8') {
        for (let i = 0; i < Number(ch); i++) out.push('');
      } else {
        out.push(ch);
      }
    }
    while (out.length < 8) out.push('');
    return out.slice(0, 8);
  });
}

function PieceGlyphSvg({ piece }: { piece: string }) {
  const src = PIECE_IMG[piece];
  if (!src) return null;
  return (
    <img
      src={src}
      alt=""
      draggable={false}
      className="w-[90%] h-[90%] object-contain pointer-events-none select-none"
    />
  );
}

export function ChessBoard({
  fen,
  palette,
  flipped = false,
  interactive = true,
  lastFrom = '',
  lastTo = '',
  selectedSq = '',
  legalTargets = [],
  hintSq = '',
  marks = [],
  arrows = [],
  onSquareTap,
}: {
  fen: string;
  palette: CoachPalette;
  flipped?: boolean;
  interactive?: boolean;
  lastFrom?: string;
  lastTo?: string;
  selectedSq?: string;
  legalTargets?: string[];
  hintSq?: string;
  marks?: string[];
  arrows?: BoardArrow[];
  onSquareTap?: (sq: string) => void;
}) {
  const grid = parseFenGrid(fen);
  const legalSet = new Set(legalTargets);
  const markSet = new Set(marks);

  function sqCenter(sq: string): { x: number; y: number } | null {
    if (sq.length < 2) return null;
    const f = sq.charCodeAt(0) - 97;
    const r = Number(sq[1]) - 1;
    if (f < 0 || f > 7 || r < 0 || r > 7) return null;
    const col = flipped ? 7 - f : f;
    const row = flipped ? r : 7 - r;
    return { x: (col + 0.5) * 12.5, y: (row + 0.5) * 12.5 };
  }

  return (
    <div
      className="relative aspect-square w-full rounded-[6px] overflow-hidden border border-[var(--border)] select-none"
      role="grid"
      aria-label="Chessboard"
    >
      <div className="grid grid-cols-8 grid-rows-8 w-full h-full">
        {Array.from({ length: 64 }).map((_, idx) => {
          const dispRow = Math.floor(idx / 8);
          const dispCol = idx % 8;
          const fileIdx = flipped ? 7 - dispCol : dispCol;
          const rankIdx = flipped ? dispRow : 7 - dispRow; // 0 = rank 1, 7 = rank 8
          const sq = `${FILES[fileIdx]}${rankIdx + 1}`;
          const isLight = (fileIdx + rankIdx) % 2 === 1;
          const isLast = sq === lastFrom || sq === lastTo;
          const baseColor = isLast
            ? isLight
              ? palette.boardLastLight
              : palette.boardLastDark
            : isLight
            ? palette.boardLight
            : palette.boardDark;
          const piece = grid[7 - rankIdx]?.[fileIdx] ?? '';
          const showRank = dispCol === 0;
          const showFile = dispRow === 7;
          const coordCol = isLight ? palette.boardDark : palette.boardLight;

          return (
            <button
              key={sq}
              type="button"
              onClick={() => interactive && onSquareTap?.(sq)}
              style={{ backgroundColor: baseColor }}
              className={`relative flex items-center justify-center p-0 m-0 border-0 ${
                interactive ? 'cursor-pointer' : 'cursor-default'
              }`}
              aria-label={`${sq}${piece ? ` ${piece}` : ''}`}
            >
              {sq === selectedSq && (
                <span
                  className="absolute inset-0 pointer-events-none"
                  style={{ backgroundColor: palette.boardSelect, opacity: 0.42 }}
                />
              )}
              {sq === hintSq && (
                <span
                  className="absolute inset-0 pointer-events-none"
                  style={{ backgroundColor: palette.boardHint, opacity: 0.42 }}
                />
              )}
              {markSet.has(sq) && (
                <span
                  className="absolute inset-0 pointer-events-none"
                  style={{ backgroundColor: palette.warning, opacity: 0.36 }}
                />
              )}
              {showRank && (
                <span
                  className="absolute top-[2px] left-[3px] text-[8px] font-bold leading-none pointer-events-none"
                  style={{ color: coordCol }}
                >
                  {rankIdx + 1}
                </span>
              )}
              {showFile && (
                <span
                  className="absolute bottom-[2px] right-[3px] text-[8px] font-bold leading-none pointer-events-none"
                  style={{ color: coordCol }}
                >
                  {FILES[fileIdx]}
                </span>
              )}
              {piece && <PieceGlyphSvg piece={piece} />}
              {legalSet.has(sq) &&
                (piece ? (
                  <span className="absolute inset-[6%] rounded-full border-[3px] border-black/30 pointer-events-none" />
                ) : (
                  <span className="absolute w-[28%] h-[28%] rounded-full bg-black/25 pointer-events-none" />
                ))}
            </button>
          );
        })}
      </div>

      {/* SVG Arrows Overlay */}
      {arrows.length > 0 && (
        <svg viewBox="0 0 100 100" className="absolute inset-0 w-full h-full pointer-events-none">
          <defs>
            {arrows.map((a, i) => (
              <marker
                key={`m-${i}`}
                id={`ah-${i}-${a.color.replace('#', '')}`}
                markerWidth="4"
                markerHeight="4"
                refX="2.8"
                refY="2"
                orient="auto"
              >
                <path d="M0,0 L4,2 L0,4 Z" fill={a.color} fillOpacity="0.88" />
              </marker>
            ))}
          </defs>
          {arrows.map((a, i) => {
            const p1 = sqCenter(a.from);
            const p2 = sqCenter(a.to);
            if (!p1 || !p2 || (p1.x === p2.x && p1.y === p2.y)) return null;
            const dx = p2.x - p1.x;
            const dy = p2.y - p1.y;
            const len = Math.hypot(dx, dy);
            const shorten = 2.6;
            const ex = p2.x - (dx / len) * shorten;
            const ey = p2.y - (dy / len) * shorten;
            return (
              <line
                key={`l-${i}`}
                x1={p1.x}
                y1={p1.y}
                x2={ex}
                y2={ey}
                stroke={a.color}
                strokeOpacity="0.85"
                strokeWidth="1.9"
                strokeLinecap="round"
                markerEnd={`url(#ah-${i}-${a.color.replace('#', '')})`}
              />
            );
          })}
        </svg>
      )}
    </div>
  );
}

export function MiniBoardPreview({ board }: { board: BoardPalette }) {
  return (
    <div className="grid grid-cols-4 grid-rows-4 w-[44px] h-[44px] rounded-[6px] overflow-hidden">
      {Array.from({ length: 16 }).map((_, i) => {
        const r = Math.floor(i / 4);
        const c = i % 4;
        const isLight = (r + c) % 2 === 0;
        const col =
          r === 2 && c === 1
            ? board.lastLight
            : r === 1 && c === 1
            ? board.lastDark
            : isLight
            ? board.light
            : board.dark;
        return <div key={i} style={{ backgroundColor: col }} />;
      })}
    </div>
  );
}

export function PromotionModal({
  isWhite,
  onSelect,
  onCancel,
}: {
  isWhite: boolean;
  onSelect: (p: 'q' | 'r' | 'b' | 'n') => void;
  onCancel: () => void;
}) {
  const opts: { code: 'q' | 'r' | 'b' | 'n'; name: string }[] = [
    { code: 'q', name: 'Queen' },
    { code: 'r', name: 'Rook' },
    { code: 'b', name: 'Bishop' },
    { code: 'n', name: 'Knight' },
  ];
  const bg = isWhite ? '#3A414A' : '#E6E3DC';
  return (
    <div className="absolute inset-0 z-50 bg-black/55 flex items-center justify-center p-4">
      <div className="w-full max-w-[320px] rounded-[14px] bg-[var(--surface-el)] border border-[var(--border)] p-4 space-y-3">
        <div className="text-[16px] font-semibold text-[var(--text-1)]">Promote pawn</div>
        <div className="grid grid-cols-4 gap-2">
          {opts.map((o) => (
            <button
              key={o.code}
              type="button"
              onClick={() => onSelect(o.code)}
              className="flex flex-col items-center gap-1 cursor-pointer hover:opacity-90"
            >
              <div
                className="w-12 h-12 rounded-[10px] flex items-center justify-center"
                style={{ backgroundColor: bg }}
              >
                <PieceGlyphSvg piece={isWhite ? o.code.toUpperCase() : o.code} />
              </div>
              <span className="text-[11px] text-[var(--text-2)]">{o.name}</span>
            </button>
          ))}
        </div>
        <div className="flex justify-end">
          <button
            type="button"
            onClick={onCancel}
            className="text-[13px] font-medium text-[var(--text-2)] px-3 py-1.5 cursor-pointer"
          >
            Cancel
          </button>
        </div>
      </div>
    </div>
  );
}

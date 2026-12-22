import React from 'react';
import type { BoardPalette, CoachPalette } from './themes';
import type { BoardArrow } from './coachHelper';

const FILES = 'abcdefgh';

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
  const isWhite = piece === piece.toUpperCase();
  const type = piece.toLowerCase();
  const fill = isWhite ? '#FDFBF7' : '#222120';
  const stroke = isWhite ? '#171717' : '#EFECE6';
  const inner = isWhite ? '#171717' : '#EAE6DF';

  switch (type) {
    case 'p':
      return (
        <svg viewBox="0 0 45 45" className="w-[84%] h-[84%] pointer-events-none select-none">
          <path
            d="M22.5 9c-2.21 0-4 1.79-4 4 0 .89.29 1.71.78 2.38C17.33 16.5 16 18.59 16 21c0 2.03.94 3.84 2.41 5.03-3 1.06-7.41 5.55-7.41 13.47h23c0-7.92-4.41-12.41-7.41-13.47 1.47-1.19 2.41-3 2.41-5.03 0-2.41-1.33-4.5-3.28-5.62.49-.67.78-1.49.78-2.38 0-2.21-1.79-4-4-4z"
            fill={fill}
            stroke={stroke}
            strokeWidth="1.6"
            strokeLinecap="round"
            strokeLinejoin="round"
          />
        </svg>
      );
    case 'r':
      return (
        <svg viewBox="0 0 45 45" className="w-[84%] h-[84%] pointer-events-none select-none">
          <g fill={fill} stroke={stroke} strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round">
            <path d="M9 39h27v-3H9v3zM12 36v-4h21v4H12zM11 14V9h4v2h5V9h5v2h5V9h4v5" />
            <path d="M34 14l-3 3H14l-3-3" />
            <path d="M31 17v12.5H14V17" />
            <path d="M31 29.5l1.5 2.5h-20l1.5-2.5" />
            <path d="M11 14h23" fill="none" stroke={inner} strokeWidth="1.2" />
          </g>
        </svg>
      );
    case 'n':
      return (
        <svg viewBox="0 0 45 45" className="w-[84%] h-[84%] pointer-events-none select-none">
          <g fill={fill} stroke={stroke} strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round">
            <path d="M22 10c10.5 1 16.5 8 16 29H15c0-9 10-6.5 8-21" />
            <path d="M24 18c.38 2.91-5.55 7.37-8 9-3 2-2.82 4.34-5 4-1.04-.94 1.41-3.04 0-3-1 0 .19 1.23-1 2-1 0-4 1-4-4 0-2 6-12 6-12s1.89-1.9 2-3.5c-.73-.99-.5-2-.5-3 1-1 3 2.5 3 2.5h2s.78-1.99 2.5-3c1 0 1 3 1 3" />
            <circle cx="15" cy="15.5" r="0.8" fill={inner} stroke="none" />
          </g>
        </svg>
      );
    case 'b':
      return (
        <svg viewBox="0 0 45 45" className="w-[84%] h-[84%] pointer-events-none select-none">
          <g fill={fill} stroke={stroke} strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round">
            <path d="M9 36c3.39-.97 10.11.43 13.5-2 3.39 2.43 10.11 1.03 13.5 2 0 0 1.65.54 3 2-.68.97-1.65.99-3 .5-3.39-.97-10.11.46-13.5-1-3.39 1.46-10.11.03-13.5 1-1.35.49-2.32.47-3-.5 1.35-1.94 3-2 3-2z" />
            <path d="M15 32c2.5 2.5 12.5 2.5 15 0 .5-1.5 0-2 0-2 0-2.5-2.5-4-2.5-4 5.5-1.5 6-11.5-5-15.5-11 4-10.5 14-5 15.5 0 0-2.5 1.5-2.5 4 0 0-.5.5 0 2z" />
            <circle cx="22.5" cy="8" r="2.5" />
            <path d="M17.5 26h10M15 30h15m-7.5-14.5v5M20 18h5" fill="none" stroke={inner} strokeWidth="1.3" />
          </g>
        </svg>
      );
    case 'q':
      return (
        <svg viewBox="0 0 45 45" className="w-[84%] h-[84%] pointer-events-none select-none">
          <g fill={fill} stroke={stroke} strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round">
            <circle cx="6" cy="12" r="2" />
            <circle cx="14" cy="9" r="2" />
            <circle cx="22.5" cy="8" r="2" />
            <circle cx="31" cy="9" r="2" />
            <circle cx="39" cy="12" r="2" />
            <path d="M9 26c8.5-1.5 21-1.5 27 0l2-12-7 11V11l-5.5 13.5-3-15-3 15-5.5-14V25L7 14l2 12z" />
            <path d="M9 26c0 2 1.5 2 2.5 4 1 1.5 1 1 .5 3.5-1.5 1-1.5 2.5-1.5 2.5-1.5 1.5.5 2.5.5 2.5 6.5 1 16.5 1 23 0 0 0 1.5-1 0-2.5 0 0 .5-1.5-1-2.5-.5-2.5-.5-2 .5-3.5 1-2 2.5-2 2.5-4-8.5-1.5-18.5-1.5-27 0z" />
            <path d="M11.5 30c3.5-1 18.5-1 22 0M12 33.5c6-1 15-1 21 0" fill="none" stroke={inner} strokeWidth="1.2" />
          </g>
        </svg>
      );
    case 'k':
      return (
        <svg viewBox="0 0 45 45" className="w-[84%] h-[84%] pointer-events-none select-none">
          <g fill={fill} stroke={stroke} strokeWidth="1.5" strokeLinecap="round" strokeLinejoin="round">
            <path d="M22.5 11.63V6M20 8h5" fill="none" />
            <path d="M22.5 25s4.5-7.5 3-10.5c0 0-1-2.5-3-2.5s-3 2.5-3 2.5c-1.5 3 3 10.5 3 10.5" />
            <path d="M11.5 37c5.5 3.5 15.5 3.5 21 0v-7s9-4.5 6-10.5c-4-6.5-13.5-3.5-16 4V27v-3.5c-3.5-7.5-13-10.5-16-4-3 6 5 10 5 10V37z" />
            <path d="M11.5 30c5.5-3 15.5-3 21 0M11.5 33.5c5.5-3 15.5-3 21 0M11.5 37c5.5-3 15.5-3 21 0" fill="none" stroke={inner} strokeWidth="1.2" />
          </g>
        </svg>
      );
    default:
      return null;
  }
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

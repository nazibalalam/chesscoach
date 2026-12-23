import React from 'react';
import type { CoachPalette } from './themes';

export function SegmentedControl<T extends string>({
  items,
  selected,
  onSelect,
}: {
  items: { id: T; label: string }[];
  selected: T;
  onSelect: (id: T) => void;
}) {
  return (
    <div
      className="flex w-full h-[38px] p-[3px] gap-[2px] rounded-[10px] border border-[var(--border)] bg-[var(--surface-el)]"
      role="tablist"
    >
      {items.map((item) => {
        const active = item.id === selected;
        return (
          <button
            key={item.id}
            type="button"
            role="tab"
            aria-selected={active}
            onClick={() => onSelect(item.id)}
            className={`flex-1 h-full px-1 text-[12px] rounded-[7px] truncate transition-colors whitespace-nowrap cursor-pointer ${
              active
                ? 'bg-[var(--surface)] text-[var(--accent)] font-semibold border border-[var(--border)]'
                : 'text-[var(--text-2)] font-medium border border-transparent hover:text-[var(--text-1)]'
            }`}
          >
            {item.label}
          </button>
        );
      })}
    </div>
  );
}

export function StackedChoiceRow({
  title,
  subtitle,
  highlighted = false,
  onClick,
}: {
  title: string;
  subtitle?: string;
  highlighted?: boolean;
  onClick: () => void;
}) {
  return (
    <button
      type="button"
      onClick={onClick}
      className={`w-full text-left rounded-[10px] px-3.5 py-3 transition-colors cursor-pointer ${
        highlighted
          ? 'bg-[var(--accent-soft)] text-[var(--accent)]'
          : 'bg-[var(--surface-hi)] text-[var(--text-1)] hover:opacity-90'
      }`}
    >
      <div className="text-[14px] font-semibold truncate">{title}</div>
      {subtitle && (
        <div className="text-[12px] text-[var(--text-2)] truncate mt-0.5">{subtitle}</div>
      )}
    </button>
  );
}

export function CompactActionButton({
  label,
  primary = false,
  disabled = false,
  className = '',
  onClick,
}: {
  label: string;
  primary?: boolean;
  disabled?: boolean;
  className?: string;
  onClick: () => void;
}) {
  return (
    <button
      type="button"
      disabled={disabled}
      onClick={onClick}
      className={`h-[36px] px-3 rounded-[10px] text-[12px] font-semibold whitespace-nowrap shrink-0 transition-opacity cursor-pointer disabled:cursor-not-allowed disabled:opacity-50 ${
        primary
          ? 'bg-[var(--accent)] text-[var(--on-accent)] border border-transparent hover:opacity-90'
          : 'bg-[var(--surface-el)] text-[var(--text-1)] border border-[var(--border)] hover:opacity-90'
      } ${className}`}
    >
      {label}
    </button>
  );
}

export function VerticalEvalBar({
  winPctWhite,
  evalText,
  flipped = false,
}: {
  winPctWhite: number;
  evalText: string;
  flipped?: boolean;
}) {
  const frac = Math.max(4, Math.min(96, winPctWhite));
  const label = evalText.trim() || '0.0';
  const whiteAdv = frac >= 50;
  // Normal (not flipped): Black on top, White on bottom.
  // Flipped: White on top, Black on bottom.
  const topPct = flipped ? frac : 100 - frac;
  const topBg = flipped ? '#EEEBE4' : '#26292E';
  const bottomBg = flipped ? '#26292E' : '#EEEBE4';
  const labelAtTop = flipped ? whiteAdv : !whiteAdv;
  const labelColor = labelAtTop
    ? flipped
      ? '#1A1C1E'
      : '#EEEBE4'
    : flipped
    ? '#EEEBE4'
    : '#1A1C1E';

  return (
    <div
      className="relative w-[26px] h-full shrink-0 rounded-[6px] overflow-hidden border border-[var(--border)] select-none flex flex-col"
      aria-label={`Evaluation ${label}`}
      title={`Evaluation: ${label}`}
    >
      <div
        className="w-full transition-all duration-200"
        style={{ height: `${topPct}%`, backgroundColor: topBg }}
      />
      <div
        className="w-full flex-1 transition-all duration-200"
        style={{ backgroundColor: bottomBg }}
      />
      {/* Midpoint equal-score tick */}
      <div className="absolute left-0 right-0 top-1/2 h-[1px] bg-black/25 pointer-events-none" />
      <span
        className={`absolute left-0 right-0 text-center text-[9px] font-bold font-mono tabular-nums leading-none px-[1px] pointer-events-none ${
          labelAtTop ? 'top-[5px]' : 'bottom-[5px]'
        }`}
        style={{ color: labelColor }}
      >
        {label}
      </span>
    </div>
  );
}

export function HorizontalEvalBar({
  winPctWhite,
  evalText,
}: {
  winPctWhite: number;
  evalText: string;
}) {
  const frac = Math.max(4, Math.min(96, winPctWhite));
  const label = evalText.trim() || '0.0';
  const whiteShows = frac >= 48;
  return (
    <div className="flex w-full h-[20px] rounded-[6px] overflow-hidden border border-[var(--border)] bg-[#282B30]">
      <div
        className="h-full bg-[#EEEBE4] flex items-center justify-start transition-all duration-200"
        style={{ width: `${frac}%` }}
      >
        {whiteShows && (
          <span className="px-2 text-[11px] font-semibold font-mono tabular-nums text-[#1A1C1E] whitespace-nowrap">
            {label}
          </span>
        )}
      </div>
      <div className="flex-1 h-full flex items-center justify-end">
        {!whiteShows && (
          <span className="px-2 text-[11px] font-semibold font-mono tabular-nums text-[#EEEBE4] whitespace-nowrap">
            {label}
          </span>
        )}
      </div>
    </div>
  );
}

export function EvalGraph({
  evalGraph,
  cursor,
  palette,
  dots = [],
  onPickPly,
}: {
  evalGraph: number[];
  cursor: number;
  palette: CoachPalette;
  dots?: { ply: number; color: string }[];
  onPickPly: (ply: number) => void;
}) {
  const w = 320;
  const h = 64;
  const n = Math.max(1, evalGraph.length - 1);
  const lineCol = palette.isLight ? '#2D333B' : '#E6E8EC';
  const areaCol = palette.isLight ? 'rgba(45,51,59,0.14)' : 'rgba(230,232,236,0.16)';

  const pts = evalGraph.map((wp, i) => ({
    x: (i / n) * w,
    y: h - (Math.max(0, Math.min(100, wp)) / 100) * h,
  }));
  const lineD = pts.map((p, i) => `${i === 0 ? 'M' : 'L'}${p.x.toFixed(1)},${p.y.toFixed(1)}`).join(' ');
  const areaD = `${lineD} L${w},${h} L0,${h} Z`;
  const cx = (Math.max(0, Math.min(n, cursor)) / n) * w;

  return (
    <div
      className="w-full h-[68px] rounded-[10px] border border-[var(--border)] bg-[var(--surface)] overflow-hidden cursor-pointer"
      onClick={(e) => {
        const rect = e.currentTarget.getBoundingClientRect();
        const frac = Math.max(0, Math.min(1, (e.clientX - rect.left) / rect.width));
        onPickPly(Math.round(frac * n));
      }}
      title="Tap anywhere to jump to that move"
    >
      <svg viewBox={`0 0 ${w} ${h}`} preserveAspectRatio="none" className="w-full h-full">
        <line x1={0} y1={h / 2} x2={w} y2={h / 2} stroke={palette.border} strokeWidth={1} />
        {evalGraph.length >= 2 && (
          <>
            <path d={areaD} fill={areaCol} />
            <path d={lineD} fill="none" stroke={lineCol} strokeOpacity={0.85} strokeWidth={1.8} />
          </>
        )}
        {dots.map((d) => {
          const idx = Math.max(0, Math.min(evalGraph.length - 1, d.ply + 1));
          const p = pts[idx];
          if (!p) return null;
          return (
            <circle
              key={`dot-${d.ply}`}
              cx={p.x}
              cy={p.y}
              r={2.9}
              fill={d.color}
              stroke={palette.surface}
              strokeWidth={0.8}
            />
          );
        })}
        <line x1={cx} y1={0} x2={cx} y2={h} stroke={palette.accentBlue} strokeWidth={2} />
      </svg>
    </div>
  );
}

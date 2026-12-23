import React from 'react';
import { Check, X } from 'lucide-react';
import {
  ACCENT_OPTIONS,
  BOARD_PALETTES,
  THEME_PRESETS,
  buildPalette,
  type CoachPalette,
  type PreviewSettings,
} from './themes';
import { MiniBoardPreview } from './ChessBoard';
import { CompactActionButton, StackedChoiceRow } from './components';

import { ALL_LESSONS } from '../data/lessonsData';

export interface PreviewProgress {
  puzzleRating: number;
  streak: number;
  bestStreak: number;
  puzzlesSolved: number;
  puzzlesTotal: number;
  completedLessons: string[];
  lessonsTotal: number;
  accuracyHistory: number[];
  quizzesTaken?: number;
  quizBestPct?: number;
}

export function ProgressSheet({
  progress,
  palette,
  onClose,
  onAction,
}: {
  progress: PreviewProgress;
  palette: CoachPalette;
  onClose: () => void;
  onAction: (action: 'lesson' | 'puzzles' | 'quiz', arg: string) => void;
}) {
  const hist = progress.accuracyHistory;
  const w = 280;
  const h = 64;
  const pts = hist.map((a, i) => ({
    x: hist.length > 1 ? (i / (hist.length - 1)) * w : w / 2,
    y: h - (Math.max(0, Math.min(100, a)) / 100) * h,
  }));
  const d = pts.map((p, i) => `${i === 0 ? 'M' : 'L'}${p.x.toFixed(1)},${p.y.toFixed(1)}`).join(' ');

  const doneSet = new Set(progress.completedLessons);
  const nextLesson = ALL_LESSONS.find((l) => !doneSet.has(l.id)) ?? ALL_LESSONS[0];
  const avgAcc = hist.length
    ? Math.round(hist.reduce((sum, val) => sum + val, 0) / hist.length)
    : null;
  const quizzesTaken = progress.quizzesTaken ?? 0;
  const quizBest = progress.quizBestPct ?? 0;

  return (
    <div className="absolute inset-0 z-40 flex flex-col justify-end bg-black/55" onClick={onClose}>
      <div
        className="w-full max-h-[85%] flex flex-col rounded-t-[20px] bg-[var(--surface)] border-t border-[var(--border)] overflow-hidden"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center justify-between px-4 py-3 border-b border-[var(--border)] shrink-0">
          <div className="text-[17px] font-semibold text-[var(--text-1)]">
            Progress & Training Plan
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close"
            className="w-8 h-8 flex items-center justify-center rounded-lg text-[var(--text-2)] hover:bg-[var(--surface-el)] cursor-pointer"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <div className="overflow-y-auto p-4 space-y-3">
          {/* 2x2 stat grid */}
          <div className="grid grid-cols-2 gap-2">
            {[
              { label: 'Puzzle rating', value: `${progress.puzzleRating}` },
              { label: 'Best streak', value: `${progress.bestStreak}` },
              { label: 'Lessons done', value: `${progress.completedLessons.length}/${progress.lessonsTotal}` },
              { label: 'Puzzles solved', value: `${progress.puzzlesSolved}/${progress.puzzlesTotal}` },
              { label: 'Quizzes taken', value: `${quizzesTaken}` },
              { label: 'Best quiz score', value: quizzesTaken > 0 ? `${quizBest}%` : '—' },
            ].map((s) => (
              <div
                key={s.label}
                className="rounded-[10px] bg-[var(--surface-el)] border border-[var(--border)] px-3 py-2.5"
              >
                <div className="text-[18px] font-bold font-mono tabular-nums text-[var(--text-1)]">
                  {s.value}
                </div>
                <div className="text-[11px] text-[var(--text-3)]">{s.label}</div>
              </div>
            ))}
          </div>

          {hist.length >= 2 && (
            <div className="space-y-1.5">
              <div className="flex items-center justify-between text-[12px]">
                <span className="font-semibold text-[var(--text-2)]">
                  Accuracy trend (your own games)
                </span>
                {avgAcc != null && (
                  <span className="font-mono tabular-nums text-[var(--accent)]">
                    Avg {avgAcc}%
                  </span>
                )}
              </div>
              <div className="rounded-[10px] bg-[var(--surface-el)] border border-[var(--border)] px-3 py-2.5">
                <svg viewBox={`0 0 ${w} ${h}`} className="w-full h-[64px]">
                  <line x1={0} y1={h / 2} x2={w} y2={h / 2} stroke={palette.border} strokeWidth={1} />
                  <path d={d} fill="none" stroke={palette.accent} strokeWidth={2} />
                  {pts.map((p, i) => (
                    <circle key={i} cx={p.x} cy={p.y} r={3.5} fill={palette.accent} />
                  ))}
                </svg>
              </div>
            </div>
          )}

          <div className="border-t border-[var(--border)] pt-3 space-y-2">
            <div className="text-[13px] font-semibold text-[var(--text-1)]">
              Recommended next steps
            </div>
            <StackedChoiceRow
              title={
                doneSet.size >= ALL_LESSONS.length
                  ? `Review: ${nextLesson.title}`
                  : `Next lesson: ${nextLesson.title}`
              }
              subtitle={nextLesson.blurb}
              highlighted
              onClick={() => {
                onClose();
                onAction('lesson', nextLesson.id);
              }}
            />
            <StackedChoiceRow
              title={
                progress.puzzleRating < 1250
                  ? 'Practice hanging piece tactics'
                  : 'Practice fork & pin tactics'
              }
              subtitle={
                progress.puzzleRating < 1250
                  ? 'Spot undefended pieces before moving'
                  : 'Sharpen double attacks and tactical patterns'
              }
              onClick={() => {
                onClose();
                onAction('puzzles', progress.puzzleRating < 1250 ? 'hangingPiece' : 'fork');
              }}
            />
            <StackedChoiceRow
              title={quizzesTaken === 0 ? 'Take your first concepts quiz' : 'Take a mixed quiz'}
              subtitle="6 quick questions weighted to your level"
              onClick={() => {
                onClose();
                onAction('quiz', quizzesTaken === 0 ? 'concepts' : 'mixed');
              }}
            />
          </div>
        </div>
      </div>
    </div>
  );
}

export function SettingsSheet({
  settings,
  onUpdate,
  onClose,
  onOpenLicenses,
  onResetProgress,
}: {
  settings: PreviewSettings;
  onUpdate: (patch: Partial<PreviewSettings>) => void;
  onClose: () => void;
  onOpenLicenses: () => void;
  onResetProgress?: () => void;
}) {
  const [confirmReset, setConfirmReset] = React.useState(false);

  return (
    <div className="absolute inset-0 z-40 flex flex-col justify-end bg-black/55" onClick={onClose}>
      <div
        className="w-full max-h-[88%] flex flex-col rounded-t-[20px] bg-[var(--surface)] border-t border-[var(--border)] overflow-hidden"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center justify-between px-4 py-3 border-b border-[var(--border)] shrink-0">
          <div>
            <div className="text-[17px] font-semibold text-[var(--text-1)]">Settings</div>
            <div className="text-[11px] text-[var(--text-3)]">Appearance, engine &amp; coaching</div>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close"
            className="w-8 h-8 flex items-center justify-center rounded-lg text-[var(--text-2)] hover:bg-[var(--surface-el)] cursor-pointer"
          >
            <X className="w-4 h-4" />
          </button>
        </div>

        <div className="overflow-y-auto p-4 space-y-4">
          {/* Appearance */}
          <div className="space-y-3">
            <div className="text-[13px] font-semibold text-[var(--accent)]">Appearance</div>

            <div className="space-y-1.5">
              <div className="text-[12px] text-[var(--text-2)]">Theme</div>
              <div className="grid grid-cols-2 gap-2">
                {THEME_PRESETS.map((preset) => {
                  const selected = settings.themePreset === preset.id;
                  const pv = buildPalette(preset.id, settings.accentId, settings.boardPaletteId);
                  return (
                    <button
                      key={preset.id}
                      type="button"
                      onClick={() => onUpdate({ themePreset: preset.id })}
                      className={`flex items-center gap-2 rounded-[10px] px-2.5 py-2.5 text-left transition-colors cursor-pointer ${
                        selected
                          ? 'bg-[var(--accent-soft)] border-[1.5px] border-[var(--accent)] text-[var(--accent)]'
                          : 'bg-[var(--surface-el)] border border-[var(--border)] text-[var(--text-1)]'
                      }`}
                    >
                      <span
                        className="w-5 h-5 rounded-full flex items-center justify-center shrink-0 border"
                        style={{ backgroundColor: pv.background, borderColor: pv.border }}
                      >
                        <span className="w-2 h-2 rounded-full" style={{ backgroundColor: pv.surface }} />
                      </span>
                      <span className="text-[12px] font-semibold truncate">{preset.label}</span>
                    </button>
                  );
                })}
              </div>
            </div>

            <div className="space-y-1.5">
              <div className="text-[12px] text-[var(--text-2)]">Accent color</div>
              <div className="flex items-center justify-between gap-1">
                {ACCENT_OPTIONS.map((opt) => {
                  const selected = settings.accentId === opt.id;
                  return (
                    <button
                      key={opt.id}
                      type="button"
                      onClick={() => onUpdate({ accentId: opt.id })}
                      className="flex flex-col items-center gap-1 px-1 py-0.5 cursor-pointer"
                    >
                      <span
                        className="w-[34px] h-[34px] rounded-full flex items-center justify-center transition-transform"
                        style={{
                          backgroundColor: opt.color,
                          boxShadow: selected ? `0 0 0 2px var(--surface), 0 0 0 4px var(--text-1)` : 'none',
                        }}
                      >
                        {selected && <Check className="w-4 h-4" style={{ color: opt.onColor }} />}
                      </span>
                      <span
                        className={`text-[10px] ${
                          selected ? 'text-[var(--text-1)] font-semibold' : 'text-[var(--text-3)]'
                        }`}
                      >
                        {opt.label}
                      </span>
                    </button>
                  );
                })}
              </div>
            </div>

            <div className="space-y-1.5">
              <div className="text-[12px] text-[var(--text-2)]">Board palette</div>
              <div className="grid grid-cols-4 gap-2">
                {BOARD_PALETTES.map((b) => {
                  const selected = settings.boardPaletteId === b.id;
                  return (
                    <button
                      key={b.id}
                      type="button"
                      onClick={() => onUpdate({ boardPaletteId: b.id })}
                      className={`flex flex-col items-center gap-1 rounded-[10px] p-1.5 cursor-pointer ${
                        selected
                          ? 'bg-[var(--accent-soft)] border-[1.5px] border-[var(--accent)] text-[var(--accent)]'
                          : 'bg-[var(--surface-el)] border border-[var(--border)] text-[var(--text-2)]'
                      }`}
                    >
                      <MiniBoardPreview board={b} />
                      <span className="text-[11px] font-medium">{b.label}</span>
                    </button>
                  );
                })}
              </div>
            </div>
          </div>

          {/* Engine */}
          <div className="border-t border-[var(--border)] pt-3 space-y-2.5">
            <div className="text-[13px] font-semibold text-[var(--accent)]">Engine</div>
            <SliderRow
              label="Opponent Elo"
              valueText={`${settings.oppElo}`}
              min={800}
              max={3000}
              step={100}
              value={settings.oppElo}
              onChange={(v) => onUpdate({ oppElo: v })}
            />
            <SliderRow
              label="Analysis depth"
              valueText={`${settings.depth}`}
              min={8}
              max={20}
              step={1}
              value={settings.depth}
              onChange={(v) => onUpdate({ depth: v })}
            />
            <SliderRow
              label="Opponent think time"
              valueText={`${settings.oppMs} ms`}
              min={100}
              max={2000}
              step={50}
              value={settings.oppMs}
              onChange={(v) => onUpdate({ oppMs: v })}
            />
          </div>

          {/* Coaching */}
          <div className="border-t border-[var(--border)] pt-3 space-y-2">
            <div className="text-[13px] font-semibold text-[var(--accent)]">Coaching</div>
            <ToggleRow
              label="Live coaching after each move"
              checked={settings.liveCoaching}
              onChange={(v) => onUpdate({ liveCoaching: v })}
            />
            <ToggleRow
              label="Show coaching arrows"
              checked={settings.showArrows}
              onChange={(v) => onUpdate({ showArrows: v })}
            />
            <ToggleRow
              label="Explain chess terms"
              checked={settings.explainTerms}
              onChange={(v) => onUpdate({ explainTerms: v })}
            />
          </div>

          {/* Stacked footer controls */}
          <div className="border-t border-[var(--border)] pt-3 space-y-2">
            {onResetProgress && (
              <StackedChoiceRow
                title={confirmReset ? 'Tap again to reset progress' : 'Reset learning progress'}
                subtitle={
                  confirmReset
                    ? 'Clears puzzle rating, streak, lessons, quizzes & trend'
                    : 'Start fresh with clean stats'
                }
                onClick={() => {
                  if (!confirmReset) {
                    setConfirmReset(true);
                  } else {
                    setConfirmReset(false);
                    onResetProgress();
                    onClose();
                  }
                }}
              />
            )}
            <StackedChoiceRow
              title="Open-source licenses (GPLv3)"
              subtitle="Stockfish & ChessCoach 2.0 attribution"
              onClick={onOpenLicenses}
            />
            <CompactActionButton
              label="Done"
              primary
              onClick={onClose}
              className="w-full h-[42px]"
            />
          </div>
        </div>
      </div>
    </div>
  );
}

function SliderRow({
  label,
  valueText,
  min,
  max,
  step,
  value,
  onChange,
}: {
  label: string;
  valueText: string;
  min: number;
  max: number;
  step: number;
  value: number;
  onChange: (v: number) => void;
}) {
  return (
    <div className="space-y-1">
      <div className="flex items-center justify-between text-[13px]">
        <span className="text-[var(--text-1)]">{label}</span>
        <span className="font-mono tabular-nums text-[var(--accent)]">{valueText}</span>
      </div>
      <input
        type="range"
        min={min}
        max={max}
        step={step}
        value={value}
        onChange={(e) => onChange(Number(e.target.value))}
        className="w-full accent-[var(--accent)] cursor-pointer"
      />
    </div>
  );
}

function ToggleRow({
  label,
  checked,
  onChange,
}: {
  label: string;
  checked: boolean;
  onChange: (v: boolean) => void;
}) {
  return (
    <button
      type="button"
      onClick={() => onChange(!checked)}
      className="w-full flex items-center justify-between py-1 text-left cursor-pointer"
    >
      <span className="text-[13px] text-[var(--text-1)] pr-3">{label}</span>
      <span
        className={`w-10 h-6 rounded-full p-0.5 transition-colors flex items-center ${
          checked ? 'bg-[var(--accent)] justify-end' : 'bg-[var(--surface-hi)] border border-[var(--border)] justify-start'
        }`}
      >
        <span
          className="w-5 h-5 rounded-full transition-colors"
          style={{ backgroundColor: checked ? 'var(--on-accent)' : 'var(--text-3)' }}
        />
      </span>
    </button>
  );
}

export function LicensesDialog({ onClose }: { onClose: () => void }) {
  return (
    <div className="absolute inset-0 z-50 bg-black/55 flex items-center justify-center p-4" onClick={onClose}>
      <div
        className="w-full max-w-[330px] rounded-[14px] bg-[var(--surface-el)] border border-[var(--border)] p-4 space-y-2.5"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="text-[16px] font-semibold text-[var(--text-1)]">Open-Source Licenses</div>
        <div className="text-[13px] font-semibold text-[var(--text-1)]">Stockfish (GPLv3)</div>
        <p className="text-[12px] text-[var(--text-2)] leading-relaxed">
          The Android APK bundles Stockfish (libstockfish.so) under the GNU General Public License v3.0.
          This web sandbox preview uses chess.js with lightweight heuristics so you can interact with the rebuilt UI immediately.
        </p>
        <div className="flex justify-end pt-1">
          <button
            type="button"
            onClick={onClose}
            className="text-[13px] font-semibold text-[var(--accent)] px-3 py-1.5 cursor-pointer"
          >
            Close
          </button>
        </div>
      </div>
    </div>
  );
}

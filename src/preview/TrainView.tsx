import React, { useEffect, useMemo, useState } from 'react';
import { Chess } from 'chess.js';
import { PUZZLE_ROWS, type PuzzleRow } from '../data/puzzlesData';
import { CONCEPT_BANK } from '../data/quizData';
import type { CoachPalette } from './themes';
import { ChessBoard } from './ChessBoard';
import { lessonForTheme } from './coachHelper';
import { CompactActionButton, SegmentedControl } from './components';

export type QuizKind = 'mixed' | 'concepts' | 'positions';

const THEME_LABELS: { id: string; label: string }[] = [
  { id: 'any', label: 'All' },
  { id: 'mateIn1', label: 'Mate in 1' },
  { id: 'mateIn2', label: 'Mate in 2' },
  { id: 'mateIn3', label: 'Mate in 3' },
  { id: 'mate', label: 'Mate' },
  { id: 'fork', label: 'Fork' },
  { id: 'pin', label: 'Pin' },
  { id: 'skewer', label: 'Skewer' },
  { id: 'hangingPiece', label: 'Hanging' },
  { id: 'backRank', label: 'Back rank' },
  { id: 'discovered', label: 'Discovered' },
  { id: 'doubleCheck', label: 'Double check' },
  { id: 'smothered', label: 'Smothered' },
  { id: 'sacrifice', label: 'Sacrifice' },
  { id: 'tactic', label: 'Tactic' },
  { id: 'endgame', label: 'Endgame' },
  { id: 'promotion', label: 'Promotion' },
];

function deterministicShuffle<T>(arr: T[], seed: number): T[] {
  const out = [...arr];
  let s = Math.abs(seed * 2654435761) >>> 0;
  for (let i = out.length - 1; i > 0; i--) {
    s = (s * 1664525 + 1013904223) >>> 0;
    const j = s % (i + 1);
    [out[i], out[j]] = [out[j], out[i]];
  }
  return out;
}

export function TrainView({
  palette,
  level,
  section,
  onChangeSection,
  selectedTheme,
  onSelectTheme,
  practiceGoal,
  onClearPracticeGoal,
  quizKind,
  onChangeQuizKind,
  puzzleRating,
  streak,
  onPuzzleResult,
  onQuizComplete,
  onOpenLesson,
}: {
  palette: CoachPalette;
  level: 0 | 1 | 2;
  section: 'puzzles' | 'quiz';
  onChangeSection: (s: 'puzzles' | 'quiz') => void;
  selectedTheme: string;
  onSelectTheme: (theme: string) => void;
  practiceGoal?: { count: number; fromLessonId?: string } | null;
  onClearPracticeGoal?: () => void;
  quizKind: QuizKind;
  onChangeQuizKind: (k: QuizKind) => void;
  puzzleRating: number;
  streak: number;
  onPuzzleResult: (solved: boolean, delta: number) => void;
  onQuizComplete?: (score: number, total: number) => void;
  onOpenLesson: (id: string) => void;
}) {
  return (
    <div className="h-full flex flex-col bg-[var(--bg)]">
      <div className="px-3 py-2 bg-[var(--surface)] border-b border-[var(--border)] shrink-0">
        <SegmentedControl
          items={[
            { id: 'puzzles', label: 'Puzzles' },
            { id: 'quiz', label: 'Quiz' },
          ]}
          selected={section}
          onSelect={onChangeSection}
        />
      </div>
      <div className="flex-1 min-h-0">
        {section === 'puzzles' ? (
          <PuzzlesSection
            palette={palette}
            selectedTheme={selectedTheme}
            onSelectTheme={onSelectTheme}
            practiceGoal={practiceGoal}
            onClearPracticeGoal={onClearPracticeGoal}
            puzzleRating={puzzleRating}
            streak={streak}
            onPuzzleResult={onPuzzleResult}
            onOpenLesson={onOpenLesson}
          />
        ) : (
          <QuizSection
            palette={palette}
            level={level}
            kind={quizKind}
            onChangeKind={onChangeQuizKind}
            onQuizComplete={onQuizComplete}
            onOpenLesson={onOpenLesson}
          />
        )}
      </div>
    </div>
  );
}

function PuzzlesSection({
  palette,
  selectedTheme,
  onSelectTheme,
  practiceGoal,
  onClearPracticeGoal,
  puzzleRating,
  streak,
  onPuzzleResult,
  onOpenLesson,
}: {
  palette: CoachPalette;
  selectedTheme: string;
  onSelectTheme: (theme: string) => void;
  practiceGoal?: { count: number; fromLessonId?: string } | null;
  onClearPracticeGoal?: () => void;
  puzzleRating: number;
  streak: number;
  onPuzzleResult: (solved: boolean, delta: number) => void;
  onOpenLesson: (id: string) => void;
}) {
  const pool = useMemo(() => {
    if (selectedTheme === 'any') return PUZZLE_ROWS;
    const filtered = PUZZLE_ROWS.filter((p) => p.themes.includes(selectedTheme));
    return filtered.length > 0 ? filtered : PUZZLE_ROWS;
  }, [selectedTheme]);

  const [puzzleIdx, setPuzzleIdx] = useState(0);
  const [goalSolved, setGoalSolved] = useState(0);

  // Reset puzzle index whenever theme changes externally (e.g., from Progress or a Lesson)
  useEffect(() => {
    setPuzzleIdx(0);
    setGoalSolved(0);
  }, [selectedTheme, practiceGoal?.count]);

  const pz: PuzzleRow = pool[puzzleIdx % pool.length];

  const [boardFen, setBoardFen] = useState(pz.fen);
  const [step, setStep] = useState(0);
  const [hints, setHints] = useState(0);
  const [solved, setSolved] = useState(false);
  const [revealed, setRevealed] = useState(false);
  const [feedback, setFeedback] = useState('');
  const [selectedSq, setSelectedSq] = useState('');
  const [lastFrom, setLastFrom] = useState('');
  const [lastTo, setLastTo] = useState('');
  const [hintSq, setHintSq] = useState('');
  const [hintArrows, setHintArrows] = useState<{ from: string; to: string; color: string }[]>([]);

  useEffect(() => {
    setBoardFen(pz.fen);
    setStep(0);
    setHints(0);
    setSolved(false);
    setRevealed(false);
    setFeedback('');
    setSelectedSq('');
    setLastFrom('');
    setLastTo('');
    setHintSq('');
    setHintArrows([]);
  }, [pz.id, pz.fen]);

  const userTurn = pz.fen.split(' ')[1] === 'b' ? 'b' : 'w';
  const legalTargets = useMemo(() => {
    if (!selectedSq || solved || revealed) return [];
    try {
      const c = new Chess(boardFen);
      return c.moves({ square: selectedSq as never, verbose: true }).map((m) => m.to);
    } catch {
      return [];
    }
  }, [boardFen, selectedSq, solved, revealed]);

  function onSquareTap(sq: string) {
    if (solved || revealed) return;
    if (selectedSq && sq !== selectedSq) {
      const expected = pz.solution[step];
      if ((legalTargets as string[]).includes(sq)) {
        const base = `${selectedSq}${sq}`;
        if (expected && expected.startsWith(base)) {
          try {
            const c = new Chess(boardFen);
            c.move({
              from: selectedSq,
              to: sq,
              promotion: expected.length > 4 ? expected[4] : 'q',
            });
            setLastFrom(selectedSq);
            setLastTo(sq);
            setSelectedSq('');
            setHintSq('');
            setHintArrows([]);

            let nextStep = step + 1;
            if (nextStep < pz.solution.length) {
              const reply = pz.solution[nextStep];
              const rm = c.move({
                from: reply.slice(0, 2),
                to: reply.slice(2, 4),
                promotion: reply.length > 4 ? reply[4] : 'q',
              });
              if (rm) {
                setLastFrom(rm.from);
                setLastTo(rm.to);
              }
              nextStep++;
            }
            setBoardFen(c.fen());
            setStep(nextStep);
            if (nextStep >= pz.solution.length) {
              setSolved(true);
              if (practiceGoal) {
                setGoalSolved((g) => g + 1);
              }
              const gain = hints === 0 ? 15 : 8;
              setFeedback(`Solved! +${gain} rating`);
              onPuzzleResult(true, gain);
            } else {
              setFeedback('Good move! Find the follow-up.');
            }
          } catch {
            setSelectedSq('');
          }
        } else {
          setFeedback('Not quite — check forcing checks, captures, and threats.');
          setSelectedSq('');
          onPuzzleResult(false, -8);
        }
        return;
      }
    }

    try {
      const c = new Chess(boardFen);
      const pc = c.get(sq as never);
      if (pc && pc.color === userTurn) setSelectedSq(sq);
      else setSelectedSq('');
    } catch {
      setSelectedSq('');
    }
  }

  function showHint() {
    const exp = pz.solution[step];
    if (!exp) return;
    const next = hints + 1;
    setHints(next);
    if (next === 1) {
      setFeedback(`Hint 1: Theme is ${pz.themes.join(', ')}.`);
    } else if (next === 2) {
      setHintSq(exp.slice(0, 2));
      setFeedback(`Hint 2: Move the piece on ${exp.slice(0, 2)}.`);
    } else {
      setHintSq(exp.slice(0, 2));
      setHintArrows([{ from: exp.slice(0, 2), to: exp.slice(2, 4), color: palette.accent }]);
      setFeedback(`Hint 3: Play ${exp}.`);
    }
  }

  function reveal() {
    const exp = pz.solution[step];
    if (exp && exp.length >= 4) {
      setHintArrows([{ from: exp.slice(0, 2), to: exp.slice(2, 4), color: palette.accent }]);
    }
    setRevealed(true);
    setFeedback(`Solution: ${pz.solution.join(' → ')}`);
    onPuzzleResult(false, -12);
  }

  const goalDone = Boolean(practiceGoal && goalSolved >= practiceGoal.count);

  return (
    <div className="h-full flex flex-col">
      {/* Metadata + theme strip */}
      <div className="shrink-0 px-3 py-2 space-y-1.5">
        <div className="flex items-center justify-between text-[12px]">
          <span className="text-[var(--text-3)]">
            {pool.length} {selectedTheme === 'any' ? 'verified' : 'matching'} puzzles
          </span>
          <span className="font-mono tabular-nums font-semibold text-[var(--accent)]">
            Rating {puzzleRating} · Streak {streak}
          </span>
        </div>
        {practiceGoal && (
          <div className="flex items-center justify-between rounded-[8px] bg-[var(--accent-soft)] border border-[var(--accent)]/40 px-2.5 py-1.5 text-[11px]">
            <span className="font-semibold text-[var(--accent)]">
              Lesson drill: {Math.min(goalSolved, practiceGoal.count)}/{practiceGoal.count} solved
            </span>
            <div className="flex items-center gap-2">
              {goalDone && practiceGoal.fromLessonId && (
                <button
                  type="button"
                  onClick={() => onOpenLesson(practiceGoal.fromLessonId!)}
                  className="font-semibold text-[var(--accent-blue)] cursor-pointer"
                >
                  Back to lesson
                </button>
              )}
              {onClearPracticeGoal && (
                <button
                  type="button"
                  onClick={onClearPracticeGoal}
                  className="text-[var(--text-2)] cursor-pointer"
                >
                  Dismiss
                </button>
              )}
            </div>
          </div>
        )}
        <div className="flex items-center gap-1.5 overflow-x-auto pb-0.5 no-scrollbar">
          {THEME_LABELS.map((t) => {
            const active = selectedTheme === t.id;
            return (
              <button
                key={t.id}
                type="button"
                onClick={() => {
                  onSelectTheme(t.id);
                  setPuzzleIdx(0);
                }}
                className={`h-[30px] px-2.5 rounded-[6px] text-[12px] whitespace-nowrap shrink-0 transition-colors cursor-pointer ${
                  active
                    ? 'bg-[var(--accent-soft)] text-[var(--accent)] font-semibold border border-[var(--accent)]/60'
                    : 'bg-[var(--surface-el)] text-[var(--text-2)] border border-[var(--border)]'
                }`}
              >
                {t.label}
              </button>
            );
          })}
        </div>
      </div>

      {/* Pinned puzzle board */}
      <div className="shrink-0 flex justify-center px-3 pb-2">
        <div className="w-[min(100%,300px)]">
          <ChessBoard
            fen={boardFen}
            palette={palette}
            flipped={userTurn === 'b'}
            interactive={!solved && !revealed}
            lastFrom={lastFrom}
            lastTo={lastTo}
            selectedSq={selectedSq}
            legalTargets={legalTargets}
            hintSq={hintSq}
            arrows={hintArrows}
            onSquareTap={onSquareTap}
          />
        </div>
      </div>

      {/* Scrollable explanation area */}
      <div className="flex-1 overflow-y-auto border-t border-[var(--border)] px-3 py-2.5 space-y-1.5">
        <div className="flex items-center justify-between gap-2">
          <span className="text-[15px] font-semibold text-[var(--text-1)] truncate">
            {pz.themes[0] ? `${pz.themes[0][0].toUpperCase()}${pz.themes[0].slice(1)} tactic` : 'Tactic'}
          </span>
          <span className="text-[11px] font-mono tabular-nums text-[var(--text-3)] whitespace-nowrap">
            Puzzle {pz.rating} · {userTurn === 'w' ? 'White' : 'Black'}
          </span>
        </div>
        <div className="text-[13px] text-[var(--text-2)]">
          Find the best move for {userTurn === 'w' ? 'White' : 'Black'}.
        </div>
        {feedback && (
          <div
            className="text-[13px] font-medium"
            style={{ color: solved ? palette.accent : palette.warning }}
          >
            {feedback}
          </div>
        )}
      </div>

      {/* Pinned bottom controls */}
      <div className="shrink-0 flex items-center gap-2 px-3 py-2 border-t border-[var(--border)] bg-[var(--surface)]">
        {!solved && !revealed ? (
          <>
            <CompactActionButton label={`Hint (${hints}/3)`} onClick={showHint} />
            <CompactActionButton label="Reveal" onClick={reveal} />
          </>
        ) : (
          <CompactActionButton
            label="Matching lesson"
            onClick={() => onOpenLesson(lessonForTheme(pz.themes[0]))}
          />
        )}
        <div className="flex-1" />
        <CompactActionButton
          label={goalDone && practiceGoal?.fromLessonId ? 'Back to lesson' : 'Next puzzle'}
          primary
          onClick={() => {
            if (goalDone && practiceGoal?.fromLessonId) {
              onOpenLesson(practiceGoal.fromLessonId);
            } else {
              setPuzzleIdx((i) => i + 1);
            }
          }}
        />
      </div>
    </div>
  );
}

function QuizSection({
  palette,
  level,
  kind,
  onChangeKind,
  onQuizComplete,
  onOpenLesson,
}: {
  palette: CoachPalette;
  level: 0 | 1 | 2;
  kind: QuizKind;
  onChangeKind: (k: QuizKind) => void;
  onQuizComplete?: (score: number, total: number) => void;
  onOpenLesson: (id: string) => void;
}) {
  const [roundKey, setRoundKey] = useState(0);

  const questions = useMemo(() => {
    const levelPool = CONCEPT_BANK.filter((c) => c.level === level);
    const otherPool = CONCEPT_BANK.filter((c) => c.level !== level);
    const orderedConcepts = [...deterministicShuffle(levelPool, roundKey + 1), ...deterministicShuffle(otherPool, roundKey + 7)];
    const concepts = orderedConcepts.slice(0, 6).map((c) => ({
      topic: c.topic,
      prompt: c.prompt,
      fen: '',
      answerUci: '',
      options: c.options,
      correct: c.correct,
      explain: c.explain,
      lesson: c.lesson,
    }));

    const shuffledPuzzles = deterministicShuffle(PUZZLE_ROWS, roundKey + 13);
    const positions = shuffledPuzzles.slice(0, 6).map((p, i) => {
      const turn = p.fen.split(' ')[1] === 'b' ? 'Black' : 'White';
      const right = p.solution[0] ?? 'e2e4';
      const c = new Chess(p.fen);
      let rightSan = right;
      try {
        const mv = c.move({ from: right.slice(0, 2), to: right.slice(2, 4), promotion: right[4] || 'q' });
        if (mv) rightSan = mv.san;
      } catch {
        // ignore
      }
      const legalMoves = new Chess(p.fen).moves({ verbose: true });
      const distractors = deterministicShuffle(
        legalMoves.filter((m) => m.san !== rightSan && !m.san.includes('#')),
        roundKey + i + 31,
      )
        .map((m) => m.san)
        .slice(0, 3);
      const opts = [rightSan, ...distractors].slice(0, 4);
      while (opts.length < 4) opts.push('Pass');
      const mixed = deterministicShuffle(opts, roundKey + i + 59);
      return {
        topic: `Position · ${p.themes[0] ?? 'tactic'}`,
        prompt: `${turn} to move — which move wins immediately?`,
        fen: p.fen,
        answerUci: right,
        options: mixed,
        correct: mixed.indexOf(rightSan),
        explain: `${rightSan} is the sharpest tactical move in this position.`,
        lesson: lessonForTheme(p.themes[0]),
      };
    });

    if (kind === 'concepts') return concepts;
    if (kind === 'positions') return positions;
    return [concepts[0], positions[0], concepts[1], positions[1], concepts[2], positions[2]];
  }, [kind, level, roundKey]);

  const [idx, setIdx] = useState(0);
  const [chosen, setChosen] = useState(-1);
  const [score, setScore] = useState(0);
  const [done, setDone] = useState(false);

  // Reset quiz progress when kind changes externally (e.g., from a lesson)
  useEffect(() => {
    setIdx(0);
    setChosen(-1);
    setScore(0);
    setDone(false);
  }, [kind]);

  const q = questions[idx];
  const isBlackToMove = Boolean(q.fen && q.fen.split(' ')[1] === 'b');
  const answerArrows =
    chosen >= 0 && q.answerUci.length >= 4
      ? [{ from: q.answerUci.slice(0, 2), to: q.answerUci.slice(2, 4), color: palette.accent }]
      : [];

  function reset(nextKind: QuizKind = kind) {
    onChangeKind(nextKind);
    setRoundKey((k) => k + 1);
    setIdx(0);
    setChosen(-1);
    setScore(0);
    setDone(false);
  }

  return (
    <div className="h-full flex flex-col">
      <div className="shrink-0 px-3 py-2 space-y-1.5">
        <div className="flex items-center justify-between text-[12px]">
          <span className="font-semibold text-[var(--text-2)]">
            {done ? 'Complete' : `Question ${idx + 1} of ${questions.length}`}
          </span>
          <span className="font-mono tabular-nums font-semibold text-[var(--accent)]">
            Score {score}/{questions.length}
          </span>
        </div>
        <SegmentedControl
          items={[
            { id: 'mixed', label: 'Mixed' },
            { id: 'concepts', label: 'Concepts' },
            { id: 'positions', label: 'Positions' },
          ]}
          selected={kind}
          onSelect={reset}
        />
      </div>

      {done ? (
        <div className="flex-1 flex flex-col items-center justify-center px-6 text-center gap-3">
          <div className="text-[20px] font-semibold text-[var(--text-1)]">Quiz complete</div>
          <div className="text-[15px] font-mono tabular-nums font-semibold text-[var(--accent)]">
            You scored {score} out of {questions.length}
          </div>
          <CompactActionButton label="Start another quiz" primary onClick={() => reset(kind)} />
        </div>
      ) : (
        <>
          {q.fen && (
            <div className="shrink-0 flex justify-center px-3 pb-2">
              <div className="w-[min(100%,220px)]">
                <ChessBoard
                  fen={q.fen}
                  palette={palette}
                  flipped={isBlackToMove}
                  interactive={false}
                  arrows={answerArrows}
                />
              </div>
            </div>
          )}

          <div className="flex-1 overflow-y-auto border-t border-[var(--border)] px-3 py-3 space-y-2.5">
            <div className="text-[11px] font-semibold text-[var(--text-3)]">{q.topic}</div>
            <div className="text-[15px] font-semibold text-[var(--text-1)] leading-snug">
              {q.prompt}
            </div>
            <div className="space-y-2">
              {q.options.map((opt, optIdx) => {
                const answered = chosen >= 0;
                const isRight = optIdx === q.correct;
                const isPicked = optIdx === chosen;
                const bg = !answered
                  ? 'var(--surface)'
                  : isRight
                  ? 'var(--accent-soft)'
                  : isPicked
                  ? 'var(--danger-soft)'
                  : 'var(--surface)';
                const bd = !answered
                  ? 'var(--border)'
                  : isRight
                  ? 'var(--accent)'
                  : isPicked
                  ? 'var(--danger)'
                  : 'var(--border)';
                const fg = !answered
                  ? 'var(--text-1)'
                  : isRight
                  ? 'var(--accent)'
                  : isPicked
                  ? 'var(--danger)'
                  : 'var(--text-2)';

                return (
                  <button
                    key={optIdx}
                    type="button"
                    disabled={answered}
                    onClick={() => {
                      setChosen(optIdx);
                      if (optIdx === q.correct) setScore((s) => s + 1);
                    }}
                    style={{ backgroundColor: bg, borderColor: bd, color: fg }}
                    className="w-full text-left rounded-[10px] border px-3.5 py-3 text-[14px] transition-colors cursor-pointer disabled:cursor-default"
                  >
                    {opt}
                  </button>
                );
              })}
            </div>
            {chosen >= 0 && (
              <div className="text-[13px] text-[var(--text-2)] leading-relaxed pt-1">{q.explain}</div>
            )}
          </div>

          {chosen >= 0 && (
            <div className="shrink-0 flex items-center justify-between px-3 py-2 border-t border-[var(--border)] bg-[var(--surface)]">
              {q.lesson ? (
                <CompactActionButton label="Open lesson" onClick={() => onOpenLesson(q.lesson)} />
              ) : (
                <span />
              )}
              <CompactActionButton
                label={idx + 1 < questions.length ? 'Next question' : 'Finish quiz'}
                primary
                onClick={() => {
                  if (idx + 1 < questions.length) {
                    setIdx((i) => i + 1);
                    setChosen(-1);
                  } else {
                    setDone(true);
                    onQuizComplete?.(score, questions.length);
                  }
                }}
              />
            </div>
          )}
        </>
      )}
    </div>
  );
}

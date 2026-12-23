import React, { useEffect, useState } from 'react';
import { ArrowLeft, CheckCircle2, ChevronRight } from 'lucide-react';
import { Chess } from 'chess.js';
import { ALL_LESSONS, type Lesson } from '../data/lessonsData';
import type { CoachPalette } from './themes';
import { ChessBoard } from './ChessBoard';
import { CompactActionButton } from './components';

export function LearnView({
  palette,
  completedLessons,
  activeLessonId,
  onOpenLesson,
  onCloseLesson,
  onCompleteLesson,
  onStartPractice,
  onStartQuiz,
}: {
  palette: CoachPalette;
  completedLessons: string[];
  activeLessonId: string | null;
  onOpenLesson: (id: string) => void;
  onCloseLesson: () => void;
  onCompleteLesson: (id: string) => void;
  onStartPractice: (theme: string, count?: number, fromLessonId?: string) => void;
  onStartQuiz: (kind: string) => void;
}) {
  const activeLesson = activeLessonId
    ? ALL_LESSONS.find((l) => l.id === activeLessonId) ?? null
    : null;

  if (activeLesson) {
    return (
      <LessonReader
        lesson={activeLesson}
        palette={palette}
        onBack={onCloseLesson}
        onFinish={() => {
          onCompleteLesson(activeLesson.id);
          onCloseLesson();
        }}
        onStartPractice={(theme, count) => onStartPractice(theme, count, activeLesson.id)}
        onStartQuiz={onStartQuiz}
      />
    );
  }

  const levels = ['Beginner', 'Intermediate', 'Advanced'];
  const doneSet = new Set(completedLessons);
  const doneCount = ALL_LESSONS.filter((l) => doneSet.has(l.id)).length;
  const pct = ALL_LESSONS.length > 0 ? (doneCount / ALL_LESSONS.length) * 100 : 0;

  return (
    <div className="h-full overflow-y-auto px-3 py-3 space-y-4">
      <div className="space-y-1.5">
        <div className="flex items-center justify-between">
          <h2 className="text-[19px] font-semibold text-[var(--text-1)]">Curriculum</h2>
          <span className="text-[12px] font-semibold font-mono tabular-nums text-[var(--accent)]">
            {doneCount}/{ALL_LESSONS.length} done
          </span>
        </div>
        <div className="w-full h-1 rounded-full bg-[var(--surface-el)] overflow-hidden">
          <div className="h-full bg-[var(--accent)] transition-all" style={{ width: `${pct}%` }} />
        </div>
      </div>

      {[0, 1, 2].map((lv) => {
        const group = ALL_LESSONS.filter((l) => l.level === lv);
        if (group.length === 0) return null;
        return (
          <div key={lv} className="space-y-1.5">
            <div className="px-1 text-[12px] font-semibold text-[var(--text-3)]">{levels[lv]}</div>
            <div className="rounded-[10px] border border-[var(--border)] bg-[var(--surface)] overflow-hidden divide-y divide-[var(--border)]">
              {group.map((item) => {
                const done = doneSet.has(item.id);
                return (
                  <button
                    key={item.id}
                    type="button"
                    onClick={() => onOpenLesson(item.id)}
                    className="w-full flex items-center gap-2.5 px-3.5 py-3 text-left hover:bg-[var(--surface-el)] transition-colors cursor-pointer"
                  >
                    <div className="flex-1 min-w-0 space-y-0.5">
                      <div className="text-[15px] font-semibold text-[var(--text-1)] truncate">
                        {item.title}
                      </div>
                      <div className="text-[12px] text-[var(--text-2)] line-clamp-2">{item.blurb}</div>
                      <div className="text-[11px] text-[var(--text-3)]">{item.pages.length} pages</div>
                    </div>
                    {done ? (
                      <CheckCircle2 className="w-5 h-5 shrink-0 text-[var(--accent)]" />
                    ) : (
                      <ChevronRight className="w-5 h-5 shrink-0 text-[var(--text-3)]" />
                    )}
                  </button>
                );
              })}
            </div>
          </div>
        );
      })}
    </div>
  );
}

function LessonReader({
  lesson,
  palette,
  onBack,
  onFinish,
  onStartPractice,
  onStartQuiz,
}: {
  lesson: Lesson;
  palette: CoachPalette;
  onBack: () => void;
  onFinish: () => void;
  onStartPractice: (theme: string, count?: number) => void;
  onStartQuiz: (kind: string) => void;
}) {
  const [pageIdx, setPageIdx] = useState(0);
  const [demoStep, setDemoStep] = useState(0);
  const [fen, setFen] = useState(lesson.pages[0]?.fen ?? '');
  const [lastFrom, setLastFrom] = useState('');
  const [lastTo, setLastTo] = useState('');

  const page = lesson.pages[pageIdx] ?? lesson.pages[0];

  useEffect(() => {
    setPageIdx(0);
  }, [lesson.id]);

  useEffect(() => {
    setDemoStep(0);
    setFen(page.fen);
    setLastFrom('');
    setLastTo('');
  }, [page]);

  const arrows =
    demoStep > 0
      ? []
      : page.arrows
          .filter((a) => a.length >= 4)
          .map((a) => ({ from: a.slice(0, 2), to: a.slice(2, 4), color: palette.accent }));

  const showBoard = page.kind === 'text' && Boolean(page.fen);

  function stepDemo() {
    if (demoStep >= page.demo.length) {
      setFen(page.fen);
      setDemoStep(0);
      setLastFrom('');
      setLastTo('');
      return;
    }
    const uci = page.demo[demoStep];
    try {
      const c = new Chess(fen);
      const mv = c.move({
        from: uci.slice(0, 2),
        to: uci.slice(2, 4),
        promotion: uci.length > 4 ? uci[4] : 'q',
      });
      if (mv) {
        setFen(c.fen());
        setLastFrom(mv.from);
        setLastTo(mv.to);
      }
    } catch {
      // ignore invalid demo step
    }
    setDemoStep((s) => s + 1);
  }

  return (
    <div className="h-full flex flex-col bg-[var(--bg)]">
      {/* Compact reader header */}
      <div className="flex items-center gap-1 px-1 py-1 bg-[var(--surface)] shrink-0">
        <button
          type="button"
          onClick={onBack}
          aria-label="Back to lessons"
          className="w-10 h-10 flex items-center justify-center rounded-lg text-[var(--text-2)] hover:bg-[var(--surface-el)] cursor-pointer shrink-0"
        >
          <ArrowLeft className="w-5 h-5" />
        </button>
        <div className="min-w-0 flex-1 pr-2">
          <div className="text-[15px] font-semibold text-[var(--text-1)] truncate">{lesson.title}</div>
          <div className="text-[12px] text-[var(--text-2)] truncate">
            Page {pageIdx + 1} of {lesson.pages.length} · {page.title}
          </div>
        </div>
      </div>
      <div className="w-full h-[2px] bg-[var(--border)] shrink-0">
        <div
          className="h-full bg-[var(--accent)] transition-all"
          style={{ width: `${((pageIdx + 1) / lesson.pages.length) * 100}%` }}
        />
      </div>

      {/* Pinned diagram board */}
      {showBoard && (
        <div className="shrink-0 flex flex-col items-center gap-2 px-3 py-2 border-b border-[var(--border)]">
          <div className="w-[min(100%,260px)]">
            <ChessBoard
              fen={fen}
              palette={palette}
              interactive={false}
              lastFrom={lastFrom}
              lastTo={lastTo}
              marks={page.marks}
              arrows={arrows}
            />
          </div>
          {page.demo.length > 0 && (
            <div className="flex items-center gap-2">
              <CompactActionButton
                label={
                  demoStep >= page.demo.length
                    ? 'Restart demo'
                    : `Play idea (${demoStep}/${page.demo.length})`
                }
                primary
                onClick={stepDemo}
              />
              <CompactActionButton
                label="Reset"
                onClick={() => {
                  setFen(page.fen);
                  setDemoStep(0);
                  setLastFrom('');
                  setLastTo('');
                }}
              />
            </div>
          )}
        </div>
      )}

      {/* Scrollable lesson prose */}
      <div className="flex-1 overflow-y-auto px-4 py-3 space-y-3">
        <h3 className="text-[17px] font-semibold text-[var(--text-1)]">{page.title}</h3>
        <div
          className="text-[14px] leading-relaxed text-[var(--text-1)] space-y-2 [&_ul]:list-disc [&_ul]:pl-5 [&_ol]:list-decimal [&_ol]:pl-5 [&_li]:my-1 [&_b]:font-semibold"
          dangerouslySetInnerHTML={{ __html: page.body }}
        />
        {page.kind === 'practice' && (
          <CompactActionButton
            label={`Start ${page.count || 5} practice puzzles`}
            primary
            onClick={() => onStartPractice(page.theme || 'any', page.count || 5)}
          />
        )}
        {page.kind === 'quiz' && (
          <CompactActionButton
            label="Start quiz"
            primary
            onClick={() => onStartQuiz(page.theme || 'mixed')}
          />
        )}
      </div>

      {/* Pinned footer navigation */}
      <div className="flex items-center justify-between px-3 py-2 border-t border-[var(--border)] bg-[var(--surface)] shrink-0">
        <CompactActionButton
          label="Back"
          disabled={pageIdx === 0}
          onClick={() => setPageIdx((i) => Math.max(0, i - 1))}
        />
        <span className="text-[12px] font-mono tabular-nums text-[var(--text-3)]">
          {pageIdx + 1} / {lesson.pages.length}
        </span>
        <CompactActionButton
          label={pageIdx + 1 === lesson.pages.length ? 'Finish lesson' : 'Next page'}
          primary
          onClick={() => {
            if (pageIdx + 1 < lesson.pages.length) setPageIdx((i) => i + 1);
            else onFinish();
          }}
        />
      </div>
    </div>
  );
}

import React, { useEffect, useMemo, useState } from 'react';
import { BarChart3, BookOpen, Gamepad2, Puzzle, Settings } from 'lucide-react';
import { ALL_LESSONS } from './data/lessonsData';
import { PUZZLE_ROWS } from './data/puzzlesData';
import {
  DEFAULT_SETTINGS,
  buildPalette,
  paletteToCssVars,
  type PreviewSettings,
} from './preview/themes';
import { PlayView } from './preview/PlayView';
import { LearnView } from './preview/LearnView';
import { TrainView, type QuizKind } from './preview/TrainView';
import {
  LicensesDialog,
  ProgressSheet,
  SettingsSheet,
  type PreviewProgress,
} from './preview/Sheets';

type AppTab = 'play' | 'learn' | 'train';

const SETTINGS_KEY = 'cc_preview_settings_v1';
const PROGRESS_KEY = 'cc_preview_progress_v1';

const DEFAULT_PROGRESS: PreviewProgress = {
  puzzleRating: 1200,
  streak: 0,
  bestStreak: 3,
  puzzlesSolved: 4,
  puzzlesTotal: PUZZLE_ROWS.length,
  completedLessons: ['b1-board'],
  lessonsTotal: ALL_LESSONS.length,
  accuracyHistory: [64, 71, 69, 78, 82],
  quizzesTaken: 0,
  quizBestPct: 0,
};

function loadJson<T>(key: string, fallback: T): T {
  try {
    const raw = localStorage.getItem(key);
    return raw ? { ...fallback, ...JSON.parse(raw) } : fallback;
  } catch {
    return fallback;
  }
}

export function App() {
  const [settings, setSettings] = useState<PreviewSettings>(() =>
    loadJson(SETTINGS_KEY, DEFAULT_SETTINGS),
  );
  const [progress, setProgress] = useState<PreviewProgress>(() =>
    loadJson(PROGRESS_KEY, DEFAULT_PROGRESS),
  );
  const [tab, setTab] = useState<AppTab>('play');
  const [trainSection, setTrainSection] = useState<'puzzles' | 'quiz'>('puzzles');
  const [puzzleTheme, setPuzzleTheme] = useState('any');
  const [practiceGoal, setPracticeGoal] = useState<{ count: number; fromLessonId?: string } | null>(
    null,
  );
  const [quizKind, setQuizKind] = useState<QuizKind>('mixed');
  const [activeLessonId, setActiveLessonId] = useState<string | null>(null);
  const [showProgress, setShowProgress] = useState(false);
  const [showSettings, setShowSettings] = useState(false);
  const [showLicenses, setShowLicenses] = useState(false);
  const [toast, setToast] = useState<string | null>(null);

  useEffect(() => {
    try {
      localStorage.setItem(SETTINGS_KEY, JSON.stringify(settings));
    } catch {
      // ignore storage errors
    }
  }, [settings]);

  useEffect(() => {
    try {
      localStorage.setItem(PROGRESS_KEY, JSON.stringify(progress));
    } catch {
      // ignore storage errors
    }
  }, [progress]);

  useEffect(() => {
    if (!toast) return;
    const t = window.setTimeout(() => setToast(null), 2400);
    return () => window.clearTimeout(t);
  }, [toast]);

  const palette = useMemo(
    () => buildPalette(settings.themePreset, settings.accentId, settings.boardPaletteId),
    [settings.themePreset, settings.accentId, settings.boardPaletteId],
  );
  const cssVars = useMemo(() => paletteToCssVars(palette), [palette]);

  function updateSettings(patch: Partial<PreviewSettings>) {
    setSettings((s) => ({ ...s, ...patch }));
  }

  function handleActionLink(
    action: 'lesson' | 'puzzles' | 'quiz',
    arg: string,
    opts?: { count?: number; fromLessonId?: string },
  ) {
    if (action === 'lesson') {
      setActiveLessonId(arg || null);
      setTab('learn');
    } else if (action === 'puzzles') {
      setPuzzleTheme(arg || 'any');
      setPracticeGoal(
        opts?.count ? { count: opts.count, fromLessonId: opts.fromLessonId } : null,
      );
      setTrainSection('puzzles');
      setTab('train');
    } else {
      const normalized: QuizKind =
        arg === 'concepts' || arg === 'positions' || arg === 'mixed' ? arg : 'mixed';
      setQuizKind(normalized);
      setTrainSection('quiz');
      setTab('train');
    }
  }

  function handlePuzzleResult(solved: boolean, delta: number) {
    setProgress((p) => {
      const nextStreak = solved ? p.streak + 1 : 0;
      return {
        ...p,
        puzzleRating: Math.max(400, p.puzzleRating + delta),
        streak: nextStreak,
        bestStreak: Math.max(p.bestStreak, nextStreak),
        puzzlesSolved: solved ? p.puzzlesSolved + 1 : p.puzzlesSolved,
      };
    });
  }

  function handleQuizComplete(score: number, total: number) {
    const pct = total > 0 ? Math.round((score / total) * 100) : 0;
    setProgress((p) => ({
      ...p,
      quizzesTaken: (p.quizzesTaken ?? 0) + 1,
      quizBestPct: Math.max(p.quizBestPct ?? 0, pct),
    }));
    setToast(`Quiz complete · ${score}/${total} (${pct}%)`);
  }

  function handleRecordAccuracy(accPct: number) {
    setProgress((p) => ({
      ...p,
      accuracyHistory: [...p.accuracyHistory.slice(-11), accPct],
    }));
  }

  function handleCompleteLesson(id: string) {
    setProgress((p) => {
      if (p.completedLessons.includes(id)) return p;
      return { ...p, completedLessons: [...p.completedLessons, id] };
    });
    setToast('Lesson marked complete');
  }

  function handleResetProgress() {
    setProgress({
      ...DEFAULT_PROGRESS,
      puzzleRating: 1200,
      streak: 0,
      bestStreak: 0,
      puzzlesSolved: 0,
      completedLessons: [],
      accuracyHistory: [],
      quizzesTaken: 0,
      quizBestPct: 0,
    });
    setToast('Progress reset');
  }

  return (
    <div
      className="min-h-[100dvh] w-full flex flex-col items-center justify-center sm:p-4"
      style={{
        backgroundColor: palette.isLight ? '#E7E4DC' : '#0E1012',
      }}
    >
      {/* Phone-sized frame on desktop; edge-to-edge on mobile */}
      <div
        style={cssVars}
        className="relative w-full h-[100dvh] sm:w-[392px] sm:h-[min(820px,calc(100dvh-4rem))] sm:rounded-[28px] sm:border sm:border-[var(--border)] sm:shadow-2xl overflow-hidden flex flex-col bg-[var(--bg)] text-[var(--text-1)]"
      >
        {/* Slim 48px top bar */}
        <header className="h-[48px] shrink-0 flex items-center justify-between pl-4 pr-1.5 bg-[var(--surface)] border-b border-[var(--border)]">
          <span className="text-[17px] font-semibold tracking-tight text-[var(--text-1)] whitespace-nowrap">
            ChessCoach
          </span>
          <div className="flex items-center">
            <button
              type="button"
              aria-label="Progress"
              onClick={() => setShowProgress(true)}
              className="w-10 h-10 flex items-center justify-center rounded-lg text-[var(--text-2)] hover:bg-[var(--surface-el)] cursor-pointer"
            >
              <BarChart3 className="w-5 h-5" />
            </button>
            <button
              type="button"
              aria-label="Settings"
              onClick={() => setShowSettings(true)}
              className="w-10 h-10 flex items-center justify-center rounded-lg text-[var(--text-2)] hover:bg-[var(--surface-el)] cursor-pointer"
            >
              <Settings className="w-5 h-5" />
            </button>
          </div>
        </header>

        {/* Active screen */}
        <main className="flex-1 min-h-0 overflow-hidden">
          {tab === 'play' && (
            <PlayView
              palette={palette}
              level={settings.level}
              oppElo={settings.oppElo}
              depth={settings.depth}
              oppMs={settings.oppMs}
              liveCoaching={settings.liveCoaching}
              showArrows={settings.showArrows}
              explainTerms={settings.explainTerms}
              onCycleLevel={() =>
                updateSettings({ level: ((settings.level + 1) % 3) as 0 | 1 | 2 })
              }
              onActionLink={handleActionLink}
              onShowToast={setToast}
              onRecordAccuracy={handleRecordAccuracy}
            />
          )}
          {tab === 'learn' && (
            <LearnView
              palette={palette}
              completedLessons={progress.completedLessons}
              activeLessonId={activeLessonId}
              onOpenLesson={setActiveLessonId}
              onCloseLesson={() => setActiveLessonId(null)}
              onCompleteLesson={handleCompleteLesson}
              onStartPractice={(theme, count, fromLessonId) =>
                handleActionLink('puzzles', theme, { count, fromLessonId })
              }
              onStartQuiz={(kind) => handleActionLink('quiz', kind)}
            />
          )}
          {tab === 'train' && (
            <TrainView
              palette={palette}
              level={settings.level}
              section={trainSection}
              onChangeSection={setTrainSection}
              selectedTheme={puzzleTheme}
              onSelectTheme={(t) => {
                setPuzzleTheme(t);
                setPracticeGoal(null);
              }}
              practiceGoal={practiceGoal}
              onClearPracticeGoal={() => setPracticeGoal(null)}
              quizKind={quizKind}
              onChangeQuizKind={setQuizKind}
              puzzleRating={progress.puzzleRating}
              streak={progress.streak}
              onPuzzleResult={handlePuzzleResult}
              onQuizComplete={handleQuizComplete}
              onOpenLesson={(id) => handleActionLink('lesson', id)}
            />
          )}
        </main>

        {/* Minimal 3-tab bottom bar */}
        <nav className="h-[56px] shrink-0 grid grid-cols-3 gap-1 px-2 py-1 bg-[var(--surface)] border-t border-[var(--border)]">
          <NavBtn
            active={tab === 'play'}
            label="Play"
            icon={<Gamepad2 className="w-5 h-5" />}
            onClick={() => setTab('play')}
          />
          <NavBtn
            active={tab === 'learn'}
            label="Learn"
            icon={<BookOpen className="w-5 h-5" />}
            onClick={() => setTab('learn')}
          />
          <NavBtn
            active={tab === 'train'}
            label="Train"
            icon={<Puzzle className="w-5 h-5" />}
            onClick={() => setTab('train')}
          />
        </nav>

        {/* Toast snackbar */}
        {toast && (
          <div className="absolute bottom-[64px] left-3 right-3 z-50 rounded-[10px] bg-[var(--surface-hi)] border border-[var(--border)] px-3.5 py-2.5 text-[12px] font-medium text-[var(--text-1)] shadow-lg">
            {toast}
          </div>
        )}

        {showProgress && (
          <ProgressSheet
            progress={progress}
            palette={palette}
            onClose={() => setShowProgress(false)}
            onAction={handleActionLink}
          />
        )}
        {showSettings && (
          <SettingsSheet
            settings={settings}
            onUpdate={updateSettings}
            onClose={() => setShowSettings(false)}
            onOpenLicenses={() => setShowLicenses(true)}
            onResetProgress={handleResetProgress}
          />
        )}
        {showLicenses && <LicensesDialog onClose={() => setShowLicenses(false)} />}
      </div>

      {/* Quiet desktop caption below frame */}
      <p
        className="hidden sm:block mt-2.5 text-[11px]"
        style={{ color: palette.isLight ? '#615F58' : '#7F8A96' }}
      >
        ChessCoach 2.0 · Play &amp; Review, Lessons, Puzzles &amp; Quizzes
      </p>
    </div>
  );
}

function NavBtn({
  active,
  label,
  icon,
  onClick,
}: {
  active: boolean;
  label: string;
  icon: React.ReactNode;
  onClick: () => void;
}) {
  return (
    <button
      type="button"
      onClick={onClick}
      className={`h-full rounded-[10px] flex flex-col items-center justify-center gap-0.5 transition-colors cursor-pointer ${
        active
          ? 'bg-[var(--accent-soft)] text-[var(--accent)] font-semibold'
          : 'text-[var(--text-3)] font-medium hover:text-[var(--text-2)]'
      }`}
    >
      {icon}
      <span className="text-[11px] leading-none">{label}</span>
    </button>
  );
}

export default App;

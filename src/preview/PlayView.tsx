import React, { useMemo, useRef, useState } from 'react';
import { Chess, type Move } from 'chess.js';
import {
  ArrowUpDown,
  ChevronDown,
  ChevronLeft,
  ChevronRight,
  ChevronUp,
  ChevronsLeft,
  ChevronsRight,
  MoreVertical,
  Plus,
  Send,
  Undo2,
  X,
} from 'lucide-react';
import { SAMPLE_GAMES } from '../data/sampleGames';
import type { CoachPalette } from './themes';
import { ChessBoard, PromotionModal } from './ChessBoard';
import {
  CompactActionButton,
  EvalGraph,
  SegmentedControl,
  StackedChoiceRow,
  VerticalEvalBar,
} from './components';
import {
  answerCoachQuestion,
  computeBestHint,
  cpToWinPct,
  evaluateWhiteCp,
  findThreats,
  formatEval,
  MOVE_CLASS_LEGEND,
  pickEngineMove,
  reviewMoveAtPly,
  type BoardArrow,
  type MoveReview,
} from './coachHelper';

export type PlayPanelTab = 'coach' | 'moves' | 'ask' | 'summary';

export interface AskItem {
  isUser: boolean;
  text: string;
  action?: 'lesson' | 'puzzles' | 'quiz';
  arg?: string;
}

export interface GameTab {
  id: string;
  label: string;
  mode: 'play' | 'analysis';
  humanColor: 'w' | 'b';
  initialFen?: string;
  moves: Move[];
  cursor: number;
  flipped: boolean;
  panelTab: PlayPanelTab;
  askHistory: AskItem[];
  threatsHtml: string | null;
  threatsArrows: BoardArrow[];
  hintText: { title: string; reason: string; arrows: BoardArrow[] } | null;
  reviews: Record<number, MoveReview>;
}

function replayTo(initialFen: string | undefined, moves: Move[], cursor: number): Chess {
  const c = initialFen ? new Chess(initialFen) : new Chess();
  const limit = Math.max(0, Math.min(moves.length, cursor));
  for (let i = 0; i < limit; i++) c.move(moves[i]);
  return c;
}

export function createInitialTabs(): GameTab[] {
  const opera = new Chess();
  opera.loadPgn(SAMPLE_GAMES[0].pgn);
  const operaMoves = opera.history({ verbose: true });
  const reviews: Record<number, MoveReview> = {};
  for (let i = 0; i < operaMoves.length; i++) {
    const r = reviewMoveAtPly(operaMoves, i);
    if (r) reviews[i] = r;
  }

  return [
    {
      id: 'tab-1',
      label: 'Morphy vs Duke',
      mode: 'analysis',
      humanColor: 'w',
      moves: operaMoves,
      cursor: 18,
      flipped: false,
      panelTab: 'coach',
      askHistory: [],
      threatsHtml: null,
      threatsArrows: [],
      hintText: null,
      reviews,
    },
    {
      id: 'tab-2',
      label: 'White · 1400',
      mode: 'play',
      humanColor: 'w',
      moves: [],
      cursor: 0,
      flipped: false,
      panelTab: 'coach',
      askHistory: [],
      threatsHtml: null,
      threatsArrows: [],
      hintText: null,
      reviews: {},
    },
  ];
}

export function PlayView({
  palette,
  level,
  oppElo,
  showArrows,
  onCycleLevel,
  onActionLink,
  onShowToast,
}: {
  palette: CoachPalette;
  level: 0 | 1 | 2;
  oppElo: number;
  showArrows: boolean;
  onCycleLevel: () => void;
  onActionLink: (action: 'lesson' | 'puzzles' | 'quiz', arg: string) => void;
  onShowToast: (msg: string) => void;
}) {
  const [tabs, setTabs] = useState<GameTab[]>(createInitialTabs);
  const [activeId, setActiveId] = useState<string>('tab-1');
  const [selectedSq, setSelectedSq] = useState('');
  const [pendingPromo, setPendingPromo] = useState<{ from: string; to: string } | null>(null);
  const [menuOpen, setMenuOpen] = useState(false);
  const [newTabOpen, setNewTabOpen] = useState(false);
  const [showDetails, setShowDetails] = useState(false);
  const [askInput, setAskInput] = useState('');
  const [showFenModal, setShowFenModal] = useState(false);
  const [fenDraft, setFenDraft] = useState('');
  const [fenNewTab, setFenNewTab] = useState(false);
  const [showPgnModal, setShowPgnModal] = useState(false);
  const [pgnDraft, setPgnDraft] = useState('');
  const [pgnNewTab, setPgnNewTab] = useState(false);
  const nextIdRef = useRef(3);

  const tab = tabs.find((t) => t.id === activeId) ?? tabs[0];

  const chess = useMemo(
    () => replayTo(tab.initialFen, tab.moves, tab.cursor),
    [tab.initialFen, tab.moves, tab.cursor],
  );
  const whiteCp = useMemo(() => evaluateWhiteCp(chess), [chess]);
  const winPct = cpToWinPct(whiteCp);
  const evalText = formatEval(whiteCp);

  const evalGraph = useMemo(() => {
    const c = tab.initialFen ? new Chess(tab.initialFen) : new Chess();
    const arr = [cpToWinPct(evaluateWhiteCp(c))];
    for (const m of tab.moves) {
      c.move(m);
      arr.push(cpToWinPct(evaluateWhiteCp(c)));
    }
    return arr;
  }, [tab.initialFen, tab.moves]);

  const lastMove = tab.cursor > 0 ? tab.moves[tab.cursor - 1] : null;
  const activeReview = tab.cursor > 0 ? tab.reviews[tab.cursor - 1] ?? null : null;

  const legalTargets = useMemo(() => {
    if (!selectedSq) return [];
    return chess.moves({ square: selectedSq as never, verbose: true }).map((m) => m.to);
  }, [chess, selectedSq]);

  const arrows: BoardArrow[] = useMemo(() => {
    if (!showArrows) return [];
    if (tab.hintText) return tab.hintText.arrows;
    if (tab.threatsHtml) return tab.threatsArrows;
    if (
      activeReview &&
      (activeReview.cls === 'Inaccuracy' || activeReview.cls === 'Mistake' || activeReview.cls === 'Blunder')
    ) {
      return [{ from: activeReview.bestFrom, to: activeReview.bestTo, color: palette.accent }];
    }
    return [];
  }, [showArrows, tab.hintText, tab.threatsHtml, tab.threatsArrows, activeReview, palette.accent]);

  function updateTab(id: string, fn: (t: GameTab) => GameTab) {
    setTabs((prev) => prev.map((t) => (t.id === id ? fn(t) : t)));
  }

  function clearTransient(t: GameTab): GameTab {
    return { ...t, hintText: null, threatsHtml: null, threatsArrows: [] };
  }

  function commitMove(from: string, to: string, promo: 'q' | 'r' | 'b' | 'n' = 'q') {
    const baseMoves = tab.moves.slice(0, tab.cursor);
    const c = replayTo(tab.initialFen, baseMoves, baseMoves.length);
    let mv: Move | null = null;
    try {
      mv = c.move({ from, to, promotion: promo });
    } catch {
      return;
    }
    if (!mv) return;
    const nextMoves = [...baseMoves, mv];
    const rev = reviewMoveAtPly(nextMoves, nextMoves.length - 1, tab.initialFen);
    const nextReviews = { ...tab.reviews };
    if (rev) nextReviews[rev.ply] = rev;

    setSelectedSq('');
    setPendingPromo(null);

    const tabId = tab.id;
    const initFen = tab.initialFen;
    updateTab(tabId, (t) => ({
      ...clearTransient(t),
      moves: nextMoves,
      cursor: nextMoves.length,
      reviews: nextReviews,
    }));

    if (tab.mode === 'play' && !c.isGameOver() && c.turn() !== tab.humanColor) {
      window.setTimeout(() => {
        const reply = pickEngineMove(c, oppElo);
        if (!reply) return;
        const withReply = [...nextMoves, reply];
        const r2 = reviewMoveAtPly(withReply, withReply.length - 1, initFen);
        updateTab(tabId, (cur) => ({
          ...cur,
          moves: withReply,
          cursor: withReply.length,
          reviews: r2 ? { ...cur.reviews, [r2.ply]: r2 } : cur.reviews,
        }));
      }, 260);
    }
  }

  function onSquareTap(sq: string) {
    if (selectedSq && sq !== selectedSq) {
      const matching = chess
        .moves({ square: selectedSq as never, verbose: true })
        .filter((m) => m.to === sq);
      if (matching.length > 0) {
        if (matching.some((m) => m.flags.includes('p'))) {
          setPendingPromo({ from: selectedSq, to: sq });
        } else {
          commitMove(selectedSq, sq);
        }
        return;
      }
    }
    const pc = chess.get(sq as never);
    if (!pc || pc.color !== chess.turn()) {
      setSelectedSq('');
      return;
    }
    if (tab.mode === 'play' && (pc.color !== tab.humanColor || tab.cursor !== tab.moves.length)) {
      setSelectedSq('');
      return;
    }
    setSelectedSq(sq);
  }

  function addTab(kind: 'white' | 'black' | 'analysis' | 'opera' | 'immortal') {
    if (tabs.length >= 6) {
      onShowToast('Up to 6 game tabs can be open at once.');
      return;
    }
    const id = `tab-${nextIdRef.current++}`;
    let newTab: GameTab;
    if (kind === 'opera' || kind === 'immortal') {
      const sample = SAMPLE_GAMES[kind === 'opera' ? 0 : 1];
      const c = new Chess();
      c.loadPgn(sample.pgn);
      const mvs = c.history({ verbose: true });
      const reviews: Record<number, MoveReview> = {};
      mvs.forEach((_, i) => {
        const r = reviewMoveAtPly(mvs, i);
        if (r) reviews[i] = r;
      });
      newTab = {
        id,
        label: kind === 'opera' ? 'Morphy vs Duke' : 'Anderssen vs K.',
        mode: 'analysis',
        humanColor: 'w',
        moves: mvs,
        cursor: Math.min(18, mvs.length),
        flipped: false,
        panelTab: 'coach',
        askHistory: [],
        threatsHtml: null,
        threatsArrows: [],
        hintText: null,
        reviews,
      };
    } else {
      newTab = {
        id,
        label:
          kind === 'white'
            ? `White · ${oppElo}`
            : kind === 'black'
            ? `Black · ${oppElo}`
            : `Board ${tabs.length + 1}`,
        mode: kind === 'analysis' ? 'analysis' : 'play',
        humanColor: kind === 'black' ? 'b' : 'w',
        moves: [],
        cursor: 0,
        flipped: kind === 'black',
        panelTab: 'coach',
        askHistory: [],
        threatsHtml: null,
        threatsArrows: [],
        hintText: null,
        reviews: {},
      };
    }
    setTabs((prev) => [...prev, newTab]);
    setActiveId(id);
    setSelectedSq('');
    setNewTabOpen(false);
    setMenuOpen(false);

    if (kind === 'black') {
      window.setTimeout(() => {
        const c = new Chess();
        const reply = pickEngineMove(c, oppElo);
        if (!reply) return;
        updateTab(id, (cur) => ({ ...cur, moves: [reply], cursor: 1 }));
      }, 260);
    }
  }

  function closeTab(id: string) {
    if (tabs.length <= 1) {
      onShowToast('Keep at least one game tab open.');
      return;
    }
    const idx = tabs.findIndex((t) => t.id === id);
    const next = tabs.filter((t) => t.id !== id);
    setTabs(next);
    if (activeId === id) setActiveId(next[Math.min(idx, next.length - 1)].id);
    setSelectedSq('');
  }

  function runReviewAll() {
    if (tab.moves.length === 0) {
      onShowToast('Play a few moves or load a game first.');
      return;
    }
    const reviews: Record<number, MoveReview> = {};
    for (let i = 0; i < tab.moves.length; i++) {
      const r = reviewMoveAtPly(tab.moves, i, tab.initialFen);
      if (r) reviews[i] = r;
    }
    updateTab(tab.id, (t) => ({ ...clearTransient(t), reviews, panelTab: 'summary' }));
    onShowToast(`Reviewed ${tab.moves.length} half-moves`);
  }

  function handleHint() {
    const h = computeBestHint(chess);
    if (!h) return;
    updateTab(tab.id, (t) => ({
      ...t,
      threatsHtml: null,
      threatsArrows: [],
      hintText: { title: `Best move: ${h.move.san} · ${h.evalText}`, reason: h.reason, arrows: h.arrows },
      panelTab: 'coach',
    }));
  }

  function handleThreats() {
    const th = findThreats(chess);
    updateTab(tab.id, (t) => ({
      ...t,
      hintText: null,
      threatsHtml: th.html,
      threatsArrows: th.arrows,
      panelTab: 'coach',
    }));
  }

  function submitAsk(question: string) {
    const q = question.trim();
    if (!q) return;
    const ans = answerCoachQuestion(q, chess, activeReview);
    updateTab(tab.id, (t) => ({
      ...t,
      panelTab: 'ask',
      askHistory: [
        ...t.askHistory,
        { isUser: true, text: q },
        { isUser: false, text: ans.html, action: ans.action, arg: ans.arg },
      ],
    }));
    setAskInput('');
  }

  function loadFen(openInNewTab = fenNewTab) {
    const f = fenDraft.trim().replace(/\s*\n\s*/g, ' ');
    if (!f) {
      onShowToast('Paste a FEN string first.');
      return;
    }
    let normalized = '';
    let turn: 'w' | 'b' = 'w';
    try {
      const check = new Chess(f);
      normalized = check.fen();
      turn = check.turn();
    } catch {
      onShowToast('Invalid FEN string — check spacing and ranks.');
      return;
    }

    if (openInNewTab) {
      if (tabs.length >= 6) {
        onShowToast('Up to 6 game tabs can be open at once.');
        return;
      }
      const id = `tab-${nextIdRef.current++}`;
      const newTab: GameTab = {
        id,
        label: 'FEN Position',
        mode: 'analysis',
        humanColor: turn,
        initialFen: normalized,
        moves: [],
        cursor: 0,
        flipped: turn === 'b',
        panelTab: 'coach',
        askHistory: [],
        threatsHtml: null,
        threatsArrows: [],
        hintText: null,
        reviews: {},
      };
      setTabs((prev) => [...prev, newTab]);
      setActiveId(id);
    } else {
      updateTab(tab.id, (t) => ({
        ...clearTransient(t),
        label: 'FEN Position',
        mode: 'analysis',
        humanColor: turn,
        initialFen: normalized,
        moves: [],
        cursor: 0,
        flipped: turn === 'b',
        reviews: {},
        panelTab: 'coach',
      }));
    }
    setSelectedSq('');
    setPendingPromo(null);
    setShowFenModal(false);
    setFenDraft('');
    onShowToast('Loaded position from FEN');
  }

  function loadPgn(openInNewTab = pgnNewTab) {
    const raw = pgnDraft.trim();
    if (!raw) {
      onShowToast('Paste a PGN first.');
      return;
    }
    const parser = new Chess();
    try {
      parser.loadPgn(raw);
    } catch {
      onShowToast('Could not parse PGN — check the move text.');
      return;
    }
    const mvs = parser.history({ verbose: true });
    const headers = parser.header();
    const startFen = headers.FEN ? headers.FEN.trim() : undefined;
    if (mvs.length === 0 && !startFen) {
      onShowToast('No moves found in that PGN.');
      return;
    }
    const reviews: Record<number, MoveReview> = {};
    for (let i = 0; i < mvs.length; i++) {
      const r = reviewMoveAtPly(mvs, i, startFen);
      if (r) reviews[i] = r;
    }
    const wName = headers.White?.trim();
    const bName = headers.Black?.trim();
    const label =
      wName && bName && wName !== '?' && bName !== '?'
        ? `${wName.split(',')[0]} vs ${bName.split(',')[0]}`
        : 'Pasted PGN';

    if (openInNewTab) {
      if (tabs.length >= 6) {
        onShowToast('Up to 6 game tabs can be open at once.');
        return;
      }
      const id = `tab-${nextIdRef.current++}`;
      const newTab: GameTab = {
        id,
        label: label.slice(0, 22),
        mode: 'analysis',
        humanColor: 'w',
        initialFen: startFen,
        moves: mvs,
        cursor: mvs.length,
        flipped: false,
        panelTab: 'coach',
        askHistory: [],
        threatsHtml: null,
        threatsArrows: [],
        hintText: null,
        reviews,
      };
      setTabs((prev) => [...prev, newTab]);
      setActiveId(id);
    } else {
      updateTab(tab.id, (t) => ({
        ...clearTransient(t),
        label: label.slice(0, 22),
        mode: 'analysis',
        humanColor: 'w',
        initialFen: startFen,
        moves: mvs,
        cursor: mvs.length,
        flipped: false,
        reviews,
        panelTab: 'coach',
      }));
    }
    setSelectedSq('');
    setPendingPromo(null);
    setShowPgnModal(false);
    setPgnDraft('');
    onShowToast(`Loaded PGN · ${mvs.length} half-moves`);
  }

  const levelNames = ['Beginner', 'Intermediate', 'Advanced'];
  const statusText = chess.isCheckmate()
    ? `Checkmate · ${chess.turn() === 'w' ? 'Black' : 'White'} wins`
    : chess.isDraw()
    ? 'Draw'
    : tab.mode === 'play'
    ? chess.turn() === tab.humanColor
      ? 'Your turn'
      : 'Opponent thinking…'
    : `${chess.turn() === 'w' ? 'White' : 'Black'} to move`;

  const movePairs = useMemo(() => {
    const out: { num: number; w?: { mv: Move; ply: number }; b?: { mv: Move; ply: number } }[] = [];
    for (let i = 0; i < tab.moves.length; i += 2) {
      out.push({
        num: i / 2 + 1,
        w: { mv: tab.moves[i], ply: i },
        b: tab.moves[i + 1] ? { mv: tab.moves[i + 1], ply: i + 1 } : undefined,
      });
    }
    return out;
  }, [tab.moves]);

  return (
    <div className="h-full flex flex-col bg-[var(--bg)] relative">
      {/* 1. Multi-game tab strip */}
      <div className="h-[38px] shrink-0 flex items-center gap-1 px-1.5 bg-[var(--surface)] border-b border-[var(--border)]">
        <div className="flex-1 flex items-center gap-1 overflow-x-auto no-scrollbar">
          {tabs.map((t) => {
            const active = t.id === tab.id;
            return (
              <div
                key={t.id}
                onClick={() => {
                  setActiveId(t.id);
                  setSelectedSq('');
                }}
                className={`h-[28px] shrink-0 flex items-center gap-1 rounded-[6px] pl-2.5 pr-1 text-[12px] cursor-pointer transition-colors ${
                  active
                    ? 'bg-[var(--accent-soft)] text-[var(--accent)] font-semibold border border-[var(--accent)]/60'
                    : 'bg-[var(--surface-el)] text-[var(--text-2)] border border-[var(--border)]'
                }`}
              >
                <span className="max-w-[116px] truncate">{t.label}</span>
                {tabs.length > 1 ? (
                  <button
                    type="button"
                    aria-label={`Close ${t.label}`}
                    onClick={(e) => {
                      e.stopPropagation();
                      closeTab(t.id);
                    }}
                    className="w-4 h-4 flex items-center justify-center rounded hover:bg-black/15 text-[var(--text-3)] cursor-pointer"
                  >
                    <X className="w-3 h-3" />
                  </button>
                ) : (
                  <span className="w-1" />
                )}
              </div>
            );
          })}
        </div>
        <button
          type="button"
          aria-label="New game tab"
          onClick={() => setNewTabOpen(true)}
          className="w-[28px] h-[28px] shrink-0 flex items-center justify-center rounded-[6px] bg-[var(--surface-el)] border border-[var(--border)] text-[var(--accent)] hover:opacity-90 cursor-pointer"
        >
          <Plus className="w-4 h-4" />
        </button>
      </div>

      {/* 2. Pinned vertical eval bar + chessboard */}
      <div className="shrink-0 flex justify-center px-3 py-1.5">
        <div className="flex items-stretch gap-2 w-full max-w-[322px]">
          <VerticalEvalBar
            winPctWhite={winPct}
            evalText={evalText}
            flipped={tab.flipped}
          />
          <div className="flex-1 min-w-0">
            <ChessBoard
              fen={chess.fen()}
              palette={palette}
              flipped={tab.flipped}
              interactive
              lastFrom={lastMove?.from ?? ''}
              lastTo={lastMove?.to ?? ''}
              selectedSq={selectedSq}
              legalTargets={legalTargets}
              arrows={arrows}
              onSquareTap={onSquareTap}
            />
          </div>
        </div>
      </div>

      {/* 3. Status + balanced single-row transport bar */}
      <div className="shrink-0 bg-[var(--surface)] border-y border-[var(--border)] relative">
        <div className="flex items-center justify-between px-3 py-1 text-[12px]">
          <span className="text-[var(--text-2)] truncate">{statusText}</span>
          <button
            type="button"
            onClick={onCycleLevel}
            className="text-[var(--accent)] font-medium px-2 py-0.5 rounded hover:bg-[var(--surface-el)] cursor-pointer whitespace-nowrap"
          >
            {levelNames[level]}
          </button>
        </div>
        <div className="flex items-center justify-between px-1 h-[40px]">
          <TransportIcon aria="First move" onClick={() => updateTab(tab.id, (t) => ({ ...clearTransient(t), cursor: 0 }))}>
            <ChevronsLeft className="w-4 h-4" />
          </TransportIcon>
          <TransportIcon
            aria="Previous move"
            onClick={() => updateTab(tab.id, (t) => ({ ...clearTransient(t), cursor: Math.max(0, t.cursor - 1) }))}
          >
            <ChevronLeft className="w-5 h-5" />
          </TransportIcon>
          <TransportIcon
            aria="Next move"
            onClick={() => updateTab(tab.id, (t) => ({ ...clearTransient(t), cursor: Math.min(t.moves.length, t.cursor + 1) }))}
          >
            <ChevronRight className="w-5 h-5" />
          </TransportIcon>
          <TransportIcon
            aria="Last move"
            onClick={() => updateTab(tab.id, (t) => ({ ...clearTransient(t), cursor: t.moves.length }))}
          >
            <ChevronsRight className="w-4 h-4" />
          </TransportIcon>
          <TransportIcon
            aria="Undo"
            onClick={() =>
              updateTab(tab.id, (t) => {
                const len = Math.max(0, t.moves.length - 1);
                return { ...clearTransient(t), moves: t.moves.slice(0, len), cursor: len };
              })
            }
          >
            <Undo2 className="w-4 h-4" />
          </TransportIcon>
          <TransportIcon
            aria="Flip board"
            onClick={() => updateTab(tab.id, (t) => ({ ...t, flipped: !t.flipped }))}
          >
            <ArrowUpDown className="w-4 h-4" />
          </TransportIcon>
          <button
            type="button"
            aria-label="Game options"
            onClick={() => setMenuOpen((o) => !o)}
            className="w-10 h-9 flex items-center justify-center rounded-lg text-[var(--accent)] hover:bg-[var(--surface-el)] cursor-pointer"
          >
            <MoreVertical className="w-4 h-4" />
          </button>
        </div>

        {menuOpen && (
          <div
            className="absolute right-2 top-[68px] z-30 w-52 rounded-[10px] bg-[var(--surface-el)] border border-[var(--border)] shadow-xl py-1 text-[13px]"
            onMouseLeave={() => setMenuOpen(false)}
          >
            <MenuBtn onClick={() => addTab('white')}>Play White in new tab</MenuBtn>
            <MenuBtn onClick={() => addTab('black')}>Play Black in new tab</MenuBtn>
            <MenuBtn onClick={() => addTab('analysis')}>Analysis board</MenuBtn>
            <div className="my-1 border-t border-[var(--border)]" />
            <MenuBtn onClick={() => addTab('opera')}>Load Opera Game (1858)</MenuBtn>
            <MenuBtn onClick={() => addTab('immortal')}>Load Immortal Game (1851)</MenuBtn>
            <MenuBtn
              onClick={() => {
                setMenuOpen(false);
                setPgnNewTab(false);
                setShowPgnModal(true);
              }}
            >
              Paste PGN here…
            </MenuBtn>
            <MenuBtn
              onClick={() => {
                setMenuOpen(false);
                setPgnNewTab(true);
                setShowPgnModal(true);
              }}
            >
              Paste PGN in new tab…
            </MenuBtn>
            <MenuBtn
              onClick={() => {
                setMenuOpen(false);
                setFenNewTab(false);
                setShowFenModal(true);
              }}
            >
              Load FEN here…
            </MenuBtn>
            <MenuBtn
              onClick={() => {
                setMenuOpen(false);
                setFenNewTab(true);
                setShowFenModal(true);
              }}
            >
              Load FEN in new tab…
            </MenuBtn>
          </div>
        )}
      </div>

      {/* 4. Integrated lower panel switcher: Coach | Moves | Ask | Summary */}
      <div className="shrink-0 px-3 py-2 bg-[var(--bg)]">
        <SegmentedControl
          items={[
            { id: 'coach', label: 'Coach' },
            { id: 'moves', label: 'Moves' },
            { id: 'ask', label: 'Ask' },
            { id: 'summary', label: 'Summary' },
          ]}
          selected={tab.panelTab}
          onSelect={(panelTab) => updateTab(tab.id, (t) => ({ ...t, panelTab }))}
        />
      </div>

      {/* 5. Scrollable lower panel body (board stays pinned!) */}
      <div className="flex-1 min-h-0 flex flex-col">
        {tab.panelTab === 'coach' && (
          <div className="flex-1 overflow-y-auto px-3 pb-3 space-y-2.5">
            <div className="flex items-center gap-2 overflow-x-auto pb-0.5">
              <CompactActionButton label="Review game" primary onClick={runReviewAll} />
              <CompactActionButton label="Hint" onClick={handleHint} />
              <CompactActionButton label="Threats" onClick={handleThreats} />
              <CompactActionButton
                label="Ask move"
                onClick={() =>
                  submitAsk(lastMove ? `Why was ${lastMove.san} good or bad?` : 'What should I play here?')
                }
              />
            </div>

            <div className="border-t border-[var(--border)] pt-2 space-y-2">
              {tab.hintText ? (
                <>
                  <div className="text-[14px] font-semibold text-[var(--accent)]">
                    {tab.hintText.title}
                  </div>
                  <p className="text-[13px] text-[var(--text-1)] leading-relaxed">
                    {tab.hintText.reason}
                  </p>
                </>
              ) : tab.threatsHtml ? (
                <div
                  className="text-[13px] text-[var(--text-1)] leading-relaxed [&_ul]:list-disc [&_ul]:pl-5 [&_li]:my-1"
                  dangerouslySetInnerHTML={{ __html: tab.threatsHtml }}
                />
              ) : activeReview ? (
                <>
                  <div className="flex items-center gap-2">
                    <span className="text-[16px] font-semibold text-[var(--text-1)]">
                      {activeReview.label}
                      {activeReview.symbol}
                    </span>
                    <span className="text-[13px] font-semibold" style={{ color: activeReview.color }}>
                      · {activeReview.cls}
                    </span>
                  </div>
                  <p className="text-[13px] font-medium text-[var(--text-1)] leading-relaxed">
                    {activeReview.summary}
                  </p>
                  {activeReview.what.map((line, i) => (
                    <div key={`w-${i}`} className="text-[13px] text-[var(--text-2)]">
                      • {line}
                    </div>
                  ))}
                  {activeReview.why.map((line, i) => (
                    <div key={`y-${i}`} className="text-[13px] text-[var(--text-1)]">
                      • {line}
                    </div>
                  ))}
                  {activeReview.fix.map((line, i) => (
                    <div key={`f-${i}`} className="text-[13px] text-[var(--accent)]">
                      • {line}
                    </div>
                  ))}
                  <div className="flex items-center gap-2 pt-1">
                    <CompactActionButton
                      label="Ask why"
                      onClick={() => submitAsk(`Why was ${activeReview.san} ${activeReview.cls.toLowerCase()}?`)}
                    />
                    {activeReview.lesson && (
                      <CompactActionButton
                        label="Open lesson"
                        onClick={() => onActionLink('lesson', activeReview.lesson!)}
                      />
                    )}
                  </div>
                  <div className="border-t border-[var(--border)] pt-2">
                    <button
                      type="button"
                      onClick={() => setShowDetails((d) => !d)}
                      className="w-full flex items-center justify-between text-[12px] font-semibold text-[var(--text-2)] py-1 cursor-pointer"
                    >
                      <span>{showDetails ? 'Hide details & alternatives' : 'Details, alternatives & terms'}</span>
                      {showDetails ? <ChevronUp className="w-4 h-4" /> : <ChevronDown className="w-4 h-4" />}
                    </button>
                    {showDetails && (
                      <div className="text-[12px] text-[var(--text-2)] space-y-1 pt-1 font-mono tabular-nums">
                        <div>
                          Before: {activeReview.evalBefore} · After: {activeReview.evalAfter}
                          {activeReview.dropPct >= 1 ? ` (${Math.round(activeReview.dropPct)}% drop)` : ''}
                        </div>
                        <div>Best engine choice: {activeReview.bestSan}</div>
                      </div>
                    )}
                  </div>
                </>
              ) : (
                <div className="space-y-1">
                  <div className="text-[14px] font-semibold text-[var(--text-1)]">
                    {tab.mode === 'play' ? 'Your move — tap any piece.' : 'Analysis board ready'}
                  </div>
                  <p className="text-[13px] text-[var(--text-2)] leading-relaxed">
                    Tap the + icon above to compare up to 6 games side by side, or switch to Ask anytime to question the board above.
                  </p>
                </div>
              )}
            </div>
          </div>
        )}

        {tab.panelTab === 'moves' && (
          <div className="flex-1 overflow-y-auto px-3 pb-3 space-y-2">
            {evalGraph.length >= 2 && (
              <EvalGraph
                evalGraph={evalGraph}
                cursor={tab.cursor}
                palette={palette}
                dots={Object.values(tab.reviews).map((r) => ({ ply: r.ply, color: r.color }))}
                onPickPly={(ply) => updateTab(tab.id, (t) => ({ ...clearTransient(t), cursor: ply }))}
              />
            )}
            {Object.keys(tab.reviews).length > 0 && (
              <div className="flex items-center gap-1.5 overflow-x-auto pb-0.5 no-scrollbar">
                {MOVE_CLASS_LEGEND.map((item) => (
                  <span
                    key={item.cls}
                    className="shrink-0 inline-flex items-center gap-1 px-1.5 py-0.5 rounded-[5px] text-[10px] font-semibold"
                    style={{
                      color: item.color,
                      backgroundColor: `${item.color}1E`,
                      border: `1px solid ${item.color}55`,
                    }}
                  >
                    <span
                      className="w-1.5 h-1.5 rounded-full"
                      style={{ backgroundColor: item.color }}
                    />
                    {item.cls}
                  </span>
                ))}
              </div>
            )}
            {movePairs.length === 0 ? (
              <div className="text-[13px] text-[var(--text-3)] pt-2">
                No moves played yet. Make a move, paste PGN, or load a sample game.
              </div>
            ) : (
              <div className="space-y-1">
                {movePairs.map((row) => (
                  <div key={row.num} className="flex items-center gap-1.5">
                    <span className="w-8 text-[12px] font-mono tabular-nums text-[var(--text-3)]">
                      {row.num}.
                    </span>
                    <MoveCell
                      label={row.w ? `${row.w.mv.san}${tab.reviews[row.w.ply]?.symbol ?? ''}` : ''}
                      active={row.w != null && tab.cursor === row.w.ply + 1}
                      color={row.w ? tab.reviews[row.w.ply]?.color : undefined}
                      cls={row.w ? tab.reviews[row.w.ply]?.cls : undefined}
                      onClick={() => row.w && updateTab(tab.id, (t) => ({ ...clearTransient(t), cursor: row.w!.ply + 1 }))}
                    />
                    <MoveCell
                      label={row.b ? `${row.b.mv.san}${tab.reviews[row.b.ply]?.symbol ?? ''}` : ''}
                      active={row.b != null && tab.cursor === row.b.ply + 1}
                      color={row.b ? tab.reviews[row.b.ply]?.color : undefined}
                      cls={row.b ? tab.reviews[row.b.ply]?.cls : undefined}
                      onClick={() => row.b && updateTab(tab.id, (t) => ({ ...clearTransient(t), cursor: row.b!.ply + 1 }))}
                    />
                  </div>
                ))}
              </div>
            )}
          </div>
        )}

        {tab.panelTab === 'ask' && (
          <div className="flex-1 min-h-0 flex flex-col">
            <div className="shrink-0 flex items-center gap-1.5 overflow-x-auto px-3 pb-2">
              {['Best move here?', 'Opponent threats?', 'Why was last move bad?', "What's the plan?", 'What is a fork?'].map(
                (prompt) => (
                  <CompactActionButton key={prompt} label={prompt} onClick={() => submitAsk(prompt)} />
                ),
              )}
            </div>
            <div className="flex-1 overflow-y-auto px-3 pb-2 space-y-2">
              {tab.askHistory.length === 0 ? (
                <p className="text-[13px] text-[var(--text-2)] leading-relaxed">
                  Ask directly about the board above — candidate moves, threats, openings, or chess concepts.
                </p>
              ) : (
                tab.askHistory.map((item, i) => (
                  <div
                    key={i}
                    className={`rounded-[10px] border border-[var(--border)] px-3 py-2 text-[13px] space-y-1 ${
                      item.isUser ? 'bg-[var(--surface-el)]' : 'bg-[var(--surface)]'
                    }`}
                  >
                    <div
                      className={`text-[11px] font-semibold ${
                        item.isUser ? 'text-[var(--accent-blue)]' : 'text-[var(--accent)]'
                      }`}
                    >
                      {item.isUser ? 'You' : 'Coach'}
                    </div>
                    {item.isUser ? (
                      <div className="text-[var(--text-1)]">{item.text}</div>
                    ) : (
                      <>
                        <div
                          className="text-[var(--text-1)] leading-relaxed [&_ul]:list-disc [&_ul]:pl-5 [&_li]:my-0.5"
                          dangerouslySetInnerHTML={{ __html: item.text }}
                        />
                        {item.action && item.arg && (
                          <button
                            type="button"
                            onClick={() => onActionLink(item.action!, item.arg!)}
                            className="text-[12px] font-semibold text-[var(--accent-blue)] cursor-pointer pt-0.5"
                          >
                            {item.action === 'lesson'
                              ? 'Open matching lesson'
                              : item.action === 'puzzles'
                              ? 'Practice matching puzzles'
                              : 'Start quiz'}
                          </button>
                        )}
                      </>
                    )}
                  </div>
                ))
              )}
            </div>
            <form
              onSubmit={(e) => {
                e.preventDefault();
                submitAsk(askInput);
              }}
              className="shrink-0 flex items-center gap-2 px-3 py-2 border-t border-[var(--border)] bg-[var(--surface)]"
            >
              <input
                type="text"
                value={askInput}
                onChange={(e) => setAskInput(e.target.value)}
                placeholder="Ask about this position…"
                className="flex-1 h-[40px] px-3 rounded-[10px] border border-[var(--border)] bg-[var(--bg)] text-[13px] text-[var(--text-1)] placeholder:text-[var(--text-3)] focus:outline-none focus:border-[var(--accent)]"
              />
              <button
                type="submit"
                disabled={!askInput.trim()}
                aria-label="Send question"
                className="w-[40px] h-[40px] rounded-[10px] flex items-center justify-center bg-[var(--accent)] text-[var(--on-accent)] disabled:bg-[var(--surface-el)] disabled:text-[var(--text-3)] cursor-pointer disabled:cursor-default shrink-0"
              >
                <Send className="w-4 h-4" />
              </button>
            </form>
          </div>
        )}

        {tab.panelTab === 'summary' && (
          <SummaryBody
            tab={tab}
            onJump={(ply) =>
              updateTab(tab.id, (t) => ({ ...clearTransient(t), cursor: ply + 1, panelTab: 'coach' }))
            }
            onRunReview={runReviewAll}
          />
        )}
      </div>

      {/* New game tab modal */}
      {newTabOpen && (
        <div
          className="absolute inset-0 z-40 bg-black/55 flex items-center justify-center p-4"
          onClick={() => setNewTabOpen(false)}
        >
          <div
            className="w-full max-w-[330px] rounded-[14px] bg-[var(--surface-el)] border border-[var(--border)] p-4 space-y-2.5"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="text-[16px] font-semibold text-[var(--text-1)]">Open new game tab</div>
            <StackedChoiceRow
              title="Play White vs Engine"
              subtitle={`Start fresh as White · ${oppElo} Elo`}
              highlighted
              onClick={() => addTab('white')}
            />
            <StackedChoiceRow
              title="Play Black vs Engine"
              subtitle="Engine plays the opening move"
              onClick={() => addTab('black')}
            />
            <StackedChoiceRow
              title="Blank analysis board"
              subtitle="Explore lines freely"
              onClick={() => addTab('analysis')}
            />
            <StackedChoiceRow
              title="Paste PGN in new tab"
              subtitle="Copy from Chess.com or Lichess"
              onClick={() => {
                setNewTabOpen(false);
                setPgnNewTab(true);
                setShowPgnModal(true);
              }}
            />
            <StackedChoiceRow
              title="Open The Opera Game (1858)"
              subtitle="Morphy vs Duke of Brunswick"
              onClick={() => addTab('opera')}
            />
            <StackedChoiceRow
              title="Open The Immortal Game (1851)"
              subtitle="Anderssen vs Kieseritzky"
              onClick={() => addTab('immortal')}
            />
            <div className="flex justify-end pt-1">
              <button
                type="button"
                onClick={() => setNewTabOpen(false)}
                className="text-[13px] font-medium text-[var(--text-2)] px-3 py-1.5 cursor-pointer"
              >
                Cancel
              </button>
            </div>
          </div>
        </div>
      )}

      {showPgnModal && (
        <div
          className="absolute inset-0 z-40 bg-black/55 flex items-center justify-center p-4"
          onClick={() => setShowPgnModal(false)}
        >
          <div
            className="w-full max-w-[344px] rounded-[14px] bg-[var(--surface-el)] border border-[var(--border)] p-4 space-y-3"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="text-[16px] font-semibold text-[var(--text-1)]">Paste PGN</div>
            <p className="text-[12px] text-[var(--text-2)] leading-snug">
              Paste full game PGN or moves (e.g. 1. e4 e5 2. Nf3 Nc6 …).
            </p>
            <textarea
              value={pgnDraft}
              onChange={(e) => setPgnDraft(e.target.value)}
              rows={6}
              placeholder={'[White "Player 1"]\n[Black "Player 2"]\n\n1. e4 e5 2. Nf3 Nc6 3. Bb5 a6'}
              className="w-full px-3 py-2 rounded-[10px] border border-[var(--border)] bg-[var(--bg)] text-[12px] font-mono text-[var(--text-1)] placeholder:text-[var(--text-3)] focus:outline-none focus:border-[var(--accent)] resize-none"
            />
            <div className="flex items-center justify-end gap-2 flex-wrap">
              <button
                type="button"
                onClick={() => setShowPgnModal(false)}
                className="text-[13px] text-[var(--text-2)] px-2.5 py-1.5 cursor-pointer"
              >
                Cancel
              </button>
              <button
                type="button"
                onClick={() => loadPgn(!pgnNewTab)}
                className="text-[12px] font-medium text-[var(--text-1)] px-2.5 py-1.5 rounded-[8px] border border-[var(--border)] bg-[var(--surface)] cursor-pointer"
              >
                {pgnNewTab ? 'Load here' : 'New tab'}
              </button>
              <button
                type="button"
                onClick={() => loadPgn(pgnNewTab)}
                className="text-[12px] font-semibold text-[var(--on-accent)] bg-[var(--accent)] px-3 py-1.5 rounded-[8px] cursor-pointer"
              >
                {pgnNewTab ? 'Open in new tab' : 'Load PGN'}
              </button>
            </div>
          </div>
        </div>
      )}

      {showFenModal && (
        <div
          className="absolute inset-0 z-40 bg-black/55 flex items-center justify-center p-4"
          onClick={() => setShowFenModal(false)}
        >
          <div
            className="w-full max-w-[344px] rounded-[14px] bg-[var(--surface-el)] border border-[var(--border)] p-4 space-y-3"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="text-[16px] font-semibold text-[var(--text-1)]">Load FEN</div>
            <input
              type="text"
              value={fenDraft}
              onChange={(e) => setFenDraft(e.target.value)}
              placeholder="Paste FEN string"
              className="w-full h-10 px-3 rounded-[10px] border border-[var(--border)] bg-[var(--bg)] text-[12px] font-mono text-[var(--text-1)] placeholder:text-[var(--text-3)] focus:outline-none focus:border-[var(--accent)]"
            />
            <div className="flex items-center justify-end gap-2">
              <button
                type="button"
                onClick={() => setShowFenModal(false)}
                className="text-[13px] text-[var(--text-2)] px-2.5 py-1.5 cursor-pointer"
              >
                Cancel
              </button>
              <button
                type="button"
                onClick={() => loadFen(!fenNewTab)}
                className="text-[12px] font-medium text-[var(--text-1)] px-2.5 py-1.5 rounded-[8px] border border-[var(--border)] bg-[var(--surface)] cursor-pointer"
              >
                {fenNewTab ? 'Load here' : 'New tab'}
              </button>
              <button
                type="button"
                onClick={() => loadFen(fenNewTab)}
                className="text-[12px] font-semibold text-[var(--on-accent)] bg-[var(--accent)] px-3 py-1.5 rounded-[8px] cursor-pointer"
              >
                {fenNewTab ? 'Open in new tab' : 'Load FEN'}
              </button>
            </div>
          </div>
        </div>
      )}

      {pendingPromo && (
        <PromotionModal
          isWhite={chess.turn() === 'w'}
          onSelect={(p) => commitMove(pendingPromo.from, pendingPromo.to, p)}
          onCancel={() => setPendingPromo(null)}
        />
      )}
    </div>
  );
}

function SummaryBody({
  tab,
  onJump,
  onRunReview,
}: {
  tab: GameTab;
  onJump: (ply: number) => void;
  onRunReview: () => void;
}) {
  const list = Object.values(tab.reviews).sort((a, b) => a.ply - b.ply);
  if (list.length === 0) {
    return (
      <div className="flex-1 overflow-y-auto px-3 pb-3 space-y-2">
        <div className="text-[15px] font-semibold text-[var(--text-1)]">No analysed moves yet.</div>
        <p className="text-[13px] text-[var(--text-2)]">
          Tap Review game to inspect accuracy, critical moments, and improvement ideas.
        </p>
        <CompactActionButton label="Review game" primary onClick={onRunReview} />
      </div>
    );
  }

  const countBySide = (color: 'w' | 'b') => {
    const items = list.filter((r) => (r.ply % 2 === 0 ? 'w' : 'b') === color);
    const bad = items.filter((r) => r.cls === 'Inaccuracy' || r.cls === 'Mistake' || r.cls === 'Blunder');
    const avgDrop = items.length ? items.reduce((s, r) => s + r.dropPct, 0) / items.length : 0;
    const acc = Math.max(0, Math.min(100, 100 - avgDrop * 2.2));
    return { items, bad, acc };
  };

  const w = countBySide('w');
  const b = countBySide('b');

  return (
    <div className="flex-1 overflow-y-auto px-3 pb-3 space-y-3">
      <div className="text-[15px] font-semibold text-[var(--text-1)]">{tab.label}</div>
      {[
        { label: 'White', data: w },
        { label: 'Black', data: b },
      ].map(({ label, data }) => (
        <div key={label} className="border-t border-[var(--border)] pt-2 space-y-1.5">
          <div className="flex items-center justify-between text-[13px]">
            <span className="font-semibold text-[var(--text-1)]">{label}</span>
            <span className="font-mono tabular-nums font-semibold text-[var(--accent)]">
              {data.acc.toFixed(1)}% · {data.items.length} moves
            </span>
          </div>
          {data.bad.length > 0 && (
            <div className="flex items-center gap-1.5 overflow-x-auto pb-0.5">
              {data.bad.map((m) => (
                <button
                  key={m.ply}
                  type="button"
                  onClick={() => onJump(m.ply)}
                  style={{ color: m.color }}
                  className="px-2 py-1 rounded-[6px] bg-[var(--surface-el)] font-mono tabular-nums text-[12px] font-semibold shrink-0 cursor-pointer"
                >
                  {m.label}
                </button>
              ))}
            </div>
          )}
        </div>
      ))}
    </div>
  );
}

function TransportIcon({
  aria,
  onClick,
  children,
}: {
  aria: string;
  onClick: () => void;
  children: React.ReactNode;
}) {
  return (
    <button
      type="button"
      aria-label={aria}
      onClick={onClick}
      className="w-10 h-9 flex items-center justify-center rounded-lg text-[var(--text-2)] hover:bg-[var(--surface-el)] hover:text-[var(--text-1)] cursor-pointer"
    >
      {children}
    </button>
  );
}

function MenuBtn({ children, onClick }: { children: React.ReactNode; onClick: () => void }) {
  return (
    <button
      type="button"
      onClick={onClick}
      className="w-full text-left px-3.5 py-2 text-[var(--text-1)] hover:bg-[var(--surface-hi)] cursor-pointer"
    >
      {children}
    </button>
  );
}

function MoveCell({
  label,
  active,
  color,
  cls,
  onClick,
}: {
  label: string;
  active: boolean;
  color?: string;
  cls?: string;
  onClick: () => void;
}) {
  if (!label) return <div className="flex-1" />;
  const hasReview = Boolean(color);
  return (
    <button
      type="button"
      onClick={onClick}
      title={cls ? `${label} · ${cls}` : label}
      style={
        active
          ? { color: 'var(--on-accent)', borderColor: color || 'var(--accent)' }
          : hasReview
          ? {
              color,
              backgroundColor: `${color}22`,
              borderColor: `${color}59`,
            }
          : undefined
      }
      className={`flex-1 h-[32px] px-2.5 rounded-[6px] text-left font-mono tabular-nums text-[13px] truncate cursor-pointer border transition-colors ${
        active
          ? 'bg-[var(--accent)] font-semibold'
          : hasReview
          ? 'font-semibold hover:opacity-90'
          : 'bg-[var(--surface)] border-transparent text-[var(--text-1)] hover:bg-[var(--surface-el)]'
      }`}
    >
      {label}
    </button>
  );
}

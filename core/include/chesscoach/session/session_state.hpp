// session_state.hpp - core Session state, tree projection, game lifecycle, navigation, previews & arrows.
#pragma once
#include <algorithm>
#include <atomic>
#include <cmath>
#include <functional>
#include <map>
#include <memory>
#include <mutex>
#include <optional>
#include <random>
#include <set>
#include <sstream>
#include <string>
#include <vector>

#include "../engine/import.hpp"
#include "../learning/ask.hpp"
#include "../learning/progress.hpp"
#include "../learning/quiz.hpp"
#include "../learning/report.hpp"
#include "managed_engine.hpp"
#include "session_types.hpp"
#include "tree.hpp"

namespace ch {

// Pure C++17 game, review, preview, and learning session controller.
class Session {
  public:
	enum class Mode { Free = 0, Play = 1 };

	// Settings
	int depth = 12;          // lighter mobile default; desktop passes 15
	int threads = 1;         // lite-single default (configurable 1..4)
	int hashMb = 32;         // lite-single default (configurable 16..256)
	int oppMs = 450;         // opponent move time ms (100..3000)
	int oppElo = 1400;       // 800..3190
	int multiPv = 3;         // analysis candidate lines (1..5)
	int searchTimeMs = 0;    // 0 = use depth; >0 = movetime ms
	bool limitStrength = true;
	Level level = Level::Beginner;
	bool liveCoaching = true;
	bool showArrows = true;
	bool explainTerms = true;
	bool showBestArrow = true;
	bool flipped = false;

	// State & per-side controller configuration (PvP / PvC / CvP / CvC)
	Mode mode = Mode::Free;
	int human = WHITE;
	bool whiteIsEngine = false;
	bool blackIsEngine = false;
	int whiteElo = 1400;
	int blackElo = 1400;
	bool whiteLimitStrength = true;
	bool blackLimitStrength = true;
	int analyseAs = -1;

	bool isSideEngine(int color) const { return color == WHITE ? whiteIsEngine : blackIsEngine; }
	bool isEngineTurn() const { return !gameOver && cursor == (int)moves.size() && isSideEngine(pos.back().stm); }
	bool hasEngineSide() const { return whiteIsEngine || blackIsEngine; }
	bool hasHumanSide() const { return !whiteIsEngine || !blackIsEngine; }
	bool isCvC() const { return whiteIsEngine && blackIsEngine; }
	int eloForSide(int color) const { return color == WHITE ? whiteElo : blackElo; }
	bool limitStrengthForSide(int color) const { return color == WHITE ? whiteLimitStrength : blackLimitStrength; }
	Position start;
	GameTree tree;
	int activeNodeId = 0;
	std::vector<int> line; // tree node IDs for the active projected line (size == moves.size() + 1)
	std::vector<Move> moves;
	std::vector<Position> pos;
	std::vector<Review> reviews;
	std::vector<char> has;
	std::vector<std::optional<Score>> evalW;
	std::map<std::string, std::string> tags;
	std::string result = "*";
	int cursor = 0;
	bool gameOver = false;
	std::atomic<int> generation{0};

	bool inVariation() const {
		return tree.alive(activeNodeId) && !tree.n[activeNodeId].original;
	}

	int branchPointPly() const {
		if (!inVariation()) return -1;
		int bp = tree.branchPoint(activeNodeId);
		return std::max(0, (int)tree.path(bp).size() - 1);
	}

	int variationRootId() const {
		return tree.variationRoot(activeNodeId);
	}

	bool hasSideLines() const {
		for (size_t i = 1; i < tree.n.size(); i++) {
			if (!tree.n[i].dead && !tree.n[i].original) return true;
		}
		return false;
	}

	void syncLineFromTree() {
		if (!tree.alive(activeNodeId)) activeNodeId = 0;
		line = tree.lineThrough(activeNodeId);
		if (line.empty()) line = {0};
		start = tree.n[0].pos;
		pos.clear();
		moves.clear();
		reviews.clear();
		has.clear();
		evalW.clear();
		pos.reserve(line.size());
		evalW.reserve(line.size());
		if (line.size() > 1) {
			moves.reserve(line.size() - 1);
			reviews.reserve(line.size() - 1);
			has.reserve(line.size() - 1);
		}
		int newCursor = 0;
		for (size_t i = 0; i < line.size(); i++) {
			int id = line[i];
			const auto &nd = tree.n[id];
			pos.push_back(nd.pos);
			evalW.push_back(nd.eval);
			if (i > 0) {
				moves.push_back(nd.m);
				reviews.push_back(nd.review);
				has.push_back(nd.has ? 1 : 0);
			}
			if (id == activeNodeId) newCursor = (int)i;
		}
		cursor = newCursor;
	}

	std::vector<Move> mainLineMoves() const {
		auto ml = tree.mainLine();
		std::vector<Move> out;
		if (ml.size() > 1) {
			out.reserve(ml.size() - 1);
			for (size_t i = 1; i < ml.size(); i++) out.push_back(tree.n[ml[i]].m);
		}
		return out;
	}

	// Hints & overlays
	int hintLevel = 0;
	int hintSq = -1;
	std::vector<SessionArrow> extraArrows;
	std::vector<SessionArrow> threatArrows; // Strictly Stockfish-verified threat arrows

	// Line preview
	bool previewing = false;
	std::vector<Position> prevPos;
	std::vector<Move> prevMv;
	std::vector<std::string> prevSan;
	int prevIdx = 0;

	// Progress & RNG
	Progress progress;
	std::mt19937 rng{std::random_device{}()};

	Session() { resetState(Mode::Free, WHITE, Position()); }

	void setProgressDir(const std::string &baseDir) {
		progress.loadFromDir(baseDir);
		level = (Level)std::max(0, std::min(2, progress.level));
	}

	void setLevel(Level lv) {
		level = lv;
		progress.level = (int)lv;
		if (!progress.path.empty()) progress.save();
	}

	int mySide() const {
		if (isCvC()) return -1;
		if (mode == Mode::Play && whiteIsEngine != blackIsEngine) return human;
		return analyseAs;
	}

	int bumpGeneration() { return ++generation; }

	void resetState(Mode m, int humanColor, const Position &p) {
		bumpGeneration();
		analyseAs = -1;
		mode = m;
		human = humanColor;
		whiteIsEngine = (m == Mode::Play && humanColor == BLACK);
		blackIsEngine = (m == Mode::Play && humanColor == WHITE);
		start = p;
		tree.reset(p);
		activeNodeId = 0;
		line = {0};
		moves.clear();
		pos.assign(1, p);
		reviews.clear();
		has.clear();
		evalW.assign(1, std::nullopt);
		tags.clear();
		result = "*";
		cursor = 0;
		gameOver = false;
		hintLevel = 0;
		hintSq = -1;
		extraArrows.clear();
		threatArrows.clear();
		previewing = false;
		prevPos.clear();
		prevMv.clear();
		prevSan.clear();
		prevIdx = 0;
		flipped = (m == Mode::Play && humanColor == BLACK);
	}

	void configureControllers(bool wEngine, bool bEngine, int wElo, int bElo, bool wLimit, bool bLimit) {
		whiteIsEngine = wEngine;
		blackIsEngine = bEngine;
		whiteElo = std::max(800, std::min(3190, wElo));
		blackElo = std::max(800, std::min(3190, bElo));
		whiteLimitStrength = wLimit;
		blackLimitStrength = bLimit;
		if (wEngine != bEngine) {
			mode = Mode::Play;
			human = wEngine ? BLACK : WHITE;
			flipped = (human == BLACK);
		} else if (wEngine && bEngine) {
			mode = Mode::Play;
			human = WHITE;
		} else {
			mode = Mode::Free;
		}
	}

	void newGame(Mode m, int humanColor) {
		resetState(m, humanColor, Position());
		tags["Event"] = m == Mode::Play ? "Practice game vs Stockfish" : "Analysis";
		tags["White"] = (m == Mode::Play && humanColor == WHITE) ? "You" : (m == Mode::Play ? "Stockfish" : "White");
		tags["Black"] = (m == Mode::Play && humanColor == BLACK) ? "You" : (m == Mode::Play ? "Stockfish" : "Black");
	}

	bool loadPgnText(const std::string &text, int asSide, std::string &err) {
		Import im = parseImport(text);
		if (im.kind == Import::None) { err = im.error; return false; }
		if (im.kind == Import::Fen) {
			resetState(Mode::Free, WHITE, im.pos);
			tags["FEN"] = im.pos.fen();
			return true;
		}
		resetState(Mode::Free, WHITE, im.game.start);
		analyseAs = asSide;
		tags = im.game.tags;
		result = im.game.result;
		tree.load(im.game.start, im.game.moves);
		activeNodeId = 0;
		syncLineFromTree();
		return true;
	}

	bool loadFenText(const std::string &fen, std::string &err) {
		Position p;
		if (!readFen(fen, p, err)) {
			if (!err.empty() && err.rfind("Invalid FEN", 0) != 0) err = "Invalid FEN: " + err + ".";
			return false;
		}
		resetState(Mode::Free, WHITE, p);
		tags["FEN"] = p.fen();
		return true;
	}

	std::string exportPgnString() const {
		std::ostringstream o;
		auto tg = tags;
		tg["Result"] = result;
		for (auto k : {"Event", "Site", "Date", "Round", "White", "Black", "Result"}) {
			o << "[" << k << " \"" << (tg.count(k) ? tg.at(k) : std::string("?")) << "\"]\n";
		}
		if (tg.count("FEN")) o << "[FEN \"" << tg.at("FEN") << "\"]\n";
		o << "\n";
		Position p = start;
		auto mlMoves = mainLineMoves();
		for (const auto &m : mlMoves) {
			o << (p.stm == WHITE ? std::to_string(p.full) + ". " : "") << p.san(m) << " ";
			p = p.after(m);
		}
		o << result << "\n";
		return o.str();
	}

	bool allMovesReviewed() const {
		if (moves.empty() || has.size() != moves.size()) return false;
		for (char c : has) if (!c) return false;
		return true;
	}

	std::string exportAnnotatedPgnString(std::string &err) const {
		if (!allMovesReviewed()) {
			err = "Run full game review first so every move is analysed.";
			return "";
		}
		std::ostringstream f;
		auto tg = tags;
		if (!tg.count("Event")) tg["Event"] = "Analysed game";
		tg["Annotator"] = "chesscoach";
		tg["Result"] = result;
		static const char *order[] = {"Event", "Site", "Date", "Round", "White", "Black", "Result"};
		std::set<std::string> done;
		for (auto o : order) {
			f << "[" << o << " \"" << (tg.count(o) ? tg[o] : std::string("?")) << "\"]\n";
			done.insert(o);
		}
		for (const auto &kv : tg) if (!done.count(kv.first)) f << "[" << kv.first << " \"" << kv.second << "\"]\n";
		f << "\n";
		std::string outLine;
		for (const auto &r : reviews) {
			std::string t = std::to_string(r.fullmove) + (r.mover == WHITE ? ". " : "... ") + r.san + clsSymbol(r.cls) + " {" + pgnComment(r) + "} ";
			if (outLine.size() + t.size() > 90) { f << outLine << "\n"; outLine.clear(); }
			outLine += t;
		}
		f << outLine << result << "\n";
		return f.str();
	}

	void pushMove(const Move &m) {
		int tip = line.empty() ? 0 : line.back();
		int nid = tree.add(tip, m);
		activeNodeId = nid;
		line.push_back(nid);
		moves.push_back(m);
		pos.push_back(tree.n[nid].pos);
		reviews.push_back(tree.n[nid].review);
		has.push_back(tree.n[nid].has ? 1 : 0);
		evalW.push_back(tree.n[nid].eval);
	}

	void truncateTo(int n) {
		n = std::max(0, std::min((int)moves.size(), n));
		if ((size_t)(n + 1) < line.size()) {
			int dropRoot = line[n + 1];
			if (!tree.locked || !tree.n[dropRoot].original) {
				tree.erase(dropRoot);
			}
		}
		line.resize(n + 1);
		activeNodeId = line.back();
		moves.resize(n);
		pos.resize(n + 1);
		reviews.resize(n);
		has.resize(n);
		evalW.resize(n + 1);
		gameOver = false;
		result = "*";
	}

	bool userMayMove(int color) const {
		if (previewing) return false;
		if (hasEngineSide()) {
			return !gameOver && !isSideEngine(color) && cursor == (int)moves.size() && pos.back().stm == color;
		}
		return currentPosition().stm == color;
	}

	bool applyMove(const Move &m, bool user) {
		if (previewing) return false;
		// Validate legality at insertion point
		bool atEnd = cursor == (int)moves.size();
		const Position &basePos = (user && !atEnd) ? pos[cursor] : pos.back();
		auto leg = basePos.legal();
		if (std::find(leg.begin(), leg.end(), m) == leg.end()) return false;

		int fromNode = (user && !atEnd && cursor < (int)line.size()) ? line[cursor] : (line.empty() ? 0 : line.back());
		if (user && (mode == Mode::Free || tree.locked) && (!atEnd || tree.locked)) {
			// In-place GameTree branching: original line is never overwritten.
			int child = tree.add(fromNode, m);
			activeNodeId = child;
			syncLineFromTree();
			hintLevel = 0;
			hintSq = -1;
			extraArrows.clear();
			threatArrows.clear();
			return true;
		}

		if (user && !atEnd) truncateTo(cursor);
		pushMove(m);
		hintLevel = 0;
		hintSq = -1;
		extraArrows.clear();
		threatArrows.clear();
		if (user || atEnd) cursor = (int)moves.size();
		if (cursor < (int)line.size()) activeNodeId = line[cursor];
		if (!inVariation()) {
			Status st = pos.back().status();
			if (st != Status::Ongoing) {
				gameOver = true;
				if (st == Status::Checkmate) result = pos.back().stm == WHITE ? "0-1" : "1-0";
				else result = "1/2-1/2";
			}
		}
		return true;
	}

	bool applyUciMove(const std::string &uci, bool user) {
		bool atEnd = cursor == (int)moves.size();
		const Position &basePos = (user && !atEnd) ? pos[cursor] : pos.back();
		Move m;
		if (!findLegal(basePos, uci, m)) return false;
		return applyMove(m, user);
	}

	// Always undo exactly 1 ply. When landing on an engine-controlled turn, the UI/ViewModel
	// triggers Stockfish to re-move immediately (if auto-play is active) or via Move now.
	// Original moves of a locked imported game are protected from Undo.
	bool undo() {
		if (previewing) endPreview();
		if (tree.locked) {
			if (!inVariation()) return false;
			int cur = activeNodeId;
			int par = tree.n[cur].parent;
			if (par < 0) return false;
			bool hasKids = !tree.n[cur].kids.empty();
			activeNodeId = par;
			if (!hasKids) tree.erase(cur);
			syncLineFromTree();
			bumpGeneration();
			hintLevel = 0;
			hintSq = -1;
			extraArrows.clear();
			threatArrows.clear();
			return true;
		}
		if (moves.empty()) return false;
		int n = (int)moves.size() - 1;
		truncateTo(std::max(0, n));
		bumpGeneration();
		cursor = (int)moves.size();
		activeNodeId = line.empty() ? 0 : line[cursor];
		hintLevel = 0;
		hintSq = -1;
		extraArrows.clear();
		threatArrows.clear();
		return true;
	}

	void goTo(int c) {
		if (previewing) endPreview();
		c = std::max(0, std::min((int)moves.size(), c));
		if (c != cursor) {
			extraArrows.clear();
			threatArrows.clear();
			hintSq = -1;
			hintLevel = 0;
		}
		cursor = c;
		if (cursor < (int)line.size()) activeNodeId = line[cursor];
	}

	bool goToNode(int nodeId) {
		if (previewing) endPreview();
		if (!tree.alive(nodeId)) return false;
		if (nodeId != activeNodeId) {
			extraArrows.clear();
			threatArrows.clear();
			hintSq = -1;
			hintLevel = 0;
		}
		activeNodeId = nodeId;
		syncLineFromTree();
		return true;
	}

	bool returnToGame() {
		if (!inVariation()) return false;
		return goToNode(tree.branchPoint(activeNodeId));
	}

	bool deleteVariation() {
		int vr = tree.variationRoot(activeNodeId);
		if (vr <= 0 || !tree.alive(vr)) return false;
		int par = tree.n[vr].parent;
		tree.erase(vr);
		activeNodeId = tree.alive(par) ? par : 0;
		syncLineFromTree();
		bumpGeneration();
		extraArrows.clear();
		threatArrows.clear();
		hintSq = -1;
		hintLevel = 0;
		return true;
	}

	void stepBack() {
		if (previewing) stepPreview(-1);
		else goTo(cursor - 1);
	}

	void stepFwd() {
		if (previewing) stepPreview(+1);
		else goTo(cursor + 1);
	}

	void flipBoard() { flipped = !flipped; }

	const Position &currentPosition() const {
		return pos[std::min<size_t>(cursor, pos.size() - 1)];
	}

	const Position &shownPosition() const {
		if (previewing && !prevPos.empty()) {
			return prevPos[std::min<size_t>(prevIdx, prevPos.size() - 1)];
		}
		return currentPosition();
	}

	Move shownLastMove() const {
		if (previewing) {
			return (prevIdx > 0 && prevIdx <= (int)prevMv.size()) ? prevMv[prevIdx - 1] : Move{};
		}
		return (cursor > 0 && cursor <= (int)moves.size()) ? moves[cursor - 1] : Move{};
	}

	std::vector<Move> legalMovesFrom(int sq) const {
		std::vector<Move> out;
		if (previewing) return out;
		const Position &P = currentPosition();
		for (const auto &m : P.legal()) if (m.from == sq) out.push_back(m);
		return out;
	}

	// ---- previews
	void startPreview(const Position &from, const std::vector<Move> &seq, int startIdx = 0) {
		previewing = true;
		prevPos.assign(1, from);
		prevMv = seq;
		prevSan.clear();
		Position p = from;
		for (const auto &m : seq) {
			prevSan.push_back(p.san(m));
			p = p.after(m);
			prevPos.push_back(p);
		}
		prevIdx = std::max(0, std::min((int)seq.size(), startIdx));
	}

	bool startPreviewBest(int ply, int startIdx = 0) {
		if (ply < 0 || ply >= (int)moves.size() || !has[ply]) return false;
		std::vector<Move> seq;
		playPv(pos[ply], reviews[ply].bestPv, 40, &seq);
		if (seq.empty()) return false;
		startPreview(pos[ply], seq, startIdx);
		return true;
	}

	bool startPreviewPlayed(int ply, int startIdx = 0) {
		if (ply < 0 || ply >= (int)moves.size() || !has[ply]) return false;
		std::vector<Move> seq{reviews[ply].m};
		std::vector<Move> tail;
		playPv(pos[ply].after(reviews[ply].m), reviews[ply].afterPv, 40, &tail);
		for (const auto &m : tail) seq.push_back(m);
		startPreview(pos[ply], seq, startIdx);
		return true;
	}

	bool startPreviewAlt(int ply, int altIndex, int startIdx = 0) {
		if (ply < 0 || ply >= (int)moves.size() || !has[ply]) return false;
		if (altIndex < 0 || altIndex >= (int)reviews[ply].alts.size()) return false;
		std::vector<Move> seq;
		playPv(pos[ply], reviews[ply].alts[altIndex].pv, 40, &seq);
		if (seq.empty()) return false;
		startPreview(pos[ply], seq, startIdx);
		return true;
	}

	bool startPreviewSequence(const std::string &fen, const std::vector<std::string> &ucis, int startIdx = 0) {
		Position from;
		if (!fen.empty()) {
			if (!from.setFen(fen)) return false;
		} else {
			from = currentPosition();
		}
		std::vector<Move> seq;
		playPv(from, ucis, 40, &seq);
		if (seq.empty()) return false;
		startPreview(from, seq, startIdx);
		return true;
	}

	void stepPreview(int delta) {
		if (!previewing) return;
		prevIdx = std::max(0, std::min((int)prevMv.size(), prevIdx + delta));
	}

	void endPreview() {
		previewing = false;
		prevPos.clear();
		prevMv.clear();
		prevSan.clear();
		prevIdx = 0;
	}

	// ---- active arrows / eval (100% Stockfish-verified)
	std::vector<SessionArrow> currentArrows() const {
		std::vector<SessionArrow> out;
		if (previewing || !showArrows) return out;
		auto pushUnique = [&](const SessionArrow &a) {
			for (const auto &e : out) {
				if (e.from == a.from && e.to == a.to && e.kind == a.kind) return;
			}
			out.push_back(a);
		};
		for (const auto &a : threatArrows) pushUnique(a);
		if (cursor > 0 && cursor <= (int)has.size() && has[cursor - 1]) {
			const Review &r = reviews[cursor - 1];
			if (showBestArrow && !r.isBest && r.drop >= 5 && !r.best.null()) {
				pushUnique({r.m.from, r.m.to, "#c0392b", "mistake"});
				pushUnique({r.best.from, r.best.to, "#2f9e44", "suggestion"});
			}
			// Show Stockfish's #1 opponent reply as a dashed threat arrow on flagged moves.
			if (r.drop >= 5 && !r.afterPv.empty() && cursor < (int)pos.size()) {
				Move reply;
				if (findLegal(pos[cursor], r.afterPv[0], reply) && reply.from != reply.to) {
					pushUnique({reply.from, reply.to, "#e67700", "threat"});
				}
			}
		}
		for (const auto &a : extraArrows) {
			bool overlapsSameVector = false;
			for (const auto &e : out) {
				if (e.from == a.from && e.to == a.to && a.kind == "hint" && e.kind == "suggestion") {
					overlapsSameVector = true;
					break;
				}
			}
			if (!overlapsSameVector) pushUnique(a);
		}
		return out;
	}

	std::optional<Score> currentEvalWhite() const {
		for (int i = std::min<int>(cursor, (int)evalW.size() - 1); i >= 0; i--) {
			if (evalW[i]) return evalW[i];
		}
		return std::nullopt;
	}

	std::string lastRecognizedOpening() const {
		std::string op;
		for (size_t i = 0; i < reviews.size() && i < has.size(); i++) {
			if (has[i] && !reviews[i].openingName.empty()) op = reviews[i].openingName;
		}
		return op;
	}


	// ---- engine-backed review, threats, hints, analysis, story & summary (defined in core/src/session/session_coaching.cpp)
	Review computeReviewAt(int ply, const AnalyseFn &an, int dp, const TrickyCheckFn &trickyFn = nullptr, int trickyDepth = 14) const;
	void applySingleReview(int ply, const Move &expectedMove, const Review &r, const Score &bw, const Score &aw);
	void applyGameReview(const std::vector<Move> &expectedMoves, const GameReview &gr);
	void recordGameProgress();
	std::vector<Puzzle> mistakePuzzles() const;
	std::vector<SessionArrow> computeThreatsArrows();
	std::vector<SessionArrow> applyThreatArrowsFromAnalysis(const Position &P, const Analysis &cur, const Analysis &nullAn, bool hasNull);
	void setExtraArrowsFromUcis(const Position &P, const std::vector<std::string> &ucis, const std::string &kind, bool isNullSide = false);
	HintResult buildHintFromAnalysis(const Position &P, const Analysis &a);
	PosAnalysisResult buildPositionAnalysis(const Position &P, const Analysis &a);
	GameStory buildStory() const;
	GameSummary buildSummary() const;
};

} // namespace ch

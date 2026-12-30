// session.hpp - Qt-free, reusable C++17 ChessCoach session controller.
// Shared by the desktop app, unit tests, and the Android NDK/JNI bridge.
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
#include <sstream>
#include <string>
#include <vector>

#include "ask.hpp"
#include "import.hpp"
#include "progress.hpp"
#include "quiz.hpp"
#include "report.hpp"
#include "tree.hpp"

namespace ch {

struct SessionArrow {
	int from = 0;
	int to = 0;
	std::string color; // hex, e.g. "#2f9e44"
	std::string kind = "suggestion"; // "suggestion", "threat", "mistake", "hint", "preview", "book", "custom"
};

struct HintResult {
	int level = 0;       // 1 = piece square, 2 = move + explanation
	int highlightSq = -1;
	std::string san;
	std::string evalText;
	std::string reason;
	std::string line;
	std::vector<SessionArrow> arrows;
};

struct PosAnalysisLine {
	std::string san;
	std::string uci;
	std::string evalText;
	std::string pvText;
	std::string idea;
	std::vector<std::string> pv;
	Score scoreWhite;
};

struct PosAnalysisResult {
	std::string evalText;
	std::string words;
	int sideToMove = WHITE;
	std::vector<std::string> pressureWhite;
	std::vector<std::string> pressureBlack;
	std::vector<PosAnalysisLine> lines;
	std::vector<SessionArrow> arrows;
};

struct StoryMoment {
	int ply = 0;
	std::string label;
	std::string cls;
	std::string colorName;
	std::string summary;
	int wpBest = 50;
	int wpPlayed = 50;
};

struct MissedChance {
	int oppPly = 0;
	std::string oppLabel;
	std::string moverName;
	std::string playedSan;
	std::string bestSan;
};

struct GameStory {
	std::string resultText;
	int decisivePly = -1;
	std::string decisiveLabel;
	std::string decisiveWinner;
	std::string whiteFirstSlipLabel;
	int whiteFirstSlipPly = -1;
	std::string whiteFirstSlipCls;
	std::string blackFirstSlipLabel;
	int blackFirstSlipPly = -1;
	std::string blackFirstSlipCls;
	std::vector<StoryMoment> turningPoints;
	std::vector<MissedChance> missedChances;
};

struct SideSummary {
	int color = WHITE;
	std::string playerName;
	double accuracy = 0.0;
	int avgCpLoss = 0;
	int counts[12] = {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0};
	double phaseAcc[3] = {-1, -1, -1};
	std::vector<StoryMoment> critical;
	std::vector<std::pair<std::string, int>> adviceCounts;
	std::vector<std::string> drills;
};

struct GameSummary {
	bool hasAnyReview = false;
	GameStory story;
	std::vector<SideSummary> sides;
	std::vector<Recommendation> recommendations;
};

// clsHexColor and clsBadgeText are defined in coach.hpp

// Thread-safe engine holder with automatic restart if Android kills Stockfish.
class ManagedEngine {
	std::mutex mu_;
	std::unique_ptr<Engine> eng_;
	std::string path_;
	int threads_ = 1;
	int hashMb_ = 64;
	std::map<std::string, Analysis> cache_;

  public:
	bool start(const std::string &path, int threads, int hashMb, std::string &err) {
		std::lock_guard<std::mutex> lk(mu_);
		path_ = path;
		threads_ = std::max(1, threads);
		hashMb_ = std::max(16, hashMb);
		eng_ = std::make_unique<Engine>();
		if (!eng_->start(path_, err)) {
			eng_.reset();
			return false;
		}
		eng_->option("Threads", std::to_string(threads_));
		eng_->option("Hash", std::to_string(hashMb_));
		try {
			eng_->ready();
		} catch (const std::exception &e) {
			err = e.what();
			eng_.reset();
			return false;
		}
		cache_.clear();
		return true;
	}

	void stop() {
		std::lock_guard<std::mutex> lk(mu_);
		eng_.reset();
	}

	bool ready() {
		std::lock_guard<std::mutex> lk(mu_);
		return eng_ && eng_->isRunning();
	}

	std::string name() {
		std::lock_guard<std::mutex> lk(mu_);
		return eng_ ? eng_->name() : "";
	}

	void clearCache() {
		std::lock_guard<std::mutex> lk(mu_);
		cache_.clear();
		if (eng_ && eng_->isRunning()) {
			try { eng_->newGame(); } catch (...) {}
		}
	}

	bool configureOpponentElo(int elo, bool limitStrength = true) {
		std::lock_guard<std::mutex> lk(mu_);
		std::string err;
		if (!ensureAliveLocked(err)) return false;
		try {
			if (!limitStrength) {
				eng_->option("UCI_LimitStrength", "false");
				eng_->option("Skill Level", "20");
			} else if (elo >= 1320) {
				eng_->option("Skill Level", "20");
				eng_->option("UCI_LimitStrength", "true");
				eng_->option("UCI_Elo", std::to_string(std::min(3190, elo)));
			} else {
				eng_->option("UCI_LimitStrength", "false");
				eng_->option("Skill Level", std::to_string(std::max(0, std::min(20, (elo - 600) / 40))));
			}
			eng_->newGame();
			return true;
		} catch (const std::exception &) {
			return false;
		}
	}

	Analysis analyseCached(const Position &P, int depth, int mpv = 3, int movetimeMs = 0) {
		std::lock_guard<std::mutex> lk(mu_);
		if (P.legal().empty()) {
			Analysis a;
			Line l;
			if (P.inCheck()) { l.score.mate = true; l.score.v = -1000; }
			a.lines.push_back(l);
			return a;
		}
		std::string key = P.fen() + "#" + std::to_string(depth) + "#" + std::to_string(mpv);
		if (movetimeMs <= 0) {
			auto it = cache_.find(key);
			if (it != cache_.end()) return it->second;
		}
		std::string err;
		if (!ensureAliveLocked(err)) throw std::runtime_error(err.empty() ? "engine not running" : err);
		Analysis a;
		try {
			a = evalPosition(*eng_, P, depth, movetimeMs, mpv);
		} catch (const std::exception &) {
			// Attempt one clean restart & retry if the OS killed Stockfish mid-search.
			if (!restartLocked(err)) throw std::runtime_error(err.empty() ? "engine closed unexpectedly" : err);
			a = evalPosition(*eng_, P, depth, movetimeMs, mpv);
		}
		if (movetimeMs <= 0) {
			if (cache_.size() > 3000) cache_.clear();
			cache_[key] = a;
		}
		return a;
	}

	// Uncached analysis with cleared engine hash (used by depth-4 Tricky obvious-reply check).
	Analysis analyseClearedHash(const Position &P, int depth, int mpv = 1) {
		std::lock_guard<std::mutex> lk(mu_);
		if (P.legal().empty()) {
			Analysis a;
			Line l;
			if (P.inCheck()) { l.score.mate = true; l.score.v = -1000; }
			a.lines.push_back(l);
			return a;
		}
		std::string err;
		if (!ensureAliveLocked(err)) throw std::runtime_error(err.empty() ? "engine not running" : err);
		try {
			eng_->newGame();
			return evalPosition(*eng_, P, depth, 0, mpv);
		} catch (const std::exception &) {
			if (!restartLocked(err)) throw std::runtime_error(err.empty() ? "engine closed unexpectedly" : err);
			eng_->newGame();
			return evalPosition(*eng_, P, depth, 0, mpv);
		}
	}

	bool configureSideStrength(int elo, bool limitStrength) {
		return configureOpponentElo(elo, limitStrength);
	}

  private:
	bool ensureAliveLocked(std::string &err) {
		if (eng_ && eng_->isRunning()) return true;
		if (path_.empty()) { err = "engine path not set"; return false; }
		return restartLocked(err);
	}
	bool restartLocked(std::string &err) {
		if (path_.empty()) { err = "engine path not set"; return false; }
		if (eng_) {
			if (eng_->restart(err)) return true;
		}
		eng_ = std::make_unique<Engine>();
		if (!eng_->start(path_, err)) { eng_.reset(); return false; }
		eng_->option("Threads", std::to_string(threads_));
		eng_->option("Hash", std::to_string(hashMb_));
		try { eng_->ready(); } catch (const std::exception &e) { err = e.what(); eng_.reset(); return false; }
		return true;
	}
};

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

	// ---- engine-backed review & coaching helpers
	Review computeReviewAt(int ply, const AnalyseFn &an, int dp, const TrickyCheckFn &trickyFn = nullptr, int trickyDepth = 14) const {
		const Position &P = pos[ply];
		const Move &m = moves[ply];
		bool you = P.stm == mySide();
		ReviewCtx ctx;
		if (ply > 0) {
			ctx.hasPrev = true;
			ctx.prev = moves[ply - 1];
			ctx.prevWasCapture = capturedType(pos[ply - 1], moves[ply - 1]) != 0;
			if (ply - 1 < (int)has.size() && has[ply - 1]) {
				const auto &prev = reviews[ply - 1];
				ctx.prevDropKnown = true;
				ctx.prevDrop = prev.drop;
				ctx.prevNewForcedMate = prev.newForcedMate;
				ctx.wpBeforeOppError = 100.0 - prev.wpBest;
			}
		}
		if (ply >= 2) {
			setPrevOffered(ctx, pos[ply - 1], pos[ply].stm);
		}
		Review r = reviewOne(P, m, an, dp, you ? Voice::youV(level) : Voice::side(P.stm, level), ctx, 3, trickyFn, trickyDepth);
		r.ply = ply;
		return r;
	}

	void applySingleReview(int ply, const Move &expectedMove, const Review &r, const Score &bw, const Score &aw) {
		if (ply < 0 || ply >= (int)moves.size() || moves[ply] != expectedMove) return;
		reviews[ply] = r;
		has[ply] = 1;
		evalW[ply] = bw;
		evalW[ply + 1] = aw;
		if (ply + 1 < (int)line.size()) {
			int nid = line[ply + 1];
			int par = line[ply];
			if (tree.alive(nid)) {
				tree.n[nid].review = r;
				tree.n[nid].has = true;
				tree.n[nid].eval = aw;
			}
			if (tree.alive(par)) {
				tree.n[par].eval = bw;
			}
		}
	}

	void applyGameReview(const std::vector<Move> &expectedMoves, const GameReview &gr) {
		if (expectedMoves.size() > moves.size() || gr.reviews.size() != expectedMoves.size()) return;
		for (size_t i = 0; i < expectedMoves.size(); i++) {
			if (moves[i] != expectedMoves[i]) return;
			reviews[i] = gr.reviews[i];
			has[i] = 1;
			if (i + 1 < line.size() && tree.alive(line[i + 1])) {
				tree.n[line[i + 1]].review = gr.reviews[i];
				tree.n[line[i + 1]].has = true;
			}
		}
		for (size_t i = 0; i < gr.evalWhite.size() && i < evalW.size(); i++) {
			evalW[i] = gr.evalWhite[i];
			if (i < line.size() && tree.alive(line[i])) {
				tree.n[line[i]].eval = gr.evalWhite[i];
			}
		}
		recordGameProgress();
	}

	void recordGameProgress() {
		if (!allMovesReviewed() || moves.size() < 4) return;
		std::string w = tags.count("White") ? tags["White"] : "White";
		std::string b = tags.count("Black") ? tags["Black"] : "Black";
		GameRecord g = makeGameRecord(reviews, w, b, result, mySide());
		if (mySide() >= 0 && mode == Mode::Play) {
			(human == WHITE ? w : b) = "You";
			g.white = w;
			g.black = b;
		}
		progress.recordGame(g);
		if (!progress.path.empty()) progress.save();
	}

	std::vector<Puzzle> mistakePuzzles() const {
		std::vector<std::pair<double, int>> v;
		for (size_t i = 0; i < reviews.size() && i < has.size(); i++) {
			if (!has[i] || !isBadCls(reviews[i].cls) || reviews[i].best.null() || reviews[i].drop < 8) continue;
			if (mySide() >= 0 && reviews[i].mover != mySide()) continue;
			v.push_back({reviews[i].drop, (int)i});
		}
		std::sort(v.rbegin(), v.rend());
		std::vector<Puzzle> out;
		for (size_t k = 0; k < v.size() && k < 8; k++) {
			out.push_back(puzzleFromReview(reviews[v[k].second], v[k].second));
		}
		return out;
	}

	std::vector<SessionArrow> computeThreatsArrows() {
		// Never fabricate non-Stockfish threat arrows; return only Stockfish-verified ones.
		return threatArrows;
	}

	std::vector<SessionArrow> applyThreatArrowsFromAnalysis(
	    const Position &P,
	    const Analysis &cur,
	    const Analysis &nullAn,
	    bool hasNull) {
		threatArrows.clear();
		if (P.inCheck()) {
			if (!cur.lines.empty() && !cur.lines[0].pv.empty()) {
				Move bm;
				if (findLegal(P, cur.lines[0].pv[0], bm) && bm.from != bm.to) {
					threatArrows.push_back({bm.from, bm.to, "#2f9e44", "suggestion"});
				}
			}
			return threatArrows;
		}
		if (!hasNull || nullAn.lines.empty() || nullAn.lines[0].pv.empty()) return threatArrows;
		Position nullPos;
		if (!makeNullMove(P, nullPos)) return threatArrows;
		Score curForMe = cur.lines.empty() ? Score{} : cur.lines[0].score;
		for (size_t i = 0; i < nullAn.lines.size() && i < 3; i++) {
			const auto &ln = nullAn.lines[i];
			if (ln.pv.empty()) continue;
			bool mateThreat = ln.score.mate && ln.score.v > 0;
			double swing = winPct(curForMe) - winPct(ln.score.neg());
			int cpSwing = std::max(0, std::min(2000, curForMe.cp() - ln.score.neg().cp()));
			if (i == 0 && (mateThreat || swing >= 6.0 || cpSwing >= 100)) {
				Move tm;
				if (findLegal(nullPos, ln.pv[0], tm) && tm.from != tm.to) {
					threatArrows.push_back({tm.from, tm.to, "#e67700", "threat"});
				}
			} else if (i > 0 && (mateThreat || swing >= 8.0)) {
				Move tm;
				if (findLegal(nullPos, ln.pv[0], tm) && tm.from != tm.to) {
					threatArrows.push_back({tm.from, tm.to, "#e67700", "threat"});
				}
			}
		}
		return threatArrows;
	}

	void setExtraArrowsFromUcis(const Position &P, const std::vector<std::string> &ucis, const std::string &kind, bool isNullSide = false) {
		extraArrows.clear();
		Position ref = P;
		if (isNullSide && !makeNullMove(P, ref)) return;
		static const char *suggCols[] = {"#2f9e44", "#2d6cdf", "#4bb8a6", "#8a63d2", "#9a9a9a"};
		for (size_t i = 0; i < ucis.size(); i++) {
			Move m;
			if (!findLegal(ref, ucis[i], m) || m.from == m.to) continue;
			std::string col = (kind == "threat") ? "#e67700" : (kind == "mistake" ? "#c0392b" : suggCols[std::min<size_t>(i, 4)]);
			extraArrows.push_back({m.from, m.to, col, kind});
		}
	}

	HintResult buildHintFromAnalysis(const Position &P, const Analysis &a) {
		HintResult hr;
		Move b;
		if (a.lines.empty() || a.lines[0].pv.empty() || !findLegal(P, a.lines[0].pv[0], b)) {
			return hr;
		}
		int d = a.lines[0].depth;
		std::string dTag = d > 0 ? " (Stockfish d" + std::to_string(d) + ")" : "";
		if (hintLevel == 0) {
			hintLevel = 1;
			hintSq = b.from;
			hr.level = 1;
			hr.highlightSq = b.from;
			hr.reason = std::string("Look at your ") + pieceName(typeOf(P.b[b.from])) + " on " + sqName(b.from) + dTag + ". Press Hint again to see Stockfish's move.";
		} else {
			hintLevel = 2;
			hintSq = -1;
			hr.level = 2;
			hr.san = P.san(b);
			hr.evalText = fmtEval(whitePov(a.lines[0].score, P.stm)) + (d > 0 ? " · d" + std::to_string(d) : "");
			auto desc = describeMove(P, b);
			hr.reason = (!desc.empty() ? "It " + joinAnd(desc) + "." : "Top Stockfish choice in this position.");
			hr.line = pvLine(P, a.lines[0].pv, 7);
			hr.arrows.push_back({b.from, b.to, "#2f9e44", "hint"});
			extraArrows = hr.arrows;
		}
		return hr;
	}

	PosAnalysisResult buildPositionAnalysis(const Position &P, const Analysis &a) {
		PosAnalysisResult out;
		out.sideToMove = P.stm;
		if (a.lines.empty() || a.lines[0].pv.empty()) {
			out.words = "No legal moves in this position.";
			return out;
		}
		Score s = a.lines[0].score;
		int d = a.lines[0].depth;
		out.evalText = fmtEval(whitePov(s, P.stm)) + (d > 0 ? " · d" + std::to_string(d) : "");
		out.words = evalWords(winPct(s), colorName(P.stm), colorName(1 - P.stm));
		for (int c = 0; c < 2; c++) {
			for (int q : loosePieces(P, c)) {
				if (c == WHITE) out.pressureWhite.push_back(pieceOn(P, q));
				else out.pressureBlack.push_back(pieceOn(P, q));
			}
		}
		static const char *cols[] = {"#2f9e44", "#2d6cdf", "#4bb8a6", "#8a63d2", "#9a9a9a"};
		extraArrows.clear();
		for (size_t i = 0; i < a.lines.size(); i++) {
			Move m;
			if (a.lines[i].pv.empty() || !findLegal(P, a.lines[i].pv[0], m)) continue;
			PosAnalysisLine ln;
			ln.san = P.san(m);
			ln.uci = m.uci();
			ln.scoreWhite = whitePov(a.lines[i].score, P.stm);
			ln.evalText = fmtEval(ln.scoreWhite);
			ln.pvText = pvLine(P, a.lines[i].pv, 6);
			ln.pv = a.lines[i].pv;
			auto desc = firstN(describeMove(P, m), 2);
			if (!desc.empty()) ln.idea = "It " + joinAnd(desc) + ".";
			out.lines.push_back(ln);
			SessionArrow ar{m.from, m.to, cols[std::min<size_t>(i, 4)], "suggestion"};
			out.arrows.push_back(ar);
			extraArrows.push_back(ar);
		}
		return out;
	}

	GameStory buildStory() const {
		GameStory st;
		auto nm = [&](int c) {
			std::string k = c == WHITE ? "White" : "Black";
			return tags.count(k) && tags.at(k) != "?" ? tags.at(k) : colorName(c);
		};
		int fm = ((int)moves.size() + 1) / 2;
		Status s = pos.back().status();
		if (s == Status::Checkmate) {
			st.resultText = nm(pos.back().stm == WHITE ? BLACK : WHITE) + " won by checkmate on move " + std::to_string(fm) + ".";
		} else if (result == "1-0" || result == "0-1") {
			st.resultText = nm(result == "1-0" ? WHITE : BLACK) + " won after " + std::to_string(fm) + " moves.";
		} else if (result == "1/2-1/2" || s != Status::Ongoing) {
			st.resultText = "The game ended in a draw after " + std::to_string(fm) + " moves.";
		} else {
			st.resultText = "The game (" + std::to_string(fm) + " moves so far) is not finished.";
		}

		std::vector<double> w;
		double lastv = 50.0;
		for (const auto &e : evalW) {
			if (e) lastv = winPct(*e);
			w.push_back(lastv);
		}
		int dec = -1;
		for (int i = (int)w.size() - 1; i >= 1; i--) {
			bool ok = true;
			for (int j = i; j < (int)w.size(); j++) {
				if (std::fabs(w[j] - 50.0) < 30.0 || (w[j] > 50.0) != (w[i] > 50.0)) { ok = false; break; }
			}
			if (!ok) break;
			dec = i;
		}
		if (dec >= 1 && dec < (int)w.size() && dec - 1 < (int)reviews.size() && has[dec - 1]) {
			st.decisivePly = dec - 1;
			st.decisiveLabel = moveLabel(reviews[dec - 1]);
			st.decisiveWinner = nm(w[dec] > 50.0 ? WHITE : BLACK);
		}

		for (int c = 0; c < 2; c++) {
			for (size_t i = 0; i < moves.size(); i++) {
				if (has[i] && reviews[i].mover == c && reviews[i].drop >= 5.0) {
					if (c == WHITE) {
						st.whiteFirstSlipPly = (int)i;
						st.whiteFirstSlipLabel = moveLabel(reviews[i]);
						st.whiteFirstSlipCls = reviews[i].cls;
					} else {
						st.blackFirstSlipPly = (int)i;
						st.blackFirstSlipLabel = moveLabel(reviews[i]);
						st.blackFirstSlipCls = reviews[i].cls;
					}
					break;
				}
			}
		}

		std::vector<int> big;
		for (size_t i = 0; i < moves.size(); i++) if (has[i] && reviews[i].drop >= 10.0) big.push_back((int)i);
		std::sort(big.begin(), big.end(), [&](int a, int b) { return reviews[a].drop > reviews[b].drop; });
		for (size_t k = 0; k < big.size() && k < 4; k++) {
			const Review &r = reviews[big[k]];
			st.turningPoints.push_back({big[k], moveLabel(r), r.cls, nm(r.mover), r.summary, (int)std::lround(r.wpBest), (int)std::lround(r.wpPlayed)});
		}

		for (size_t i = 1; i < moves.size() && st.missedChances.size() < 3; i++) {
			if (has[i] && has[i - 1] && reviews[i].mover != reviews[i - 1].mover && reviews[i - 1].drop >= 10.0 && reviews[i].drop >= 10.0 && !reviews[i].bestSan.empty()) {
				st.missedChances.push_back({(int)i - 1, moveLabel(reviews[i - 1]), nm(reviews[i].mover), reviews[i].san, reviews[i].bestSan});
			}
		}
		return st;
	}

	GameSummary buildSummary() const {
		GameSummary gs;
		int done = 0;
		for (char c : has) done += c ? 1 : 0;
		if (done == 0) return gs;
		gs.hasAnyReview = true;
		gs.story = buildStory();
		for (int c = 0; c < 2; c++) {
			SideSummary ss;
			ss.color = c;
			std::string k = c == WHITE ? "White" : "Black";
			ss.playerName = tags.count(k) ? tags.at(k) : colorName(c);
			double cpl = 0, phA[3] = {0, 0, 0};
			int n = 0, phN[3] = {0, 0, 0};
			std::vector<int> bad;
			std::map<std::string, int> th;
			for (size_t i = 0; i < moves.size(); i++) {
				if (!has[i] || reviews[i].mover != c) continue;
				const auto &r = reviews[i];
				ss.counts[clsIndex(r.cls)]++;
				cpl += r.cpLoss;
				n++;
				int ph = phaseOf(r.before);
				phA[ph] += r.accuracy();
				phN[ph]++;
				if (r.drop >= 10.0) bad.push_back((int)i);
				if (r.drop >= 5.0 && !r.theme.empty()) th[r.theme]++;
			}
			if (n == 0) continue;
			std::vector<const Review *> allRev;
			allRev.reserve(moves.size());
			for (size_t i = 0; i < moves.size(); i++) {
				if (has[i]) allRev.push_back(&reviews[i]);
			}
			ss.accuracy = gameAccuracy(allRev, c);
			ss.avgCpLoss = (int)(cpl / n);
			for (int p = 0; p < 3; p++) ss.phaseAcc[p] = phN[p] ? phA[p] / phN[p] : -1.0;
			std::sort(bad.begin(), bad.end(), [&](int a, int b) { return reviews[a].drop > reviews[b].drop; });
			for (size_t i = 0; i < bad.size() && i < 4; i++) {
				const auto &r = reviews[bad[i]];
				ss.critical.push_back({bad[i], moveLabel(r), r.cls, ss.playerName, r.summary, (int)std::lround(r.wpBest), (int)std::lround(r.wpPlayed)});
			}
			std::vector<std::pair<int, std::string>> ord;
			for (const auto &kv : th) ord.push_back({kv.second, kv.first});
			std::sort(ord.rbegin(), ord.rend());
			for (size_t i = 0; i < ord.size() && i < 3; i++) {
				std::string a = themeAdvice(ord[i].second);
				if (!a.empty()) ss.adviceCounts.emplace_back(a, ord[i].first);
			}
			for (size_t i = 0; i < ord.size() && i < 2; i++) {
				for (const auto &d : themeDrill(ord[i].second)) ss.drills.push_back(d);
			}
			gs.sides.push_back(ss);
		}
		gs.recommendations = progress.recommendations();
		return gs;
	}
};

} // namespace ch

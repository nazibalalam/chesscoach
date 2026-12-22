// bridge_core.hpp - testable, JNI-free bridge facade returning JSON strings.
// Compiled both inside the Android shared library (via native_bridge.cpp) and
// in desktop g++ unit tests so serialization stays 100% verified.
#pragma once
#include <algorithm>
#include <atomic>
#include <cmath>
#include <map>
#include <memory>
#include <mutex>
#include <set>
#include <string>
#include <vector>

#include "json_util.hpp"
#include "session.hpp"

namespace ch::bridge {

namespace J = ch::jutil;

inline std::string serializeReview(const Review &r, int ply, bool includeTerms) {
	std::string termsJson = "[";
	if (includeTerms && !r.terms.empty()) {
		bool first = true;
		for (const auto &t : r.terms) {
			for (const auto &g : glossary()) {
				if (t == g.title) {
					if (!first) termsJson += ",";
					first = false;
					termsJson += J::Obj().kv("title", g.title).kv("text", g.text).done();
				}
			}
		}
	}
	termsJson += "]";

	std::string altsJson = "[";
	for (size_t i = 0; i < r.alts.size() && i < 3; i++) {
		if (i) altsJson += ",";
		const auto &al = r.alts[i];
		altsJson += J::Obj()
		                .kv("index", (int)i)
		                .kv("san", al.san)
		                .kv("eval", fmtEval(whitePov(al.score, r.mover)))
		                .kv("idea", al.idea)
		                .kv("line", al.line)
		                .done();
	}
	altsJson += "]";

	return J::Obj()
	    .kv("ply", ply)
	    .kv("label", moveLabel(r))
	    .kv("san", r.san)
	    .kv("mover", r.mover)
	    .kv("cls", r.cls)
	    .kv("symbol", clsSymbol(r.cls))
	    .kv("badge", clsBadgeText(r.cls))
	    .kv("color", clsHexColor(r.cls))
	    .kv("isBest", r.isBest)
	    .kv("confirmed", r.confirmed)
	    .kv("drop", r.drop)
	    .kv("wpBest", r.wpBest)
	    .kv("wpPlayed", r.wpPlayed)
	    .kv("bestSan", r.bestSan)
	    .kv("hasBest", !r.best.null())
	    .kv("hasAfterPv", !r.afterPv.empty())
	    .kv("hasBestPv", !r.bestPv.empty())
	    .kv("summary", r.summary)
	    .kv("special", r.special)
	    .kv("what", r.what)
	    .kv("why", r.why)
	    .kv("fix", r.fix)
	    .kv("idea", r.idea)
	    .kv("threatsBefore", r.threatsBefore)
	    .kv("threatsAfter", r.threatsAfter)
	    .kv("lesson", r.lesson)
	    .kv("think", r.think)
	    .kv("evalBeforePlain", r.evalBeforePlain)
	    .kv("evalAfterPlain", r.evalAfterPlain)
	    .kv("openingName", r.openingName)
	    .kv("eco", r.eco)
	    .kv("openingIdea", r.openingIdea)
	    .kv("book", r.book)
	    .kvRaw("terms", termsJson)
	    .kvRaw("alts", altsJson)
	    .done();
}

inline std::string serializeSnapshot(const Session &s, bool coachReady, bool oppReady, const std::string &statusNote = "", const std::string &tabId = "") {
	const Position &shown = s.shownPosition();
	Move lastMv = s.shownLastMove();
	std::string boardStr;
	boardStr.reserve(64);
	// Serialize board 0..63 (a1..h8) as single-char FEN codes ('.' empty)
	for (int sq = 0; sq < 64; sq++) {
		int pc = shown.b[sq];
		if (!pc) boardStr += '.';
		else {
			char c = pieceLetter(typeOf(pc));
			boardStr += pc > 0 ? c : static_cast<char>(std::tolower(c));
		}
	}

	auto arrows = s.currentArrows();
	std::string arrowsJson = "[";
	for (size_t i = 0; i < arrows.size(); i++) {
		if (i) arrowsJson += ",";
		arrowsJson += J::Obj().kv("from", arrows[i].from).kv("to", arrows[i].to).kv("color", arrows[i].color).done();
	}
	arrowsJson += "]";

	// Moves list
	std::string movesJson = "[";
	for (size_t i = 0; i < s.moves.size(); i++) {
		if (i) movesJson += ",";
		bool reviewed = i < s.has.size() && s.has[i];
		movesJson += J::Obj()
		                 .kv("ply", (int)i)
		                 .kv("fullmove", s.pos[i].full)
		                 .kv("stm", s.pos[i].stm)
		                 .kv("san", s.pos[i].san(s.moves[i]))
		                 .kv("uci", s.moves[i].uci())
		                 .kv("reviewed", reviewed)
		                 .kv("cls", reviewed ? s.reviews[i].cls : "")
		                 .kv("symbol", reviewed ? std::string(clsSymbol(s.reviews[i].cls)) : "")
		                 .kv("color", reviewed ? clsHexColor(s.reviews[i].cls) : "")
		                 .done();
	}
	movesJson += "]";

	// Eval graph points (white win %)
	std::string evalJson = "[";
	for (size_t i = 0; i < s.evalW.size(); i++) {
		if (i) evalJson += ",";
		if (s.evalW[i]) evalJson += J::num(winPct(*s.evalW[i]));
		else evalJson += "null";
	}
	evalJson += "]";

	auto curEval = s.currentEvalWhite();
	std::string reviewJson = "null";
	int rPly = s.cursor - 1;
	if (!s.previewing && rPly >= 0 && rPly < (int)s.has.size() && s.has[rPly]) {
		reviewJson = serializeReview(s.reviews[rPly], rPly, s.explainTerms && s.level != Level::Advanced);
	}

	// Previous move review (shown when viewing opponent's reply in Play mode)
	std::string prevUserReviewJson = "null";
	if (!s.previewing && s.mode == Session::Mode::Play && rPly > 0 && rPly < (int)s.pos.size() &&
	    s.pos[rPly].stm != s.human && rPly - 1 < (int)s.has.size() && s.has[rPly - 1] && s.pos[rPly - 1].stm == s.human) {
		prevUserReviewJson = serializeReview(s.reviews[rPly - 1], rPly - 1, s.explainTerms && s.level != Level::Advanced);
	}

	std::string badgeSq = "-1", badgeText, badgeColor;
	if (!s.previewing && rPly >= 0 && rPly < (int)s.has.size() && s.has[rPly]) {
		std::string bt = clsBadgeText(s.reviews[rPly].cls);
		if (!bt.empty()) {
			badgeSq = std::to_string(s.reviews[rPly].m.to);
			badgeText = bt;
			badgeColor = clsHexColor(s.reviews[rPly].cls);
		}
	}

	// Status text
	Status st = s.pos.back().status();
	std::string gameStatus = "ongoing";
	if (st == Status::Checkmate) gameStatus = "checkmate";
	else if (st == Status::Stalemate) gameStatus = "stalemate";
	else if (st == Status::FiftyMove) gameStatus = "fifty_move";
	else if (st == Status::Insufficient) gameStatus = "insufficient";

	// Preview SANs
	std::string previewMovesJson = "[";
	if (s.previewing && !s.prevPos.empty()) {
		Position p = s.prevPos[0];
		for (size_t i = 0; i < s.prevSan.size(); i++) {
			if (i) previewMovesJson += ",";
			std::string num = p.stm == WHITE ? std::to_string(p.full) + ". " : (i == 0 ? std::to_string(p.full) + "... " : "");
			previewMovesJson += J::Obj().kv("index", (int)i + 1).kv("label", num + s.prevSan[i]).done();
			p = p.after(s.prevMv[i]);
		}
	}
	previewMovesJson += "]";

	// Play-mode threats/opportunities on opponent move
	std::vector<std::string> oppWarnings;
	std::string oppOpportunity;
	if (!s.previewing && s.mode == Session::Mode::Play && rPly >= 0 && rPly < (int)s.moves.size() &&
	    s.pos[rPly].stm != s.human && !(rPly < (int)s.has.size() && s.has[rPly])) {
		const Position &A = s.pos[rPly + 1];
		if (A.inCheck()) oppWarnings.push_back("Your king is in check.");
		for (const auto &t : threatsAgainst(A, s.human, 2)) oppWarnings.push_back("Opponent " + t.text + ".");
		auto lo = loosePieces(A, 1 - s.human);
		if (!lo.empty()) oppOpportunity = "Opportunity: the opponent's " + pieceOn(A, lo[0]) + " is loose.";
	}

	auto tagVal = [&](const char *k) -> std::string {
		auto it = s.tags.find(k);
		return it != s.tags.end() ? it->second : "";
	};

	return J::Obj()
	    .kv("ok", true)
	    .kv("tabId", tabId)
	    .kv("openingName", s.lastRecognizedOpening())
	    .kv("whiteName", tagVal("White"))
	    .kv("blackName", tagVal("Black"))
	    .kv("eventName", tagVal("Event"))
	    .kv("fen", shown.fen())
	    .kv("board", boardStr)
	    .kv("stm", shown.stm)
	    .kv("inCheck", shown.inCheck())
	    .kv("lastFrom", lastMv.null() ? -1 : lastMv.from)
	    .kv("lastTo", lastMv.null() ? -1 : lastMv.to)
	    .kv("mode", s.mode == Session::Mode::Play ? "play" : "free")
	    .kv("human", s.human)
	    .kv("analyseAs", s.analyseAs)
	    .kv("flipped", s.flipped)
	    .kv("cursor", s.cursor)
	    .kv("totalPlies", (int)s.moves.size())
	    .kv("gameOver", s.gameOver)
	    .kv("gameStatus", gameStatus)
	    .kv("result", s.result)
	    .kv("level", (int)s.level)
	    .kv("oppElo", s.oppElo)
	    .kv("depth", s.depth)
	    .kv("threads", s.threads)
	    .kv("hashMb", s.hashMb)
	    .kv("oppMs", s.oppMs)
	    .kv("liveCoaching", s.liveCoaching)
	    .kv("showArrows", s.showArrows)
	    .kv("explainTerms", s.explainTerms)
	    .kv("coachReady", coachReady)
	    .kv("oppReady", oppReady)
	    .kv("statusNote", statusNote)
	    .kv("evalText", curEval ? fmtEval(*curEval) : "")
	    .kv("evalWinPct", curEval ? winPct(*curEval) : 50.0)
	    .kv("hintSq", s.previewing ? -1 : s.hintSq)
	    .kvRaw("badgeSq", badgeSq)
	    .kv("badgeText", badgeText)
	    .kv("badgeColor", badgeColor)
	    .kv("previewing", s.previewing)
	    .kv("previewIdx", s.prevIdx)
	    .kvRaw("previewMoves", previewMovesJson)
	    .kvRaw("arrows", arrowsJson)
	    .kvRaw("moves", movesJson)
	    .kvRaw("evalGraph", evalJson)
	    .kvRaw("review", reviewJson)
	    .kvRaw("prevUserReview", prevUserReviewJson)
	    .kv("oppWarnings", oppWarnings)
	    .kv("oppOpportunity", oppOpportunity)
	    .done();
}

class BridgeCore {
	std::mutex stateMu_;
	std::map<std::string, std::unique_ptr<Session>> tabs_;
	std::vector<std::string> tabOrder_;
	std::string activeTabId_ = "tab-1";
	std::string filesDir_;
	int nextTabNum_ = 2;
	Progress sharedProgress_;
	int defaultDepth_ = 12;
	int defaultThreads_ = 2;
	int defaultHashMb_ = 64;
	int defaultOppMs_ = 450;
	int defaultOppElo_ = 1400;
	Level defaultLevel_ = Level::Beginner;
	bool defaultLiveCoaching_ = true;
	bool defaultShowArrows_ = true;
	bool defaultExplainTerms_ = true;
	ManagedEngine coachEng_;
	ManagedEngine oppEng_;
	std::string enginePath_;
	std::string lastEngineError_;
	std::map<std::string, int> puzzleSessionFails_;

	void applyDefaultsTo(Session &s) const {
		s.depth = defaultDepth_;
		s.threads = defaultThreads_;
		s.hashMb = defaultHashMb_;
		s.oppMs = defaultOppMs_;
		s.oppElo = defaultOppElo_;
		s.level = defaultLevel_;
		s.liveCoaching = defaultLiveCoaching_;
		s.showArrows = defaultShowArrows_;
		s.explainTerms = defaultExplainTerms_;
		s.progress = sharedProgress_;
	}

	Session &activeSessionLocked() {
		auto it = tabs_.find(activeTabId_);
		if (it == tabs_.end()) {
			auto s = std::make_unique<Session>();
			applyDefaultsTo(*s);
			if (tabs_.empty()) {
				tabOrder_.push_back(activeTabId_);
			} else {
				activeTabId_ = tabOrder_.front();
				return *tabs_[activeTabId_];
			}
			tabs_[activeTabId_] = std::move(s);
			return *tabs_[activeTabId_];
		}
		return *it->second;
	}

	void syncProgressFromActiveLocked() {
		Session &cur = activeSessionLocked();
		sharedProgress_ = cur.progress;
		for (auto &kv : tabs_) {
			if (kv.second.get() != &cur) kv.second->progress = sharedProgress_;
		}
	}

	std::string snapshotLocked(const std::string &note = "") {
		return serializeSnapshot(activeSessionLocked(), coachEng_.ready(), oppEng_.ready(), note, activeTabId_);
	}

	std::string tabSummaryLocked(const std::string &id, const Session &s) const {
		auto tagVal = [&](const char *k) -> std::string {
			auto it = s.tags.find(k);
			return it != s.tags.end() ? it->second : "";
		};
		return J::Obj()
		    .kv("id", id)
		    .kv("mode", s.mode == Session::Mode::Play ? "play" : "free")
		    .kv("human", s.human)
		    .kv("cursor", s.cursor)
		    .kv("totalPlies", (int)s.moves.size())
		    .kv("gameOver", s.gameOver)
		    .kv("result", s.result)
		    .kv("openingName", s.lastRecognizedOpening())
		    .kv("whiteName", tagVal("White"))
		    .kv("blackName", tagVal("Black"))
		    .kv("eventName", tagVal("Event"))
		    .done();
	}

  public:
	BridgeCore() {
		auto s = std::make_unique<Session>();
		tabs_["tab-1"] = std::move(s);
		tabOrder_.push_back("tab-1");
	}

	void init(const std::string &filesDir) {
		std::lock_guard<std::mutex> lk(stateMu_);
		filesDir_ = filesDir;
		sharedProgress_.loadFromDir(filesDir);
		defaultLevel_ = (Level)std::max(0, std::min(2, sharedProgress_.level));
		for (auto &kv : tabs_) {
			kv.second->progress = sharedProgress_;
			kv.second->level = defaultLevel_;
		}
	}

	std::string listTabsJson() {
		std::lock_guard<std::mutex> lk(stateMu_);
		std::string arr = "[";
		for (size_t i = 0; i < tabOrder_.size(); i++) {
			auto it = tabs_.find(tabOrder_[i]);
			if (it == tabs_.end()) continue;
			if (arr.size() > 1) arr += ",";
			arr += tabSummaryLocked(it->first, *it->second);
		}
		arr += "]";
		return J::Obj().kv("ok", true).kv("activeTabId", activeTabId_).kvRaw("tabs", arr).done();
	}

	std::string createTabJson(const std::string &requestedId, bool playMode, int humanColor, int elo) {
		std::string id;
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			if (tabs_.size() >= 6) return J::errorJson("Maximum 6 game tabs open. Close a tab first.");
			id = requestedId.empty() ? ("tab-" + std::to_string(nextTabNum_++)) : requestedId;
			while (tabs_.count(id)) id = "tab-" + std::to_string(nextTabNum_++);
			auto s = std::make_unique<Session>();
			applyDefaultsTo(*s);
			s->oppElo = std::max(800, std::min(3000, elo));
			s->newGame(playMode ? Session::Mode::Play : Session::Mode::Free, humanColor);
			tabs_[id] = std::move(s);
			tabOrder_.push_back(id);
			activeTabId_ = id;
		}
		coachEng_.clearCache();
		if (playMode) oppEng_.configureOpponentElo(elo);
		return snapshotJson();
	}

	std::string switchTabJson(const std::string &id) {
		std::lock_guard<std::mutex> lk(stateMu_);
		auto it = tabs_.find(id);
		if (it == tabs_.end()) return J::errorJson("Tab not found: " + id);
		activeTabId_ = id;
		it->second->progress = sharedProgress_;
		return snapshotLocked();
	}

	std::string closeTabJson(const std::string &id) {
		std::lock_guard<std::mutex> lk(stateMu_);
		if (tabs_.size() <= 1) return J::errorJson("At least one game tab must stay open.");
		auto it = tabs_.find(id);
		if (it == tabs_.end()) return J::errorJson("Tab not found: " + id);
		it->second->bumpGeneration();
		tabs_.erase(it);
		auto oit = std::find(tabOrder_.begin(), tabOrder_.end(), id);
		size_t idx = oit != tabOrder_.end() ? (size_t)(oit - tabOrder_.begin()) : 0;
		if (oit != tabOrder_.end()) tabOrder_.erase(oit);
		if (activeTabId_ == id) {
			activeTabId_ = tabOrder_[std::min(idx, tabOrder_.size() - 1)];
		}
		return snapshotLocked();
	}

	std::string startEngines(const std::string &stockfishPath, int threads, int hashMb) {
		int oppElo;
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			enginePath_ = stockfishPath;
			defaultThreads_ = std::max(1, threads);
			defaultHashMb_ = std::max(16, hashMb);
			for (auto &kv : tabs_) {
				kv.second->threads = defaultThreads_;
				kv.second->hashMb = defaultHashMb_;
			}
			oppElo = activeSessionLocked().oppElo;
		}
		std::string err1, err2;
		bool ok1 = coachEng_.start(stockfishPath, std::max(1, threads), std::max(16, hashMb), err1);
		bool ok2 = oppEng_.start(stockfishPath, 1, std::min(64, std::max(16, hashMb)), err2);
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			lastEngineError_ = ok1 ? (ok2 ? "" : err2) : err1;
			if (ok2) oppEng_.configureOpponentElo(oppElo);
		}
		return J::Obj()
		    .kv("ok", ok1 && ok2)
		    .kv("coachReady", ok1)
		    .kv("oppReady", ok2)
		    .kv("engineName", coachEng_.name())
		    .kv("error", ok1 ? (ok2 ? "" : err2) : err1)
		    .done();
	}

	void stopEngines() {
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			for (auto &kv : tabs_) kv.second->bumpGeneration();
		}
		coachEng_.stop();
		oppEng_.stop();
	}

	std::string engineStatusJson() {
		bool c = coachEng_.ready();
		bool o = oppEng_.ready();
		std::lock_guard<std::mutex> lk(stateMu_);
		return J::Obj()
		    .kv("coachReady", c)
		    .kv("oppReady", o)
		    .kv("engineName", coachEng_.name())
		    .kv("error", lastEngineError_)
		    .done();
	}

	std::string snapshotJson(const std::string &note = "") {
		bool c = coachEng_.ready();
		bool o = oppEng_.ready();
		std::lock_guard<std::mutex> lk(stateMu_);
		return serializeSnapshot(activeSessionLocked(), c, o, note, activeTabId_);
	}

	std::string newGameJson(bool playMode, int humanColor, int elo) {
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			Session &s = activeSessionLocked();
			s.oppElo = std::max(800, std::min(3000, elo));
			s.newGame(playMode ? Session::Mode::Play : Session::Mode::Free, humanColor);
		}
		coachEng_.clearCache();
		if (playMode) oppEng_.configureOpponentElo(elo);
		return snapshotJson();
	}

	std::string setSettingsJson(int depth, int threads, int hashMb, int oppMs, int oppElo,
	                            bool liveCoaching, bool showArrows, bool explainTerms) {
		bool restartNeeded = false;
		std::string pathCopy;
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			defaultDepth_ = std::max(6, std::min(24, depth));
			restartNeeded = (defaultThreads_ != std::max(1, threads) || defaultHashMb_ != std::max(16, hashMb));
			defaultThreads_ = std::max(1, threads);
			defaultHashMb_ = std::max(16, hashMb);
			defaultOppMs_ = std::max(50, std::min(10000, oppMs));
			defaultOppElo_ = std::max(800, std::min(3000, oppElo));
			defaultLiveCoaching_ = liveCoaching;
			defaultShowArrows_ = showArrows;
			defaultExplainTerms_ = explainTerms;
			for (auto &kv : tabs_) {
				kv.second->depth = defaultDepth_;
				kv.second->threads = defaultThreads_;
				kv.second->hashMb = defaultHashMb_;
				kv.second->oppMs = defaultOppMs_;
				kv.second->oppElo = defaultOppElo_;
				kv.second->liveCoaching = defaultLiveCoaching_;
				kv.second->showArrows = defaultShowArrows_;
				kv.second->explainTerms = defaultExplainTerms_;
			}
			pathCopy = enginePath_;
		}
		if (restartNeeded && !pathCopy.empty()) {
			startEngines(pathCopy, threads, hashMb);
		} else {
			oppEng_.configureOpponentElo(oppElo);
		}
		return snapshotJson();
	}

	std::string setLevelJson(int lvl) {
		std::lock_guard<std::mutex> lk(stateMu_);
		defaultLevel_ = (Level)std::max(0, std::min(2, lvl));
		activeSessionLocked().setLevel(defaultLevel_);
		for (auto &kv : tabs_) kv.second->level = defaultLevel_;
		syncProgressFromActiveLocked();
		return snapshotLocked();
	}

	std::string legalMovesFromJson(int sq) {
		std::lock_guard<std::mutex> lk(stateMu_);
		auto ms = activeSessionLocked().legalMovesFrom(sq);
		std::string arr = "[";
		for (size_t i = 0; i < ms.size(); i++) {
			if (i) arr += ",";
			arr += J::Obj().kv("from", ms[i].from).kv("to", ms[i].to).kv("promo", ms[i].promo).kv("uci", ms[i].uci()).done();
		}
		arr += "]";
		return J::Obj().kv("ok", true).kvRaw("moves", arr).done();
	}

	std::string applyUciMoveJson(const std::string &uci, bool user) {
		bool applied = false;
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			applied = activeSessionLocked().applyUciMove(uci, user);
		}
		std::string snap = snapshotJson();
		if (!applied) return J::Obj().kv("ok", false).kv("error", "Illegal move").done();
		return snap;
	}

	std::string undoJson() {
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			activeSessionLocked().undo();
		}
		return snapshotJson();
	}

	std::string goToJson(int ply) {
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			activeSessionLocked().goTo(ply);
		}
		return snapshotJson();
	}

	std::string stepBackJson() {
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			activeSessionLocked().stepBack();
		}
		return snapshotJson();
	}

	std::string stepFwdJson() {
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			activeSessionLocked().stepFwd();
		}
		return snapshotJson();
	}

	std::string flipJson() {
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			activeSessionLocked().flipBoard();
		}
		return snapshotJson();
	}

	std::string toggleBestArrowJson() {
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			Session &s = activeSessionLocked();
			s.showBestArrow = !s.showBestArrow;
		}
		return snapshotJson();
	}

	std::string startPreviewJson(const std::string &kind, int ply, int altIndex) {
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			Session &s = activeSessionLocked();
			if (kind == "best") s.startPreviewBest(ply);
			else if (kind == "played") s.startPreviewPlayed(ply);
			else if (kind == "alt") s.startPreviewAlt(ply, altIndex);
		}
		return snapshotJson();
	}

	std::string stepPreviewJson(int delta) {
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			activeSessionLocked().stepPreview(delta);
		}
		return snapshotJson();
	}

	std::string endPreviewJson() {
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			activeSessionLocked().endPreview();
		}
		return snapshotJson();
	}

	void cancelActiveWork() {
		std::lock_guard<std::mutex> lk(stateMu_);
		for (auto &kv : tabs_) kv.second->bumpGeneration();
	}

	// ---- engine-backed operations (must be called from background threads!)
	std::string requestOpponentMoveJson() {
		std::string tabId;
		int gen, ms;
		std::string fen;
		size_t moveCount;
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			tabId = activeTabId_;
			Session &s = activeSessionLocked();
			if (s.mode != Session::Mode::Play || s.gameOver || s.pos.back().stm == s.human) {
				return J::Obj().kv("ok", false).kv("skipped", true).done();
			}
			gen = s.generation.load();
			ms = s.oppMs;
			fen = s.pos.back().fen();
			moveCount = s.moves.size();
		}
		try {
			Position P;
			P.setFen(fen);
			Analysis a = oppEng_.analyseCached(P, 12, 1, ms);
			if (a.best.empty()) return J::Obj().kv("ok", false).kv("cancelled", true).done();
			std::lock_guard<std::mutex> lk(stateMu_);
			auto it = tabs_.find(tabId);
			if (it == tabs_.end()) return J::Obj().kv("ok", false).kv("cancelled", true).done();
			Session &s = *it->second;
			if (s.generation.load() != gen || s.moves.size() != moveCount) {
				return J::Obj().kv("ok", false).kv("cancelled", true).done();
			}
			if (!s.applyUciMove(a.best, false)) {
				return J::errorJson("Engine produced invalid move: " + a.best);
			}
			return serializeSnapshot(s, coachEng_.ready(), oppEng_.ready(), "", tabId);
		} catch (const std::exception &e) {
			return J::errorJson(e.what());
		}
	}

	std::string reviewPlyJson(int ply) {
		std::string tabId;
		int gen, dp;
		Position P, A;
		Move m;
		bool you;
		Level lv;
		ReviewCtx ctx;
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			tabId = activeTabId_;
			Session &s = activeSessionLocked();
			if (ply < 0 || ply >= (int)s.moves.size()) return J::errorJson("Ply out of range");
			gen = s.generation.load();
			dp = s.depth;
			P = s.pos[ply];
			m = s.moves[ply];
			A = P.after(m);
			you = (P.stm == s.mySide());
			lv = s.level;
			if (ply > 0) {
				ctx.hasPrev = true;
				ctx.prev = s.moves[ply - 1];
				ctx.prevWasCapture = capturedType(s.pos[ply - 1], s.moves[ply - 1]) != 0;
			}
		}
		try {
			AnalyseFn an = [this](const Position &p, int d, int mpv) { return coachEng_.analyseCached(p, d, mpv); };
			Review r = reviewOne(P, m, an, dp, you ? Voice::youV(lv) : Voice::side(P.stm, lv), ctx);
			r.ply = ply;
			Analysis b = an(P, dp, 3), a = an(A, dp, 3);
			Score bw = whitePov(b.lines.empty() ? Score{} : b.lines[0].score, P.stm);
			Score aw = whitePov(a.lines.empty() ? Score{} : a.lines[0].score, A.stm);
			std::lock_guard<std::mutex> lk(stateMu_);
			auto it = tabs_.find(tabId);
			if (it == tabs_.end() || it->second->generation.load() != gen) return J::Obj().kv("ok", false).kv("cancelled", true).done();
			Session &s = *it->second;
			s.applySingleReview(ply, m, r, bw, aw);
			return serializeSnapshot(s, coachEng_.ready(), oppEng_.ready(), "", tabId);
		} catch (const std::exception &e) {
			return J::errorJson(e.what());
		}
	}

	std::string runFullReviewJson(const std::function<void(int, int)> &onProgress = nullptr) {
		std::string tabId;
		int gen, dp;
		std::vector<Position> ps;
		std::vector<Move> mv;
		std::vector<char> youv;
		Level lv;
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			tabId = activeTabId_;
			Session &s = activeSessionLocked();
			if (s.moves.empty()) return J::errorJson("Nothing to review yet.");
			gen = s.generation.load();
			dp = s.depth;
			ps = s.pos;
			mv = s.moves;
			lv = s.level;
			int side = s.mySide();
			for (size_t i = 0; i < mv.size(); i++) youv.push_back(ps[i].stm == side ? 1 : 0);
		}
		try {
			AnalyseFn an = [this](const Position &p, int d, int mpv) { return coachEng_.analyseCached(p, d, mpv); };
			GameReview gr = reviewGame(
			    ps, mv, an, dp,
			    [&](size_t i) { return youv[i] ? Voice::youV(lv) : Voice::side(ps[i].stm, lv); },
			    [&](size_t i, size_t total) { if (onProgress) onProgress((int)i, (int)total); },
			    [&] {
				    std::lock_guard<std::mutex> lk(stateMu_);
				    auto it = tabs_.find(tabId);
				    return it == tabs_.end() || it->second->generation.load() != gen;
			    });
			if (gr.reviews.size() != mv.size()) {
				return J::Obj().kv("ok", false).kv("cancelled", true).done();
			}
			std::lock_guard<std::mutex> lk(stateMu_);
			auto it = tabs_.find(tabId);
			if (it == tabs_.end() || it->second->generation.load() != gen) return J::Obj().kv("ok", false).kv("cancelled", true).done();
			Session &s = *it->second;
			s.applyGameReview(mv, gr);
			sharedProgress_ = s.progress;
			for (auto &kv : tabs_) if (kv.second.get() != &s) kv.second->progress = sharedProgress_;
			return serializeSnapshot(s, coachEng_.ready(), oppEng_.ready(), "", tabId);
		} catch (const std::exception &e) {
			return J::errorJson(e.what());
		}
	}

	std::string getHintJson() {
		std::string tabId;
		Position P;
		int dp, gen;
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			tabId = activeTabId_;
			Session &s = activeSessionLocked();
			if (s.previewing) s.endPreview();
			P = s.currentPosition();
			dp = s.depth;
			gen = s.generation.load();
		}
		if (P.legal().empty()) return J::errorJson("No legal moves.");
		try {
			Analysis a = coachEng_.analyseCached(P, dp, 1);
			std::lock_guard<std::mutex> lk(stateMu_);
			auto it = tabs_.find(tabId);
			if (it == tabs_.end() || it->second->generation.load() != gen) return J::Obj().kv("ok", false).kv("cancelled", true).done();
			Session &s = *it->second;
			HintResult hr = s.buildHintFromAnalysis(P, a);
			std::string arrowsJson = "[";
			for (size_t i = 0; i < hr.arrows.size(); i++) {
				if (i) arrowsJson += ",";
				arrowsJson += J::Obj().kv("from", hr.arrows[i].from).kv("to", hr.arrows[i].to).kv("color", hr.arrows[i].color).done();
			}
			arrowsJson += "]";
			return J::Obj()
			    .kv("ok", true)
			    .kv("level", hr.level)
			    .kv("highlightSq", hr.highlightSq)
			    .kv("san", hr.san)
			    .kv("evalText", hr.evalText)
			    .kv("reason", hr.reason)
			    .kv("line", hr.line)
			    .kvRaw("arrows", arrowsJson)
			    .kvRaw("snapshot", serializeSnapshot(s, coachEng_.ready(), oppEng_.ready(), "", tabId))
			    .done();
		} catch (const std::exception &e) {
			return J::errorJson(e.what());
		}
	}

	std::string analyzePositionJson() {
		std::string tabId;
		Position P;
		int dp, gen;
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			tabId = activeTabId_;
			Session &s = activeSessionLocked();
			if (s.previewing) s.endPreview();
			P = s.currentPosition();
			dp = s.depth;
			gen = s.generation.load();
		}
		try {
			Analysis a = coachEng_.analyseCached(P, dp, 3);
			std::lock_guard<std::mutex> lk(stateMu_);
			auto it = tabs_.find(tabId);
			if (it == tabs_.end() || it->second->generation.load() != gen) return J::Obj().kv("ok", false).kv("cancelled", true).done();
			Session &s = *it->second;
			PosAnalysisResult pr = s.buildPositionAnalysis(P, a);
			std::string linesJson = "[";
			for (size_t i = 0; i < pr.lines.size(); i++) {
				if (i) linesJson += ",";
				const auto &ln = pr.lines[i];
				linesJson += J::Obj().kv("san", ln.san).kv("uci", ln.uci).kv("evalText", ln.evalText).kv("pvText", ln.pvText).kv("idea", ln.idea).done();
			}
			linesJson += "]";
			return J::Obj()
			    .kv("ok", true)
			    .kv("evalText", pr.evalText)
			    .kv("words", pr.words)
			    .kv("sideToMove", pr.sideToMove)
			    .kv("pressureWhite", pr.pressureWhite)
			    .kv("pressureBlack", pr.pressureBlack)
			    .kvRaw("lines", linesJson)
			    .kvRaw("snapshot", serializeSnapshot(s, coachEng_.ready(), oppEng_.ready(), "", tabId))
			    .done();
		} catch (const std::exception &e) {
			return J::errorJson(e.what());
		}
	}

	std::string getThreatsJson() {
		std::lock_guard<std::mutex> lk(stateMu_);
		Session &s = activeSessionLocked();
		if (s.previewing) s.endPreview();
		s.computeThreatsArrows();
		return J::Obj()
		    .kv("ok", true)
		    .kv("html", threatsHtml(s.currentPosition()))
		    .kvRaw("snapshot", serializeSnapshot(s, coachEng_.ready(), oppEng_.ready(), "", activeTabId_))
		    .done();
	}

	std::string getSummaryJson() {
		std::lock_guard<std::mutex> lk(stateMu_);
		GameSummary gs = activeSessionLocked().buildSummary();
		if (!gs.hasAnyReview) {
			return J::Obj().kv("ok", true).kv("hasAnyReview", false).done();
		}
		auto momentArr = [](const std::vector<StoryMoment> &ms) {
			std::string out = "[";
			for (size_t i = 0; i < ms.size(); i++) {
				if (i) out += ",";
				out += J::Obj()
				           .kv("ply", ms[i].ply)
				           .kv("label", ms[i].label)
				           .kv("cls", ms[i].cls)
				           .kv("color", clsHexColor(ms[i].cls))
				           .kv("colorName", ms[i].colorName)
				           .kv("summary", ms[i].summary)
				           .kv("wpBest", ms[i].wpBest)
				           .kv("wpPlayed", ms[i].wpPlayed)
				           .done();
			}
			out += "]";
			return out;
		};
		std::string missedJson = "[";
		for (size_t i = 0; i < gs.story.missedChances.size(); i++) {
			if (i) missedJson += ",";
			const auto &mc = gs.story.missedChances[i];
			missedJson += J::Obj().kv("oppPly", mc.oppPly).kv("oppLabel", mc.oppLabel).kv("moverName", mc.moverName).kv("playedSan", mc.playedSan).kv("bestSan", mc.bestSan).done();
		}
		missedJson += "]";
		std::string storyJson = J::Obj()
		                            .kv("resultText", gs.story.resultText)
		                            .kv("decisivePly", gs.story.decisivePly)
		                            .kv("decisiveLabel", gs.story.decisiveLabel)
		                            .kv("decisiveWinner", gs.story.decisiveWinner)
		                            .kv("whiteFirstSlipPly", gs.story.whiteFirstSlipPly)
		                            .kv("whiteFirstSlipLabel", gs.story.whiteFirstSlipLabel)
		                            .kv("whiteFirstSlipCls", gs.story.whiteFirstSlipCls)
		                            .kv("blackFirstSlipPly", gs.story.blackFirstSlipPly)
		                            .kv("blackFirstSlipLabel", gs.story.blackFirstSlipLabel)
		                            .kv("blackFirstSlipCls", gs.story.blackFirstSlipCls)
		                            .kvRaw("turningPoints", momentArr(gs.story.turningPoints))
		                            .kvRaw("missedChances", missedJson)
		                            .done();

		std::string sidesJson = "[";
		for (size_t i = 0; i < gs.sides.size(); i++) {
			if (i) sidesJson += ",";
			const auto &sd = gs.sides[i];
			std::vector<int> counts(sd.counts, sd.counts + 9);
			std::string advJson = "[";
			for (size_t k = 0; k < sd.adviceCounts.size(); k++) {
				if (k) advJson += ",";
				advJson += J::Obj().kv("text", sd.adviceCounts[k].first).kv("count", sd.adviceCounts[k].second).done();
			}
			advJson += "]";
			sidesJson += J::Obj()
			                 .kv("color", sd.color)
			                 .kv("playerName", sd.playerName)
			                 .kv("accuracy", sd.accuracy)
			                 .kv("avgCpLoss", sd.avgCpLoss)
			                 .kv("counts", counts)
			                 .kv("openingAcc", sd.phaseAcc[0])
			                 .kv("middlegameAcc", sd.phaseAcc[1])
			                 .kv("endgameAcc", sd.phaseAcc[2])
			                 .kvRaw("critical", momentArr(sd.critical))
			                 .kvRaw("advice", advJson)
			                 .kv("drills", sd.drills)
			                 .done();
		}
		sidesJson += "]";

		std::string recsJson = "[";
		for (size_t i = 0; i < gs.recommendations.size(); i++) {
			if (i) recsJson += ",";
			const auto &r = gs.recommendations[i];
			recsJson += J::Obj().kv("title", r.title).kv("detail", r.detail).kv("action", r.action).kv("arg", r.arg).done();
		}
		recsJson += "]";

		return J::Obj()
		    .kv("ok", true)
		    .kv("hasAnyReview", true)
		    .kvRaw("story", storyJson)
		    .kvRaw("sides", sidesJson)
		    .kvRaw("recommendations", recsJson)
		    .done();
	}

	// ---- PGN / FEN
	std::string loadPgnJson(const std::string &text, int asSide) {
		std::string err;
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			if (!activeSessionLocked().loadPgnText(text, asSide, err)) return J::errorJson(err);
		}
		coachEng_.clearCache();
		return snapshotJson();
	}

	std::string loadFenJson(const std::string &fen) {
		std::string err;
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			if (!activeSessionLocked().loadFenText(fen, err)) return J::errorJson(err);
		}
		coachEng_.clearCache();
		return snapshotJson();
	}

	std::string exportPgnJson(bool annotated) {
		std::lock_guard<std::mutex> lk(stateMu_);
		Session &s = activeSessionLocked();
		if (!annotated) return J::Obj().kv("ok", true).kv("pgn", s.exportPgnString()).done();
		std::string err;
		std::string pgn = s.exportAnnotatedPgnString(err);
		if (!err.empty()) return J::errorJson(err);
		return J::Obj().kv("ok", true).kv("pgn", pgn).done();
	}

	// ---- Learn (25 lessons, 111 pages)
	std::string getLessonsJson() {
		std::lock_guard<std::mutex> lk(stateMu_);
		std::string arr = "[";
		const auto &all = allLessons();
		for (size_t i = 0; i < all.size(); i++) {
			if (i) arr += ",";
			const auto &l = all[i];
			arr += J::Obj()
			           .kv("id", l.id)
			           .kv("title", l.title)
			           .kv("blurb", l.blurb)
			           .kv("level", l.level)
			           .kv("pageCount", (int)l.pages.size())
			           .kv("done", sharedProgress_.lessonsDone.count(l.id) > 0)
			           .done();
		}
		arr += "]";
		return J::Obj().kv("ok", true).kvRaw("lessons", arr).done();
	}

	std::string getLessonDetailJson(const std::string &id) {
		const Lesson *l = findLesson(id);
		if (!l) return J::errorJson("Lesson not found");
		std::string pages = "[";
		for (size_t i = 0; i < l->pages.size(); i++) {
			if (i) pages += ",";
			const auto &p = l->pages[i];
			std::string kind = p.kind == LPage::Practice ? "practice" : (p.kind == LPage::Quiz ? "quiz" : "text");
			pages += J::Obj()
			             .kv("kind", kind)
			             .kv("title", p.title)
			             .kv("body", p.body)
			             .kv("fen", p.fen.empty() ? "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1" : p.fen)
			             .kv("demo", p.demo)
			             .kv("arrows", p.arrows)
			             .kv("marks", p.marks)
			             .kv("theme", p.theme)
			             .kv("count", p.count)
			             .done();
		}
		pages += "]";
		std::lock_guard<std::mutex> lk(stateMu_);
		return J::Obj()
		    .kv("ok", true)
		    .kv("id", l->id)
		    .kv("title", l->title)
		    .kv("blurb", l->blurb)
		    .kv("level", l->level)
		    .kv("done", sharedProgress_.lessonsDone.count(l->id) > 0)
		    .kvRaw("pages", pages)
		    .done();
	}

	std::string completeLessonJson(const std::string &id) {
		std::lock_guard<std::mutex> lk(stateMu_);
		sharedProgress_.recordLesson(id);
		if (!sharedProgress_.path.empty()) sharedProgress_.save();
		for (auto &kv : tabs_) kv.second->progress = sharedProgress_;
		return J::Obj().kv("ok", true).done();
	}

	// ---- Train (186 verified puzzles + My Mistakes)
	std::string getPuzzleThemesJson() {
		auto themes = puzzleThemesAvailable();
		std::string arr = "[";
		arr += J::Obj().kv("id", "any").kv("label", "All themes").done();
		for (const auto &t : themes) {
			arr += "," + J::Obj().kv("id", t).kv("label", puzzleThemeLabel(t)).done();
		}
		arr += "]";
		return J::Obj().kv("ok", true).kv("totalCount", (int)builtinPuzzles().size()).kvRaw("themes", arr).done();
	}

	static std::string serializePuzzle(const Puzzle &p) {
		std::vector<std::string> themeLabels;
		for (const auto &t : p.themes) themeLabels.push_back(puzzleThemeLabel(t));
		return J::Obj()
		    .kv("id", p.id)
		    .kv("fen", p.fen)
		    .kv("title", p.title)
		    .kv("note", p.note)
		    .kv("rating", p.rating)
		    .kv("fromGame", p.fromGame)
		    .kv("sol", p.sol)
		    .kv("accepted", p.accepted)
		    .kv("themes", p.themes)
		    .kv("themeLabels", themeLabels)
		    .kv("explanation", explainSolution(p, false))
		    .done();
	}

	std::string pickPuzzleJson(const std::string &theme, const std::string &excludeId) {
		std::lock_guard<std::mutex> lk(stateMu_);
		std::set<std::string> solved;
		for (const auto &kv : sharedProgress_.puzzles) if (kv.second.solved > 0) solved.insert(kv.first);
		if (!excludeId.empty()) solved.insert(excludeId);
		const Puzzle *p = pickPuzzle(theme, sharedProgress_.puzzleRating, solved, puzzleSessionFails_, activeSessionLocked().rng);
		if (!p) return J::errorJson("No puzzle available for theme: " + theme);
		return J::Obj()
		    .kv("ok", true)
		    .kv("userRating", sharedProgress_.puzzleRating)
		    .kv("streak", sharedProgress_.streak)
		    .kvRaw("puzzle", serializePuzzle(*p))
		    .done();
	}

	std::string getMistakePuzzlesJson() {
		std::lock_guard<std::mutex> lk(stateMu_);
		auto list = activeSessionLocked().mistakePuzzles();
		std::string arr = "[";
		for (size_t i = 0; i < list.size(); i++) {
			if (i) arr += ",";
			arr += serializePuzzle(list[i]);
		}
		arr += "]";
		return J::Obj().kv("ok", true).kvRaw("puzzles", arr).done();
	}

	std::string recordPuzzleResultJson(const std::string &id, const std::vector<std::string> &themes,
	                                   bool solved, int rating, int hintsUsed) {
		std::lock_guard<std::mutex> lk(stateMu_);
		if (!solved) puzzleSessionFails_[id]++;
		sharedProgress_.recordPuzzle(id, themes, solved, rating, hintsUsed);
		if (!sharedProgress_.path.empty()) sharedProgress_.save();
		for (auto &kv : tabs_) kv.second->progress = sharedProgress_;
		return J::Obj()
		    .kv("ok", true)
		    .kv("puzzleRating", sharedProgress_.puzzleRating)
		    .kv("streak", sharedProgress_.streak)
		    .kv("bestStreak", sharedProgress_.bestStreak)
		    .done();
	}

	// ---- Quiz
	std::string generateQuizJson(const std::string &kind, int count) {
		std::lock_guard<std::mutex> lk(stateMu_);
		Session &s = activeSessionLocked();
		auto qs = makeQuiz(kind, std::max(1, std::min(15, count)), (int)s.level, s.rng);
		std::string arr = "[";
		for (size_t i = 0; i < qs.size(); i++) {
			if (i) arr += ",";
			const auto &q = qs[i];
			arr += J::Obj()
			           .kv("topic", q.topic)
			           .kv("prompt", q.prompt)
			           .kv("fen", q.fen)
			           .kv("options", q.options)
			           .kv("correct", q.correct)
			           .kv("explain", q.explain)
			           .kv("lesson", q.lesson)
			           .kv("level", q.level)
			           .done();
		}
		arr += "]";
		return J::Obj().kv("ok", true).kvRaw("questions", arr).done();
	}

	std::string recordQuizResultJson(const std::string &kind, int score, int total) {
		std::lock_guard<std::mutex> lk(stateMu_);
		sharedProgress_.recordQuiz(kind, score, total);
		if (!sharedProgress_.path.empty()) sharedProgress_.save();
		for (auto &kv : tabs_) kv.second->progress = sharedProgress_;
		return J::Obj().kv("ok", true).done();
	}

	// ---- Ask the Coach
	std::string askCoachJson(const std::string &question) {
		Position P;
		Level lv;
		std::string lastOp;
		const Review *selRev = nullptr;
		Review selCopy;
		bool hasSel = false;
		int dp;
		Progress progCopy;
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			Session &s = activeSessionLocked();
			P = s.currentPosition();
			lv = s.level;
			lastOp = s.lastRecognizedOpening();
			progCopy = sharedProgress_;
			dp = s.depth;
			int rp = s.cursor - 1;
			if (rp >= 0 && rp < (int)s.has.size() && s.has[rp]) {
				selCopy = s.reviews[rp];
				selRev = &selCopy;
				hasSel = true;
			}
		}
		AskParse q = parseQuestion(question, P);
		AskCtx ctx{P, lv, &progCopy, lastOp};
		AskAnswer ans;
		if (q.intent == Intent::WhyMove && hasSel && !q.hasMove) {
			ans.html = reviewHtml(*selRev, lv);
		} else if (!q.needsEngine()) {
			ans = answerStatic(q, ctx);
			if (ans.html.empty()) ans.html = unknownHtml();
		} else {
			if (!coachEng_.ready()) {
				ans.html = "<p>Stockfish is not running yet, so I cannot calculate this position. Static concepts, threats, lessons, and progress questions still work right now.</p>";
			} else {
				try {
					Analysis a = coachEng_.analyseCached(P, dp, 3);
					if (q.intent == Intent::BestMove || q.intent == Intent::Alternatives || q.intent == Intent::Candidate) {
						ans = answerBest(P, a, lv);
					} else if (q.intent == Intent::Evaluate) {
						ans = answerEvaluate(P, a, lv);
					} else if (q.intent == Intent::Plan) {
						ans = answerPlan(P, a, lv);
					} else if (q.intent == Intent::WhyMove && q.hasMove) {
						AnalyseFn fn = [this](const Position &p, int d, int mpv) { return coachEng_.analyseCached(p, d, mpv); };
						Review r = reviewOne(P, q.move, fn, dp, Voice::youV(lv));
						ans.html = reviewHtml(r, lv);
						ans.arrows.push_back(q.move.uci());
					} else {
						ans = answerBest(P, a, lv);
					}
				} catch (const std::exception &e) {
					ans.html = std::string("<p>Engine error: ") + e.what() + "</p>";
				}
			}
		}
		return J::Obj()
		    .kv("ok", true)
		    .kv("html", ans.html)
		    .kv("action", ans.action)
		    .kv("arg", ans.arg)
		    .kv("arrows", ans.arrows)
		    .done();
	}

	// ---- Progress
	std::string getProgressJson() {
		std::lock_guard<std::mutex> lk(stateMu_);
		const auto &pr = sharedProgress_;
		std::string gamesJson = "[";
		for (size_t i = 0; i < pr.games.size(); i++) {
			if (i) gamesJson += ",";
			const auto &g = pr.games[i];
			gamesJson += J::Obj()
			                 .kv("ts", g.ts)
			                 .kv("white", g.white)
			                 .kv("black", g.black)
			                 .kv("result", g.result)
			                 .kv("opening", g.opening)
			                 .kv("userColor", g.userColor)
			                 .kv("accuracy", g.accuracy)
			                 .kv("moves", g.moves)
			                 .done();
		}
		gamesJson += "]";

		auto ws = pr.weaknesses();
		std::string weakJson = "[";
		for (size_t i = 0; i < ws.size() && i < 6; i++) {
			if (i) weakJson += ",";
			auto *ti = themeInfo(ws[i].theme);
			weakJson += J::Obj()
			                .kv("theme", ws[i].theme)
			                .kv("title", ti ? ti->title : ws[i].theme)
			                .kv("advice", ti ? ti->advice : "")
			                .kv("lesson", ti ? ti->lesson : "")
			                .kv("puzzleTheme", ti ? ti->puzzleTheme : "any")
			                .kv("count", ws[i].count)
			                .done();
		}
		weakJson += "]";

		auto recs = pr.recommendations();
		std::string recJson = "[";
		for (size_t i = 0; i < recs.size(); i++) {
			if (i) recJson += ",";
			recJson += J::Obj().kv("title", recs[i].title).kv("detail", recs[i].detail).kv("action", recs[i].action).kv("arg", recs[i].arg).done();
		}
		recJson += "]";

		int solvedCount = 0;
		for (const auto &kv : pr.puzzles) if (kv.second.solved > 0) solvedCount++;

		return J::Obj()
		    .kv("ok", true)
		    .kv("puzzleRating", pr.puzzleRating)
		    .kv("streak", pr.streak)
		    .kv("bestStreak", pr.bestStreak)
		    .kv("level", pr.level)
		    .kv("suggestedLevel", pr.suggestedLevel())
		    .kv("lessonsDone", (int)pr.lessonsDone.size())
		    .kv("lessonsTotal", (int)allLessons().size())
		    .kv("puzzlesSolved", solvedCount)
		    .kv("puzzlesTotal", (int)builtinPuzzles().size())
		    .kv("playerGames", (int)pr.playerGames())
		    .kv("avgAccuracy5", pr.avgAccuracy(5))
		    .kv("weakestPhase", pr.weakestPhase())
		    .kvRaw("games", gamesJson)
		    .kvRaw("weaknesses", weakJson)
		    .kvRaw("recommendations", recJson)
		    .done();
	}

	std::string saveProgressJson() {
		std::lock_guard<std::mutex> lk(stateMu_);
		bool ok = !sharedProgress_.path.empty() && sharedProgress_.save();
		return J::Obj().kv("ok", ok).done();
	}
};

} // namespace ch::bridge

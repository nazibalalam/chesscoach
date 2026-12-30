// bridge_core.hpp - testable, JNI-free bridge facade returning JSON strings.
// Compiled both inside the Android shared library (via native_bridge.cpp) and
// in desktop g++ unit tests so serialization stays 100% verified.
#pragma once
#include <algorithm>
#include <atomic>
#include <cmath>
#include <ctime>
#include <functional>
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

inline bool isThreefoldRepetition(const Session &s) {
	if (s.pos.size() < 5) return false;
	std::string cur = s.pos.back().key();
	int count = 0;
	for (const auto &p : s.pos) {
		if (p.key() == cur) count++;
	}
	return count >= 3;
}

inline int kingInCheckSq(const Position &p) {
	if (!p.inCheck()) return -1;
	return p.kingSq(p.stm);
}

inline std::string serializePvSteps(const std::vector<PvStep> &steps) {
	std::string out = "[";
	for (size_t i = 0; i < steps.size(); i++) {
		if (i) out += ",";
		const auto &st = steps[i];
		out += J::Obj()
		           .kv("plyOffset", st.plyOffset)
		           .kv("moveLabel", st.moveLabel)
		           .kv("uci", st.uci)
		           .kv("san", st.san)
		           .kv("note", st.note)
		           .done();
	}
	out += "]";
	return out;
}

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
	for (size_t i = 0; i < r.alts.size() && i < 5; i++) {
		if (i) altsJson += ",";
		const auto &al = r.alts[i];
		altsJson += J::Obj()
		                .kv("index", (int)i)
		                .kv("rank", al.rank > 0 ? al.rank : (int)i + 1)
		                .kv("isPlayed", al.isPlayed)
		                .kv("san", al.san)
		                .kv("eval", fmtEval(whitePov(al.score, r.mover)))
		                .kv("idea", al.idea)
		                .kv("line", al.line)
		                .kv("pvUcis", al.pv)
		                .done();
	}
	altsJson += "]";

	std::string compareJson = "[";
	for (size_t i = 0; i < r.compare.size(); i++) {
		if (i) compareJson += ",";
		const auto &row = r.compare[i];
		compareJson += J::Obj()
		                   .kv("label", row.label)
		                   .kv("played", row.played)
		                   .kv("best", row.best)
		                   .kv("verdict", row.verdict)
		                   .done();
	}
	compareJson += "]";

	std::string conceptJson = "null";
	if (isBadCls(r.cls) && !r.theme.empty()) {
		Concept c = conceptFor(r.theme);
		conceptJson = J::Obj()
		                  .kv("name", c.name)
		                  .kv("idea", c.idea)
		                  .kv("spot", c.spot)
		                  .kv("habit", c.habit)
		                  .done();
	}

	return J::Obj()
	    .kv("ply", ply)
	    .kv("label", moveLabel(r))
	    .kv("san", r.san)
	    .kv("mover", r.mover)
	    .kv("cls", r.cls)
	    .kv("theme", r.theme)
	    .kv("symbol", clsSymbol(r.cls))
	    .kv("badge", clsBadgeText(r.cls))
	    .kv("color", clsHexColor(r.cls))
	    .kv("isBest", r.isBest)
	    .kv("confirmed", r.confirmed)
	    .kv("drop", r.drop)
	    .kv("wpBest", r.wpBest)
	    .kv("wpPlayed", r.wpPlayed)
	    .kv("bestSan", r.bestSan)
	    .kv("bestUci", r.best.null() ? "" : r.best.uci())
	    .kv("beforeFen", r.before.fen())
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
	    .kv("evalBefore", r.evalBeforeShort)
	    .kv("evalAfter", r.evalAfterShort)
	    .kv("evalBeforePlain", r.evalBeforePlain)
	    .kv("evalAfterPlain", r.evalAfterPlain)
	    .kv("openingName", r.openingName)
	    .kv("eco", r.eco)
	    .kv("openingIdea", r.openingIdea)
	    .kv("book", r.book)
	    .kv("leftBook", r.leftBook)
	    .kv("theoryMoves", r.theoryMoves)
	    .kv("betterWalk", r.betterWalk)
	    .kv("punishWalk", r.punishWalk)
	    .kv("prevOppErrorKind", r.prevOppErrorKind)
	    .kvRaw("compare", compareJson)
	    .kvRaw("concept", conceptJson)
	    .kvRaw("bestSteps", serializePvSteps(r.bestSteps))
	    .kvRaw("afterSteps", serializePvSteps(r.afterSteps))
	    .kvRaw("terms", termsJson)
	    .kvRaw("alts", altsJson)
	    .done();
}

struct GameMeta {
	int sessionId = 1;
	std::string gameId = "default";
	std::string gameTitle = "Analysis";
	bool isVariation = false;
	int branchPly = -1;
	bool assisted = false;
	bool excludedFromProgress = false;
	bool resigned = false;
};

inline std::string serializeSnapshot(
    const Session &s,
    const GameMeta &meta,
    bool coachReady,
    bool oppReady,
    const std::string &statusNote = "") {
	const Position &shown = s.shownPosition();
	Move lastMv = s.shownLastMove();
	std::string boardStr;
	boardStr.reserve(64);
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
		arrowsJson += J::Obj().kv("from", arrows[i].from).kv("to", arrows[i].to).kv("color", arrows[i].color).kv("kind", arrows[i].kind).done();
	}
	arrowsJson += "]";

	// Moves list (includes review metadata so UI can render Focus/Guided/Opening drills)
	std::string movesJson = "[";
	for (size_t i = 0; i < s.moves.size(); i++) {
		if (i) movesJson += ",";
		bool reviewed = i < s.has.size() && s.has[i];
		const Review *rv = reviewed ? &s.reviews[i] : nullptr;
		int nid = (i + 1 < s.line.size()) ? s.line[i + 1] : -1;
		movesJson += J::Obj()
		                 .kv("ply", (int)i)
		                 .kv("nodeId", nid)
		                 .kv("fullmove", s.pos[i].full)
		                 .kv("stm", s.pos[i].stm)
		                 .kv("san", s.pos[i].san(s.moves[i]))
		                 .kv("uci", s.moves[i].uci())
		                 .kv("reviewed", reviewed)
		                 .kv("cls", rv ? rv->cls : "")
		                 .kv("symbol", rv ? std::string(clsSymbol(rv->cls)) : "")
		                 .kv("color", rv ? clsHexColor(rv->cls) : "")
		                 .kv("theme", rv ? rv->theme : "")
		                 .kv("drop", rv ? rv->drop : 0.0)
		                 .kv("bestSan", rv ? rv->bestSan : "")
		                 .kv("bestUci", (rv && !rv->best.null()) ? rv->best.uci() : "")
		                 .kv("leftBook", rv ? rv->leftBook : false)
		                 .kv("theoryMoves", rv ? rv->theoryMoves : std::vector<std::string>{})
		                 .kv("beforeFen", rv ? rv->before.fen() : "")
		                 .done();
	}
	movesJson += "]";

	bool hasSideLines = s.hasSideLines();
	std::string mainMovesJson = "[]";
	std::string sideLinesJson = "[]";
	if (hasSideLines) {
		auto mlIds = s.tree.mainLine();
		mainMovesJson = "[";
		for (size_t i = 1; i < mlIds.size(); i++) {
			if (i > 1) mainMovesJson += ",";
			int parId = mlIds[i - 1];
			int curId = mlIds[i];
			const auto &parNode = s.tree.n[parId];
			const auto &curNode = s.tree.n[curId];
			bool reviewed = curNode.has;
			const Review *rv = reviewed ? &curNode.review : nullptr;
			mainMovesJson += J::Obj()
			                     .kv("ply", (int)(i - 1))
			                     .kv("nodeId", curId)
			                     .kv("fullmove", parNode.pos.full)
			                     .kv("stm", parNode.pos.stm)
			                     .kv("san", parNode.pos.san(curNode.m))
			                     .kv("uci", curNode.m.uci())
			                     .kv("reviewed", reviewed)
			                     .kv("cls", rv ? rv->cls : "")
			                     .kv("symbol", rv ? std::string(clsSymbol(rv->cls)) : "")
			                     .kv("color", rv ? clsHexColor(rv->cls) : "")
			                     .kv("theme", rv ? rv->theme : "")
			                     .kv("drop", rv ? rv->drop : 0.0)
			                     .kv("bestSan", rv ? rv->bestSan : "")
			                     .kv("bestUci", (rv && !rv->best.null()) ? rv->best.uci() : "")
			                     .kv("leftBook", rv ? rv->leftBook : false)
			                     .kv("theoryMoves", rv ? rv->theoryMoves : std::vector<std::string>{})
			                     .kv("beforeFen", rv ? rv->before.fen() : "")
			                     .done();
		}
		mainMovesJson += "]";

		std::string slOut = "[";
		bool firstRow = true;
		auto emitSideLine = [&](auto &self, int startId, int afterPly, int depth) -> void {
			if (!s.tree.alive(startId)) return;
			std::vector<int> chain;
			std::vector<std::pair<int, int>> nested; // (childNodeId, nextDepth)
			int cur = startId;
			while (s.tree.alive(cur)) {
				chain.push_back(cur);
				int next = -1;
				for (int k : s.tree.n[cur].kids) {
					if (!s.tree.alive(k)) continue;
					if (next < 0) next = k;
					else nested.push_back({k, depth + 1});
				}
				cur = next;
			}
			if (!firstRow) slOut += ",";
			firstRow = false;
			std::string mArr = "[";
			for (size_t idx = 0; idx < chain.size(); idx++) {
				if (idx) mArr += ",";
				int cid = chain[idx];
				int pid = s.tree.n[cid].parent;
				const auto &pNode = s.tree.n[pid];
				const auto &cNode = s.tree.n[cid];
				std::string num;
				if (pNode.pos.stm == WHITE) num = std::to_string(pNode.pos.full) + ".";
				else if (idx == 0) num = std::to_string(pNode.pos.full) + "...";
				std::string label = num.empty() ? pNode.pos.san(cNode.m) : (num + " " + pNode.pos.san(cNode.m));
				const Review *rv = cNode.has ? &cNode.review : nullptr;
				mArr += J::Obj()
				            .kv("nodeId", cid)
				            .kv("label", label)
				            .kv("san", pNode.pos.san(cNode.m))
				            .kv("reviewed", cNode.has)
				            .kv("cls", rv ? rv->cls : "")
				            .kv("symbol", rv ? std::string(clsSymbol(rv->cls)) : "")
				            .kv("color", rv ? clsHexColor(rv->cls) : "")
				            .kv("isActive", cid == s.activeNodeId)
				            .done();
			}
			mArr += "]";
			slOut += J::Obj()
			             .kv("afterPly", afterPly)
			             .kv("depth", depth)
			             .kvRaw("moves", mArr)
			             .done();
			for (const auto &np : nested) self(self, np.first, afterPly, np.second);
		};

		for (size_t i = 0; i < mlIds.size(); i++) {
			int mid = mlIds[i];
			for (int k : s.tree.n[mid].kids) {
				if (s.tree.alive(k) && !s.tree.n[k].original) {
					emitSideLine(emitSideLine, k, (int)i, 0);
				}
			}
		}
		slOut += "]";
		sideLinesJson = std::move(slOut);
	}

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

	std::string prevUserReviewJson = "null";
	if (!s.previewing && s.whiteIsEngine != s.blackIsEngine && rPly > 0 && rPly < (int)s.pos.size() &&
	    s.isSideEngine(s.pos[rPly].stm) && rPly - 1 < (int)s.has.size() && s.has[rPly - 1] && !s.isSideEngine(s.pos[rPly - 1].stm)) {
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

	Status st = s.pos.back().status();
	std::string gameStatus = "ongoing";
	if (meta.resigned) gameStatus = "resigned";
	else if (st == Status::Checkmate) gameStatus = "checkmate";
	else if (st == Status::Stalemate) gameStatus = "stalemate";
	else if (st == Status::FiftyMove) gameStatus = "fifty_move";
	else if (st == Status::Insufficient) gameStatus = "insufficient";
	else if (isThreefoldRepetition(s)) gameStatus = "repetition";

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

	std::vector<std::string> oppWarnings;
	std::string oppOpportunity;
	if (!s.previewing && s.hasEngineSide() && rPly >= 0 && rPly < (int)s.moves.size() &&
	    s.isSideEngine(s.pos[rPly].stm) && !(rPly < (int)s.has.size() && s.has[rPly])) {
		const Position &A = s.pos[rPly + 1];
		// Only report deterministic game rules before Stockfish evaluates the move.
		if (A.inCheck()) oppWarnings.push_back("Your king is in check.");
	}

	auto tagVal = [&](const char *k) -> std::string {
		auto it = s.tags.find(k);
		return it != s.tags.end() ? it->second : "";
	};

	return J::Obj()
	    .kv("ok", true)
	    .kv("sessionId", meta.sessionId)
	    .kv("gameId", meta.gameId)
	    .kv("gameTitle", meta.gameTitle)
	    .kv("tabId", meta.gameId)
	    .kv("isVariation", meta.isVariation)
	    .kv("branchPly", meta.branchPly)
	    .kv("inVariation", s.inVariation())
	    .kv("hasSideLines", hasSideLines)
	    .kv("activeNodeId", s.activeNodeId)
	    .kv("treeLocked", s.tree.locked)
	    .kv("branchPointPly", s.branchPointPly())
	    .kv("assisted", meta.assisted)
	    .kv("excludedFromProgress", meta.excludedFromProgress)
	    .kv("resigned", meta.resigned)
	    .kv("allReviewed", s.allMovesReviewed())
	    .kv("openingName", s.lastRecognizedOpening())
	    .kv("whiteName", tagVal("White"))
	    .kv("blackName", tagVal("Black"))
	    .kv("eventName", tagVal("Event"))
	    .kv("startFen", s.start.fen())
	    .kv("fen", shown.fen())
	    .kv("board", boardStr)
	    .kv("stm", shown.stm)
	    .kv("inCheck", shown.inCheck())
	    .kv("inCheckSq", kingInCheckSq(shown))
	    .kv("lastFrom", lastMv.null() ? -1 : lastMv.from)
	    .kv("lastTo", lastMv.null() ? -1 : lastMv.to)
	    .kv("mode", s.mode == Session::Mode::Play ? "play" : "free")
	    .kv("human", s.human)
	    .kv("whiteIsEngine", s.whiteIsEngine)
	    .kv("blackIsEngine", s.blackIsEngine)
	    .kv("whiteElo", s.whiteElo)
	    .kv("blackElo", s.blackElo)
	    .kv("whiteLimitStrength", s.whiteLimitStrength)
	    .kv("blackLimitStrength", s.blackLimitStrength)
	    .kv("isEngineTurn", s.isEngineTurn())
	    .kv("isCvC", s.isCvC())
	    .kv("hasEngineSide", s.hasEngineSide())
	    .kv("analyseAs", s.analyseAs)
	    .kv("flipped", s.flipped)
	    .kv("cursor", s.cursor)
	    .kv("totalPlies", (int)s.moves.size())
	    .kv("gameOver", s.gameOver)
	    .kv("gameStatus", gameStatus)
	    .kv("result", s.result)
	    .kv("level", (int)s.level)
	    .kv("oppElo", s.oppElo)
	    .kv("limitStrength", s.limitStrength)
	    .kv("depth", s.depth)
	    .kv("multiPv", s.multiPv)
	    .kv("searchTimeMs", s.searchTimeMs)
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
	    .kvRaw("mainMoves", mainMovesJson)
	    .kvRaw("sideLines", sideLinesJson)
	    .kvRaw("evalGraph", evalJson)
	    .kvRaw("review", reviewJson)
	    .kvRaw("prevUserReview", prevUserReviewJson)
	    .kv("oppWarnings", oppWarnings)
	    .kv("oppOpportunity", oppOpportunity)
	    .done();
}

class BridgeCore {
	std::mutex stateMu_;
	std::unique_ptr<Session> session_;
	GameMeta meta_;
	std::string filesDir_;
	Progress sharedProgress_;

	// Lite-single mobile defaults (all user-configurable in Settings -> Stockfish Engine)
	int defaultThreads_ = 1;
	int defaultHashMb_ = 32;
	int defaultOppMs_ = 450;
	int defaultDepth_ = 12;
	int defaultMultiPv_ = 3;
	int defaultSearchTimeMs_ = 0;
	int defaultOppElo_ = 1400;
	bool defaultLimitStrength_ = true;
	Level defaultLevel_ = Level::Beginner;
	bool defaultLiveCoaching_ = true;
	bool defaultShowArrows_ = true;
	bool defaultExplainTerms_ = true;

	ManagedEngine coachEng_;
	ManagedEngine oppEng_;
	std::atomic<bool> coachReadyFlag_{false};
	std::atomic<bool> oppReadyFlag_{false};
	std::atomic<int> activeSessionId_{1};
	std::atomic<int> cancelGen_{0};
	std::atomic<bool> pendingCoachClear_{false};
	std::atomic<int> pendingOppElo_{-1};
	std::atomic<bool> pendingLimitStrength_{true};
	std::mutex oppCfgMu_;
	int lastConfiguredOppElo_ = -1;
	bool lastConfiguredOppLimit_ = true;

	std::string enginePath_;
	std::string engineNameCache_;
	std::string lastEngineError_;
	std::map<std::string, int> puzzleSessionFails_;

	void applyDefaultsToLocked(Session &s) const {
		s.depth = defaultDepth_;
		s.multiPv = defaultMultiPv_;
		s.searchTimeMs = defaultSearchTimeMs_;
		s.threads = defaultThreads_;
		s.hashMb = defaultHashMb_;
		s.oppMs = defaultOppMs_;
		s.oppElo = defaultOppElo_;
		s.limitStrength = defaultLimitStrength_;
		s.level = defaultLevel_;
		s.liveCoaching = defaultLiveCoaching_;
		s.showArrows = defaultShowArrows_;
		s.explainTerms = defaultExplainTerms_;
		s.progress = sharedProgress_;
	}

	void syncProgressToSessionLocked() {
		session_->progress = sharedProgress_;
	}

	int bumpSessionLocked() {
		int nextId = activeSessionId_.fetch_add(1) + 1;
		meta_.sessionId = nextId;
		session_->bumpGeneration();
		cancelGen_.fetch_add(1);
		pendingCoachClear_.store(true);
		return nextId;
	}

	void checkTerminalStateLocked() {
		if (session_->inVariation()) return;
		Status st = session_->pos.back().status();
		if (st != Status::Ongoing) {
			session_->gameOver = true;
			if (st == Status::Checkmate) {
				session_->result = session_->pos.back().stm == WHITE ? "0-1" : "1-0";
			} else {
				session_->result = "1/2-1/2";
			}
		} else if (isThreefoldRepetition(*session_)) {
			session_->gameOver = true;
			session_->result = "1/2-1/2";
		}
	}

	std::string snapshotLocked(const std::string &note = "") const {
		return serializeSnapshot(*session_, meta_, coachReadyFlag_.load(), oppReadyFlag_.load(), note);
	}

	std::string exportGameLocked() const {
		auto ml = session_->mainLineMoves();
		std::vector<std::string> ucis;
		ucis.reserve(ml.size());
		for (const auto &m : ml) ucis.push_back(m.uci());
		auto tagVal = [&](const char *k) -> std::string {
			auto it = session_->tags.find(k);
			return it != session_->tags.end() ? it->second : "";
		};
		return J::Obj()
		    .kv("ok", true)
		    .kv("id", meta_.gameId)
		    .kv("title", meta_.gameTitle)
		    .kv("mode", session_->mode == Session::Mode::Play ? "play" : "free")
		    .kv("human", session_->human)
		    .kv("whiteIsEngine", session_->whiteIsEngine)
		    .kv("blackIsEngine", session_->blackIsEngine)
		    .kv("whiteElo", session_->whiteElo)
		    .kv("blackElo", session_->blackElo)
		    .kv("whiteLimitStrength", session_->whiteLimitStrength)
		    .kv("blackLimitStrength", session_->blackLimitStrength)
		    .kv("analyseAs", session_->analyseAs)
		    .kv("startFen", session_->start.fen())
		    .kv("uciMoves", ucis)
		    .kv("result", session_->result)
		    .kv("gameOver", session_->gameOver)
		    .kv("resigned", meta_.resigned)
		    .kv("isVariation", meta_.isVariation)
		    .kv("branchPly", meta_.branchPly)
		    .kv("assisted", meta_.assisted)
		    .kv("excludedFromProgress", meta_.excludedFromProgress)
		    .kv("whiteName", tagVal("White"))
		    .kv("blackName", tagVal("Black"))
		    .kv("eventName", tagVal("Event"))
		    .kv("openingName", session_->lastRecognizedOpening())
		    .kv("updatedAt", (long)std::time(nullptr))
		    .done();
	}

	bool isSessionValid(int sessionId, int cancelSnapshot, int gen) {
		if (sessionId > 0 && activeSessionId_.load() != sessionId) return false;
		if (cancelGen_.load() != cancelSnapshot) return false;
		return session_->generation.load() == gen;
	}

	static std::string boardStrOf(const Position &p) {
		std::string s;
		s.reserve(64);
		for (int sq = 0; sq < 64; sq++) {
			int pc = p.b[sq];
			if (!pc) s += '.';
			else {
				char c = pieceLetter(typeOf(pc));
				s += pc > 0 ? c : static_cast<char>(std::tolower(c));
			}
		}
		return s;
	}

	static std::string serializeMovesArray(const std::vector<Move> &ms) {
		std::string arr = "[";
		for (size_t i = 0; i < ms.size(); i++) {
			if (i) arr += ",";
			arr += J::Obj().kv("from", ms[i].from).kv("to", ms[i].to).kv("promo", ms[i].promo).kv("uci", ms[i].uci()).done();
		}
		arr += "]";
		return arr;
	}

  public:
	BridgeCore() {
		session_ = std::make_unique<Session>();
		applyDefaultsToLocked(*session_);
		meta_.sessionId = activeSessionId_.load();
	}

	void init(const std::string &filesDir) {
		std::lock_guard<std::mutex> lk(stateMu_);
		filesDir_ = filesDir;
		sharedProgress_ = Progress();
		sharedProgress_.loadFromDir(filesDir);
		defaultLevel_ = (Level)std::max(0, std::min(2, sharedProgress_.level));
		if (!filesDir.empty()) {
			Book::get().loadFromDir(filesDir + "/openings");
		}
		applyDefaultsToLocked(*session_);
	}

	TrickyCheckFn makeTrickyChecker(int sessionId, int cancelSnap, int gen) {
		return [this, sessionId, cancelSnap, gen](
		           const Position &P, const Move &move, const Position &after,
		           int deepDepth, TrickyInfo *out) -> bool {
			if (!isSessionValid(sessionId, cancelSnap, gen)) return false;
			if (after.legal().size() < 2) return false;

			// Reference rule (tricky.py): before["pv"][0] != move at deepDepth
			Analysis beforeDeep = coachEng_.analyseCached(P, deepDepth, 1, 0);
			if (!isSessionValid(sessionId, cancelSnap, gen)) return false;
			if (beforeDeep.lines.empty() || beforeDeep.lines[0].pv.empty()) return false;
			Move bestBefore;
			if (findLegal(P, beforeDeep.lines[0].pv[0], bestBefore) && bestBefore == move) return false;

			// Two lines after move at deepDepth (14 live, 18 full review)
			Analysis afterDeep = coachEng_.analyseCached(after, deepDepth, 2, 0);
			if (!isSessionValid(sessionId, cancelSnap, gen)) return false;
			if (afterDeep.lines.size() < 2 || afterDeep.lines[0].pv.empty() || afterDeep.lines[1].pv.empty()) return false;

			const Score &sBeforeMover = beforeDeep.lines[0].score;
			const Score &sBestOpp = afterDeep.lines[0].score;
			const Score &sSecondOpp = afterDeep.lines[1].score;
			Score sBestMover = sBestOpp.neg();

			double loss = winPct(sBeforeMover) - winPct(sBestMover);
			if (loss < 3.0 || loss > 12.0) return false;

			bool facesMateAfter = sBestMover.mate && sBestMover.v < 0;
			bool facesMateBefore = sBeforeMover.mate && sBeforeMover.v < 0;
			if (facesMateAfter && !facesMateBefore) return false;

			double gap = winPct(sBestOpp) - winPct(sSecondOpp);
			if (gap < 25.0) return false;

			Move reply;
			if (!findLegal(after, afterDeep.lines[0].pv[0], reply)) return false;
			if (isObviousReplyCapture(P, move, after, reply)) return false;

			// Hash-cleared shallow depth-4 reply check
			Analysis shallow = coachEng_.analyseClearedHash(after, 4, 1);
			if (!isSessionValid(sessionId, cancelSnap, gen)) return false;
			if (!shallow.lines.empty() && !shallow.lines[0].pv.empty()) {
				Move shallowReply;
				if (findLegal(after, shallow.lines[0].pv[0], shallowReply) && shallowReply == reply) {
					return false;
				}
			}
			if (out) {
				out->refutationSan = after.san(reply);
				out->oppGap = gap;
				out->bestMove = bestBefore;
				out->bestSan = bestBefore.null() ? std::string() : P.san(bestBefore);
				out->sBefore = sBeforeMover;
				out->sPlayed = sBestMover;
				out->deepLoss = loss;
			}
			return true;
		};
	}

	std::string reloadProgressJson() {
		std::lock_guard<std::mutex> lk(stateMu_);
		if (filesDir_.empty()) return J::errorJson("filesDir not initialized");
		sharedProgress_ = Progress();
		sharedProgress_.loadFromDir(filesDir_);
		defaultLevel_ = (Level)std::max(0, std::min(2, sharedProgress_.level));
		session_->progress = sharedProgress_;
		session_->level = defaultLevel_;
		return J::Obj().kv("ok", true).done();
	}

	std::string startEngines(const std::string &stockfishPath) {
		int oppElo, threads, hashMb;
		bool limitStrength;
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			enginePath_ = stockfishPath;
			oppElo = defaultOppElo_;
			limitStrength = defaultLimitStrength_;
			threads = defaultThreads_;
			hashMb = defaultHashMb_;
		}
		std::string err1, err2;
		bool ok1 = coachEng_.start(stockfishPath, threads, hashMb, err1);
		coachReadyFlag_.store(ok1);
		bool ok2 = oppEng_.start(stockfishPath, 1, std::min(hashMb, 64), err2);
		oppReadyFlag_.store(ok2);
		std::string nm = ok1 ? coachEng_.name() : (ok2 ? oppEng_.name() : "");
		if (ok2) {
			bool cfgOk = oppEng_.configureOpponentElo(oppElo, limitStrength);
			{
				std::lock_guard<std::mutex> clk(oppCfgMu_);
				if (cfgOk) {
					lastConfiguredOppElo_ = oppElo;
					lastConfiguredOppLimit_ = limitStrength;
				} else {
					lastConfiguredOppElo_ = -1;
				}
			}
			pendingOppElo_.store(-1);
		}
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			engineNameCache_ = nm;
			lastEngineError_ = ok1 ? (ok2 ? "" : err2) : err1;
		}
		return J::Obj()
		    .kv("ok", ok1 && ok2)
		    .kv("coachReady", ok1)
		    .kv("oppReady", ok2)
		    .kv("engineName", nm)
		    .kv("error", ok1 ? (ok2 ? "" : err2) : err1)
		    .done();
	}

	void stopEngines() {
		cancelActiveWork();
		coachReadyFlag_.store(false);
		oppReadyFlag_.store(false);
		coachEng_.stop();
		oppEng_.stop();
	}

	std::string engineStatusJson() {
		bool c = coachReadyFlag_.load();
		bool o = oppReadyFlag_.load();
		std::lock_guard<std::mutex> lk(stateMu_);
		return J::Obj()
		    .kv("coachReady", c)
		    .kv("oppReady", o)
		    .kv("engineName", engineNameCache_)
		    .kv("error", lastEngineError_)
		    .done();
	}

	std::string snapshotJson(const std::string &note = "") {
		std::lock_guard<std::mutex> lk(stateMu_);
		return snapshotLocked(note);
	}

	std::string exportGameJson() {
		std::lock_guard<std::mutex> lk(stateMu_);
		return exportGameLocked();
	}

	std::string newGameJson(const std::string &gameId, const std::string &title,
	                        bool playMode, int humanColor, int elo, bool assisted = false,
	                        bool excludedFromProgress = false) {
		bool wEngine = playMode && humanColor == BLACK;
		bool bEngine = playMode && humanColor == WHITE;
		return newGameWithControllersJson(
		    gameId, title, wEngine, bEngine, elo, elo,
		    defaultLimitStrength_, defaultLimitStrength_, assisted, excludedFromProgress);
	}

	std::string newGameWithControllersJson(const std::string &gameId, const std::string &title,
	                                       bool whiteIsEngine, bool blackIsEngine,
	                                       int whiteElo, int blackElo,
	                                       bool whiteLimitStrength, bool blackLimitStrength,
	                                       bool assisted = false, bool excludedFromProgress = false) {
		std::lock_guard<std::mutex> lk(stateMu_);
		int wElo = std::max(800, std::min(3190, whiteElo));
		int bElo = std::max(800, std::min(3190, blackElo));
		bool anyEngine = whiteIsEngine || blackIsEngine;
		bool isCvC = whiteIsEngine && blackIsEngine;
		bool singleHuman = (whiteIsEngine != blackIsEngine);
		int humanColor = whiteIsEngine ? BLACK : WHITE;
		if (anyEngine) defaultOppElo_ = whiteIsEngine && !blackIsEngine ? wElo : bElo;

		applyDefaultsToLocked(*session_);
		session_->oppElo = defaultOppElo_;
		session_->newGame(anyEngine ? Session::Mode::Play : Session::Mode::Free, humanColor);
		session_->configureControllers(whiteIsEngine, blackIsEngine, wElo, bElo, whiteLimitStrength, blackLimitStrength);

		auto sideName = [](bool isEng, int elo, bool lim, const char *humanLabel) -> std::string {
			if (!isEng) return humanLabel;
			return lim ? ("Stockfish " + std::to_string(elo)) : "Stockfish Max";
		};
		session_->tags["Event"] = isCvC ? "Computer vs Computer" : (singleHuman ? "Practice game vs Stockfish" : "Player vs Player");
		session_->tags["White"] = sideName(whiteIsEngine, wElo, whiteLimitStrength, singleHuman ? "You" : "White");
		session_->tags["Black"] = sideName(blackIsEngine, bElo, blackLimitStrength, singleHuman ? "You" : "Black");

		std::string defaultTitle = isCvC
		                               ? (sideName(true, wElo, whiteLimitStrength, "") + " vs " + sideName(true, bElo, blackLimitStrength, ""))
		                               : (singleHuman ? (humanColor == WHITE ? "White vs Stockfish" : "Black vs Stockfish") : "Player vs Player");
		meta_.gameId = gameId.empty() ? "game-default" : gameId;
		meta_.gameTitle = title.empty() ? defaultTitle : title;
		meta_.isVariation = false;
		meta_.branchPly = -1;
		meta_.assisted = assisted;
		meta_.excludedFromProgress = excludedFromProgress || isCvC || !singleHuman;
		meta_.resigned = false;
		bumpSessionLocked();
		if (anyEngine) {
			std::lock_guard<std::mutex> clk(oppCfgMu_);
			lastConfiguredOppElo_ = -1;
		}
		return snapshotLocked();
	}

	std::string configureControllersJson(bool whiteIsEngine, bool blackIsEngine,
	                                     int whiteElo, int blackElo,
	                                     bool whiteLimitStrength, bool blackLimitStrength) {
		std::lock_guard<std::mutex> lk(stateMu_);
		int wElo = std::max(800, std::min(3190, whiteElo));
		int bElo = std::max(800, std::min(3190, blackElo));
		session_->configureControllers(whiteIsEngine, blackIsEngine, wElo, bElo, whiteLimitStrength, blackLimitStrength);
		bool isCvC = whiteIsEngine && blackIsEngine;
		bool singleHuman = (whiteIsEngine != blackIsEngine);
		auto sideName = [](bool isEng, int elo, bool lim, const char *humanLabel) -> std::string {
			if (!isEng) return humanLabel;
			return lim ? ("Stockfish " + std::to_string(elo)) : "Stockfish Max";
		};
		session_->tags["White"] = sideName(whiteIsEngine, wElo, whiteLimitStrength, singleHuman ? "You" : "White");
		session_->tags["Black"] = sideName(blackIsEngine, bElo, blackLimitStrength, singleHuman ? "You" : "Black");
		session_->tags["Event"] = isCvC ? "Computer vs Computer" : (singleHuman ? "Practice game vs Stockfish" : "Player vs Player");
		session_->analyseAs = singleHuman ? (whiteIsEngine ? BLACK : WHITE) : -1;
		if (isCvC) meta_.excludedFromProgress = true;
		if (session_->pos.back().status() == Status::Ongoing && !isThreefoldRepetition(*session_)) {
			if (meta_.resigned) {
				meta_.resigned = false;
				session_->gameOver = false;
			}
			if (!session_->gameOver) {
				session_->result = "*";
			}
		}
		{
			std::lock_guard<std::mutex> clk(oppCfgMu_);
			lastConfiguredOppElo_ = -1;
		}
		cancelGen_.fetch_add(1);
		session_->bumpGeneration();
		return snapshotLocked();
	}

	std::string startFromPositionJson(const std::string &gameId, const std::string &title,
	                                  const std::string &fen, int humanColor, int elo,
	                                  bool assisted = false, bool excludedFromProgress = true) {
		std::lock_guard<std::mutex> lk(stateMu_);
		Position p;
		std::string fenErr;
		if (!readFen(fen, p, fenErr)) return J::errorJson("Invalid FEN: " + fenErr + ".");
		int clampedElo = std::max(800, std::min(3190, elo));
		defaultOppElo_ = clampedElo;
		applyDefaultsToLocked(*session_);
		session_->oppElo = clampedElo;
		session_->resetState(Session::Mode::Play, humanColor, p);
		session_->tags["Event"] = "Play from position";
		session_->tags["FEN"] = fen;
		session_->tags["White"] = humanColor == WHITE ? "You" : "Stockfish";
		session_->tags["Black"] = humanColor == BLACK ? "You" : "Stockfish";
		meta_.gameId = gameId.empty() ? "game-from-pos" : gameId;
		meta_.gameTitle = title.empty() ? "From position" : title;
		meta_.isVariation = false;
		meta_.branchPly = -1;
		meta_.assisted = assisted;
		meta_.excludedFromProgress = excludedFromProgress;
		meta_.resigned = false;
		checkTerminalStateLocked();
		bumpSessionLocked();
		pendingOppElo_.store(clampedElo);
		return snapshotLocked();
	}

	std::string restoreGameJson(
	    const std::string &gameId,
	    const std::string &title,
	    const std::string &modeStr,
	    int humanColor,
	    int analyseAs,
	    const std::string &startFen,
	    const std::vector<std::string> &uciMoves,
	    const std::string &resultStr,
	    bool resigned,
	    bool isVariation,
	    int branchPly,
	    bool assisted,
	    bool excludedFromProgress,
	    const std::string &whiteName,
	    const std::string &blackName,
	    const std::string &eventName,
	    int cursorPly = -1,
	    bool hasControllers = false,
	    bool whiteIsEngine = false,
	    bool blackIsEngine = false,
	    int whiteElo = 1400,
	    int blackElo = 1400,
	    bool whiteLimitStrength = true,
	    bool blackLimitStrength = true) {
		std::lock_guard<std::mutex> lk(stateMu_);
		Position startPos;
		if (!startFen.empty() && !startPos.setFen(startFen)) {
			return J::errorJson("Invalid start FEN in saved game.");
		}
		bool playMode = (modeStr == "play");
		applyDefaultsToLocked(*session_);
		session_->resetState(playMode ? Session::Mode::Play : Session::Mode::Free, humanColor, startPos);
		if (hasControllers) {
			session_->configureControllers(whiteIsEngine, blackIsEngine, whiteElo, blackElo, whiteLimitStrength, blackLimitStrength);
			playMode = whiteIsEngine || blackIsEngine;
		} else {
			session_->whiteIsEngine = playMode && humanColor == BLACK;
			session_->blackIsEngine = playMode && humanColor == WHITE;
			session_->whiteElo = session_->oppElo;
			session_->blackElo = session_->oppElo;
			session_->whiteLimitStrength = session_->limitStrength;
			session_->blackLimitStrength = session_->limitStrength;
		}
		session_->analyseAs = playMode ? -1 : analyseAs;
		if (!startFen.empty() && startFen != Position().fen()) {
			session_->tags["FEN"] = startFen;
		}
		session_->tags["White"] = whiteName.empty() ? (playMode ? (session_->whiteIsEngine ? "Stockfish" : "You") : "White") : whiteName;
		session_->tags["Black"] = blackName.empty() ? (playMode ? (session_->blackIsEngine ? "Stockfish" : "You") : "Black") : blackName;
		session_->tags["Event"] = eventName.empty() ? (playMode ? (session_->isCvC() ? "Computer vs Computer" : "Practice game vs Stockfish") : "Analysis") : eventName;

		for (const auto &u : uciMoves) {
			Move m;
			if (!findLegal(session_->pos.back(), u, m)) break;
			session_->pushMove(m);
		}
		session_->cursor = cursorPly >= 0
		                       ? std::max(0, std::min((int)session_->moves.size(), cursorPly))
		                       : (int)session_->moves.size();

		meta_.gameId = gameId.empty() ? "game-default" : gameId;
		meta_.gameTitle = title.empty() ? (playMode ? (session_->isCvC() ? "Computer vs Computer" : (humanColor == WHITE ? "White vs Stockfish" : "Black vs Stockfish")) : "Analysis") : title;
		meta_.isVariation = isVariation;
		meta_.branchPly = branchPly;
		meta_.assisted = assisted;
		meta_.excludedFromProgress = excludedFromProgress;
		meta_.resigned = resigned;

		if (resigned) {
			session_->gameOver = true;
			session_->result = (resultStr == "1-0" || resultStr == "0-1")
			                       ? resultStr
			                       : (humanColor == WHITE ? "0-1" : "1-0");
		} else if (resultStr == "1-0" || resultStr == "0-1" || resultStr == "1/2-1/2") {
			session_->gameOver = true;
			session_->result = resultStr;
		} else {
			checkTerminalStateLocked();
		}
		bumpSessionLocked();
		if (playMode) {
			std::lock_guard<std::mutex> clk(oppCfgMu_);
			lastConfiguredOppElo_ = -1;
		}
		return snapshotLocked();
	}

	std::string setGameMetaJson(const std::string &gameId, const std::string &title,
	                            bool assisted, bool excludedFromProgress) {
		std::lock_guard<std::mutex> lk(stateMu_);
		if (!gameId.empty()) meta_.gameId = gameId;
		if (!title.empty()) meta_.gameTitle = title;
		meta_.assisted = assisted;
		meta_.excludedFromProgress = excludedFromProgress;
		return snapshotLocked();
	}

	std::string setSettingsJson(int depth, int oppElo, bool liveCoaching, bool showArrows, bool explainTerms,
	                            int multiPv = 3, int searchTimeMs = 0, int oppMs = 450,
	                            int threads = 1, int hashMb = 32, bool limitStrength = true) {
		std::lock_guard<std::mutex> lk(stateMu_);
		defaultDepth_ = std::max(6, std::min(24, depth));
		defaultOppElo_ = std::max(800, std::min(3190, oppElo));
		defaultMultiPv_ = std::max(1, std::min(5, multiPv));
		defaultSearchTimeMs_ = searchTimeMs <= 0 ? 0 : std::max(100, std::min(15000, searchTimeMs));
		defaultOppMs_ = std::max(100, std::min(15000, oppMs));
		defaultThreads_ = std::max(1, std::min(4, threads));
		defaultHashMb_ = std::max(16, std::min(256, hashMb));
		defaultLimitStrength_ = limitStrength;
		defaultLiveCoaching_ = liveCoaching;
		defaultShowArrows_ = showArrows;
		defaultExplainTerms_ = explainTerms;
		applyDefaultsToLocked(*session_);
		pendingLimitStrength_.store(defaultLimitStrength_);
		pendingOppElo_.store(defaultOppElo_);
		return snapshotLocked();
	}

	std::string setLevelJson(int lvl) {
		std::lock_guard<std::mutex> lk(stateMu_);
		defaultLevel_ = (Level)std::max(0, std::min(2, lvl));
		session_->setLevel(defaultLevel_);
		sharedProgress_ = session_->progress;
		return snapshotLocked();
	}

	std::string legalMovesFromJson(int sq) {
		std::lock_guard<std::mutex> lk(stateMu_);
		auto ms = session_->legalMovesFrom(sq);
		return J::Obj().kv("ok", true).kvRaw("moves", serializeMovesArray(ms)).done();
	}

	std::string legalMovesForFenAndMovesJson(const std::string &startFen, const std::vector<std::string> &uciMoves) {
		Position p;
		if (!startFen.empty() && !p.setFen(startFen)) return J::errorJson("Invalid FEN");
		for (const auto &u : uciMoves) {
			Move m;
			if (!findLegal(p, u, m)) return J::errorJson("Illegal move in sequence: " + u);
			p = p.after(m);
		}
		auto ms = p.legal();
		return J::Obj()
		    .kv("ok", true)
		    .kv("fen", p.fen())
		    .kv("board", boardStrOf(p))
		    .kv("stm", p.stm)
		    .kv("inCheck", p.inCheck())
		    .kv("inCheckSq", kingInCheckSq(p))
		    .kvRaw("moves", serializeMovesArray(ms))
		    .done();
	}

	std::string applyUciMoveJson(const std::string &uci, bool user) {
		std::lock_guard<std::mutex> lk(stateMu_);
		Session &s = *session_;
		if (s.previewing) return J::errorJson("Finish line preview first.");

		if (user && s.hasEngineSide()) {
			if (s.gameOver) return J::errorJson("Game is already over.");
			if (s.cursor != (int)s.moves.size()) return J::errorJson("Go to the latest move to play.");
			int sideToMove = s.pos.back().stm;
			if (s.isSideEngine(sideToMove)) return J::errorJson("Not your turn.");
			Move checkM;
			if (!findLegal(s.pos.back(), uci, checkM)) return J::errorJson("Illegal move");
			int pc = s.pos.back().b[checkM.from];
			if (!pc || colorOf(pc) != sideToMove) return J::errorJson("Not your piece.");
		}

		bool atEnd = s.cursor == (int)s.moves.size();
		const Position &basePos = (user && !atEnd) ? s.pos[s.cursor] : s.pos.back();
		Move m;
		if (!findLegal(basePos, uci, m)) return J::errorJson("Illegal move");

		if (!s.applyMove(m, user)) return J::errorJson("Illegal move");
		checkTerminalStateLocked();
		return snapshotLocked();
	}

	std::string resignJson() {
		std::lock_guard<std::mutex> lk(stateMu_);
		if (!session_->hasEngineSide() || session_->isCvC() || session_->gameOver) {
			return J::errorJson("No active game to resign.");
		}
		int humanSide = session_->whiteIsEngine ? BLACK : WHITE;
		meta_.resigned = true;
		session_->gameOver = true;
		session_->result = humanSide == WHITE ? "0-1" : "1-0";
		session_->bumpGeneration();
		cancelGen_.fetch_add(1);
		return snapshotLocked();
	}

	std::string undoJson() {
		std::lock_guard<std::mutex> lk(stateMu_);
		bool changed = session_->undo();
		if (changed) meta_.resigned = false;
		checkTerminalStateLocked();
		cancelGen_.fetch_add(1);
		if (!changed && session_->tree.locked && !session_->inVariation()) {
			return snapshotLocked("Original game moves are protected.");
		}
		return snapshotLocked();
	}

	std::string goToJson(int ply) {
		std::lock_guard<std::mutex> lk(stateMu_);
		session_->goTo(ply);
		return snapshotLocked();
	}

	std::string goToNodeJson(int nodeId) {
		std::lock_guard<std::mutex> lk(stateMu_);
		session_->goToNode(nodeId);
		return snapshotLocked();
	}

	std::string returnToGameJson() {
		std::lock_guard<std::mutex> lk(stateMu_);
		session_->returnToGame();
		return snapshotLocked();
	}

	std::string deleteVariationJson() {
		std::lock_guard<std::mutex> lk(stateMu_);
		bool ok = session_->deleteVariation();
		cancelGen_.fetch_add(1);
		return snapshotLocked(ok ? "Variation deleted." : "");
	}

	std::string stepBackJson() {
		std::lock_guard<std::mutex> lk(stateMu_);
		session_->stepBack();
		return snapshotLocked();
	}

	std::string stepFwdJson() {
		std::lock_guard<std::mutex> lk(stateMu_);
		session_->stepFwd();
		return snapshotLocked();
	}

	std::string flipJson() {
		std::lock_guard<std::mutex> lk(stateMu_);
		session_->flipBoard();
		return snapshotLocked();
	}

	std::string toggleBestArrowJson() {
		std::lock_guard<std::mutex> lk(stateMu_);
		session_->showBestArrow = !session_->showBestArrow;
		return snapshotLocked();
	}

	std::string startPreviewJson(const std::string &kind, int ply, int altIndex, int startIdx = 0) {
		std::lock_guard<std::mutex> lk(stateMu_);
		if (kind == "best") session_->startPreviewBest(ply, startIdx);
		else if (kind == "played") session_->startPreviewPlayed(ply, startIdx);
		else if (kind == "alt") session_->startPreviewAlt(ply, altIndex, startIdx);
		return snapshotLocked();
	}

	std::string startPreviewLineJson(const std::string &fen, const std::vector<std::string> &ucis, int startIdx = 0) {
		std::lock_guard<std::mutex> lk(stateMu_);
		session_->startPreviewSequence(fen, ucis, startIdx);
		return snapshotLocked();
	}

	std::string stepPreviewJson(int delta) {
		std::lock_guard<std::mutex> lk(stateMu_);
		session_->stepPreview(delta);
		return snapshotLocked();
	}

	std::string endPreviewJson() {
		std::lock_guard<std::mutex> lk(stateMu_);
		session_->endPreview();
		return snapshotLocked();
	}

	void cancelActiveWork() {
		cancelGen_.fetch_add(1);
		std::lock_guard<std::mutex> lk(stateMu_);
		session_->bumpGeneration();
	}

	// ---- Safety net check (Task 19, engine-free!)
	// Units verified from board.hpp seeVal: {0, 1, 3, 3, 5, 9, 100} (pawns/points)
	// threatsAgainst.gain = see(Q, m) (pawns/points) or 1000 for mate.
	std::string checkSafetyNetJson(const std::string &prevFen, const std::string &userUci) {
		Position P;
		if (!P.setFen(prevFen)) return J::errorJson("Invalid FEN");
		Move m;
		if (!findLegal(P, userUci, m)) return J::errorJson("Illegal move");
		int userColor = P.stm;
		int capType = capturedType(P, m);
		int capVal = seeVal(capType);
		Position A = P.after(m);
		auto ts = threatsAgainst(A, userColor, 64);
		bool warn = false;
		for (const auto &t : ts) {
			if (t.kind == "mate") { warn = true; break; }
			if (t.kind == "win" && (t.gain - capVal) >= 2) { warn = true; break; }
			// explicitly ignore fork threats
		}
		return J::Obj().kv("ok", true).kv("warn", warn).done();
	}

	// ---- Spot the threat helper (Task 16, engine-free!)
	// Returns mate threats first; otherwise largest capture gain (ties all included).
	std::string getThreatsAgainstJson(const std::string &fen, int victimColor) {
		Position P;
		if (!P.setFen(fen)) return J::errorJson("Invalid FEN");
		int vc = (victimColor == WHITE || victimColor == BLACK) ? victimColor : P.stm;
		auto all = threatsAgainst(P, vc, 64);
		std::vector<Threat> mates, wins;
		int maxWinGain = 0;
		for (const auto &t : all) {
			if (t.kind == "mate") mates.push_back(t);
			else if (t.kind == "win") {
				if (t.gain > maxWinGain) maxWinGain = t.gain;
				wins.push_back(t);
			}
		}
		std::vector<Threat> chosen;
		std::string threatKind = "none";
		if (!mates.empty()) {
			chosen = mates;
			threatKind = "mate";
		} else if (maxWinGain > 0) {
			for (const auto &t : wins) {
				if (t.gain == maxWinGain) chosen.push_back(t);
			}
			threatKind = "win";
		}
		std::string arr = "[";
		for (size_t i = 0; i < chosen.size(); i++) {
			if (i) arr += ",";
			const auto &t = chosen[i];
			arr += J::Obj()
			           .kv("uci", t.m.uci())
			           .kv("from", t.m.from)
			           .kv("to", t.m.to)
			           .kv("kind", t.kind)
			           .kv("gain", t.gain)
			           .kv("san", t.san)
			           .kv("text", t.text)
			           .done();
		}
		arr += "]";
		return J::Obj()
		    .kv("ok", true)
		    .kv("kind", threatKind)
		    .kv("victimColor", vc)
		    .kv("maxGain", threatKind == "mate" ? 1000 : maxWinGain)
		    .kvRaw("threats", arr)
		    .done();
	}

	// ---- engine-backed operations (must be called on cc-coach / cc-opponent threads!)
	std::string requestOpponentMoveJson(int sessionId) {
		int gen, ms, cancelSnap, sideElo;
		bool sideLimit;
		std::string fen;
		size_t moveCount;
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			if (sessionId > 0 && meta_.sessionId != sessionId) {
				return J::Obj().kv("ok", false).kv("cancelled", true).done();
			}
			Session &s = *session_;
			if (!s.isEngineTurn()) {
				return J::Obj().kv("ok", false).kv("skipped", true).done();
			}
			int stm = s.pos.back().stm;
			gen = s.generation.load();
			cancelSnap = cancelGen_.load();
			ms = s.oppMs;
			sideElo = s.eloForSide(stm);
			sideLimit = s.limitStrengthForSide(stm);
			fen = s.pos.back().fen();
			moveCount = s.moves.size();
		}
		pendingOppElo_.store(-1);
		bool needCfg = false;
		{
			std::lock_guard<std::mutex> clk(oppCfgMu_);
			if (lastConfiguredOppElo_ != sideElo || lastConfiguredOppLimit_ != sideLimit) {
				needCfg = true;
			}
		}
		if (needCfg) {
			bool cfgOk = oppEng_.configureSideStrength(sideElo, sideLimit);
			std::lock_guard<std::mutex> clk(oppCfgMu_);
			if (cfgOk) {
				lastConfiguredOppElo_ = sideElo;
				lastConfiguredOppLimit_ = sideLimit;
			} else {
				lastConfiguredOppElo_ = -1;
			}
		}
		try {
			Position P;
			P.setFen(fen);
			Analysis a = oppEng_.analyseCached(P, 12, 1, ms);
			if (a.best.empty()) return J::Obj().kv("ok", false).kv("cancelled", true).done();
			std::lock_guard<std::mutex> lk(stateMu_);
			if (!isSessionValid(sessionId, cancelSnap, gen) || session_->moves.size() != moveCount) {
				return J::Obj().kv("ok", false).kv("cancelled", true).done();
			}
			if (!session_->applyUciMove(a.best, false)) {
				return J::errorJson("Engine produced invalid move: " + a.best);
			}
			checkTerminalStateLocked();
			return snapshotLocked();
		} catch (const std::exception &e) {
			return J::errorJson(e.what());
		}
	}

	std::string reviewPlyJson(int sessionId, int ply) {
		int gen, dp, cancelSnap;
		Position P, A;
		Move m;
		bool you;
		Level lv;
		ReviewCtx ctx;
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			if (sessionId > 0 && meta_.sessionId != sessionId) {
				return J::Obj().kv("ok", false).kv("cancelled", true).done();
			}
			Session &s = *session_;
			if (ply < 0 || ply >= (int)s.moves.size()) return J::errorJson("Ply out of range");
			gen = s.generation.load();
			cancelSnap = cancelGen_.load();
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
				if (ply - 1 < (int)s.has.size() && s.has[ply - 1]) {
					const auto &prev = s.reviews[ply - 1];
					ctx.prevDropKnown = true;
					ctx.prevDrop = prev.drop;
					ctx.prevNewForcedMate = prev.newForcedMate;
					ctx.wpBeforeOppError = 100.0 - prev.wpBest;
				}
			}
			if (ply >= 2) {
				setPrevOffered(ctx, s.pos[ply - 1], s.pos[ply].stm);
			}
		}
		int stMs = 0, mpvCfg = 3;
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			stMs = session_->searchTimeMs;
			mpvCfg = session_->multiPv;
		}
		if (pendingCoachClear_.exchange(false)) coachEng_.clearCache();
		try {
			AnalyseFn an = [this, stMs](const Position &p, int d, int mpv) { return coachEng_.analyseCached(p, d, mpv, stMs); };
			TrickyCheckFn trickyFn = makeTrickyChecker(sessionId, cancelSnap, gen);
			Review r = reviewOne(P, m, an, dp, you ? Voice::youV(lv) : Voice::side(P.stm, lv), ctx, mpvCfg, trickyFn, 14);
			r.ply = ply;
			Score bw = whitePov(r.sBest, P.stm);
			Score aw = whitePov(r.sPlayed, P.stm);
			std::lock_guard<std::mutex> lk(stateMu_);
			if (!isSessionValid(sessionId, cancelSnap, gen)) {
				return J::Obj().kv("ok", false).kv("cancelled", true).done();
			}
			session_->applySingleReview(ply, m, r, bw, aw);
			return snapshotLocked();
		} catch (const std::exception &e) {
			return J::errorJson(e.what());
		}
	}

	std::string runFullReviewJson(int sessionId, const std::function<void(int, int)> &onProgress = nullptr) {
		int gen, dp, cancelSnap;
		std::vector<Position> ps;
		std::vector<Move> mv;
		std::vector<char> youv;
		Level lv;
		bool excluded = false;
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			if (sessionId > 0 && meta_.sessionId != sessionId) {
				return J::Obj().kv("ok", false).kv("cancelled", true).done();
			}
			Session &s = *session_;
			if (s.moves.empty()) return J::errorJson("Nothing to review yet.");
			gen = s.generation.load();
			cancelSnap = cancelGen_.load();
			dp = s.depth;
			ps = s.pos;
			mv = s.moves;
			lv = s.level;
			excluded = meta_.excludedFromProgress || meta_.assisted;
			int side = s.mySide();
			for (size_t i = 0; i < mv.size(); i++) youv.push_back(ps[i].stm == side ? 1 : 0);
		}
		int stMs = 0, mpvCfg = 3;
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			stMs = session_->searchTimeMs;
			mpvCfg = session_->multiPv;
		}
		if (pendingCoachClear_.exchange(false)) coachEng_.clearCache();
		try {
			AnalyseFn an = [this, stMs](const Position &p, int d, int mpv) { return coachEng_.analyseCached(p, d, mpv, stMs); };
			TrickyCheckFn trickyFn = makeTrickyChecker(sessionId, cancelSnap, gen);
			GameReview gr = reviewGame(
			    ps, mv, an, dp,
			    [&](size_t i) { return youv[i] ? Voice::youV(lv) : Voice::side(ps[i].stm, lv); },
			    [&](size_t i, size_t total) { if (onProgress) onProgress((int)i, (int)total); },
			    [&] {
				    if (sessionId > 0 && activeSessionId_.load() != sessionId) return true;
				    if (cancelGen_.load() != cancelSnap) return true;
				    return false;
			    },
			    mpvCfg, trickyFn, 18);
			if (gr.reviews.size() != mv.size()) {
				return J::Obj().kv("ok", false).kv("cancelled", true).done();
			}
			std::lock_guard<std::mutex> lk(stateMu_);
			if (!isSessionValid(sessionId, cancelSnap, gen)) {
				return J::Obj().kv("ok", false).kv("cancelled", true).done();
			}
			Session &s = *session_;
			// Task 17 & 19: Restore earlier progress for excluded/assisted games
			if (excluded) {
				Progress savedProg = sharedProgress_;
				s.applyGameReview(mv, gr);
				s.progress = savedProg;
				sharedProgress_ = savedProg;
				if (!sharedProgress_.path.empty()) sharedProgress_.save();
			} else {
				s.applyGameReview(mv, gr);
				sharedProgress_ = s.progress;
			}
			// Task 7: When a review finishes, go to the start position
			s.goTo(0);
			return snapshotLocked();
		} catch (const std::exception &e) {
			return J::errorJson(e.what());
		}
	}

	std::string getHintJson(int sessionId) {
		Position P;
		int dp, gen, cancelSnap;
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			if (sessionId > 0 && meta_.sessionId != sessionId) {
				return J::Obj().kv("ok", false).kv("cancelled", true).done();
			}
			Session &s = *session_;
			if (s.previewing) s.endPreview();
			P = s.currentPosition();
			dp = s.depth;
			gen = s.generation.load();
			cancelSnap = cancelGen_.load();
		}
		if (P.legal().empty()) return J::errorJson("No legal moves.");
		int stMs = 0;
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			stMs = session_->searchTimeMs;
		}
		if (pendingCoachClear_.exchange(false)) coachEng_.clearCache();
		try {
			Analysis a = coachEng_.analyseCached(P, dp, 1, stMs);
			std::lock_guard<std::mutex> lk(stateMu_);
			if (!isSessionValid(sessionId, cancelSnap, gen)) {
				return J::Obj().kv("ok", false).kv("cancelled", true).done();
			}
			HintResult hr = session_->buildHintFromAnalysis(P, a);
			std::string arrowsJson = "[";
			for (size_t i = 0; i < hr.arrows.size(); i++) {
				if (i) arrowsJson += ",";
				arrowsJson += J::Obj().kv("from", hr.arrows[i].from).kv("to", hr.arrows[i].to).kv("color", hr.arrows[i].color).kv("kind", hr.arrows[i].kind).done();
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
			    .kvRaw("snapshot", snapshotLocked())
			    .done();
		} catch (const std::exception &e) {
			return J::errorJson(e.what());
		}
	}

	std::string analyzePositionJson(int sessionId) {
		Position P;
		int dp, gen, cancelSnap;
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			if (sessionId > 0 && meta_.sessionId != sessionId) {
				return J::Obj().kv("ok", false).kv("cancelled", true).done();
			}
			Session &s = *session_;
			if (s.previewing) s.endPreview();
			P = s.currentPosition();
			dp = s.depth;
			gen = s.generation.load();
			cancelSnap = cancelGen_.load();
		}
		int stMs = 0, mpvCfg = 3;
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			stMs = session_->searchTimeMs;
			mpvCfg = session_->multiPv;
		}
		if (pendingCoachClear_.exchange(false)) coachEng_.clearCache();
		try {
			Analysis a = coachEng_.analyseCached(P, dp, mpvCfg, stMs);
			std::lock_guard<std::mutex> lk(stateMu_);
			if (!isSessionValid(sessionId, cancelSnap, gen)) {
				return J::Obj().kv("ok", false).kv("cancelled", true).done();
			}
			PosAnalysisResult pr = session_->buildPositionAnalysis(P, a);
			std::string linesJson = "[";
			for (size_t i = 0; i < pr.lines.size(); i++) {
				if (i) linesJson += ",";
				const auto &ln = pr.lines[i];
				linesJson += J::Obj()
				                 .kv("san", ln.san)
				                 .kv("uci", ln.uci)
				                 .kv("evalText", ln.evalText)
				                 .kv("pvText", ln.pvText)
				                 .kv("idea", ln.idea)
				                 .kv("pvUcis", ln.pv)
				                 .done();
			}
			linesJson += "]";
			return J::Obj()
			    .kv("ok", true)
			    .kv("fen", P.fen())
			    .kv("evalText", pr.evalText)
			    .kv("words", pr.words)
			    .kv("sideToMove", pr.sideToMove)
			    .kv("pressureWhite", pr.pressureWhite)
			    .kv("pressureBlack", pr.pressureBlack)
			    .kvRaw("lines", linesJson)
			    .kvRaw("snapshot", snapshotLocked())
			    .done();
		} catch (const std::exception &e) {
			return J::errorJson(e.what());
		}
	}

	std::string getThreatsJson() {
		if (!coachReadyFlag_.load()) {
			std::lock_guard<std::mutex> lk(stateMu_);
			return J::Obj()
			    .kv("ok", true)
			    .kv("html", "<p>Stockfish is not running yet, so I cannot calculate threats.</p>")
			    .kvRaw("snapshot", snapshotLocked())
			    .done();
		}
		Position P;
		Level lv;
		int dp = 12, stMs = 0, mpvCfg = 3, sid = 0, gen = 0, cancelSnap = 0;
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			if (session_->previewing) session_->endPreview();
			P = session_->currentPosition();
			lv = session_->level;
			dp = session_->depth;
			stMs = session_->searchTimeMs;
			mpvCfg = session_->multiPv;
			sid = meta_.sessionId;
			gen = session_->generation.load();
			cancelSnap = cancelGen_.load();
		}
		if (pendingCoachClear_.exchange(false)) coachEng_.clearCache();
		try {
			Analysis cur = coachEng_.analyseCached(P, dp, std::min(mpvCfg, 3), stMs);
			if (!isSessionValid(sid, cancelSnap, gen)) {
				return J::Obj().kv("ok", false).kv("cancelled", true).done();
			}
			Analysis nullAn;
			bool hasNull = false;
			Position nullPos;
			if (makeNullMove(P, nullPos)) {
				int threatDepth = dp;
				int threatMs = stMs > 0 ? std::max(150, stMs) : 0;
				nullAn = coachEng_.analyseCached(nullPos, threatDepth, std::min(mpvCfg, 3), threatMs);
				hasNull = true;
			}
			AskAnswer ans = answerThreatsEngine(P, cur, nullAn, hasNull, lv);
			std::lock_guard<std::mutex> lk(stateMu_);
			if (!isSessionValid(sid, cancelSnap, gen)) {
				return J::Obj().kv("ok", false).kv("cancelled", true).done();
			}
			session_->applyThreatArrowsFromAnalysis(P, cur, nullAn, hasNull);
			return J::Obj()
			    .kv("ok", true)
			    .kv("html", ans.html)
			    .kvRaw("snapshot", snapshotLocked())
			    .done();
		} catch (const std::exception &e) {
			return J::errorJson(e.what());
		}
	}

	std::string getSummaryJson() {
		std::lock_guard<std::mutex> lk(stateMu_);
		GameSummary gs = session_->buildSummary();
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
			std::vector<int> counts(sd.counts, sd.counts + 12);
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
	std::string validateImportJson(const std::string &text) {
		Import imp = parseImport(text);
		std::string kind = "none";
		if (imp.kind == Import::Fen) kind = "fen";
		else if (imp.kind == Import::Pgn) kind = "pgn";
		return J::Obj()
		    .kv("ok", true)
		    .kv("valid", imp.kind != Import::None)
		    .kv("kind", kind)
		    .kv("summary", imp.summary)
		    .kv("error", imp.error)
		    .done();
	}

	std::string loadPgnJson(const std::string &gameId, const std::string &title, const std::string &text, int asSide) {
		std::string err;
		std::lock_guard<std::mutex> lk(stateMu_);
		auto tmp = std::make_unique<Session>();
		applyDefaultsToLocked(*tmp);
		if (!tmp->loadPgnText(text, asSide, err)) return J::errorJson(err);
		session_ = std::move(tmp);
		meta_.gameId = gameId.empty() ? "game-pgn" : gameId;
		std::string w = session_->tags.count("White") ? session_->tags["White"] : "";
		std::string b = session_->tags.count("Black") ? session_->tags["Black"] : "";
		std::string derived = (!w.empty() && !b.empty() && w != "?" && b != "?") ? (w + " vs " + b) : "Imported PGN";
		meta_.gameTitle = title.empty() ? derived : title;
		meta_.isVariation = false;
		meta_.branchPly = -1;
		meta_.assisted = false;
		meta_.excludedFromProgress = false;
		meta_.resigned = false;
		checkTerminalStateLocked();
		bumpSessionLocked();
		return snapshotLocked();
	}

	std::string loadFenJson(const std::string &gameId, const std::string &title, const std::string &fen) {
		std::string err;
		std::lock_guard<std::mutex> lk(stateMu_);
		auto tmp = std::make_unique<Session>();
		applyDefaultsToLocked(*tmp);
		if (!tmp->loadFenText(fen, err)) return J::errorJson(err);
		session_ = std::move(tmp);
		meta_.gameId = gameId.empty() ? "game-fen" : gameId;
		meta_.gameTitle = title.empty() ? "Custom position" : title;
		meta_.isVariation = false;
		meta_.branchPly = -1;
		meta_.assisted = false;
		meta_.excludedFromProgress = false;
		meta_.resigned = false;
		checkTerminalStateLocked();
		bumpSessionLocked();
		return snapshotLocked();
	}

	std::string exportPgnJson(bool annotated) {
		std::lock_guard<std::mutex> lk(stateMu_);
		if (!annotated) return J::Obj().kv("ok", true).kv("pgn", session_->exportPgnString()).done();
		std::string err;
		std::string pgn = session_->exportAnnotatedPgnString(err);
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
		syncProgressToSessionLocked();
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
		const Puzzle *p = pickPuzzle(theme, sharedProgress_.puzzleRating, solved, puzzleSessionFails_, session_->rng);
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
		auto list = session_->mistakePuzzles();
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
		syncProgressToSessionLocked();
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
		auto qs = makeQuiz(kind, std::max(1, std::min(15, count)), (int)session_->level, session_->rng);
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
		syncProgressToSessionLocked();
		return J::Obj().kv("ok", true).done();
	}

	// ---- Ask the Coach (all position, threat, tactic, suggestion & Q&A grounded in Stockfish)
	std::string askCoachJson(int sessionId, const std::string &question) {
		Position P, prevP;
		Move playedMv;
		bool hasPlayed = false;
		int playedPly = -1;
		bool playedYou = true;
		ReviewCtx prevCtx;
		Level lv;
		std::string lastOp;
		Review selCopy;
		bool hasSel = false;
		int dp = 12, stMs = 0, mpvCfg = 3, gen = 0, cancelSnap = 0;
		Progress progCopy;
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			Session &s = *session_;
			gen = s.generation.load();
			cancelSnap = cancelGen_.load();
			P = s.currentPosition();
			lv = s.level;
			lastOp = s.lastRecognizedOpening();
			progCopy = sharedProgress_;
			dp = s.depth;
			stMs = s.searchTimeMs;
			mpvCfg = s.multiPv;
			int rp = s.cursor - 1;
			if (rp >= 0 && rp < (int)s.moves.size()) {
				hasPlayed = true;
				playedPly = rp;
				prevP = s.pos[rp];
				playedMv = s.moves[rp];
				playedYou = (prevP.stm == s.mySide());
				if (rp > 0) {
					prevCtx.hasPrev = true;
					prevCtx.prev = s.moves[rp - 1];
					prevCtx.prevWasCapture = capturedType(s.pos[rp - 1], s.moves[rp - 1]) != 0;
					if (rp - 1 < (int)s.has.size() && s.has[rp - 1]) {
						const auto &prev = s.reviews[rp - 1];
						prevCtx.prevDropKnown = true;
						prevCtx.prevDrop = prev.drop;
						prevCtx.prevNewForcedMate = prev.newForcedMate;
						prevCtx.wpBeforeOppError = 100.0 - prev.wpBest;
					}
				}
				if (rp >= 2) {
					setPrevOffered(prevCtx, s.pos[rp - 1], s.pos[rp].stm);
				}
			}
			if (rp >= 0 && rp < (int)s.has.size() && s.has[rp]) {
				selCopy = s.reviews[rp];
				hasSel = true;
			}
		}
		AskParse q = parseQuestion(question, P);
		// Prevent symmetric played moves (e.g. "Explain move 10. O-O") from being parsed as the opponent's move in P.
		{
			std::string ql = lower(question);
			bool explicitPlayed = ql.rfind("explain move ", 0) == 0 ||
			                      ql.find("my last move") != std::string::npos ||
			                      ql.find("last move") != std::string::npos ||
			                      ql.find("why wasn't it best") != std::string::npos;
			if (hasPlayed && explicitPlayed) {
				q.intent = Intent::WhyMove;
				q.hasMove = false;
			}
		}
		AskCtx ctx{P, lv, &progCopy, lastOp};
		AskAnswer ans;
		bool updatedSnap = false;
		if (q.intent == Intent::WhyMove && hasSel && !q.hasMove) {
			ans = answerWhyReview(selCopy, lv);
			std::lock_guard<std::mutex> lk(stateMu_);
			if (isSessionValid(sessionId, cancelSnap, gen) && !selCopy.isBest && !selCopy.best.null()) {
				session_->extraArrows.clear();
				session_->extraArrows.push_back({selCopy.m.from, selCopy.m.to, "#c0392b", "mistake"});
				session_->extraArrows.push_back({selCopy.best.from, selCopy.best.to, "#2f9e44", "suggestion"});
				updatedSnap = true;
			}
		} else if (!q.needsEngine()) {
			ans = answerStatic(q, ctx);
			if (ans.html.empty()) {
				ans.title = "Stockfish Coach";
				ans.summary = "Ask about the best move, threats, tactics, plans, or any candidate move.";
				ans.followUps = {"What should I play here?", "What's the threat?", "Best plan here?", "Help"};
				ans.html = unknownHtml();
			}
		} else {
			if (!coachReadyFlag_.load()) {
				ans.title = "Engine loading";
				ans.summary = "Stockfish is not running yet, so live evaluation is temporarily unavailable. Wait for Stockfish to finish loading or tap Retry.";
				ans.html = "<p>Stockfish is not running yet, so I cannot evaluate this position or answer position-specific questions. Wait for Stockfish to finish loading or tap Retry.</p>";
			} else {
				try {
					if (pendingCoachClear_.exchange(false)) coachEng_.clearCache();
					AnalyseFn fn = [this, stMs](const Position &p, int d, int mpv) { return coachEng_.analyseCached(p, d, mpv, stMs); };
					TrickyCheckFn trickyFn = makeTrickyChecker(sessionId, cancelSnap, gen);

					if (q.intent == Intent::Threats) {
						Analysis cur = coachEng_.analyseCached(P, dp, std::min(mpvCfg, 3), stMs);
						if (!isSessionValid(sessionId, cancelSnap, gen)) {
							return J::Obj().kv("ok", false).kv("cancelled", true).done();
						}
						Analysis nullAn;
						bool hasNull = false;
						Position nullPos;
						if (makeNullMove(P, nullPos)) {
							int threatDepth = dp;
							int threatMs = stMs > 0 ? std::max(150, stMs) : 0;
							nullAn = coachEng_.analyseCached(nullPos, threatDepth, std::min(mpvCfg, 3), threatMs);
							hasNull = true;
						}
						if (!isSessionValid(sessionId, cancelSnap, gen)) {
							return J::Obj().kv("ok", false).kv("cancelled", true).done();
						}
						ans = answerThreatsEngine(P, cur, nullAn, hasNull, lv);
						std::lock_guard<std::mutex> lk(stateMu_);
						if (isSessionValid(sessionId, cancelSnap, gen)) {
							session_->applyThreatArrowsFromAnalysis(P, cur, nullAn, hasNull);
							updatedSnap = true;
						}
					} else if (q.intent == Intent::Candidate && q.hasMove) {
						Analysis before = coachEng_.analyseCached(P, dp, mpvCfg, stMs);
						if (!isSessionValid(sessionId, cancelSnap, gen)) {
							return J::Obj().kv("ok", false).kv("cancelled", true).done();
						}
						Review r = reviewOne(P, q.move, fn, dp, Voice::youV(lv), ReviewCtx{}, mpvCfg, trickyFn, 14);
						if (!isSessionValid(sessionId, cancelSnap, gen)) {
							return J::Obj().kv("ok", false).kv("cancelled", true).done();
						}
						ans = answerCandidate(P, r, before, lv);
						std::lock_guard<std::mutex> lk(stateMu_);
						if (isSessionValid(sessionId, cancelSnap, gen)) {
							session_->extraArrows.clear();
							if (!r.isBest && !r.best.null()) {
								session_->extraArrows.push_back({r.best.from, r.best.to, "#2f9e44", "suggestion"});
								session_->extraArrows.push_back({r.m.from, r.m.to, isBadCls(r.cls) ? "#c0392b" : "#2d6cdf", isBadCls(r.cls) ? "mistake" : "preview"});
							} else {
								session_->extraArrows.push_back({r.m.from, r.m.to, "#2f9e44", "suggestion"});
							}
							updatedSnap = true;
						}
					} else if (q.intent == Intent::WhyMove && q.hasMove) {
						Analysis before = coachEng_.analyseCached(P, dp, mpvCfg, stMs);
						if (!isSessionValid(sessionId, cancelSnap, gen)) {
							return J::Obj().kv("ok", false).kv("cancelled", true).done();
						}
						Review r = reviewOne(P, q.move, fn, dp, Voice::youV(lv), ReviewCtx{}, mpvCfg, trickyFn, 14);
						if (!isSessionValid(sessionId, cancelSnap, gen)) {
							return J::Obj().kv("ok", false).kv("cancelled", true).done();
						}
						ans = answerCandidate(P, r, before, lv);
						std::lock_guard<std::mutex> lk(stateMu_);
						if (isSessionValid(sessionId, cancelSnap, gen)) {
							session_->extraArrows.clear();
							session_->extraArrows.push_back({r.m.from, r.m.to, isBadCls(r.cls) ? "#c0392b" : "#2f9e44", isBadCls(r.cls) ? "mistake" : "suggestion"});
							if (!r.isBest && !r.best.null()) session_->extraArrows.push_back({r.best.from, r.best.to, "#2f9e44", "suggestion"});
							updatedSnap = true;
						}
					} else if (q.intent == Intent::WhyMove && !q.hasMove && hasPlayed) {
						Review r = reviewOne(prevP, playedMv, fn, dp, playedYou ? Voice::youV(lv) : Voice::side(prevP.stm, lv), prevCtx, mpvCfg, trickyFn, 14);
						r.ply = playedPly;
						Score bw = whitePov(r.sBest, prevP.stm);
						Score aw = whitePov(r.sPlayed, prevP.stm);
						if (!isSessionValid(sessionId, cancelSnap, gen)) {
							return J::Obj().kv("ok", false).kv("cancelled", true).done();
						}
						ans = answerWhyReview(r, lv);
						std::lock_guard<std::mutex> lk(stateMu_);
						if (isSessionValid(sessionId, cancelSnap, gen)) {
							session_->applySingleReview(playedPly, playedMv, r, bw, aw);
							updatedSnap = true;
						}
					} else {
						Analysis a = coachEng_.analyseCached(P, dp, mpvCfg, stMs);
						if (!isSessionValid(sessionId, cancelSnap, gen)) {
							return J::Obj().kv("ok", false).kv("cancelled", true).done();
						}
						if (q.intent == Intent::BestMove) {
							ans = answerBest(P, a, lv);
						} else if (q.intent == Intent::Alternatives) {
							ans = answerAlternatives(P, a, lv);
						} else if (q.intent == Intent::Evaluate) {
							ans = answerEvaluate(P, a, lv);
						} else if (q.intent == Intent::Plan) {
							ans = answerPlan(P, a, lv);
						} else if (q.intent == Intent::Tactics) {
							ans = answerTacticsEngine(P, a, lv);
						} else if (q.intent == Intent::Opening) {
							ans = answerOpeningEngine(P, a, lastOp, lv);
						} else {
							ans = answerUnknownEngine(P, a, lv);
						}
						if (!ans.arrows.empty()) {
							std::lock_guard<std::mutex> lk(stateMu_);
							if (isSessionValid(sessionId, cancelSnap, gen)) {
								session_->setExtraArrowsFromUcis(P, ans.arrows, "suggestion");
								updatedSnap = true;
							}
						}
					}
				} catch (const std::exception &e) {
					ans.title = "Engine error";
					ans.summary = e.what();
					ans.html = std::string("<p>Stockfish error: ") + e.what() + "</p>";
				}
			}
		}
		std::string snapRaw;
		if (updatedSnap) {
			std::lock_guard<std::mutex> lk(stateMu_);
			snapRaw = snapshotLocked();
		}
		std::string sectionsJson = "[";
		for (size_t i = 0; i < ans.sections.size(); i++) {
			if (i) sectionsJson += ",";
			sectionsJson += J::Obj().kv("heading", ans.sections[i].heading).kv("items", ans.sections[i].items).done();
		}
		sectionsJson += "]";

		std::string altsJson = "[";
		for (size_t i = 0; i < ans.alts.size(); i++) {
			if (i) altsJson += ",";
			const auto &al = ans.alts[i];
			altsJson += J::Obj()
			                .kv("rank", al.rank)
			                .kv("isPlayed", al.isPlayed)
			                .kv("san", al.san)
			                .kv("eval", al.eval)
			                .kv("idea", al.idea)
			                .kv("line", al.line)
			                .kv("previewFen", al.previewFen)
			                .kv("pvUcis", al.pvUcis)
			                .done();
		}
		altsJson += "]";

		auto obj = J::Obj()
		               .kv("ok", true)
		               .kv("html", ans.html)
		               .kv("action", ans.action)
		               .kv("arg", ans.arg)
		               .kv("arrows", ans.arrows)
		               .kv("title", ans.title)
		               .kv("badgeColor", ans.badgeColor)
		               .kv("evalTag", ans.evalTag)
		               .kv("evalBefore", ans.evalBefore)
		               .kv("evalAfter", ans.evalAfter)
		               .kv("evalBeforePlain", ans.evalBeforePlain)
		               .kv("evalAfterPlain", ans.evalAfterPlain)
		               .kv("wpBefore", ans.wpBefore)
		               .kv("wpAfter", ans.wpAfter)
		               .kv("summary", ans.summary)
		               .kvRaw("sections", sectionsJson)
		               .kvRaw("alts", altsJson)
		               .kvRaw("steps", serializePvSteps(ans.steps))
		               .kv("previewFen", ans.previewFen)
		               .kv("previewUcis", ans.previewUcis)
		               .kv("followUps", ans.followUps);
		if (!snapRaw.empty()) obj.kvRaw("snapshot", snapRaw);
		return obj.done();
	}

	bool askNeedsEngine(const std::string &question) {
		Position P;
		bool hasSel = false;
		bool hasPlayed = false;
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			P = session_->currentPosition();
			int rp = session_->cursor - 1;
			hasPlayed = (rp >= 0 && rp < (int)session_->moves.size());
			hasSel = (rp >= 0 && rp < (int)session_->has.size() && session_->has[rp]);
		}
		AskParse q = parseQuestion(question, P);
		std::string ql = lower(question);
		bool explicitPlayed = ql.rfind("explain move ", 0) == 0 ||
		                      ql.find("my last move") != std::string::npos ||
		                      ql.find("last move") != std::string::npos ||
		                      ql.find("why wasn't it best") != std::string::npos;
		if (hasPlayed && explicitPlayed) {
			q.intent = Intent::WhyMove;
			q.hasMove = false;
		}
		if (q.intent == Intent::WhyMove && hasSel && !q.hasMove) return false;
		if (q.intent == Intent::WhyMove && !hasPlayed && !q.hasMove) return true;
		return q.needsEngine();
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

// bridge_snapshot.hpp - snapshot, review, and PV serialization helpers for BridgeCore.
#pragma once
#include <algorithm>
#include <cmath>
#include <map>
#include <string>
#include <vector>

#include "../json_util.hpp"
#include <chesscoach/session/session.hpp>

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


} // namespace ch::bridge

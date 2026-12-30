// bridge_review.hpp - BridgeCore safety net, threats, opponent move, review, hint, analysis & summary.
#pragma once
#include "bridge_core_base.hpp"

namespace ch::bridge {

// ---- Safety net check (Task 19, engine-free!)
// Units verified from board.hpp seeVal: {0, 1, 3, 3, 5, 9, 100} (pawns/points)
// threatsAgainst.gain = see(Q, m) (pawns/points) or 1000 for mate.
inline std::string BridgeCore::checkSafetyNetJson(const std::string &prevFen, const std::string &userUci) {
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
inline std::string BridgeCore::getThreatsAgainstJson(const std::string &fen, int victimColor) {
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
inline std::string BridgeCore::requestOpponentMoveJson(int sessionId) {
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

inline std::string BridgeCore::reviewPlyJson(int sessionId, int ply) {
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

inline std::string BridgeCore::runFullReviewJson(int sessionId, const std::function<void(int, int)> &onProgress) {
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

inline std::string BridgeCore::getHintJson(int sessionId) {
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

inline std::string BridgeCore::analyzePositionJson(int sessionId) {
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

inline std::string BridgeCore::getThreatsJson() {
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

inline std::string BridgeCore::getReviewAtJson(int ply) {
	std::lock_guard<std::mutex> lk(stateMu_);
	const Session &s = *session_;
	if (ply < 0 || ply >= (int)s.reviews.size() || ply >= (int)s.has.size() || !s.has[ply]) {
		return "null";
	}
	return serializeReview(s.reviews[ply], ply, s.explainTerms && s.level != Level::Advanced);
}

inline std::string BridgeCore::getSummaryJson() {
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


} // namespace ch::bridge

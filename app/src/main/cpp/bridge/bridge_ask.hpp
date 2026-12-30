// bridge_ask.hpp - BridgeCore Ask the Coach Q&A endpoint grounded in live Stockfish analysis.
#pragma once
#include "bridge_core_base.hpp"

namespace ch::bridge {

// ---- Ask the Coach (all position, threat, tactic, suggestion & Q&A grounded in Stockfish)
inline std::string BridgeCore::askCoachJson(int sessionId, const std::string &question) {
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

inline bool BridgeCore::askNeedsEngine(const std::string &question) {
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


} // namespace ch::bridge

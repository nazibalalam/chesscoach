// bridge_openings.hpp - BridgeCore endpoints for the pure C++17 Opening Trainer.
// Exposes ECO book branching, surprise sparring replies, real-line trap drills,
// move quizzes, concept checks, instant blunder checks, progress persistence,
// and opt-in Stockfish punish-line analysis (cancellable on coach lane).
#pragma once
#include "bridge_core_base.hpp"

#include <chesscoach/learning/openings.hpp>

namespace ch::bridge {

namespace {

inline std::string serializeResolvedMove(const ResolvedMove &m) {
	return J::Obj()
	    .kv("san", m.san)
	    .kv("uci", m.uci)
	    .kv("from", m.from)
	    .kv("to", m.to)
	    .kv("promo", m.promo)
	    .done();
}

inline std::string serializeBookBranch(const BookBranchInfo &b) {
	return J::Obj()
	    .kv("san", b.san)
	    .kv("uci", b.uci)
	    .kv("from", b.from)
	    .kv("to", b.to)
	    .kv("nextFen", b.nextFen)
	    .kv("nextName", b.nextName)
	    .kv("nextEco", b.nextEco)
	    .kv("replyCount", b.replyCount)
	    .kv("isMainline", b.isMainline)
	    .kv("isCuratedLine", b.isCuratedLine)
	    .kv("isSurprise", b.isSurprise)
	    .done();
}

inline std::string formatScoreText(const Score &s) {
	if (s.mate) {
		return s.v > 0 ? ("M" + std::to_string(s.v)) : ("-M" + std::to_string(-s.v));
	}
	double pawns = s.v / 100.0;
	char buf[32];
	std::snprintf(buf, sizeof buf, "%+.1f", pawns);
	return std::string(buf);
}

} // namespace

inline std::string BridgeCore::getOpeningHubJson() {
	std::lock_guard<std::mutex> lk(stateMu_);
	long now = (long)std::time(nullptr);
	const auto &fams = openingFamilies();
	const auto &traps = resolvedOpeningTraps();
	const auto &quizzes = openingQuizzes();
	const auto &concepts = openingConcepts();

	int masteredCount = 0;
	int dueCount = 0;
	int trapsSolved = 0;
	for (const auto &tr : traps) {
		auto it = sharedProgress_.openingTraps.find(tr.id);
		if (it != sharedProgress_.openingTraps.end() && it->second.solved > 0) trapsSolved++;
	}

	std::string famsJson = "[";
	for (size_t i = 0; i < fams.size(); i++) {
		if (i) famsJson += ",";
		const auto &f = fams[i];
		auto mainMoves = familyMainMoves(f);
		std::string movesJson = "[";
		for (size_t k = 0; k < mainMoves.size(); k++) {
			if (k) movesJson += ",";
			movesJson += serializeResolvedMove(mainMoves[k]);
		}
		movesJson += "]";

		std::string sideLinesJson = "[";
		for (size_t k = 0; k < f.sidelines.size(); k++) {
			if (k) sideLinesJson += ",";
			Position end;
			std::vector<ResolvedMove> sm;
			playPgnLine(f.sidelines[k].second, end, &sm);
			std::string smJson = "[";
			for (size_t j = 0; j < sm.size(); j++) {
				if (j) smJson += ",";
				smJson += serializeResolvedMove(sm[j]);
			}
			smJson += "]";
			sideLinesJson += J::Obj().kv("label", f.sidelines[k].first).kvRaw("moves", smJson).done();
		}
		sideLinesJson += "]";

		int trapCount = 0, quizCount = 0, conceptCount = 0;
		for (const auto &tr : traps) if (tr.familyId == f.id) trapCount++;
		for (const auto &qz : quizzes) if (qz.familyId == f.id) quizCount++;
		for (const auto &cn : concepts) if (cn.familyId == f.id) conceptCount++;

		OpeningLineStat st;
		auto it = sharedProgress_.openingLines.find(f.id);
		if (it != sharedProgress_.openingLines.end()) st = it->second;
		bool mastered = st.isMastered();
		bool due = st.isDue(now);
		if (mastered) masteredCount++;
		if (due) dueCount++;

		famsJson += J::Obj()
		                .kv("id", f.id)
		                .kv("eco", f.eco)
		                .kv("name", f.name)
		                .kv("category", f.category)
		                .kv("side", f.side)
		                .kv("difficulty", f.difficulty)
		                .kv("tagline", f.tagline)
		                .kv("idea", f.idea)
		                .kv("keyPlans", f.keyPlans)
		                .kvRaw("mainMoves", movesJson)
		                .kvRaw("sidelines", sideLinesJson)
		                .kv("trapCount", trapCount)
		                .kv("quizCount", quizCount)
		                .kv("conceptCount", conceptCount)
		                .kv("attempts", st.attempts)
		                .kv("cleanRuns", st.cleanRuns)
		                .kv("bestAccuracy", st.bestAccuracy)
		                .kv("blundersCaught", st.blundersCaught)
		                .kv("stage", st.stage)
		                .kv("dueAt", st.dueAt)
		                .kv("lastPracticed", st.last)
		                .kv("isMastered", mastered)
		                .kv("isDue", due)
		                .done();
	}
	famsJson += "]";

	const auto &gs = sharedProgress_.openingStats;
	return J::Obj()
	    .kv("ok", true)
	    .kv("bookPositionCount", (int)Book::get().size())
	    .kv("totalFamilies", (int)fams.size())
	    .kv("masteredCount", masteredCount)
	    .kv("dueCount", dueCount)
	    .kv("trapsTotal", (int)traps.size())
	    .kv("trapsSolved", trapsSolved)
	    .kv("trapStreak", gs.trapStreak)
	    .kv("bestTrapStreak", gs.bestTrapStreak)
	    .kv("quizTotal", (int)quizzes.size())
	    .kv("quizAttempts", gs.quizAttempts)
	    .kv("quizCorrect", gs.quizCorrect)
	    .kv("conceptTotal", (int)concepts.size())
	    .kv("conceptAttempts", gs.conceptAttempts)
	    .kv("conceptCorrect", gs.conceptCorrect)
	    .kvRaw("families", famsJson)
	    .done();
}

inline std::string BridgeCore::inspectOpeningPositionJson(
    const std::string &fen,
    const std::string &familyId,
    const std::string &expectedUci) {
	OpeningPositionInfo info = inspectOpeningPosition(fen, familyId, expectedUci);
	std::string arr = "[";
	for (size_t i = 0; i < info.branches.size(); i++) {
		if (i) arr += ",";
		arr += serializeBookBranch(info.branches[i]);
	}
	arr += "]";
	return J::Obj()
	    .kv("ok", true)
	    .kv("fen", info.fen)
	    .kv("name", info.name)
	    .kv("eco", info.eco)
	    .kv("idea", info.idea)
	    .kv("ply", info.ply)
	    .kv("isBook", info.isBook)
	    .kvRaw("branches", arr)
	    .done();
}

inline std::string BridgeCore::pickOpeningSparringReplyJson(
    const std::string &fen,
    const std::string &familyId,
    const std::string &preferredUci,
    bool preferSurprise) {
	std::lock_guard<std::mutex> lk(stateMu_);
	BookBranchInfo reply;
	if (!pickSparringReply(fen, familyId, preferredUci, preferSurprise, session_->rng, reply)) {
		return J::Obj().kv("ok", true).kv("hasReply", false).done();
	}
	return J::Obj()
	    .kv("ok", true)
	    .kv("hasReply", true)
	    .kvRaw("reply", serializeBookBranch(reply))
	    .done();
}

inline std::string BridgeCore::evaluateOpeningMoveJson(
    const std::string &prevFen,
    const std::string &userUci,
    const std::string &familyId,
    const std::string &expectedUci) {
	OpeningMoveEval ev = evaluateOpeningMove(prevFen, userUci, familyId, expectedUci);
	return J::Obj()
	    .kv("ok", true)
	    .kv("legal", ev.legal)
	    .kv("severity", ev.severity)
	    .kv("title", ev.title)
	    .kv("explanation", ev.explanation)
	    .kv("playedSan", ev.playedSan)
	    .kv("playedUci", ev.playedUci)
	    .kv("afterFen", ev.afterFen)
	    .kv("openingName", ev.openingName)
	    .kv("openingEco", ev.openingEco)
	    .kv("bestSan", ev.bestSan)
	    .kv("bestUci", ev.bestUci)
	    .kv("bestFrom", ev.bestFrom)
	    .kv("bestTo", ev.bestTo)
	    .kv("threatFrom", ev.threatFrom)
	    .kv("threatTo", ev.threatTo)
	    .kv("threatSan", ev.threatSan)
	    .kv("refutationUcis", ev.refutationUcis)
	    .kv("refutationSans", ev.refutationSans)
	    .kv("materialLoss", ev.materialLoss)
	    .kv("inTrap", ev.inTrap)
	    .kv("trapId", ev.trapId)
	    .done();
}

inline std::string BridgeCore::getOpeningTrapsJson(const std::string &familyId) {
	std::lock_guard<std::mutex> lk(stateMu_);
	const auto &all = resolvedOpeningTraps();
	std::string arr = "[";
	bool first = true;
	for (const auto &t : all) {
		if (!familyId.empty() && t.familyId != familyId) continue;
		Position setupPos;
		std::vector<ResolvedMove> setupMoves;
		if (!playPgnLine(t.setupPgn, setupPos, &setupMoves)) continue;

		std::string goodJson = "[";
		bool gf = true;
		for (const auto &gs : t.goodMovesSan) {
			ResolvedMove rm;
			if (!resolveSanOn(setupPos, gs, rm)) continue;
			if (!gf) goodJson += ",";
			gf = false;
			goodJson += serializeResolvedMove(rm);
		}
		goodJson += "]";

		std::string trapJson = "[";
		bool tf = true;
		std::vector<std::string> refUcis, refSans;
		Position refStart = setupPos;
		for (const auto &bs : t.trapMovesSan) {
			ResolvedMove rm;
			if (!resolveSanOn(setupPos, bs, rm)) continue;
			if (!tf) trapJson += ",";
			tf = false;
			trapJson += serializeResolvedMove(rm);
			if (refUcis.empty()) {
				Move m;
				if (findLegal(setupPos, rm.uci, m)) refStart = setupPos.after(m);
			}
		}
		trapJson += "]";

		resolveSanSequence(setupPos, t.refutationPgn, refUcis, refSans);
		if (refUcis.empty()) {
			resolveSanSequence(refStart, t.refutationPgn, refUcis, refSans);
		}

		OpeningTrapStat st;
		auto it = sharedProgress_.openingTraps.find(t.id);
		if (it != sharedProgress_.openingTraps.end()) st = it->second;

		if (!first) arr += ",";
		first = false;
		arr += J::Obj()
		           .kv("id", t.id)
		           .kv("familyId", t.familyId)
		           .kv("title", t.title)
		           .kv("eco", t.eco)
		           .kv("side", setupPos.stm)
		           .kv("difficulty", t.difficulty)
		           .kv("setupFen", setupPos.fen())
		           .kv("lastFrom", setupMoves.empty() ? -1 : setupMoves.back().from)
		           .kv("lastTo", setupMoves.empty() ? -1 : setupMoves.back().to)
		           .kv("triggerNote", t.triggerNote)
		           .kv("objective", t.objective)
		           .kv("prompt", t.prompt)
		           .kvRaw("goodMoves", goodJson)
		           .kvRaw("trapMoves", trapJson)
		           .kv("refutationUcis", refUcis)
		           .kv("refutationSans", refSans)
		           .kv("explanation", t.explanation)
		           .kv("takeaway", t.takeaway)
		           .kv("attempts", st.attempts)
		           .kv("solved", st.solved)
		           .done();
	}
	arr += "]";
	return J::Obj().kv("ok", true).kvRaw("traps", arr).done();
}

inline std::string BridgeCore::getOpeningQuizzesJson(const std::string &familyId) {
	std::lock_guard<std::mutex> lk(stateMu_);
	const auto &all = openingQuizzes();
	std::string arr = "[";
	bool first = true;
	for (const auto &q : all) {
		if (!familyId.empty() && q.familyId != familyId) continue;
		Position setupPos;
		std::vector<ResolvedMove> setupMoves;
		if (!playPgnLine(q.setupPgn, setupPos, &setupMoves)) continue;

		struct ResolvedOpt {
			ResolvedMove mv;
			std::string quality;
			std::string explain;
		};
		std::vector<ResolvedOpt> opts;
		for (const auto &o : q.options) {
			ResolvedMove rm;
			if (!resolveSanOn(setupPos, o.san, rm)) continue;
			opts.push_back({rm, o.quality, o.explain});
		}
		if (opts.size() < 2) continue;
		std::shuffle(opts.begin(), opts.end(), session_->rng);

		std::string optsJson = "[";
		for (size_t i = 0; i < opts.size(); i++) {
			if (i) optsJson += ",";
			optsJson += J::Obj()
			                .kv("san", opts[i].mv.san)
			                .kv("uci", opts[i].mv.uci)
			                .kv("from", opts[i].mv.from)
			                .kv("to", opts[i].mv.to)
			                .kv("quality", opts[i].quality)
			                .kv("explain", opts[i].explain)
			                .done();
		}
		optsJson += "]";

		if (!first) arr += ",";
		first = false;
		arr += J::Obj()
		           .kv("id", q.id)
		           .kv("familyId", q.familyId)
		           .kv("title", q.title)
		           .kv("eco", q.eco)
		           .kv("side", setupPos.stm)
		           .kv("difficulty", q.difficulty)
		           .kv("setupFen", setupPos.fen())
		           .kv("lastFrom", setupMoves.empty() ? -1 : setupMoves.back().from)
		           .kv("lastTo", setupMoves.empty() ? -1 : setupMoves.back().to)
		           .kv("prompt", q.prompt)
		           .kvRaw("options", optsJson)
		           .done();
	}
	arr += "]";
	return J::Obj().kv("ok", true).kvRaw("quizzes", arr).done();
}

inline std::string BridgeCore::getOpeningConceptsJson(const std::string &familyId) {
	std::lock_guard<std::mutex> lk(stateMu_);
	const auto &all = openingConcepts();
	std::string arr = "[";
	bool first = true;
	for (const auto &c : all) {
		if (!familyId.empty() && c.familyId != familyId) continue;
		Position setupPos;
		if (!playPgnLine(c.setupPgn, setupPos)) continue;
		ResolvedMove hm;
		if (!resolveSanOn(setupPos, c.highlightSan, hm)) continue;
		Move m;
		if (!findLegal(setupPos, hm.uci, m)) continue;
		Position afterPos = setupPos.after(m);

		int fuFrom = -1, fuTo = -1;
		std::string fuSan;
		if (!c.followupSan.empty()) {
			ResolvedMove fm;
			if (resolveSanOn(afterPos, c.followupSan, fm)) {
				fuFrom = fm.from; fuTo = fm.to; fuSan = fm.san;
			} else {
				Position sameSide = asIfToMove(afterPos, setupPos.stm);
				if (resolveSanOn(sameSide, c.followupSan, fm)) {
					fuFrom = fm.from; fuTo = fm.to; fuSan = fm.san;
				}
			}
		}

		// Shuffle options cleanly while remapping correctIndex.
		std::vector<std::pair<std::string, bool>> pairs;
		for (size_t i = 0; i < c.options.size(); i++) {
			pairs.push_back({c.options[i], (int)i == c.correctIndex});
		}
		std::shuffle(pairs.begin(), pairs.end(), session_->rng);
		std::vector<std::string> shuffled;
		int newCorrect = 0;
		for (size_t i = 0; i < pairs.size(); i++) {
			shuffled.push_back(pairs[i].first);
			if (pairs[i].second) newCorrect = (int)i;
		}

		if (!first) arr += ",";
		first = false;
		arr += J::Obj()
		           .kv("id", c.id)
		           .kv("familyId", c.familyId)
		           .kv("title", c.title)
		           .kv("eco", c.eco)
		           .kv("side", setupPos.stm)
		           .kv("difficulty", c.difficulty)
		           .kv("setupFen", setupPos.fen())
		           .kv("afterFen", afterPos.fen())
		           .kv("highlightSan", hm.san)
		           .kv("highlightUci", hm.uci)
		           .kv("highlightFrom", hm.from)
		           .kv("highlightTo", hm.to)
		           .kv("prompt", c.prompt)
		           .kv("options", shuffled)
		           .kv("correctIndex", newCorrect)
		           .kv("explain", c.explain)
		           .kv("followupFrom", fuFrom)
		           .kv("followupTo", fuTo)
		           .kv("followupSan", fuSan)
		           .done();
	}
	arr += "]";
	return J::Obj().kv("ok", true).kvRaw("concepts", arr).done();
}

inline std::string BridgeCore::recordOpeningRunJson(
    const std::string &familyId, int accuracyPct, int blundersInRun, bool cleanRun) {
	std::lock_guard<std::mutex> lk(stateMu_);
	sharedProgress_.recordOpeningRun(familyId, accuracyPct, blundersInRun, cleanRun);
	if (!sharedProgress_.path.empty()) sharedProgress_.save();
	syncProgressToSessionLocked();
	return J::Obj().kv("ok", true).done();
}

inline std::string BridgeCore::recordOpeningTrapJson(const std::string &trapId, bool solved) {
	std::lock_guard<std::mutex> lk(stateMu_);
	sharedProgress_.recordOpeningTrap(trapId, solved);
	if (!sharedProgress_.path.empty()) sharedProgress_.save();
	syncProgressToSessionLocked();
	return J::Obj()
	    .kv("ok", true)
	    .kv("trapStreak", sharedProgress_.openingStats.trapStreak)
	    .kv("bestTrapStreak", sharedProgress_.openingStats.bestTrapStreak)
	    .done();
}

inline std::string BridgeCore::recordOpeningQuizJson(bool correct) {
	std::lock_guard<std::mutex> lk(stateMu_);
	sharedProgress_.recordOpeningQuiz(correct);
	if (!sharedProgress_.path.empty()) sharedProgress_.save();
	syncProgressToSessionLocked();
	return J::Obj().kv("ok", true).done();
}

inline std::string BridgeCore::recordOpeningConceptJson(bool correct) {
	std::lock_guard<std::mutex> lk(stateMu_);
	sharedProgress_.recordOpeningConcept(correct);
	if (!sharedProgress_.path.empty()) sharedProgress_.save();
	syncProgressToSessionLocked();
	return J::Obj().kv("ok", true).done();
}

inline std::string BridgeCore::resetOpeningProgressJson() {
	std::lock_guard<std::mutex> lk(stateMu_);
	sharedProgress_.resetOpeningProgress();
	if (!sharedProgress_.path.empty()) sharedProgress_.save();
	syncProgressToSessionLocked();
	return J::Obj().kv("ok", true).done();
}

inline void BridgeCore::cancelOpeningPunish() {
	openingPunishGen_.fetch_add(1);
}

inline std::string BridgeCore::analyzeOpeningPunishJson(
    int requestId, const std::string &prevFen, const std::string &playedUci) {
	if (!coachReadyFlag_.load()) {
		return J::Obj()
		    .kv("ok", true)
		    .kv("engineReady", false)
		    .kv("cancelled", false)
		    .kv("requestId", requestId)
		    .done();
	}
	int genSnap = openingPunishGen_.fetch_add(1) + 1;
	Position P;
	if (!P.setFen(prevFen)) return J::errorJson("Invalid FEN");
	Move m;
	if (!findLegal(P, playedUci, m)) return J::errorJson("Illegal move");
	Position A = P.after(m);
	if (openingPunishGen_.load() != genSnap) {
		return J::Obj().kv("ok", false).kv("cancelled", true).done();
	}
	try {
		Analysis beforeAn = coachEng_.analyseCached(P, 12, 1, 700);
		if (openingPunishGen_.load() != genSnap) {
			return J::Obj().kv("ok", false).kv("cancelled", true).done();
		}
		Analysis afterAn = coachEng_.analyseCached(A, 12, 1, 900);
		if (openingPunishGen_.load() != genSnap) {
			return J::Obj().kv("ok", false).kv("cancelled", true).done();
		}

		Score beforeMover = beforeAn.lines.empty() ? Score{} : beforeAn.lines[0].score;
		Score afterOpp = afterAn.lines.empty() ? Score{} : afterAn.lines[0].score;
		Score afterMover = afterOpp.neg();
		int cpSwing = beforeMover.cp() - afterMover.cp();

		std::string bestAltSan, bestAltUci;
		if (!beforeAn.lines.empty() && !beforeAn.lines[0].pv.empty()) {
			Move bm;
			if (findLegal(P, beforeAn.lines[0].pv[0], bm)) {
				bestAltUci = bm.uci();
				bestAltSan = P.san(bm);
			}
		}

		std::vector<std::string> punishUcis, punishSans;
		int punishFrom = -1, punishTo = -1;
		Position cur = A;
		if (!afterAn.lines.empty()) {
			for (size_t i = 0; i < afterAn.lines[0].pv.size() && i < 6; i++) {
				Move pm;
				if (!findLegal(cur, afterAn.lines[0].pv[i], pm)) break;
				if (i == 0) { punishFrom = pm.from; punishTo = pm.to; }
				punishUcis.push_back(pm.uci());
				punishSans.push_back(cur.san(pm));
				cur = cur.after(pm);
			}
		}

		return J::Obj()
		    .kv("ok", true)
		    .kv("engineReady", true)
		    .kv("cancelled", false)
		    .kv("requestId", requestId)
		    .kv("evalBeforeText", formatScoreText(beforeMover))
		    .kv("evalAfterText", formatScoreText(afterMover))
		    .kv("cpSwing", cpSwing)
		    .kv("bestAltSan", bestAltSan)
		    .kv("bestAltUci", bestAltUci)
		    .kv("punishFrom", punishFrom)
		    .kv("punishTo", punishTo)
		    .kv("punishUcis", punishUcis)
		    .kv("punishSans", punishSans)
		    .kv("afterFen", A.fen())
		    .done();
	} catch (const std::exception &e) {
		return J::errorJson(e.what());
	}
}

} // namespace ch::bridge

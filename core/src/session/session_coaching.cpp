// session_coaching.cpp - compiled Session review, threat, hint, analysis, story & summary implementation.
// session_coaching.hpp - Session review, progress recording, threat arrows, hints, analysis, story & summary.
#include <chesscoach/session/session_state.hpp>

namespace ch {

Review Session::computeReviewAt(int ply, const AnalyseFn &an, int dp, const TrickyCheckFn &trickyFn, int trickyDepth) const {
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

void Session::applySingleReview(int ply, const Move &expectedMove, const Review &r, const Score &bw, const Score &aw) {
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

void Session::applyGameReview(const std::vector<Move> &expectedMoves, const GameReview &gr) {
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

void Session::recordGameProgress() {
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

std::vector<Puzzle> Session::mistakePuzzles() const {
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

std::vector<SessionArrow> Session::computeThreatsArrows() {
	// Never fabricate non-Stockfish threat arrows; return only Stockfish-verified ones.
	return threatArrows;
}

std::vector<SessionArrow> Session::applyThreatArrowsFromAnalysis(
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

void Session::setExtraArrowsFromUcis(const Position &P, const std::vector<std::string> &ucis, const std::string &kind, bool isNullSide) {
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

HintResult Session::buildHintFromAnalysis(const Position &P, const Analysis &a) {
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

PosAnalysisResult Session::buildPositionAnalysis(const Position &P, const Analysis &a) {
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

GameStory Session::buildStory() const {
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

GameSummary Session::buildSummary() const {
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

} // namespace ch

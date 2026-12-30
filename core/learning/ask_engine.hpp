// ask_engine.hpp - Stockfish-backed Ask answers grounded in live analysis.
#pragma once
#include "ask_static.hpp"

namespace ch {

// ---------------------------------------------------------------- engine-based answers
inline std::string sfTag(const Analysis &a, const Position &p) {
	if (a.lines.empty()) return "";
	Score w = whitePov(a.lines[0].score, p.stm);
	int d = a.lines[0].depth;
	std::string out = "Stockfish " + fmtEval(w);
	if (d > 0) out += " (d" + std::to_string(d) + ")";
	return out;
}

inline std::string evalSentence(const Analysis &a, const Position &p, Level lvl) {
	if (a.lines.empty()) return "";
	return evalPlain(whitePov(a.lines[0].score, p.stm), p, lvl);
}

inline AskAnswer answerBest(const Position &p, const Analysis &a, Level lvl) {
	AskAnswer r;
	if (a.lines.empty() || a.lines[0].pv.empty()) { r.html = "There are no legal moves here."; return r; }
	Move m;
	if (!findLegal(p, a.lines[0].pv[0], m)) { r.html = "No valid Stockfish line available."; return r; }
	std::string san = p.san(m);
	auto d = firstN(describeMove(p, m), 3);
	int wp = (int)std::lround(winPct(a.lines[0].score));
	Score w = whitePov(a.lines[0].score, p.stm);
	std::string assess = cap(evalSentence(a, p, lvl)) + ".";

	r.title = "Best move: " + san;
	r.badgeColor = "#43b860";
	r.evalTag = sfTag(a, p);
	r.evalAfter = fmtEval(w);
	r.evalAfterPlain = assess;
	r.wpAfter = wp;
	r.summary = cap(joinAnd(d.empty() ? std::vector<std::string>{"matches Stockfish's top evaluation in this position"} : d)) +
	            " (" + std::to_string(wp) + "% expected score for " + colorName(p.stm) + ").";
	if (lvl == Level::Beginner) {
		r.sections.push_back({"What to look for", {"Check what the opponent threatens first, then review your checks, captures, and forcing moves."}});
	}
	r.sections.push_back({"Position assessment", {assess}});

	if (a.lines.size() > 1) {
		std::vector<std::string> alts;
		for (size_t i = 1; i < a.lines.size(); i++) {
			Move am;
			if (!a.lines[i].pv.empty() && findLegal(p, a.lines[i].pv[0], am)) {
				Score aw = whitePov(a.lines[i].score, p.stm);
				alts.push_back(p.san(am) + " (" + fmtEval(aw) + ")");
			}
		}
		if (!alts.empty()) r.sections.push_back({"Other Stockfish options", {joinAnd(alts) + "."}});
	}

	std::string fen = p.fen();
	for (size_t i = 0; i < a.lines.size() && i < 3; i++) {
		Move am;
		if (a.lines[i].pv.empty() || !findLegal(p, a.lines[i].pv[0], am)) continue;
		Score aw = whitePov(a.lines[i].score, p.stm);
		auto ad = firstN(describeMove(p, am), 2);
		AskAltLine al;
		al.rank = (int)i + 1;
		al.san = p.san(am);
		al.eval = fmtEval(aw);
		al.idea = ad.empty() ? "" : "it " + joinAnd(ad);
		al.line = pvLine(p, a.lines[i].pv, lvl == Level::Beginner ? 4 : 6);
		al.previewFen = fen;
		al.pvUcis = a.lines[i].pv;
		r.alts.push_back(al);
	}

	r.steps = narratePv(p, a.lines[0].pv, lvl == Level::Beginner ? 4 : 6);
	r.previewFen = fen;
	r.previewUcis = a.lines[0].pv;
	r.arrows.push_back(m.uci());
	r.followUps = {"What's the threat?", "Top 3 moves", "Best plan"};

	r.html = "<b>" + sfTag(a, p) + " · Best move: " + san + "</b>"
	         "<p>" + r.summary + "</p>"
	         "<p>" + assess + "</p>"
	         "<p><b>Main line:</b> " + pvLine(p, a.lines[0].pv, lvl == Level::Beginner ? 4 : 8) + "</p>";
	return r;
}

inline AskAnswer answerAlternatives(const Position &p, const Analysis &a, Level lvl) {
	AskAnswer r;
	if (a.lines.empty() || a.lines[0].pv.empty()) { r.html = "No legal moves available for Stockfish to compare."; return r; }
	double bestWp = winPct(a.lines[0].score);
	Score topW = whitePov(a.lines[0].score, p.stm);
	int count = (int)std::min<size_t>(a.lines.size(), 3);
	r.title = count == 3 ? "Top 3 moves" : "Top " + std::to_string(count) + " move" + (count == 1 ? "" : "s");
	r.evalTag = sfTag(a, p);
	r.evalAfter = fmtEval(topW);
	r.wpAfter = (int)std::lround(bestWp);
	r.summary = "Tap any move line below to preview it on the board.";

	r.html = "<b>" + sfTag(a, p) + " · " + r.title + "</b>";
	std::string fen = p.fen();
	std::vector<std::string> htmlItems;
	for (size_t i = 0; i < a.lines.size() && i < 3; i++) {
		const auto &ln = a.lines[i];
		Move m;
		if (ln.pv.empty() || !findLegal(p, ln.pv[0], m)) continue;
		Score w = whitePov(ln.score, p.stm);
		double drop = bestWp - winPct(ln.score);
		auto d = firstN(describeMove(p, m), 2);
		std::string lineStr = pvLine(p, ln.pv, lvl == Level::Beginner ? 4 : 6);
		AskAltLine al;
		al.rank = (int)i + 1;
		al.san = p.san(m);
		al.eval = fmtEval(w);
		if (i > 0 && drop >= 0.5) al.eval += " (-" + std::to_string((int)std::lround(drop)) + "%)";
		al.idea = d.empty() ? "" : "it " + joinAnd(d);
		al.line = lineStr;
		al.previewFen = fen;
		al.pvUcis = ln.pv;
		r.alts.push_back(al);

		std::string row = "<b>" + std::to_string(i + 1) + ". " + p.san(m) + "</b> (" + al.eval + ")";
		if (!d.empty()) row += " — " + joinAnd(d) + ".";
		row += "<br><i>" + lineStr + "</i>";
		htmlItems.push_back(row);
		if (i < 3) r.arrows.push_back(m.uci());
	}
	r.steps = narratePv(p, a.lines[0].pv, lvl == Level::Beginner ? 4 : 6);
	r.previewFen = fen;
	r.previewUcis = a.lines[0].pv;
	r.followUps = {"Better move here?", "What's the threat?", "Position evaluation"};
	r.html += bullets(htmlItems);
	return r;
}

inline AskAnswer answerCandidate(const Position &p, const Review &rv, const Analysis &before, Level lvl) {
	AskAnswer r;
	Score bestW = whitePov(rv.sBest, p.stm);
	Score playedW = whitePov(rv.sPlayed, p.stm);
	int d = before.lines.empty() ? 0 : before.lines[0].depth;
	std::string depthTag = d > 0 ? " (d" + std::to_string(d) + ")" : "";
	std::string sym = clsSymbol(rv.cls);

	r.title = rv.san + (sym.empty() ? "" : " " + sym) + " · " + rv.cls;
	r.badgeColor = clsHexColor(rv.cls);
	r.evalTag = "Stockfish" + depthTag + ": " + fmtEval(playedW);
	r.evalBefore = fmtEval(bestW);
	r.evalAfter = fmtEval(playedW);
	r.evalBeforePlain = rv.evalBeforePlain;
	r.evalAfterPlain = rv.evalAfterPlain;
	r.wpBefore = (int)std::lround(rv.wpBest);
	r.wpAfter = (int)std::lround(rv.wpPlayed);
	r.summary = rv.summary;

	std::vector<std::string> analysis;
	for (auto &s : rv.what) analysis.push_back(s);
	for (auto &s : rv.why) analysis.push_back(s);
	if (!analysis.empty()) r.sections.push_back({isBadCls(rv.cls) ? "What changed" : "Why it works", analysis});
	if (!rv.fix.empty()) r.sections.push_back({"Stronger option", rv.fix});
	if (!rv.idea.empty()) r.sections.push_back({"Move ideas", rv.idea});

	if (!rv.isBest && !rv.bestSteps.empty()) {
		r.steps = rv.bestSteps;
		r.previewFen = p.fen();
		r.previewUcis = rv.bestPv;
	} else if (!rv.afterSteps.empty()) {
		r.steps = rv.afterSteps;
		r.previewFen = p.after(rv.m).fen();
		r.previewUcis = rv.afterPv;
	}
	if (!rv.isBest && !rv.best.null()) r.arrows.push_back(rv.best.uci());
	r.arrows.push_back(rv.m.uci());
	r.followUps = {"Other options?", "What's the threat?", "Best plan here?", "Who is better?"};

	r.html = "<b>" + r.title + "</b>"
	         "<p>Stockfish" + depthTag + ": <b>" + fmtEval(playedW) + "</b> after " + rv.san +
	         " vs <b>" + fmtEval(bestW) + "</b> for " + rv.bestSan +
	         " (" + std::to_string(r.wpBefore) + "% → " + std::to_string(r.wpAfter) + "%).</p>";
	if (!rv.summary.empty()) r.html += "<p>" + rv.summary + "</p>";
	if (!analysis.empty()) r.html += bullets(analysis);
	if (!rv.fix.empty()) r.html += "<p><b>Stronger option:</b></p>" + bullets(rv.fix);
	if (!rv.afterPv.empty()) {
		Position afterCand = p.after(rv.m);
		r.html += "<p><b>Expected reply:</b> " + rv.san + " " + pvLine(afterCand, rv.afterPv, lvl == Level::Beginner ? 4 : 6) + "</p>";
	}
	return r;
}

inline AskAnswer answerThreatsEngine(const Position &p, const Analysis &cur, const Analysis &nullAn, bool hasNull, Level lvl) {
	AskAnswer r;
	int opp = 1 - p.stm;
	std::string oppNm = colorName(opp);
	r.evalTag = sfTag(cur, p);
	if (p.inCheck()) {
		r.title = "In check · immediate threat";
		r.badgeColor = "#f28320";
		r.summary = "Your king is currently in check; resolving the check is the top priority before playing other plans.";
		r.html = "<b>You are in check · " + sfTag(cur, p) + "</b>";
		if (!cur.lines.empty() && !cur.lines[0].pv.empty()) {
			Move bm;
			if (findLegal(p, cur.lines[0].pv[0], bm)) {
				std::string lineStr = pvLine(p, cur.lines[0].pv, lvl == Level::Beginner ? 4 : 6);
				r.sections.push_back({"Best defence", {"Stockfish recommends " + p.san(bm) + " (" + lineStr + ")."}});
				r.steps = narratePv(p, cur.lines[0].pv, lvl == Level::Beginner ? 4 : 6);
				r.previewFen = p.fen();
				r.previewUcis = cur.lines[0].pv;
				r.html += "<p>Stockfish's best defence is <b>" + p.san(bm) + "</b> (" + lineStr + ").</p>";
				r.arrows.push_back(bm.uci());
			}
		}
		r.followUps = {"What should I play here?", "Other options?", "Who is better?"};
		return r;
	}
	if (!hasNull || nullAn.lines.empty() || nullAn.lines[0].pv.empty()) {
		r.title = "Threat scan";
		r.summary = "Could not run a null-move threat search on this position.";
		r.html = "<b>" + sfTag(cur, p) + "</b><p>" + r.summary + "</p>";
		return r;
	}
	Position nullPos;
	if (!makeNullMove(p, nullPos)) {
		r.title = "Threat scan";
		r.summary = "No legal null-move threat search is available here.";
		r.html = "<b>" + sfTag(cur, p) + "</b><p>" + r.summary + "</p>";
		return r;
	}
	Score curScoreForMe = cur.lines.empty() ? Score{} : cur.lines[0].score;
	Score oppFreeScoreForOpp = nullAn.lines[0].score;
	Score oppFreeScoreForMe = oppFreeScoreForOpp.neg();
	double swing = winPct(curScoreForMe) - winPct(oppFreeScoreForMe);
	int cpSwing = std::max(0, std::min(2000, curScoreForMe.cp() - oppFreeScoreForMe.cp()));

	Move tm;
	bool haveTm = findLegal(nullPos, nullAn.lines[0].pv[0], tm);
	std::string tSan = haveTm ? nullPos.san(tm) : nullAn.lines[0].pv[0];
	Score threatW = whitePov(oppFreeScoreForOpp, opp);
	std::string threatEval = fmtEval(threatW);
	int td = nullAn.lines[0].depth;
	std::string dTag = td > 0 ? " (d" + std::to_string(td) + ")" : "";

	if (oppFreeScoreForOpp.mate && oppFreeScoreForOpp.v > 0) {
		r.title = "Forced mate threat by " + oppNm;
		r.badgeColor = "#ea4b42";
		r.summary = "If it were " + oppNm + "'s move immediately, Stockfish" + dTag + " finds " + tSan + " leading to " + threatEval + ".";
		r.steps = narratePv(nullPos, nullAn.lines[0].pv, lvl == Level::Beginner ? 4 : 6);
		r.previewFen = nullPos.fen();
		r.previewUcis = nullAn.lines[0].pv;
		r.html = "<b>" + r.title + " · Stockfish" + dTag + "</b><p>" + r.summary + "</p>"
		         "<p><b>Threat line:</b> " + pvLine(nullPos, nullAn.lines[0].pv, 6) + "</p>";
		if (haveTm) r.arrows.push_back(tm.uci());
	} else if (swing >= 6.0 || cpSwing >= 100) {
		r.title = oppNm + "'s active threats";
		r.badgeColor = "#f28320";
		r.summary = "Stockfish" + dTag + " shows " + oppNm + " threatens concrete tactical or positional gains if unaddressed.";
		std::vector<std::string> htmlBullets, plainBullets;
		auto d = haveTm ? firstN(describeMove(nullPos, tm), 2) : std::vector<std::string>{};
		std::string pvStr = pvLine(nullPos, nullAn.lines[0].pv, lvl == Level::Beginner ? 4 : 6);
		plainBullets.push_back(tSan + " (" + threatEval + ", -" + std::to_string((int)std::lround(std::max(0.0, swing))) + "% win chance)" +
		                       (d.empty() ? "" : " — " + joinAnd(d) + ".") + " Line: " + pvStr);
		htmlBullets.push_back("<b>" + tSan + "</b> (" + threatEval + ", swings win chances by -" + std::to_string((int)std::lround(std::max(0.0, swing))) + "%)" +
		                      (d.empty() ? "" : " — " + joinAnd(d)) + "<br><i>" + pvStr + "</i>");
		if (haveTm) r.arrows.push_back(tm.uci());
		for (size_t i = 1; i < nullAn.lines.size() && i < 3; i++) {
			Move tm2;
			if (nullAn.lines[i].pv.empty() || !findLegal(nullPos, nullAn.lines[i].pv[0], tm2)) continue;
			double sw2 = winPct(curScoreForMe) - winPct(nullAn.lines[i].score.neg());
			if (sw2 >= 8.0) {
				Score w2 = whitePov(nullAn.lines[i].score, opp);
				std::string s2 = pvLine(nullPos, nullAn.lines[i].pv, 4);
				plainBullets.push_back(nullPos.san(tm2) + " (" + fmtEval(w2) + ") — Line: " + s2);
				htmlBullets.push_back("<b>" + nullPos.san(tm2) + "</b> (" + fmtEval(w2) + ")<br><i>" + s2 + "</i>");
				r.arrows.push_back(tm2.uci());
			}
		}
		r.sections.push_back({"If opponent moved now", plainBullets});
		r.steps = narratePv(nullPos, nullAn.lines[0].pv, lvl == Level::Beginner ? 4 : 6);
		r.previewFen = nullPos.fen();
		r.previewUcis = nullAn.lines[0].pv;
		r.html = "<b>" + r.title + " · " + sfTag(cur, p) + "</b><p>If you passed your turn, Stockfish" + dTag + " would play:</p>" + bullets(htmlBullets);
	} else {
		r.title = "No severe immediate threat";
		r.badgeColor = "#43b860";
		r.summary = "Even if you passed your turn, Stockfish" + dTag + " gives " + oppNm + " " + tSan + " (" + threatEval + ", only ~" + std::to_string(cpSwing) + " cp swing).";
		if (!cur.lines.empty() && !cur.lines[0].pv.empty()) {
			r.steps = narratePv(p, cur.lines[0].pv, lvl == Level::Beginner ? 4 : 6);
			r.previewFen = p.fen();
			r.previewUcis = cur.lines[0].pv;
		}
		r.html = "<b>" + r.title + " · " + sfTag(cur, p) + "</b><p>" + r.summary + "</p>";
	}
	if (!cur.lines.empty() && !cur.lines[0].pv.empty()) {
		Move bm;
		if (findLegal(p, cur.lines[0].pv[0], bm)) {
			std::string replyLine = pvLine(p, cur.lines[0].pv, lvl == Level::Beginner ? 4 : 6);
			r.sections.push_back({"Strongest response", {"Stockfish recommends " + p.san(bm) + " (" + replyLine + ")."}});
			r.html += "<p><b>Stockfish's best reply:</b> " + p.san(bm) + " (" + replyLine + ").</p>";
		}
	}
	r.followUps = {"What should I play here?", "Any tactics here?", "Best plan here?"};
	return r;
}

inline AskAnswer answerTacticsEngine(const Position &p, const Analysis &a, Level lvl) {
	AskAnswer r;
	if (a.lines.empty() || a.lines[0].pv.empty()) { r.html = "No legal moves available for Stockfish to scan."; return r; }
	Score best = a.lines[0].score;
	Move bm;
	bool haveBm = findLegal(p, a.lines[0].pv[0], bm);
	std::string san = haveBm ? p.san(bm) : a.lines[0].pv[0];
	double bestWp = winPct(best);
	double secondWp = (a.lines.size() > 1) ? winPct(a.lines[1].score) : -1.0;
	bool sharp = (best.mate && best.v > 0) || (secondWp >= 0 && bestWp - secondWp >= 12.0);
	bool losing = (best.mate && best.v < 0) || bestWp <= 25.0;

	r.title = "Tactical scan";
	r.evalTag = sfTag(a, p);
	if (best.mate && best.v > 0) {
		r.badgeColor = "#1bc5de";
		r.summary = "Forced checkmate sequence available: Stockfish identifies " + san + " leading to mate in " + std::to_string(best.v) + ".";
	} else if (sharp) {
		r.badgeColor = "#4a90ff";
		r.summary = "Sharp tactical moment: Stockfish clearly favours " + san + " (" + std::to_string((int)std::lround(bestWp)) + "% vs " + std::to_string((int)std::lround(secondWp)) + "% for the runner-up).";
	} else if (losing) {
		r.badgeColor = "#f28320";
		r.summary = "Position under heavy tactical pressure. Stockfish's most resilient defence is " + san + ".";
	} else {
		r.summary = "No forced mate or decisive single-move tactic is present. Stockfish's top choice is " + san + ".";
	}

	auto pvNotes = haveBm ? firstN(describeMove(p, bm), 3) : std::vector<std::string>{};
	if (!pvNotes.empty()) r.sections.push_back({"Top move (" + san + ")", {cap(joinAnd(pvNotes)) + "."}});

	auto s = tacticalScan(p);
	std::vector<std::string> extra;
	for (auto &x : s.loose) extra.push_back(x);
	for (auto &x : s.pins) extra.push_back(x);
	if (!extra.empty()) {
		if (extra.size() > 3) extra.resize(3);
		r.sections.push_back({"Board features to watch", extra});
	}

	r.steps = narratePv(p, a.lines[0].pv, lvl == Level::Beginner ? 4 : 6);
	r.previewFen = p.fen();
	r.previewUcis = a.lines[0].pv;
	if (haveBm) r.arrows.push_back(bm.uci());
	r.followUps = {"What's the threat?", "Other options?", "Give me a tactics puzzle"};

	r.html = "<b>Tactical scan · " + sfTag(a, p) + "</b><p>" + r.summary + "</p>";
	if (!pvNotes.empty()) r.html += "<p><b>" + san + ":</b> " + cap(joinAnd(pvNotes)) + ".</p>";
	r.html += "<p><b>Stockfish line:</b> " + pvLine(p, a.lines[0].pv, lvl == Level::Beginner ? 4 : 8) + "</p>";
	if (!extra.empty()) r.html += "<p><b>Board features to watch:</b></p>" + bullets(extra);
	return r;
}

inline AskAnswer answerOpeningEngine(const Position &p, const Analysis &a, const std::string &lastOp, Level lvl) {
	AskAnswer r;
	const BookEntry *e = Book::get().find(p);
	std::string evalHeader = sfTag(a, p);
	r.evalTag = evalHeader;
	r.badgeColor = "#d4a862";

	if (e && e->ply > 0) {
		r.title = e->name + (e->eco.empty() ? "" : " (" + e->eco + ")");
		std::string idea = openingIdea(e->name);
		r.summary = !idea.empty() ? idea : "You are currently following recognized opening theory.";
		r.html = "<b>" + r.title + " · " + evalHeader + "</b>";
		if (!idea.empty()) r.html += "<p>" + idea + "</p>";
		if (!e->next.empty()) {
			auto nextMoves = e->next.size() > 4 ? std::vector<std::string>(e->next.begin(), e->next.begin() + 4) : e->next;
			r.sections.push_back({"Main book continuations", {joinAnd(nextMoves) + "."}});
			r.html += "<p><b>Book moves:</b> " + joinAnd(nextMoves) + ".</p>";
		}
	} else if (!lastOp.empty()) {
		r.title = "Out of book (" + lastOp + ")";
		std::string idea = openingIdea(lastOp);
		r.summary = !idea.empty() ? idea : "The game has stepped out of main book theory into independent play.";
		r.html = "<b>" + r.title + " · " + evalHeader + "</b>";
		if (!idea.empty()) r.html += "<p>" + idea + "</p>";
	} else {
		r.title = "Out of opening book";
		r.summary = "This structure is outside the built-in opening book; Stockfish evaluates the position directly.";
		r.html = "<b>Position not in opening book · " + evalHeader + "</b>";
	}
	if (!a.lines.empty() && !a.lines[0].pv.empty()) {
		Move bm;
		if (findLegal(p, a.lines[0].pv[0], bm)) {
			std::string lineStr = pvLine(p, a.lines[0].pv, lvl == Level::Beginner ? 4 : 6);
			r.sections.push_back({"Stockfish's choice here", {p.san(bm) + " (" + lineStr + ")."}});
			r.steps = narratePv(p, a.lines[0].pv, lvl == Level::Beginner ? 4 : 6);
			r.previewFen = p.fen();
			r.previewUcis = a.lines[0].pv;
			r.html += "<p><b>Stockfish's choice here:</b> " + p.san(bm) + " (" + lineStr + ").</p>";
			r.arrows.push_back(bm.uci());
		}
	}
	r.followUps = {"Opening principles", "Best plan here?", "What's the threat?"};
	return r;
}

inline AskAnswer answerEvaluate(const Position &p, const Analysis &a, Level lvl) {
	AskAnswer r;
	if (a.lines.empty()) { r.html = "Stockfish could not evaluate this position."; return r; }
	Score w = whitePov(a.lines[0].score, p.stm);
	std::string assessment = cap(evalPlain(w, p, lvl)) + ".";
	r.title = "Position evaluation";
	r.evalTag = sfTag(a, p);
	r.evalAfter = fmtEval(w);
	r.evalAfterPlain = assessment;
	r.summary = assessment;

	Feat fw = features(p, WHITE), fb = features(p, BLACK);
	std::vector<std::string> v;
	int md = matDiff(p, WHITE);
	v.push_back(md == 0 ? "Material is equal." : std::string(md > 0 ? "White" : "Black") + " has " + matWords(md) + " more.");
	if (fw.castled != fb.castled) v.push_back(std::string(fw.castled ? "White" : "Black") + " has castled; " + (fw.castled ? "Black" : "White") + " has not yet.");
	if (std::abs(fw.develop - fb.develop) >= 2) v.push_back(std::string(fw.develop > fb.develop ? "White" : "Black") + " is ahead in development (" + std::to_string(std::max(fw.develop, fb.develop)) + " vs " + std::to_string(std::min(fw.develop, fb.develop)) + " pieces out).");
	if (std::abs(fw.mobility - fb.mobility) >= 6) v.push_back(std::string(fw.mobility > fb.mobility ? "White" : "Black") + "'s pieces are more active (" + std::to_string(std::max(fw.mobility, fb.mobility)) + " vs " + std::to_string(std::min(fw.mobility, fb.mobility)) + " possible moves).");
	if (fw.pair != fb.pair) v.push_back(std::string(fw.pair ? "White" : "Black") + " has the bishop pair.");
	for (int c : {WHITE, BLACK}) for (int s = 0; s < 64; s++) if (p.b[s] == (c == WHITE ? PAWN : -PAWN) && passedPawn(p, s, c)) v.push_back(colorName(c) + " has a passed pawn on " + sqName(s) + ".");
	if (!v.empty()) r.sections.push_back({"Key positional factors", v});

	r.html = "<b>" + sfTag(a, p) + " · " + assessment + "</b>";
	if (!v.empty()) r.html += bullets(v);
	if (!a.lines[0].pv.empty()) {
		Move m;
		if (findLegal(p, a.lines[0].pv[0], m)) {
			std::string lineStr = pvLine(p, a.lines[0].pv, lvl == Level::Beginner ? 4 : 6);
			r.sections.push_back({"Top continuation", {p.san(m) + " (" + lineStr + ")."}});
			r.steps = narratePv(p, a.lines[0].pv, lvl == Level::Beginner ? 4 : 6);
			r.previewFen = p.fen();
			r.previewUcis = a.lines[0].pv;
			r.html += "<p><b>Best move:</b> " + p.san(m) + " (" + lineStr + ").</p>";
			r.arrows.push_back(m.uci());
		}
	}
	r.followUps = {"What should I play here?", "Best plan here?", "What's the threat?"};
	return r;
}

inline AskAnswer answerPlan(const Position &p, const Analysis &a, Level lvl) {
	AskAnswer r;
	int me = p.stm;
	r.title = "Plan for " + colorName(me);
	r.evalTag = sfTag(a, p);
	r.html = "<b>" + r.title + " · " + r.evalTag + "</b>";
	if (!a.lines.empty() && !a.lines[0].pv.empty()) {
		Move m;
		if (findLegal(p, a.lines[0].pv[0], m)) {
			auto d = firstN(describeMove(p, m), 3);
			r.summary = "Concrete starting move: " + p.san(m) + (d.empty() ? "." : " — it " + joinAnd(d) + ".");
			r.steps = narratePv(p, a.lines[0].pv, lvl == Level::Beginner ? 4 : 6);
			r.previewFen = p.fen();
			r.previewUcis = a.lines[0].pv;
			r.html += "<p><b>Concrete Stockfish move:</b> " + p.san(m) + (d.empty() ? "." : " — it " + joinAnd(d) + ".") +
			          "<br><i>" + pvLine(p, a.lines[0].pv, lvl == Level::Beginner ? 4 : 8) + "</i></p>";
			r.arrows.push_back(m.uci());
		}
	}
	auto ideas = planIdeas(p, me, lvl);
	if (r.summary.empty() && !ideas.empty()) r.summary = ideas.front();
	r.sections.push_back({"Supporting ideas", ideas});
	r.followUps = {"What should I play here?", "What's the threat?", "Other options?"};
	r.html += "<p><b>Supporting ideas:</b></p>" + bullets(ideas);
	return r;
}

inline AskAnswer answerUnknownEngine(const Position &p, const Analysis &a, Level lvl) {
	AskAnswer r;
	if (a.lines.empty() || a.lines[0].pv.empty()) {
		r.title = "Stockfish Coach";
		r.summary = "Try asking about the best move, threats, tactics, plans, or a specific move.";
		r.followUps = {"What should I play here?", "What's the threat?", "Best plan here?", "Help"};
		r.html = unknownHtml();
		return r;
	}
	Move m;
	bool haveM = findLegal(p, a.lines[0].pv[0], m);
	std::string assess = cap(evalSentence(a, p, lvl)) + ".";
	r.title = "Stockfish live reading";
	r.evalTag = sfTag(a, p);
	r.summary = assess + (haveM ? " Top move: " + p.san(m) + "." : "");
	r.sections.push_back({"Suggested questions", {
	    "What's the threat? / Any tactics here?",
	    "Best plan here? / Other options?",
	    "Is Nf3 a good move? (or test any move)",
	}});
	if (haveM) {
		r.steps = narratePv(p, a.lines[0].pv, lvl == Level::Beginner ? 4 : 6);
		r.previewFen = p.fen();
		r.previewUcis = a.lines[0].pv;
		r.arrows.push_back(m.uci());
	}
	r.followUps = {"What should I play here?", "What's the threat?", "Best plan here?", "Other options?"};
	r.html = "<b>" + sfTag(a, p) + "</b>"
	         "<p>Here is Stockfish's live reading of the position: " +
	         evalSentence(a, p, lvl) + (haveM ? ". Top move: <b>" + p.san(m) + "</b> (" + pvLine(p, a.lines[0].pv, lvl == Level::Beginner ? 4 : 6) + ")." : ".") + "</p>"
	         "<p>You can also ask: <i>What's the threat?</i>, <i>Best plan?</i>, <i>Is Nf3 good?</i>, or <i>Other options?</i></p>";
	return r;
}

inline AskAnswer answerWhyReview(const Review &r, Level lvl, bool withLine = true) {
	AskAnswer a;
	std::string sym = clsSymbol(r.cls);
	a.title = moveLabel(r) + (sym.empty() ? "" : sym) + " · " + r.cls;
	a.badgeColor = clsHexColor(r.cls);
	a.evalTag = (!r.evalBeforeShort.empty() && !r.evalAfterShort.empty() && isBadCls(r.cls))
	                ? "Stockfish " + r.evalBeforeShort + " → " + r.evalAfterShort
	                : (!r.evalAfterShort.empty() ? "Stockfish " + r.evalAfterShort : "Stockfish");
	a.evalBefore = r.evalBeforeShort;
	a.evalAfter = r.evalAfterShort;
	a.evalBeforePlain = r.evalBeforePlain;
	a.evalAfterPlain = r.evalAfterPlain;
	a.wpBefore = (int)std::lround(r.wpBest);
	a.wpAfter = (int)std::lround(r.wpPlayed);
	a.summary = !r.special.empty() ? (r.summary.empty() ? r.special : r.summary + " " + r.special) : r.summary;

	std::vector<std::string> analysis;
	for (auto &s : r.what) analysis.push_back(s);
	for (auto &s : r.why) analysis.push_back(s);
	if (!analysis.empty()) a.sections.push_back({isBadCls(r.cls) ? "What changed" : "Why it works", analysis});
	if (!r.fix.empty()) a.sections.push_back({"Stronger option", r.fix});
	if (!r.idea.empty()) a.sections.push_back({"Move ideas", r.idea});
	if (!r.lesson.empty() && lvl != Level::Advanced) a.sections.push_back({"Key principle", {r.lesson}});
	if (!r.think.empty()) a.sections.push_back({"Next time, ask yourself", {r.think}});

	if (!r.bestSteps.empty() && (isBadCls(r.cls) || r.afterSteps.empty())) {
		a.steps = r.bestSteps;
		a.previewFen = r.before.fen();
		a.previewUcis = r.bestPv;
	} else if (!r.afterSteps.empty()) {
		a.steps = r.afterSteps;
		a.previewFen = r.before.after(r.m).fen();
		a.previewUcis = r.afterPv;
	}
	std::string beforeFen = r.before.fen();
	for (size_t i = 0; i < r.alts.size() && i < 3; i++) {
		const auto &src = r.alts[i];
		AskAltLine al;
		al.rank = src.rank > 0 ? src.rank : (int)i + 1;
		al.isPlayed = src.isPlayed;
		al.san = src.san;
		al.eval = fmtEval(whitePov(src.score, r.mover));
		al.idea = src.idea;
		al.line = src.line;
		al.previewFen = beforeFen;
		al.pvUcis = src.pv;
		a.alts.push_back(al);
	}
	if (!r.theme.empty()) {
		if (auto *ti = themeInfo(r.theme)) {
			if (ti->lesson && *ti->lesson) {
				a.action = "lesson";
				a.arg = ti->lesson;
			}
		}
	}
	if (isBadCls(r.cls)) {
		a.followUps = {"What's the threat?", "Best plan", "Top 3 moves", "Give me a puzzle"};
	} else {
		a.followUps = {"What's the threat?", "Best plan", "Tactical scan"};
	}

	std::string h = "<b>" + moveLabel(r) + sym + " - " + r.cls + "</b>";
	if (!r.evalAfterPlain.empty()) h += "<p><i>" + r.evalBeforePlain + " → " + r.evalAfterPlain + "</i></p>";
	if (!r.summary.empty()) h += "<p>" + r.summary + "</p>";
	if (!r.special.empty()) h += "<p><i>" + r.special + "</i></p>";
	if (!analysis.empty()) h += bullets(analysis);
	if (!r.fix.empty()) h += "<p><b>Stronger option:</b></p>" + bullets(r.fix);
	if (!r.lesson.empty() && lvl != Level::Advanced) h += "<p><b>Lesson:</b> " + r.lesson + "</p>";
	if (!r.think.empty()) h += "<p><b>Ask yourself next time:</b> " + r.think + "</p>";
	(void)withLine;
	a.html = h;
	return a;
}

inline std::string reviewHtml(const Review &r, Level lvl, bool withLine = true) {
	return answerWhyReview(r, lvl, withLine).html;
}

} // namespace ch

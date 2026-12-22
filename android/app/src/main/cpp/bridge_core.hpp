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

inline std::string serializeSnapshot(const Session &s, bool coachReady, bool oppReady, const std::string &statusNote = "") {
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

	return J::Obj()
	    .kv("ok", true)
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
	Session session_;
	ManagedEngine coachEng_;
	ManagedEngine oppEng_;
	std::string enginePath_;
	std::string lastEngineError_;
	std::map<std::string, int> puzzleSessionFails_;

  public:
	void init(const std::string &filesDir) {
		std::lock_guard<std::mutex> lk(stateMu_);
		session_.setProgressDir(filesDir);
	}

	std::string startEngines(const std::string &stockfishPath, int threads, int hashMb) {
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			enginePath_ = stockfishPath;
			session_.threads = std::max(1, threads);
			session_.hashMb = std::max(16, hashMb);
		}
		std::string err1, err2;
		bool ok1 = coachEng_.start(stockfishPath, std::max(1, threads), std::max(16, hashMb), err1);
		bool ok2 = oppEng_.start(stockfishPath, 1, std::min(64, std::max(16, hashMb)), err2);
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			lastEngineError_ = ok1 ? (ok2 ? "" : err2) : err1;
			if (ok2) oppEng_.configureOpponentElo(session_.oppElo);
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
		session_.bumpGeneration();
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
		return serializeSnapshot(session_, c, o, note);
	}

	std::string newGameJson(bool playMode, int humanColor, int elo) {
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			session_.oppElo = std::max(800, std::min(3000, elo));
			session_.newGame(playMode ? Session::Mode::Play : Session::Mode::Free, humanColor);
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
			session_.depth = std::max(6, std::min(24, depth));
			restartNeeded = (session_.threads != std::max(1, threads) || session_.hashMb != std::max(16, hashMb));
			session_.threads = std::max(1, threads);
			session_.hashMb = std::max(16, hashMb);
			session_.oppMs = std::max(50, std::min(10000, oppMs));
			session_.oppElo = std::max(800, std::min(3000, oppElo));
			session_.liveCoaching = liveCoaching;
			session_.showArrows = showArrows;
			session_.explainTerms = explainTerms;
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
		session_.setLevel((Level)std::max(0, std::min(2, lvl)));
		return serializeSnapshot(session_, coachEng_.ready(), oppEng_.ready());
	}

	std::string legalMovesFromJson(int sq) {
		std::lock_guard<std::mutex> lk(stateMu_);
		auto ms = session_.legalMovesFrom(sq);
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
			applied = session_.applyUciMove(uci, user);
		}
		std::string snap = snapshotJson();
		if (!applied) return J::Obj().kv("ok", false).kv("error", "Illegal move").done();
		return snap;
	}

	std::string undoJson() {
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			session_.undo();
		}
		return snapshotJson();
	}

	std::string goToJson(int ply) {
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			session_.goTo(ply);
		}
		return snapshotJson();
	}

	std::string stepBackJson() {
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			session_.stepBack();
		}
		return snapshotJson();
	}

	std::string stepFwdJson() {
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			session_.stepFwd();
		}
		return snapshotJson();
	}

	std::string flipJson() {
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			session_.flipBoard();
		}
		return snapshotJson();
	}

	std::string toggleBestArrowJson() {
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			session_.showBestArrow = !session_.showBestArrow;
		}
		return snapshotJson();
	}

	std::string startPreviewJson(const std::string &kind, int ply, int altIndex) {
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			if (kind == "best") session_.startPreviewBest(ply);
			else if (kind == "played") session_.startPreviewPlayed(ply);
			else if (kind == "alt") session_.startPreviewAlt(ply, altIndex);
		}
		return snapshotJson();
	}

	std::string stepPreviewJson(int delta) {
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			session_.stepPreview(delta);
		}
		return snapshotJson();
	}

	std::string endPreviewJson() {
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			session_.endPreview();
		}
		return snapshotJson();
	}

	void cancelActiveWork() {
		session_.bumpGeneration();
	}

	// ---- engine-backed operations (must be called from background threads!)
	std::string requestOpponentMoveJson() {
		int gen, ms;
		std::string fen;
		size_t moveCount;
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			if (session_.mode != Session::Mode::Play || session_.gameOver || session_.pos.back().stm == session_.human) {
				return J::Obj().kv("ok", false).kv("skipped", true).done();
			}
			gen = session_.generation.load();
			ms = session_.oppMs;
			fen = session_.pos.back().fen();
			moveCount = session_.moves.size();
		}
		try {
			Position P;
			P.setFen(fen);
			Analysis a = oppEng_.analyseCached(P, 12, 1, ms);
			if (session_.generation.load() != gen || a.best.empty()) {
				return J::Obj().kv("ok", false).kv("cancelled", true).done();
			}
			std::lock_guard<std::mutex> lk(stateMu_);
			if (session_.generation.load() != gen || session_.moves.size() != moveCount) {
				return J::Obj().kv("ok", false).kv("cancelled", true).done();
			}
			if (!session_.applyUciMove(a.best, false)) {
				return J::errorJson("Engine produced invalid move: " + a.best);
			}
			return serializeSnapshot(session_, coachEng_.ready(), oppEng_.ready());
		} catch (const std::exception &e) {
			return J::errorJson(e.what());
		}
	}

	std::string reviewPlyJson(int ply) {
		int gen, dp;
		Position P, A;
		Move m;
		bool you;
		Level lv;
		ReviewCtx ctx;
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			if (ply < 0 || ply >= (int)session_.moves.size()) return J::errorJson("Ply out of range");
			gen = session_.generation.load();
			dp = session_.depth;
			P = session_.pos[ply];
			m = session_.moves[ply];
			A = P.after(m);
			you = (P.stm == session_.mySide());
			lv = session_.level;
			if (ply > 0) {
				ctx.hasPrev = true;
				ctx.prev = session_.moves[ply - 1];
				ctx.prevWasCapture = capturedType(session_.pos[ply - 1], session_.moves[ply - 1]) != 0;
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
			if (session_.generation.load() != gen) return J::Obj().kv("ok", false).kv("cancelled", true).done();
			session_.applySingleReview(ply, m, r, bw, aw);
			return serializeSnapshot(session_, coachEng_.ready(), oppEng_.ready());
		} catch (const std::exception &e) {
			return J::errorJson(e.what());
		}
	}

	std::string runFullReviewJson(const std::function<void(int, int)> &onProgress = nullptr) {
		int gen, dp;
		std::vector<Position> ps;
		std::vector<Move> mv;
		std::vector<char> youv;
		Level lv;
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			if (session_.moves.empty()) return J::errorJson("Nothing to review yet.");
			gen = session_.generation.load();
			dp = session_.depth;
			ps = session_.pos;
			mv = session_.moves;
			lv = session_.level;
			int side = session_.mySide();
			for (size_t i = 0; i < mv.size(); i++) youv.push_back(ps[i].stm == side ? 1 : 0);
		}
		try {
			AnalyseFn an = [this](const Position &p, int d, int mpv) { return coachEng_.analyseCached(p, d, mpv); };
			GameReview gr = reviewGame(
			    ps, mv, an, dp,
			    [&](size_t i) { return youv[i] ? Voice::youV(lv) : Voice::side(ps[i].stm, lv); },
			    [&](size_t i, size_t total) { if (onProgress) onProgress((int)i, (int)total); },
			    [&] { return session_.generation.load() != gen; });
			if (session_.generation.load() != gen || gr.reviews.size() != mv.size()) {
				return J::Obj().kv("ok", false).kv("cancelled", true).done();
			}
			std::lock_guard<std::mutex> lk(stateMu_);
			if (session_.generation.load() != gen) return J::Obj().kv("ok", false).kv("cancelled", true).done();
			session_.applyGameReview(mv, gr);
			return serializeSnapshot(session_, coachEng_.ready(), oppEng_.ready());
		} catch (const std::exception &e) {
			return J::errorJson(e.what());
		}
	}

	std::string getHintJson() {
		Position P;
		int dp, gen;
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			if (session_.previewing) session_.endPreview();
			P = session_.currentPosition();
			dp = session_.depth;
			gen = session_.generation.load();
		}
		if (P.legal().empty()) return J::errorJson("No legal moves.");
		try {
			Analysis a = coachEng_.analyseCached(P, dp, 1);
			std::lock_guard<std::mutex> lk(stateMu_);
			if (session_.generation.load() != gen) return J::Obj().kv("ok", false).kv("cancelled", true).done();
			HintResult hr = session_.buildHintFromAnalysis(P, a);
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
			    .kvRaw("snapshot", serializeSnapshot(session_, coachEng_.ready(), oppEng_.ready()))
			    .done();
		} catch (const std::exception &e) {
			return J::errorJson(e.what());
		}
	}

	std::string analyzePositionJson() {
		Position P;
		int dp, gen;
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			if (session_.previewing) session_.endPreview();
			P = session_.currentPosition();
			dp = session_.depth;
			gen = session_.generation.load();
		}
		try {
			Analysis a = coachEng_.analyseCached(P, dp, 3);
			std::lock_guard<std::mutex> lk(stateMu_);
			if (session_.generation.load() != gen) return J::Obj().kv("ok", false).kv("cancelled", true).done();
			PosAnalysisResult pr = session_.buildPositionAnalysis(P, a);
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
			    .kvRaw("snapshot", serializeSnapshot(session_, coachEng_.ready(), oppEng_.ready()))
			    .done();
		} catch (const std::exception &e) {
			return J::errorJson(e.what());
		}
	}

	std::string getThreatsJson() {
		std::lock_guard<std::mutex> lk(stateMu_);
		if (session_.previewing) session_.endPreview();
		session_.computeThreatsArrows();
		return J::Obj()
		    .kv("ok", true)
		    .kv("html", threatsHtml(session_.currentPosition()))
		    .kvRaw("snapshot", serializeSnapshot(session_, coachEng_.ready(), oppEng_.ready()))
		    .done();
	}

	std::string getSummaryJson() {
		std::lock_guard<std::mutex> lk(stateMu_);
		GameSummary gs = session_.buildSummary();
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
			if (!session_.loadPgnText(text, asSide, err)) return J::errorJson(err);
		}
		coachEng_.clearCache();
		return snapshotJson();
	}

	std::string loadFenJson(const std::string &fen) {
		std::string err;
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			if (!session_.loadFenText(fen, err)) return J::errorJson(err);
		}
		coachEng_.clearCache();
		return snapshotJson();
	}

	std::string exportPgnJson(bool annotated) {
		std::lock_guard<std::mutex> lk(stateMu_);
		if (!annotated) return J::Obj().kv("ok", true).kv("pgn", session_.exportPgnString()).done();
		std::string err;
		std::string pgn = session_.exportAnnotatedPgnString(err);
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
			           .kv("done", session_.progress.lessonsDone.count(l.id) > 0)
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
		    .kv("done", session_.progress.lessonsDone.count(l->id) > 0)
		    .kvRaw("pages", pages)
		    .done();
	}

	std::string completeLessonJson(const std::string &id) {
		std::lock_guard<std::mutex> lk(stateMu_);
		session_.progress.recordLesson(id);
		if (!session_.progress.path.empty()) session_.progress.save();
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
		for (const auto &kv : session_.progress.puzzles) if (kv.second.solved > 0) solved.insert(kv.first);
		if (!excludeId.empty()) solved.insert(excludeId);
		const Puzzle *p = pickPuzzle(theme, session_.progress.puzzleRating, solved, puzzleSessionFails_, session_.rng);
		if (!p) return J::errorJson("No puzzle available for theme: " + theme);
		return J::Obj()
		    .kv("ok", true)
		    .kv("userRating", session_.progress.puzzleRating)
		    .kv("streak", session_.progress.streak)
		    .kvRaw("puzzle", serializePuzzle(*p))
		    .done();
	}

	std::string getMistakePuzzlesJson() {
		std::lock_guard<std::mutex> lk(stateMu_);
		auto list = session_.mistakePuzzles();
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
		session_.progress.recordPuzzle(id, themes, solved, rating, hintsUsed);
		if (!session_.progress.path.empty()) session_.progress.save();
		return J::Obj()
		    .kv("ok", true)
		    .kv("puzzleRating", session_.progress.puzzleRating)
		    .kv("streak", session_.progress.streak)
		    .kv("bestStreak", session_.progress.bestStreak)
		    .done();
	}

	// ---- Quiz
	std::string generateQuizJson(const std::string &kind, int count) {
		std::lock_guard<std::mutex> lk(stateMu_);
		auto qs = makeQuiz(kind, std::max(1, std::min(15, count)), (int)session_.level, session_.rng);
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
		session_.progress.recordQuiz(kind, score, total);
		if (!session_.progress.path.empty()) session_.progress.save();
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
			P = session_.currentPosition();
			lv = session_.level;
			lastOp = session_.lastRecognizedOpening();
			progCopy = session_.progress;
			dp = session_.depth;
			int rp = session_.cursor - 1;
			if (rp >= 0 && rp < (int)session_.has.size() && session_.has[rp]) {
				selCopy = session_.reviews[rp];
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
		const auto &pr = session_.progress;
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
		bool ok = !session_.progress.path.empty() && session_.progress.save();
		return J::Obj().kv("ok", ok).done();
	}
};

} // namespace ch::bridge

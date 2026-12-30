// coach.hpp - turns engine numbers into verified, human explanations.
//
// Classification (win-probability based, like Lichess/chess.com):
//   Brilliant  a sound sacrifice (engine's top choice, still equal or better, real material given up)
//   Great      the only move that keeps the balance / the win (second-best move is clearly worse)
//   Best       the engine's first choice (or equal to it)
//   Excellent  loses < 2% win chance      Good  < 5%
//   Book       a known theory move
//   Inaccuracy 5-10%   Mistake 10-15%   Blunder > 15%   (capped one step when the position stays clearly won)
#pragma once
#include <array>
#include <cmath>
#include <cstdio>
#include <fstream>
#include <iomanip>
#include <iostream>

#include "book.hpp"
#include "knowledge.hpp"
#include "tactics.hpp"
#include "teach.hpp"

namespace ch {

// ------------------------------------------------------------------ UI (terminal)
namespace ui {
inline bool color = true, ascii = false;
inline std::string paint(const std::string &code, const std::string &s) { return color ? "\033[" + code + "m" + s + "\033[0m" : s; }
inline std::string bold(const std::string &s) { return paint("1", s); }
inline std::string dim(const std::string &s) { return paint("2", s); }
inline std::string red(const std::string &s) { return paint("1;31", s); }
inline std::string green(const std::string &s) { return paint("1;32", s); }
inline std::string yellow(const std::string &s) { return paint("1;33", s); }
inline std::string blue(const std::string &s) { return paint("1;34", s); }
inline std::string cyan(const std::string &s) { return paint("1;36", s); }
inline std::string magenta(const std::string &s) { return paint("1;35", s); }
} // namespace ui

inline void printBoard(const Position &p, bool whiteBottom = true, Move last = Move{}) {
	static const char *G[] = {" ", "\u265F", "\u265E", "\u265D", "\u265C", "\u265B", "\u265A"};
	bool asc = ui::ascii || !ui::color;
	std::cout << "\n";
	for (int i = 0; i < 8; i++) {
		int r = whiteBottom ? 7 - i : i;
		std::cout << " " << ui::dim(std::to_string(r + 1)) << " ";
		for (int j = 0; j < 8; j++) {
			int f = whiteBottom ? j : 7 - j, s = mk(f, r), pc = p.b[s];
			bool light = ((f + r) & 1) == 1;
			bool hl = !last.null() && (s == last.from || s == last.to);
			std::string cell = "   ";
			if (pc) {
				std::string g;
				if (asc) {
					char c = pieceLetter(typeOf(pc));
					g = std::string(1, pc > 0 ? c : (char)std::tolower(c));
				} else g = std::string(G[typeOf(pc)]) + "\xEF\xB8\x8E";
				cell = " " + g + " ";
			} else if (!ui::color) cell = " . ";
			if (ui::color) {
				std::string bg = hl ? (light ? "185" : "107") : (light ? "144" : "65");
				std::string fg = pc > 0 ? "1;38;5;231" : "38;5;16";
				std::cout << "\033[48;5;" << bg << ";" << fg << "m" << cell << "\033[0m";
			} else std::cout << cell;
		}
		std::cout << "\n";
	}
	std::cout << "    ";
	for (int j = 0; j < 8; j++) std::cout << " " << ui::dim(std::string(1, char('a' + (whiteBottom ? j : 7 - j)))) << " ";
	std::cout << "\n\n";
}

// ------------------------------------------------------------ formatting
inline std::string fmtEval(const Score &w) { // w = white point of view
	char buf[32];
	if (w.mate) {
		std::string n = std::abs(w.v) >= 1000 ? "" : std::to_string(std::abs(w.v));
		return std::string(w.v < 0 ? "-#" : "#") + n;
	}
	snprintf(buf, sizeof buf, "%+.2f", w.v / 100.0);
	return buf;
}
inline std::string evalWords(double wpForSide, const std::string &side, const std::string &other) {
	if (wpForSide >= 80) return side + " is winning";
	if (wpForSide >= 65) return side + " is clearly better";
	if (wpForSide >= 55) return side + " is slightly better";
	if (wpForSide > 45) return "the position is roughly equal";
	if (wpForSide > 35) return other + " is slightly better";
	if (wpForSide > 20) return other + " is clearly better";
	return other + " is winning";
}

// "White is clearly better (+1.8); White is up a knight or bishop in material"
inline std::string evalPlain(const Score &w, const Position &p, Level lvl = Level::Intermediate) {
	if (w.mate) {
		if (std::abs(w.v) >= 1000) return std::string("Checkmate - ") + (w.v > 0 ? "White" : "Black") + " wins";
		return std::string(w.v > 0 ? "White" : "Black") + " has a forced checkmate in " + std::to_string(std::abs(w.v));
	}
	std::string s = evalWords(winPct(w), "White", "Black");
	if (lvl != Level::Beginner) s += " (" + fmtEval(w) + ")";
	int md = matDiff(p, WHITE);
	if (md == 0) s += "; material is equal";
	else s += std::string("; ") + (md > 0 ? "White" : "Black") + " is up " + matWords(md);
	return s;
}

// ------------------------------------------------------------ classification
// Exact 12-label specification (priority 1..12):
//   1. Forced  2. Book  3. Brilliant  4. Great  5. Best  6. Miss
//   7. Tricky  8. Blunder  9. Mistake  10. Inaccuracy  11. Good  12. Excellent
inline const char *CLS_BRILLIANT = "Brilliant", *CLS_GREAT = "Great", *CLS_BEST = "Best", *CLS_EXCELLENT = "Excellent",
                  *CLS_GOOD = "Good", *CLS_BOOK = "Book", *CLS_FORCED = "Forced", *CLS_MISS = "Miss",
                  *CLS_TRICKY = "Tricky", *CLS_INACC = "Inaccuracy", *CLS_MISTAKE = "Mistake", *CLS_BLUNDER = "Blunder";

inline bool isBadCls(const std::string &c) {
	return c == CLS_INACC || c == CLS_MISTAKE || c == CLS_MISS || c == CLS_BLUNDER;
}
inline const char *clsSymbol(const std::string &c) {
	if (c == CLS_FORCED) return "\u25A1";
	if (c == CLS_BRILLIANT) return "!!";
	if (c == CLS_GREAT) return "!";
	if (c == CLS_BEST) return "\u2605";
	if (c == CLS_MISS) return "\u2715";
	if (c == CLS_TRICKY) return "!?";
	if (c == CLS_INACC) return "?!";
	if (c == CLS_MISTAKE) return "?";
	if (c == CLS_BLUNDER) return "??";
	return "";
}
inline std::string clsColor(const std::string &c) {
	if (c == CLS_FORCED) return ui::paint("1;38;5;248", c);
	if (c == CLS_BRILLIANT) return ui::paint("1;38;5;45", c);
	if (c == CLS_GREAT) return ui::paint("1;38;5;75", c);
	if (c == CLS_BEST || c == CLS_EXCELLENT) return ui::green(c);
	if (c == CLS_GOOD) return ui::cyan(c);
	if (c == CLS_BOOK) return ui::paint("1;38;5;180", c);
	if (c == CLS_TRICKY) return ui::magenta(c);
	if (c == CLS_INACC) return ui::yellow(c);
	if (c == CLS_MISTAKE) return ui::paint("1;38;5;208", c);
	if (c == CLS_MISS) return ui::paint("1;38;5;209", c);
	return ui::red(c);
}
inline std::string clsHexColor(const std::string &c) {
	if (c == CLS_FORCED) return "#95A5A6";
	if (c == CLS_BOOK) return "#A88865";
	if (c == CLS_BRILLIANT) return "#1BACA6";
	if (c == CLS_GREAT) return "#5C8BB0";
	if (c == CLS_BEST) return "#96BC4B";
	if (c == CLS_MISS) return "#FF7769";
	if (c == CLS_TRICKY) return "#9B59B6";
	if (c == CLS_BLUNDER) return "#CA3431";
	if (c == CLS_MISTAKE) return "#E58F2A";
	if (c == CLS_INACC) return "#F7C045";
	if (c == CLS_GOOD) return "#95AF8A";
	if (c == CLS_EXCELLENT) return "#96AF8B";
	return "#CA3431";
}
inline std::string clsBadgeText(const std::string &c) {
	if (c == CLS_FORCED) return "\u25A1";
	if (c == CLS_BOOK) return "\u2261";
	if (c == CLS_BRILLIANT) return "!!";
	if (c == CLS_GREAT) return "!";
	if (c == CLS_BEST) return "\u2605";
	if (c == CLS_MISS) return "\u2715";
	if (c == CLS_TRICKY) return "!?";
	if (c == CLS_BLUNDER) return "??";
	if (c == CLS_MISTAKE) return "?";
	if (c == CLS_INACC) return "?!";
	if (c == CLS_GOOD) return "\u2713";
	if (c == CLS_EXCELLENT) return "\u2713";
	return "";
}
inline double moveAccuracy(double drop) {
	double a = 103.1668 * std::exp(-0.04354 * drop) - 3.1669;
	return std::max(0.0, std::min(100.0, a));
}

// ------------------------------------------------------------------ Review
struct AltLine {
	Move move;
	int rank = 0;
	bool isPlayed = false;
	std::string san, idea, line;
	Score score; // mover's point of view
	double wp = 50;
	std::vector<std::string> pv;
};

struct Review {
	int ply = 0, mover = WHITE, fullmove = 1;
	Move m, best;
	std::string san, bestSan, cls, theme, bestLinePv;
	std::vector<std::string> themes;
	Score sBest, sPlayed; // mover's point of view
	double wpBest = 50, wpPlayed = 50, drop = 0, wpSecond = -1;
	bool isBest = false, onlyLegal = false, confirmed = false, missedMate = false, newForcedMate = false;
	int cpLoss = 0, legalCount = 0, sacPoints = 0;
	// structured explanation
	std::string summary;                     // one-sentence plain verdict
	std::string special;                     // why this move is brilliant / great / book
	std::vector<std::string> what, why, fix; // what happened / why it matters / what to play instead
	std::vector<std::string> threatsBefore;  // what the opponent was threatening before the move
	std::vector<std::string> threatsAfter;   // what the opponent threatens after the move
	std::vector<std::string> idea;           // what the move itself threatens
	std::string lesson, think;               // the principle, and a question to ask yourself next time
	std::string evalBeforePlain, evalAfterPlain;
	std::string evalBeforeShort, evalAfterShort;
	std::vector<std::string> terms, lines;
	std::vector<std::string> bestPv, afterPv;
	std::vector<PvStep> bestSteps, afterSteps;
	std::vector<AltLine> alts;
	// teaching helpers (teach.hpp) & opponent-error context
	std::vector<std::string> betterWalk, punishWalk;
	std::vector<CompareRow> compare;
	std::string prevOppErrorKind; // "", "missed_punishment", or "punished_blunder"
	// opening book
	bool book = false, leftBook = false;
	std::string openingName, eco, openingIdea;
	std::vector<std::string> theoryMoves;
	Position before;
	double accuracy() const {
		return (book || cls == CLS_FORCED || cls == CLS_BRILLIANT || cls == CLS_GREAT) ? 100.0 : moveAccuracy(drop);
	}
};

// Game accuracy as published by Lichess: the average of a volatility-weighted mean and a
// harmonic mean, so one blunder is not hidden by many easy moves.
inline double gameAccuracy(const std::vector<const Review *> &rv, int color) {
	if (rv.empty()) return 0.0;
	std::vector<double> w;
	w.reserve(rv.size() + 1);
	for (const auto *r : rv) w.push_back(r->mover == WHITE ? r->wpBest : 100.0 - r->wpBest);
	w.push_back(rv.back()->mover == WHITE ? rv.back()->wpPlayed : 100.0 - rv.back()->wpPlayed);
	int n = (int)rv.size(), win = std::max(2, std::min(8, n / 10));
	double sum = 0.0, weights = 0.0, inv = 0.0;
	int cnt = 0;
	for (int i = 0; i < n; i++) {
		if (rv[i]->mover != color) continue;
		int a = std::max(0, std::min(i - win / 2, (int)w.size() - win));
		int wEnd = std::min((int)w.size(), a + win);
		int wLen = std::max(1, wEnd - a);
		double mean = 0.0, var = 0.0;
		for (int j = a; j < wEnd; j++) mean += w[j] / wLen;
		for (int j = a; j < wEnd; j++) var += (w[j] - mean) * (w[j] - mean) / wLen;
		double k = std::max(0.5, std::min(12.0, std::sqrt(var)));
		double acc = rv[i]->accuracy();
		sum += acc * k;
		weights += k;
		inv += 1.0 / std::max(1.0, acc);
		cnt++;
	}
	return cnt && weights > 0.0 && inv > 0.0 ? (sum / weights + cnt / inv) / 2.0 : 0.0;
}

struct ReviewCtx {
	bool hasPrev = false, prevWasCapture = false;
	Move prev;
	// Previous move (opponent's) classification metrics for Miss / Great:
	bool prevDropKnown = false;
	double prevDrop = 0.0;
	bool prevNewForcedMate = false;
	double wpBeforeOppError = 50.0; // mover's win prob before opponent's error
	// Material already offered on mover's previous turn (for Brilliant exclusion):
	int prevOfferedMaterial = 0;
	std::array<int, 64> prevOfferedBySq{};
	bool hasPrevOfferedBySq = false;
};

struct TrickyInfo {
	std::string refutationSan;
	double oppGap = 0.0;
	Move bestMove;
	std::string bestSan;
	Score sBefore;
	Score sPlayed;
	double deepLoss = 0.0;
};

// Optional Tricky check callback (implements reference tricky_4c680330.py logic):
//   deepDepth: 14 for live play/review, 18 for full game review.
//   Runs deep MultiPV=2 check on `after` + hash-cleared depth-4 check to verify best reply isn't obvious.
using TrickyCheckFn = std::function<bool(const Position &before, const Move &played, const Position &after, int deepDepth, TrickyInfo *out)>;

inline bool isObviousCapture(const Position &P, const Move &m, bool hasPrev, bool prevWasCapture, const Move &prev) {
	int capT = capturedType(P, m);
	if (!capT) return false;
	// Recapture on the square where the opponent just captured
	if (hasPrev && prevWasCapture && m.to == prev.to) return true;
	// Capture of an undefended knight, bishop, rook or queen
	if (capT >= KNIGHT && capT <= QUEEN) {
		if (P.attackersOf(m.to, 1 - P.stm).empty()) return true;
	}
	return false;
}

inline bool isObviousReplyCapture(const Position &P, const Move &moverMove, const Position &after, const Move &reply) {
	int capT = capturedType(after, reply);
	if (!capT) return false;
	// Recapture on the square where the mover just captured
	if (capturedType(P, moverMove) != 0 && reply.to == moverMove.to) return true;
	// Taking an undefended non-pawn piece
	if (capT >= KNIGHT && capT <= QUEEN) {
		if (after.attackersOf(reply.to, 1 - after.stm).empty()) return true;
	}
	return false;
}

// Per-square SEE loss from any single legal opponent capture on `p` (all zeros if `mover` is in check).
inline std::array<int, 64> offeredMaterialBySquare(const Position &p, int mover) {
	std::array<int, 64> bySq{};
	bySq.fill(0);
	Position q = asIfToMove(p, 1 - mover);
	int ck = q.kingSq(mover);
	if (ck < 0 || q.attacked(ck, 1 - mover)) return bySq;
	for (auto &mv : q.legal()) {
		int ct = capturedType(q, mv);
		if (!ct || ct == KING) continue;
		int gain = see(q, mv);
		if (gain > bySq[mv.to]) bySq[mv.to] = gain;
	}
	return bySq;
}

// Estimate material the side `mover` currently leaves hanging on `p` (max SEE loss from any single opponent capture).
inline int offeredMaterialPoints(const Position &p, int mover) {
	auto bySq = offeredMaterialBySquare(p, mover);
	int best = 0;
	for (int v : bySq) if (v > best) best = v;
	return best;
}

inline void setPrevOffered(ReviewCtx &ctx, const Position &prevPosAfterMoverTurn, int mover) {
	ctx.prevOfferedBySq = offeredMaterialBySquare(prevPosAfterMoverTurn, mover);
	ctx.hasPrevOfferedBySq = true;
	int best = 0;
	for (int v : ctx.prevOfferedBySq) if (v > best) best = v;
	ctx.prevOfferedMaterial = best;
}

// Spec-exact sacrifice check: after `m`, can the opponent start an exchange that leaves `mover`
// at least 2 points of material down compared with before `m` (counting what `m` captured)?
// Material already on offer on `mover`'s previous turn (checked per target square) does not count again.
inline SacInfo detectImmediateSacrifice(const Position &P, const Move &m, const Position &A, const ReviewCtx &ctx) {
	SacInfo si;
	int mover = P.stm;
	int immediateGain = matDiff(A, mover) - matDiff(P, mover);
	for (auto &oppCap : A.legal()) {
		int ct = capturedType(A, oppCap);
		if (!ct || ct == KING) continue;
		int oppGain = see(A, oppCap);
		if (oppCap.to != m.to && ctx.hasPrevOfferedBySq && oppGain <= ctx.prevOfferedBySq[oppCap.to]) {
			continue;
		}
		int netLoss = oppGain - immediateGain;
		if (netLoss >= 2 && netLoss > si.points) {
			si.points = netLoss;
			si.piece = ct;
			si.square = oppCap.to;
			si.captureSan = A.san(oppCap);
		}
	}
	return si;
}

inline bool sameScore(const Score &a, const Score &b) {
	if (a.mate != b.mate) return false;
	return a.v == b.v;
}

inline std::vector<std::string> firstN(std::vector<std::string> v, size_t n) {
	if (v.size() > n) v.resize(n);
	return v;
}
inline std::string moveLabel(const Review &r) {
	return (r.mover == WHITE ? std::to_string(r.fullmove) + ". " : std::to_string(r.fullmove) + "... ") + r.san;
}
inline int phaseOf(const Position &P) { return P.full <= 10 && nonPawnMaterial(P) > 24 ? 0 : (nonPawnMaterial(P) <= 20 ? 2 : 1); }
inline std::string theoryList(const std::vector<std::string> &v) {
	std::string t;
	for (size_t i = 0; i < v.size() && i < 3; i++) t += (i ? ", " : "") + v[i];
	return t;
}

// -------------------------------------------------------- explain a mistake
// Fills r.what / r.why / r.fix / r.lesson / r.summary. Every material claim is checked against the
// engine's continuation and SEE; nothing is said about "hanging" pieces unless material is really lost.
inline void explainMistake(Review &r, const Position &P, const Line &bestLine, const Line &afterLine, const Voice &v) {
	int mover = P.stm;
	Position A = P.after(r.m);
	const std::string opp = v.O, oppP = v.O + "'s";
	auto &W = r.what;
	auto &Y = r.why;
	auto &F = r.fix;
	bool haveBest = !r.best.null();
	bool beg = v.lvl == Level::Beginner, adv = v.lvl == Level::Advanced;
	size_t pvLen = beg ? 4 : (adv ? 8 : 6);
	auto addFix = [&](bool withLine) {
		if (!haveBest) return;
		auto d = firstN(describeMove(P, r.best), 3);
		F.push_back("Better was " + r.bestSan + (d.empty() ? "." : ": it " + joinAnd(d) + "."));
		if (withLine && !bestLine.pv.empty()) F.push_back((beg ? "One good continuation: " : "The engine's idea: ") + pvLine(P, bestLine.pv, pvLen));
	};

	std::vector<Move> playedSeq{r.m}, bestSeq;
	for (auto &mv : pvMovesOf(A, afterLine.pv)) playedSeq.push_back(mv);
	bestSeq = pvMovesOf(P, bestLine.pv);
	int base = matDiff(P, mover);
	int netPlayed = settledDiff(playSettled(P, playedSeq, 3, 8), mover) - base;
	int netBest = settledDiff(playSettled(P, bestSeq, 3, 8), mover) - base;
	int lostVsBest = netBest - netPlayed;
	int need = r.drop >= 10 ? 1 : 2;

	// 1. missed forced mate
	if (r.sBest.mate && r.sBest.v > 0 && !(r.sPlayed.mate && r.sPlayed.v > 0)) {
		int n = r.sBest.v;
		r.summary = "A forced checkmate in " + std::to_string(n) + " was available with " + r.bestSan + ".";
		W.push_back("Stockfish found a forced checkmate line starting with " + pvLine(P, bestLine.pv, 2 * n - 1) + ".");
		Position M = playPv(P, bestLine.pv, 2 * n - 1);
		auto mp = matePattern(M);
		if (!mp.first.empty()) Y.push_back("The mating pattern ends with " + mp.first);
		Y.push_back("After " + r.san + ", the forced mate is no longer available" + (r.wpPlayed >= 70 ? ", though the position remains favourable." : " because " + oppP + " king gains time to find an escape square."));
		if (haveBest) F.push_back("Aim for " + r.bestSan + " and keep checking with forcing moves so the enemy king has no flight squares.");
		r.lesson = lessonFor("missed_mate");
		r.theme = "missed_mate";
		return;
	}
	// 2. allowed forced mate
	if (r.sPlayed.mate && r.sPlayed.v < 0 && r.sPlayed.v > -1000 && !(r.sBest.mate && r.sBest.v < 0)) {
		int n = -r.sPlayed.v;
		r.summary = "Allows a tactical mating sequence in " + std::to_string(n) + " moves; " + r.bestSan + " kept the king defended.";
		W.push_back("After " + r.san + ", Stockfish finds a forced mate for " + opp + ": " + pvLine(A, afterLine.pv, 2 * n - 1) + ".");
		Position M = playPv(A, afterLine.pv, 2 * n - 1);
		auto mp = matePattern(M);
		if (!mp.first.empty()) Y.push_back("The mating motif is " + mp.first);
		Feat fb = features(P, mover), fa = features(A, mover);
		int pt = typeOf(P.b[r.m.from]);
		Move km, kr;
		bool keyDone = false;
		if (afterLine.pv.size() >= 2 && findLegal(A, afterLine.pv[0], km)) {
			Position A2 = A.after(km);
			if (findLegal(A2, afterLine.pv[1], kr) && kr.to == km.to && capturedType(A2, kr) != 0 && A.b[km.to] == 0) {
				Y.push_back("The sequence begins with the deflection sacrifice " + A.san(km) + ", drawing the defender (" + pieceOn(A2, kr.from) + ") away from the king's shelter.");
				keyDone = true;
			}
		}
		if (!keyDone && !afterLine.pv.empty() && findLegal(A, afterLine.pv[0], km) && pt != KING && contains(P.attackersOf(km.to, mover), r.m.from) && !contains(A.attackersOf(km.to, mover), r.m.from)) {
			Y.push_back("The " + std::string(pieceName(pt)) + " on " + sqName(r.m.from) + " was covering " + sqName(km.to) + "; moving it leaves that key square open.");
			keyDone = true;
		}
		if (!keyDone) {
			if (fa.shield < fb.shield) Y.push_back("Advancing opens squares in the pawn shield around " + v.P + " king, creating tactical targets.");
			else Y.push_back("The king's defensive lines remain open to direct checks along the engine's continuation.");
			if (!afterLine.pv.empty() && findLegal(A, afterLine.pv[0], km)) {
				auto dd = firstN(describeMove(A, km), 2);
				if (!dd.empty()) Y.push_back("The counter-sequence starts with " + A.san(km) + ": it " + joinAnd(dd) + ".");
			}
		}
		addFix(true);
		r.lesson = lessonFor("allowed_mate");
		r.theme = "allowed_mate";
		return;
	}
	auto threatsNow = threatsAgainst(P, mover);

	// 3. material shifts along Stockfish's line
	if (!afterLine.pv.empty() && (netPlayed <= -2 || (lostVsBest >= 2 && netPlayed < netBest && netPlayed < 0) || (netPlayed <= -1 && r.drop >= 10))) {
		Move om;
		if (findLegal(A, afterLine.pv[0], om)) {
			int capT = capturedType(A, om);
			Position A2 = A.after(om);
			int lostPts = -netPlayed > 0 ? -netPlayed : lostVsBest;
			r.summary = "Concedes about " + matWords(lostPts) + " along Stockfish's line; " + r.bestSan + " kept material intact.";
			if (capT) {
				std::string tgt = std::string(pieceName(capT)) + " on " + sqName(om.to);
				auto defs = A.attackersOf(om.to, mover);
				auto atks = A.attackersOf(om.to, 1 - mover);
				bool defended = !defs.empty();
				int atkT = typeOf(A.b[om.from]);
				if (om.to == r.m.to) {
					bool capturedSomething = capturedType(P, r.m) != 0;
					r.summary = std::string("Places ") + v.P + " " + pieceName(capT) + " on " + sqName(om.to) + (defended ? ", where an unfavourable exchange concedes material." : " without a defender, allowing an uncompensated capture.");
					W.push_back(cap(v.P) + " " + std::string(pieceName(capT)) + " lands on " + sqName(om.to) + ", within range of " + oppP + " " + pieceName(atkT) + " on " + sqName(om.from) + ".");
					if (!defended) Y.push_back("Because " + sqName(om.to) + " has no friendly defender, " + opp + " can capture it cleanly.");
					else if (seeVal(atkT) < seeVal(capT)) Y.push_back("Although defended, the capturing " + std::string(pieceName(atkT)) + " has lower value than " + v.P + " " + pieceName(capT) + ", tipping the exchange.");
					else Y.push_back("The square has " + std::to_string(atks.size()) + " attacker(s) against " + std::to_string(defs.size()) + " defender(s), so the recapture sequence favours " + opp + ".");
					if (capturedSomething) Y.push_back("Capturing the " + std::string(pieceName(capturedType(P, r.m))) + " looked active, though the resulting tactics win more back for " + opp + ".");
					r.theme = capturedSomething ? "bad_trade" : "hung_piece";
				} else {
					bool wasThreat = false;
					for (auto &t : threatsNow) if (t.kind == "win" && t.target == om.to) wasThreat = true;
					bool lostDefender = !P.attackersOf(om.to, mover).empty() && defs.empty();
					if (lostPts > seeVal(capT) + 1) r.summary = "Opens a sequence conceding " + matWords(lostPts) + ", starting with the " + pieceName(capT) + " on " + sqName(om.to) + ".";
					else r.summary = std::string("Leaves ") + v.P + " " + pieceName(capT) + " on " + sqName(om.to) + (defended ? " short of defenders" : " undefended") + " (about " + matWords(lostPts) + ").";
					if (wasThreat) {
						W.push_back(cap(opp) + " already had a tactical threat against the " + tgt + ", which remains active after " + r.san + ".");
						Y.push_back("Responding by moving, defending, blocking, or counter-attacking neutralises the threat before pushing elsewhere.");
						r.theme = "ignored_threat";
					} else if (lostDefender) {
						W.push_back("The " + std::string(pieceName(typeOf(P.b[r.m.from]))) + " on " + sqName(r.m.from) + " was guarding " + v.P + " " + tgt + ".");
						Y.push_back("Once that defender steps away, the " + std::string(pieceName(capT)) + " on " + sqName(om.to) + " becomes a free target.");
						r.theme = "hung_piece";
					} else {
						W.push_back(cap(v.P) + " " + tgt + " becomes vulnerable along the continuation.");
						Y.push_back("On " + sqName(om.to) + ", " + std::to_string(atks.size()) + " attacker(s) outnumber " + std::to_string(defs.size()) + " defender(s).");
						r.theme = "hung_piece";
					}
					if (capturedType(P, r.m)) Y.push_back("Winning the " + std::string(pieceName(capturedType(P, r.m))) + " is outweighed by the counter-capture that follows.");
				}
			} else {
				auto fk = forkTargets(A2, 1 - mover, om.to);
				std::string rs = A.san(om);
				if (fk.size() >= 2) {
					W.push_back("Stockfish's reply " + rs + " sets up a fork from " + sqName(om.to) + ", targeting both the " + pieceOn(A2, fk[0]) + " and the " + pieceOn(A2, fk[1]) + ".");
					Y.push_back("Because two targets are attacked simultaneously, one can be rescued while the other stays exposed.");
				} else if (A2.inCheck()) {
					W.push_back("The reply " + rs + " delivers check first, then picks up material once the king responds.");
					Y.push_back("Checking moves are forcing and limit replies, so scanning opponent checks helps spot this resource early.");
				} else {
					W.push_back("The reply " + rs + " builds a forcing threat that gains material along the line.");
				}
				auto pb = findPins(A, 1 - mover), pa = findPins(A2, 1 - mover);
				for (auto &x : pa) {
					bool isNew = true;
					for (auto &y : pb) if (y.pinned == x.pinned && y.pinner == x.pinner) isNew = false;
					if (isNew) { Y.push_back(std::string("It also introduces a ") + (x.skewer ? "skewer" : "pin") + " on " + v.P + " " + pieceOn(A2, x.pinned) + ", restricting the defence."); break; }
				}
				r.theme = "allowed_tactic";
			}
			if (!afterLine.pv.empty()) W.push_back((beg ? "Expected engine reply: " : "Stockfish continuation: ") + pvLine(A, afterLine.pv, beg ? 4 : 5) + ".");
			addFix(true);
			r.lesson = lessonFor(r.theme);
			return;
		}
	}

	// 4. a missed tactical opportunity
	if (haveBest && lostVsBest >= need && netBest > netPlayed) {
		auto d = firstN(describeMove(P, r.best), 3);
		r.summary = "A concrete tactical chance was available: " + r.bestSan + " wins " + matWords(netBest - std::min(netPlayed, 0)) + ".";
		W.push_back("Stockfish points to " + r.bestSan + (d.empty() ? ", which wins material." : ", which " + joinAnd(d) + "."));
		Y.push_back("Following " + pvLine(P, bestLine.pv, pvLen) + " turns that tactic into a measurable advantage.");
		Y.push_back(r.san + " keeps the game solid, though it passes up that immediate tactical gain.");
		F.push_back("Consider " + r.bestSan + " to capitalise on the forcing sequence.");
		r.lesson = lessonFor("missed_tactic");
		r.theme = "missed_tactic";
		return;
	}

	// 5. positional / gradual balance shift
	double wb = r.wpBest, wp = r.wpPlayed;
	if (wb >= 70 && wp < 58) { r.summary = r.san + " eases the advantage; " + r.bestSan + " kept tighter control of the position."; r.theme = "conversion"; }
	else if (wb >= 45 && wp < 35) r.summary = r.san + " shifts an even balance toward " + opp + "; " + r.bestSan + " maintained equality.";
	else if (wb < 40) r.summary = "In a demanding position, " + r.bestSan + " offered firmer counterplay and resistance than " + r.san + ".";
	else if (r.cls == CLS_INACC) r.summary = r.san + " is playable, though " + r.bestSan + " is measurably more accurate.";
	else r.summary = r.san + " shifts expected score from " + std::to_string((int)std::lround(wb)) + "% to " + std::to_string((int)std::lround(wp)) + "%; " + r.bestSan + " kept stronger activity.";
	if (haveBest) {
		auto d = firstN(describeMove(P, r.best), 3);
		W.push_back("There is no immediate material loss, and Stockfish prefers " + r.bestSan + (d.empty() ? "." : ": it " + joinAnd(d) + "."));
		Feat fb = features(P.after(r.best), mover), fx = features(A, mover);
		for (auto &s : featureReasons(fb, fx, r.bestSan, r.san, v)) Y.push_back(s);
	}
	for (auto &s : flawsOf(P, r.m, v)) Y.push_back("Positional note: " + s + ".");
	if (!afterLine.pv.empty()) {
		Move om;
		if (findLegal(A, afterLine.pv[0], om)) {
			auto d = firstN(describeMove(A, om, capturedType(P, r.m) ? r.m.to : -1), 2);
			Y.push_back("After " + r.san + ", " + oppP + " strongest reply is " + A.san(om) + (d.empty() ? "." : ": it " + joinAnd(d) + "."));
		}
	}
	if (!threatsNow.empty()) {
		bool still = false;
		for (auto &t : threatsAgainst(A, mover)) for (auto &u : threatsNow) if (t.kind == u.kind && t.target == u.target) still = true;
		if (still) Y.push_back(cap(opp) + " keeps the idea of " + threatsNow[0].what + " available after " + r.san + ".");
	}
	if (Y.empty()) Y.push_back("The margin here comes from long-term piece harmony and planning rather than a single tactic: " + r.bestSan + " keeps wider activity and fewer loose squares.");
	if (!bestLine.pv.empty()) F.push_back((beg ? "Constructive plan: " : "Stockfish plan: ") + pvLine(P, bestLine.pv, pvLen));
	if (r.theme.empty()) {
		int ph = phaseOf(P);
		r.theme = ph == 0 ? "opening" : (ph == 2 ? "endgame" : "positional");
	}
	r.lesson = lessonFor(r.theme);
}

// ---------------------------------------------------- explain a good move
inline std::string compensationText(const Position &fin, int mover) {
	Feat fo = features(fin, 1 - mover), fm = features(fin, mover);
	std::vector<std::string> c;
	if (fo.kingAtk >= 3 || (fo.shield <= 1 && !fo.castled)) c.push_back("a strong attack on the enemy king");
	if (fm.mobility - fo.mobility >= 8) c.push_back("far more active pieces");
	if (fm.develop - fo.develop >= 2) c.push_back("a lead in development");
	return joinAnd(c);
}

inline void explainGoodMove(Review &r, const Position &P, const Voice &v, int recapSq = -1) {
	int mover = P.stm;
	Position A = P.after(r.m);
	bool beg = v.lvl == Level::Beginner;
	auto d = firstN(describeMove(P, r.m, recapSq), beg ? 2 : 3);
	for (auto &s : d) r.why.push_back(cap(s) + ".");
	for (auto &t : threatsAgainst(A, 1 - mover, 2)) r.idea.push_back("It " + t.text + ".");
	// only strong threats, and only for quiet moves, so the explanation is never a stretch
	bool quiet = !A.inCheck() && !capturedType(P, r.m) && !isCastle(P, r.m);
	if (quiet) {
		auto tb = threatsAgainst(P, mover), ta = threatsAgainst(A, mover);
		for (auto &t : tb) {
			if (t.kind != "mate" && t.gain < 3) continue;
			bool still = false;
			for (auto &u : ta) if (u.kind == t.kind && u.target == t.target) still = true;
			if (!still) { r.why.push_back("It deals with the threat of " + t.what + "."); break; }
		}
	}
	if (r.why.empty()) r.why.push_back("It keeps the position healthy without creating any weaknesses.");
	if (!r.isBest && r.drop >= 2 && !r.bestSan.empty()) {
		auto bd = firstN(describeMove(P, r.best), 2);
		r.fix.push_back("The engine slightly preferred " + r.bestSan + (bd.empty() ? "." : ", which " + joinAnd(bd) + "."));
	}
}

// ------------------------------------------------------- the main entry
inline Review reviewMove(const Position &P, const Move &m, const Analysis &before, const Analysis &after, const Voice &v,
                         const ReviewCtx &ctx = ReviewCtx{}, const TrickyCheckFn &trickyFn = nullptr, int trickyDepth = 14) {
	Review r;
	r.before = P;
	r.mover = P.stm;
	r.fullmove = P.full;
	r.m = m;
	r.san = P.san(m);
	Position A = P.after(m);
	r.legalCount = (int)P.legal().size();
	r.onlyLegal = r.legalCount == 1;
	Line bl = before.lines.empty() ? Line{} : before.lines[0];
	Line al = after.lines.empty() ? Line{} : after.lines[0];
	std::string bu = !before.best.empty() ? before.best : (bl.pv.empty() ? "" : bl.pv[0]);
	if (!bu.empty() && findLegal(P, bu, r.best)) r.bestSan = P.san(r.best);
	else r.best = Move{};
	bool isEngineTop = !r.best.null() && r.best == m;
	r.sBest = bl.score;
	// the played move's score: from the same multi-PV search when available (consistent), else from the next position
	r.sPlayed = al.score.neg();
	if (isEngineTop) r.sPlayed = bl.score;
	else
		for (size_t i = 1; i < before.lines.size(); i++)
			if (!before.lines[i].pv.empty() && before.lines[i].pv[0] == m.uci()) { r.sPlayed = before.lines[i].score; break; }
	// Spec: bestMove is the engine's #1 move OR any move with an identical score (same cp or same mate distance).
	r.isBest = isEngineTop || (!before.lines.empty() && sameScore(r.sPlayed, r.sBest));
	r.wpBest = winPct(r.sBest);
	r.wpPlayed = winPct(r.sPlayed);
	if (before.lines.size() >= 2 && !before.lines[1].pv.empty()) r.wpSecond = winPct(before.lines[1].score);
	r.drop = r.isBest ? 0 : std::max(0.0, r.wpBest - r.wpPlayed);
	auto clampcp = [](int x) { return std::max(-1000, std::min(1000, x)); };
	r.cpLoss = r.isBest ? 0 : std::max(0, clampcp(r.sBest.cp()) - clampcp(r.sPlayed.cp()));
	r.bestLinePv = pvLine(P, bl.pv, 6);
	r.bestPv = bl.pv;
	r.afterPv = al.pv;
	r.bestSteps = narratePv(P, bl.pv, v.lvl == Level::Beginner ? 4 : 6, (ctx.hasPrev && ctx.prevWasCapture) ? ctx.prev.to : -1);
	r.afterSteps = narratePv(A, al.pv, v.lvl == Level::Beginner ? 4 : 5, capturedType(P, m) ? m.to : -1);
	r.evalBeforeShort = fmtEval(whitePov(r.sBest, P.stm));
	r.evalAfterShort = fmtEval(whitePov(r.sPlayed, P.stm));
	r.evalBeforePlain = evalPlain(whitePov(r.sBest, P.stm), P, v.lvl);
	{ // material after the likely exchanges, so a pending recapture is not ignored
		size_t np = al.pv.size() >= 4 ? 4 : (al.pv.size() >= 2 ? 2 : al.pv.size());
		Position Em = playPv(A, al.pv, np);
		r.evalAfterPlain = evalPlain(whitePov(r.sPlayed, P.stm), Em, v.lvl);
	}

	// ---- opening book
	const Book &bk = Book::get();
	const BookEntry *be = bk.find(P), *ae = bk.find(A);
	if (ae && ae->ply > 0) {
		r.book = true;
		r.openingName = ae->name;
		r.eco = ae->eco;
		r.openingIdea = openingIdea(ae->name);
	} else if (be && be->ply > 0) {
		r.openingName = be->name;
		r.eco = be->eco;
		r.openingIdea = openingIdea(be->name);
	}
	if (be && !r.book && (be->ply > 0 || P.full == 1)) { r.leftBook = true; r.theoryMoves = be->next; }

	// ---- threats (static, SEE-verified)
	for (auto &t : threatsAgainst(P, P.stm)) r.threatsBefore.push_back(t.text);
	for (auto &t : threatsAgainst(A, P.stm)) r.threatsAfter.push_back(t.text);

	// ---- alternatives (all candidate lines returned by Stockfish MultiPV, including played move at its real rank)
	for (size_t i = 0; i < before.lines.size(); i++) {
		auto &l = before.lines[i];
		Move am;
		if (l.pv.empty() || !findLegal(P, l.pv[0], am)) continue;
		double w = winPct(l.score);
		AltLine a;
		a.move = am;
		a.rank = (int)i + 1;
		a.isPlayed = (am == m);
		a.san = P.san(am);
		a.score = l.score;
		a.wp = w;
		a.pv = l.pv;
		a.line = pvLine(P, l.pv, 6);
		auto d = firstN(describeMove(P, am), 2);
		a.idea = d.empty() ? "" : "it " + joinAnd(d);
		r.alts.push_back(a);
	}

	// ================= classification (exact priority 1..12) =================
	bool mating = A.inCheck() && A.legal().empty();
	bool facesMatePlayed = r.sPlayed.mate && r.sPlayed.v < 0;
	bool facesMateBest = r.sBest.mate && r.sBest.v < 0;
	r.newForcedMate = facesMatePlayed && !facesMateBest;
	if (r.sBest.mate && r.sBest.v > 0 && !(r.sPlayed.mate && r.sPlayed.v > 0)) r.missedMate = true;
	double d = r.drop;
	bool oppError = ctx.hasPrev && ctx.prevDropKnown && (ctx.prevDrop > 10.0 || ctx.prevNewForcedMate);
	bool bookEvalOk = r.book && !facesMatePlayed && r.sPlayed.cp() >= -150;

	SacInfo sac;
	TrickyInfo trickyInfo;
	std::string cls;

	// Priority 1: Forced (only one legal move)
	if (r.onlyLegal) {
		cls = CLS_FORCED;
	}
	// Priority 2: Book (matches ECO opening DB and eval >= -1.50 for mover)
	else if (bookEvalOk) {
		cls = CLS_BOOK;
	}
	// Priority 3: Brilliant (new sacrifice >= 2 pts, loss <= 2, >1 legal, wp >= 45, 2nd-best not mate or >= +6.0)
	else if (!mating && d <= 2.0 && r.legalCount > 1 && r.wpPlayed >= 45.0) {
		bool secondTooGood = false;
		if (before.lines.size() >= 2 && !before.lines[1].pv.empty()) {
			const Score &s2 = before.lines[1].score;
			if ((s2.mate && s2.v > 0) || (!s2.mate && s2.v >= 600)) secondTooGood = true;
		}
		if (!secondTooGood) {
			std::vector<Move> line{m};
			for (auto &mv : pvMovesOf(A, al.pv)) line.push_back(mv);
			SacInfo pvSac = detectSacrifice(P, line);
			SacInfo immSac = detectImmediateSacrifice(P, m, A, ctx);
			bool pvIsNew = pvSac.points >= 2 && (
			    pvSac.square == m.to ||
			    (pvSac.square >= 0 && ctx.hasPrevOfferedBySq && pvSac.points > ctx.prevOfferedBySq[pvSac.square]) ||
			    (!ctx.hasPrevOfferedBySq && pvSac.points > ctx.prevOfferedMaterial) ||
			    (pvSac.square < 0 && pvSac.points > ctx.prevOfferedMaterial)
			);
			if (immSac.points >= 2) {
				sac = immSac;
				sac.mateInLine = pvSac.mateInLine;
				// Mark declined if Stockfish's best reply avoids accepting a capture on the sacrificed square.
				bool oppAccepts = false;
				if (!al.pv.empty()) {
					Move firstReply;
					if (findLegal(A, al.pv[0], firstReply) && capturedType(A, firstReply) != 0 &&
					    (firstReply.to == sac.square || firstReply.to == m.to)) {
						oppAccepts = true;
					}
				}
				sac.declined = !oppAccepts && !pvIsNew;
			} else if (pvIsNew) {
				sac = pvSac;
			}
			if (sac.points >= 2) {
				cls = CLS_BRILLIANT;
				r.sacPoints = sac.points;
			}
		}
	}
	// Priority 4: Great (best move, not obvious capture, others lose >= 15 OR follows opp error & sole move keeping wp >= 70)
	if (cls.empty() && !mating && r.isBest && !isObviousCapture(P, m, ctx.hasPrev, ctx.prevWasCapture, ctx.prev)) {
		bool allOthersLose15 = (r.legalCount > 1 && r.wpSecond >= 0 && (r.wpBest - r.wpSecond) >= 15.0);
		bool onlyKeeps70 = (oppError && r.wpPlayed >= 70.0 && (r.wpSecond < 0 || r.wpSecond < 70.0));
		if (allOthersLose15 || onlyKeeps70) {
			cls = CLS_GREAT;
		}
	}
	// Priority 5: Best (engine #1 or identical score, > 1 legal move)
	if (cls.empty() && r.isBest && r.legalCount > 1) {
		cls = CLS_BEST;
	}
	// Priority 6: Miss (follows opp error, loss > 10, no new forced mate, wp >= pre-error wp - 5)
	if (cls.empty() && oppError && d > 10.0 && !r.newForcedMate && r.wpPlayed >= (ctx.wpBeforeOppError - 5.0)) {
		cls = CLS_MISS;
	}
	// Priority 7: Tricky (loss in [3, 12], no new forced mate, >= 2 opp replies, 2nd reply >= 25 worse, best reply not obvious)
	// When the regular analysis was constrained (shallower depth or time limit below trickyDepth),
	// check both shallow Best moves and borderline Excellent/Good/Inaccuracy/Mistake moves at full unconstrained trickyDepth.
	{
		int beforeD = before.lines.empty() ? 0 : before.lines[0].depth;
		int afterD = after.lines.empty() ? 0 : after.lines[0].depth;
		bool constrained = (beforeD < trickyDepth) || (afterD < trickyDepth);
		bool canCheckTricky = trickyFn && A.legal().size() >= 2 && (
		    (cls.empty() && (constrained ? (d <= 20.0) : (!r.isBest && d >= 3.0 && d <= 12.0 && !r.newForcedMate))) ||
		    (cls == CLS_BEST && constrained)
		);
		if (canCheckTricky && trickyFn(P, m, A, trickyDepth, &trickyInfo)) {
			r.isBest = false;
			if (!trickyInfo.bestMove.null()) {
				r.best = trickyInfo.bestMove;
				r.bestSan = trickyInfo.bestSan;
			}
			r.sBest = trickyInfo.sBefore;
			r.sPlayed = trickyInfo.sPlayed;
			r.wpBest = winPct(r.sBest);
			r.wpPlayed = winPct(r.sPlayed);
			r.drop = std::max(0.0, trickyInfo.deepLoss);
			auto clampcp = [](int x) { return std::max(-1000, std::min(1000, x)); };
			r.cpLoss = std::max(0, clampcp(r.sBest.cp()) - clampcp(r.sPlayed.cp()));
			r.evalBeforeShort = fmtEval(whitePov(r.sBest, P.stm));
			r.evalAfterShort = fmtEval(whitePov(r.sPlayed, P.stm));
			cls = CLS_TRICKY;
		}
	}
	// Priority 8: Blunder (loss > 20 or new forced mate)
	if (cls.empty() && (d > 20.0 || r.newForcedMate)) {
		cls = CLS_BLUNDER;
	}
	// Priority 9: Mistake (loss > 10 up to 20)
	else if (cls.empty() && d > 10.0) {
		cls = CLS_MISTAKE;
	}
	// Priority 10: Inaccuracy (loss > 5 up to 10)
	else if (cls.empty() && d > 5.0) {
		cls = CLS_INACC;
	}
	// Priority 11: Good (loss > 2 up to 5)
	else if (cls.empty() && d > 2.0) {
		cls = CLS_GOOD;
	}
	// Priority 12: Excellent (not best move, loss <= 2)
	else if (cls.empty()) {
		cls = CLS_EXCELLENT;
	}
	r.cls = cls;

	// ================= explanations =================
	bool bad = isBadCls(cls);
	if (bad) {
		explainMistake(r, P, bl, al, v);
		if (cls == CLS_MISS) {
			r.summary = "A missed chance: " + v.O + " just slipped, and " + r.bestSan + " would have punished it.";
			r.special = "You kept the position intact, but " + r.bestSan + " capitalized on the previous error.";
			r.themes.push_back("missed_tactic");
		}
	} else {
		explainGoodMove(r, P, v, (ctx.hasPrev && ctx.prevWasCapture) ? ctx.prev.to : -1);
		if (cls == CLS_FORCED) {
			r.summary = "Forced — the only legal move available.";
		} else if (cls == CLS_BRILLIANT) {
			std::string gives = sac.piece ? std::string("the ") + pieceName(sac.piece) + (sac.square >= 0 ? " on " + sqName(sac.square) : "") : matWords(sac.points);
			r.summary = "A brilliant move: " + v.S + (v.you ? " give up " : " gives up ") + matWords(sac.points) + " on purpose - and the engine confirms it is best.";
			if (sac.declined && !sac.captureSan.empty()) {
				r.special = r.san + " offers " + gives + ", something most players would reject at first sight. If " + v.O + " takes with " + sac.captureSan + ", " + (v.you ? std::string("you stay") : v.S + " stays") + " down " + matWords(sac.points) + ", and Stockfish confirms the sacrifice is sound.";
			} else {
				r.special = r.san + " offers " + gives + ", something most players would reject at first sight. It is a real sacrifice: along the engine's main line " + (v.you ? std::string("you stay") : v.S + " stays") + " about " + matWords(sac.points) + " down" + (sac.mateInLine ? " until the checkmate." : " at the end of the sequence.");
			}
			size_t pvl = v.lvl == Level::Beginner ? 5 : 8;
			if (sac.mateInLine) {
				Position M = playPv(P, bl.pv, 40);
				auto mp = matePattern(M);
				r.why.insert(r.why.begin(), "It works because it leads to a forced checkmate: " + pvLine(P, bl.pv, 14) + ".");
				if (!mp.first.empty()) r.why.insert(r.why.begin() + 1, "The finish is " + mp.first);
			} else {
				std::vector<Move> full{m};
				for (auto &mv : pvMovesOf(A, al.pv)) full.push_back(mv);
				Position E = playSettled(P, full, 4, 8);
				std::string comp = compensationText(E, P.stm);
				r.why.insert(r.why.begin(), "The sacrifice works because of what you get in return" + (comp.empty() ? std::string(": the engine's line keeps the position in your favour even without the material.") : ": " + comp + "."));
				r.why.push_back("Main line: " + pvLine(P, bl.pv, pvl) + ".");
			}
			r.lesson = "A sacrifice is only good when you can see what it buys - a mate, a winning attack, regained material. Before you give up a piece, calculate the forcing replies to the end; if one defence refutes it, don't play it.";
			r.themes.push_back("sacrifice");
		} else if (cls == CLS_GREAT) {
			bool saves = r.wpBest < 60;
			std::string second;
			Move sm;
			bool haveSm = before.lines.size() >= 2 && !before.lines[1].pv.empty() && findLegal(P, before.lines[1].pv[0], sm);
			if (haveSm) {
				second = " The next best move, " + P.san(sm) + ", already drops " + v.P + " winning chances from " + std::to_string((int)std::lround(r.wpBest)) + "% to " + std::to_string((int)std::lround(r.wpSecond)) + "%";
				second += " (the engine expects " + pvLine(P, before.lines[1].pv, 4) + ").";
			}
			r.summary = saves ? "A great move: the only move that keeps the balance." : "A great move: the only move that keeps the advantage.";
			r.special = r.san + " was critical - the alternatives let the position slip." + second;
			if (haveSm) {
				Position S = P.after(sm);
				for (auto &t : threatsAgainst(P, P.stm)) {
					if (t.kind != "mate" && t.gain < 3) continue;
					bool leftByBest = false, leftBySecond = false;
					for (auto &u : threatsAgainst(A, P.stm)) if (u.kind == t.kind && u.target == t.target) leftByBest = true;
					for (auto &u : threatsAgainst(S, P.stm)) if (u.kind == t.kind && u.target == t.target) leftBySecond = true;
					if (!leftByBest && leftBySecond) {
						for (size_t i = 0; i < r.why.size(); i++) if (r.why[i].rfind("It deals with the threat", 0) == 0) { r.why.erase(r.why.begin() + i); break; }
						r.why.insert(r.why.begin(), "It parries the threat of " + t.what + ", which " + P.san(sm) + " would leave in place.");
						break;
					}
				}
			}
			r.lesson = "Great moves are usually found by asking what the opponent threatens and then looking for the ONE move that answers it. Check the opponent's best idea before playing your own.";
		} else if (cls == CLS_BOOK) {
			std::string evalTag = fmtEval(whitePov(r.sPlayed, P.stm));
			std::string moverEval = evalWords(r.wpPlayed, colorName(P.stm), colorName(1 - P.stm));
			r.summary = "Book move" + (r.openingName.empty() ? std::string("") : " in the " + r.openingName) + " — Stockfish evaluates this at " + evalTag + ".";
			r.special = (r.openingName.empty() ? "Known ECO opening theory" : r.openingName + (r.eco.empty() ? "" : " (" + r.eco + ")")) + " · " + cap(moverEval) + " (" + evalTag + ").";
			if (!r.isBest && !r.bestSan.empty() && r.drop >= 3.0) {
				r.fix.push_back("Engine note: Stockfish rates " + r.bestSan + " higher (" + fmtEval(whitePov(r.sBest, P.stm)) + "), though " + r.san + " remains established theory.");
			} else if (r.isBest) {
				r.why.insert(r.why.begin(), "Stockfish agrees this is also the top engine choice (" + evalTag + ").");
			}
		} else if (cls == CLS_TRICKY) {
			r.summary = "A tricky practical try! Only one non-obvious reply keeps the edge for " + v.O + ".";
			std::string ref = trickyInfo.refutationSan.empty() ? "the engine's lone refutation" : trickyInfo.refutationSan;
			r.special = "A deep Stockfish check (d" + std::to_string(trickyDepth) + ") shows " + ref + " is the only strong answer (2nd-best reply drops " + std::to_string((int)std::lround(trickyInfo.oppGap)) + "% win chance).";
			if (!r.bestSan.empty() && !r.isBest) {
				r.fix.push_back("Objectively safest was " + r.bestSan + " (" + fmtEval(whitePov(r.sBest, P.stm)) + "), though " + r.san + " poses real practical problems.");
			}
			r.lesson = "Tricky moves can score well in practical play, especially under time pressure—just be ready if your opponent finds the narrow refutation.";
		} else if (cls == CLS_BEST) {
			r.summary = mating ? "Checkmate!" : "The best move - the engine's first choice.";
		} else if (cls == CLS_EXCELLENT) r.summary = "Excellent - practically as good as the very best move.";
		else r.summary = "A good, solid move" + (r.drop >= 2 && !r.bestSan.empty() ? ", although " + r.bestSan + " was slightly more accurate." : ".");
	}
	if (r.leftBook && !r.theoryMoves.empty()) r.fix.push_back((bad ? "Opening theory here plays " : "You left the opening book here; theory continued with ") + theoryList(r.theoryMoves) + ".");
	// level adaptation
	if (v.lvl == Level::Beginner) {
		r.what = firstN(r.what, 2);
		r.why = firstN(r.why, 3);
		r.fix = firstN(r.fix, 2);
	}
	if (r.theme.empty() && bad) r.theme = "positional";
	if (!r.theme.empty()) { r.themes.push_back(r.theme); r.think = thinkPrompt(r.theme); }
	if (v.lvl == Level::Advanced && !bad && cls != CLS_BRILLIANT && cls != CLS_TRICKY) r.lesson.clear();
	for (auto &s : r.what) r.lines.push_back(s);
	for (auto &s : r.why) r.lines.push_back(s);
	for (auto &s : r.fix) r.lines.push_back(s);
	if (!r.lesson.empty()) r.lines.push_back(r.lesson);
	// Move-by-move walkthroughs and comparison table (teach.hpp)
	size_t walk = v.lvl == Level::Beginner ? 4 : (v.lvl == Level::Intermediate ? 6 : 8);
	if (!r.best.null() && !r.isBest && r.drop >= 2.0) {
		r.betterWalk = walkLine(P, pvMovesOf(P, r.bestPv), walk);
		r.compare = compareMoves(P, m, r.best);
	}
	if (bad) {
		std::vector<Move> seq{m};
		for (auto &mv : pvMovesOf(A, r.afterPv)) seq.push_back(mv);
		r.punishWalk = walkLine(P, seq, walk + 1);
	}
	if (ctx.hasPrev && ctx.prevDropKnown) {
		if (ctx.prevDrop >= 10.0 && !r.isBest && r.drop >= 5.0) r.prevOppErrorKind = "missed_punishment";
		else if (ctx.prevDrop > 20.0 && r.isBest && r.drop < 1.0) r.prevOppErrorKind = "punished_blunder";
	}
	r.terms = termsIn(r.lines);
	return r;
}

// ------------------------------------------------------ review pipeline
using AnalyseFn = std::function<Analysis(const Position &, int depth, int mpv)>;

inline Analysis evalPosition(Engine &e, const Position &p, int depth, int ms, int mpv = 1) {
	if (p.legal().empty()) {
		Analysis a;
		Line l;
		if (p.inCheck()) { l.score.mate = true; l.score.v = -1000; }
		a.lines.push_back(l);
		return a;
	}
	return e.analyse(p.fen(), depth, ms, mpv);
}

// Pass the turn (null move) so Stockfish can compute the opponent's real threat.
inline bool makeNullMove(const Position &p, Position &out) {
	if (p.inCheck()) return false;
	Position n = p;
	n.stm = 1 - p.stm;
	n.ep = -1;
	n.half = p.half + 1;
	if (p.stm == BLACK) n.full = p.full + 1;
	if (n.inCheck()) return false;
	out = n;
	return true;
}

// Review one move. Brilliant/Great candidates are verified with a deeper search before they are awarded.
inline Review reviewOne(const Position &P, const Move &m, const AnalyseFn &an, int depth, const Voice &v,
                        const ReviewCtx &ctx = ReviewCtx{}, int mpv = 3,
                        const TrickyCheckFn &trickyFn = nullptr, int trickyDepth = 14) {
	int k = std::max(1, std::min(5, mpv));
	Position A = P.after(m);
	Review r = reviewMove(P, m, an(P, depth, k), an(A, depth, k), v, ctx, trickyFn, trickyDepth);
	if (r.cls == CLS_BRILLIANT || r.cls == CLS_GREAT) {
		int d2 = std::min(depth + 4, 24);
		Review r2 = reviewMove(P, m, an(P, d2, k), an(A, d2, k), v, ctx, trickyFn, trickyDepth);
		r2.confirmed = true;
		r = r2;
	}
	return r;
}

struct GameReview {
	std::vector<Review> reviews;
	std::vector<Score> evalWhite; // per position, white point of view
};

inline GameReview reviewGame(const std::vector<Position> &ps, const std::vector<Move> &mv, const AnalyseFn &an, int depth, const std::function<Voice(size_t)> &voiceOf,
                             const std::function<void(size_t, size_t)> &progress = nullptr, const std::function<bool()> &cancelled = nullptr, int mpv = 3,
                             const TrickyCheckFn &trickyFn = nullptr, int trickyDepth = 18) {
	int k = std::max(1, std::min(5, mpv));
	GameReview g;
	g.reviews.reserve(mv.size());
	g.evalWhite.reserve(ps.size());
	for (size_t i = 0; i < mv.size(); i++) {
		if (cancelled && cancelled()) return g;
		ReviewCtx ctx;
		if (i > 0) {
			const auto &prev = g.reviews[i - 1];
			ctx.hasPrev = true;
			ctx.prev = mv[i - 1];
			ctx.prevWasCapture = capturedType(ps[i - 1], mv[i - 1]) != 0;
			ctx.prevDropKnown = true;
			ctx.prevDrop = prev.drop;
			ctx.prevNewForcedMate = prev.newForcedMate;
			// Mover's win probability before opponent's previous error = 100 - opponent's wpBest
			ctx.wpBeforeOppError = 100.0 - prev.wpBest;
		}
		if (i >= 2) {
			// Material already offered on this player's own previous turn (after ply i-2)
			setPrevOffered(ctx, ps[i - 1], ps[i].stm);
		}
		Review r = reviewOne(ps[i], mv[i], an, depth, voiceOf(i), ctx, k, trickyFn, trickyDepth);
		r.ply = (int)i;
		g.reviews.push_back(r);
		g.evalWhite.push_back(whitePov(r.sBest, ps[i].stm));
		if (progress) progress(i + 1, mv.size());
	}
	if (!g.reviews.empty() && ps.size() > mv.size()) {
		g.evalWhite.push_back(whitePov(g.reviews.back().sPlayed, ps[mv.size() - 1].stm));
	}
	return g;
}

} // namespace ch

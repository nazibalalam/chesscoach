// coach_classification.hpp - eval formatting, move classification constants, Review model, accuracy, context helpers.
#pragma once
#include <array>
#include <cmath>
#include <cstdio>
#include <fstream>
#include <iomanip>

#include "../engine/book.hpp"
#include "knowledge.hpp"
#include "tactics.hpp"
#include "teach.hpp"

namespace ch {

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


} // namespace ch

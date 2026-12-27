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
#include <cmath>
#include <cstdio>
#include <fstream>
#include <iomanip>
#include <iostream>

#include "book.hpp"
#include "knowledge.hpp"
#include "tactics.hpp"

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
inline const char *CLS_BRILLIANT = "Brilliant", *CLS_GREAT = "Great", *CLS_BEST = "Best", *CLS_EXCELLENT = "Excellent",
                  *CLS_GOOD = "Good", *CLS_BOOK = "Book", *CLS_INACC = "Inaccuracy", *CLS_MISTAKE = "Mistake", *CLS_BLUNDER = "Blunder";

inline bool isBadCls(const std::string &c) { return c == CLS_INACC || c == CLS_MISTAKE || c == CLS_BLUNDER; }
inline const char *clsSymbol(const std::string &c) {
	if (c == CLS_BRILLIANT) return "!!";
	if (c == CLS_GREAT) return "!";
	if (c == CLS_INACC) return "?!";
	if (c == CLS_MISTAKE) return "?";
	if (c == CLS_BLUNDER) return "??";
	return "";
}
inline std::string clsColor(const std::string &c) {
	if (c == CLS_BRILLIANT) return ui::paint("1;38;5;45", c);
	if (c == CLS_GREAT) return ui::paint("1;38;5;75", c);
	if (c == CLS_BEST || c == CLS_EXCELLENT) return ui::green(c);
	if (c == CLS_GOOD) return ui::cyan(c);
	if (c == CLS_BOOK) return ui::paint("1;38;5;180", c);
	if (c == CLS_INACC) return ui::yellow(c);
	if (c == CLS_MISTAKE) return ui::paint("1;38;5;208", c);
	return ui::red(c);
}
inline double moveAccuracy(double drop) {
	double a = 103.1668 * std::exp(-0.04354 * drop) - 3.1669;
	return std::max(0.0, std::min(100.0, a));
}

// ------------------------------------------------------------------ Review
struct AltLine {
	Move move;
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
	bool isBest = false, onlyLegal = false, confirmed = false, missedMate = false;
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
	std::vector<std::string> terms, lines;
	std::vector<std::string> bestPv, afterPv;
	std::vector<AltLine> alts;
	// opening book
	bool book = false, leftBook = false;
	std::string openingName, eco, openingIdea;
	std::vector<std::string> theoryMoves;
	Position before;
	double accuracy() const { return (book || cls == CLS_BRILLIANT || cls == CLS_GREAT) ? 100.0 : moveAccuracy(drop); }
};

struct ReviewCtx {
	bool hasPrev = false, prevWasCapture = false;
	Move prev;
};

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
		r.summary = v.S + " missed a forced checkmate in " + std::to_string(n) + ".";
		W.push_back(v.S + " had checkmate by force: " + pvLine(P, bestLine.pv, 2 * n - 1) + ".");
		Position M = playPv(P, bestLine.pv, 2 * n - 1);
		auto mp = matePattern(M);
		if (!mp.first.empty()) Y.push_back("The finish is " + mp.first);
		Y.push_back("After " + r.san + " the forced win is gone" + (r.wpPlayed >= 70 ? ", although the position is still good." : " - " + oppP + " king gets time to escape."));
		if (haveBest) F.push_back("Play " + r.bestSan + ", and keep giving forcing moves that leave the king no safe square.");
		r.lesson = lessonFor("missed_mate");
		r.theme = "missed_mate";
		return;
	}
	// 2. walked into mate
	if (r.sPlayed.mate && r.sPlayed.v < 0 && r.sPlayed.v > -1000 && !(r.sBest.mate && r.sBest.v < 0)) {
		int n = -r.sPlayed.v;
		r.summary = "This move walks into a forced checkmate in " + std::to_string(n) + ".";
		W.push_back("After " + r.san + ", " + opp + " mates by force: " + pvLine(A, afterLine.pv, 2 * n - 1) + ".");
		Position M = playPv(A, afterLine.pv, 2 * n - 1);
		auto mp = matePattern(M);
		if (!mp.first.empty()) Y.push_back("The finish is " + mp.first);
		Feat fb = features(P, mover), fa = features(A, mover);
		int pt = typeOf(P.b[r.m.from]);
		Move km, kr;
		bool keyDone = false;
		if (afterLine.pv.size() >= 2 && findLegal(A, afterLine.pv[0], km)) {
			Position A2 = A.after(km);
			if (findLegal(A2, afterLine.pv[1], kr) && kr.to == km.to && capturedType(A2, kr) != 0 && A.b[km.to] == 0) {
				Y.push_back("The mate starts with the sacrifice " + A.san(km) + ": the only piece that can take it (" + pieceOn(A2, kr.from) + ") is dragged away from its post, and then the king has no defence.");
				keyDone = true;
			}
		}
		if (!keyDone && !afterLine.pv.empty() && findLegal(A, afterLine.pv[0], km) && pt != KING && contains(P.attackersOf(km.to, mover), r.m.from) && !contains(A.attackersOf(km.to, mover), r.m.from)) {
			Y.push_back("The " + std::string(pieceName(pt)) + " on " + sqName(r.m.from) + " was guarding " + sqName(km.to) + "; moving it left that square without a defender.");
			keyDone = true;
		}
		if (!keyDone) {
			if (fa.shield < fb.shield) Y.push_back("The move thinned out the pawn shield in front of " + v.P + " king, which makes the mating attack possible.");
			else Y.push_back("The move did not deal with the danger around " + v.P + " king.");
			if (!afterLine.pv.empty() && findLegal(A, afterLine.pv[0], km)) {
				auto dd = firstN(describeMove(A, km), 2);
				if (!dd.empty()) Y.push_back("The attack begins with " + A.san(km) + ": it " + joinAnd(dd) + ".");
			}
		}
		addFix(true);
		r.lesson = lessonFor("allowed_mate");
		r.theme = "allowed_mate";
		return;
	}
	auto threatsNow = threatsAgainst(P, mover);

	// 3. material is really lost along the engine's line
	if (!afterLine.pv.empty() && (netPlayed <= -2 || (lostVsBest >= 2 && netPlayed < netBest && netPlayed < 0) || (netPlayed <= -1 && r.drop >= 10))) {
		Move om;
		if (findLegal(A, afterLine.pv[0], om)) {
			int capT = capturedType(A, om);
			Position A2 = A.after(om);
			int lostPts = -netPlayed > 0 ? -netPlayed : lostVsBest;
			r.summary = "This move costs " + matWords(lostPts) + ".";
			if (capT) {
				std::string tgt = std::string(pieceName(capT)) + " on " + sqName(om.to);
				auto defs = A.attackersOf(om.to, mover);
				auto atks = A.attackersOf(om.to, 1 - mover);
				bool defended = !defs.empty();
				int atkT = typeOf(A.b[om.from]);
				if (om.to == r.m.to) {
					bool capturedSomething = capturedType(P, r.m) != 0;
					r.summary = std::string("This move ") + (defended ? "puts " : "hangs ") + v.P + " " + pieceName(capT) + (defended ? " where it is lost in an exchange." : " - it can be captured for free.");
					W.push_back(cap(v.P) + " " + std::string(pieceName(capT)) + " lands on " + sqName(om.to) + ", where " + oppP + " " + pieceName(atkT) + " on " + sqName(om.from) + " can capture it.");
					if (!defended) Y.push_back("Nothing protects that square, so the piece is simply lost.");
					else if (seeVal(atkT) < seeVal(capT)) Y.push_back("It is protected, but the capturing " + std::string(pieceName(atkT)) + " is worth less than your " + pieceName(capT) + ", so the exchange loses material.");
					else Y.push_back("The square is attacked " + std::to_string(atks.size()) + " time(s) and defended " + std::to_string(defs.size()) + " time(s); after all the captures " + v.S + " ends up behind in material.");
					if (capturedSomething) Y.push_back("Taking the " + std::string(pieceName(capturedType(P, r.m))) + " looked tempting, but it cost more than it won (a \"poisoned\" capture).");
					r.theme = capturedSomething ? "bad_trade" : "hung_piece";
				} else {
					bool wasThreat = false;
					for (auto &t : threatsNow) if (t.kind == "win" && t.target == om.to) wasThreat = true;
					bool lostDefender = !P.attackersOf(om.to, mover).empty() && defs.empty();
					if (lostPts > seeVal(capT) + 1) r.summary = "This move costs " + matWords(lostPts) + ": " + opp + " starts by winning the " + pieceName(capT) + " on " + sqName(om.to) + " and more follows.";
					else r.summary = std::string("This move leaves ") + v.P + " " + pieceName(capT) + " " + (defended ? "insufficiently protected" : "hanging") + " - it costs " + matWords(lostPts) + ".";
					if (wasThreat) {
						W.push_back(cap(opp) + " was already threatening to win the " + tgt + ", and " + r.san + " did not deal with it.");
						Y.push_back("When a piece is attacked you must move it, protect it, block the attack or counter-attack with something bigger - " + r.san + " did none of these.");
						r.theme = "ignored_threat";
					} else if (lostDefender) {
						W.push_back("The " + std::string(pieceName(typeOf(P.b[r.m.from]))) + " you just moved was protecting " + v.P + " " + tgt + ".");
						Y.push_back("With its protector gone, the " + std::string(pieceName(capT)) + " on " + sqName(om.to) + " can be captured for free.");
						r.theme = "hung_piece";
					} else {
						W.push_back(cap(v.P) + " " + tgt + " becomes a target after this move.");
						Y.push_back("The square " + sqName(om.to) + " is attacked " + std::to_string(atks.size()) + " time(s) and defended " + std::to_string(defs.size()) + " time(s) - not enough protection.");
						r.theme = "hung_piece";
					}
					if (capturedType(P, r.m)) Y.push_back("Taking the " + std::string(pieceName(capturedType(P, r.m))) + " looked tempting, but it cost more than it won.");
				}
			} else {
				auto fk = forkTargets(A2, 1 - mover, om.to);
				std::string rs = A.san(om);
				if (fk.size() >= 2) {
					W.push_back("The reply " + rs + " is a fork: the piece on " + sqName(om.to) + " attacks the " + pieceOn(A2, fk[0]) + " and the " + pieceOn(A2, fk[1]) + " at once.");
					Y.push_back("You can only save one of the two attacked pieces, so material is lost by force.");
				} else if (A2.inCheck()) {
					W.push_back("The reply " + rs + " gives check, and after the check is answered " + opp + " wins material.");
					Y.push_back("Forcing moves like checks take away your choices - always look at " + oppP + " checks before moving.");
				} else {
					W.push_back("The reply " + rs + " creates a threat that wins material by force.");
				}
				auto pb = findPins(A, 1 - mover), pa = findPins(A2, 1 - mover);
				for (auto &x : pa) {
					bool isNew = true;
					for (auto &y : pb) if (y.pinned == x.pinned && y.pinner == x.pinner) isNew = false;
					if (isNew) { Y.push_back(std::string("It creates a ") + (x.skewer ? "skewer" : "pin") + " on " + v.P + " " + pieceOn(A2, x.pinned) + ", which limits the defence."); break; }
				}
				r.theme = "allowed_tactic";
			}
			if (!afterLine.pv.empty()) W.push_back((beg ? "A likely continuation: " : "Likely continuation: ") + pvLine(A, afterLine.pv, beg ? 4 : 5) + ".");
			addFix(true);
			r.lesson = lessonFor(r.theme);
			return;
		}
	}

	// 4. a missed tactic
	if (haveBest && lostVsBest >= need && netBest > netPlayed) {
		auto d = firstN(describeMove(P, r.best), 3);
		r.summary = "A tactic was available: " + r.bestSan + " wins " + matWords(netBest - std::min(netPlayed, 0)) + ".";
		W.push_back(cap(v.P) + " opportunity: " + r.bestSan + (d.empty() ? " wins material." : " - it " + joinAnd(d) + "."));
		Y.push_back("The engine's line shows the point: " + pvLine(P, bestLine.pv, pvLen) + ".");
		Y.push_back("Instead " + r.san + " lets the chance pass, and it may not come back.");
		F.push_back("Play " + r.bestSan + ".");
		r.lesson = lessonFor("missed_tactic");
		r.theme = "missed_tactic";
		return;
	}

	// 5. positional
	double wb = r.wpBest, wp = r.wpPlayed;
	if (wb >= 70 && wp < 58) { r.summary = v.S + " let a good position slip - most of the advantage is gone."; r.theme = "conversion"; }
	else if (wb >= 45 && wp < 35) r.summary = "This move turns a balanced position into a worse one.";
	else if (wb < 40) r.summary = "This move makes an already difficult position harder.";
	else if (r.cls == CLS_INACC) r.summary = r.san + " is playable, but " + r.bestSan + " is clearly more accurate.";
	else r.summary = r.san + " clearly helps " + opp + ": " + v.P + " winning chances drop from " + std::to_string((int)std::lround(wb)) + "% to " + std::to_string((int)std::lround(wp)) + "%.";
	if (haveBest) {
		auto d = firstN(describeMove(P, r.best), 3);
		W.push_back("There is no immediate tactic. The engine prefers " + r.bestSan + (d.empty() ? "." : ": it " + joinAnd(d) + "."));
		Feat fb = features(P.after(r.best), mover), fx = features(A, mover);
		for (auto &s : featureReasons(fb, fx, r.bestSan, r.san, v)) Y.push_back(s);
	}
	for (auto &s : flawsOf(P, r.m, v)) Y.push_back(cap(s) + ".");
	if (!afterLine.pv.empty()) {
		Move om;
		if (findLegal(A, afterLine.pv[0], om)) {
			auto d = firstN(describeMove(A, om, capturedType(P, r.m) ? r.m.to : -1), 2);
			Y.push_back("After " + r.san + ", " + oppP + " best reply is " + A.san(om) + (d.empty() ? "." : ": it " + joinAnd(d) + "."));
		}
	}
	if (!threatsNow.empty()) {
		bool still = false;
		for (auto &t : threatsAgainst(A, mover)) for (auto &u : threatsNow) if (t.kind == u.kind && t.target == u.target) still = true;
		if (still) Y.push_back(cap(opp) + " was threatening " + threatsNow[0].what + ", and " + r.san + " did not stop it.");
	}
	if (Y.empty()) Y.push_back("The difference is long-term - piece coordination and plans rather than one concrete threat. The engine sees that " + r.bestSan + " keeps more options and fewer weaknesses.");
	if (!bestLine.pv.empty()) F.push_back((beg ? "One good plan: " : "The engine's plan: ") + pvLine(P, bestLine.pv, pvLen));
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
inline Review reviewMove(const Position &P, const Move &m, const Analysis &before, const Analysis &after, const Voice &v, const ReviewCtx &ctx = ReviewCtx{}) {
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
	r.isBest = !r.best.null() && r.best == m;
	r.sBest = bl.score;
	// the played move's score: from the same multi-PV search when available (consistent), else from the next position
	r.sPlayed = al.score.neg();
	if (r.isBest) r.sPlayed = bl.score;
	else
		for (size_t i = 1; i < before.lines.size(); i++)
			if (!before.lines[i].pv.empty() && before.lines[i].pv[0] == m.uci()) { r.sPlayed = before.lines[i].score; break; }
	r.wpBest = winPct(r.sBest);
	r.wpPlayed = winPct(r.sPlayed);
	if (before.lines.size() >= 2 && !before.lines[1].pv.empty()) r.wpSecond = winPct(before.lines[1].score);
	r.drop = r.isBest ? 0 : std::max(0.0, r.wpBest - r.wpPlayed);
	auto clampcp = [](int x) { return std::max(-1000, std::min(1000, x)); };
	r.cpLoss = r.isBest ? 0 : std::max(0, clampcp(r.sBest.cp()) - clampcp(r.sPlayed.cp()));
	r.bestLinePv = pvLine(P, bl.pv, 6);
	r.bestPv = bl.pv;
	r.afterPv = al.pv;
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

	// ---- alternatives (all candidate lines returned by Stockfish MultiPV)
	for (size_t i = 0; i < before.lines.size(); i++) {
		auto &l = before.lines[i];
		Move am;
		if (l.pv.empty() || !findLegal(P, l.pv[0], am) || am == m) continue;
		double w = winPct(l.score);
		AltLine a;
		a.move = am;
		a.san = P.san(am);
		a.score = l.score;
		a.wp = w;
		a.pv = l.pv;
		a.line = pvLine(P, l.pv, 6);
		auto d = firstN(describeMove(P, am), 2);
		a.idea = d.empty() ? "" : "it " + joinAnd(d);
		r.alts.push_back(a);
	}

	// ================= classification =================
	bool bothMate = r.sBest.mate && r.sBest.v > 0 && r.sPlayed.mate && r.sPlayed.v > 0;
	std::string cls;
	double d = r.drop;
	if (r.isBest || (d < 0.5 && (r.cpLoss <= 10 || bothMate))) cls = CLS_BEST;
	else if (d < 2) cls = CLS_EXCELLENT;
	else if (d < 5) cls = CLS_GOOD;
	else if (d < 10) cls = CLS_INACC;
	else if (d < 15) cls = CLS_MISTAKE;
	else cls = CLS_BLUNDER;
	// context: a move that keeps a clearly winning position is not a "blunder"
	if (cls == CLS_BLUNDER && r.wpPlayed >= 60) cls = CLS_MISTAKE;
	if (cls == CLS_MISTAKE && r.wpPlayed >= 85) cls = CLS_INACC;
	// missing a forced mate is at least an inaccuracy, even if the position stays winning
	if (r.sBest.mate && r.sBest.v > 0 && !(r.sPlayed.mate && r.sPlayed.v > 0)) {
		r.missedMate = true;
		if (!isBadCls(cls)) cls = CLS_INACC;
	}

	bool mating = A.inCheck() && A.legal().empty();
	bool recapture = ctx.hasPrev && ctx.prevWasCapture && m.to == ctx.prev.to && capturedType(P, m) != 0;
	SacInfo sac;
	if (r.onlyLegal) {
		cls = CLS_BEST;
	} else if (r.book && d < 5 && !isBadCls(cls)) {
		cls = CLS_BOOK;
	} else if (!isBadCls(cls) && !mating) {
		// ---- Brilliant: a real, sound sacrifice that is not obvious
		bool soundBest = r.isBest || d <= 1.5;
		if (soundBest && r.wpPlayed >= 45 && !recapture) {
			std::vector<Move> line{m};
			for (auto &mv : pvMovesOf(A, al.pv)) line.push_back(mv);
			sac = detectSacrifice(P, line);
			bool realSac = sac.points >= 3 || (sac.points >= 2 && sac.mateInLine);
			bool notTrivial = (r.wpBest < 90) || (r.sPlayed.mate && r.sPlayed.v >= 2);
			bool forcedDefence = r.wpBest < 40 && r.wpSecond >= 0 && r.wpBest - r.wpSecond >= 25;
			if (realSac && notTrivial && !forcedDefence) {
				cls = CLS_BRILLIANT;
				r.sacPoints = sac.points;
			}
		}
		// ---- Great: the only move that holds the balance / the win
		if (cls == CLS_BEST && r.wpSecond >= 0 && r.legalCount > 2 && !recapture) {
			double gap = r.wpBest - r.wpSecond;
			auto band = [](double w) { return w >= 80 ? 0 : w >= 65 ? 1 : w >= 55 ? 2 : w > 45 ? 3 : w > 35 ? 4 : w > 20 ? 5 : 6; };
			// "only move": the runner-up is at least two evaluation bands worse (e.g. winning -> equal, equal -> losing)
			bool critical = gap >= 20 && band(r.wpSecond) - band(r.wpBest) >= 2 && r.wpBest >= 25 && r.wpBest <= 98.5;
			bool mateIn1 = r.sBest.mate && r.sBest.v == 1;
			if (critical && !mateIn1) cls = CLS_GREAT;
		}
	}
	r.cls = cls;

	// ================= explanations =================
	bool bad = isBadCls(cls);
	if (bad) explainMistake(r, P, bl, al, v);
	else {
		explainGoodMove(r, P, v, (ctx.hasPrev && ctx.prevWasCapture) ? ctx.prev.to : -1);
		if (cls == CLS_BRILLIANT) {
			std::string gives = sac.piece ? std::string("the ") + pieceName(sac.piece) + (sac.square >= 0 ? " on " + sqName(sac.square) : "") : matWords(sac.points);
			r.summary = "A brilliant move: " + v.S + (v.you ? " give up " : " gives up ") + matWords(sac.points) + " on purpose - and the engine confirms it is best.";
			r.special = r.san + " offers " + gives + ", something most players would reject at first sight. It is a real sacrifice: along the engine's main line " + (v.you ? std::string("you stay") : v.S + " stays") + " about " + matWords(sac.points) + " down" + (sac.mateInLine ? " until the checkmate." : " at the end of the sequence.");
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
			r.summary = "A known opening move" + (r.openingName.empty() ? std::string(".") : " in the " + r.openingName + ".");
			r.special = r.openingName.empty() ? "" : "You are in theory: " + r.openingName + (r.eco.empty() ? "" : " (" + r.eco + ")") + ".";
		} else if (cls == CLS_BEST) {
			r.summary = r.onlyLegal ? "The only legal move." : (mating ? "Checkmate!" : "The best move - the engine's first choice.");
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
	if (v.lvl == Level::Advanced && !bad && cls != CLS_BRILLIANT) r.lesson.clear();
	for (auto &s : r.what) r.lines.push_back(s);
	for (auto &s : r.why) r.lines.push_back(s);
	for (auto &s : r.fix) r.lines.push_back(s);
	if (!r.lesson.empty()) r.lines.push_back(r.lesson);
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
inline Review reviewOne(const Position &P, const Move &m, const AnalyseFn &an, int depth, const Voice &v, const ReviewCtx &ctx = ReviewCtx{}, int mpv = 3) {
	int k = std::max(1, std::min(5, mpv));
	Position A = P.after(m);
	Review r = reviewMove(P, m, an(P, depth, k), an(A, depth, k), v, ctx);
	if (r.cls == CLS_BRILLIANT || r.cls == CLS_GREAT) {
		int d2 = std::min(depth + 4, 24);
		Review r2 = reviewMove(P, m, an(P, d2, k), an(A, d2, k), v, ctx);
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
                             const std::function<void(size_t, size_t)> &progress = nullptr, const std::function<bool()> &cancelled = nullptr, int mpv = 3) {
	int k = std::max(1, std::min(5, mpv));
	GameReview g;
	for (size_t i = 0; i < mv.size(); i++) {
		if (cancelled && cancelled()) return g;
		ReviewCtx ctx;
		if (i > 0) { ctx.hasPrev = true; ctx.prev = mv[i - 1]; ctx.prevWasCapture = capturedType(ps[i - 1], mv[i - 1]) != 0; }
		Review r = reviewOne(ps[i], mv[i], an, depth, voiceOf(i), ctx, k);
		r.ply = (int)i;
		g.reviews.push_back(r);
		if (progress) progress(i + 1, mv.size());
	}
	for (size_t i = 0; i < ps.size(); i++) {
		Analysis a = an(ps[i], depth, k);
		g.evalWhite.push_back(whitePov(a.lines.empty() ? Score{} : a.lines[0].score, ps[i].stm));
	}
	return g;
}

} // namespace ch

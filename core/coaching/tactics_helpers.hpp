// tactics_helpers.hpp - voice/level helpers, quiescence material check, and PV narration.
#pragma once
#include <functional>
#include <set>

#include "../engine/board.hpp"
#include "../engine/uci.hpp"

namespace ch {

// ------------------------------------------------------------ small helpers
enum class Level { Beginner, Intermediate, Advanced };
inline const char *levelName(Level l) { return l == Level::Beginner ? "Beginner" : l == Level::Intermediate ? "Intermediate" : "Advanced"; }

inline Score whitePov(const Score &s, int stm) { return stm == WHITE ? s : s.neg(); }
inline std::string cap(std::string s) {
	if (!s.empty()) s[0] = (char)std::toupper((unsigned char)s[0]);
	return s;
}
inline std::string lower(std::string s) {
	for (auto &c : s) c = (char)std::tolower((unsigned char)c);
	return s;
}
inline std::string joinAnd(const std::vector<std::string> &v) {
	std::string s;
	for (size_t i = 0; i < v.size(); i++) {
		if (i) s += (i + 1 == v.size()) ? " and " : ", ";
		s += v[i];
	}
	return s;
}
inline std::string colorName(int c) { return c == WHITE ? "White" : "Black"; }
inline bool contains(const std::vector<int> &v, int x) { return std::find(v.begin(), v.end(), x) != v.end(); }

// Who is speaking about whom ("You/your opponent" in play mode, "White/Black" in reviews)
struct Voice {
	std::string S, P, O; // subject, possessive, opponent
	Level lvl = Level::Intermediate;
	bool you = false;
	static Voice youV(Level l = Level::Intermediate) { return {"You", "your", "your opponent", l, true}; }
	static Voice side(int c, Level l = Level::Intermediate) { return {colorName(c), colorName(c) + "'s", colorName(1 - c), l, false}; }
};

inline int capturedType(const Position &P, const Move &m) {
	int t = typeOf(P.b[m.from]);
	if (P.b[m.to]) return typeOf(P.b[m.to]);
	if (t == PAWN && P.ep >= 0 && m.to == P.ep && fileOf(m.from) != fileOf(m.to)) return PAWN;
	return 0;
}
inline bool isCastle(const Position &P, const Move &m) {
	return typeOf(P.b[m.from]) == KING && std::abs(fileOf(m.to) - fileOf(m.from)) == 2;
}
inline std::string pieceOn(const Position &p, int s) { return std::string(pieceName(typeOf(p.b[s]))) + " on " + sqName(s); }
inline std::string pieceWord(int t) { return pieceName(t); }
inline std::string article(const std::string &w) { return (w == "queen" || w == "rook" || w == "knight" || w == "bishop" || w == "king" || w == "pawn") ? "a " + w : "a " + w; }

// Position with `side` to move (used to ask "what could the opponent do if it were his turn?")
inline Position asIfToMove(const Position &p, int side) {
	Position q = p;
	if (q.stm != side) { q.stm = side; q.ep = -1; }
	return q;
}

inline std::string matWords(int d) {
	d = std::abs(d);
	switch (d) {
	case 0: return "no material";
	case 1: return "a pawn";
	case 2: return "two pawns' worth of material";
	case 3: return "a knight or bishop (3 points)";
	case 4: return "four points of material";
	case 5: return "a rook (5 points)";
	case 6: return "six points of material";
	case 9: return "a queen (9 points)";
	default: return std::to_string(d) + " points of material";
	}
}

// ------------------------------------------------------- quiescence (material only)
inline int qmat(const Position &p, int d, int alpha, int beta) {
	int stand = matDiff(p, p.stm);
	if (d == 0) return stand;
	if (stand >= beta) return stand;
	alpha = std::max(alpha, stand);
	int best = stand;
	for (auto &m : p.legal()) {
		if (!capturedType(p, m) && !m.promo) continue;
		if (see(p, m) < 0) continue;
		int v = -qmat(p.after(m), d - 1, -beta, -alpha);
		if (v > best) best = v;
		if (v >= beta) return v;
		alpha = std::max(alpha, v);
	}
	return best;
}
// material balance (pawns) from `c`'s point of view once pending captures have been resolved
inline int settledDiff(const Position &p, int c) {
	if (p.legal().empty()) return matDiff(p, c);
	int v = qmat(p, 4, -1000, 1000);
	return p.stm == c ? v : -v;
}

// Play `seq` from `start`, stopping early at a quiet moment (when the next move is not a capture) once at
// least `minPlies` were played; returns the position reached and the number of plies used.
inline Position playSettled(const Position &start, const std::vector<Move> &seq, size_t minPlies, size_t maxPlies, size_t *used = nullptr) {
	Position p = start;
	size_t n = 0;
	while (n < seq.size() && n < maxPlies) {
		p = p.after(seq[n]);
		n++;
		if (n >= minPlies && (n >= seq.size() || !(capturedType(p, seq[n]) || seq[n].promo))) break;
	}
	if (used) *used = n;
	return p;
}

inline std::string pvLine(Position p, const std::vector<std::string> &pv, size_t maxPlies) {
	std::string out;
	size_t n = 0;
	for (auto &u : pv) {
		if (n >= maxPlies) break;
		Move m;
		if (!findLegal(p, u, m)) break;
		if (p.stm == WHITE) out += std::to_string(p.full) + ". ";
		else if (n == 0) out += std::to_string(p.full) + "... ";
		out += p.san(m) + " ";
		p = p.after(m);
		n++;
	}
	while (!out.empty() && out.back() == ' ') out.pop_back();
	return out;
}
inline std::vector<Move> pvMovesOf(Position p, const std::vector<std::string> &pv, size_t plies = 64) {
	std::vector<Move> out;
	for (size_t i = 0; i < pv.size() && i < plies; i++) {
		Move m;
		if (!findLegal(p, pv[i], m)) break;
		out.push_back(m);
		p = p.after(m);
	}
	return out;
}
inline Position playPv(Position p, const std::vector<std::string> &pv, size_t plies, std::vector<Move> *played = nullptr) {
	for (size_t i = 0; i < pv.size() && i < plies; i++) {
		Move m;
		if (!findLegal(p, pv[i], m)) break;
		if (played) played->push_back(m);
		p = p.after(m);
	}
	return p;
}

struct PvStep {
	int plyOffset = 0;
	std::string moveLabel;
	std::string uci;
	std::string san;
	std::string note;
};

inline std::vector<std::string> describeMove(const Position &P, const Move &m, int recapSq);

inline std::vector<PvStep> narratePv(Position p, const std::vector<std::string> &pv, size_t maxSteps = 6, int initialRecapSq = -1) {
	std::vector<PvStep> out;
	int recapSq = initialRecapSq;
	for (size_t i = 0; i < pv.size() && i < maxSteps; i++) {
		Move m;
		if (!findLegal(p, pv[i], m)) break;
		std::string san = p.san(m);
		std::string lbl = std::to_string(p.full) + (p.stm == WHITE ? ". " : "... ") + san;
		auto d = describeMove(p, m, recapSq);
		if (d.size() > 2) d.resize(2);
		std::string note;
		std::string side = colorName(p.stm);
		if (!d.empty()) {
			note = side + " " + joinAnd(d) + ".";
		} else {
			int t = typeOf(p.b[m.from]);
			if (isCastle(p, m)) {
				note = side + " castles to safeguard the king.";
			} else if (t == PAWN) {
				note = side + " advances the pawn to " + sqName(m.to) + ".";
			} else {
				note = side + " repositions the " + std::string(pieceName(t)) + " to " + sqName(m.to) + ".";
			}
		}
		out.push_back({(int)i, lbl, m.uci(), san, note});
		recapSq = capturedType(p, m) ? m.to : -1;
		p = p.after(m);
	}
	return out;
}


} // namespace ch

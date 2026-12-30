// board.hpp - minimal chess rules: FEN, legal moves, SAN, PGN parsing.
#pragma once
#include <algorithm>
#include <cctype>
#include <cstdint>
#include <cstdlib>
#include <map>
#include <sstream>
#include <string>
#include <vector>

namespace ch {

enum { EMPTY = 0, PAWN, KNIGHT, BISHOP, ROOK, QUEEN, KING };
enum { WHITE = 0, BLACK = 1 };

inline int fileOf(int s) { return s & 7; }
inline int rankOf(int s) { return s >> 3; }
inline int mk(int f, int r) { return r * 8 + f; }
inline bool onBoard(int f, int r) { return f >= 0 && f < 8 && r >= 0 && r < 8; }
inline std::string sqName(int s) {
	return std::string{char('a' + fileOf(s)), char('1' + rankOf(s))};
}
inline int sqFromName(const std::string &n) {
	if (n.size() < 2) return -1;
	int f = n[0] - 'a', r = n[1] - '1';
	return onBoard(f, r) ? mk(f, r) : -1;
}
inline int typeOf(int p) { return p < 0 ? -p : p; }
inline int colorOf(int p) { return p > 0 ? WHITE : BLACK; }
inline int pieceValue(int t) {
	static const int v[] = {0, 1, 3, 3, 5, 9, 0};
	return v[t];
}
inline const char *pieceName(int t) {
	static const char *n[] = {"", "pawn", "knight", "bishop", "rook", "queen", "king"};
	return n[t];
}
inline char pieceLetter(int t) { return " PNBRQK"[t]; }

struct Move {
	int from = 0, to = 0, promo = 0;
	bool operator==(const Move &o) const { return from == o.from && to == o.to && promo == o.promo; }
	bool operator!=(const Move &o) const { return !(*this == o); }
	bool null() const { return from == to; }
	std::string uci() const {
		if (null()) return "0000";
		std::string s = sqName(from) + sqName(to);
		if (promo) s += char(std::tolower(pieceLetter(promo)));
		return s;
	}
};

inline Move moveFromUci(const std::string &s) {
	Move m;
	if (s.size() < 4) return m;
	int a = sqFromName(s.substr(0, 2)), b = sqFromName(s.substr(2, 2));
	if (a < 0 || b < 0) return m;
	m.from = a;
	m.to = b;
	if (s.size() >= 5) {
		switch (std::tolower(s[4])) {
		case 'q': m.promo = QUEEN; break;
		case 'r': m.promo = ROOK; break;
		case 'b': m.promo = BISHOP; break;
		case 'n': m.promo = KNIGHT; break;
		}
	}
	return m;
}

inline constexpr int KN[8][2] = {{1, 2}, {2, 1}, {2, -1}, {1, -2}, {-1, -2}, {-2, -1}, {-2, 1}, {-1, 2}};
// even index = orthogonal, odd index = diagonal
inline constexpr int KG[8][2] = {{1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}, {0, -1}, {1, -1}};

enum class Status { Ongoing, Checkmate, Stalemate, FiftyMove, Insufficient };

struct Position {
	int8_t b[64];
	int stm = WHITE;
	int castle = 15; // 1=K 2=Q 4=k 8=q
	int ep = -1;
	int half = 0, full = 1;

	Position() { setFen("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"); }

	bool setFen(const std::string &fen) {
		std::istringstream in(fen);
		std::string pl, side, cas, eps;
		int h = 0, f = 1;
		if (!(in >> pl >> side >> cas >> eps)) return false;
		in >> h >> f;
		for (int i = 0; i < 64; i++) b[i] = 0;
		int r = 7, fl = 0;
		for (char c : pl) {
			if (c == '/') { r--; fl = 0; }
			else if (std::isdigit((unsigned char)c)) fl += c - '0';
			else {
				if (!onBoard(fl, r)) return false;
				int t;
				switch (std::tolower(c)) {
				case 'p': t = PAWN; break;
				case 'n': t = KNIGHT; break;
				case 'b': t = BISHOP; break;
				case 'r': t = ROOK; break;
				case 'q': t = QUEEN; break;
				case 'k': t = KING; break;
				default: return false;
				}
				b[mk(fl, r)] = std::isupper((unsigned char)c) ? t : -t;
				fl++;
			}
		}
		stm = side == "b" ? BLACK : WHITE;
		castle = 0;
		for (char c : cas) {
			if (c == 'K') castle |= 1;
			if (c == 'Q') castle |= 2;
			if (c == 'k') castle |= 4;
			if (c == 'q') castle |= 8;
		}
		ep = eps == "-" ? -1 : sqFromName(eps);
		half = h;
		full = f < 1 ? 1 : f;
		return kingSq(WHITE) >= 0 && kingSq(BLACK) >= 0;
	}

	std::string fen() const {
		std::string s;
		for (int r = 7; r >= 0; r--) {
			int e = 0;
			for (int f = 0; f < 8; f++) {
				int p = b[mk(f, r)];
				if (!p) { e++; continue; }
				if (e) { s += char('0' + e); e = 0; }
				char c = pieceLetter(typeOf(p));
				s += p > 0 ? c : char(std::tolower(c));
			}
			if (e) s += char('0' + e);
			if (r) s += '/';
		}
		s += stm == WHITE ? " w " : " b ";
		std::string c;
		if (castle & 1) c += 'K';
		if (castle & 2) c += 'Q';
		if (castle & 4) c += 'k';
		if (castle & 8) c += 'q';
		s += c.empty() ? "-" : c;
		s += " " + (ep >= 0 ? sqName(ep) : std::string("-")) + " " + std::to_string(half) + " " + std::to_string(full);
		return s;
	}

	int at(int s) const { return b[s]; }
	int kingSq(int c) const {
		int k = c == WHITE ? KING : -KING;
		for (int i = 0; i < 64; i++) if (b[i] == k) return i;
		return -1;
	}

	// squares of all pieces of colour `by` that attack `sq`
	std::vector<int> attackersOf(int sq, int by) const {
		std::vector<int> r;
		int f = fileOf(sq), rk = rankOf(sq), sg = by == WHITE ? 1 : -1;
		int pr = rk - sg;
		if (pr >= 0 && pr < 8)
			for (int df = -1; df <= 1; df += 2) {
				int pf = f + df;
				if (pf >= 0 && pf < 8 && b[mk(pf, pr)] == sg * PAWN) r.push_back(mk(pf, pr));
			}
		for (int k = 0; k < 8; k++) {
			int nf = f + KN[k][0], nr = rk + KN[k][1];
			if (onBoard(nf, nr) && b[mk(nf, nr)] == sg * KNIGHT) r.push_back(mk(nf, nr));
			nf = f + KG[k][0]; nr = rk + KG[k][1];
			if (onBoard(nf, nr) && b[mk(nf, nr)] == sg * KING) r.push_back(mk(nf, nr));
		}
		for (int d = 0; d < 8; d++) {
			int nf = f + KG[d][0], nr = rk + KG[d][1];
			while (onBoard(nf, nr)) {
				int p = b[mk(nf, nr)];
				if (p) {
					if (p == sg * QUEEN || p == sg * ((d & 1) ? BISHOP : ROOK)) r.push_back(mk(nf, nr));
					break;
				}
				nf += KG[d][0]; nr += KG[d][1];
			}
		}
		return r;
	}
	bool attacked(int sq, int by) const { return !attackersOf(sq, by).empty(); }
	bool inCheck() const {
		int k = kingSq(stm);
		return k >= 0 && attacked(k, 1 - stm);
	}

	void pseudo(std::vector<Move> &out) const {
		int sg = stm == WHITE ? 1 : -1;
		for (int s = 0; s < 64; s++) {
			int p = b[s];
			if (!p || (p > 0) != (stm == WHITE)) continue;
			int t = typeOf(p), f = fileOf(s), r = rankOf(s);
			if (t == PAWN) {
				int dir = sg, startR = stm == WHITE ? 1 : 6, promoR = stm == WHITE ? 7 : 0;
				int nr = r + dir;
				if (nr < 0 || nr > 7) continue;
				auto add = [&](int to) {
					if (rankOf(to) == promoR) {
						for (int pt : {QUEEN, ROOK, BISHOP, KNIGHT}) out.push_back({s, to, pt});
					} else out.push_back({s, to, 0});
				};
				if (b[mk(f, nr)] == 0) {
					add(mk(f, nr));
					if (r == startR && b[mk(f, r + 2 * dir)] == 0) out.push_back({s, mk(f, r + 2 * dir), 0});
				}
				for (int df = -1; df <= 1; df += 2) {
					int nf = f + df;
					if (nf < 0 || nf > 7) continue;
					int to = mk(nf, nr);
					if (b[to] != 0 && (b[to] > 0) != (stm == WHITE)) add(to);
					else if (b[to] == 0 && to == ep) add(to);
				}
			} else if (t == KNIGHT || t == KING) {
				for (int k = 0; k < 8; k++) {
					int nf = f + (t == KNIGHT ? KN[k][0] : KG[k][0]);
					int nr = r + (t == KNIGHT ? KN[k][1] : KG[k][1]);
					if (!onBoard(nf, nr)) continue;
					int q = b[mk(nf, nr)];
					if (q == 0 || (q > 0) != (stm == WHITE)) out.push_back({s, mk(nf, nr), 0});
				}
				if (t == KING && s == (stm == WHITE ? 4 : 60) && !attacked(s, 1 - stm)) {
					int ks = stm == WHITE ? 1 : 4, qs = stm == WHITE ? 2 : 8;
					if ((castle & ks) && !b[s + 1] && !b[s + 2] && b[s + 3] == sg * ROOK &&
					    !attacked(s + 1, 1 - stm) && !attacked(s + 2, 1 - stm))
						out.push_back({s, s + 2, 0});
					if ((castle & qs) && !b[s - 1] && !b[s - 2] && !b[s - 3] && b[s - 4] == sg * ROOK &&
					    !attacked(s - 1, 1 - stm) && !attacked(s - 2, 1 - stm))
						out.push_back({s, s - 2, 0});
				}
			} else {
				int d0 = t == BISHOP ? 1 : 0, step = t == QUEEN ? 1 : 2;
				for (int d = d0; d < 8; d += step) {
					int nf = f + KG[d][0], nr = r + KG[d][1];
					while (onBoard(nf, nr)) {
						int q = b[mk(nf, nr)];
						if (q == 0) out.push_back({s, mk(nf, nr), 0});
						else {
							if ((q > 0) != (stm == WHITE)) out.push_back({s, mk(nf, nr), 0});
							break;
						}
						nf += KG[d][0]; nr += KG[d][1];
					}
				}
			}
		}
	}

	Position after(const Move &m) const {
		Position p = *this;
		int pc = b[m.from], t = typeOf(pc), sg = pc > 0 ? 1 : -1;
		bool cap = b[m.to] != 0;
		if (t == PAWN && ep >= 0 && m.to == ep && !cap && fileOf(m.from) != fileOf(m.to))
			p.b[mk(fileOf(m.to), rankOf(m.from))] = 0;
		p.b[m.from] = 0;
		p.b[m.to] = m.promo ? sg * m.promo : pc;
		if (t == KING && std::abs(fileOf(m.to) - fileOf(m.from)) == 2) {
			if (m.to > m.from) { p.b[m.from + 1] = p.b[m.from + 3]; p.b[m.from + 3] = 0; }
			else { p.b[m.from - 1] = p.b[m.from - 4]; p.b[m.from - 4] = 0; }
		}
		auto upd = [&](int s) {
			if (s == 0) p.castle &= ~2;
			if (s == 7) p.castle &= ~1;
			if (s == 56) p.castle &= ~8;
			if (s == 63) p.castle &= ~4;
			if (s == 4) p.castle &= ~3;
			if (s == 60) p.castle &= ~12;
		};
		upd(m.from); upd(m.to);
		p.ep = (t == PAWN && std::abs(m.to - m.from) == 16) ? (m.from + m.to) / 2 : -1;
		p.half = (t == PAWN || cap) ? 0 : half + 1;
		if (stm == BLACK) p.full = full + 1;
		p.stm = 1 - stm;
		return p;
	}

	std::vector<Move> legal() const {
		std::vector<Move> ps, out;
		pseudo(ps);
		for (auto &m : ps) {
			Position p = after(m);
			int k = p.kingSq(stm);
			if (k >= 0 && !p.attacked(k, 1 - stm)) out.push_back(m);
		}
		return out;
	}

	bool insufficient() const {
		int minors = 0, bishops = 0, knights = 0, shade[2] = {0, 0};
		for (int i = 0; i < 64; i++) {
			int t = typeOf(b[i]);
			if (t == PAWN || t == ROOK || t == QUEEN) return false;
			if (t == KNIGHT) { minors++; knights++; }
			if (t == BISHOP) { minors++; bishops++; shade[(fileOf(i) + rankOf(i)) & 1]++; }
		}
		if (minors <= 1) return true;
		// only bishops, all on the same colour of square: nobody can ever mate
		return knights == 0 && bishops == minors && (shade[0] == 0 || shade[1] == 0);
	}

	// Position identity for repetition / opening book: board, side, castling, and the
	// en-passant square only when an en-passant capture is actually possible.
	std::string key() const {
		std::string f = fen();
		std::istringstream in(f);
		std::string pl, side, cas, eps;
		in >> pl >> side >> cas >> eps;
		bool can = false;
		if (ep >= 0)
			for (auto &m : legal())
				if (typeOf(b[m.from]) == PAWN && m.to == ep && !b[m.to]) { can = true; break; }
		return pl + " " + side + " " + cas + " " + (can ? eps : std::string("-"));
	}
	Status status() const {
		if (legal().empty()) return inCheck() ? Status::Checkmate : Status::Stalemate;
		if (half >= 100) return Status::FiftyMove;
		if (insufficient()) return Status::Insufficient;
		return Status::Ongoing;
	}

	std::string san(const Move &m) const {
		int p = b[m.from], t = typeOf(p);
		std::string s;
		if (t == KING && std::abs(fileOf(m.to) - fileOf(m.from)) == 2) {
			s = m.to > m.from ? "O-O" : "O-O-O";
		} else {
			bool cap = b[m.to] != 0 || (t == PAWN && fileOf(m.from) != fileOf(m.to));
			if (t != PAWN) {
				s += pieceLetter(t);
				bool amb = false, sameF = false, sameR = false;
				for (auto &o : legal()) {
					if (o.to == m.to && o.from != m.from && typeOf(b[o.from]) == t) {
						amb = true;
						if (fileOf(o.from) == fileOf(m.from)) sameF = true;
						if (rankOf(o.from) == rankOf(m.from)) sameR = true;
					}
				}
				if (amb) {
					if (!sameF) s += char('a' + fileOf(m.from));
					else if (!sameR) s += char('1' + rankOf(m.from));
					else s += sqName(m.from);
				}
			} else if (cap) s += char('a' + fileOf(m.from));
			if (cap) s += 'x';
			s += sqName(m.to);
			if (m.promo) { s += '='; s += pieceLetter(m.promo); }
		}
		Position a = after(m);
		if (a.inCheck()) s += a.legal().empty() ? "#" : "+";
		return s;
	}

	bool parseSan(std::string s, Move &out) const {
		std::string c;
		for (char ch : s) {
			if (ch == '+' || ch == '#' || ch == '!' || ch == '?' || ch == '=' || ch == ' ') continue;
			c += ch == '0' ? 'O' : ch;
		}
		if (c.empty()) return false;
		auto lower = [](std::string x) { for (auto &ch : x) ch = (char)std::tolower((unsigned char)ch); return x; };
		std::vector<Move> ms = legal(), ci;
		for (auto &m : ms) {
			std::string x;
			for (char ch : san(m)) if (ch != '+' && ch != '#' && ch != '=') x += ch;
			if (x == c) { out = m; return true; }
			if (lower(x) == lower(c)) ci.push_back(m);
		}
		if (ci.size() == 1) { out = ci[0]; return true; }
		// lenient pass: tolerate over- or under-specified disambiguation ("Nge7" when only one knight can
		// legally go there, "Nbd7" without the file, "Bxe5" vs "Bxe5+" ...), as seen in hand-written PGNs.
		if (c == "O-O" || c == "O-O-O") return false;
		size_t n = c.size();
		int promo = 0;
		if (n >= 2 && std::isalpha((unsigned char)c[n - 1]) && std::isdigit((unsigned char)c[n - 2])) {
			switch (std::toupper((unsigned char)c[n - 1])) { case 'Q': promo = QUEEN; break; case 'R': promo = ROOK; break; case 'B': promo = BISHOP; break; case 'N': promo = KNIGHT; break; }
			if (promo) n--;
		}
		if (n < 2) return false;
		int to = sqFromName(c.substr(n - 2, 2));
		if (to < 0) return false;
		size_t i = 0;
		int pt = PAWN;
		switch (c[0]) { case 'N': pt = KNIGHT; i = 1; break; case 'B': pt = BISHOP; i = 1; break; case 'R': pt = ROOK; i = 1; break; case 'Q': pt = QUEEN; i = 1; break; case 'K': pt = KING; i = 1; break; default: break; }
		int df = -1, dr = -1;
		for (; i + 2 < n; i++) {
			if (c[i] == 'x' || c[i] == '-') continue;
			if (c[i] >= 'a' && c[i] <= 'h') df = c[i] - 'a';
			else if (c[i] >= '1' && c[i] <= '8') dr = c[i] - '1';
			else return false;
		}
		std::vector<Move> hits;
		for (auto &m : ms) {
			if (m.to != to || typeOf(b[m.from]) != pt || m.promo != promo) continue;
			if (df >= 0 && fileOf(m.from) != df) continue;
			if (dr >= 0 && rankOf(m.from) != dr) continue;
			hits.push_back(m);
		}
		if (hits.size() == 1) { out = hits[0]; return true; }
		return false;
	}
};

inline int material(const Position &p, int c) {
	int s = 0;
	for (int i = 0; i < 64; i++) if (p.b[i] && colorOf(p.b[i]) == c) s += pieceValue(typeOf(p.b[i]));
	return s;
}
inline int matDiff(const Position &p, int c) { return material(p, c) - material(p, 1 - c); }
inline int nonPawnMaterial(const Position &p) {
	int s = 0;
	for (int i = 0; i < 64; i++) {
		int t = typeOf(p.b[i]);
		if (t != PAWN && t != KING) s += pieceValue(t);
	}
	return s;
}

// ---- static exchange evaluation -------------------------------------------------
// King counts as 100 so that "king captures a defended piece" is never chosen.
inline int seeVal(int t) {
	static const int v[] = {0, 1, 3, 3, 5, 9, 100};
	return v[t];
}
// Net material (in pawns) the mover wins by playing `m` if both sides then keep capturing on the
// destination square with their cheapest attacker, each side stopping when it would lose material.
// Ignores pins on the recapturing pieces (standard SEE). Positive = the capture sequence wins material.
inline int see(const Position &P, const Move &m) {
	int mover = colorOf(P.b[m.from]), to = m.to;
	int got = 0;
	Position b = P;
	if (P.b[to]) got = seeVal(typeOf(P.b[to]));
	else if (typeOf(P.b[m.from]) == PAWN && P.ep >= 0 && to == P.ep && fileOf(m.from) != fileOf(to)) {
		got = 1;
		b.b[mk(fileOf(to), rankOf(m.from))] = 0;
	}
	int piece = typeOf(P.b[m.from]);
	if (m.promo) { got += seeVal(m.promo) - 1; piece = m.promo; }
	int gain[40], d = 0;
	gain[0] = got;
	b.b[m.from] = 0;
	b.b[to] = (mover == WHITE ? 1 : -1) * piece;
	int occupant = seeVal(piece), side = 1 - mover;
	while (d < 38) {
		auto atk = b.attackersOf(to, side);
		if (atk.empty()) break;
		int best = -1, bv = 1000;
		for (int a : atk) {
			Position t = b;
			t.b[to] = t.b[a];
			t.b[a] = 0;
			if (t.attacked(t.kingSq(side), 1 - side)) continue; // pinned or illegal king move
			int v = seeVal(typeOf(b.b[a]));
			if (v < bv) { bv = v; best = a; }
		}
		if (best < 0) break;
		if (bv == 100 && !b.attackersOf(to, 1 - side).empty()) break; // king may not capture into a defended square
		d++;
		gain[d] = occupant - gain[d - 1];
		occupant = bv;
		b.b[to] = b.b[best]; // the capturer now stands on the square
		b.b[best] = 0;       // and its origin is empty, which can open an x-ray for a slider behind it
		side = 1 - side;
	}
	while (d > 0) { gain[d - 1] = -std::max(-gain[d - 1], gain[d]); d--; }
	return gain[0];
}

inline bool findLegal(const Position &p, const std::string &u, Move &out) {
	Move m = moveFromUci(u);
	if (m.null()) return false;
	for (auto &l : p.legal()) if (l == m) { out = l; return true; }
	return false;
}

// ---------------------------------------------------------------- PGN
struct Game {
	std::map<std::string, std::string> tags;
	Position start;
	std::vector<Move> moves;
	std::string result = "*";
};

inline bool parsePgn(const std::string &text, Game &g, std::string &err) {
	std::istringstream in(text);
	std::string line, mt;
	bool haveMoves = false;
	while (std::getline(in, line)) {
		size_t a = line.find_first_not_of(" \t\r");
		std::string t = a == std::string::npos ? "" : line.substr(a);
		if (!t.empty() && t[0] == '[') {
			if (haveMoves) break; // next game
			size_t sp = t.find(' '), q1 = t.find('"'), q2 = t.rfind('"');
			if (sp != std::string::npos && q1 != std::string::npos && q2 > q1)
				g.tags[t.substr(1, sp - 1)] = t.substr(q1 + 1, q2 - q1 - 1);
		} else {
			if (!t.empty()) haveMoves = true;
			mt += line + "\n";
		}
	}
	if (g.tags.count("FEN") && !g.start.setFen(g.tags["FEN"])) { err = "bad FEN tag"; return false; }
	std::string clean;
	int depth = 0;
	bool brace = false;
	for (size_t i = 0; i < mt.size(); i++) {
		char c = mt[i];
		if (brace) { if (c == '}') brace = false; continue; }
		if (c == '{') { brace = true; continue; }
		if (c == ';') { while (i < mt.size() && mt[i] != '\n') i++; continue; }
		if (c == '(') { depth++; continue; }
		if (c == ')') { if (depth) depth--; continue; }
		if (depth) continue;
		clean += c;
	}
	std::istringstream ts(clean);
	std::string tok;
	Position p = g.start;
	while (ts >> tok) {
		if (tok == "1-0" || tok == "0-1" || tok == "1/2-1/2" || tok == "*") { g.result = tok; break; }
		if (tok[0] == '$') continue;
		if (std::isdigit((unsigned char)tok[0])) {
			size_t d = tok.rfind('.');
			if (d == std::string::npos) continue;
			tok = tok.substr(d + 1);
		}
		while (!tok.empty() && tok[0] == '.') tok.erase(0, 1); // "1 ... e5"
		if (tok.empty() || tok == "!" || tok == "?" || tok == "!!" || tok == "??" || tok == "!?" || tok == "?!") continue;
		Move m;
		if (!p.parseSan(tok, m)) { err = "cannot parse move '" + tok + "' at move " + std::to_string(p.full); return false; }
		g.moves.push_back(m);
		p = p.after(m);
	}
	if (g.result == "*" && g.tags.count("Result")) g.result = g.tags["Result"];
	return true;
}

} // namespace ch

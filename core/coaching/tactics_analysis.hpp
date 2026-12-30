// tactics_analysis.hpp - loose pieces, threats, pins, mate patterns, features, move descriptions, sacrifices.
#pragma once
#include "tactics_helpers.hpp"

namespace ch {

// ------------------------------------------------------------- loose pieces
// Pieces of colour c that the opponent could win by capturing right now (SEE >= 1), excluding the king.
inline std::vector<int> loosePieces(const Position &p, int c) {
	std::vector<int> r;
	Position q = asIfToMove(p, 1 - c);
	int ck = q.kingSq(c);
	if (ck < 0 || q.attacked(ck, 1 - c)) return r; // c is in check: the check is the issue, not loose pieces
	for (auto &m : q.legal()) {
		int ct = capturedType(q, m);
		if (!ct || ct == KING) continue;
		if (see(q, m) >= 1 && !contains(r, m.to)) r.push_back(m.to);
	}
	return r;
}
// pieces of colour c attacked by something and not (adequately) defended - used for "under pressure" notes
inline std::vector<int> attackedPieces(const Position &p, int c) {
	std::vector<int> r;
	for (int s = 0; s < 64; s++) {
		int pc = p.b[s];
		if (!pc || colorOf(pc) != c || typeOf(pc) == KING) continue;
		if (!p.attackersOf(s, 1 - c).empty()) r.push_back(s);
	}
	return r;
}

inline bool passedPawn(const Position &p, int s, int c) {
	int f = fileOf(s), r = rankOf(s), d = c == WHITE ? 1 : -1;
	for (int df = -1; df <= 1; df++) {
		int nf = f + df;
		if (nf < 0 || nf > 7) continue;
		for (int rr = r + d; rr >= 0 && rr < 8; rr += d)
			if (p.b[mk(nf, rr)] == (c == WHITE ? -PAWN : PAWN)) return false;
	}
	return true;
}
inline bool pawnOnFile(const Position &p, int f, int c) {
	for (int r = 0; r < 8; r++) if (p.b[mk(f, r)] == (c == WHITE ? PAWN : -PAWN)) return true;
	return false;
}

// enemy targets attacked by the piece that just moved to `sq` (the king, valuable pieces, or loose ones)
inline std::vector<int> forkTargets(const Position &A, int mover, int sq) {
	std::vector<int> r;
	int myVal = pieceValue(typeOf(A.b[sq]));
	auto loose = loosePieces(A, 1 - mover);
	for (int s = 0; s < 64; s++) {
		int pc = A.b[s];
		if (!pc || colorOf(pc) == mover) continue;
		if (typeOf(pc) == PAWN && !contains(loose, s)) continue;
		auto atk = A.attackersOf(s, mover);
		if (!contains(atk, sq)) continue;
		if (typeOf(pc) == KING || pieceValue(typeOf(pc)) > myVal || contains(loose, s)) r.push_back(s);
	}
	return r;
}

// ----------------------------------------------------------------- threats
struct Threat {
	Move m;
	std::string kind; // "mate", "win", "fork"
	int target = -1;  // square of the piece in danger (for fork: the piece that will be won)
	int gain = 0;     // points the attacker expects to win
	std::string san;
	std::string text; // plain-language description, e.g. "threatens Qxf7#"
	std::string what; // the same without the verb, e.g. "Qxf7#" / "Nxe5, winning the knight on e5 (...)"
};

// What could the opponent of `victim` do if it were his turn right now?
inline std::vector<Threat> threatsAgainst(const Position &P, int victim, size_t maxN = 3) {
	std::vector<Threat> out;
	int att = 1 - victim;
	Position Q = asIfToMove(P, att);
	int vk = Q.kingSq(victim);
	if (vk < 0 || Q.attacked(vk, att)) return out; // victim is in check: that is the threat
	for (auto &m : Q.legal()) {
		int ct = capturedType(Q, m);
		if (ct == KING) continue;
		Position A = Q.after(m);
		Threat t;
		t.m = m;
		t.san = Q.san(m);
		if (A.inCheck() && A.legal().empty()) {
			t.kind = "mate";
			t.gain = 1000;
			t.target = vk;
			t.what = "checkmate with " + t.san;
			t.text = "threatens " + t.what;
			out.push_back(t);
			continue;
		}
		if (ct) {
			int g = see(Q, m);
			if (g >= 1) {
				t.kind = "win";
				t.target = m.to;
				t.gain = g;
				bool free = P.attackersOf(m.to, victim).empty();
				t.what = t.san + ", winning the " + pieceName(ct) + " on " + sqName(m.to) + (free ? " (it is undefended)" : " (it is not protected well enough)");
				t.text = "threatens " + t.what;
				out.push_back(t);
			}
		} else if (m.promo == QUEEN && see(Q, m) >= 0) {
			t.kind = "win";
			t.target = m.to;
			t.gain = 8;
			t.what = t.san + ", promoting a pawn to a queen";
			t.text = "threatens " + t.what;
			out.push_back(t);
		} else if (!m.promo) {
			auto fk = forkTargets(A, att, m.to);
			if (fk.size() >= 2) {
				bool safe = true;
				for (auto &r : A.legal()) if (r.to == m.to && see(A, r) >= 0) { safe = false; break; }
				if (!safe) continue;
				// what would actually be won: best capture of a target other than the most valuable one
				Position B = asIfToMove(A, att);
				int bestGain = 0, second = 0, bt = -1;
				bool royal = false;
				for (int s : fk) {
					if (typeOf(A.b[s]) == KING) { royal = true; continue; }
					Move cm;
					if (!findLegal(B, sqName(m.to) + sqName(s), cm)) continue;
					int g = see(B, cm);
					if (g > bestGain) { second = bestGain; bestGain = g; bt = s; }
					else if (g > second) second = g;
				}
				// the victim saves the most valuable one; so the realistic gain is the second best target (or best if royal)
				int real = royal ? bestGain : second;
				if (real >= 1) {
					t.kind = "fork";
					t.target = bt;
					t.gain = real;
					t.what = t.san + ", a fork of the " + pieceOn(A, fk[0]) + " and the " + pieceOn(A, fk[1]);
					t.text = "threatens " + t.what;
					out.push_back(t);
				}
			}
		}
	}
	std::sort(out.begin(), out.end(), [](const Threat &a, const Threat &b) { return a.gain > b.gain; });
	std::vector<Threat> uniq;
	for (auto &t : out) {
		bool dup = false;
		for (auto &u : uniq) if (u.kind == t.kind && u.target == t.target) dup = true;
		if (!dup) uniq.push_back(t);
		if (uniq.size() >= maxN) break;
	}
	return uniq;
}

// ------------------------------------------------------------- motifs
struct PinInfo { int pinned, behind, pinner; bool absolute, skewer; };

// pins and skewers created by the sliders of colour `by` against the enemy
inline std::vector<PinInfo> findPins(const Position &p, int by) {
	std::vector<PinInfo> out;
	for (int s = 0; s < 64; s++) {
		int pc = p.b[s];
		if (!pc || colorOf(pc) != by) continue;
		int t = typeOf(pc);
		if (t != BISHOP && t != ROOK && t != QUEEN) continue;
		int d0 = t == BISHOP ? 1 : 0, step = t == QUEEN ? 1 : 2;
		for (int d = d0; d < 8; d += step) {
			int f = fileOf(s) + KG[d][0], r = rankOf(s) + KG[d][1], a = -1;
			while (onBoard(f, r)) {
				int q = p.b[mk(f, r)];
				if (q) {
					if (colorOf(q) == by) break;
					if (a < 0) a = mk(f, r);
					else {
						int ta = typeOf(p.b[a]), tb = typeOf(q);
						if (tb == KING && ta != KING) out.push_back({a, mk(f, r), s, true, false});
						else if (ta != KING && tb != KING && pieceValue(tb) > pieceValue(ta)) out.push_back({a, mk(f, r), s, false, false});
						else if (tb != KING && pieceValue(tb) >= 3 && (ta == KING || pieceValue(ta) > pieceValue(tb))) out.push_back({a, mk(f, r), s, false, true});
						break;
					}
				}
				f += KG[d][0];
				r += KG[d][1];
			}
		}
	}
	return out;
}
// pieces of colour c that are pinned to their own king (cannot legally leave the line)
inline std::vector<int> absolutelyPinned(const Position &p, int c) {
	std::vector<int> r;
	for (auto &x : findPins(p, 1 - c)) if (x.absolute && colorOf(p.b[x.pinned]) == c) r.push_back(x.pinned);
	return r;
}

// M is a checkmated position; names the pattern if it is a well-known one
inline std::pair<std::string, std::string> matePattern(const Position &M) {
	int k = M.kingSq(M.stm), opp = 1 - M.stm;
	if (k < 0) return {"", ""};
	auto chk = M.attackersOf(k, opp);
	if (chk.empty()) return {"", ""};
	int backR = M.stm == WHITE ? 0 : 7, dir = M.stm == WHITE ? 1 : -1;
	bool surrounded = true;
	for (int d = 0; d < 8; d++) {
		int f = fileOf(k) + KG[d][0], r = rankOf(k) + KG[d][1];
		if (!onBoard(f, r)) continue;
		int q = M.b[mk(f, r)];
		if (!q || colorOf(q) != M.stm) surrounded = false;
	}
	int c = chk[0], tc = typeOf(M.b[c]);
	if (chk.size() == 1 && tc == KNIGHT && surrounded) return {"a smothered mate: the king is boxed in by its own pieces and a knight delivers mate.", "smothered"};
	if (rankOf(k) == backR && (tc == ROOK || tc == QUEEN) && rankOf(c) == backR) {
		bool blocked = true;
		for (int df = -1; df <= 1; df++) {
			int f = fileOf(k) + df;
			if (f < 0 || f > 7) continue;
			int q = M.b[mk(f, backR + dir)];
			if (!q || colorOf(q) != M.stm) blocked = false;
		}
		if (blocked) return {"a back-rank mate: the king is trapped behind its own pawns on the first rank.", "backrank"};
	}
	if (chk.size() >= 2) return {"a double-check mate: two pieces give check at once, so the king can only move and has nowhere to go.", "doublecheck"};
	if (tc == QUEEN) {
		int adj = std::max(std::abs(fileOf(c) - fileOf(k)), std::abs(rankOf(c) - rankOf(k)));
		if (adj == 1) return {"a queen mate on the adjacent square, supported by another piece so the king cannot capture it.", "queen"};
	}
	return {"", ""};
}

// ---------------------------------------------------- positional features
struct Feat {
	int mobility = 0, develop = 0, center = 0, shield = 0, doubled = 0, isolated = 0, kingAtk = 0, openRooks = 0;
	bool pair = false, castled = false;
};

inline Feat features(const Position &p, int c) {
	Feat f;
	{
		Position q = p;
		q.stm = c;
		q.ep = -1;
		std::vector<Move> v;
		q.pseudo(v);
		f.mobility = (int)v.size();
	}
	static const int homeW[4] = {1, 2, 5, 6}, homeB[4] = {57, 58, 61, 62};
	const int *home = c == WHITE ? homeW : homeB;
	int sg = c == WHITE ? 1 : -1, bishops = 0, cnt[8] = {0, 0, 0, 0, 0, 0, 0, 0};
	for (int s = 0; s < 64; s++) {
		int pc = p.b[s];
		if (!pc || colorOf(pc) != c) continue;
		int t = typeOf(pc);
		if (t == BISHOP) bishops++;
		if (t == KNIGHT || t == BISHOP) {
			bool atHome = false;
			for (int i = 0; i < 4; i++) if (home[i] == s) atHome = true;
			if (!atHome) f.develop++;
		}
		if (t == PAWN) cnt[fileOf(s)]++;
		if (t == ROOK && !pawnOnFile(p, fileOf(s), c)) f.openRooks++;
	}
	f.pair = bishops >= 2;
	for (int fl = 0; fl < 8; fl++) {
		if (cnt[fl] > 1) f.doubled += cnt[fl] - 1;
		if (cnt[fl] > 0 && (fl == 0 || cnt[fl - 1] == 0) && (fl == 7 || cnt[fl + 1] == 0)) f.isolated += cnt[fl];
	}
	for (int sq : {27, 28, 35, 36}) {
		if (p.b[sq] == sg * PAWN) f.center += 2;
		else if (p.b[sq] && colorOf(p.b[sq]) == c) f.center += 1;
		f.center += std::min<int>(2, (int)p.attackersOf(sq, c).size());
	}
	int k = p.kingSq(c), backR = c == WHITE ? 0 : 7, dir = c == WHITE ? 1 : -1;
	if (k >= 0) {
		f.castled = rankOf(k) == backR && (fileOf(k) <= 2 || fileOf(k) >= 6) && !(p.castle & (c == WHITE ? 3 : 12));
		if (rankOf(k) == backR)
			for (int df = -1; df <= 1; df++) {
				int fl = fileOf(k) + df;
				if (fl < 0 || fl > 7) continue;
				if (p.b[mk(fl, backR + dir)] == sg * PAWN || p.b[mk(fl, backR + 2 * dir)] == sg * PAWN) f.shield++;
			}
		for (int d = 0; d < 8; d++) {
			int fl = fileOf(k) + KG[d][0], r = rankOf(k) + KG[d][1];
			if (!onBoard(fl, r)) continue;
			int q = p.b[mk(fl, r)];
			if (q && colorOf(q) == c) continue;
			if (p.attacked(mk(fl, r), 1 - c)) f.kingAtk++;
		}
		if (p.attacked(k, 1 - c)) f.kingAtk += 2;
	}
	return f;
}

// plain-language comparison: what does the better position have that the played one lacks?
inline std::vector<std::string> featureReasons(const Feat &B, const Feat &X, const std::string &bestSan, const std::string &san, const Voice &v) {
	std::vector<std::string> r;
	bool adv = v.lvl == Level::Advanced;
	if (B.castled && !X.castled && B.shield >= X.shield) r.push_back("King safety: " + bestSan + " castles " + v.P + " king into shelter, while " + san + " keeps it in the centre.");
	else if (B.shield - X.shield >= 1) r.push_back("King safety: " + bestSan + " keeps a fuller pawn shield (" + std::to_string(B.shield) + " pawns near the king vs " + std::to_string(X.shield) + " after " + san + ").");
	if (X.kingAtk - B.kingAtk >= 2) r.push_back("King activity & safety: after " + bestSan + ", the opponent targets " + std::to_string(B.kingAtk) + " squares around " + v.P + " king vs " + std::to_string(X.kingAtk) + " after " + san + ".");
	if (B.develop - X.develop >= 1) r.push_back("Development: " + bestSan + " activates another minor piece" + (adv ? "" : " (" + std::to_string(B.develop) + " developed vs " + std::to_string(X.develop) + ")") + ".");
	if (B.mobility - X.mobility >= 4) r.push_back("Piece activity: after " + bestSan + ", " + v.P + " pieces have " + std::to_string(B.mobility) + " legal moves vs " + std::to_string(X.mobility) + " after " + san + ". Greater mobility opens more tactical and positional choices.");
	if (B.center - X.center >= 2) r.push_back("Centre control: " + bestSan + " claims more influence over the central squares (d4, e4, d5, e5) than " + san + ", helping pieces shift quickly to either wing.");
	if (X.doubled > B.doubled) r.push_back("Pawn structure: " + bestSan + " preserves cleaner pawns, whereas " + san + " creates doubled pawns that are harder to support.");
	else if (X.isolated > B.isolated) r.push_back("Pawn structure: " + bestSan + " keeps pawns connected, while " + san + " leaves an isolated pawn without pawn support.");
	if (B.pair && !X.pair) r.push_back("Bishop pair: " + bestSan + " retains both bishops, a useful long-term asset in open positions.");
	if (B.openRooks - X.openRooks >= 1) r.push_back("Rook activity: " + bestSan + " places a rook on an open file where it can exert pressure.");
	if (r.size() > 3) r.resize(3);
	return r;
}

// ------------------------------------------------------ describing a move
// Short phrases describing what a move does ("captures the knight ...", "forks ...", "gives check ...").
// All of them are verified with the rules engine / SEE; the list is in priority order.
inline std::vector<std::string> describeMove(const Position &P, const Move &m, int recapSq = -1) {
	std::vector<std::string> out;
	int mover = P.stm, pc = P.b[m.from], t = typeOf(pc);
	Position A = P.after(m);
	int cp = capturedType(P, m);
	bool castle = isCastle(P, m);
	bool mate = A.inCheck() && A.legal().empty();
	if (mate) out.push_back("delivers checkmate");
	if (castle) out.push_back("castles, tucking the king away and bringing the rook into play");
	if (cp) {
		int g = see(P, m);
		std::string s = std::string("captures the ") + pieceName(cp) + " on " + sqName(m.to);
		if (m.to == recapSq) s = std::string("recaptures the ") + pieceName(cp) + " on " + sqName(m.to) + ", completing the exchange";
		else if (g >= seeVal(cp) && cp >= 2 && P.b[m.to]) s += " (nothing can profitably take back, so it is a free " + std::string(pieceName(cp)) + ")";
		else if (g >= 1 && seeVal(cp) > seeVal(t)) s += std::string(" - winning a ") + pieceName(cp) + " for a " + pieceName(t);
		else if (g >= 1) s += " and wins material";
		else if (g == 0 && cp >= 2) s += " in an even exchange";
		out.push_back(s);
	}
	if (m.promo) out.push_back(std::string("promotes the pawn to a ") + pieceName(m.promo));
	if (mate) { // a checkmate needs no further justification; extra phrases would only be noise
		std::vector<std::string> only{"delivers checkmate"};
		if (cp) only.push_back(std::string("captures the ") + pieceName(cp) + " on " + sqName(m.to));
		if (m.promo) only.push_back(std::string("promotes the pawn to a ") + pieceName(m.promo));
		return only;
	}
	if (A.inCheck() && !mate) out.push_back("gives check, forcing a reply");
	auto fk = forkTargets(A, mover, m.to);
	bool forked = false;
	if (fk.size() >= 2 && !castle) {
		bool safe = true;
		for (auto &r : A.legal()) if (r.to == m.to && see(A, r) >= 0) { safe = false; break; }
		if (safe || typeOf(A.b[fk[0]]) == KING || typeOf(A.b[fk[1]]) == KING) {
			forked = true;
			out.push_back(std::string("forks the ") + pieceOn(A, fk[0]) + " and the " + pieceOn(A, fk[1]));
		}
	}
	if (!castle) {
		auto pb = findPins(P, mover), pa = findPins(A, mover);
		for (auto &x : pa) {
			bool isNew = true;
			for (auto &y : pb) if (y.pinned == x.pinned && y.pinner == x.pinner) isNew = false;
			if (!isNew) continue;
			if (!x.absolute && pieceValue(typeOf(A.b[x.pinned])) < 3) continue;
			std::string a = pieceOn(A, x.pinned), bb = pieceOn(A, x.behind);
			if (x.absolute) out.push_back("pins the " + a + " against the king - it cannot legally move");
			else if (x.skewer) out.push_back("skewers the " + a + " - when it moves, the " + bb + " behind it is lost");
			else out.push_back("pins the " + a + " to the more valuable " + bb);
			break;
		}
		bool disc = false;
		for (int s2 = 0; s2 < 64 && !disc; s2++) {
			int pc2 = A.b[s2];
			if (!pc2 || colorOf(pc2) == mover || typeOf(pc2) == PAWN) continue;
			if (typeOf(pc2) != KING && pieceValue(typeOf(pc2)) < 3) continue;
			auto na = A.attackersOf(s2, mover), oa = P.attackersOf(s2, mover);
			for (int x : na) {
				int tx = typeOf(A.b[x]);
				if (x == m.to || (tx != BISHOP && tx != ROOK && tx != QUEEN) || contains(oa, x)) continue;
				out.push_back("uncovers an attack: the " + pieceOn(A, x) + " now attacks the " + pieceOn(A, s2));
				disc = true;
				break;
			}
		}
	}
	if (!forked && !castle && !mate) {
		auto lb = loosePieces(P, 1 - mover), la = loosePieces(A, 1 - mover);
		std::vector<std::string> nw;
		for (int s : la) if (!contains(lb, s) && s != m.to) nw.push_back(pieceOn(A, s));
		if (!nw.empty() && !cp) out.push_back("attacks the loose " + nw[0] + ", threatening to win it");
	}
	{
		auto lb = loosePieces(P, mover), la = loosePieces(A, mover);
		for (int s : lb) {
			if (s == m.from && !contains(la, m.to)) { out.push_back(std::string("moves the attacked ") + pieceName(t) + " out of danger"); break; }
			if (s != m.from && !contains(la, s)) { out.push_back("protects the " + pieceOn(P, s) + " which was under attack"); break; }
		}
	}
	int backR = mover == WHITE ? 0 : 7;
	if (P.full <= 12 && (t == KNIGHT || t == BISHOP) && rankOf(m.from) == backR && rankOf(m.to) != backR)
		out.push_back(std::string("develops the ") + pieceName(t) + " to an active square");
	if (t == PAWN && (m.to == mk(3, 3) || m.to == mk(4, 3) || m.to == mk(3, 4) || m.to == mk(4, 4)) && P.full <= 15)
		out.push_back("grabs space in the center");
	if (t == ROOK) {
		int f = fileOf(m.to);
		if (!pawnOnFile(A, f, mover) && !pawnOnFile(A, f, 1 - mover)) out.push_back(std::string("puts the rook on the open ") + char('a' + f) + "-file");
		else if (!pawnOnFile(A, f, mover)) out.push_back(std::string("puts the rook on the semi-open ") + char('a' + f) + "-file, pressuring enemy pawns");
	}
	if (t == KING && !castle && nonPawnMaterial(P) <= 20) out.push_back("activates the king - in endgames the king is a fighting piece");
	if (t == PAWN && nonPawnMaterial(P) <= 26 && passedPawn(P, m.from, mover) && !cp) out.push_back("pushes a passed pawn, which ties down the opponent's pieces");
	return out;
}

// Constructive positional notes when there is no concrete tactical loss
inline std::vector<std::string> flawsOf(const Position &P, const Move &m, const Voice &v) {
	std::vector<std::string> out;
	int mover = P.stm, t = typeOf(P.b[m.from]);
	Position A = P.after(m);
	int backR = mover == WHITE ? 0 : 7;
	int mask = mover == WHITE ? 3 : 12;
	if (!isCastle(P, m) && (P.castle & mask) == mask && (A.castle & mask) == 0)
		out.push_back("moving the king forfeits the option to castle later");
	else if (!isCastle(P, m) && ((P.castle & mask) != (A.castle & mask)) && (P.castle & mask))
		out.push_back("moving this rook gives up one side's castling option");
	auto homePieces = [&] {
		int home = 0;
		for (int f = 0; f < 8; f++) {
			int q = P.b[mk(f, backR)];
			if (q && colorOf(q) == mover && (typeOf(q) == KNIGHT || typeOf(q) == BISHOP)) home++;
		}
		return home;
	};
	if (t == QUEEN && P.full <= 8 && homePieces() >= 2) out.push_back("bringing the queen out early while minor pieces are still at home lets the opponent gain tempo by challenging it");
	if (P.full <= 10 && (t == KNIGHT || t == BISHOP) && rankOf(m.from) != backR && homePieces() >= 2)
		out.push_back("re-moving an already developed piece delays bringing the remaining minor pieces into play");
	if (t == KNIGHT && (fileOf(m.to) == 0 || fileOf(m.to) == 7) && !capturedType(P, m)) out.push_back("a knight on the edge of the board covers fewer central squares than one developed toward the centre");
	if (t == PAWN && fileOf(m.from) >= 5) {
		int k = P.kingSq(mover);
		if (k >= 0 && rankOf(k) == backR && fileOf(k) >= 5 && !isCastle(P, m) && P.full > 3)
			out.push_back("advancing this pawn opens squares in front of " + v.P + " king");
	}
	return out;
}

// ----------------------------------------------------- sacrifice detection
// How many points of material does the mover give up (and not get back) along `line`
// (the played move followed by the engine's continuation)? Returns 0 for ordinary trades.
struct SacInfo {
	int points = 0;
	bool mateInLine = false;
	int piece = 0;
	int square = -1;
	bool declined = false;
	std::string captureSan;
};
inline SacInfo detectSacrifice(const Position &P, const std::vector<Move> &line) {
	SacInfo si;
	if (line.empty()) return si;
	int mover = P.stm;
	int base = matDiff(P, mover);
	size_t used = 0;
	Position E = playSettled(P, line, std::min<size_t>(line.size(), 2), std::min<size_t>(line.size(), 8), &used);
	bool mate = false;
	{
		Position X = P;
		for (size_t i = 0; i < line.size() && i < 12; i++) X = X.after(line[i]);
		mate = X.legal().empty() && X.inCheck();
	}
	int net = settledDiff(E, mover) - base;
	si.mateInLine = mate;
	if (net <= -2) {
		si.points = -net;
		// which piece did the opponent take? first capture by the opponent in the line
		Position X = P;
		for (size_t i = 0; i < used && i < line.size(); i++) {
			int ct = capturedType(X, line[i]);
			if (i % 2 == 1 && ct && ct != PAWN) { si.piece = ct; si.square = line[i].to; break; }
			X = X.after(line[i]);
		}
		if (!si.piece) { // quiet sacrifice: the piece that is later lost is the one the opponent captures first
			X = P;
			for (size_t i = 0; i < used && i < line.size(); i++) {
				int ct = capturedType(X, line[i]);
				if (i % 2 == 1 && ct) { si.piece = ct; si.square = line[i].to; break; }
				X = X.after(line[i]);
			}
		}
	}
	return si;
}

} // namespace ch

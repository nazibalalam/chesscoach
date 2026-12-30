// import.hpp - turn pasted text into a position (FEN) or a game (PGN), with strict validation.
// Illegal positions are rejected here because they can crash a UCI engine.
#pragma once
#include <algorithm>
#include <sstream>
#include <string>
#include <vector>

#include "board.hpp"

namespace ch {

// Empty string = legal enough to analyse. Also repairs impossible castling / en-passant flags.
inline std::string checkPosition(Position &p) {
	int kings[2] = {0, 0}, pawns[2] = {0, 0}, total[2] = {0, 0};
	for (int s = 0; s < 64; s++) {
		int pc = p.b[s];
		if (!pc) continue;
		int c = colorOf(pc), t = typeOf(pc);
		total[c]++;
		if (t == KING) kings[c]++;
		if (t == PAWN) {
			pawns[c]++;
			if (rankOf(s) == 0 || rankOf(s) == 7) return "a pawn is standing on the first or last rank";
		}
	}
	for (int c = 0; c < 2; c++) {
		std::string who = c == WHITE ? "White" : "Black";
		if (kings[c] != 1) return who + " must have exactly one king";
		if (pawns[c] > 8) return who + " has more than 8 pawns";
		if (total[c] > 16) return who + " has more than 16 pieces";
	}
	if (p.attacked(p.kingSq(1 - p.stm), p.stm)) return "the side that is not to move is in check";
	if (p.attackersOf(p.kingSq(p.stm), 1 - p.stm).size() > 2) return "the king is attacked by more than two pieces";
	if (p.b[4] != KING) p.castle &= ~3;
	if (p.b[60] != -KING) p.castle &= ~12;
	if (p.b[7] != ROOK) p.castle &= ~1;
	if (p.b[0] != ROOK) p.castle &= ~2;
	if (p.b[63] != -ROOK) p.castle &= ~4;
	if (p.b[56] != -ROOK) p.castle &= ~8;
	if (p.ep >= 0) {
		int r = p.stm == WHITE ? 5 : 2, pawnSq = p.ep + (p.stm == WHITE ? -8 : 8);
		if (rankOf(p.ep) != r || p.b[p.ep] || p.b[pawnSq] != (p.stm == WHITE ? -PAWN : PAWN)) p.ep = -1;
	}
	return "";
}

inline std::string trimmedImport(const std::string &s) {
	size_t a = s.find_first_not_of(" \t\r\n"), b = s.find_last_not_of(" \t\r\n");
	return a == std::string::npos ? "" : s.substr(a, b - a + 1);
}

// Accepts 1-6 FEN fields; missing ones get sensible defaults.
inline bool readFen(const std::string &text, Position &out, std::string &err) {
	std::istringstream in(text);
	std::vector<std::string> f;
	std::string x;
	while (in >> x) f.push_back(x);
	if (f.empty()) { err = "the FEN is empty"; return false; }
	if (f.size() > 6) { err = "a FEN has at most six fields"; return false; }
	int ranks = 1, width = 0;
	for (char c : f[0]) {
		if (c == '/') {
			if (width != 8) { err = "rank " + std::to_string(9 - ranks) + " does not have 8 squares"; return false; }
			ranks++;
			width = 0;
		} else if (c >= '1' && c <= '8') width += c - '0';
		else if (std::string("pnbrqkPNBRQK").find(c) != std::string::npos) width++;
		else { err = std::string("unexpected character '") + c + "' in the board"; return false; }
		if (width > 8) { err = "a rank has more than 8 squares"; return false; }
	}
	if (ranks != 8 || width != 8) { err = "the board needs 8 ranks of 8 squares"; return false; }
	const char *def[] = {"", "w", "-", "-", "0", "1"};
	while (f.size() < 6) f.push_back(def[f.size()]);
	if (f[1] != "w" && f[1] != "b") { err = "the side to move must be 'w' or 'b'"; return false; }
	std::string full = f[0];
	for (int i = 1; i < 6; i++) full += " " + f[i];
	Position p;
	if (!p.setFen(full)) { err = "both sides need a king"; return false; }
	err = checkPosition(p);
	if (!err.empty()) return false;
	out = p;
	return true;
}

struct Import {
	enum Kind { None, Fen, Pgn } kind = None;
	Position pos; // Fen
	Game game;    // Pgn
	std::string error, summary;
};

inline void replaceAllImport(std::string &s, const std::string &a, const std::string &b) {
	for (size_t p = 0; (p = s.find(a, p)) != std::string::npos; p += b.size()) s.replace(p, a.size(), b);
}

inline Import parseImport(std::string text) {
	Import r;
	replaceAllImport(text, "\xEF\xBB\xBF", "");
	replaceAllImport(text, "\xC2\xA0", " ");
	replaceAllImport(text, "\xE2\x80\x9C", "\"");
	replaceAllImport(text, "\xE2\x80\x9D", "\"");
	replaceAllImport(text, "\xC2\xBD", "1/2");
	replaceAllImport(text, "\xE2\x80\xA6", "...");
	replaceAllImport(text, "e.p.", "");
	std::string t = trimmedImport(text);
	if (t.empty()) { r.error = "Paste a FEN position or a PGN game."; return r; }
	std::string f = t;
	if (f.rfind("FEN:", 0) == 0 || f.rfind("fen:", 0) == 0) f = trimmedImport(f.substr(4));
	if (f.rfind("position fen ", 0) == 0) f = trimmedImport(f.substr(13));
	if (f.size() > 1 && f.front() == '"' && f.back() == '"') f = f.substr(1, f.size() - 2);
	std::string board = f.substr(0, f.find_first_of(" \t\r\n"));
	if (f[0] != '[' && std::count(board.begin(), board.end(), '/') >= 4) {
		if (f.find('\n') != std::string::npos) { r.error = "Paste a single FEN, or a PGN with a [FEN \"...\"] tag."; return r; }
		if (readFen(f, r.pos, r.error)) {
			r.kind = Import::Fen;
			r.summary = std::string("FEN position, ") + (r.pos.stm == WHITE ? "White" : "Black") + " to move";
		} else r.error = "Invalid FEN: " + r.error + ".";
		return r;
	}
	Game g;
	std::string err;
	if (!parsePgn(t, g, err)) { r.error = "Could not read the PGN: " + err + "."; return r; }
	if (g.tags.count("FEN")) {
		Position p;
		if (!readFen(g.tags["FEN"], p, err)) { r.error = "Invalid FEN tag: " + err + "."; return r; }
		g.start = p;
	}
	if (g.moves.empty()) {
		if (g.tags.count("FEN")) {
			r.kind = Import::Fen;
			r.pos = g.start;
			r.summary = "Position from the PGN's FEN tag";
		} else r.error = "No moves found. Paste a FEN position or PGN moves such as 1. e4 e5 2. Nf3.";
		return r;
	}
	r.kind = Import::Pgn;
	r.game = g;
	auto name = [&](const char *k, const char *d) {
		return g.tags.count(k) && g.tags.at(k) != "?" ? g.tags.at(k) : std::string(d);
	};
	r.summary = "PGN game, " + name("White", "White") + " vs " + name("Black", "Black") + ", " +
	            std::to_string(g.moves.size()) + " half-moves" + (g.result != "*" ? ", result " + g.result : "");
	return r;
}

} // namespace ch

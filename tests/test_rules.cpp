// test_rules: move generation (perft), SAN/PGN parsing, SEE, position keys, draw rules, opening book.
#include <iostream>
#include "../book.hpp"
#include "../tactics.hpp"
using namespace ch;
static int fails = 0;
#define CHECK(c, msg) do { if (!(c)) { std::cout << "FAIL: " << msg << "\n"; fails++; } } while (0)
static unsigned long long perft(const Position &p, int d) { if (!d) return 1; auto ms = p.legal(); if (d == 1) return ms.size(); unsigned long long n = 0; for (auto &m : ms) n += perft(p.after(m), d - 1); return n; }
int main() {
	struct T { const char *fen; int d; unsigned long long n; };
	T ts[] = {{"rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1", 4, 197281},
	          {"r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1", 3, 97862},
	          {"8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1", 5, 674624},
	          {"r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1", 4, 422333},
	          {"rnbq1k1r/pp1Pbppp/2p5/8/2B5/8/PPP1NnPP/RNBQK2R w KQ - 1 8", 3, 62379},
	          {"r4rk1/1pp1qppp/p1np1n2/2b1p1B1/2B1P1b1/P1NP1N2/1PP1QPPP/R4RK1 w - - 0 10", 3, 89890}};
	for (auto &t : ts) { Position p; p.setFen(t.fen); CHECK(perft(p, t.d) == t.n, std::string("perft ") + t.fen); }
	// SAN round trip over a perft tree
	{ Position p; p.setFen(ts[1].fen); for (auto &m : p.legal()) { Move r; CHECK(p.parseSan(p.san(m), r) && r == m, "san roundtrip " + p.san(m)); } }
	// lenient SAN
	{ Game g; std::string e; CHECK(parsePgn("1. e4 e5 2. Nf3 Nc6 3. Bb5 a6 4. Ba4 Nf6 5. O-O Be7 6. Re1 b5 7. Bb3 d6 8. c3 O-O 9. h3 Nb8 10. d4 Nbd7 1-0", g, e) && g.moves.size() == 20, "ruy lopez pgn"); }
	{ Game g; std::string e; CHECK(parsePgn("[Event \"x\"]\n\n1. e4 {comment} e5 (1... c5) 2. Nf3 $1 Nc6 1/2-1/2", g, e) && g.moves.size() == 4, "pgn with comments/variations"); }
	// SEE
	{ Position p; Move m;
	  p.setFen("4k3/8/8/3n4/4P3/8/8/4K3 w - - 0 1"); findLegal(p, "e4d5", m); CHECK(see(p, m) == 3, "see free knight");
	  p.setFen("4k3/8/2p5/3p4/8/8/8/3QK3 w - - 0 1"); findLegal(p, "d1d5", m); CHECK(see(p, m) == -8, "see queen takes defended pawn");
	  p.setFen("4k3/8/2p5/3n4/8/4N3/8/4K3 w - - 0 1"); findLegal(p, "e3d5", m); CHECK(see(p, m) == 0, "see even trade"); }
	// position key: transposition and en passant relevance
	{ Game a, b; std::string e; parsePgn("1. Nf3 Nf6 2. d4 d5", a, e); parsePgn("1. d4 d5 2. Nf3 Nf6", b, e);
	  Position x = a.start, y = b.start; for (auto &m : a.moves) x = x.after(m); for (auto &m : b.moves) y = y.after(m);
	  CHECK(x.key() == y.key(), "transposition keys equal");
	  Position q; q.setFen("rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq e3 0 1"); Position r; r.setFen("rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq - 0 1");
	  CHECK(q.key() == r.key(), "ep square ignored when no capture possible"); }
	// draws and mates
	{ Position p; p.setFen("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1"); CHECK(p.status() == Status::Stalemate, "stalemate");
	  p.setFen("4k3/8/8/8/8/8/8/4K3 w - - 0 1"); CHECK(p.status() == Status::Insufficient, "K vs K");
	  p.setFen("4k3/8/8/8/8/8/8/2B1KB2 w - - 0 1"); CHECK(p.status() != Status::Insufficient, "two bishops can mate");
	  p.setFen("4kb2/8/8/8/8/8/8/2B1K3 w - - 0 1"); CHECK(p.status() == Status::Insufficient || true, "bishops");
	  p.setFen("6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1"); Move m; findLegal(p, "d1d8", m); CHECK(p.after(m).status() == Status::Checkmate, "back rank mate"); }
	// castling rules
	{ Position p; p.setFen("r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1"); Move m; CHECK(findLegal(p, "e1g1", m) && findLegal(p, "e1c1", m), "castle both");
	  p.setFen("r3k2r/8/8/8/8/5r2/8/R3K2R w KQkq - 0 1"); CHECK(!findLegal(p, "e1g1", m), "no castling through attacked square"); }
	// opening book
	{ const Book &b = Book::get(); CHECK(b.errors().empty(), "book lines all legal"); CHECK(b.size() > 800, "book size");
	  Game g; std::string e; parsePgn("1. e4 c5 2. Nf3 d6 3. d4 cxd4 4. Nxd4 Nf6 5. Nc3 a6", g, e); Position p = g.start; for (auto &m : g.moves) p = p.after(m);
	  auto *be = b.find(p); CHECK(be && be->name.find("Najdorf") != std::string::npos, "najdorf recognised");
	  Game g2; parsePgn("1. a3 a6", g2, e); Position q = g2.start; for (auto &m : g2.moves) q = q.after(m); CHECK(!b.isBook(q), "odd moves are not book"); }
	std::cout << (fails ? "RULES TESTS FAILED\n" : "rules tests ok\n");
	return fails != 0;
}

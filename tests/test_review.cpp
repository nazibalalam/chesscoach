// test_review: accuracy regression tests for the coach, using a real Stockfish (set $STOCKFISH).
#include <map>
#include "../coach.hpp"
using namespace ch;
static int fails = 0;
#define CHECK(c, msg) do { if (!(c)) { std::cout << "FAIL: " << msg << "\n"; fails++; } } while (0)
static Engine eng;
static std::map<std::string, Analysis> cache;
static AnalyseFn an = [](const Position &p, int d, int mpv) {
	std::string k = p.fen() + "#" + std::to_string(d) + "#" + std::to_string(mpv);
	auto it = cache.find(k); if (it != cache.end()) return it->second;
	return cache[k] = evalPosition(eng, p, d, 0, mpv);
};
static std::vector<Review> review(const std::string &pgn, int depth, Level lvl = Level::Intermediate) {
	Game g; std::string e; if (!parsePgn(pgn, g, e)) { std::cout << "PGN error " << e << "\n"; exit(2); }
	std::vector<Position> ps{g.start}; for (auto &m : g.moves) ps.push_back(ps.back().after(m));
	return reviewGame(ps, g.moves, an, depth, [&](size_t i) { return Voice::side(ps[i].stm, lvl); }).reviews;
}
static std::string all(const Review &r) { std::string s = r.summary + " " + r.special; for (auto &l : r.lines) s += " " + l; return s; }
int main() {
	std::string err;
	if (!eng.start(getenv("STOCKFISH") ? getenv("STOCKFISH") : "/usr/games/stockfish", err)) { std::cout << "cannot start Stockfish: " << err << "\n"; return 2; }
	eng.option("Threads", "1"); eng.option("Hash", "64"); eng.ready();
	const int D = 13;
	// ---- 1. Morphy's Opera Game
	{
		auto rv = review("1. e4 e5 2. Nf3 d6 3. d4 Bg4 4. dxe5 Bxf3 5. Qxf3 dxe5 6. Bc4 Nf6 7. Qb3 Qe7 8. Nc3 c6 9. Bg5 b5 10. Nxb5 cxb5 11. Bxb5+ Nbd7 12. O-O-O Rd8 13. Rxd7 Rxd7 14. Rd1 Qe6 15. Bxd7+ Nxd7 16. Qb8+ Nxb8 17. Rd8# 1-0", D);
		int brill = 0; for (auto &r : rv) brill += r.cls == "Brilliant";
		CHECK(brill == 1 && rv[30].san == "Qb8+" && rv[30].cls == "Brilliant", "Qb8+ is the only Brilliant move");
		CHECK(rv[30].sacPoints >= 9, "queen sacrifice measured at 9 points");
		CHECK(rv[30].special.find("queen") != std::string::npos, "brilliant explanation names the queen");
		CHECK(rv[32].cls != "Brilliant" && rv[32].cls != "Blunder", "mating Rd8# is not Brilliant");
		const Review &bx = rv[7]; // 4...Bxf3 is an even trade
		CHECK(bx.san == "Bxf3", "indexing");
		std::string t = lower(all(bx));
		CHECK(t.find("hangs") == std::string::npos && t.find("free bishop") == std::string::npos && t.find("for free") == std::string::npos, "Bxf3 trade is not described as a hanging/free piece");
		CHECK(rv[0].cls == "Book" && rv[0].openingName.find("King's Pawn") != std::string::npos, "1.e4 is Book");
		for (auto &r : rv) if (r.cls == "Great") CHECK(r.wpBest - r.wpSecond >= 20, "Great requires a big gap to the second-best move");
	}
	// ---- 2. allowed mate (Scholar's mate pattern): 3...Nf6?? allows Qxf7#
	{
		auto rv = review("1. e4 e5 2. Bc4 Nc6 3. Qh5 Nf6 4. Qxf7# 1-0", D);
		const Review &r = rv[5];
		CHECK(r.san == "Nf6" && isBadCls(r.cls), "3...Nf6 is a mistake or worse");
		CHECK(r.theme == "allowed_mate", "theme allowed_mate, got " + r.theme);
		CHECK(all(r).find("checkmate") != std::string::npos || all(r).find("mate") != std::string::npos, "explanation mentions mate");
		CHECK(rv[6].cls == "Best", "Qxf7# is Best");
	}
	// ---- 3. missed forced mate
	{
		auto rv = review("1. e4 e5 2. Bc4 Nc6 3. Qh5 Nf6 4. d3 1-0", D);
		const Review &r = rv[6];
		CHECK(r.missedMate && isBadCls(r.cls) && r.theme == "missed_mate", "missing Qxf7# is flagged: " + r.cls + " " + r.theme);
		CHECK(all(r).find("Qxf7#") != std::string::npos, "explanation shows the missed mate");
	}
	// ---- 4. losing the queen to a defended pawn: material loss is real and explained
	{
		auto rv = review("1. e4 e5 2. Qh5 Nc6 3. Qxe5+ Nxe5 0-1", D);
		const Review &r = rv[4];
		CHECK(r.cls == "Blunder", "Qxe5+?? is a blunder, got " + r.cls);
		CHECK(r.theme == "bad_trade" || r.theme == "hung_piece", "theme: " + r.theme);
		CHECK(lower(all(r)).find("queen") != std::string::npos, "explanation mentions the queen");
	}
	// ---- 5. walking into mate in one move
	{
		auto rv = review("1. f3 e5 2. g4 Qh4# 0-1", D);
		CHECK(rv[2].cls == "Blunder" && rv[2].theme == "allowed_mate", "2.g4?? allows mate: " + rv[2].cls + " " + rv[2].theme);
		CHECK(rv[3].cls == "Best", "Qh4# is Best");
	}
	// ---- 6. levels change the wording but not the verdict
	{
		std::string pgn = "1. e4 e5 2. Qh5 Nc6 3. Qxe5+ Nxe5 0-1";
		auto b = review(pgn, D, Level::Beginner), a = review(pgn, D, Level::Advanced);
		CHECK(b[4].cls == a[4].cls, "same verdict at every level");
		CHECK(b[4].evalBeforePlain.find("(+") == std::string::npos && b[4].evalBeforePlain.find("(-") == std::string::npos, "beginner text has no pawn-unit numbers: " + b[4].evalBeforePlain);
		CHECK(a[4].evalBeforePlain.find("(") != std::string::npos, "advanced text shows the evaluation number");
		CHECK(b[4].lines.size() <= a[4].lines.size() + 2, "beginner text is not longer than needed");
	}
	// ---- 7. a context check: a move that keeps a won position is never a Blunder
	{
		Position p; p.setFen("6k1/5ppp/8/8/8/8/5PPP/3RR1K1 w - - 0 1"); // white wins in many ways
		Move m; findLegal(p, "g2g3", m);
		Review r = reviewOne(p, m, an, D, Voice::side(WHITE), ReviewCtx{});
		CHECK(r.cls != "Blunder", "keeping a crushing position is not a blunder: " + r.cls);
	}
	std::cout << (fails ? "REVIEW TESTS FAILED\n" : "review tests ok\n");
	return fails != 0;
}

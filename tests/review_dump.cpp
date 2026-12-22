// review_dump: dev tool - review a PGN with Stockfish and print every classification + explanation.
#include <fstream>
#include <map>
#include <sstream>
#include "../coach.hpp"
using namespace ch;
int main(int argc, char **argv) {
	if (argc < 2) { std::cerr << "usage: review_dump game.pgn [depth] [level 0-2] [all]\n"; return 1; }
	int depth = argc > 2 ? atoi(argv[2]) : 14;
	Level lvl = argc > 3 ? (Level)atoi(argv[3]) : Level::Intermediate;
	bool all = argc > 4;
	std::ifstream f(argv[1]); std::stringstream ss; ss << f.rdbuf();
	Game g; std::string err;
	if (!parsePgn(ss.str(), g, err)) { std::cerr << err << "\n"; return 1; }
	ui::color = false;
	Engine e; if (!e.start(getenv("STOCKFISH") ? getenv("STOCKFISH") : "/usr/games/stockfish", err)) { std::cerr << err << "\n"; return 1; }
	e.option("Threads", "2"); e.option("Hash", "128"); e.ready();
	std::map<std::string, Analysis> cache;
	AnalyseFn an = [&](const Position &p, int d, int mpv) {
		std::string k = p.fen() + "#" + std::to_string(d) + "#" + std::to_string(mpv);
		auto it = cache.find(k); if (it != cache.end()) return it->second;
		return cache[k] = evalPosition(e, p, d, 0, mpv);
	};
	std::vector<Position> ps{g.start};
	for (auto &m : g.moves) ps.push_back(ps.back().after(m));
	auto gr = reviewGame(ps, g.moves, an, depth, [&](size_t i) { return Voice::side(ps[i].stm, lvl); });
	std::map<std::string,int> cnt;
	for (auto &r : gr.reviews) {
		cnt[r.cls]++;
		std::cout << moveLabel(r) << clsSymbol(r.cls) << "  [" << r.cls << "]  drop " << (int)r.drop << "  eval " << fmtEval(whitePov(r.sPlayed, r.mover)) << "  best " << r.bestSan << (r.book ? "  <" + r.openingName + ">" : "") << "\n";
		bool show = all || r.cls == "Brilliant" || r.cls == "Great" || isBadCls(r.cls);
		if (!show) continue;
		std::cout << "    * " << r.summary << "\n";
		if (!r.special.empty()) std::cout << "    # " << r.special << "\n";
		for (auto &s : r.what) std::cout << "    what: " << s << "\n";
		for (auto &s : r.why) std::cout << "    why: " << s << "\n";
		for (auto &s : r.fix) std::cout << "    fix: " << s << "\n";
		if (!r.think.empty()) std::cout << "    think: " << r.think << "\n";
	}
	for (auto &kv : cnt) std::cout << kv.first << "=" << kv.second << " ";
	std::cout << "\n";
}

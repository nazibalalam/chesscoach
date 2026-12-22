// mine_puzzles: build a verified puzzle set from imperfect Stockfish self-play.
// usage: mine_puzzles <seed> <seconds> <out.txt> [stockfish]
// Output lines:  fen | uci uci uci ... | theme,theme | rating
#include <chrono>
#include <fstream>
#include <random>
#include <set>

#include "../coach.hpp"
using namespace ch;

static int cpOf(const Score &s) { return s.cp(); }

int main(int argc, char **argv) {
	if (argc < 4) { std::cerr << "usage: mine_puzzles seed seconds out.txt [stockfish]\n"; return 1; }
	unsigned seed = (unsigned)atoi(argv[1]);
	double budget = atof(argv[2]);
	std::string outPath = argv[3], err;
	Engine e;
	if (!e.start(argc > 4 ? argv[4] : "/usr/games/stockfish", err)) { std::cerr << err << "\n"; return 1; }
	e.option("Threads", "1"); e.option("Hash", "64"); e.ready();
	std::mt19937 rng(seed);
	auto t0 = std::chrono::steady_clock::now();
	auto elapsed = [&] { return std::chrono::duration<double>(std::chrono::steady_clock::now() - t0).count(); };
	std::ofstream out(outPath, std::ios::app);
	std::set<std::string> seen;
	int found = 0, games = 0;

	auto verify = [&](const Position &P) -> bool {
		std::vector<std::string> sol;
		Position pos = P;
		int mover = P.stm, steps = 0;
		bool mate = false;
		int base = matDiff(P, mover);
		std::vector<Move> seq;
		for (; steps < 3; steps++) {
			Analysis a = evalPosition(e, pos, 15, 0, 2);
			if (a.lines.empty() || a.lines[0].pv.empty()) return false;
			Score b = a.lines[0].score;
			if (steps == 0) {
				bool unique = a.lines.size() < 2 || a.lines[1].pv.empty();
				if (!unique) {
					Score s2 = a.lines[1].score;
					if (b.mate && b.v > 0 && !(s2.mate && s2.v > 0)) unique = true;
					else if (!b.mate && !s2.mate && cpOf(b) - cpOf(s2) >= 220 && cpOf(b) >= 250) unique = true;
					else if (b.mate && b.v > 0 && s2.mate && s2.v > 0 && s2.v - b.v >= 3) unique = true;
				}
				if (!unique) return false;
				if (!(b.mate ? b.v > 0 : cpOf(b) >= 250)) return false;
			} else if (!(b.mate ? b.v > 0 : cpOf(b) >= 250)) return false;
			Move m;
			if (!findLegal(pos, a.lines[0].pv[0], m)) return false;
			sol.push_back(m.uci());
			seq.push_back(m);
			pos = pos.after(m);
			if (pos.legal().empty()) { mate = pos.inCheck(); if (!mate) return false; break; }
			// stop once material is clearly won after a settled line
			Analysis r = evalPosition(e, pos, 13, 0, 1);
			if (r.lines.empty() || r.lines[0].pv.empty()) return false;
			Move rm;
			if (!findLegal(pos, r.lines[0].pv[0], rm)) return false;
			sol.push_back(rm.uci());
			seq.push_back(rm);
			pos = pos.after(rm);
			int gain = settledDiff(pos, mover) - base;
			if (gain >= 2 && !capturedType(pos, rm) ) { steps++; break; }
			if (gain >= 3) { steps++; break; }
		}
		if (!mate) {
			int gain = settledDiff(pos, mover) - base;
			if (gain < 2) return false;
		}
		if (sol.size() % 2 == 0 && !mate) { /* ends on opponent move: fine */ }
		// ---- themes
		std::vector<std::string> th;
		Move m1 = seq[0];
		Position A = P.after(m1);
		auto d = describeMove(P, m1);
		auto has = [&](const char *k) { for (auto &s : d) if (s.find(k) != std::string::npos) return true; return false; };
		int userMoves = (int)(sol.size() + 1) / 2;
		if (mate) {
			th.push_back("mate");
			th.push_back("mateIn" + std::to_string(std::min(userMoves, 4)));
			Position M = P;
			for (auto &mv : seq) M = M.after(mv);
			auto mp = matePattern(M);
			if (mp.second == "backrank") th.push_back("backRank");
			else if (mp.second == "smothered") th.push_back("smothered");
			else if (mp.second == "doublecheck") th.push_back("doubleCheck");
		}
		if (has("forks")) th.push_back("fork");
		if (has("pins the")) th.push_back("pin");
		if (has("skewers")) th.push_back("skewer");
		if (has("uncovers")) th.push_back("discovered");
		if (has("free ")) th.push_back("hangingPiece");
		bool promo = false;
		for (auto &mv : seq) if (mv.promo) promo = true;
		if (promo) th.push_back("promotion");
		SacInfo sac = detectSacrifice(P, seq);
		if (sac.points >= 3 && !mate) th.push_back("sacrifice");
		else if (sac.points >= 3 && mate) th.push_back("sacrifice");
		if (A.inCheck() && A.attackersOf(A.kingSq(A.stm), mover).size() >= 2) th.push_back("doubleCheck");
		if (nonPawnMaterial(P) <= 16) th.push_back("endgame");
		if (th.empty() || (th.size() == 1 && th[0] == "endgame")) th.push_back("tactic");
		std::sort(th.begin(), th.end());
		th.erase(std::unique(th.begin(), th.end()), th.end());
		// ---- difficulty
		int rating = 800 + 120 * (userMoves - 1);
		if (!capturedType(P, m1) && !A.inCheck()) rating += 250;
		if (sac.points >= 3) rating += 250;
		for (auto &t : th) if (t == "smothered") rating += 200;
		Analysis shallow = evalPosition(e, P, 5, 0, 1);
		if (shallow.lines.empty() || shallow.lines[0].pv.empty() || shallow.lines[0].pv[0] != sol[0]) rating += 200;
		rating = std::max(600, std::min(2200, rating));
		std::string line = P.fen() + "|";
		for (size_t i = 0; i < sol.size(); i++) line += (i ? " " : "") + sol[i];
		line += "|";
		for (size_t i = 0; i < th.size(); i++) line += (i ? "," : "") + th[i];
		line += "|" + std::to_string(rating);
		out << line << "\n";
		out.flush();
		return true;
	};

	while (elapsed() < budget) {
		games++;
		Position pos;
		// random-ish opening
		int plies = 0;
		while (pos.status() == Status::Ongoing && plies < 160 && elapsed() < budget) {
			Analysis a = evalPosition(e, pos, 9, 0, 3);
			if (a.lines.empty() || a.lines[0].pv.empty()) break;
			// screening for a unique, winning tactic
			if (plies >= 8 && a.lines.size() >= 2 && !a.lines[1].pv.empty()) {
				Score b = a.lines[0].score, s2 = a.lines[1].score;
				bool cand = false;
				if (b.mate && b.v > 0 && b.v <= 4 && (!(s2.mate && s2.v > 0) || s2.v - b.v >= 3)) cand = true;
				else if (!b.mate && !s2.mate && cpOf(b) >= 280 && cpOf(b) - cpOf(s2) >= 240) cand = true;
				if (cand && abs(matDiff(pos, pos.stm)) <= 6) {
					std::string key = pos.key();
					if (!seen.count(key)) {
						seen.insert(key);
						if (verify(pos)) found++;
					}
				}
			}
			// choose the move: mostly best, sometimes an inferior one so that tactics arise
			size_t pick = 0;
			double r = std::uniform_real_distribution<>(0, 1)(rng);
			if (plies < 6) pick = std::uniform_int_distribution<size_t>(0, a.lines.size() - 1)(rng);
			else if (r < 0.28 && a.lines.size() > 1) pick = std::uniform_int_distribution<size_t>(1, a.lines.size() - 1)(rng);
			if (a.lines[pick].pv.empty()) pick = 0;
			Move m;
			if (!findLegal(pos, a.lines[pick].pv[0], m)) break;
			pos = pos.after(m);
			plies++;
		}
	}
	std::cerr << "games " << games << " puzzles " << found << " time " << (int)elapsed() << "s\n";
}

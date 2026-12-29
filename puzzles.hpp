// puzzles.hpp - puzzle trainer logic (no GUI): library, session state machine, hints, rating, explanations.
#pragma once
#include <map>
#include <random>
#include <set>
#include <sstream>

#include "coach.hpp"
#include "puzzles_data.hpp"

namespace ch {

struct Puzzle {
	std::string id, fen, title, note;
	std::vector<std::string> sol;      // UCI: user move, reply, user move, ...
	std::vector<std::string> accepted; // extra acceptable first moves (game-derived puzzles)
	std::vector<std::string> themes;
	int rating = 1000;
	bool fromGame = false;
	bool hasTheme(const std::string &t) const { return std::find(themes.begin(), themes.end(), t) != themes.end(); }
};

inline std::string puzzleThemeLabel(const std::string &t) {
	static const std::vector<std::pair<std::string, std::string>> L = {
	    {"mate", "Checkmate"}, {"mateIn1", "Mate in 1"}, {"mateIn2", "Mate in 2"}, {"mateIn3", "Mate in 3"}, {"mateIn4", "Mate in 4"},
	    {"backRank", "Back-rank mate"}, {"smothered", "Smothered mate"}, {"doubleCheck", "Double check"},
	    {"fork", "Fork"}, {"pin", "Pin"}, {"skewer", "Skewer"}, {"discovered", "Discovered attack"},
	    {"hangingPiece", "Hanging piece"}, {"promotion", "Promotion"}, {"sacrifice", "Sacrifice"},
	    {"endgame", "Endgame"}, {"tactic", "Winning tactic"}, {"defence", "Defence"}, {"mistake", "From your games"}};
	for (auto &p : L) if (p.first == t) return p.second;
	return t;
}
inline std::string puzzleThemeHint(const std::string &t) {
	if (t == "mate" || t == "mateIn1" || t == "mateIn2" || t == "mateIn3" || t == "mateIn4") return "There is a forced checkmate. Look at every check - where can the king go after each one?";
	if (t == "backRank") return "The enemy king is trapped behind its own pawns. Which rook or queen move gives check on the back rank?";
	if (t == "smothered") return "The king is surrounded by its own pieces. A knight check might be mate.";
	if (t == "fork") return "Look for a move that attacks two valuable things at once (a fork) - knights and queens are the usual forkers.";
	if (t == "pin") return "One enemy piece is stuck in front of a more valuable one. Can you attack the pinned piece?";
	if (t == "skewer") return "A valuable piece can be attacked so that it must move and lose the piece behind it.";
	if (t == "discovered") return "Moving one piece can uncover an attack from another. Which move creates two threats at once?";
	if (t == "hangingPiece") return "An enemy piece is not protected properly. Which capture wins material safely?";
	if (t == "promotion") return "A pawn is close to promotion. Can you push it, or stop the enemy's?";
	if (t == "sacrifice") return "The winning move gives up material first. Look at forcing moves - checks and captures - even if they look bad at first glance.";
	if (t == "doubleCheck") return "A move that gives check with two pieces at once leaves the king only one option: move.";
	if (t == "endgame") return "In endgames activity matters: king, passed pawns, and rook placement.";
	return "Look at every check, capture and threat for both sides; one of them wins material.";
}

inline const std::vector<Puzzle> &builtinPuzzles() {
	static std::vector<Puzzle> v = [] {
		std::vector<Puzzle> r;
		for (int i = 0; i < PUZZLE_COUNT; i++) {
			const PuzzleRow &w = PUZZLE_ROWS[i];
			Puzzle p;
			p.id = w.id;
			p.fen = w.fen;
			p.rating = w.rating;
			std::stringstream a(w.solution), b(w.themes);
			std::string x;
			while (a >> x) p.sol.push_back(x);
			while (std::getline(b, x, ',')) if (!x.empty()) p.themes.push_back(x);
			Position pos;
			pos.setFen(p.fen);
			p.title = std::string(pos.stm == WHITE ? "White" : "Black") + " to move";
			r.push_back(p);
		}
		return r;
	}();
	return v;
}
inline const Puzzle *findPuzzle(const std::string &id) {
	for (auto &p : builtinPuzzles()) if (p.id == id) return &p;
	return nullptr;
}
inline std::vector<std::string> puzzleThemesAvailable() {
	std::vector<std::string> out;
	for (auto *t : {"mateIn1", "mateIn2", "backRank", "fork", "pin", "skewer", "discovered", "hangingPiece", "promotion", "sacrifice", "endgame", "tactic"})
		for (auto &p : builtinPuzzles()) if (p.hasTheme(t)) { out.push_back(t); break; }
	return out;
}

// ----- a puzzle built from one of the player's own mistakes
inline Puzzle puzzleFromReview(const Review &r, int idx) {
	Puzzle p;
	p.id = "g" + std::to_string(idx);
	p.fen = r.before.fen();
	p.fromGame = true;
	p.title = "Find a better move than " + r.san;
	p.themes = r.themes;
	p.themes.push_back("mistake");
	p.rating = 900 + std::min(600, (int)(r.drop * 15));
	p.sol.push_back(r.best.uci());
	for (auto &a : r.alts) if (r.wpBest - a.wp <= 4) p.accepted.push_back(a.move.uci());
	p.note = r.summary;
	return p;
}

// ----- session
struct PuzzleSession {
	enum Result { Wrong, Correct, Solved, NeedCheck };
	Puzzle p;
	Position pos, start;
	size_t step = 0; // index of the next expected user move in p.sol
	int hints = 0, wrongs = 0;
	bool solved = false, failed = false, revealed = false;
	Move lastReply;
	bool hasReply = false;

	void begin(const Puzzle &pz) {
		p = pz;
		pos.setFen(p.fen);
		start = pos;
		step = 0;
		hints = wrongs = 0;
		solved = failed = revealed = false;
		hasReply = false;
	}
	int userColor() const { return start.stm; }
	size_t userMovesTotal() const { return (p.sol.size() + 1) / 2; }
	size_t userMovesDone() const { return (step + 1) / 2; }

	// A user's move. Correct: the move is applied (and the opponent's reply too, if any).
	Result submit(const Move &m) {
		hasReply = false;
		std::string u = m.uci();
		bool match = step < p.sol.size() && u == p.sol[step];
		if (!match && step == 0 && std::find(p.accepted.begin(), p.accepted.end(), u) != p.accepted.end()) match = true;
		if (!match) {
			// any other checkmate-in-one is as good as the planned one when the puzzle ends in mate
			Position A = pos.after(m);
			bool lastUserMove = step + 1 >= p.sol.size();
			if (lastUserMove && A.inCheck() && A.legal().empty()) match = true;
		}
		if (!match) {
			wrongs++;
			return p.fromGame || step > 0 ? NeedCheck : Wrong;
		}
		accept(m);
		return solved ? Solved : Correct;
	}
	// apply an accepted user move (after engine confirmation, or directly)
	void accept(const Move &m) {
		// An engine-approved move that differs from the stored line ends the puzzle: the rest no longer applies.
		if (step < p.sol.size() && m.uci() != p.sol[step]) {
			pos = pos.after(m);
			step = p.sol.size();
			solved = true;
			return;
		}
		pos = pos.after(m);
		step++;
		if (step >= p.sol.size() || p.fromGame || pos.legal().empty()) { solved = true; return; }
		Move r;
		if (findLegal(pos, p.sol[step], r)) {
			pos = pos.after(r);
			lastReply = r;
			hasReply = true;
			step++;
		}
		if (step >= p.sol.size()) solved = true;
	}
	// the hint ladder: 1 = idea, 2 = which piece, 3 = the move
	std::string hint() {
		hints++;
		std::string th = p.themes.empty() ? "tactic" : p.themes[0];
		static const char *prio[] = {"smothered", "backRank", "doubleCheck", "mateIn1", "mateIn2", "mateIn3", "mateIn4", "mate", "fork", "pin", "skewer", "discovered", "promotion", "sacrifice", "hangingPiece", "endgame", "tactic"};
		for (auto *t : prio) if (p.hasTheme(t)) { th = t; break; }
		Move m;
		if (hints == 1) return p.fromGame ? "Before moving, ask: what is the opponent threatening, and which of your pieces is loose? Then look for a forcing move." : puzzleThemeHint(th);
		if (step < p.sol.size() && findLegal(pos, p.sol[step], m)) {
			if (hints == 2) return std::string("Use your ") + pieceName(typeOf(pos.b[m.from])) + " on " + sqName(m.from) + ".";
			return "The move is " + pos.san(m) + ".";
		}
		return "";
	}
	std::string hintSquare() const { // piece to highlight on the second hint
		Move m;
		if (step < p.sol.size() && findLegal(pos, p.sol[step], m)) return sqName(m.from);
		return "";
	}
};

// Rating (Elo-style): the player's rating moves toward the puzzle's difficulty.
inline int updateRating(int user, int puzzle, bool solved, int hintsUsed) {
	double exp = 1.0 / (1.0 + std::pow(10.0, (puzzle - user) / 400.0));
	double score = solved ? (hintsUsed == 0 ? 1.0 : hintsUsed == 1 ? 0.7 : 0.5) : 0.0;
	int k = 32;
	return std::max(400, (int)std::lround(user + k * (score - exp)));
}

// Walk through the solution and say what each move does. Every phrase comes from verified detectors.
inline std::vector<std::string> explainSolution(const Puzzle &p, bool brief = false) {
	std::vector<std::string> out;
	Position pos;
	pos.setFen(p.fen);
	std::vector<Move> seq;
	size_t shown = 0;
	for (size_t i = 0; i < p.sol.size(); i++) {
		Move m;
		if (!findLegal(pos, p.sol[i], m)) break;
		bool user = i % 2 == 0;
		std::string num = std::to_string(pos.full) + (pos.stm == WHITE ? ". " : "... ");
		std::string san = pos.san(m);
		auto d = firstN(describeMove(pos, m), brief ? 1 : 3);
		if (user) {
			out.push_back(num + san + (d.empty() ? " is the key move." : " - it " + joinAnd(d) + "."));
			shown++;
		} else out.push_back(num + san + " is the opponent's best defence, but it does not help.");
		seq.push_back(m);
		pos = pos.after(m);
	}
	if (pos.legal().empty() && pos.inCheck()) {
		auto mp = matePattern(pos);
		out.push_back("Checkmate" + (mp.first.empty() ? std::string(".") : " - " + mp.first));
	} else if (!seq.empty()) {
		Position s;
		s.setFen(p.fen);
		int gain = settledDiff(pos, s.stm) - matDiff(s, s.stm);
		if (gain >= 1) out.push_back("Result: you come out " + matWords(gain) + " ahead.");
	}
	return out;
}

// Pick the next puzzle: near the player's rating, not recently solved, optionally in a theme.
inline const Puzzle *pickPuzzle(const std::string &theme, int rating, const std::set<std::string> &solved, const std::map<std::string, int> &fails, std::mt19937 &rng) {
	const auto &all = builtinPuzzles();
	std::vector<std::pair<double, const Puzzle *>> cand;
	for (auto &p : all) {
		if (!theme.empty() && theme != "any" && !p.hasTheme(theme)) continue;
		double score = std::abs(p.rating - rating) / 100.0;
		if (solved.count(p.id)) score += 6; // solved before: only if nothing else fits
		auto f = fails.find(p.id);
		if (f != fails.end() && f->second > 0) score -= 2.5; // failed before: practise it again
		score += std::uniform_real_distribution<>(0, 1.5)(rng);
		cand.push_back({score, &p});
	}
	if (cand.empty()) return nullptr;
	std::sort(cand.begin(), cand.end(), [](auto &a, auto &b) { return a.first < b.first; });
	return cand[0].second;
}

} // namespace ch

// progress.hpp - persistent progress tracking: games, puzzles, lessons, quizzes, recurring weaknesses.
// Stored as a simple tab-separated text file (default ~/.local/share/chesscoach/progress.txt).
#pragma once
#include <cstdlib>
#include <ctime>
#include <fstream>
#include <map>
#include <set>
#include <sstream>
#include <sys/stat.h>

#include "../coaching/coach.hpp"

namespace ch {

struct GameRecord {
	long ts = 0;
	std::string white, black, result, opening;
	int userColor = -1; // -1: both sides reviewed
	double accuracy = 0, accPhase[3] = {-1, -1, -1};
	int counts[12] = {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}; // Brilliant Great Best Excellent Good Book Inaccuracy Mistake Blunder Forced Miss Tricky
	int moves = 0;
	std::map<std::string, int> themes; // theme id -> number of mistakes
};
inline int clsIndex(const std::string &c) {
	static const char *N[] = {"Brilliant", "Great", "Best", "Excellent", "Good", "Book", "Inaccuracy", "Mistake", "Blunder", "Forced", "Miss", "Tricky"};
	for (int i = 0; i < 12; i++) if (c == N[i]) return i;
	return 2;
}
struct PuzzleStat { int attempts = 0, solved = 0, fails = 0; long last = 0; };
struct QuizRecord { long ts = 0; std::string kind; int score = 0, total = 0; };
struct OpeningLineStat {
	int attempts = 0;
	int cleanRuns = 0;
	int bestAccuracy = 0;
	int blundersCaught = 0;
	int stage = 0; // 0 new/learning, 1..4 spaced repetition, 5 mastered
	long dueAt = 0;
	long last = 0;
	bool isMastered() const { return stage >= 5; }
	bool isDue(long now) const { return attempts > 0 && stage < 5 && dueAt > 0 && dueAt <= now; }
};
struct OpeningTrapStat { int attempts = 0, solved = 0, fails = 0; long last = 0; };
struct OpeningGlobalStat {
	int quizAttempts = 0, quizCorrect = 0;
	int conceptAttempts = 0, conceptCorrect = 0;
	int trapStreak = 0, bestTrapStreak = 0;
};

struct Weakness { std::string theme; double weight; int count; };
struct Recommendation { std::string title, detail, action, arg; }; // action: "lesson", "puzzles", "quiz", "play", "review"

struct Progress {
	std::vector<GameRecord> games;
	std::map<std::string, PuzzleStat> puzzles;
	std::map<std::string, int> puzzleThemeSolved, puzzleThemeFailed;
	std::set<std::string> lessonsDone;
	std::vector<QuizRecord> quizzes;
	std::map<std::string, OpeningLineStat> openingLines;
	std::map<std::string, OpeningTrapStat> openingTraps;
	OpeningGlobalStat openingStats;
	int puzzleRating = 1000, streak = 0, bestStreak = 0, level = 0; // level: 0 beginner 1 intermediate 2 advanced
	std::string path;
	bool dirty = false;

	static std::string ensureDir(const std::string &baseDir) {
		std::string dir = baseDir;
		while (dir.size() > 1 && dir.back() == '/') dir.pop_back();
		mkdir(dir.c_str(), 0755);
		dir += "/chesscoach";
		mkdir(dir.c_str(), 0755);
		return dir;
	}
	static std::string pathInDir(const std::string &baseDir) {
		return ensureDir(baseDir) + "/progress.txt";
	}
	bool loadFromDir(const std::string &baseDir) {
		return load(pathInDir(baseDir));
	}
	static std::string defaultPath() {
		const char *xdg = getenv("XDG_DATA_HOME"), *home = getenv("HOME");
		std::string dir = xdg && *xdg ? std::string(xdg) : (home ? std::string(home) + "/.local/share" : std::string("."));
		return pathInDir(dir);
	}
	static std::string clean(std::string s) {
		for (auto &c : s) if (c == '\t' || c == '\n' || c == '\r') c = ' ';
		return s;
	}
	static std::vector<std::string> split(const std::string &s, char d = '\t') {
		std::vector<std::string> v;
		std::string cur;
		for (char c : s) { if (c == d) { v.push_back(cur); cur.clear(); } else cur += c; }
		v.push_back(cur);
		return v;
	}

	bool load(const std::string &p) {
		path = p;
		std::ifstream f(p);
		if (!f) return false;
		std::string line;
		while (std::getline(f, line)) {
			auto t = split(line);
			if (t.empty()) continue;
			try {
				if (t[0] == "rating" && t.size() >= 4) { puzzleRating = std::stoi(t[1]); streak = std::stoi(t[2]); bestStreak = std::stoi(t[3]); }
				else if (t[0] == "level" && t.size() >= 2) level = std::stoi(t[1]);
				else if (t[0] == "lesson" && t.size() >= 2) lessonsDone.insert(t[1]);
				else if (t[0] == "puzzle" && t.size() >= 6) { PuzzleStat s; s.attempts = std::stoi(t[2]); s.solved = std::stoi(t[3]); s.fails = std::stoi(t[4]); s.last = std::stol(t[5]); puzzles[t[1]] = s; }
				else if (t[0] == "ptheme" && t.size() >= 4) { puzzleThemeSolved[t[1]] = std::stoi(t[2]); puzzleThemeFailed[t[1]] = std::stoi(t[3]); }
				else if (t[0] == "quiz" && t.size() >= 5) { QuizRecord q; q.ts = std::stol(t[1]); q.kind = t[2]; q.score = std::stoi(t[3]); q.total = std::stoi(t[4]); quizzes.push_back(q); }
				else if (t[0] == "opfam" && t.size() >= 9) {
					OpeningLineStat s;
					s.attempts = std::stoi(t[2]);
					s.cleanRuns = std::stoi(t[3]);
					s.bestAccuracy = std::stoi(t[4]);
					s.blundersCaught = std::stoi(t[5]);
					s.stage = std::stoi(t[6]);
					s.dueAt = std::stol(t[7]);
					s.last = std::stol(t[8]);
					openingLines[t[1]] = s;
				}
				else if (t[0] == "optrap" && t.size() >= 6) {
					OpeningTrapStat s;
					s.attempts = std::stoi(t[2]);
					s.solved = std::stoi(t[3]);
					s.fails = std::stoi(t[4]);
					s.last = std::stol(t[5]);
					openingTraps[t[1]] = s;
				}
				else if (t[0] == "opstat" && t.size() >= 7) {
					openingStats.quizAttempts = std::stoi(t[1]);
					openingStats.quizCorrect = std::stoi(t[2]);
					openingStats.conceptAttempts = std::stoi(t[3]);
					openingStats.conceptCorrect = std::stoi(t[4]);
					openingStats.trapStreak = std::stoi(t[5]);
					openingStats.bestTrapStreak = std::stoi(t[6]);
				}
				else if (t[0] == "game" && t.size() >= 22) {
					GameRecord g;
					g.ts = std::stol(t[1]); g.white = t[2]; g.black = t[3]; g.result = t[4]; g.opening = t[5];
					g.userColor = std::stoi(t[6]); g.accuracy = std::stod(t[7]); g.moves = std::stoi(t[8]);
					for (int i = 0; i < 9; i++) g.counts[i] = std::stoi(t[9 + i]);
					size_t phaseIdx = 18;
					if (t.size() >= 25) {
						for (int i = 9; i < 12; i++) g.counts[i] = std::stoi(t[9 + i]);
						phaseIdx = 21;
					}
					for (int i = 0; i < 3; i++) g.accPhase[i] = std::stod(t[phaseIdx + i]);
					for (auto &kv : split(t[phaseIdx + 3], ',')) { auto p2 = split(kv, '='); if (p2.size() == 2 && !p2[0].empty()) g.themes[p2[0]] = std::stoi(p2[1]); }
					games.push_back(g);
				}
			} catch (...) { /* skip a damaged line */ }
		}
		return true;
	}
	bool save() {
		if (path.empty()) path = defaultPath();
		std::string tmp = path + ".tmp";
		bool writeOk = false;
		{
			std::ofstream f(tmp);
			if (!f) return false;
			f << "rating\t" << puzzleRating << "\t" << streak << "\t" << bestStreak << "\n";
			f << "level\t" << level << "\n";
			for (auto &l : lessonsDone) f << "lesson\t" << l << "\n";
			for (auto &kv : puzzles) f << "puzzle\t" << kv.first << "\t" << kv.second.attempts << "\t" << kv.second.solved << "\t" << kv.second.fails << "\t" << kv.second.last << "\n";
			for (auto &kv : puzzleThemeSolved) {
				auto fit = puzzleThemeFailed.find(kv.first);
				int fails = (fit != puzzleThemeFailed.end()) ? fit->second : 0;
				f << "ptheme\t" << kv.first << "\t" << kv.second << "\t" << fails << "\n";
			}
			for (auto &q : quizzes) f << "quiz\t" << q.ts << "\t" << q.kind << "\t" << q.score << "\t" << q.total << "\n";
			for (auto &kv : openingLines) {
				const auto &s = kv.second;
				f << "opfam\t" << clean(kv.first) << "\t" << s.attempts << "\t" << s.cleanRuns << "\t"
				  << s.bestAccuracy << "\t" << s.blundersCaught << "\t" << s.stage << "\t"
				  << s.dueAt << "\t" << s.last << "\n";
			}
			for (auto &kv : openingTraps) {
				const auto &s = kv.second;
				f << "optrap\t" << clean(kv.first) << "\t" << s.attempts << "\t" << s.solved << "\t"
				  << s.fails << "\t" << s.last << "\n";
			}
			f << "opstat\t" << openingStats.quizAttempts << "\t" << openingStats.quizCorrect << "\t"
			  << openingStats.conceptAttempts << "\t" << openingStats.conceptCorrect << "\t"
			  << openingStats.trapStreak << "\t" << openingStats.bestTrapStreak << "\n";
			for (auto &g : games) {
				f << "game\t" << g.ts << "\t" << clean(g.white) << "\t" << clean(g.black) << "\t" << clean(g.result) << "\t" << clean(g.opening) << "\t" << g.userColor << "\t" << g.accuracy << "\t" << g.moves;
				for (int i = 0; i < 12; i++) f << "\t" << g.counts[i];
				for (int i = 0; i < 3; i++) f << "\t" << g.accPhase[i];
				f << "\t";
				bool first = true;
				for (auto &kv : g.themes) { f << (first ? "" : ",") << kv.first << "=" << kv.second; first = false; }
				f << "\n";
			}
			f.flush();
			writeOk = f.good();
		}
		if (!writeOk) {
			std::remove(tmp.c_str());
			return false;
		}
		if (std::rename(tmp.c_str(), path.c_str()) != 0) {
			std::remove(tmp.c_str());
			return false;
		}
		dirty = false;
		return true;
	}

	// ---- recording
	void recordGame(const GameRecord &g) {
		// the same game reviewed again replaces the earlier record
		for (auto &x : games)
			if (x.white == g.white && x.black == g.black && x.moves == g.moves && x.result == g.result && x.userColor == g.userColor && x.opening == g.opening) { x = g; x.ts = g.ts; dirty = true; return; }
		games.push_back(g);
		dirty = true;
	}
	void recordPuzzle(const std::string &id, const std::vector<std::string> &themes, bool solved, int puzzleDifficulty, int hintsUsed) {
		auto &s = puzzles[id];
		s.attempts++;
		s.last = (long)std::time(nullptr);
		if (solved) { s.solved++; streak++; bestStreak = std::max(bestStreak, streak); }
		else { s.fails++; streak = 0; }
		for (auto &t : themes) { if (solved) puzzleThemeSolved[t]++; else puzzleThemeFailed[t]++; if (!puzzleThemeSolved.count(t)) puzzleThemeSolved[t] += 0; }
		puzzleRating = updateRatingLocal(puzzleRating, puzzleDifficulty, solved, hintsUsed);
		dirty = true;
	}
	static int updateRatingLocal(int user, int puzzle, bool solved, int hints) {
		double exp = 1.0 / (1.0 + std::pow(10.0, (puzzle - user) / 400.0));
		double score = solved ? (hints == 0 ? 1.0 : hints == 1 ? 0.7 : 0.5) : 0.0;
		return std::max(400, (int)std::lround(user + 32 * (score - exp)));
	}
	void recordLesson(const std::string &id) { if (lessonsDone.insert(id).second) dirty = true; }
	void recordQuiz(const std::string &kind, int score, int total) {
		QuizRecord q;
		q.ts = (long)std::time(nullptr); q.kind = kind; q.score = score; q.total = total;
		quizzes.push_back(q);
		dirty = true;
	}
	void recordOpeningRun(const std::string &familyId, int accuracyPct, int blundersInRun, bool cleanRun) {
		long now = (long)std::time(nullptr);
		auto &s = openingLines[familyId];
		s.attempts++;
		if (cleanRun) s.cleanRuns++;
		s.bestAccuracy = std::max(s.bestAccuracy, std::max(0, std::min(100, accuracyPct)));
		s.blundersCaught += std::max(0, blundersInRun);
		s.last = now;
		static const long intervalsSec[] = {
		    4L * 3600L,       // stage 1: 4h
		    24L * 3600L,      // stage 2: 1d
		    3L * 86400L,      // stage 3: 3d
		    7L * 86400L,      // stage 4: 7d
		    14L * 86400L,     // stage 5: mastered (14d)
		};
		if (cleanRun) {
			s.stage = std::min(5, s.stage + 1);
			s.dueAt = s.stage >= 5 ? 0 : now + intervalsSec[std::max(0, s.stage - 1)];
		} else {
			s.stage = std::max(1, s.stage - 1);
			s.dueAt = now + intervalsSec[0];
		}
		dirty = true;
	}
	void recordOpeningTrap(const std::string &trapId, bool solved) {
		long now = (long)std::time(nullptr);
		auto &s = openingTraps[trapId];
		s.attempts++;
		s.last = now;
		if (solved) {
			s.solved++;
			openingStats.trapStreak++;
			openingStats.bestTrapStreak = std::max(openingStats.bestTrapStreak, openingStats.trapStreak);
		} else {
			s.fails++;
			openingStats.trapStreak = 0;
		}
		dirty = true;
	}
	void recordOpeningQuiz(bool correct) {
		openingStats.quizAttempts++;
		if (correct) openingStats.quizCorrect++;
		dirty = true;
	}
	void recordOpeningConcept(bool correct) {
		openingStats.conceptAttempts++;
		if (correct) openingStats.conceptCorrect++;
		dirty = true;
	}
	void resetOpeningProgress() {
		openingLines.clear();
		openingTraps.clear();
		openingStats = OpeningGlobalStat{};
		dirty = true;
	}

	// ---- analysis
	// Recurring mistake themes, recent games weigh more (each older game counts 12% less).
	std::vector<Weakness> weaknesses(size_t lastN = 15) const {
		std::map<std::string, double> w;
		std::map<std::string, int> c;
		size_t n = games.size(), from = n > lastN ? n - lastN : 0;
		double f = 1.0;
		for (size_t i = n; i > from; i--) {
			if (games[i - 1].userColor < 0) continue; // someone else's game: not evidence about the player
			for (auto &kv : games[i - 1].themes) { w[kv.first] += kv.second * f; c[kv.first] += kv.second; }
			f *= 0.88;
		}
		// failed puzzles add evidence for the matching theme
		static const std::map<std::string, std::string> pt = {{"hangingPiece", "hung_piece"}, {"fork", "allowed_tactic"}, {"pin", "allowed_tactic"}, {"backRank", "allowed_mate"}, {"mateIn1", "missed_mate"}, {"mateIn2", "missed_mate"}, {"sacrifice", "missed_tactic"}, {"tactic", "missed_tactic"}};
		for (auto &kv : puzzleThemeFailed) {
			auto it = pt.find(kv.first);
			if (it != pt.end() && kv.second > 0) { w[it->second] += 0.5 * kv.second; c[it->second] += kv.second; }
		}
		std::vector<Weakness> out;
		for (auto &kv : w) out.push_back({kv.first, kv.second, c[kv.first]});
		std::sort(out.begin(), out.end(), [](const Weakness &a, const Weakness &b) { return a.weight > b.weight; });
		return out;
	}
	// average accuracy over the player's own reviewed games (games analysed without choosing a side are excluded)
	double avgAccuracy(size_t lastN, size_t skip = 0) const {
		std::vector<double> v;
		for (auto &g : games) if (g.userColor >= 0 && g.accuracy > 0) v.push_back(g.accuracy);
		if (v.size() <= skip) return -1;
		size_t end = v.size() - skip, from = end > lastN ? end - lastN : 0;
		double s = 0;
		for (size_t i = from; i < end; i++) s += v[i];
		return end > from ? s / (end - from) : -1;
	}
	// weakest game phase over recent games: 0 opening, 1 middlegame, 2 endgame, -1 unknown
	int weakestPhase(size_t lastN = 10) const {
		double s[3] = {0, 0, 0};
		int c[3] = {0, 0, 0};
		size_t from = games.size() > lastN ? games.size() - lastN : 0;
		for (size_t i = from; i < games.size(); i++)
			for (int p = 0; p < 3 && games[i].userColor >= 0; p++) if (games[i].accPhase[p] >= 0) { s[p] += games[i].accPhase[p]; c[p]++; }
		int best = -1;
		double worst = 101;
		for (int p = 0; p < 3; p++) if (c[p] >= 2 && s[p] / c[p] < worst) { worst = s[p] / c[p]; best = p; }
		return best;
	}
	// Suggested level based on recent accuracy (a suggestion only - the player decides)
	int suggestedLevel() const {
		double a = avgAccuracy(5);
		if (a < 0 || playerGames() < 3) return level;
		return a >= 88 ? 2 : (a >= 75 ? 1 : 0);
	}

	size_t playerGames() const { size_t n = 0; for (auto &g : games) n += g.userColor >= 0; return n; }

	std::vector<Recommendation> recommendations() const {
		std::vector<Recommendation> r;
		auto ws = weaknesses();
		for (size_t i = 0; i < ws.size() && r.size() < 3; i++) {
			auto *ti = themeInfo(ws[i].theme);
			if (!ti || ws[i].count < 2) continue;
			Recommendation x;
			x.title = std::string("Work on: ") + ti->title;
			x.detail = "This came up " + std::to_string(ws[i].count) + " times in your recent games. " + ti->advice;
			x.action = "puzzles";
			x.arg = ti->puzzleTheme;
			r.push_back(x);
			if (!lessonsDone.count(ti->lesson)) r.push_back({std::string("Lesson for: ") + ti->title, "A short lesson on exactly this topic.", "lesson", ti->lesson});
		}
		int ph = weakestPhase();
		if (ph == 0) r.push_back({"Sharpen your openings", "Your opening play scores lowest. Review the opening principles lesson.", "lesson", "b5-opening"});
		else if (ph == 2) r.push_back({"Practise endgames", "Your endgames score lowest. Try the endgame lesson and endgame puzzles.", "puzzles", "endgame"});
		if (r.empty()) {
			if (playerGames() == 0) r.push_back({"Review your first game", "Play a game against the engine, or load one of your own games and say which side you played, then press Review. The coach will find your recurring weaknesses after a few games.", "review", ""});
			else r.push_back({"Keep training tactics", "No clear recurring weakness yet - daily puzzles are the fastest way to improve.", "puzzles", "any"});
			if (!lessonsDone.count("b7-safety")) r.push_back({"Learn the blunder check", "The habit that prevents most beginner losses.", "lesson", "b7-safety"});
		}
		if (r.size() > 5) r.resize(5);
		return r;
	}
};

// ---- build a record from a finished review
inline GameRecord makeGameRecord(const std::vector<Review> &reviews, const std::string &white, const std::string &black, const std::string &result, int userColor) {
	GameRecord g;
	g.ts = (long)std::time(nullptr);
	g.white = white; g.black = black; g.result = result; g.userColor = userColor;
	double ps[3] = {0, 0, 0};
	int n = 0, pn[3] = {0, 0, 0};
	for (auto &r : reviews) {
		if (userColor >= 0 && r.mover != userColor) continue;
		g.counts[clsIndex(r.cls)]++;
		double a = r.accuracy();
		n++;
		int ph = phaseOf(r.before);
		ps[ph] += a; pn[ph]++;
		if (isBadCls(r.cls) && !r.theme.empty()) g.themes[r.theme]++;
		if (r.book && !r.openingName.empty()) g.opening = r.openingName;
	}
	g.moves = n;
	std::vector<const Review *> all;
	all.reserve(reviews.size());
	for (auto &r : reviews) all.push_back(&r);
	if (userColor >= 0) {
		g.accuracy = gameAccuracy(all, userColor);
	} else {
		bool hasW = false, hasB = false;
		for (auto *r : all) {
			if (r->mover == WHITE) hasW = true;
			else hasB = true;
		}
		if (hasW && hasB) g.accuracy = (gameAccuracy(all, WHITE) + gameAccuracy(all, BLACK)) / 2.0;
		else if (hasW) g.accuracy = gameAccuracy(all, WHITE);
		else if (hasB) g.accuracy = gameAccuracy(all, BLACK);
		else g.accuracy = 0.0;
	}
	for (int p = 0; p < 3; p++) g.accPhase[p] = pn[p] >= 2 ? ps[p] / pn[p] : -1;
	return g;
}

} // namespace ch

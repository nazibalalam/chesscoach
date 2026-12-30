// report.hpp - terminal output for reviews and game reports, annotated PGN export.
#pragma once
#include <map>
#include <set>

#include "../coaching/coach.hpp"

namespace ch {

inline std::string sparkline(const std::vector<double> &wpWhite) {
	static const char *B[] = {"\u2581", "\u2582", "\u2583", "\u2584", "\u2585", "\u2586", "\u2587", "\u2588"};
	std::string s;
	size_t n = wpWhite.size(), cols = std::min<size_t>(n, 72);
	for (size_t i = 0; i < cols; i++) {
		size_t idx = cols <= 1 ? 0 : i * (n - 1) / (cols - 1);
		int lvl = (int)(wpWhite[idx] / 100.0 * 7.999);
		s += B[std::max(0, std::min(7, lvl))];
	}
	return s;
}

inline void printReview(const Review &r, bool verbose) {
	std::cout << " " << ui::bold(moveLabel(r)) << ui::bold(clsSymbol(r.cls)) << "  " << clsColor(r.cls) << ui::dim("   eval " + fmtEval(whitePov(r.sPlayed, r.mover))) << "\n";
	if (!r.summary.empty()) std::cout << "   " << r.summary << "\n";
	if (!r.special.empty()) std::cout << "   " << ui::cyan(r.special) << "\n";
	if (!verbose && !isBadCls(r.cls)) return;
	for (auto &s : r.what) std::cout << "   - " << s << "\n";
	for (auto &s : r.why) std::cout << "   - " << s << "\n";
	if (!r.idea.empty() && verbose) for (auto &s : r.idea) std::cout << "   - " << s << "\n";
	for (auto &s : r.fix) std::cout << "   " << ui::green("> ") << s << "\n";
	if (!r.alts.empty() && isBadCls(r.cls))
		for (size_t i = 0; i < r.alts.size() && i < 2; i++) std::cout << "   " << ui::dim("alternative: " + r.alts[i].san + (r.alts[i].idea.empty() ? "" : " (" + r.alts[i].idea + ")") + "  " + r.alts[i].line) << "\n";
	if (!r.lesson.empty()) std::cout << "   " << ui::blue("Lesson: ") << r.lesson << "\n";
	if (verbose && !r.betterWalk.empty()) {
		std::cout << "   " << ui::green("Better line, move by move:") << "\n";
		for (auto &s : r.betterWalk) std::cout << "     " << s << "\n";
	}
	if (verbose && !r.punishWalk.empty()) {
		std::cout << "   " << ui::red("How your move gets punished:") << "\n";
		for (auto &s : r.punishWalk) std::cout << "     " << s << "\n";
	}
	if (isBadCls(r.cls) && !r.theme.empty()) {
		Concept k = conceptFor(r.theme);
		std::cout << "   " << ui::blue(k.name + ": ") << k.idea << "\n   How to spot it: " << k.spot << "\n";
	}
	if (!r.think.empty() && isBadCls(r.cls)) std::cout << "   " << ui::magenta("Ask yourself: ") << r.think << "\n";
}

inline void printSummary(const Game &g, const std::vector<Review> &rv, const std::vector<double> &wpWhite, int sideFilter /*-1 both*/) {
	std::cout << "\n" << ui::bold("==================== GAME REPORT ====================") << "\n";
	if (g.tags.count("White") || g.tags.count("Black"))
		std::cout << " " << (g.tags.count("White") ? g.tags.at("White") : "?") << " vs " << (g.tags.count("Black") ? g.tags.at("Black") : "?") << "   " << g.result << "\n";
	std::string opening;
	for (auto &r : rv) if (r.book) opening = r.openingName;
	if (!opening.empty()) std::cout << " Opening: " << ui::bold(opening) << "\n";
	std::cout << " Eval graph (white advantage goes up):\n  " << ui::cyan(sparkline(wpWhite)) << "\n\n";
	for (int c = 0; c < 2; c++) {
		if (sideFilter >= 0 && sideFilter != c) continue;
		std::map<std::string, int> cnt;
		double cpl = 0;
		int n = 0;
		double phAcc[3] = {0, 0, 0};
		int phN[3] = {0, 0, 0};
		for (auto &r : rv) {
			if (r.mover != c) continue;
			cnt[r.cls]++;
			cpl += r.cpLoss;
			n++;
			int ph = phaseOf(r.before);
			phAcc[ph] += r.accuracy();
			phN[ph]++;
		}
		if (!n) continue;
		char b[32];
		std::vector<const Review *> all;
		all.reserve(rv.size());
		for (auto &r : rv) all.push_back(&r);
		snprintf(b, sizeof b, "%.1f%%", gameAccuracy(all, c));
		std::cout << " " << ui::bold(colorName(c)) << "   accuracy " << ui::bold(b) << "   avg. centipawn loss " << (int)(cpl / n) << "\n";
		std::cout << "   " << ui::paint("1;38;5;45", "Brilliant ") << cnt["Brilliant"] << "   " << ui::paint("1;38;5;75", "Great ") << cnt["Great"] << "   " << ui::green("Best ") << cnt["Best"] << "   Excellent " << cnt["Excellent"] << "   Good " << cnt["Good"] << "   Book " << cnt["Book"] << "   Forced " << cnt["Forced"] << "\n";
		std::cout << "   " << ui::magenta("Tricky ") << cnt["Tricky"] << "   " << ui::yellow("Inaccuracies ") << cnt["Inaccuracy"] << "   " << ui::paint("1;38;5;208", "Mistakes ") << cnt["Mistake"] << "   " << ui::paint("1;38;5;209", "Misses ") << cnt["Miss"] << "   " << ui::red("Blunders ") << cnt["Blunder"] << "\n";
		const char *pn[] = {"Opening", "Middlegame", "Endgame"};
		std::cout << "   ";
		for (int i = 0; i < 3; i++) if (phN[i]) { snprintf(b, sizeof b, "%s %.0f%%   ", pn[i], phAcc[i] / phN[i]); std::cout << b; }
		std::cout << "\n";
		std::vector<const Review *> bad;
		for (auto &r : rv) if (r.mover == c && r.drop >= 10 && isBadCls(r.cls)) bad.push_back(&r);
		std::sort(bad.begin(), bad.end(), [](const Review *a, const Review *b) { return a->drop > b->drop; });
		if (!bad.empty()) {
			std::cout << "   Critical moments: ";
			for (size_t i = 0; i < bad.size() && i < 3; i++) std::cout << moveLabel(*bad[i]) << " (" << bad[i]->cls << ")" << (i + 1 < bad.size() && i < 2 ? ", " : "");
			std::cout << "\n";
		}
		std::map<std::string, int> th;
		for (auto &r : rv) if (r.mover == c && isBadCls(r.cls) && !r.theme.empty()) th[r.theme]++;
		std::vector<std::pair<int, std::string>> ord;
		for (auto &kv : th) ord.push_back({kv.second, kv.first});
		std::sort(ord.rbegin(), ord.rend());
		if (!ord.empty()) {
			std::cout << "   " << ui::bold("What to work on:") << "\n";
			for (size_t i = 0; i < ord.size() && i < 3; i++) {
				std::string a = themeAdvice(ord[i].second);
				if (!a.empty()) std::cout << "    * " << a << " (" << ord[i].first << "x)\n";
			}
		} else std::cout << "   " << ui::green("Clean game - no significant errors found. Nice!") << "\n";
		std::cout << "\n";
	}
}

inline std::string pgnComment(const Review &r) {
	std::string c = "[%eval " + fmtEval(whitePov(r.sPlayed, r.mover)) + "] " + r.cls;
	if (!r.special.empty()) { std::string s = r.special; for (auto &ch : s) if (ch == '{' || ch == '}') ch = ' '; c += ". " + s; }
	if (!r.isBest && r.drop >= 5 && !r.bestSan.empty()) c += ". Best was " + r.bestSan;
	if (r.drop >= 5 && !r.summary.empty()) {
		std::string l = r.summary;
		for (auto &ch : l) if (ch == '{' || ch == '}') ch = ' ';
		c += ". " + l;
	}
	return c;
}

inline bool writeAnnotatedPgn(const std::string &path, const Game &g, const std::vector<Review> &rv) {
	std::ofstream f(path);
	if (!f) return false;
	auto tags = g.tags;
	if (!tags.count("Event")) tags["Event"] = "Analysed game";
	tags["Annotator"] = "chesscoach";
	tags["Result"] = g.result;
	static const char *order[] = {"Event", "Site", "Date", "Round", "White", "Black", "Result"};
	std::set<std::string> done;
	for (auto o : order) {
		f << "[" << o << " \"" << (tags.count(o) ? tags[o] : std::string("?")) << "\"]\n";
		done.insert(o);
	}
	for (auto &kv : tags) if (!done.count(kv.first)) f << "[" << kv.first << " \"" << kv.second << "\"]\n";
	f << "\n";
	std::string line;
	for (auto &r : rv) {
		std::string t = std::to_string(r.fullmove) + (r.mover == WHITE ? ". " : "... ") + r.san + clsSymbol(r.cls) + " {" + pgnComment(r) + "} ";
		if (line.size() + t.size() > 90) { f << line << "\n"; line.clear(); }
		line += t;
	}
	f << line << g.result << "\n";
	return true;
}

} // namespace ch

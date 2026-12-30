// report.hpp - headless eval sparkline and annotated PGN export helpers.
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

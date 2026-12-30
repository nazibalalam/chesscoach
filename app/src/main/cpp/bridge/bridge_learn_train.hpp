// bridge_learn_train.hpp - BridgeCore lessons, puzzles, mistake puzzles & quiz endpoints.
#pragma once
#include "bridge_core_base.hpp"

namespace ch::bridge {

// ---- Learn (25 lessons, 111 pages)
inline std::string BridgeCore::getLessonsJson() {
	std::lock_guard<std::mutex> lk(stateMu_);
	std::string arr = "[";
	const auto &all = allLessons();
	for (size_t i = 0; i < all.size(); i++) {
		if (i) arr += ",";
		const auto &l = all[i];
		arr += J::Obj()
		           .kv("id", l.id)
		           .kv("title", l.title)
		           .kv("blurb", l.blurb)
		           .kv("level", l.level)
		           .kv("pageCount", (int)l.pages.size())
		           .kv("done", sharedProgress_.lessonsDone.count(l.id) > 0)
		           .done();
	}
	arr += "]";
	return J::Obj().kv("ok", true).kvRaw("lessons", arr).done();
}

inline std::string BridgeCore::getLessonDetailJson(const std::string &id) {
	const Lesson *l = findLesson(id);
	if (!l) return J::errorJson("Lesson not found");
	std::string pages = "[";
	for (size_t i = 0; i < l->pages.size(); i++) {
		if (i) pages += ",";
		const auto &p = l->pages[i];
		std::string kind = p.kind == LPage::Practice ? "practice" : (p.kind == LPage::Quiz ? "quiz" : "text");
		pages += J::Obj()
		             .kv("kind", kind)
		             .kv("title", p.title)
		             .kv("body", p.body)
		             .kv("fen", p.fen.empty() ? "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1" : p.fen)
		             .kv("demo", p.demo)
		             .kv("arrows", p.arrows)
		             .kv("marks", p.marks)
		             .kv("theme", p.theme)
		             .kv("count", p.count)
		             .done();
	}
	pages += "]";
	std::lock_guard<std::mutex> lk(stateMu_);
	return J::Obj()
	    .kv("ok", true)
	    .kv("id", l->id)
	    .kv("title", l->title)
	    .kv("blurb", l->blurb)
	    .kv("level", l->level)
	    .kv("done", sharedProgress_.lessonsDone.count(l->id) > 0)
	    .kvRaw("pages", pages)
	    .done();
}

inline std::string BridgeCore::completeLessonJson(const std::string &id) {
	std::lock_guard<std::mutex> lk(stateMu_);
	sharedProgress_.recordLesson(id);
	if (!sharedProgress_.path.empty()) sharedProgress_.save();
	syncProgressToSessionLocked();
	return J::Obj().kv("ok", true).done();
}

// ---- Train (186 verified puzzles + My Mistakes)
inline std::string BridgeCore::getPuzzleThemesJson() {
	auto themes = puzzleThemesAvailable();
	std::string arr = "[";
	arr += J::Obj().kv("id", "any").kv("label", "All themes").done();
	for (const auto &t : themes) {
		arr += "," + J::Obj().kv("id", t).kv("label", puzzleThemeLabel(t)).done();
	}
	arr += "]";
	return J::Obj().kv("ok", true).kv("totalCount", (int)builtinPuzzles().size()).kvRaw("themes", arr).done();
}

static std::string serializePuzzle(const Puzzle &p) {
	std::vector<std::string> themeLabels;
	for (const auto &t : p.themes) themeLabels.push_back(puzzleThemeLabel(t));
	return J::Obj()
	    .kv("id", p.id)
	    .kv("fen", p.fen)
	    .kv("title", p.title)
	    .kv("note", p.note)
	    .kv("rating", p.rating)
	    .kv("fromGame", p.fromGame)
	    .kv("sol", p.sol)
	    .kv("accepted", p.accepted)
	    .kv("themes", p.themes)
	    .kv("themeLabels", themeLabels)
	    .kv("explanation", explainSolution(p, false))
	    .done();
}

inline std::string BridgeCore::pickPuzzleJson(const std::string &theme, const std::string &excludeId) {
	std::lock_guard<std::mutex> lk(stateMu_);
	std::set<std::string> solved;
	for (const auto &kv : sharedProgress_.puzzles) if (kv.second.solved > 0) solved.insert(kv.first);
	if (!excludeId.empty()) solved.insert(excludeId);
	const Puzzle *p = pickPuzzle(theme, sharedProgress_.puzzleRating, solved, puzzleSessionFails_, session_->rng);
	if (!p) return J::errorJson("No puzzle available for theme: " + theme);
	return J::Obj()
	    .kv("ok", true)
	    .kv("userRating", sharedProgress_.puzzleRating)
	    .kv("streak", sharedProgress_.streak)
	    .kvRaw("puzzle", serializePuzzle(*p))
	    .done();
}

inline std::string BridgeCore::getMistakePuzzlesJson() {
	std::lock_guard<std::mutex> lk(stateMu_);
	auto list = session_->mistakePuzzles();
	std::string arr = "[";
	for (size_t i = 0; i < list.size(); i++) {
		if (i) arr += ",";
		arr += serializePuzzle(list[i]);
	}
	arr += "]";
	return J::Obj().kv("ok", true).kvRaw("puzzles", arr).done();
}

inline std::string BridgeCore::recordPuzzleResultJson(const std::string &id, const std::vector<std::string> &themes,
                                   bool solved, int rating, int hintsUsed) {
	std::lock_guard<std::mutex> lk(stateMu_);
	if (!solved) puzzleSessionFails_[id]++;
	sharedProgress_.recordPuzzle(id, themes, solved, rating, hintsUsed);
	if (!sharedProgress_.path.empty()) sharedProgress_.save();
	syncProgressToSessionLocked();
	return J::Obj()
	    .kv("ok", true)
	    .kv("puzzleRating", sharedProgress_.puzzleRating)
	    .kv("streak", sharedProgress_.streak)
	    .kv("bestStreak", sharedProgress_.bestStreak)
	    .done();
}

// ---- Quiz
inline std::string BridgeCore::generateQuizJson(const std::string &kind, int count) {
	std::lock_guard<std::mutex> lk(stateMu_);
	auto qs = makeQuiz(kind, std::max(1, std::min(15, count)), (int)session_->level, session_->rng);
	std::string arr = "[";
	for (size_t i = 0; i < qs.size(); i++) {
		if (i) arr += ",";
		const auto &q = qs[i];
		arr += J::Obj()
		           .kv("topic", q.topic)
		           .kv("prompt", q.prompt)
		           .kv("fen", q.fen)
		           .kv("options", q.options)
		           .kv("correct", q.correct)
		           .kv("explain", q.explain)
		           .kv("lesson", q.lesson)
		           .kv("level", q.level)
		           .done();
	}
	arr += "]";
	return J::Obj().kv("ok", true).kvRaw("questions", arr).done();
}

inline std::string BridgeCore::recordQuizResultJson(const std::string &kind, int score, int total) {
	std::lock_guard<std::mutex> lk(stateMu_);
	sharedProgress_.recordQuiz(kind, score, total);
	if (!sharedProgress_.path.empty()) sharedProgress_.save();
	syncProgressToSessionLocked();
	return J::Obj().kv("ok", true).done();
}


} // namespace ch::bridge

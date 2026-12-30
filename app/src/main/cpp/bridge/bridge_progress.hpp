// bridge_progress.hpp - BridgeCore progress stats and persistence endpoints.
#pragma once
#include "bridge_core_base.hpp"

namespace ch::bridge {

// ---- Progress
inline std::string BridgeCore::getProgressJson() {
	std::lock_guard<std::mutex> lk(stateMu_);
	const auto &pr = sharedProgress_;
	std::string gamesJson = "[";
	for (size_t i = 0; i < pr.games.size(); i++) {
		if (i) gamesJson += ",";
		const auto &g = pr.games[i];
		gamesJson += J::Obj()
		                 .kv("ts", g.ts)
		                 .kv("white", g.white)
		                 .kv("black", g.black)
		                 .kv("result", g.result)
		                 .kv("opening", g.opening)
		                 .kv("userColor", g.userColor)
		                 .kv("accuracy", g.accuracy)
		                 .kv("moves", g.moves)
		                 .done();
	}
	gamesJson += "]";

	auto ws = pr.weaknesses();
	std::string weakJson = "[";
	for (size_t i = 0; i < ws.size() && i < 6; i++) {
		if (i) weakJson += ",";
		auto *ti = themeInfo(ws[i].theme);
		weakJson += J::Obj()
		                .kv("theme", ws[i].theme)
		                .kv("title", ti ? ti->title : ws[i].theme)
		                .kv("advice", ti ? ti->advice : "")
		                .kv("lesson", ti ? ti->lesson : "")
		                .kv("puzzleTheme", ti ? ti->puzzleTheme : "any")
		                .kv("count", ws[i].count)
		                .done();
	}
	weakJson += "]";

	auto recs = pr.recommendations();
	std::string recJson = "[";
	for (size_t i = 0; i < recs.size(); i++) {
		if (i) recJson += ",";
		recJson += J::Obj().kv("title", recs[i].title).kv("detail", recs[i].detail).kv("action", recs[i].action).kv("arg", recs[i].arg).done();
	}
	recJson += "]";

	int solvedCount = 0;
	for (const auto &kv : pr.puzzles) if (kv.second.solved > 0) solvedCount++;

	return J::Obj()
	    .kv("ok", true)
	    .kv("puzzleRating", pr.puzzleRating)
	    .kv("streak", pr.streak)
	    .kv("bestStreak", pr.bestStreak)
	    .kv("level", pr.level)
	    .kv("suggestedLevel", pr.suggestedLevel())
	    .kv("lessonsDone", (int)pr.lessonsDone.size())
	    .kv("lessonsTotal", (int)allLessons().size())
	    .kv("puzzlesSolved", solvedCount)
	    .kv("puzzlesTotal", (int)builtinPuzzles().size())
	    .kv("playerGames", (int)pr.playerGames())
	    .kv("avgAccuracy5", pr.avgAccuracy(5))
	    .kv("weakestPhase", pr.weakestPhase())
	    .kvRaw("games", gamesJson)
	    .kvRaw("weaknesses", weakJson)
	    .kvRaw("recommendations", recJson)
	    .done();
}

inline std::string BridgeCore::saveProgressJson() {
	std::lock_guard<std::mutex> lk(stateMu_);
	bool ok = !sharedProgress_.path.empty() && sharedProgress_.save();
	return J::Obj().kv("ok", ok).done();
}

inline std::string BridgeCore::recordCurrentGameProgressJson(int sessionId) {
	std::lock_guard<std::mutex> lk(stateMu_);
	if (sessionId > 0 && meta_.sessionId != sessionId) {
		return J::Obj().kv("ok", false).done();
	}
	Session &s = *session_;
	bool excluded = meta_.excludedFromProgress || meta_.assisted;
	if (excluded || !s.allMovesReviewed() || s.moves.size() < 4) {
		return J::Obj().kv("ok", false).done();
	}
	s.progress = sharedProgress_;
	s.recordGameProgress();
	sharedProgress_ = s.progress;
	return J::Obj().kv("ok", true).done();
}

} // namespace ch::bridge

// session_types.hpp - immutable result structs shared between Session and upper bridge layers.
#pragma once
#include <string>
#include <utility>
#include <vector>

#include "../engine/board.hpp"
#include "../engine/uci.hpp"
#include "../learning/progress.hpp"
#include "../learning/report.hpp"

namespace ch {

struct SessionArrow {
	int from = 0;
	int to = 0;
	std::string color; // hex, e.g. "#2f9e44"
	std::string kind = "suggestion"; // "suggestion", "threat", "mistake", "hint", "preview", "book", "custom"
};

struct HintResult {
	int level = 0;       // 1 = piece square, 2 = move + explanation
	int highlightSq = -1;
	std::string san;
	std::string evalText;
	std::string reason;
	std::string line;
	std::vector<SessionArrow> arrows;
};

struct PosAnalysisLine {
	std::string san;
	std::string uci;
	std::string evalText;
	std::string pvText;
	std::string idea;
	std::vector<std::string> pv;
	Score scoreWhite;
};

struct PosAnalysisResult {
	std::string evalText;
	std::string words;
	int sideToMove = WHITE;
	std::vector<std::string> pressureWhite;
	std::vector<std::string> pressureBlack;
	std::vector<PosAnalysisLine> lines;
	std::vector<SessionArrow> arrows;
};

struct StoryMoment {
	int ply = 0;
	std::string label;
	std::string cls;
	std::string colorName;
	std::string summary;
	int wpBest = 50;
	int wpPlayed = 50;
};

struct MissedChance {
	int oppPly = 0;
	std::string oppLabel;
	std::string moverName;
	std::string playedSan;
	std::string bestSan;
};

struct GameStory {
	std::string resultText;
	int decisivePly = -1;
	std::string decisiveLabel;
	std::string decisiveWinner;
	std::string whiteFirstSlipLabel;
	int whiteFirstSlipPly = -1;
	std::string whiteFirstSlipCls;
	std::string blackFirstSlipLabel;
	int blackFirstSlipPly = -1;
	std::string blackFirstSlipCls;
	std::vector<StoryMoment> turningPoints;
	std::vector<MissedChance> missedChances;
};

struct SideSummary {
	int color = WHITE;
	std::string playerName;
	double accuracy = 0.0;
	int avgCpLoss = 0;
	int counts[12] = {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0};
	double phaseAcc[3] = {-1, -1, -1};
	std::vector<StoryMoment> critical;
	std::vector<std::pair<std::string, int>> adviceCounts;
	std::vector<std::string> drills;
};

struct GameSummary {
	bool hasAnyReview = false;
	GameStory story;
	std::vector<SideSummary> sides;
	std::vector<Recommendation> recommendations;
};

// clsHexColor and clsBadgeText are defined in coach.hpp

} // namespace ch

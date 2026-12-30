// bridge_game.hpp - BridgeCore game lifecycle, controllers, moves, tree nav, previews & cancel.
#pragma once
#include "bridge_core_base.hpp"

namespace ch::bridge {

inline std::string BridgeCore::newGameJson(const std::string &gameId, const std::string &title,
                        bool playMode, int humanColor, int elo, bool assisted,
                        bool excludedFromProgress) {
	bool wEngine = playMode && humanColor == BLACK;
	bool bEngine = playMode && humanColor == WHITE;
	return newGameWithControllersJson(
	    gameId, title, wEngine, bEngine, elo, elo,
	    defaultLimitStrength_, defaultLimitStrength_, assisted, excludedFromProgress);
}

inline std::string BridgeCore::newGameWithControllersJson(const std::string &gameId, const std::string &title,
                                       bool whiteIsEngine, bool blackIsEngine,
                                       int whiteElo, int blackElo,
                                       bool whiteLimitStrength, bool blackLimitStrength,
                                       bool assisted, bool excludedFromProgress) {
	std::lock_guard<std::mutex> lk(stateMu_);
	int wElo = std::max(800, std::min(3190, whiteElo));
	int bElo = std::max(800, std::min(3190, blackElo));
	bool anyEngine = whiteIsEngine || blackIsEngine;
	bool isCvC = whiteIsEngine && blackIsEngine;
	bool singleHuman = (whiteIsEngine != blackIsEngine);
	int humanColor = whiteIsEngine ? BLACK : WHITE;
	if (anyEngine) defaultOppElo_ = whiteIsEngine && !blackIsEngine ? wElo : bElo;

	applyDefaultsToLocked(*session_);
	session_->oppElo = defaultOppElo_;
	session_->newGame(anyEngine ? Session::Mode::Play : Session::Mode::Free, humanColor);
	session_->configureControllers(whiteIsEngine, blackIsEngine, wElo, bElo, whiteLimitStrength, blackLimitStrength);

	auto sideName = [](bool isEng, int elo, bool lim, const char *humanLabel) -> std::string {
		if (!isEng) return humanLabel;
		return lim ? ("Stockfish " + std::to_string(elo)) : "Stockfish Max";
	};
	session_->tags["Event"] = isCvC ? "Computer vs Computer" : (singleHuman ? "Practice game vs Stockfish" : "Player vs Player");
	session_->tags["White"] = sideName(whiteIsEngine, wElo, whiteLimitStrength, singleHuman ? "You" : "White");
	session_->tags["Black"] = sideName(blackIsEngine, bElo, blackLimitStrength, singleHuman ? "You" : "Black");

	std::string defaultTitle = isCvC
	                               ? (sideName(true, wElo, whiteLimitStrength, "") + " vs " + sideName(true, bElo, blackLimitStrength, ""))
	                               : (singleHuman ? (humanColor == WHITE ? "White vs Stockfish" : "Black vs Stockfish") : "Player vs Player");
	meta_.gameId = gameId.empty() ? "game-default" : gameId;
	meta_.gameTitle = title.empty() ? defaultTitle : title;
	meta_.isVariation = false;
	meta_.branchPly = -1;
	meta_.assisted = assisted;
	meta_.excludedFromProgress = excludedFromProgress || isCvC || !singleHuman;
	meta_.resigned = false;
	bumpSessionLocked();
	if (anyEngine) {
		std::lock_guard<std::mutex> clk(oppCfgMu_);
		lastConfiguredOppElo_ = -1;
	}
	return snapshotLocked();
}

inline std::string BridgeCore::configureControllersJson(bool whiteIsEngine, bool blackIsEngine,
                                     int whiteElo, int blackElo,
                                     bool whiteLimitStrength, bool blackLimitStrength) {
	std::lock_guard<std::mutex> lk(stateMu_);
	int wElo = std::max(800, std::min(3190, whiteElo));
	int bElo = std::max(800, std::min(3190, blackElo));
	session_->configureControllers(whiteIsEngine, blackIsEngine, wElo, bElo, whiteLimitStrength, blackLimitStrength);
	bool isCvC = whiteIsEngine && blackIsEngine;
	bool singleHuman = (whiteIsEngine != blackIsEngine);
	auto sideName = [](bool isEng, int elo, bool lim, const char *humanLabel) -> std::string {
		if (!isEng) return humanLabel;
		return lim ? ("Stockfish " + std::to_string(elo)) : "Stockfish Max";
	};
	session_->tags["White"] = sideName(whiteIsEngine, wElo, whiteLimitStrength, singleHuman ? "You" : "White");
	session_->tags["Black"] = sideName(blackIsEngine, bElo, blackLimitStrength, singleHuman ? "You" : "Black");
	session_->tags["Event"] = isCvC ? "Computer vs Computer" : (singleHuman ? "Practice game vs Stockfish" : "Player vs Player");
	session_->analyseAs = singleHuman ? (whiteIsEngine ? BLACK : WHITE) : -1;
	if (isCvC) meta_.excludedFromProgress = true;
	if (session_->pos.back().status() == Status::Ongoing && !isThreefoldRepetition(*session_)) {
		if (meta_.resigned) {
			meta_.resigned = false;
			session_->gameOver = false;
		}
		if (!session_->gameOver) {
			session_->result = "*";
		}
	}
	{
		std::lock_guard<std::mutex> clk(oppCfgMu_);
		lastConfiguredOppElo_ = -1;
	}
	cancelGen_.fetch_add(1);
	session_->bumpGeneration();
	return snapshotLocked();
}

inline std::string BridgeCore::startFromPositionJson(const std::string &gameId, const std::string &title,
                                  const std::string &fen, int humanColor, int elo,
                                  bool assisted, bool excludedFromProgress) {
	std::lock_guard<std::mutex> lk(stateMu_);
	Position p;
	std::string fenErr;
	if (!readFen(fen, p, fenErr)) return J::errorJson("Invalid FEN: " + fenErr + ".");
	int clampedElo = std::max(800, std::min(3190, elo));
	defaultOppElo_ = clampedElo;
	applyDefaultsToLocked(*session_);
	session_->oppElo = clampedElo;
	session_->resetState(Session::Mode::Play, humanColor, p);
	session_->tags["Event"] = "Play from position";
	session_->tags["FEN"] = fen;
	session_->tags["White"] = humanColor == WHITE ? "You" : "Stockfish";
	session_->tags["Black"] = humanColor == BLACK ? "You" : "Stockfish";
	meta_.gameId = gameId.empty() ? "game-from-pos" : gameId;
	meta_.gameTitle = title.empty() ? "From position" : title;
	meta_.isVariation = false;
	meta_.branchPly = -1;
	meta_.assisted = assisted;
	meta_.excludedFromProgress = excludedFromProgress;
	meta_.resigned = false;
	checkTerminalStateLocked();
	bumpSessionLocked();
	pendingOppElo_.store(clampedElo);
	return snapshotLocked();
}

inline std::string BridgeCore::restoreGameJson(
    const std::string &gameId,
    const std::string &title,
    const std::string &modeStr,
    int humanColor,
    int analyseAs,
    const std::string &startFen,
    const std::vector<std::string> &uciMoves,
    const std::string &resultStr,
    bool resigned,
    bool isVariation,
    int branchPly,
    bool assisted,
    bool excludedFromProgress,
    const std::string &whiteName,
    const std::string &blackName,
    const std::string &eventName,
    int cursorPly,
    bool hasControllers,
    bool whiteIsEngine,
    bool blackIsEngine,
    int whiteElo,
    int blackElo,
    bool whiteLimitStrength,
    bool blackLimitStrength) {
	std::lock_guard<std::mutex> lk(stateMu_);
	Position startPos;
	if (!startFen.empty() && !startPos.setFen(startFen)) {
		return J::errorJson("Invalid start FEN in saved game.");
	}
	bool playMode = (modeStr == "play");
	applyDefaultsToLocked(*session_);
	session_->resetState(playMode ? Session::Mode::Play : Session::Mode::Free, humanColor, startPos);
	if (hasControllers) {
		session_->configureControllers(whiteIsEngine, blackIsEngine, whiteElo, blackElo, whiteLimitStrength, blackLimitStrength);
		playMode = whiteIsEngine || blackIsEngine;
	} else {
		session_->whiteIsEngine = playMode && humanColor == BLACK;
		session_->blackIsEngine = playMode && humanColor == WHITE;
		session_->whiteElo = session_->oppElo;
		session_->blackElo = session_->oppElo;
		session_->whiteLimitStrength = session_->limitStrength;
		session_->blackLimitStrength = session_->limitStrength;
	}
	session_->analyseAs = playMode ? -1 : analyseAs;
	if (!startFen.empty() && startFen != Position().fen()) {
		session_->tags["FEN"] = startFen;
	}
	session_->tags["White"] = whiteName.empty() ? (playMode ? (session_->whiteIsEngine ? "Stockfish" : "You") : "White") : whiteName;
	session_->tags["Black"] = blackName.empty() ? (playMode ? (session_->blackIsEngine ? "Stockfish" : "You") : "Black") : blackName;
	session_->tags["Event"] = eventName.empty() ? (playMode ? (session_->isCvC() ? "Computer vs Computer" : "Practice game vs Stockfish") : "Analysis") : eventName;

	for (const auto &u : uciMoves) {
		Move m;
		if (!findLegal(session_->pos.back(), u, m)) break;
		session_->pushMove(m);
	}
	session_->cursor = cursorPly >= 0
	                       ? std::max(0, std::min((int)session_->moves.size(), cursorPly))
	                       : (int)session_->moves.size();

	meta_.gameId = gameId.empty() ? "game-default" : gameId;
	meta_.gameTitle = title.empty() ? (playMode ? (session_->isCvC() ? "Computer vs Computer" : (humanColor == WHITE ? "White vs Stockfish" : "Black vs Stockfish")) : "Analysis") : title;
	meta_.isVariation = isVariation;
	meta_.branchPly = branchPly;
	meta_.assisted = assisted;
	meta_.excludedFromProgress = excludedFromProgress;
	meta_.resigned = resigned;

	if (resigned) {
		session_->gameOver = true;
		session_->result = (resultStr == "1-0" || resultStr == "0-1")
		                       ? resultStr
		                       : (humanColor == WHITE ? "0-1" : "1-0");
	} else if (resultStr == "1-0" || resultStr == "0-1" || resultStr == "1/2-1/2") {
		session_->gameOver = true;
		session_->result = resultStr;
	} else {
		checkTerminalStateLocked();
	}
	bumpSessionLocked();
	if (playMode) {
		std::lock_guard<std::mutex> clk(oppCfgMu_);
		lastConfiguredOppElo_ = -1;
	}
	return snapshotLocked();
}

inline std::string BridgeCore::setGameMetaJson(const std::string &gameId, const std::string &title,
                            bool assisted, bool excludedFromProgress) {
	std::lock_guard<std::mutex> lk(stateMu_);
	if (!gameId.empty()) meta_.gameId = gameId;
	if (!title.empty()) meta_.gameTitle = title;
	meta_.assisted = assisted;
	meta_.excludedFromProgress = excludedFromProgress;
	return snapshotLocked();
}

inline std::string BridgeCore::setSettingsJson(int depth, int oppElo, bool liveCoaching, bool showArrows, bool explainTerms,
                            int multiPv, int searchTimeMs, int oppMs,
                            int threads, int hashMb, bool limitStrength) {
	std::lock_guard<std::mutex> lk(stateMu_);
	defaultDepth_ = std::max(6, std::min(24, depth));
	defaultOppElo_ = std::max(800, std::min(3190, oppElo));
	defaultMultiPv_ = std::max(1, std::min(5, multiPv));
	defaultSearchTimeMs_ = searchTimeMs <= 0 ? 0 : std::max(100, std::min(15000, searchTimeMs));
	defaultOppMs_ = std::max(100, std::min(15000, oppMs));
	defaultThreads_ = std::max(1, std::min(4, threads));
	defaultHashMb_ = std::max(16, std::min(256, hashMb));
	defaultLimitStrength_ = limitStrength;
	defaultLiveCoaching_ = liveCoaching;
	defaultShowArrows_ = showArrows;
	defaultExplainTerms_ = explainTerms;
	applyDefaultsToLocked(*session_);
	pendingLimitStrength_.store(defaultLimitStrength_);
	pendingOppElo_.store(defaultOppElo_);
	return snapshotLocked();
}

inline std::string BridgeCore::setLevelJson(int lvl) {
	std::lock_guard<std::mutex> lk(stateMu_);
	defaultLevel_ = (Level)std::max(0, std::min(2, lvl));
	session_->setLevel(defaultLevel_);
	sharedProgress_ = session_->progress;
	return snapshotLocked();
}

inline std::string BridgeCore::legalMovesFromJson(int sq) {
	std::lock_guard<std::mutex> lk(stateMu_);
	auto ms = session_->legalMovesFrom(sq);
	return J::Obj().kv("ok", true).kvRaw("moves", serializeMovesArray(ms)).done();
}

inline std::string BridgeCore::legalMovesForFenAndMovesJson(const std::string &startFen, const std::vector<std::string> &uciMoves) {
	Position p;
	if (!startFen.empty() && !p.setFen(startFen)) return J::errorJson("Invalid FEN");
	for (const auto &u : uciMoves) {
		Move m;
		if (!findLegal(p, u, m)) return J::errorJson("Illegal move in sequence: " + u);
		p = p.after(m);
	}
	auto ms = p.legal();
	return J::Obj()
	    .kv("ok", true)
	    .kv("fen", p.fen())
	    .kv("board", boardStrOf(p))
	    .kv("stm", p.stm)
	    .kv("inCheck", p.inCheck())
	    .kv("inCheckSq", kingInCheckSq(p))
	    .kvRaw("moves", serializeMovesArray(ms))
	    .done();
}

inline std::string BridgeCore::applyUciMoveJson(const std::string &uci, bool user) {
	std::lock_guard<std::mutex> lk(stateMu_);
	Session &s = *session_;
	if (s.previewing) return J::errorJson("Finish line preview first.");

	if (user && s.hasEngineSide()) {
		if (s.gameOver) return J::errorJson("Game is already over.");
		if (s.cursor != (int)s.moves.size()) return J::errorJson("Go to the latest move to play.");
		int sideToMove = s.pos.back().stm;
		if (s.isSideEngine(sideToMove)) return J::errorJson("Not your turn.");
		Move checkM;
		if (!findLegal(s.pos.back(), uci, checkM)) return J::errorJson("Illegal move");
		int pc = s.pos.back().b[checkM.from];
		if (!pc || colorOf(pc) != sideToMove) return J::errorJson("Not your piece.");
	}

	bool atEnd = s.cursor == (int)s.moves.size();
	const Position &basePos = (user && !atEnd) ? s.pos[s.cursor] : s.pos.back();
	Move m;
	if (!findLegal(basePos, uci, m)) return J::errorJson("Illegal move");

	if (!s.applyMove(m, user)) return J::errorJson("Illegal move");
	checkTerminalStateLocked();
	return snapshotLocked();
}

inline std::string BridgeCore::resignJson() {
	std::lock_guard<std::mutex> lk(stateMu_);
	if (!session_->hasEngineSide() || session_->isCvC() || session_->gameOver) {
		return J::errorJson("No active game to resign.");
	}
	int humanSide = session_->whiteIsEngine ? BLACK : WHITE;
	meta_.resigned = true;
	session_->gameOver = true;
	session_->result = humanSide == WHITE ? "0-1" : "1-0";
	session_->bumpGeneration();
	cancelGen_.fetch_add(1);
	return snapshotLocked();
}

inline std::string BridgeCore::undoJson() {
	std::lock_guard<std::mutex> lk(stateMu_);
	bool changed = session_->undo();
	if (changed) meta_.resigned = false;
	checkTerminalStateLocked();
	cancelGen_.fetch_add(1);
	if (!changed && session_->tree.locked && !session_->inVariation()) {
		return snapshotLocked("Original game moves are protected.");
	}
	return snapshotLocked();
}

inline std::string BridgeCore::goToJson(int ply) {
	std::lock_guard<std::mutex> lk(stateMu_);
	session_->goTo(ply);
	return snapshotLocked();
}

inline std::string BridgeCore::goToNodeJson(int nodeId) {
	std::lock_guard<std::mutex> lk(stateMu_);
	session_->goToNode(nodeId);
	return snapshotLocked();
}

inline std::string BridgeCore::returnToGameJson() {
	std::lock_guard<std::mutex> lk(stateMu_);
	session_->returnToGame();
	return snapshotLocked();
}

inline std::string BridgeCore::deleteVariationJson() {
	std::lock_guard<std::mutex> lk(stateMu_);
	bool ok = session_->deleteVariation();
	cancelGen_.fetch_add(1);
	return snapshotLocked(ok ? "Variation deleted." : "");
}

inline std::string BridgeCore::stepBackJson() {
	std::lock_guard<std::mutex> lk(stateMu_);
	session_->stepBack();
	return snapshotLocked();
}

inline std::string BridgeCore::stepFwdJson() {
	std::lock_guard<std::mutex> lk(stateMu_);
	session_->stepFwd();
	return snapshotLocked();
}

inline std::string BridgeCore::flipJson() {
	std::lock_guard<std::mutex> lk(stateMu_);
	session_->flipBoard();
	return snapshotLocked();
}

inline std::string BridgeCore::toggleBestArrowJson() {
	std::lock_guard<std::mutex> lk(stateMu_);
	session_->showBestArrow = !session_->showBestArrow;
	return snapshotLocked();
}

inline std::string BridgeCore::startPreviewJson(const std::string &kind, int ply, int altIndex, int startIdx) {
	std::lock_guard<std::mutex> lk(stateMu_);
	if (kind == "best") session_->startPreviewBest(ply, startIdx);
	else if (kind == "played") session_->startPreviewPlayed(ply, startIdx);
	else if (kind == "alt") session_->startPreviewAlt(ply, altIndex, startIdx);
	return snapshotLocked();
}

inline std::string BridgeCore::startPreviewLineJson(const std::string &fen, const std::vector<std::string> &ucis, int startIdx) {
	std::lock_guard<std::mutex> lk(stateMu_);
	session_->startPreviewSequence(fen, ucis, startIdx);
	return snapshotLocked();
}

inline std::string BridgeCore::stepPreviewJson(int delta) {
	std::lock_guard<std::mutex> lk(stateMu_);
	session_->stepPreview(delta);
	return snapshotLocked();
}

inline std::string BridgeCore::endPreviewJson() {
	std::lock_guard<std::mutex> lk(stateMu_);
	session_->endPreview();
	return snapshotLocked();
}

inline void BridgeCore::cancelActiveWork() {
	cancelGen_.fetch_add(1);
	std::lock_guard<std::mutex> lk(stateMu_);
	session_->bumpGeneration();
}


} // namespace ch::bridge

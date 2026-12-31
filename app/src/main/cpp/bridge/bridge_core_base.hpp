// bridge_core_base.hpp - BridgeCore class state, engine lifecycle, and domain method declarations.
#pragma once
#include <algorithm>
#include <atomic>
#include <cmath>
#include <ctime>
#include <functional>
#include <map>
#include <memory>
#include <mutex>
#include <set>
#include <string>
#include <vector>

#include "../json_util.hpp"
#include "bridge_snapshot.hpp"
#include <chesscoach/session/session.hpp>

namespace ch::bridge {

class BridgeCore {
	std::mutex stateMu_;
	std::unique_ptr<Session> session_;
	GameMeta meta_;
	std::string filesDir_;
	Progress sharedProgress_;

	// Lite-single mobile defaults (all user-configurable in Settings -> Stockfish Engine)
	int defaultThreads_ = 1;
	int defaultHashMb_ = 32;
	int defaultOppMs_ = 450;
	int defaultDepth_ = 12;
	int defaultMultiPv_ = 3;
	int defaultSearchTimeMs_ = 0;
	int defaultOppElo_ = 1400;
	bool defaultLimitStrength_ = true;
	Level defaultLevel_ = Level::Beginner;
	bool defaultLiveCoaching_ = true;
	bool defaultShowArrows_ = true;
	bool defaultExplainTerms_ = true;

	ManagedEngine coachEng_;
	ManagedEngine oppEng_;
	std::atomic<bool> coachReadyFlag_{false};
	std::atomic<bool> oppReadyFlag_{false};
	std::atomic<int> activeSessionId_{1};
	std::atomic<int> cancelGen_{0};
	std::atomic<int> openingPunishGen_{0};
	std::atomic<bool> pendingCoachClear_{false};
	std::atomic<int> pendingOppElo_{-1};
	std::atomic<bool> pendingLimitStrength_{true};
	std::mutex oppCfgMu_;
	int lastConfiguredOppElo_ = -1;
	bool lastConfiguredOppLimit_ = true;

	std::string enginePath_;
	std::string engineNameCache_;
	std::string lastEngineError_;
	std::map<std::string, int> puzzleSessionFails_;

	void applyDefaultsToLocked(Session &s) const {
		s.depth = defaultDepth_;
		s.multiPv = defaultMultiPv_;
		s.searchTimeMs = defaultSearchTimeMs_;
		s.threads = defaultThreads_;
		s.hashMb = defaultHashMb_;
		s.oppMs = defaultOppMs_;
		s.oppElo = defaultOppElo_;
		s.limitStrength = defaultLimitStrength_;
		s.level = defaultLevel_;
		s.liveCoaching = defaultLiveCoaching_;
		s.showArrows = defaultShowArrows_;
		s.explainTerms = defaultExplainTerms_;
		s.progress = sharedProgress_;
	}

	void syncProgressToSessionLocked() {
		session_->progress = sharedProgress_;
	}

	int bumpSessionLocked() {
		int nextId = activeSessionId_.fetch_add(1) + 1;
		meta_.sessionId = nextId;
		session_->bumpGeneration();
		cancelGen_.fetch_add(1);
		pendingCoachClear_.store(true);
		return nextId;
	}

	void checkTerminalStateLocked() {
		if (session_->inVariation()) return;
		Status st = session_->pos.back().status();
		if (st != Status::Ongoing) {
			session_->gameOver = true;
			if (st == Status::Checkmate) {
				session_->result = session_->pos.back().stm == WHITE ? "0-1" : "1-0";
			} else {
				session_->result = "1/2-1/2";
			}
		} else if (isThreefoldRepetition(*session_)) {
			session_->gameOver = true;
			session_->result = "1/2-1/2";
		}
	}

	std::string snapshotLocked(const std::string &note = "") const {
		return serializeSnapshot(*session_, meta_, coachReadyFlag_.load(), oppReadyFlag_.load(), note);
	}

	std::string exportGameLocked() const {
		auto ml = session_->mainLineMoves();
		std::vector<std::string> ucis;
		ucis.reserve(ml.size());
		for (const auto &m : ml) ucis.push_back(m.uci());
		auto tagVal = [&](const char *k) -> std::string {
			auto it = session_->tags.find(k);
			return it != session_->tags.end() ? it->second : "";
		};
		return J::Obj()
		    .kv("ok", true)
		    .kv("id", meta_.gameId)
		    .kv("title", meta_.gameTitle)
		    .kv("mode", session_->mode == Session::Mode::Play ? "play" : "free")
		    .kv("human", session_->human)
		    .kv("whiteIsEngine", session_->whiteIsEngine)
		    .kv("blackIsEngine", session_->blackIsEngine)
		    .kv("whiteElo", session_->whiteElo)
		    .kv("blackElo", session_->blackElo)
		    .kv("whiteLimitStrength", session_->whiteLimitStrength)
		    .kv("blackLimitStrength", session_->blackLimitStrength)
		    .kv("analyseAs", session_->analyseAs)
		    .kv("startFen", session_->start.fen())
		    .kv("uciMoves", ucis)
		    .kv("result", session_->result)
		    .kv("gameOver", session_->gameOver)
		    .kv("resigned", meta_.resigned)
		    .kv("isVariation", meta_.isVariation)
		    .kv("branchPly", meta_.branchPly)
		    .kv("assisted", meta_.assisted)
		    .kv("excludedFromProgress", meta_.excludedFromProgress)
		    .kv("whiteName", tagVal("White"))
		    .kv("blackName", tagVal("Black"))
		    .kv("eventName", tagVal("Event"))
		    .kv("openingName", session_->lastRecognizedOpening())
		    .kv("updatedAt", (long)std::time(nullptr))
		    .done();
	}

	bool isSessionValid(int sessionId, int cancelSnapshot, int gen) {
		if (sessionId > 0 && activeSessionId_.load() != sessionId) return false;
		if (cancelGen_.load() != cancelSnapshot) return false;
		return session_->generation.load() == gen;
	}

	static std::string boardStrOf(const Position &p) {
		std::string s;
		s.reserve(64);
		for (int sq = 0; sq < 64; sq++) {
			int pc = p.b[sq];
			if (!pc) s += '.';
			else {
				char c = pieceLetter(typeOf(pc));
				s += pc > 0 ? c : static_cast<char>(std::tolower(c));
			}
		}
		return s;
	}

	static std::string serializeMovesArray(const std::vector<Move> &ms) {
		std::string arr = "[";
		for (size_t i = 0; i < ms.size(); i++) {
			if (i) arr += ",";
			arr += J::Obj().kv("from", ms[i].from).kv("to", ms[i].to).kv("promo", ms[i].promo).kv("uci", ms[i].uci()).done();
		}
		arr += "]";
		return arr;
	}

  public:
	BridgeCore() {
		session_ = std::make_unique<Session>();
		applyDefaultsToLocked(*session_);
		meta_.sessionId = activeSessionId_.load();
	}

	void init(const std::string &filesDir) {
		std::lock_guard<std::mutex> lk(stateMu_);
		filesDir_ = filesDir;
		sharedProgress_ = Progress();
		sharedProgress_.loadFromDir(filesDir);
		defaultLevel_ = (Level)std::max(0, std::min(2, sharedProgress_.level));
		if (!filesDir.empty()) {
			Book::get().loadFromDir(filesDir + "/openings");
		}
		applyDefaultsToLocked(*session_);
	}

	TrickyCheckFn makeTrickyChecker(int sessionId, int cancelSnap, int gen) {
		return [this, sessionId, cancelSnap, gen](
		           const Position &P, const Move &move, const Position &after,
		           int deepDepth, TrickyInfo *out) -> bool {
			if (!isSessionValid(sessionId, cancelSnap, gen)) return false;
			if (after.legal().size() < 2) return false;

			// Reference rule (tricky.py): before["pv"][0] != move at deepDepth
			Analysis beforeDeep = coachEng_.analyseCached(P, deepDepth, 1, 0);
			if (!isSessionValid(sessionId, cancelSnap, gen)) return false;
			if (beforeDeep.lines.empty() || beforeDeep.lines[0].pv.empty()) return false;
			Move bestBefore;
			if (findLegal(P, beforeDeep.lines[0].pv[0], bestBefore) && bestBefore == move) return false;

			// Two lines after move at deepDepth (14 live, 18 full review)
			Analysis afterDeep = coachEng_.analyseCached(after, deepDepth, 2, 0);
			if (!isSessionValid(sessionId, cancelSnap, gen)) return false;
			if (afterDeep.lines.size() < 2 || afterDeep.lines[0].pv.empty() || afterDeep.lines[1].pv.empty()) return false;

			const Score &sBeforeMover = beforeDeep.lines[0].score;
			const Score &sBestOpp = afterDeep.lines[0].score;
			const Score &sSecondOpp = afterDeep.lines[1].score;
			Score sBestMover = sBestOpp.neg();

			double loss = winPct(sBeforeMover) - winPct(sBestMover);
			if (loss < 3.0 || loss > 12.0) return false;

			bool facesMateAfter = sBestMover.mate && sBestMover.v < 0;
			bool facesMateBefore = sBeforeMover.mate && sBeforeMover.v < 0;
			if (facesMateAfter && !facesMateBefore) return false;

			double gap = winPct(sBestOpp) - winPct(sSecondOpp);
			if (gap < 25.0) return false;

			Move reply;
			if (!findLegal(after, afterDeep.lines[0].pv[0], reply)) return false;
			if (isObviousReplyCapture(P, move, after, reply)) return false;

			// Hash-cleared shallow depth-4 reply check
			Analysis shallow = coachEng_.analyseClearedHash(after, 4, 1);
			if (!isSessionValid(sessionId, cancelSnap, gen)) return false;
			if (!shallow.lines.empty() && !shallow.lines[0].pv.empty()) {
				Move shallowReply;
				if (findLegal(after, shallow.lines[0].pv[0], shallowReply) && shallowReply == reply) {
					return false;
				}
			}
			if (out) {
				out->refutationSan = after.san(reply);
				out->oppGap = gap;
				out->bestMove = bestBefore;
				out->bestSan = bestBefore.null() ? std::string() : P.san(bestBefore);
				out->sBefore = sBeforeMover;
				out->sPlayed = sBestMover;
				out->deepLoss = loss;
			}
			return true;
		};
	}

	std::string reloadProgressJson() {
		std::lock_guard<std::mutex> lk(stateMu_);
		if (filesDir_.empty()) return J::errorJson("filesDir not initialized");
		sharedProgress_ = Progress();
		sharedProgress_.loadFromDir(filesDir_);
		defaultLevel_ = (Level)std::max(0, std::min(2, sharedProgress_.level));
		session_->progress = sharedProgress_;
		session_->level = defaultLevel_;
		return J::Obj().kv("ok", true).done();
	}

	std::string startEngines(const std::string &stockfishPath) {
		int oppElo, threads, hashMb;
		bool limitStrength;
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			enginePath_ = stockfishPath;
			oppElo = defaultOppElo_;
			limitStrength = defaultLimitStrength_;
			threads = defaultThreads_;
			hashMb = defaultHashMb_;
		}
		std::string err1, err2;
		bool ok1 = coachEng_.start(stockfishPath, threads, hashMb, err1);
		coachReadyFlag_.store(ok1);
		bool ok2 = oppEng_.start(stockfishPath, 1, std::min(hashMb, 64), err2);
		oppReadyFlag_.store(ok2);
		std::string nm = ok1 ? coachEng_.name() : (ok2 ? oppEng_.name() : "");
		if (ok2) {
			bool cfgOk = oppEng_.configureOpponentElo(oppElo, limitStrength);
			{
				std::lock_guard<std::mutex> clk(oppCfgMu_);
				if (cfgOk) {
					lastConfiguredOppElo_ = oppElo;
					lastConfiguredOppLimit_ = limitStrength;
				} else {
					lastConfiguredOppElo_ = -1;
				}
			}
			pendingOppElo_.store(-1);
		}
		{
			std::lock_guard<std::mutex> lk(stateMu_);
			engineNameCache_ = nm;
			lastEngineError_ = ok1 ? (ok2 ? "" : err2) : err1;
		}
		return J::Obj()
		    .kv("ok", ok1 && ok2)
		    .kv("coachReady", ok1)
		    .kv("oppReady", ok2)
		    .kv("engineName", nm)
		    .kv("error", ok1 ? (ok2 ? "" : err2) : err1)
		    .done();
	}

	void stopEngines() {
		cancelActiveWork();
		coachReadyFlag_.store(false);
		oppReadyFlag_.store(false);
		coachEng_.stop();
		oppEng_.stop();
	}

	std::string engineStatusJson() {
		bool c = coachReadyFlag_.load();
		bool o = oppReadyFlag_.load();
		std::lock_guard<std::mutex> lk(stateMu_);
		return J::Obj()
		    .kv("coachReady", c)
		    .kv("oppReady", o)
		    .kv("engineName", engineNameCache_)
		    .kv("error", lastEngineError_)
		    .done();
	}

	std::string snapshotJson(const std::string &note = "") {
		std::lock_guard<std::mutex> lk(stateMu_);
		return snapshotLocked(note);
	}

	std::string exportGameJson() {
		std::lock_guard<std::mutex> lk(stateMu_);
		return exportGameLocked();
	}


	// ---- Game lifecycle, controllers, moves, navigation & previews (bridge_game.hpp)
	std::string newGameJson(const std::string &gameId, const std::string &title,
	                        bool playMode, int humanColor, int elo, bool assisted = false,
	                        bool excludedFromProgress = false);
	std::string newGameWithControllersJson(const std::string &gameId, const std::string &title,
	                                       bool whiteIsEngine, bool blackIsEngine,
	                                       int whiteElo, int blackElo,
	                                       bool whiteLimitStrength, bool blackLimitStrength,
	                                       bool assisted = false, bool excludedFromProgress = false);
	std::string configureControllersJson(bool whiteIsEngine, bool blackIsEngine,
	                                     int whiteElo, int blackElo,
	                                     bool whiteLimitStrength, bool blackLimitStrength);
	std::string startFromPositionJson(const std::string &gameId, const std::string &title,
	                                  const std::string &fen, int humanColor, int elo,
	                                  bool assisted = false, bool excludedFromProgress = true);
	std::string restoreGameJson(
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
	    int cursorPly = -1,
	    bool hasControllers = false,
	    bool whiteIsEngine = false,
	    bool blackIsEngine = false,
	    int whiteElo = 1400,
	    int blackElo = 1400,
	    bool whiteLimitStrength = true,
	    bool blackLimitStrength = true);
	std::string setGameMetaJson(const std::string &gameId, const std::string &title,
	                            bool assisted, bool excludedFromProgress);
	std::string setSettingsJson(int depth, int oppElo, bool liveCoaching, bool showArrows, bool explainTerms,
	                            int multiPv = 3, int searchTimeMs = 0, int oppMs = 450,
	                            int threads = 1, int hashMb = 32, bool limitStrength = true);
	std::string setLevelJson(int lvl);
	std::string legalMovesFromJson(int sq);
	std::string legalMovesForFenAndMovesJson(const std::string &startFen, const std::vector<std::string> &uciMoves);
	std::string applyUciMoveJson(const std::string &uci, bool user);
	std::string resignJson();
	std::string undoJson();
	std::string goToJson(int ply);
	std::string goToNodeJson(int nodeId);
	std::string returnToGameJson();
	std::string deleteVariationJson();
	std::string stepBackJson();
	std::string stepFwdJson();
	std::string flipJson();
	std::string toggleBestArrowJson();
	std::string startPreviewJson(const std::string &kind, int ply, int altIndex, int startIdx = 0);
	std::string startPreviewLineJson(const std::string &fen, const std::vector<std::string> &ucis, int startIdx = 0);
	std::string stepPreviewJson(int delta);
	std::string endPreviewJson();
	void cancelActiveWork();

	// ---- Safety net, threats, review, hints & summary (bridge_review.hpp)
	std::string checkSafetyNetJson(const std::string &prevFen, const std::string &userUci);
	std::string getThreatsAgainstJson(const std::string &fen, int victimColor);
	std::string requestOpponentMoveJson(int sessionId);
	std::string reviewPlyJson(int sessionId, int ply);
	std::string runFullReviewJson(int sessionId, const std::function<void(int, int)> &onProgress = nullptr);
	std::string getHintJson(int sessionId);
	std::string analyzePositionJson(int sessionId);
	std::string getThreatsJson();
	std::string getSummaryJson();
	std::string getReviewAtJson(int ply);

	// ---- PGN / FEN import & export (bridge_import.hpp)
	std::string validateImportJson(const std::string &text);
	std::string loadPgnJson(const std::string &gameId, const std::string &title, const std::string &text, int asSide);
	std::string loadFenJson(const std::string &gameId, const std::string &title, const std::string &fen);
	std::string exportPgnJson(bool annotated);

	// ---- Learn, Train & Quiz (bridge_learn_train.hpp)
	std::string getLessonsJson();
	std::string getLessonDetailJson(const std::string &id);
	std::string completeLessonJson(const std::string &id);
	std::string getPuzzleThemesJson();
	std::string pickPuzzleJson(const std::string &theme, const std::string &excludeId);
	std::string getMistakePuzzlesJson();
	std::string recordPuzzleResultJson(const std::string &id, const std::vector<std::string> &themes,
	                                   bool solved, int rating, int hintsUsed);
	std::string generateQuizJson(const std::string &kind, int count);
	std::string recordQuizResultJson(const std::string &kind, int score, int total);

	// ---- Ask the Coach (bridge_ask.hpp)
	std::string askCoachJson(int sessionId, const std::string &question);
	bool askNeedsEngine(const std::string &question);

	// ---- Progress (bridge_progress.hpp)
	std::string getProgressJson();
	std::string saveProgressJson();
	std::string recordCurrentGameProgressJson(int sessionId);

	// ---- Interactive Opening Trainer (bridge_openings.hpp)
	std::string getOpeningHubJson();
	std::string inspectOpeningPositionJson(const std::string &fen, const std::string &familyId, const std::string &expectedUci);
	std::string pickOpeningSparringReplyJson(const std::string &fen, const std::string &familyId, const std::string &preferredUci, bool preferSurprise);
	std::string evaluateOpeningMoveJson(const std::string &prevFen, const std::string &userUci, const std::string &familyId, const std::string &expectedUci);
	std::string getOpeningTrapsJson(const std::string &familyId);
	std::string getOpeningQuizzesJson(const std::string &familyId);
	std::string getOpeningConceptsJson(const std::string &familyId);
	std::string recordOpeningRunJson(const std::string &familyId, int accuracyPct, int blundersInRun, bool cleanRun);
	std::string recordOpeningTrapJson(const std::string &trapId, bool solved);
	std::string recordOpeningQuizJson(bool correct);
	std::string recordOpeningConceptJson(bool correct);
	std::string resetOpeningProgressJson();
	void cancelOpeningPunish();
	std::string analyzeOpeningPunishJson(int requestId, const std::string &prevFen, const std::string &playedUci);
};

} // namespace ch::bridge

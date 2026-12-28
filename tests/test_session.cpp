// test_session.cpp - headless tests for ch::Session (no Qt, no Stockfish required).
#include <cassert>
#include <cstdio>
#include <cstdlib>
#include <string>
#include <unistd.h>

#include "../session.hpp"

using namespace ch;

static int fails = 0;
#define CHECK(cond, msg) do { if (!(cond)) { std::fprintf(stderr, "FAIL: %s\n", msg); fails++; } } while (0)

int main() {
	Session s;

	// 1. New game & legal moves
	s.newGame(Session::Mode::Play, WHITE);
	CHECK(s.mode == Session::Mode::Play, "mode is Play");
	CHECK(s.human == WHITE, "human is White");
	CHECK(!s.flipped, "White on bottom");
	CHECK(s.userMayMove(WHITE), "White may move first");
	CHECK(!s.userMayMove(BLACK), "Black may not move on White's turn");
	CHECK(s.legalMovesFrom(sqFromName("e2")).size() == 2, "e2 pawn has 2 legal moves");

	// 2. Apply moves, undo, navigation
	CHECK(s.applyUciMove("e2e4", true), "e2e4 applied");
	CHECK(s.cursor == 1 && s.moves.size() == 1, "cursor at 1");
	CHECK(!s.userMayMove(WHITE), "not White's turn after e4");
	CHECK(s.applyUciMove("e7e5", false), "e7e5 applied");
	CHECK(s.cursor == 2 && s.moves.size() == 2, "cursor at 2");
	CHECK(!s.applyUciMove("e2e4", true), "illegal move rejected");

	s.goTo(0);
	CHECK(s.cursor == 0, "goTo 0");
	CHECK(!s.userMayMove(WHITE), "cannot move while viewing earlier ply in Play mode");
	s.stepFwd();
	CHECK(s.cursor == 1, "stepFwd to 1");
	s.goTo(2);
	CHECK(s.undo(), "undo in Play mode steps back 1 ply");
	CHECK(s.moves.size() == 1 && s.cursor == 1 && s.isEngineTurn(), "undo lands on engine turn for auto re-move");
	CHECK(s.undo(), "second undo steps back to human turn");
	CHECK(s.moves.empty() && s.cursor == 0 && s.userMayMove(WHITE), "second undo returns to human turn");

	// 3. Free mode branching + PGN load/export round-trip
	std::string err;
	const std::string pgn =
	    "[Event \"Scholar\"]\n[White \"A\"]\n[Black \"B\"]\n[Result \"1-0\"]\n\n"
	    "1. e4 e5 2. Qh5 Nc6 3. Bc4 Nf6 4. Qxf7# 1-0\n";
	CHECK(s.loadPgnText(pgn, WHITE, err), "loadPgnText succeeded");
	CHECK(s.moves.size() == 7, "7 plies loaded");
	CHECK(s.analyseAs == WHITE, "analyseAs preserved");
	s.goTo(7);
	CHECK(s.currentPosition().status() == Status::Checkmate, "final position is checkmate");
	std::string outPgn = s.exportPgnString();
	CHECK(outPgn.find("Qxf7#") != std::string::npos, "exported PGN contains Qxf7#");

	// 4. Preview line state machine
	std::vector<Move> pvSeq;
	Move m1;
	CHECK(findLegal(s.pos[0], "d2d4", m1), "d2d4 legal");
	pvSeq.push_back(m1);
	s.startPreview(s.pos[0], pvSeq);
	CHECK(s.previewing && s.prevIdx == 0, "preview started at 0");
	CHECK(!s.userMayMove(WHITE), "cannot move during preview");
	s.stepPreview(+1);
	CHECK(s.prevIdx == 1 && s.shownLastMove() == m1, "preview stepped to 1");
	s.endPreview();
	CHECK(!s.previewing, "preview ended");

	// 5. Custom progress directory persistence (Android filesDir equivalent)
	std::string tmpBase = "/tmp/chesscoach_sess_test_" + std::to_string((long)getpid());
	s.setProgressDir(tmpBase);
	s.setLevel(Level::Intermediate);
	s.progress.recordLesson("b8-forks");
	s.progress.recordPuzzle("p1", {"fork"}, true, 1100, 0);
	CHECK(s.progress.save(), "progress saved to custom dir");

	Session s2;
	s2.setProgressDir(tmpBase);
	CHECK(s2.level == Level::Intermediate, "level restored from custom dir");
	CHECK(s2.progress.lessonsDone.count("b8-forks") == 1, "lesson completion restored");
	CHECK(s2.progress.puzzles.count("p1") == 1 && s2.progress.puzzles["p1"].solved == 1, "puzzle stat restored");

	// 6. Content availability sanity checks
	CHECK(allLessons().size() == 25, "25 lessons present");
	CHECK(builtinPuzzles().size() >= 186, "at least 186 puzzles present");
	auto quiz = makeQuiz("mixed", 5, 1, s.rng);
	CHECK(quiz.size() == 5, "mixed quiz generates 5 questions");

	// 7. Synthetic review -> summary & mistake puzzle extraction
	s.loadPgnText(pgn, WHITE, err);
	for (size_t i = 0; i < s.moves.size(); i++) {
		Review r;
		r.ply = (int)i;
		r.mover = s.pos[i].stm;
		r.fullmove = s.pos[i].full;
		r.m = s.moves[i];
		r.san = s.pos[i].san(s.moves[i]);
		r.before = s.pos[i];
		r.cls = (i == 5) ? CLS_BLUNDER : CLS_BEST;
		r.drop = (i == 5) ? 45.0 : 0.0;
		r.wpBest = 90.0;
		r.wpPlayed = (i == 5) ? 45.0 : 90.0;
		r.theme = (i == 5) ? "missed_mate" : "";
		if (i == 5) {
			findLegal(s.pos[i], "g7g6", r.best);
			r.bestSan = "g6";
			r.summary = "Allows checkmate on f7.";
		}
		s.applySingleReview((int)i, s.moves[i], r, Score{false, 0}, Score{false, 100});
	}
	auto summary = s.buildSummary();
	CHECK(summary.hasAnyReview, "summary built");
	CHECK(!summary.sides.empty(), "summary has side data");
	CHECK(!summary.story.turningPoints.empty(), "story lists turning point");
	s.analyseAs = BLACK;
	auto mp = s.mistakePuzzles();
	CHECK(mp.size() == 1, "mistake puzzle extracted for Black's blunder");

	// Cleanup temp files
	std::string rmCmd = "rm -rf " + tmpBase;
	int rc = std::system(rmCmd.c_str());
	(void)rc;

	if (fails) {
		std::fprintf(stderr, "Session tests: %d failure(s)\n", fails);
		return 1;
	}
	std::printf("test_session: all checks passed\n");
	return 0;
}

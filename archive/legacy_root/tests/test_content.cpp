// test_content: structural checks on built-in content (no engine needed).
#include "../quiz.hpp"
#include "../lessons.hpp"
#include "../progress.hpp"
using namespace ch;
int fails = 0;
#define CHECK(c, msg) do { if (!(c)) { std::cout << "FAIL: " << msg << "\n"; fails++; } } while (0)
int main() {
	// puzzles
	std::map<std::string,int> themes;
	for (auto &p : builtinPuzzles()) {
		Position pos; CHECK(pos.setFen(p.fen), "bad fen " + p.id);
		CHECK(!p.sol.empty(), "empty solution " + p.id);
		for (auto &t : p.themes) themes[t]++;
		PuzzleSession s; s.begin(p);
		size_t guard = 0;
		while (!s.solved && guard++ < 10) {
			Move m; bool ok = findLegal(s.pos, p.sol[s.step], m);
			CHECK(ok, "illegal solution move in " + p.id);
			if (!ok) break;
			auto r = s.submit(m);
			CHECK(r == PuzzleSession::Correct || r == PuzzleSession::Solved, "solution not accepted " + p.id);
		}
		CHECK(s.solved, "puzzle not solvable by its own solution " + p.id);
		auto ex = explainSolution(p);
		CHECK(!ex.empty(), "no explanation " + p.id);
		CHECK(!s.hint().empty(), "no hint " + p.id);
	}
	std::cout << "puzzles: " << builtinPuzzles().size() << "\n";
	for (auto &kv : themes) std::cout << "  " << kv.first << "=" << kv.second;
	std::cout << "\n";
	// wrong move on a puzzle
	{
		PuzzleSession s; s.begin(builtinPuzzles()[0]);
		Move m; bool found = false;
		for (auto &l : s.pos.legal()) if (l.uci() != s.p.sol[0]) { m = l; found = true; break; }
		auto r = s.submit(m);
		CHECK(found && (r == PuzzleSession::Wrong || r == PuzzleSession::Solved), "wrong move handling");
	}
	// quizzes
	{
		std::mt19937 rng(7);
		for (std::string kind : {"mixed", "concepts", "tactics"}) {
			auto qs = makeQuiz(kind, 30, 1, rng);
			CHECK(qs.size() >= 10, "quiz too short: " + kind);
			for (auto &q : qs) {
				CHECK(q.options.size() >= 2 && q.correct >= 0 && q.correct < (int)q.options.size(), "bad quiz options: " + q.prompt);
				std::set<std::string> u(q.options.begin(), q.options.end());
				CHECK(u.size() == q.options.size(), "duplicate quiz options: " + q.prompt);
				CHECK(!q.explain.empty(), "no explanation: " + q.prompt);
				if (!q.fen.empty()) { Position p; CHECK(p.setFen(q.fen), "bad quiz fen"); }
			}
		}
		std::cout << "concept bank: " << conceptBank().size() << " questions\n";
	}
	// lessons
	{
		std::set<std::string> ids;
		int pages = 0;
		for (auto &l : allLessons()) {
			CHECK(ids.insert(l.id).second, "duplicate lesson id " + l.id);
			CHECK(l.pages.size() >= 3, "lesson too short " + l.id);
			for (auto &pg : l.pages) {
				pages++;
				if (pg.kind == LPage::Text) {
					CHECK(!pg.body.empty(), "empty page " + l.id + "/" + pg.title);
					Position pos;
					std::string fen = pg.fen.empty() ? std::string("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1") : pg.fen;
					CHECK(pos.setFen(fen), "bad FEN in " + l.id + "/" + pg.title);
					if (pos.kingSq(WHITE) < 0 || pos.kingSq(BLACK) < 0) CHECK(false, "missing king " + l.id + "/" + pg.title);
					for (auto &u : pg.demo) { Move m; bool ok = findLegal(pos, u, m); CHECK(ok, "illegal demo move " + u + " in " + l.id + "/" + pg.title); if (!ok) break; pos = pos.after(m); }
					for (auto &a : pg.arrows) CHECK(a.size() == 4 && sqFromName(a.substr(0, 2)) >= 0 && sqFromName(a.substr(2, 2)) >= 0, "bad arrow " + a + " in " + l.id);
					for (auto &mk_ : pg.marks) CHECK(sqFromName(mk_) >= 0, "bad mark in " + l.id);
				} else if (pg.kind == LPage::Practice) {
					int n = 0;
					for (auto &p : builtinPuzzles()) if (p.hasTheme(pg.theme)) n++;
					CHECK(n >= pg.count, "not enough puzzles for theme " + pg.theme + " in " + l.id);
				} else CHECK(pg.theme == "concepts" || pg.theme == "positions" || pg.theme == "tactics", "bad quiz kind in " + l.id);
			}
		}
		std::cout << "lessons: " << allLessons().size() << " (" << pages << " pages)\n";
		// every theme's lesson id exists
		for (auto &t : themeTable()) CHECK(findLesson(t.lesson) != nullptr, std::string("theme lesson missing: ") + t.lesson);
		for (auto &g : glossary()) if (std::string(g.lesson).size()) CHECK(findLesson(g.lesson) != nullptr, std::string("glossary lesson missing: ") + g.lesson);
	}
	// progress round trip
	{
		Progress pr; pr.path = "/tmp/test_progress.txt";
		GameRecord g; g.userColor = 0; g.ts = 1; g.white = "A\tB"; g.black = "C"; g.result = "1-0"; g.opening = "Italian Game"; g.accuracy = 81.5; g.moves = 30; g.counts[7] = 2; g.themes["hung_piece"] = 2; g.accPhase[0] = 90;
		pr.recordGame(g); pr.recordGame(g);
		CHECK(pr.games.size() == 1, "duplicate game not merged");
		pr.recordPuzzle("p001", {"fork"}, true, 800, 0); pr.recordPuzzle("p002", {"pin"}, false, 900, 1); pr.recordLesson("b1-board"); pr.recordQuiz("mixed", 4, 5);
		CHECK(pr.save(), "save failed");
		Progress q; CHECK(q.load("/tmp/test_progress.txt"), "load failed");
		CHECK(q.games.size() == 1 && q.games[0].themes["hung_piece"] == 2 && q.puzzles.size() == 2 && q.lessonsDone.count("b1-board") && q.quizzes.size() == 1 && q.puzzleRating == pr.puzzleRating, "progress round-trip mismatch");
		for (int i = 0; i < 3; i++) { GameRecord h = g; h.moves = 31 + i; q.recordGame(h); }
		auto ws = q.weaknesses(); CHECK(!ws.empty() && ws[0].theme == "hung_piece", "weakness analysis");
		auto rec = q.recommendations(); CHECK(!rec.empty(), "recommendations");
		std::cout << "first recommendation: " << rec[0].title << "\n";
	}
	CHECK(updateRating(1000, 1000, true, 0) > 1000 && updateRating(1000, 1000, false, 0) < 1000, "rating update");
	std::cout << (fails ? "CONTENT TESTS FAILED\n" : "content tests ok\n");
	return fails != 0;
}

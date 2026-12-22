// chesscoach - a terminal chess coach that explains *why*, powered by Stockfish.
#include <unistd.h>

#include <cstdlib>
#include <fstream>
#include <map>
#include <set>
#include <iostream>
#include <sstream>

#include "ask.hpp"
#include "puzzles.hpp"
#include "quiz.hpp"
#include "progress.hpp"
#include "report.hpp"

using namespace ch;

struct Config {
	std::string enginePath, outPath, sideArg = "both";
	int depth = 16, ms = 0;      // analysis effort
	int elo = 1500;              // opponent strength (play mode)
	int oppMs = 400;             // opponent thinking time
	int threads = 2, hash = 128;
	bool all = false;
	bool humanWhite = true;
	bool coachOn = true;
	Level level = Level::Beginner;
};

static const char *VERSION = "2.0";

static void usage() {
	std::cout <<
	    "chesscoach " << VERSION << " - a chess coach that explains why, using Stockfish\n\n"
	    "USAGE\n"
	    "  chesscoach play    [--black] [--elo N] [--depth N]       play a game, get coached live\n"
	    "  chesscoach analyze game.pgn [--side white|black|both] [--out annotated.pgn] [--all]\n"
	    "  chesscoach pos \"<FEN>\"                                   explain a position\n"
	    "  chesscoach ask \"<question>\" [--fen \"<FEN>\"]              ask the coach (why was ... bad? what's the plan? what is a fork?)\n"
	    "  chesscoach puzzle [theme]                                  solve puzzles (fork, pin, mateIn1, backRank, ...)\n"
	    "  chesscoach lessons [id]                                    list the lessons / read one\n"
	    "  chesscoach progress                                        your accuracy, weaknesses and training plan\n\n"
	    "OPTIONS\n"
	    "  --engine PATH   Stockfish binary (default: $STOCKFISH, 'stockfish' in PATH, ~/Stockfish/src/stockfish)\n"
	    "  --depth N       analysis depth (default 16)        --time MS   analysis time per move instead of depth\n"
	    "  --threads N     engine threads (default 2)         --hash MB   engine hash (default 128)\n"
	    "  --all           comment on every move, not only the mistakes\n"
	    "  --level L       beginner | intermediate | advanced (how the coach explains; default beginner)\n"
	    "  --fen FEN       position for 'ask'      --side white|black  which side YOU played (analyze): your progress is tracked\n"
	    "  --no-color      plain output          --ascii   letters instead of unicode pieces\n";
}

static bool startEngine(Engine &e, const Config &c, std::string &err) {
	std::vector<std::string> cand;
	if (!c.enginePath.empty()) cand.push_back(c.enginePath);
	if (const char *s = getenv("STOCKFISH")) cand.push_back(s);
	cand.push_back("stockfish");
	cand.push_back("./stockfish");
	if (const char *h = getenv("HOME")) {
		cand.push_back(std::string(h) + "/Stockfish/src/stockfish");
		cand.push_back(std::string(h) + "/stockfish/src/stockfish");
	}
	std::string last;
	for (auto &p : cand) {
		if (e.start(p, last)) {
			e.option("Threads", std::to_string(c.threads));
			e.option("Hash", std::to_string(c.hash));
			e.ready();
			return true;
		}
	}
	err = "Could not start Stockfish. Build it (see README) and pass --engine /path/to/stockfish or set $STOCKFISH.\n  last error: " + last;
	return false;
}

static std::string progressBar(int i, int n) {
	int w = 30, f = n ? i * w / n : w;
	return "[" + std::string(f, '#') + std::string(w - f, '-') + "] " + std::to_string(i) + "/" + std::to_string(n);
}

// Review a whole game. Returns per-move reviews and the white win% curve.
static void reviewGameCli(Engine &e, const Game &g, const Config &c, std::vector<Review> &rv, std::vector<double> &wpWhite, bool quiet, int youSide) {
	size_t n = g.moves.size();
	std::vector<Position> ps{g.start};
	for (auto &m : g.moves) ps.push_back(ps.back().after(m));
	e.newGame();
	std::map<std::string, Analysis> cache;
	AnalyseFn an = [&](const Position &p, int d, int mpv) {
		std::string k = p.fen() + "#" + std::to_string(d) + "#" + std::to_string(mpv);
		auto it = cache.find(k);
		if (it != cache.end()) return it->second;
		return cache[k] = evalPosition(e, p, d, c.ms, mpv);
	};
	GameReview gr = ch::reviewGame(
	    ps, g.moves, an, c.depth, [&](size_t i) { return ps[i].stm == youSide ? Voice::youV(c.level) : Voice::side(ps[i].stm, c.level); },
	    [&](size_t i, size_t) { if (!quiet) std::cerr << "\r  analysing " << progressBar((int)i, (int)n) << std::flush; });
	if (!quiet) std::cerr << "\r" << std::string(60, ' ') << "\r";
	rv = gr.reviews;
	for (auto &s : gr.evalWhite) wpWhite.push_back(winPct(s));
}

static int sideFilter(const std::string &s) {
	if (s == "white" || s == "w") return WHITE;
	if (s == "black" || s == "b") return BLACK;
	return -1;
}

static void printReviewList(const std::vector<Review> &rv, const std::vector<double> &wp, int filter, bool verbose) {
	std::cout << "\n" << ui::bold("-------------------- MOVE BY MOVE --------------------") << "\n";
	for (auto &r : rv) {
		if (filter >= 0 && r.mover != filter) continue;
		(void)wp;
		printReview(r, verbose);
	}
}

// ------------------------------------------------------------- analyze
static int cmdAnalyze(const std::string &file, const Config &c) {
	std::string text;
	if (file == "-") {
		std::stringstream ss;
		ss << std::cin.rdbuf();
		text = ss.str();
	} else {
		std::ifstream f(file);
		if (!f) { std::cerr << "cannot open " << file << "\n"; return 1; }
		std::stringstream ss;
		ss << f.rdbuf();
		text = ss.str();
	}
	Game g;
	std::string err;
	if (!parsePgn(text, g, err)) { std::cerr << "PGN error: " << err << "\n"; return 1; }
	if (g.moves.empty()) { std::cerr << "no moves found in PGN\n"; return 1; }
	Engine e;
	if (!startEngine(e, c, err)) { std::cerr << err << "\n"; return 1; }
	std::cout << ui::dim("engine: " + e.name()) << "\n";
	std::vector<Review> rv;
	std::vector<double> wp;
	int filt = sideFilter(c.sideArg);
	reviewGameCli(e, g, c, rv, wp, false, filt);
	printReviewList(rv, wp, filt, c.all);
	printSummary(g, rv, wp, filt);
	if (filt >= 0) { // the player's own game: remember it and recommend training
		Progress pr;
		pr.load(Progress::defaultPath());
		pr.level = (int)c.level;
		std::string w = g.tags.count("White") ? g.tags.at("White") : "White", b = g.tags.count("Black") ? g.tags.at("Black") : "Black";
		pr.recordGame(makeGameRecord(rv, w, b, g.result, filt));
		pr.save();
		std::cout << ui::bold("Training recommendations") << "\n";
		for (auto &r : pr.recommendations()) std::cout << "  * " << r.title << " - " << r.detail << "\n";
		std::cout << "\n";
	}
	if (!c.outPath.empty()) {
		if (writeAnnotatedPgn(c.outPath, g, rv)) std::cout << "Annotated PGN written to " << c.outPath << "\n";
		else std::cerr << "could not write " << c.outPath << "\n";
	}
	return 0;
}

// ------------------------------------------------------------------ pos
static void explainPosition(Engine &e, const Position &P, const Config &c, const Voice &v) {
	Analysis a = evalPosition(e, P, c.depth, c.ms, 3);
	if (a.lines.empty() || a.lines[0].pv.empty()) {
		std::cout << "Game over: " << (P.inCheck() ? "checkmate" : "stalemate / no legal moves") << "\n";
		return;
	}
	Score s = a.lines[0].score;
	double wp = winPct(s);
	std::string me = colorName(P.stm), op = colorName(1 - P.stm);
	std::cout << ui::bold("Evaluation: ") << fmtEval(whitePov(s, P.stm)) << "  - " << evalWords(wp, me, op) << " (" << me << " to move)\n";
	std::cout << "Material: White " << material(P, WHITE) << " - Black " << material(P, BLACK) << "\n";
	for (int col = 0; col < 2; col++) {
		auto lp = loosePieces(P, col);
		if (!lp.empty()) {
			std::vector<std::string> n;
			for (int s2 : lp) n.push_back(pieceOn(P, s2));
			std::cout << ui::yellow("Loose pieces for " + colorName(col) + ": ") << joinAnd(n) << "\n";
		}
	}
	if (P.inCheck()) std::cout << ui::red(me + " is in check!") << "\n";
	std::cout << "\n" << ui::bold("Best moves:") << "\n";
	for (size_t i = 0; i < a.lines.size(); i++) {
		auto &l = a.lines[i];
		Move m;
		if (l.pv.empty() || !findLegal(P, l.pv[0], m)) continue;
		std::cout << " " << i + 1 << ". " << ui::green(P.san(m)) << "  " << ui::dim(fmtEval(whitePov(l.score, P.stm))) << "  " << pvLine(P, l.pv, 6) << "\n";
		auto d = describeMove(P, m);
		if (!d.empty()) std::cout << "      " << ui::dim("-> it " + joinAnd(d)) << "\n";
	}
	(void)v;
}

static int cmdPos(const std::string &fen, const Config &c) {
	Position P;
	if (!P.setFen(fen)) { std::cerr << "bad FEN\n"; return 1; }
	Engine e;
	std::string err;
	if (!startEngine(e, c, err)) { std::cerr << err << "\n"; return 1; }
	printBoard(P, P.stm == WHITE);
	explainPosition(e, P, c, Voice::side(P.stm, c.level));
	return 0;
}

// ----------------------------------------------------------------- play
static void helpPlay() {
	std::cout << "Enter moves like " << ui::bold("e4, Nf3, O-O, exd5") << " or " << ui::bold("e2e4") << ". Commands:\n"
	             "  hint      a nudge (type again for the best move + why)    eval     who is better and why\n"
	             "  explain   top engine moves with explanations              undo     take back your last move\n"
	             "  moves     list legal moves        board  redraw    flip   turn board    fen   show FEN\n"
	             "  coach on|off   live feedback      pgn [file]  save game    analyze   full review now\n"
	             "  resign    give up (then review)   help   quit\n";
}

static void saveGame(const Game &g, const std::string &path) {
	std::ofstream f(path);
	auto tg = g.tags;
	tg["Result"] = g.result;
	for (auto o : {"Event", "Site", "Date", "Round", "White", "Black", "Result"})
		f << "[" << o << " \"" << (tg.count(o) ? tg[o] : std::string("?")) << "\"]\n";
	f << "\n";
	Position p = g.start;
	std::string line;
	for (auto &m : g.moves) {
		std::string t;
		if (p.stm == WHITE) t += std::to_string(p.full) + ". ";
		t += p.san(m) + " ";
		p = p.after(m);
		if (line.size() + t.size() > 80) { f << line << "\n"; line.clear(); }
		line += t;
	}
	f << line << g.result << "\n";
}

static int cmdPlay(Config c) {
	Engine coach, opp;
	std::string err;
	if (!startEngine(coach, c, err) || !startEngine(opp, c, err)) { std::cerr << err << "\n"; return 1; }
	opp.option("Threads", "1");
	if (c.elo >= 1320) {
		opp.option("UCI_LimitStrength", "true");
		opp.option("UCI_Elo", std::to_string(std::min(3190, c.elo)));
	} else {
		int lvl = std::max(0, std::min(20, (c.elo - 600) / 40));
		opp.option("Skill Level", std::to_string(lvl));
	}
	opp.ready();
	std::cout << ui::bold("chesscoach") << " - you play " << (c.humanWhite ? "White" : "Black") << " against ~" << c.elo
	          << " Elo Stockfish. Type 'help' for commands.\n";
	std::cout << ui::dim("coach engine: " + coach.name()) << "\n";

	Game g;
	g.tags["Event"] = "Practice game vs Stockfish";
	g.tags["White"] = c.humanWhite ? "You" : "Stockfish";
	g.tags["Black"] = c.humanWhite ? "Stockfish" : "You";
	Position pos = g.start;
	bool flip = !c.humanWhite;
	int me = c.humanWhite ? WHITE : BLACK;
	int hintLevel = 0;
	Analysis cur;      // analysis of current position (lazily computed)
	bool haveCur = false;
	std::string line;
	bool over = false, resigned = false;

	auto redraw = [&]() { printBoard(pos, !flip, g.moves.empty() ? Move{} : g.moves.back()); };
	auto getCur = [&](int mpv) -> Analysis & {
		if (!haveCur || (int)cur.lines.size() < mpv) {
			std::cout << ui::dim("  thinking...") << std::flush;
			cur = evalPosition(coach, pos, c.depth, c.ms, mpv);
			std::cout << "\r" << std::string(20, ' ') << "\r";
			haveCur = true;
		}
		return cur;
	};
	redraw();

	while (!over) {
		Status st = pos.status();
		if (st != Status::Ongoing) {
			over = true;
			if (st == Status::Checkmate) {
				g.result = pos.stm == WHITE ? "0-1" : "1-0";
				std::cout << ui::bold("Checkmate! ") << colorName(1 - pos.stm) << " wins.\n";
			} else {
				g.result = "1/2-1/2";
				std::cout << ui::bold("Draw ") << "(" << (st == Status::Stalemate ? "stalemate" : st == Status::FiftyMove ? "50-move rule" : "insufficient material") << ").\n";
			}
			break;
		}
		if (pos.stm != me) {
			std::cout << ui::dim("  Stockfish is thinking...") << std::flush;
			Analysis a = opp.analyse(pos.fen(), c.depth, c.oppMs, 1);
			std::cout << "\r" << std::string(40, ' ') << "\r";
			Move m;
			if (!findLegal(pos, a.best, m)) { std::cerr << "engine returned a bad move\n"; break; }
			std::string s = pos.san(m);
			std::string num = std::to_string(pos.full) + (pos.stm == WHITE ? ". " : "... ");
			pos = pos.after(m);
			g.moves.push_back(m);
			haveCur = false;
			hintLevel = 0;
			redraw();
			std::cout << " Stockfish plays " << ui::bold(num + s) << "\n";
			if (pos.inCheck()) std::cout << ui::red(" Check!") << "\n";
			continue;
		}
		std::cout << (pos.inCheck() ? ui::red("[check] ") : "") << ui::bold(colorName(pos.stm) + " to move") << " > " << std::flush;
		if (!std::getline(std::cin, line)) break;
		std::istringstream ls(line);
		std::string cmd, arg;
		ls >> cmd >> arg;
		if (cmd.empty()) continue;
		std::string lc = cmd;
		for (auto &ch : lc) ch = (char)std::tolower((unsigned char)ch);
		if (lc == "quit" || lc == "exit" || lc == "q") return 0;
		if (lc == "help" || lc == "?") { helpPlay(); continue; }
		if (lc == "board") { redraw(); continue; }
		if (lc == "flip") { flip = !flip; redraw(); continue; }
		if (lc == "fen") { std::cout << pos.fen() << "\n"; continue; }
		if (lc == "moves") {
			std::vector<std::string> v;
			for (auto &m : pos.legal()) v.push_back(pos.san(m));
			std::sort(v.begin(), v.end());
			for (auto &s : v) std::cout << s << " ";
			std::cout << "\n";
			continue;
		}
		if (lc == "coach") { c.coachOn = (arg != "off"); std::cout << "live coaching " << (c.coachOn ? "on" : "off") << "\n"; continue; }
		if (lc == "pgn") { std::string p = arg.empty() ? "game.pgn" : arg; saveGame(g, p); std::cout << "saved " << p << "\n"; continue; }
		if (lc == "resign") { over = true; resigned = true; g.result = me == WHITE ? "0-1" : "1-0"; break; }
		if (lc == "analyze") {
			std::vector<Review> rv;
			std::vector<double> wp;
			reviewGameCli(coach, g, c, rv, wp, false, me);
			printReviewList(rv, wp, me, true);
			printSummary(g, rv, wp, me);
			continue;
		}
		if (lc == "undo") {
			if (g.moves.empty()) { std::cout << "nothing to undo\n"; continue; }
			do { g.moves.pop_back(); } while (!g.moves.empty() && ((g.moves.size() % 2 == 0) != (me == WHITE)));
			pos = g.start;
			for (auto &m : g.moves) pos = pos.after(m);
			haveCur = false;
			hintLevel = 0;
			redraw();
			continue;
		}
		if (lc == "eval") {
			Analysis &a = getCur(1);
			Score s = a.lines[0].score;
			double wp = winPct(s);
			std::cout << " Eval " << fmtEval(whitePov(s, pos.stm)) << " - " << evalWords(wp, colorName(pos.stm), colorName(1 - pos.stm)) << ".\n";
			std::cout << " Material: White " << material(pos, WHITE) << ", Black " << material(pos, BLACK) << ".\n";
			for (int col = 0; col < 2; col++) {
				auto lp = loosePieces(pos, col);
				if (lp.empty()) continue;
				std::vector<std::string> n;
				for (int s2 : lp) n.push_back(pieceOn(pos, s2));
				std::cout << " " << (col == me ? "Your" : "Opponent's") << " pieces under pressure: " << joinAnd(n) << "\n";
			}
			continue;
		}
		if (lc == "hint") {
			Analysis &a = getCur(1);
			Move b;
			if (a.lines.empty() || a.lines[0].pv.empty() || !findLegal(pos, a.lines[0].pv[0], b)) { std::cout << "no hint available\n"; continue; }
			if (hintLevel == 0) {
				std::cout << " Hint: look at your " << pieceName(typeOf(pos.b[b.from])) << ". Type 'hint' again for the move.\n";
				hintLevel = 1;
			} else {
				std::cout << " Best move: " << ui::green(pos.san(b)) << " (" << fmtEval(whitePov(a.lines[0].score, pos.stm)) << ")\n";
				auto d = describeMove(pos, b);
				if (!d.empty()) std::cout << "   Why: it " << joinAnd(d) << ".\n";
				std::cout << "   Line: " << pvLine(pos, a.lines[0].pv, 6) << "\n";
			}
			continue;
		}
		if (lc == "explain") {
			Analysis &a = getCur(3);
			explainPosition(coach, pos, c, Voice::youV(c.level));
			(void)a;
			continue;
		}

		// otherwise: a move
		Move m;
		if (!pos.parseSan(cmd, m) && !findLegal(pos, cmd, m)) {
			std::cout << " Not a legal move here. Type 'moves' to list them.\n";
			continue;
		}
		Position before = pos;
		std::string num = std::to_string(pos.full) + (pos.stm == WHITE ? ". " : "... ");
		std::string played = before.san(m);
		pos = pos.after(m);
		g.moves.push_back(m);
		hintLevel = 0;
		if (c.coachOn) {
			std::cout << ui::dim("  coach is looking at your move...") << std::flush;
			AnalyseFn an = [&](const Position &p, int d, int mpv) { return evalPosition(coach, p, d, c.ms, mpv); };
			ReviewCtx rctx;
			if (!g.moves.empty() && g.moves.size() >= 2) { rctx.hasPrev = true; rctx.prev = g.moves[g.moves.size() - 2]; Position bb = g.start; for (size_t k = 0; k + 2 < g.moves.size(); k++) bb = bb.after(g.moves[k]); rctx.prevWasCapture = capturedType(bb, rctx.prev) != 0; }
			Review r = reviewOne(before, m, an, c.depth, Voice::youV(c.level), rctx);
			std::cout << "\r" << std::string(50, ' ') << "\r";
			redraw();
			std::cout << " " << ui::bold(num + played + clsSymbol(r.cls)) << "  " << clsColor(r.cls) << ui::dim("  eval " + fmtEval(whitePov(r.sPlayed, r.mover))) << "\n";
			if (!r.isBest && r.drop >= 2 && !r.bestSan.empty()) std::cout << "   Better was " << ui::green(r.bestSan) << ui::dim("  " + fmtEval(whitePov(r.sBest, r.mover))) << "\n";
			if (!r.summary.empty()) std::cout << "   " << r.summary << "\n";
			if (!r.special.empty()) std::cout << "   " << ui::cyan(r.special) << "\n";
			for (auto &l : r.lines) std::cout << "   " << ui::dim("|") << " " << l << "\n";
			if (!r.think.empty() && isBadCls(r.cls)) std::cout << "   " << ui::magenta("Ask yourself: ") << r.think << "\n";
		} else redraw();
		haveCur = false;
	}

	if (over || resigned) {
		if (resigned) std::cout << "You resigned.\n";
		if (g.moves.size() >= 2) {
			std::cout << "Run the full game review? [Y/n] " << std::flush;
			std::string ans;
			std::getline(std::cin, ans);
			if (ans.empty() || ans[0] == 'y' || ans[0] == 'Y') {
				std::vector<Review> rv;
				std::vector<double> wp;
				reviewGameCli(coach, g, c, rv, wp, false, me);
				printReviewList(rv, wp, me, c.all);
				printSummary(g, rv, wp, me);
			}
		}
		saveGame(g, "last_game.pgn");
		std::cout << ui::dim("Game saved to last_game.pgn (analyse again with: chesscoach analyze last_game.pgn --out annotated.pgn)") << "\n";
	}
	return 0;
}

// ------------------------------------------------- ask / puzzle / lessons / progress
static std::string htmlToText(std::string h) {
	auto repAll = [&](const std::string &a, const std::string &b) { size_t p = 0; while ((p = h.find(a, p)) != std::string::npos) { h.replace(p, a.size(), b); p += b.size(); } };
	repAll("<li>", "\n  * "); repAll("</p>", "\n"); repAll("<p>", "\n"); repAll("<br>", "\n"); repAll("</ul>", "\n"); repAll("</ol>", "\n"); repAll("<ul>", ""); repAll("<ol>", "");
	std::string o;
	bool tag = false;
	for (char ch : h) { if (ch == '<') tag = true; else if (ch == '>') tag = false; else if (!tag) o += ch; }
	h = o;
	repAll("&lt;", "<"); repAll("&gt;", ">"); repAll("&amp;", "&"); repAll("\n\n\n", "\n\n");
	while (!h.empty() && h.front() == '\n') h.erase(h.begin());
	return h;
}

static int cmdAsk(const std::string &question, const std::string &fen, const Config &c) {
	Position P;
	if (!fen.empty() && !P.setFen(fen)) { std::cerr << "bad FEN\n"; return 1; }
	AskParse q = parseQuestion(question, P);
	AskCtx ctx;
	ctx.pos = P;
	ctx.lvl = c.level;
	Progress pr;
	pr.load(Progress::defaultPath());
	ctx.progress = &pr;
	if (q.intent == Intent::Unknown) { std::cout << htmlToText(unknownHtml()) << "\n"; return 0; }
	if (!q.needsEngine()) { std::cout << htmlToText(answerStatic(q, ctx).html) << "\n"; return 0; }
	Engine e;
	std::string err;
	if (!startEngine(e, c, err)) { std::cerr << err << "\n"; return 1; }
	auto an = [&](const Position &p, int mpv) { return evalPosition(e, p, c.depth, c.ms, mpv); };
	if (P.legal().empty()) { std::cout << "The game is over in this position.\n"; return 0; }
	AskAnswer a;
	switch (q.intent) {
	case Intent::BestMove: a = answerBest(P, an(P, 3), c.level); break;
	case Intent::Evaluate: a = answerEvaluate(P, an(P, 3), c.level); break;
	case Intent::Plan: a = answerPlan(P, an(P, 3), c.level); break;
	case Intent::Candidate:
	case Intent::WhyMove:
	case Intent::Alternatives:
		if (q.hasMove) { Review r = reviewMove(P, q.move, an(P, 3), an(P.after(q.move), 3), Voice::youV(c.level)); a.html = reviewHtml(r, c.level); }
		else a = answerBest(P, an(P, 3), c.level);
		break;
	default: a.html = unknownHtml();
	}
	std::cout << htmlToText(a.html) << "\n";
	return 0;
}

static int cmdLessons(const std::string &id) {
	if (id.empty()) {
		const char *names[] = {"BEGINNER", "INTERMEDIATE", "ADVANCED"};
		Progress pr;
		pr.load(Progress::defaultPath());
		for (int lv = 0; lv < 3; lv++) {
			std::cout << ui::bold(names[lv]) << "\n";
			for (auto &l : allLessons()) if (l.level == lv) std::cout << "  " << (pr.lessonsDone.count(l.id) ? "[x] " : "[ ] ") << l.id << "  " << l.title << "\n";
		}
		std::cout << "\nRead one with: chesscoach lessons <id>\n";
		return 0;
	}
	const Lesson *l = findLesson(id);
	if (!l) { std::cerr << "unknown lesson '" << id << "' (see: chesscoach lessons)\n"; return 1; }
	std::cout << ui::bold(l->title) << " - " << l->blurb << "\n";
	for (auto &p : l->pages) {
		std::cout << "\n" << ui::cyan("== " + p.title + " ==") << "\n";
		if (p.kind == LPage::Text) {
			std::cout << htmlToText(p.body) << "\n";
			if (!p.fen.empty()) { Position pos; if (pos.setFen(p.fen)) printBoard(pos, true); }
		} else if (p.kind == LPage::Practice) std::cout << "Practice: chesscoach puzzle " << p.theme << "   (" << p.count << " puzzles)\n";
		else std::cout << "Quiz: use the GUI (Quiz tab) for the interactive version.\n";
	}
	Progress pr;
	pr.load(Progress::defaultPath());
	pr.recordLesson(id);
	pr.save();
	return 0;
}

static int cmdProgress() {
	Progress pr;
	if (!pr.load(Progress::defaultPath()) || (pr.games.empty() && pr.puzzles.empty() && pr.lessonsDone.empty())) { std::cout << "No progress recorded yet. Review a game with --side, solve puzzles, or read a lesson.\n"; return 0; }
	std::cout << ui::bold("PROGRESS") << "\n";
	std::cout << " Games reviewed: " << pr.games.size() << "   puzzle rating " << pr.puzzleRating << "   puzzles solved " << pr.puzzles.size() << "   lessons " << pr.lessonsDone.size() << "/" << allLessons().size() << "\n";
	double a5 = pr.avgAccuracy(5);
	if (a5 >= 0) std::cout << " Accuracy over your last 5 games: " << (int)a5 << "%\n";
	auto ws = pr.weaknesses();
	if (!ws.empty()) { std::cout << ui::bold(" Recurring weaknesses") << "\n"; for (size_t i = 0; i < ws.size() && i < 5; i++) { auto *t = themeInfo(ws[i].theme); std::cout << "  * " << (t ? t->title : ws[i].theme) << " (" << ws[i].count << "x)\n"; } }
	std::cout << ui::bold(" Recommended training") << "\n";
	for (auto &r : pr.recommendations()) std::cout << "  * " << r.title << " - " << r.detail << "\n";
	return 0;
}

static int cmdPuzzle(const std::string &theme, const Config &c) {
	Progress pr;
	pr.load(Progress::defaultPath());
	std::mt19937 rng(std::random_device{}());
	Engine eng;
	bool engOk = false, engTried = false;
	std::string err;
	std::cout << ui::bold("Puzzle trainer") << " - type a move (e.g. Nf3), 'hint', 'solution', 'skip' or 'quit'.  Rating " << pr.puzzleRating << "\n";
	while (true) {
		std::set<std::string> solved;
		std::map<std::string, int> fails;
		for (auto &kv : pr.puzzles) { if (kv.second.solved) solved.insert(kv.first); fails[kv.first] = kv.second.fails; }
		const Puzzle *p = pickPuzzle(theme.empty() ? "any" : theme, pr.puzzleRating, solved, fails, rng);
		if (!p) { std::cout << "No puzzles for theme '" << theme << "'.\n"; return 1; }
		PuzzleSession s;
		s.begin(*p);
		printBoard(s.pos, s.userColor() == WHITE);
		std::cout << " " << (s.userColor() == WHITE ? "White" : "Black") << " to move - find the best move.  (difficulty " << p->rating << ")\n";
		bool finished = false, quit = false;
		while (!finished) {
			std::cout << "> " << std::flush;
			std::string line;
			if (!std::getline(std::cin, line)) { quit = true; break; }
			if (line == "quit" || line == "q") { quit = true; break; }
			if (line == "hint") { std::cout << "  hint: " << s.hint() << "\n"; continue; }
			if (line == "skip") { finished = true; pr.recordPuzzle(p->id, p->themes, false, p->rating, s.hints); break; }
			if (line == "solution") {
				std::cout << ui::yellow("Solution:") << "\n";
				for (auto &l : explainSolution(*p)) std::cout << "  " << l << "\n";
				pr.recordPuzzle(p->id, p->themes, false, p->rating, s.hints);
				finished = true;
				break;
			}
			Move m;
			if (!s.pos.parseSan(line, m) && !findLegal(s.pos, line, m)) { std::cout << "  not a legal move here - try again\n"; continue; }
			Position before = s.pos;
			auto r = s.submit(m);
			if (r == PuzzleSession::NeedCheck && !engTried) { engTried = true; engOk = startEngine(eng, c, err); }
			if (r == PuzzleSession::NeedCheck && engOk) {
				double wb = winPct(evalPosition(eng, before, 12, 0, 1).lines[0].score);
				Position A = before.after(m);
				double wp = A.legal().empty() ? (A.inCheck() ? 100 : 50) : winPct(evalPosition(eng, A, 12, 0, 1).lines[0].score.neg());
				if (wb - wp <= 4) { s.accept(m); r = s.solved ? PuzzleSession::Solved : PuzzleSession::Correct; }
			}
			if (r == PuzzleSession::Wrong || r == PuzzleSession::NeedCheck) { std::cout << ui::red("  Not that one") << " - think about checks, captures and threats.\n"; continue; }
			std::cout << ui::green("  Correct!") << "\n";
			if (s.hasReply) std::cout << "  Opponent replies " << ui::dim(s.lastReply.uci()) << "\n";
			if (s.solved) {
				finished = true;
				std::cout << ui::bold("Solved!") << (s.wrongs ? " (with some wrong tries)" : "") << "\n";
				for (auto &l : explainSolution(*p)) std::cout << "  " << l << "\n";
				pr.recordPuzzle(p->id, p->themes, s.wrongs == 0, p->rating, s.hints);
			} else printBoard(s.pos, s.userColor() == WHITE);
		}
		pr.save();
		if (quit) break;
		std::cout << "\nRating " << pr.puzzleRating << "  streak " << pr.streak << "   - next puzzle...\n";
	}
	pr.save();
	return 0;
}

int main(int argc, char **argv) {
	Config c;
	std::vector<std::string> pos;
	std::string askFen;
	for (int i = 1; i < argc; i++) {
		std::string a = argv[i];
		auto next = [&]() -> std::string { return i + 1 < argc ? argv[++i] : ""; };
		if (a == "--engine") c.enginePath = next();
		else if (a == "--depth") c.depth = std::max(1, atoi(next().c_str()));
		else if (a == "--time") c.ms = std::max(0, atoi(next().c_str()));
		else if (a == "--threads") c.threads = std::max(1, atoi(next().c_str()));
		else if (a == "--hash") c.hash = std::max(1, atoi(next().c_str()));
		else if (a == "--elo") c.elo = atoi(next().c_str());
		else if (a == "--out") c.outPath = next();
		else if (a == "--side") c.sideArg = next();
		else if (a == "--all") c.all = true;
		else if (a == "--black") c.humanWhite = false;
		else if (a == "--white") c.humanWhite = true;
		else if (a == "--fen") askFen = next();
		else if (a == "--level") { std::string l = lower(next()); c.level = l[0] == 'a' ? Level::Advanced : (l[0] == 'i' ? Level::Intermediate : Level::Beginner); }
		else if (a == "--no-color") ui::color = false;
		else if (a == "--ascii") ui::ascii = true;
		else if (a == "-h" || a == "--help") { usage(); return 0; }
		else pos.push_back(a);
	}
	if (!isatty(1)) ui::color = false;
	if (pos.empty()) { usage(); return 1; }
	try {
		if (pos[0] == "play") {
			if (c.depth == 16) c.depth = 14;
			return cmdPlay(c);
		}
		if (pos[0] == "analyze" || pos[0] == "analyse") {
			if (pos.size() < 2) { std::cerr << "usage: chesscoach analyze game.pgn\n"; return 1; }
			return cmdAnalyze(pos[1], c);
		}
		if (pos[0] == "ask") {
			std::string q;
			for (size_t i = 1; i < pos.size(); i++) q += (i > 1 ? " " : "") + pos[i];
			return cmdAsk(q, askFen, c);
		}
		if (pos[0] == "puzzle" || pos[0] == "puzzles") return cmdPuzzle(pos.size() > 1 ? pos[1] : "", c);
		if (pos[0] == "lessons" || pos[0] == "lesson") return cmdLessons(pos.size() > 1 ? pos[1] : "");
		if (pos[0] == "progress") return cmdProgress();
		if (pos[0] == "pos") {
			std::string fen;
			for (size_t i = 1; i < pos.size(); i++) fen += (i > 1 ? " " : "") + pos[i];
			if (fen.empty() || fen == "start") fen = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";
			return cmdPos(fen, c);
		}
	} catch (const std::exception &ex) {
		std::cerr << "error: " << ex.what() << "\n";
		return 1;
	}
	usage();
	return 1;
}

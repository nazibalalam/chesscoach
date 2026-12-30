// ask_static.hpp - Ask response structs, tactical/plan scans, and engine-free answers.
#pragma once
#include "ask_parser.hpp"

namespace ch {

// ---------------------------------------------------------------- helpers: plans, scans
inline std::string sqList(const std::vector<std::string> &v) { return joinAnd(v); }

inline std::vector<std::string> planIdeas(const Position &p, int side, Level lvl) {
	std::vector<std::string> out;
	int opp = 1 - side, backR = side == WHITE ? 0 : 7;
	Feat f = features(p, side), fo = features(p, opp);
	// development
	std::vector<std::string> undev;
	for (int fl = 0; fl < 8; fl++) {
		int pc = p.b[mk(fl, backR)];
		if (pc && colorOf(pc) == side && (typeOf(pc) == KNIGHT || typeOf(pc) == BISHOP)) undev.push_back(std::string("the ") + pieceName(typeOf(pc)) + " on " + sqName(mk(fl, backR)));
	}
	bool canCastle = (p.castle & (side == WHITE ? 3 : 12)) != 0;
	if (!undev.empty() && p.full <= 15) out.push_back("Finish development: bring out " + sqList(undev) + ".");
	if (!f.castled && canCastle && p.full <= 20) out.push_back("Castle to protect the king and activate a rook.");
	// open files
	std::vector<std::string> openF, semiF;
	for (int fl = 0; fl < 8; fl++) {
		bool mine = pawnOnFile(p, fl, side), theirs = pawnOnFile(p, fl, opp);
		if (!mine && !theirs) openF.push_back(std::string(1, char('a' + fl)) + "-file");
		else if (!mine && theirs) semiF.push_back(std::string(1, char('a' + fl)) + "-file");
	}
	if (!openF.empty() && nonPawnMaterial(p) > 12) out.push_back("Put a rook on the open " + sqList(openF) + ": rooks belong on open lines.");
	else if (!semiF.empty() && nonPawnMaterial(p) > 12) out.push_back("Use the semi-open " + sqList(semiF) + " to pressure the enemy pawns.");
	// target pawns
	std::vector<std::string> iso;
	for (int s = 0; s < 64; s++) {
		if (p.b[s] != (opp == WHITE ? PAWN : -PAWN)) continue;
		int fl = fileOf(s);
		bool left = fl > 0 && pawnOnFile(p, fl - 1, opp), right = fl < 7 && pawnOnFile(p, fl + 1, opp);
		if (!left && !right) iso.push_back(sqName(s));
	}
	if (!iso.empty()) out.push_back("Target the isolated pawn on " + sqList(iso) + " - it can't be protected by other pawns.");
	// passed pawns
	std::vector<std::string> mine, theirs;
	for (int s = 0; s < 64; s++) {
		if (p.b[s] == (side == WHITE ? PAWN : -PAWN) && passedPawn(p, s, side)) mine.push_back(sqName(s));
		if (p.b[s] == (opp == WHITE ? PAWN : -PAWN) && passedPawn(p, s, opp)) theirs.push_back(sqName(s));
	}
	if (!mine.empty()) out.push_back("You have a passed pawn on " + sqList(mine) + ": support it with your king and pieces and push it.");
	if (!theirs.empty()) out.push_back("Watch the enemy passed pawn on " + sqList(theirs) + ": blockade it with a knight or king.");
	// enemy king in the centre
	if (!fo.castled && (p.castle & (opp == WHITE ? 3 : 12)) && !openF.empty() && p.full > 4) out.push_back("The enemy king has not castled: open the centre while it is exposed.");
	if (nonPawnMaterial(p) <= 20) out.push_back("It is an endgame: activate your king - it is a fighting piece now.");
	auto lp = loosePieces(p, side);
	for (int s : lp) { out.insert(out.begin(), "Your " + pieceOn(p, s) + " can be won - fix that first."); break; }
	if (f.pair && !fo.pair) out.push_back("You have the bishop pair: open the position to make it count.");
	if (lvl == Level::Advanced && f.mobility < fo.mobility - 6) out.push_back("Your pieces are less active (" + std::to_string(f.mobility) + " moves vs " + std::to_string(fo.mobility) + "): improve your worst piece.");
	if (out.empty()) out.push_back("No pressing issue: improve your worst-placed piece and keep the structure healthy.");
	if (out.size() > 4) out.resize(4);
	return out;
}

struct TacticalScan {
	std::vector<std::string> mine, theirs, loose, pins, forks, checks, mates;
};
inline TacticalScan tacticalScan(const Position &p) {
	TacticalScan s;
	int me = p.stm, opp = 1 - me;
	for (int sq : loosePieces(p, me)) s.loose.push_back("Your " + pieceOn(p, sq) + " is attacked and cannot be defended enough.");
	for (int sq : loosePieces(p, opp)) s.mine.push_back("The enemy " + pieceOn(p, sq) + " can be won.");
	for (auto &t : threatsAgainst(p, me)) s.theirs.push_back(cap(t.text) + ".");
	for (auto &x : findPins(p, opp)) if (x.absolute || pieceValue(typeOf(p.b[x.pinned])) >= 3) s.pins.push_back("Your " + pieceOn(p, x.pinned) + " is " + (x.absolute ? "pinned to your king." : "pinned to the " + pieceOn(p, x.behind) + "."));
	for (auto &x : findPins(p, me)) if (x.absolute || pieceValue(typeOf(p.b[x.pinned])) >= 3) s.pins.push_back("The enemy " + pieceOn(p, x.pinned) + " is " + (x.absolute ? "pinned to its king." : "pinned to the " + pieceOn(p, x.behind) + "."));
	for (auto &m : p.legal()) {
		Position A = p.after(m);
		if (A.inCheck() && A.legal().empty()) { s.mates.push_back("Checkmate in one: " + p.san(m) + "!"); continue; }
		auto d = describeMove(p, m);
		for (auto &x : d) if (x.rfind("forks", 0) == 0) { s.forks.push_back(p.san(m) + " " + x + "."); break; }
		if (A.inCheck() && s.checks.size() < 4) s.checks.push_back(p.san(m));
	}
	if (s.forks.size() > 3) s.forks.resize(3);
	return s;
}
inline std::string bullets(const std::vector<std::string> &v) {
	std::string h = "<ul>";
	for (auto &s : v) h += "<li>" + s + "</li>";
	return h + "</ul>";
}
inline std::string tacticalScanHtml(const Position &p) {
	auto s = tacticalScan(p);
	std::string side = p.stm == WHITE ? "White" : "Black";
	std::string h = "<b>Tactical scan - " + side + " to move</b>";
	bool any = false;
	auto sec = [&](const char *title, const std::vector<std::string> &v) { if (v.empty()) return; any = true; h += std::string("<p><b>") + title + "</b></p>" + bullets(v); };
	sec("Checkmate", s.mates);
	sec("Danger for you", s.theirs);
	sec("Your loose pieces", s.loose);
	sec("Pieces you can win", s.mine);
	sec("Forks available", s.forks);
	sec("Pins on the board", s.pins);
	if (!s.checks.empty()) { any = true; h += "<p><b>Checks you have:</b> " + joinAnd(s.checks) + ". (Always look at checks, captures and threats first.)</p>"; }
	if (!any) h += "<p>Nothing is hanging and there are no forks, pins or immediate threats for either side. Look for a plan instead (ask: <i>what's the plan?</i>).</p>";
	return h;
}
inline std::string threatsHtml(const Position &p) {
	int me = p.stm;
	std::string h;
	if (p.inCheck()) return "<b>You are in check</b> - that is the opponent's threat. Answer it by moving the king, blocking, or capturing the checker.";
	auto th = threatsAgainst(p, me, 4);
	std::string opp = me == WHITE ? "Black" : "White";
	if (th.empty()) {
		h = "<b>What is the opponent threatening?</b><p>Nothing immediate: " + opp + " has no checkmate, no capture that wins material and no safe fork next move. You are free to carry out your own plan - but still run the blunder check before you move.</p>";
	} else {
		h = "<b>What " + opp + " is threatening</b>";
		std::vector<std::string> v;
		for (auto &t : th) v.push_back(cap(t.text) + ".");
		h += bullets(v) + "<p>Respond by moving the attacked piece, protecting it, blocking, or counter-attacking with something bigger.</p>";
	}
	return h;
}

// ---------------------------------------------------------------- static answers
struct AskCtx {
	Position pos;
	Level lvl = Level::Intermediate;
	const Progress *progress = nullptr;
	std::string lastOpening;
};
struct AskSection {
	std::string heading;
	std::vector<std::string> items;
};
struct AskAltLine {
	int rank = 0;
	bool isPlayed = false;
	std::string san, eval, idea, line, previewFen;
	std::vector<std::string> pvUcis;
};
struct AskAnswer {
	std::string html;
	std::string action, arg; // "lesson", "puzzles", "quiz", "review": the UI may offer a button
	std::vector<std::string> arrows; // UCI moves to draw on the board
	std::string showFen;
	// Structured card fields for mobile UI
	std::string title;
	std::string badgeColor;
	std::string evalTag;
	std::string evalBefore, evalAfter;
	std::string evalBeforePlain, evalAfterPlain;
	int wpBefore = -1, wpAfter = -1;
	std::string summary;
	std::vector<AskSection> sections;
	std::vector<AskAltLine> alts;
	std::vector<PvStep> steps;
	std::string previewFen;
	std::vector<std::string> previewUcis;
	std::vector<std::string> followUps;
};

inline std::string stripHtmlTags(const std::string &s) {
	std::string out;
	out.reserve(s.size());
	bool inTag = false;
	for (size_t i = 0; i < s.size(); i++) {
		char c = s[i];
		if (c == '<') {
			inTag = true;
			continue;
		}
		if (c == '>') {
			inTag = false;
			if (!out.empty() && out.back() != ' ' && out.back() != '\n') out.push_back(' ');
			continue;
		}
		if (!inTag) out.push_back(c);
	}
	return out;
}

inline std::string helpHtml() {
	return "<b>Stockfish Chess Coach</b>"
	       "<p>Every evaluation, threat check, move recommendation, and variation is calculated directly by Stockfish.</p>"
	       "<ul>"
	       "<li><i>Why was my last move a mistake?</i> / <i>Why was Nf3 good?</i></li>"
	       "<li><i>What should I play here?</i> / <i>What else can I play?</i></li>"
	       "<li><i>Is Bxf7+ a good move?</i> (Stockfish evaluates the exact move)</li>"
	       "<li><i>What is my opponent threatening?</i> (Stockfish null-move threat search)</li>"
	       "<li><i>Any tactics here?</i> / <i>Who is better?</i> / <i>What's the plan?</i></li>"
	       "<li><i>What opening is this?</i> (opening book + Stockfish eval)</li>"
	       "<li><i>What is a fork?</i> / <i>Teach me about pins</i> / <i>Give me a puzzle</i></li>"
	       "<li><i>What should I work on?</i> (uses your Stockfish-reviewed games)</li></ul>";
}

inline AskAnswer answerStatic(const AskParse &q, const AskCtx &c) {
	AskAnswer a;
	switch (q.intent) {
	case Intent::Help:
		a.title = "Stockfish Coach Q&A";
		a.evalTag = "Stockfish";
		a.summary = "Every position answer, threat check, move suggestion, and variation is calculated directly by Stockfish.";
		a.sections.push_back({"Try asking", {
		    "Why was my last move an inaccuracy or mistake?",
		    "What should I play here? / Other options?",
		    "Is Nf3 a good move? (Stockfish evaluates it live)",
		    "What is my opponent threatening? / Any tactics here?",
		    "Who is better? / Best plan here?",
		    "What opening is this? / What should I work on?",
		}});
		a.followUps = {"What should I play here?", "What's the threat?", "Best plan here?", "Who is better?"};
		a.html = helpHtml();
		break;
	case Intent::Define: {
		const Term *t = findTerm(q.term);
		if (t) {
			a.title = t->title;
			a.summary = t->text;
			a.html = "<b>" + std::string(t->title) + "</b><p>" + t->text + "</p>";
			if (std::string(t->lesson).size()) {
				a.action = "lesson";
				a.arg = t->lesson;
				auto *l = findLesson(t->lesson);
				if (l) {
					a.sections.push_back({"Recommended lesson", {l->title}});
					a.html += "<p>Lesson: <i>" + l->title + "</i></p>";
				}
			}
			a.followUps = {"Any tactics here?", "Best plan here?", "Give me a puzzle"};
		}
		break;
	}
	case Intent::Concept:
		for (auto &cc : conceptAnswers()) {
			if (q.conceptKey == cc.key) {
				a.html = cc.html;
				a.title = "Coaching concept";
				a.summary = stripHtmlTags(cc.html);
				if (std::string(cc.lesson).size()) {
					a.action = "lesson";
					a.arg = cc.lesson;
					auto *l = findLesson(cc.lesson);
					if (l) {
						a.title = l->title;
						a.html += "<p>Lesson: <i>" + l->title + "</i></p>";
					}
				}
				a.followUps = {"Best plan here?", "What should I play here?", "What's the threat?"};
			}
		}
		break;
	case Intent::Think: {
		auto list = thinkingChecklist();
		a.title = "Thinking routine";
		a.summary = "A step-by-step Stockfish-aligned checklist to scan before choosing each move.";
		a.sections.push_back({"Checklist", list});
		a.followUps = {"What's the threat?", "Any tactics here?", "What should I play here?"};
		a.html = "<b>A thinking routine for every move</b>" + bullets(list);
		break;
	}
	case Intent::Teach: {
		const Lesson *l = q.lessonId.empty() ? nullptr : findLesson(q.lessonId);
		if (l) {
			a.title = "Lesson: " + l->title;
			a.summary = l->blurb + " Use the button below to open this interactive lesson in the Learn tab.";
			a.html = "<b>Lesson: " + l->title + "</b><p>" + l->blurb + "</p><p>Press the button to open it in the <b>Learn</b> tab.</p>";
			a.action = "lesson";
			a.arg = l->id;
		} else {
			a.title = "Lessons curriculum";
			a.summary = "Browse lessons on board fundamentals, tactics, calculation, pawn structure, rooks, defence, endgames, and planning.";
			a.html = "<b>Lessons</b><p>I can teach you about: board and moves, piece values, checkmate, special moves, opening principles, basic mates, piece safety, forks, pins and skewers, discovered attacks, tactics, calculation, pawn structure, minor pieces, rooks and files, attacking, defending, endgames, planning, initiative, prophylaxis, sacrifices and conversion. Ask, e.g., <i>teach me about forks</i>, or open the <b>Learn</b> tab.</p>";
			a.action = "lesson";
			a.arg = "";
		}
		a.followUps = {"Give me a puzzle", "Best plan here?", "What should I work on?"};
		break;
	}
	case Intent::Puzzle:
		a.title = q.theme == "any" ? "Tactics practice" : "Puzzle focus: " + puzzleThemeLabel(q.theme);
		a.summary = "Open the adaptive puzzle trainer calibrated to your current rating.";
		a.html = "<b>Puzzles</b><p>Let's practise" + (q.theme == "any" ? std::string(".") : ": <b>" + puzzleThemeLabel(q.theme) + "</b>.") + " Press the button to start — puzzles adapt to your rating.</p>";
		a.action = "puzzles";
		a.arg = q.theme;
		a.followUps = {"Any tactics here?", "What's the threat?", "What should I work on?"};
		break;
	case Intent::Weaknesses: {
		if (!c.progress || c.progress->games.empty()) {
			a.title = "Your training plan";
			a.summary = "Review a game first so recurring Stockfish themes can be tracked across your games.";
			a.sections.push_back({"Foundations to start with", {
			    "Learn the blunder check (lesson: Piece safety).",
			    "Solve a few tactical puzzles daily.",
			    "Follow opening principles: centre control, development, early castling.",
			}});
			a.html = "<b>Your training plan</b><p>No reviewed games are stored yet. Review a game (import a PGN or finish a game and tap <i>Review game</i>) to track recurring themes. Meanwhile:</p>" + bullets({"Learn the blunder check (lesson: <i>Don't hang pieces</i>).", "Solve a few puzzles every day.", "Play the opening principles: centre, develop, castle."});
			a.action = "lesson";
			a.arg = "b7-safety";
		} else {
			auto ws = c.progress->weaknesses();
			a.title = "Recurring study focus";
			a.html = "<b>Your recurring focus areas</b>";
			if (ws.empty()) {
				a.summary = "No recurring tactical or positional theme stands out yet across your reviewed games.";
				a.html += "<p>No clear recurring weakness yet — keep reviewing your games.</p>";
			} else {
				std::vector<std::string> v, plainItems;
				for (size_t i = 0; i < ws.size() && i < 4; i++) {
					auto *ti = themeInfo(ws[i].theme);
					if (ti) {
						v.push_back("<b>" + std::string(ti->title) + "</b> (" + std::to_string(ws[i].count) + "x): " + ti->advice);
						plainItems.push_back(std::string(ti->title) + " (" + std::to_string(ws[i].count) + "x): " + ti->advice);
					}
				}
				a.summary = "Stockfish reviews highlight your most frequent improvement areas.";
				a.sections.push_back({"Most frequent themes", plainItems});
				a.html += bullets(v);
				auto *ti = themeInfo(ws[0].theme);
				if (ti) {
					a.action = "puzzles";
					a.arg = ti->puzzleTheme;
					a.sections.push_back({"Suggested next drill", {"Start with " + std::string(ti->title) + " puzzles."}});
					a.html += "<p>Suggested focus: <b>" + std::string(ti->title) + "</b> puzzles.</p>";
				}
			}
			double a1 = c.progress->avgAccuracy(5), a0 = c.progress->avgAccuracy(5, 5);
			if (a1 >= 0) {
				char buf[128];
				snprintf(buf, sizeof buf, "Average accuracy over your last 5 games: %.0f%%", a1);
				std::string accStr = buf;
				if (a0 >= 0) {
					snprintf(buf, sizeof buf, " (previous 5: %.0f%%).", a0);
					accStr += buf;
				} else {
					accStr += ".";
				}
				a.sections.push_back({"Recent accuracy", {accStr}});
				a.html += "<p>" + accStr + "</p>";
			}
		}
		a.followUps = {"Give me a puzzle", "Teach me about tactics", "Best plan here?"};
		break;
	}
	default: break;
	}
	return a;
}

inline std::string unknownHtml() {
	return "<b>Stockfish Coach</b>"
	       "<p>I can evaluate positions and moves, check threats and tactics, suggest plans, define chess terms, open lessons, launch puzzles, and summarise your reviewed games. Try asking:</p>"
	       "<ul><li><i>What should I play here?</i></li><li><i>What is my opponent threatening?</i></li><li><i>Why was my last move an inaccuracy?</i></li><li><i>What is a skewer?</i></li><li><i>What should I work on?</i></li></ul>";
}


} // namespace ch

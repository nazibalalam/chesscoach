// ask.hpp - "Ask the Coach": a deterministic question-answering layer.
// Questions are mapped to intents; every answer is built from the real position, the engine's analysis,
// the player's reviewed games and the teaching content - nothing is invented.
#pragma once
#include "lessons.hpp"
#include "progress.hpp"
#include "puzzles.hpp"

namespace ch {

enum class Intent { Help, WhyMove, BestMove, Threats, Evaluate, Candidate, Plan, Tactics, Define, Concept, Opening, Weaknesses, Teach, Puzzle, Think, Alternatives, Unknown };

struct AskParse {
	Intent intent = Intent::Unknown;
	std::string moveText, term, lessonId, theme, conceptKey;
	bool hasMove = false;
	Move move;
	bool needsEngine() const {
		return intent == Intent::WhyMove ||
		       intent == Intent::BestMove ||
		       intent == Intent::Threats ||
		       intent == Intent::Evaluate ||
		       intent == Intent::Candidate ||
		       intent == Intent::Plan ||
		       intent == Intent::Tactics ||
		       intent == Intent::Opening ||
		       intent == Intent::Alternatives ||
		       intent == Intent::Unknown;
	}
};

inline bool hasAny(const std::string &s, std::initializer_list<const char *> keys) {
	for (auto *k : keys) if (s.find(k) != std::string::npos) return true;
	return false;
}

// ---------------------------------------------------------------- concept answers
struct ConceptAnswer { std::vector<const char *> keys; const char *key; const char *html; const char *lesson; };
inline const std::vector<ConceptAnswer> &conceptAnswers() {
	static const std::vector<ConceptAnswer> C = {
	    {{"opening principle", "how to open", "how should i start", "how do i play the opening", "opening rules"}, "opening", "<b>Opening principles</b><ul><li>Fight for the centre (d4, e4, d5, e5).</li><li>Develop knights and bishops - every piece into the game.</li><li>Castle early to protect your king.</li><li>Don't move a piece twice or bring the queen out early without a reason.</li><li>Don't grab pawns while undeveloped.</li></ul>", "b5-opening"},
	    {{"middlegame", "middle game", "no tactic", "quiet position"}, "middlegame", "<b>Middlegame thinking</b><ul><li>Check the opponent's threats first.</li><li>Improve your worst-placed piece.</li><li>Look for weaknesses: loose pieces, isolated pawns, an exposed king.</li><li>Use open files for rooks; keep your king safe.</li><li>When nothing is on, make a useful move and ask what your opponent wants.</li></ul>", "i10-planning"},
	    {{"endgame", "end game", "endgames"}, "endgame", "<b>Endgame principles</b><ul><li>Activate your king - it becomes a fighting piece.</li><li>Create and push passed pawns; keep rooks active (behind passed pawns).</li><li>Know the opposition in K+P endings.</li><li>With an extra pawn, trade pieces, not pawns.</li></ul>", "i8-kpk"},
	    {{"how do i think", "thinking process", "how to think", "how do i find", "how to find", "checklist", "where do i start", "improve my thinking", "how should i think"}, "think", "<b>A thinking routine for every move</b><ol><li>What did my opponent's last move do? What is he threatening?</li><li>Which of my pieces are loose (attacked or undefended)?</li><li>List all my checks, captures and threats - and his.</li><li>Choose 2-3 candidate moves and find his best reply to each.</li><li>Blunder check: after my move, what can he capture or check?</li></ol>", "b7-safety"},
	    {{"blunder", "avoid mistake", "stop blunder", "hang pieces", "stop hanging"}, "blunder", "<b>How to avoid blunders</b><ol><li>Always look at what the opponent's last move attacks.</li><li>Before releasing a piece, ask what it was protecting.</li><li>After choosing a move, run the check: <i>what can he capture or check?</i></li><li>Slow down in tactical positions; fast moves lose most games.</li></ol>", "b7-safety"},
	    {{"calculate", "calculation", "see more moves", "look ahead"}, "calc", "<b>Calculating better</b><ul><li>Start with forcing moves: checks, captures, threats.</li><li>Find the opponent's <i>best</i> reply, not the one you hope for.</li><li>Stop only when the position is quiet.</li><li>Practise with puzzles and say the whole line out loud.</li></ul>", "i2-calc"},
	    {{"piece value", "worth", "points for"}, "values", "<b>Piece values</b>: pawn 1, knight 3, bishop 3, rook 5, queen 9. Use them to judge trades - but a king attack or a passed pawn can be worth more than the numbers say.", "b2-values"},
	    {{"castle", "castling"}, "castling", "<b>Castling</b> moves the king two squares toward a rook and the rook jumps over. Conditions: neither piece has moved, no pieces between, the king is not in check and doesn't pass through or land on an attacked square. Castle early - it protects the king and activates a rook.", "b4-special"},
	    {{"en passant"}, "enpassant", "<b>En passant</b>: when an enemy pawn moves two squares and lands beside your pawn, you may capture it as if it had moved one square - but only immediately on the next move.", "b4-special"},
	    {{"stalemate"}, "stalemate", "<b>Stalemate</b> is a draw: the player to move is not in check but has no legal move. When you are winning, always leave your opponent a legal move unless it is checkmate.", "b3-checkmate"},
	    {{"how to win", "convert", "winning position", "when i am ahead", "when ahead"}, "convert", "<b>Converting an advantage</b><ul><li>Ask what your opponent's best counter-chance is - and take it away.</li><li>Trade pieces, not pawns.</li><li>Keep your king safe; avoid needless risks.</li><li>Create a second weakness to overload the defender.</li></ul>", "a4-conversion"},
	    {{"time management", "clock", "too slow", "time trouble"}, "time", "<b>Time management</b>: spend most time at critical moments (the opening is quick if you know the principles). In quiet positions use the routine - threats, candidates, blunder check - and move. Practise with 15+10 games so you can think without panic.", ""},
	};
	return C;
}

// ---------------------------------------------------------------- parsing
// Find a move mentioned in the text that is legal in `pos` (SAN like Nf3, exd5, O-O or coordinates like e2e4).
inline bool findMoveInText(const std::string &text, const Position &pos, Move &out, std::string &token) {
	std::string clean;
	for (char c : text) clean += (c == ',' || c == '?' || c == '!' || c == ';' || c == '"' || c == '\'' || c == '(' || c == ')') ? ' ' : c;
	std::stringstream ss(clean);
	std::string w;
	while (ss >> w) {
		while (!w.empty() && (w.back() == '.' || w.back() == ':')) w.pop_back();
		size_t dot = w.rfind('.');
		if (dot != std::string::npos) w = w.substr(dot + 1);
		if (w.size() < 2 || w.size() > 8) continue;
		std::string lw = lower(w);
		if (lw == "o-o" || lw == "0-0" || lw == "o-o-o" || lw == "0-0-0") {
			std::string c = lw[1] == '-' && lw.size() >= 5 ? "O-O-O" : "O-O";
			if (lw.size() == 3) c = "O-O";
			if (pos.parseSan(c, out)) { token = c; return true; }
			continue;
		}
		if (lw.size() == 4 && findLegal(pos, lw, out)) { token = lw; return true; }
		// SAN: piece letters are capitals, everything else lower case; words like "a" / "the" never reach here
		bool san = (w[0] >= 'a' && w[0] <= 'h') || w[0] == 'N' || w[0] == 'B' || w[0] == 'R' || w[0] == 'Q' || w[0] == 'K';
		if (!san) continue;
		bool hasDigit = false;
		for (char c : w) if (c >= '1' && c <= '8') hasDigit = true;
		if (!hasDigit) continue;
		if (pos.parseSan(w, out)) { token = w; return true; }
	}
	return false;
}

inline AskParse parseQuestion(const std::string &raw, const Position &pos) {
	AskParse r;
	std::string q = lower(raw);
	while (!q.empty() && std::isspace((unsigned char)q.back())) q.pop_back();
	Move mv;
	std::string tok;
	bool hasMv = findMoveInText(raw, pos, mv, tok);
	if (hasMv) { r.hasMove = true; r.move = mv; r.moveText = tok; }

	if (q.empty() || hasAny(q, {"help", "what can you", "what do you do", "how do you work", "commands", "how can you help"})) { r.intent = Intent::Help; return r; }

	// explicit lesson / puzzle requests
	static const std::vector<std::pair<const char *, const char *>> lessonKeys = {
	    {"fork", "b8-forks"}, {"pin", "b9-pins"}, {"skewer", "b9-pins"}, {"discovered", "b10-discovered"}, {"back rank", "b10-discovered"}, {"back-rank", "b10-discovered"},
	    {"checkmate", "b3-checkmate"}, {"mate", "b6-mates"}, {"castl", "b4-special"}, {"en passant", "b4-special"}, {"opening", "b5-opening"}, {"hanging", "b7-safety"},
	    {"blunder", "b7-safety"}, {"value", "b2-values"}, {"pawn structure", "i3-pawns"}, {"passed pawn", "i3-pawns"}, {"outpost", "i4-pieces"}, {"bishop", "i4-pieces"},
	    {"open file", "i5-files"}, {"rook", "i5-files"}, {"attack", "i6-attack"}, {"defen", "i7-defence"}, {"king and pawn", "i8-kpk"}, {"opposition", "i8-kpk"}, {"endgame", "i8-kpk"},
	    {"lucena", "i9-rook-endings"}, {"philidor", "i9-rook-endings"}, {"plan", "i10-planning"}, {"calculat", "i2-calc"}, {"tactic", "i1-tactics2"}, {"initiative", "a1-initiative"},
	    {"prophyla", "a2-prophylaxis"}, {"sacrifice", "a3-exsac"}, {"convert", "a4-conversion"}, {"imbalance", "a5-imbalances"}, {"move", "b1-board"}, {"board", "b1-board"}};
	static const std::vector<std::pair<const char *, const char *>> puzzleKeys = {
	    {"fork", "fork"}, {"pin", "pin"}, {"skewer", "skewer"}, {"discovered", "discovered"}, {"back rank", "backRank"}, {"back-rank", "backRank"}, {"mate in 1", "mateIn1"}, {"mate in one", "mateIn1"},
	    {"mate in 2", "mateIn2"}, {"mate in two", "mateIn2"}, {"mate", "mate"}, {"hanging", "hangingPiece"}, {"promot", "promotion"}, {"endgame", "endgame"}, {"sacrific", "sacrifice"}, {"tactic", "tactic"}};
	if (hasAny(q, {"puzzle", "exercise", "practice", "train me", "quiz me", "test me"})) {
		r.intent = Intent::Puzzle;
		r.theme = "any";
		for (auto &k : puzzleKeys) if (q.find(k.first) != std::string::npos) { r.theme = k.second; break; }
		return r;
	}
	if (hasAny(q, {"teach me", "lesson", "learn about", "i want to learn", "tutorial", "show me how", "course", "curriculum"})) {
		r.intent = Intent::Teach;
		for (auto &k : lessonKeys) if (q.find(k.first) != std::string::npos) { r.lessonId = k.second; break; }
		return r;
	}
	if (hasAny(q, {"weakness", "my mistakes", "recurring", "what should i work on", "what should i study", "how do i improve", "how can i improve", "how to improve", "get better", "my level", "what am i doing wrong", "what do i need to improve"})) { r.intent = Intent::Weaknesses; return r; }
	if (hasAny(q, {"alternative", "instead", "what else", "other move", "other options", "variation", "better move"}) && !hasAny(q, {"why"})) { r.intent = Intent::Alternatives; return r; }
	if (hasAny(q, {"what opening", "which opening", "opening is this", "name of this opening", "opening name", "what's this opening", "theory", "book move", "opening idea"})) { r.intent = Intent::Opening; return r; }
	if (hasAny(q, {"threat", "threaten", "what does he want", "what does she want", "what is he doing", "what is she doing", "is my opponent attacking", "danger", "what is attacked", "what's attacked"})) { r.intent = Intent::Threats; return r; }
	if (hasAny(q, {"who is better", "who's better", "who is winning", "who's winning", "evaluat", "am i winning", "am i better", "am i losing", "assess", "how is the position", "what's the score", "explain the position", "explain this position", "position mean", "what does the eval", "what does + mean"})) { r.intent = Intent::Evaluate; return r; }
	if (hasAny(q, {"hanging", "loose", "free piece", "any tactic", "is there a tactic", "tactics here", "tactical", "any fork", "any pin", "can i win material", "win material", "anything undefended", "undefended"})) { r.intent = Intent::Tactics; return r; }
	// why was a move good/bad (about the selected / last move, or one named)
	if (hasAny(q, {"why", "what's wrong", "what is wrong", "what was wrong", "explain"}) && hasAny(q, {"bad", "mistake", "blunder", "wrong", "wasn't", "not good", "lose", "inaccura", "good", "great", "brilliant", "best", "move", "that", "this", "it"}) && !hasAny(q, {"position"})) {
		// a definition question ("explain a fork") is handled below
		bool defLike = false;
		for (auto &t : glossary()) for (auto *tr : t.triggers) { std::string trs = lower(tr); while (!trs.empty() && trs.front() == ' ') trs.erase(trs.begin()); if (trs.size() > 3 && q.find(trs) != std::string::npos) defLike = true; }
		if (!defLike || hasMv || hasAny(q, {"my move", "last move", "that move", "this move", "was it", "was that", "is it bad", "is this"})) { r.intent = Intent::WhyMove; return r; }
	}
	if (hasAny(q, {"best move", "what should i play", "what do i play", "what should i do", "what move", "suggest", "hint", "help me find", "what would you play", "what's the move", "your move", "recommend"})) { r.intent = Intent::BestMove; return r; }
	if (hasAny(q, {"plan", "strategy", "how should i proceed", "how do i proceed", "what to aim", "ideas in", "what are the ideas", "what is my goal", "what should i aim"})) { r.intent = Intent::Plan; return r; }
	if (hasMv && hasAny(q, {"good", "bad", "ok", "okay", "should i", "what about", "how about", "can i", "does", "work", "safe", "play", "?", "is "})) { r.intent = Intent::Candidate; return r; }
	// concepts with a canned answer
	for (auto &c : conceptAnswers()) for (auto *k : c.keys) if (q.find(k) != std::string::npos) { r.intent = Intent::Concept; r.conceptKey = c.key; return r; }
	// glossary terms
	for (auto &t : glossary()) {
		for (auto *tr : t.triggers) {
			std::string trs = lower(tr);
			while (!trs.empty() && trs.front() == ' ') trs.erase(trs.begin());
			while (!trs.empty() && trs.back() == ' ') trs.pop_back();
			if (trs.size() >= 3 && q.find(trs) != std::string::npos) { r.intent = Intent::Define; r.term = t.title; return r; }
		}
		if (q.find(lower(t.title)) != std::string::npos) { r.intent = Intent::Define; r.term = t.title; return r; }
	}
	if (hasAny(q, {"how do i think", "thinking"})) { r.intent = Intent::Concept; r.conceptKey = "think"; return r; }
	if (hasMv) { r.intent = Intent::Candidate; return r; }
	return r;
}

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
struct AskAnswer {
	std::string html;
	std::string action, arg; // "lesson", "puzzles", "quiz", "review": the UI may offer a button
	std::vector<std::string> arrows; // UCI moves to draw on the board
	std::string showFen;
};

inline std::string helpHtml() {
	return "<b>I'm your chess coach - grounded in Stockfish evaluation.</b><ul>"
	       "<li><i>Why was my last move a mistake?</i> / <i>Why was Nf3 good?</i></li>"
	       "<li><i>What should I play here?</i> / <i>What else can I play?</i></li>"
	       "<li><i>Is Bxf7+ a good move?</i> (Stockfish evaluates the exact move)</li>"
	       "<li><i>What is my opponent threatening?</i> (Stockfish null-move threat search)</li>"
	       "<li><i>Any tactics here?</i> / <i>Who is better?</i> / <i>What's the plan?</i></li>"
	       "<li><i>What opening is this?</i> (opening book + Stockfish eval)</li>"
	       "<li><i>What is a fork?</i> / <i>Teach me about pins</i> / <i>Give me a puzzle</i></li>"
	       "<li><i>What should I work on?</i> (uses your Stockfish-reviewed games)</li></ul>"
	       "<p>Every position answer, threat check, move suggestion, and line is computed directly from Stockfish.</p>";
}

inline AskAnswer answerStatic(const AskParse &q, const AskCtx &c) {
	AskAnswer a;
	switch (q.intent) {
	case Intent::Help: a.html = helpHtml(); break;
	case Intent::Define: {
		const Term *t = findTerm(q.term);
		if (t) {
			a.html = "<b>" + std::string(t->title) + "</b><p>" + t->text + "</p>";
			if (std::string(t->lesson).size()) { a.action = "lesson"; a.arg = t->lesson; auto *l = findLesson(t->lesson); if (l) a.html += "<p>Lesson: <i>" + l->title + "</i></p>"; }
		}
		break;
	}
	case Intent::Concept:
		for (auto &cc : conceptAnswers()) if (q.conceptKey == cc.key) { a.html = cc.html; if (std::string(cc.lesson).size()) { a.action = "lesson"; a.arg = cc.lesson; auto *l = findLesson(cc.lesson); if (l) a.html += "<p>Lesson: <i>" + l->title + "</i></p>"; } }
		break;
	case Intent::Think: {
		a.html = "<b>A thinking routine for every move</b>" + bullets(thinkingChecklist());
		break;
	}
	case Intent::Teach: {
		const Lesson *l = q.lessonId.empty() ? nullptr : findLesson(q.lessonId);
		if (l) {
			a.html = "<b>Lesson: " + l->title + "</b><p>" + l->blurb + "</p><p>Press the button to open it in the <b>Learn</b> tab.</p>";
			a.action = "lesson"; a.arg = l->id;
		} else {
			a.html = "<b>Lessons</b><p>I can teach you about: " + std::string("board and moves, piece values, checkmate, special moves, opening principles, basic mates, the blunder check, forks, pins and skewers, discovered attacks, tactics, calculation, pawn structure, minor pieces, rooks and files, attacking, defending, endgames, planning, initiative, prophylaxis, sacrifices and conversion.") + " Ask, e.g., <i>teach me about forks</i>, or open the <b>Learn</b> tab.</p>";
			a.action = "lesson"; a.arg = "";
		}
		break;
	}
	case Intent::Puzzle:
		a.html = "<b>Puzzles</b><p>Let's practise" + (q.theme == "any" ? std::string(".") : ": <b>" + puzzleThemeLabel(q.theme) + "</b>.") + " Press the button to start - I will adapt to your rating.</p>";
		a.action = "puzzles"; a.arg = q.theme;
		break;
	case Intent::Weaknesses: {
		if (!c.progress || c.progress->games.empty()) {
			a.html = "<b>Your training plan</b><p>I don't have any reviewed games of yours yet. Review a few games (open a PGN or finish a game against the engine and press <i>Review</i>) and I will find your recurring weaknesses. Meanwhile:</p>" + bullets({"Learn the blunder check (lesson: <i>Don't hang pieces</i>).", "Solve a few puzzles every day.", "Play the opening principles: centre, develop, castle."});
			a.action = "lesson"; a.arg = "b7-safety";
		} else {
			auto ws = c.progress->weaknesses();
			a.html = "<b>Your recurring weaknesses</b>";
			if (ws.empty()) a.html += "<p>No clear weakness yet - nice. Keep reviewing games.</p>";
			else {
				std::vector<std::string> v;
				for (size_t i = 0; i < ws.size() && i < 4; i++) {
					auto *ti = themeInfo(ws[i].theme);
					if (ti) v.push_back("<b>" + std::string(ti->title) + "</b> (" + std::to_string(ws[i].count) + "x): " + ti->advice);
				}
				a.html += bullets(v);
				auto *ti = themeInfo(ws[0].theme);
				if (ti) { a.action = "puzzles"; a.arg = ti->puzzleTheme; a.html += "<p>I suggest starting with <b>" + std::string(ti->title) + "</b> puzzles.</p>"; }
			}
			double a1 = c.progress->avgAccuracy(5), a0 = c.progress->avgAccuracy(5, 5);
			if (a1 >= 0) {
				char buf[128];
				snprintf(buf, sizeof buf, "<p>Average accuracy over your last 5 games: <b>%.0f%%</b>", a1);
				a.html += buf;
				if (a0 >= 0) { snprintf(buf, sizeof buf, " (previous 5: %.0f%%).", a0); a.html += buf; }
				a.html += "</p>";
			}
		}
		break;
	}
	default: break;
	}
	return a;
}

inline std::string unknownHtml() {
	return "<p>I'm not sure what you mean. I can explain moves and positions, name threats and tactics, suggest plans, define chess terms, teach lessons, give puzzles and track your progress. Try:</p>"
	       "<ul><li><i>What should I play here?</i></li><li><i>What is my opponent threatening?</i></li><li><i>Why was my last move a mistake?</i></li><li><i>What is a skewer?</i></li><li><i>What should I work on?</i></li></ul>";
}

// ---------------------------------------------------------------- engine-based answers
inline std::string sfTag(const Analysis &a, const Position &p) {
	if (a.lines.empty()) return "";
	Score w = whitePov(a.lines[0].score, p.stm);
	int d = a.lines[0].depth;
	std::string out = "Stockfish " + fmtEval(w);
	if (d > 0) out += " (d" + std::to_string(d) + ")";
	return out;
}

inline std::string evalSentence(const Analysis &a, const Position &p, Level lvl) {
	if (a.lines.empty()) return "";
	return evalPlain(whitePov(a.lines[0].score, p.stm), p, lvl);
}

inline AskAnswer answerBest(const Position &p, const Analysis &a, Level lvl) {
	AskAnswer r;
	if (a.lines.empty() || a.lines[0].pv.empty()) { r.html = "There are no legal moves here."; return r; }
	Move m;
	if (!findLegal(p, a.lines[0].pv[0], m)) { r.html = "No valid Stockfish line available."; return r; }
	std::string san = p.san(m);
	auto d = firstN(describeMove(p, m), 3);
	int wp = (int)std::lround(winPct(a.lines[0].score));
	r.html = "<b>" + sfTag(a, p) + " · Best move: " + san + "</b>";
	if (lvl == Level::Beginner) r.html += "<p>Ask yourself first: what is the opponent threatening, and what forcing moves do I have?</p>";
	r.html += "<p>" + cap(joinAnd(d.empty() ? std::vector<std::string>{"matches Stockfish's highest evaluation in this position"} : d)) + " (" + std::to_string(wp) + "% expected score for " + colorName(p.stm) + ").</p>";
	r.html += "<p>" + cap(evalSentence(a, p, lvl)) + ".</p>";
	if (a.lines.size() > 1) {
		std::vector<std::string> alts;
		for (size_t i = 1; i < a.lines.size(); i++) {
			Move am;
			if (!a.lines[i].pv.empty() && findLegal(p, a.lines[i].pv[0], am)) {
				Score aw = whitePov(a.lines[i].score, p.stm);
				alts.push_back(p.san(am) + " (" + fmtEval(aw) + ")");
			}
		}
		if (!alts.empty()) r.html += "<p><b>Other Stockfish lines:</b> " + joinAnd(alts) + ".</p>";
	}
	r.html += "<p><b>Main line:</b> " + pvLine(p, a.lines[0].pv, lvl == Level::Beginner ? 4 : 8) + "</p>";
	r.arrows.push_back(m.uci());
	return r;
}

inline AskAnswer answerAlternatives(const Position &p, const Analysis &a, Level lvl) {
	AskAnswer r;
	if (a.lines.empty() || a.lines[0].pv.empty()) { r.html = "No legal moves available for Stockfish to compare."; return r; }
	double bestWp = winPct(a.lines[0].score);
	r.html = "<b>" + sfTag(a, p) + " · Top " + std::to_string(a.lines.size()) + " Stockfish candidate" + (a.lines.size() == 1 ? "" : "s") + "</b>";
	std::vector<std::string> items;
	for (size_t i = 0; i < a.lines.size(); i++) {
		const auto &ln = a.lines[i];
		Move m;
		if (ln.pv.empty() || !findLegal(p, ln.pv[0], m)) continue;
		Score w = whitePov(ln.score, p.stm);
		double drop = bestWp - winPct(ln.score);
		auto d = firstN(describeMove(p, m), 2);
		std::string row = "<b>" + std::to_string(i + 1) + ". " + p.san(m) + "</b> (" + fmtEval(w);
		if (i > 0 && drop >= 0.5) row += ", -" + std::to_string((int)std::lround(drop)) + "%";
		row += ")";
		if (!d.empty()) row += " — " + joinAnd(d);
		row += "<br><i>" + pvLine(p, ln.pv, lvl == Level::Beginner ? 4 : 6) + "</i>";
		items.push_back(row);
		if (i < 3) r.arrows.push_back(m.uci());
	}
	r.html += bullets(items);
	return r;
}

inline AskAnswer answerCandidate(const Position &p, const Review &rv, const Analysis &before, Level lvl) {
	AskAnswer r;
	Score bestW = whitePov(rv.sBest, p.stm);
	Score playedW = whitePov(rv.sPlayed, p.stm);
	int d = before.lines.empty() ? 0 : before.lines[0].depth;
	std::string depthTag = d > 0 ? " (d" + std::to_string(d) + ")" : "";
	r.html = "<b>" + rv.san + " · " + rv.cls + " " + std::string(clsSymbol(rv.cls)) + "</b>"
	         "<p>Stockfish" + depthTag + ": <b>" + fmtEval(playedW) + "</b> after " + rv.san +
	         " vs <b>" + fmtEval(bestW) + "</b> for " + rv.bestSan +
	         " (" + std::to_string((int)std::lround(rv.wpBest)) + "% → " + std::to_string((int)std::lround(rv.wpPlayed)) + "%).</p>";
	if (!rv.summary.empty()) r.html += "<p>" + rv.summary + "</p>";
	std::vector<std::string> details;
	for (auto &s : rv.what) details.push_back(s);
	for (auto &s : rv.why) details.push_back(s);
	if (!details.empty()) r.html += bullets(details);
	if (!rv.afterPv.empty()) {
		Position afterCand = p.after(rv.m);
		r.html += "<p><b>Stockfish expects:</b> " + rv.san + " " + pvLine(afterCand, rv.afterPv, lvl == Level::Beginner ? 4 : 6) + "</p>";
	}
	if (!rv.isBest && !rv.bestPv.empty()) {
		r.html += "<p><b>Better line:</b> " + pvLine(p, rv.bestPv, lvl == Level::Beginner ? 4 : 6) + "</p>";
		r.arrows.push_back(rv.best.uci());
	}
	r.arrows.push_back(rv.m.uci());
	return r;
}

inline AskAnswer answerThreatsEngine(const Position &p, const Analysis &cur, const Analysis &nullAn, bool hasNull, Level lvl) {
	AskAnswer r;
	int opp = 1 - p.stm;
	std::string oppNm = colorName(opp);
	if (p.inCheck()) {
		r.html = "<b>You are in check · " + sfTag(cur, p) + "</b>";
		if (!cur.lines.empty() && !cur.lines[0].pv.empty()) {
			Move bm;
			if (findLegal(p, cur.lines[0].pv[0], bm)) {
				r.html += "<p>Stockfish's best defence is <b>" + p.san(bm) + "</b> (" + pvLine(p, cur.lines[0].pv, lvl == Level::Beginner ? 4 : 6) + ").</p>";
				r.arrows.push_back(bm.uci());
			}
		}
		return r;
	}
	if (!hasNull || nullAn.lines.empty() || nullAn.lines[0].pv.empty()) {
		r.html = "<b>" + sfTag(cur, p) + "</b><p>Could not run a null-move threat search on this position.</p>";
		return r;
	}
	Position nullPos;
	if (!makeNullMove(p, nullPos)) {
		r.html = "<b>" + sfTag(cur, p) + "</b><p>No legal null-move threat search is available here.</p>";
		return r;
	}
	// Evaluate threat severity by comparing opponent's free-move score against current Stockfish score.
	Score curScoreForMe = cur.lines.empty() ? Score{} : cur.lines[0].score;
	Score oppFreeScoreForOpp = nullAn.lines[0].score;
	Score oppFreeScoreForMe = oppFreeScoreForOpp.neg();
	double swing = winPct(curScoreForMe) - winPct(oppFreeScoreForMe);
	int cpSwing = std::max(0, std::min(2000, curScoreForMe.cp() - oppFreeScoreForMe.cp()));

	Move tm;
	bool haveTm = findLegal(nullPos, nullAn.lines[0].pv[0], tm);
	std::string tSan = haveTm ? nullPos.san(tm) : nullAn.lines[0].pv[0];
	Score threatW = whitePov(oppFreeScoreForOpp, opp);
	std::string threatEval = fmtEval(threatW);
	int td = nullAn.lines[0].depth;
	std::string dTag = td > 0 ? " (d" + std::to_string(td) + ")" : "";

	if (oppFreeScoreForOpp.mate && oppFreeScoreForOpp.v > 0) {
		r.html = "<b>Forced mate threat by " + oppNm + " · Stockfish" + dTag + "</b>"
		         "<p>If it were " + oppNm + "'s turn, Stockfish plays <b>" + tSan + "</b> leading to " + threatEval + ".</p>"
		         "<p><b>Threat line:</b> " + pvLine(nullPos, nullAn.lines[0].pv, 6) + "</p>";
		if (haveTm) r.arrows.push_back(tm.uci());
	} else if (swing >= 6.0 || cpSwing >= 100) {
		std::vector<std::string> bulletsOut;
		auto d = haveTm ? firstN(describeMove(nullPos, tm), 2) : std::vector<std::string>{};
		bulletsOut.push_back("<b>" + tSan + "</b> (" + threatEval + ", swings win chances by -" + std::to_string((int)std::lround(std::max(0.0, swing))) + "%)" +
		                     (d.empty() ? "" : " — " + joinAnd(d)) +
		                     "<br><i>" + pvLine(nullPos, nullAn.lines[0].pv, lvl == Level::Beginner ? 4 : 6) + "</i>");
		if (haveTm) r.arrows.push_back(tm.uci());
		for (size_t i = 1; i < nullAn.lines.size() && i < 3; i++) {
			Move tm2;
			if (nullAn.lines[i].pv.empty() || !findLegal(nullPos, nullAn.lines[i].pv[0], tm2)) continue;
			double sw2 = winPct(curScoreForMe) - winPct(nullAn.lines[i].score.neg());
			if (sw2 >= 8.0) {
				Score w2 = whitePov(nullAn.lines[i].score, opp);
				bulletsOut.push_back("<b>" + nullPos.san(tm2) + "</b> (" + fmtEval(w2) + ")<br><i>" + pvLine(nullPos, nullAn.lines[i].pv, 4) + "</i>");
				r.arrows.push_back(tm2.uci());
			}
		}
		r.html = "<b>" + oppNm + "'s threats · " + sfTag(cur, p) + "</b>"
		         "<p>If you passed your turn, Stockfish" + dTag + " would play:</p>" + bullets(bulletsOut);
	} else {
		r.html = "<b>No severe immediate threat · " + sfTag(cur, p) + "</b>"
		         "<p>Even if you passed your turn, Stockfish" + dTag + " gives " + oppNm + " <b>" + tSan + "</b> (" + threatEval + ", only ~" + std::to_string(cpSwing) + " cp swing).</p>";
	}
	if (!cur.lines.empty() && !cur.lines[0].pv.empty()) {
		Move bm;
		if (findLegal(p, cur.lines[0].pv[0], bm)) {
			r.html += "<p><b>Stockfish's best reply:</b> " + p.san(bm) + " (" + pvLine(p, cur.lines[0].pv, lvl == Level::Beginner ? 4 : 6) + ")</p>";
		}
	}
	return r;
}

inline AskAnswer answerTacticsEngine(const Position &p, const Analysis &a, Level lvl) {
	AskAnswer r;
	if (a.lines.empty() || a.lines[0].pv.empty()) { r.html = "No legal moves available for Stockfish to scan."; return r; }
	Score best = a.lines[0].score;
	Move bm;
	bool haveBm = findLegal(p, a.lines[0].pv[0], bm);
	std::string san = haveBm ? p.san(bm) : a.lines[0].pv[0];
	double bestWp = winPct(best);
	double secondWp = (a.lines.size() > 1) ? winPct(a.lines[1].score) : -1.0;
	bool sharp = (best.mate && best.v > 0) || (secondWp >= 0 && bestWp - secondWp >= 12.0);
	bool losing = (best.mate && best.v < 0) || bestWp <= 25.0;

	r.html = "<b>Tactical scan · " + sfTag(a, p) + "</b>";
	if (best.mate && best.v > 0) {
		r.html += "<p><b>Forced mate found!</b> Stockfish sees <b>" + san + "</b> leading to mate in " + std::to_string(best.v) + ".</p>";
	} else if (sharp) {
		r.html += "<p><b>Critical tactical move:</b> Stockfish clearly prefers <b>" + san + "</b> (" + std::to_string((int)std::lround(bestWp)) + "% vs " + std::to_string((int)std::lround(secondWp)) + "% for #2).</p>";
	} else if (losing) {
		r.html += "<p>Stockfish shows the position is under heavy tactical pressure. Best defence: <b>" + san + "</b>.</p>";
	} else {
		r.html += "<p>Stockfish finds no forced mate or decisive single-move tactical win. Top move: <b>" + san + "</b>.</p>";
	}
	auto pvNotes = haveBm ? firstN(describeMove(p, bm), 3) : std::vector<std::string>{};
	if (!pvNotes.empty()) r.html += "<p><b>" + san + ":</b> " + cap(joinAnd(pvNotes)) + ".</p>";
	r.html += "<p><b>Stockfish line:</b> " + pvLine(p, a.lines[0].pv, lvl == Level::Beginner ? 4 : 8) + "</p>";
	if (haveBm) r.arrows.push_back(bm.uci());

	auto s = tacticalScan(p);
	std::vector<std::string> extra;
	for (auto &x : s.loose) extra.push_back(x);
	for (auto &x : s.pins) extra.push_back(x);
	if (!extra.empty()) {
		if (extra.size() > 3) extra.resize(3);
		r.html += "<p><b>Board features to watch:</b></p>" + bullets(extra);
	}
	return r;
}

inline AskAnswer answerOpeningEngine(const Position &p, const Analysis &a, const std::string &lastOp, Level lvl) {
	AskAnswer r;
	const BookEntry *e = Book::get().find(p);
	std::string evalHeader = sfTag(a, p);
	if (e && e->ply > 0) {
		r.html = "<b>" + e->name + (e->eco.empty() ? "" : " (" + e->eco + ")") + " · " + evalHeader + "</b>";
		std::string idea = openingIdea(e->name);
		if (!idea.empty()) r.html += "<p>" + idea + "</p>";
		if (!e->next.empty()) {
			auto nextMoves = e->next.size() > 4 ? std::vector<std::string>(e->next.begin(), e->next.begin() + 4) : e->next;
			r.html += "<p><b>Book moves:</b> " + joinAnd(nextMoves) + ".</p>";
		}
	} else if (!lastOp.empty()) {
		r.html = "<b>Out of book (" + lastOp + ") · " + evalHeader + "</b>";
		std::string idea = openingIdea(lastOp);
		if (!idea.empty()) r.html += "<p>" + idea + "</p>";
	} else {
		r.html = "<b>Position not in opening book · " + evalHeader + "</b>";
	}
	if (!a.lines.empty() && !a.lines[0].pv.empty()) {
		Move bm;
		if (findLegal(p, a.lines[0].pv[0], bm)) {
			r.html += "<p><b>Stockfish's choice here:</b> " + p.san(bm) + " (" + pvLine(p, a.lines[0].pv, lvl == Level::Beginner ? 4 : 6) + ").</p>";
			r.arrows.push_back(bm.uci());
		}
	}
	return r;
}

inline AskAnswer answerEvaluate(const Position &p, const Analysis &a, Level lvl) {
	AskAnswer r;
	if (a.lines.empty()) { r.html = "Stockfish could not evaluate this position."; return r; }
	Score w = whitePov(a.lines[0].score, p.stm);
	r.html = "<b>" + sfTag(a, p) + " · " + evalPlain(w, p, lvl) + ".</b>";
	Feat fw = features(p, WHITE), fb = features(p, BLACK);
	std::vector<std::string> v;
	int md = matDiff(p, WHITE);
	v.push_back(md == 0 ? "Material is equal." : std::string(md > 0 ? "White" : "Black") + " has " + matWords(md) + " more.");
	if (fw.castled != fb.castled) v.push_back(std::string(fw.castled ? "White" : "Black") + " has castled; " + (fw.castled ? "Black" : "White") + " has not yet.");
	if (std::abs(fw.develop - fb.develop) >= 2) v.push_back(std::string(fw.develop > fb.develop ? "White" : "Black") + " is ahead in development (" + std::to_string(std::max(fw.develop, fb.develop)) + " vs " + std::to_string(std::min(fw.develop, fb.develop)) + " pieces out).");
	if (std::abs(fw.mobility - fb.mobility) >= 6) v.push_back(std::string(fw.mobility > fb.mobility ? "White" : "Black") + "'s pieces are more active (" + std::to_string(std::max(fw.mobility, fb.mobility)) + " vs " + std::to_string(std::min(fw.mobility, fb.mobility)) + " possible moves).");
	if (fw.pair != fb.pair) v.push_back(std::string(fw.pair ? "White" : "Black") + " has the bishop pair.");
	for (int c : {WHITE, BLACK}) for (int s = 0; s < 64; s++) if (p.b[s] == (c == WHITE ? PAWN : -PAWN) && passedPawn(p, s, c)) v.push_back(colorName(c) + " has a passed pawn on " + sqName(s) + ".");
	if (!v.empty()) r.html += bullets(v);
	if (!a.lines[0].pv.empty()) {
		Move m;
		if (findLegal(p, a.lines[0].pv[0], m)) {
			r.html += "<p><b>Best move:</b> " + p.san(m) + " (" + pvLine(p, a.lines[0].pv, lvl == Level::Beginner ? 4 : 6) + ").</p>";
			r.arrows.push_back(m.uci());
		}
	}
	return r;
}

inline AskAnswer answerPlan(const Position &p, const Analysis &a, Level lvl) {
	AskAnswer r;
	int me = p.stm;
	r.html = "<b>Plan for " + colorName(me) + " · " + sfTag(a, p) + "</b>";
	if (!a.lines.empty() && !a.lines[0].pv.empty()) {
		Move m;
		if (findLegal(p, a.lines[0].pv[0], m)) {
			auto d = firstN(describeMove(p, m), 3);
			r.html += "<p><b>Concrete Stockfish move:</b> " + p.san(m) + (d.empty() ? "." : " — it " + joinAnd(d) + ".") +
			          "<br><i>" + pvLine(p, a.lines[0].pv, lvl == Level::Beginner ? 4 : 8) + "</i></p>";
			r.arrows.push_back(m.uci());
		}
	}
	r.html += "<p><b>Supporting ideas:</b></p>" + bullets(planIdeas(p, me, lvl));
	return r;
}

inline AskAnswer answerUnknownEngine(const Position &p, const Analysis &a, Level lvl) {
	AskAnswer r;
	if (a.lines.empty() || a.lines[0].pv.empty()) { r.html = unknownHtml(); return r; }
	Move m;
	bool haveM = findLegal(p, a.lines[0].pv[0], m);
	r.html = "<b>" + sfTag(a, p) + "</b>"
	         "<p>I didn't recognize that exact phrasing, so here is Stockfish's live reading of the position: " +
	         evalSentence(a, p, lvl) + (haveM ? ". Top move: <b>" + p.san(m) + "</b> (" + pvLine(p, a.lines[0].pv, lvl == Level::Beginner ? 4 : 6) + ")." : ".") + "</p>"
	         "<p>You can also ask: <i>What's the threat?</i>, <i>Best plan?</i>, <i>Is Nf3 good?</i>, or <i>Other options?</i></p>";
	if (haveM) r.arrows.push_back(m.uci());
	return r;
}

inline std::string reviewHtml(const Review &r, Level lvl, bool withLine = true) {
	std::string h = "<b>" + moveLabel(r) + std::string(clsSymbol(r.cls)) + " - " + r.cls + "</b>";
	if (!r.evalAfterPlain.empty()) h += "<p><i>" + r.evalBeforePlain + " → " + r.evalAfterPlain + "</i></p>";
	if (!r.summary.empty()) h += "<p>" + r.summary + "</p>";
	if (!r.special.empty()) h += "<p><i>" + r.special + "</i></p>";
	std::vector<std::string> v;
	for (auto &s : r.what) v.push_back(s);
	for (auto &s : r.why) v.push_back(s);
	if (!v.empty()) h += bullets(v);
	if (!r.fix.empty()) h += "<p><b>Instead:</b></p>" + bullets(r.fix);
	if (!r.lesson.empty() && lvl != Level::Advanced) h += "<p><b>Lesson:</b> " + r.lesson + "</p>";
	if (!r.think.empty()) h += "<p><b>Ask yourself next time:</b> " + r.think + "</p>";
	(void)withLine;
	return h;
}

} // namespace ch

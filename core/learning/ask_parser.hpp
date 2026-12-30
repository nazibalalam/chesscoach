// ask_parser.hpp - Intent taxonomy, concept dictionary, move extraction, and question parser.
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
	if (hasAny(q, {"what opening", "which opening", "opening is this", "name of this opening", "opening name", "what's this opening", "opening check", "theory", "book move", "opening idea"})) { r.intent = Intent::Opening; return r; }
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
	if (hasAny(q, {"best move", "top 3", "top moves", "what should i play", "what do i play", "what should i do", "what move", "suggest", "hint", "help me find", "what would you play", "what's the move", "your move", "recommend"})) { r.intent = Intent::BestMove; return r; }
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


} // namespace ch

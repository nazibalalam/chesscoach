// knowledge.hpp - the teaching content that is independent of any single position:
// glossary, mistake themes, drills and "think for yourself" prompts.
#pragma once
#include "tactics.hpp"

namespace ch {

// ---------------------------------------------------------------- glossary
struct Term { const char *title; std::vector<const char *> triggers; const char *text; const char *lesson; };
inline const std::vector<Term> &glossary() {
	static const std::vector<Term> g = {
	    {"Hanging piece", {"hanging", "free piece", "unprotected", "undefended", "en prise", "for free"},
	     "A piece that is attacked and not protected (or protected only by something worth more than the attacker). The opponent can simply take it.", "b7-safety"},
	    {"Fork", {"fork"}, "One piece attacks two or more targets at once, so the opponent can only save one of them.", "b8-forks"},
	    {"Pin", {" pins ", "pinned", " pin ", "a pin"}, "A piece is stuck in front of a more valuable piece on the same line. Against the king it is an absolute pin: the pinned piece cannot legally move.", "b9-pins"},
	    {"Skewer", {"skewer"}, "The reverse of a pin: a valuable piece is attacked, must step aside, and the piece behind it is captured.", "b9-pins"},
	    {"Discovered attack", {"uncovers"}, "Moving one piece reveals an attack from the piece behind it. Often the moved piece creates a second threat at the same time.", "b10-discovered"},
	    {"Back-rank mate", {"back-rank", "back rank"}, "A rook or queen mates a king that is trapped on its first rank by its own pawns. Prevent it by making luft (a flight square, e.g. h3 or h6) or keeping a rook at home.", "b10-discovered"},
	    {"Smothered mate", {"smothered"}, "A knight mates a king that is completely surrounded by its own pieces.", "b6-mates"},
	    {"Double check", {"double-check", "double check"}, "Two pieces give check at the same time. The only answer is to move the king, which makes double checks very strong.", "b10-discovered"},
	    {"Tempo", {"tempo"}, "A move that also forces your opponent to react, so you effectively gain a free move.", "b5-opening"},
	    {"Development", {"develop"}, "Bringing knights and bishops off the back rank so they join the game. Aim to develop all minor pieces before launching an attack.", "b5-opening"},
	    {"Castling", {"castl"}, "Moves the king to safety and brings a rook toward the centre. Do it by about move 10.", "b4-special"},
	    {"Passed pawn", {"passed pawn"}, "A pawn with no enemy pawn in front of it on its own or neighbouring files. It can run to promotion, so it is very valuable in endgames.", "i3-pawns"},
	    {"Bishop pair", {"bishop pair"}, "Owning both bishops. They cover both colours of squares and are strong in open positions.", "i4-pieces"},
	    {"Luft", {"luft"}, "A flight square for the king (made with a pawn move such as h3) so that a back-rank check isn't mate.", "b10-discovered"},
	    {"Sacrifice", {"sacrifice", "gives up material", "gave up"}, "Giving up material on purpose to get something worth more: a mating attack, a lasting initiative, or more material back a few moves later.", "a3-exsac"},
	    {"Initiative", {"initiative"}, "Keeping the opponent busy responding to your threats, so they never get time for their own plans.", "a1-initiative"},
	    {"Outpost", {"outpost"}, "A square deep in enemy territory that no enemy pawn can attack, ideal for a knight.", "i4-pieces"},
	    {"Open file", {"open file", "open d-file", "open e-file", "open c-file", "open a-file", "open b-file", "open f-file", "open g-file", "open h-file"}, "A file with no pawns on it. Rooks love open files because they can invade the enemy position.", "i5-files"},
	    {"Opposition", {"opposition"}, "In a king-and-pawn endgame, kings facing each other with one square between them; the side NOT to move holds the opposition and usually wins.", "i8-kpk"},
	    {"Zugzwang", {"zugzwang"}, "A position where any move the side to play makes worsens its position; passing would be best but is not allowed.", "i8-kpk"},
	    {"Prophylaxis", {"prophylaxis", "prophylactic"}, "A move that stops the opponent's plan before it starts, rather than carrying out your own.", "a2-prophylaxis"},
	    {"Overloaded piece", {"overload"}, "A defender with two jobs at once; when one is attacked, the other duty is neglected.", "i1-tactics2"},
	    {"Deflection", {"deflect"}, "Forcing a defending piece away from its duty so something else can be captured or mated.", "i1-tactics2"},
	    {"Zwischenzug", {"zwischenzug", "in-between move"}, "An in-between move (often a check or bigger threat) played before the expected recapture.", "i1-tactics2"},
	    {"Exchange sacrifice", {"exchange sacrifice"}, "Giving a rook for a bishop or knight (about 2 points) to get a strong position, pawns or an attack.", "a3-exsac"},
	    {"Pawn structure", {"pawn structure"}, "The shape of the pawns. It decides where pieces belong and which side has long-term weaknesses.", "i3-pawns"},
	    {"Isolated pawn", {"isolated pawn"}, "A pawn with no friendly pawns on the neighbouring files, so it can never be protected by a pawn.", "i3-pawns"},
	    {"Doubled pawns", {"doubled"}, "Two pawns of the same colour on one file; they cannot protect each other and are harder to advance.", "i3-pawns"},
	    {"Piece activity", {"piece activity", "mobility"}, "How many useful squares your pieces control. Active pieces create threats; passive pieces just defend.", "i4-pieces"},
	    {"Centre", {"centre", "center"}, "The squares d4, e4, d5, e5. Pieces placed there control the most squares and reach both wings quickly.", "b5-opening"},
	    {"King safety", {"king safety", "pawn shield"}, "How well the king is protected by pawns and pieces. A king with an intact pawn shield is much harder to attack.", "i7-defence"},
	};
	return g;
}
inline std::vector<std::string> termsIn(const std::vector<std::string> &lines) {
	std::string all;
	for (auto &l : lines) all += l + "\n";
	all = lower(all);
	std::vector<std::string> out;
	for (auto &t : glossary())
		for (auto *trig : t.triggers)
			if (all.find(trig) != std::string::npos) { out.push_back(t.title); break; }
	return out;
}
inline const Term *findTerm(const std::string &title) {
	for (auto &t : glossary()) if (title == t.title) return &t;
	return nullptr;
}

// ------------------------------------------------------------------ themes
// theme ids: hung_piece, ignored_threat, allowed_tactic, missed_tactic, missed_mate, allowed_mate,
//            bad_trade, king_safety, opening, endgame, positional, conversion
struct ThemeInfo {
	const char *id, *title, *advice, *lesson, *puzzleTheme, *lessonText, *think;
	std::vector<const char *> drills;
};
inline const std::vector<ThemeInfo> &themeTable() {
	static const std::vector<ThemeInfo> T = {
	    {"hung_piece", "Leaving pieces undefended", "Blunder check: before you release a piece, scan for anything left undefended or attacked.", "b7-safety", "hangingPiece",
	     "Blunder check: before you let go of a piece, ask three questions - what did my move leave undefended, what can the opponent capture now, and does he have a check?",
	     "What can my opponent capture after this move? Is every piece of mine protected?",
	     {"Before every move say it out loud: \"What does this leave hanging? What can they take or check?\"", "Do 10 'hanging piece' puzzles a day (Train tab, theme: hanging piece).", "Play slower games (15+10) and spend the first 10 seconds of each move only on your opponent's threats."}},
	    {"ignored_threat", "Missing the opponent's threats", "Ask 'what is my opponent threatening?' after every single move, before you think about your own plan.", "b7-safety", "defence",
	     "Always start by asking what the opponent's last move threatens. If you skip this step you will keep losing material to simple threats.",
	     "What did my opponent's last move attack or threaten? Do I have to react?",
	     {"After each opponent move, find the piece that moved and list everything it attacks.", "Use the 'Threats' button in the Play tab to check your own thinking.", "Practise the 'defence' puzzles: find the only move that parries a threat."}},
	    {"allowed_tactic", "Allowing tactics", "Tactics: practise forks, pins and exchanges and count attackers vs defenders on key squares.", "b8-forks", "fork",
	     "Count attackers and defenders on the squares involved. If the opponent has more attackers than you have defenders, or a cheaper piece can capture, you lose material.",
	     "After my move, which checks, captures and threats does my opponent have?",
	     {"10 tactics puzzles daily: forks, pins, skewers, discovered attacks.", "When a capture is possible, count attackers and defenders on that square before you take or leave it."}},
	    {"missed_tactic", "Missing tactics", "Look for forcing moves first - checks, captures, threats - for both sides before choosing a quiet move.", "i1-tactics2", "sacrifice",
	     "Look at forcing moves first - checks, captures, threats - for both sides. Tactics hide in forcing moves.",
	     "What are ALL my checks, captures and threats? Does one of them win something?",
	     {"Make it a habit: list every check, capture and threat for both sides before each move.", "Solve puzzles by finding the forcing move first (checks, captures, threats)."}},
	    {"missed_mate", "Missing checkmates", "King hunts: when the enemy king has few escape squares, calculate every check.", "b6-mates", "mateIn2",
	     "When the enemy king has few escape squares, calculate every check to the end before choosing a quiet move.",
	     "Can I give check? Where can the king go after each check?",
	     {"Practise mate-in-1/2/3 puzzles and the standard patterns (back-rank, smothered).", "Whenever the enemy king has fewer than 3 free squares, calculate every check."}},
	    {"allowed_mate", "Allowing checkmate", "King safety: keep your defenders near the king and avoid pushing pawns in front of it without reason.", "i7-defence", "backRank",
	     "Before moving pieces or pawns near your king, ask which defender or escape square you are giving up. Keep the king's shelter intact.",
	     "Can my opponent check me after this move? What happens then?",
	     {"Study king-safety basics: castle early, keep the f/g/h pawns home, don't remove the king's last defenders.", "After each opponent move ask: can he check me? where? what happens then?"}},
	    {"bad_trade", "Bad exchanges", "Before trading, count what you give and what you get - and ask which pieces you want to keep.", "b2-values", "hangingPiece",
	     "Count the whole exchange before you start it: every capture and recapture on the square. Only start it if the final total favours you.",
	     "If we trade everything on that square, who comes out ahead?",
	     {"Practise counting attackers and defenders on a square before capturing.", "Learn the piece values (1-3-3-5-9) so counting is automatic."}},
	    {"king_safety", "King safety", "Castle early and keep your king's pawn shield intact.", "i7-defence", "backRank",
	     "A safe king lets you play the whole game confidently. Castle, keep the f/g/h pawns where they are, and do not open lines near your own king.",
	     "Is my king safe after this move? Which squares around it can be attacked?",
	     {"Castle by move 10 in every game.", "Before each pawn move near your king ask: does this weaken a square an enemy piece can use?"}},
	    {"opening", "Opening principles", "Opening: develop knights and bishops, control the center, castle by move ~10, don't move a piece twice without a reason.", "b5-opening", "mateIn1",
	     "Opening principles: control the centre with pawns, develop knights and bishops, castle early, and don't move the same piece twice or bring the queen out early.",
	     "Am I developing a new piece, fighting for the centre, or preparing to castle?",
	     {"Learn one simple repertoire for White and one answer to e4 and d4; aim to understand the ideas, not memorise lines.", "In every opening tick off: centre, develop, castle, connect rooks."}},
	    {"endgame", "Endgame technique", "Endgames: study king activity, passed pawns and basic rook endings (Lucena / Philidor).", "i8-kpk", "endgame",
	     "Endgame principles: activate your king, create and push passed pawns, keep rooks active (behind passed pawns, on open files).",
	     "Where should my king go? Do I have a passed pawn, and can my opponent stop it?",
	     {"Study king + pawn endgames (opposition, key squares) and the Lucena / Philidor rook endings.", "Practise converting a won endgame against the engine at low Elo."}},
	    {"positional", "Positional play", "Positional play: improve your worst piece, trade your bad pieces and keep your pawn structure healthy.", "i10-planning", "defence",
	     "Positional rule of thumb: improve your worst-placed piece, watch your opponent's plan, and avoid weakening pawn moves without a concrete reason.",
	     "Which of my pieces is worst placed, and how can I improve it?",
	     {"Replay your lost games and find the move where the evaluation first dropped.", "Before each move ask: which of my pieces is worst placed, and how can I improve it?"}},
	    {"conversion", "Converting a winning position", "When you are winning: trade pieces, keep your king safe, and take away your opponent's counterplay before pushing for more.", "a4-conversion", "endgame",
	     "When ahead, simplify and keep control: trade pieces (not pawns), avoid unnecessary risks, and ask what your opponent's best counter-chance is before every move.",
	     "I'm better - what is my opponent's only counter-chance and how do I stop it?",
	     {"Play out winning positions against the engine at low Elo until converting feels automatic.", "Before each move in a won position, ask: what is my opponent's best try?"}},
	};
	return T;
}
inline const ThemeInfo *themeInfo(const std::string &id) {
	for (auto &t : themeTable()) if (id == t.id) return &t;
	return nullptr;
}
inline std::string lessonFor(const std::string &theme) { auto t = themeInfo(theme); return t ? t->lessonText : themeInfo("positional")->lessonText; }
inline std::string themeAdvice(const std::string &t) { auto i = themeInfo(t); return i ? i->advice : ""; }
inline std::string themeTitle(const std::string &t) { auto i = themeInfo(t); return i ? i->title : t; }
inline std::vector<std::string> themeDrill(const std::string &t) {
	std::vector<std::string> v;
	auto i = themeInfo(t);
	if (!i) i = themeInfo("positional");
	for (auto *d : i->drills) v.push_back(d);
	return v;
}
inline std::string thinkPrompt(const std::string &t) { auto i = themeInfo(t); return i ? i->think : ""; }

// A general checklist the coach teaches in every mode
inline const std::vector<std::string> &thinkingChecklist() {
	static const std::vector<std::string> c = {
	    "What did my opponent's last move do? What is he threatening?",
	    "Which of my pieces are loose (attacked or undefended)?",
	    "What are all the checks, captures and threats I have - and he has?",
	    "Pick 2-3 candidate moves and look at his best reply to each.",
	    "Blunder check: after my move, what can he capture or check?",
	};
	return c;
}

} // namespace ch

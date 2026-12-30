// lessons.hpp - the structured curriculum. Pages are explanation (with an optional demo position that can be
// stepped through), practice (verified puzzles on exactly that theme) or a short quiz.
#pragma once
#include <string>
#include <vector>

namespace ch {

struct LPage {
	enum Kind { Text, Practice, Quiz } kind = Text;
	std::string title, body, fen;
	std::vector<std::string> demo;   // UCI moves played from `fen` when the student presses "Play the idea"
	std::vector<std::string> arrows; // "e2e4" pairs drawn on the board
	std::vector<std::string> marks;  // squares to highlight
	std::string theme;               // Practice: puzzle theme, Quiz: "concepts" / "positions"
	int count = 3;
};
struct Lesson {
	std::string id, title, blurb;
	int level = 0; // 0 beginner, 1 intermediate, 2 advanced
	std::vector<LPage> pages;
};

namespace lessons_detail {
inline LPage T(const char *title, const char *body, const char *fen = "", std::vector<std::string> demo = {}, std::vector<std::string> arrows = {}, std::vector<std::string> marks = {}) {
	LPage p;
	p.kind = LPage::Text; p.title = title; p.body = body; p.fen = fen; p.demo = demo; p.arrows = arrows; p.marks = marks;
	return p;
}
inline LPage P(const char *theme, int n, const char *title, const char *body) {
	LPage p;
	p.kind = LPage::Practice; p.theme = theme; p.count = n; p.title = title; p.body = body;
	return p;
}
inline LPage Qz(const char *kind, int n, const char *title = "Check your understanding") {
	LPage p;
	p.kind = LPage::Quiz; p.theme = kind; p.count = n; p.title = title;
	p.body = "A few questions on what you just learned.";
	return p;
}
static const char *START = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";
} // namespace lessons_detail

inline const std::vector<Lesson> &allLessons() {
	using namespace lessons_detail;
	static const std::vector<Lesson> L = {
	    // =============================================================== BEGINNER
	    {"b1-board", "The board and how pieces move", "Learn how every piece moves and captures.", 0, {
	        T("The board", "<p>Chess is played on 64 squares. Each player starts with <b>16 pieces</b>: 8 pawns, 2 rooks, 2 knights, 2 bishops, 1 queen and 1 king. White always moves first and the players alternate.</p><p><b>Tip:</b> click any piece on the board to see where it can move - the dots show its legal moves. Try it with a knight!</p><p>The queen starts on her own colour (white queen on a light square, black queen on a dark square).</p>", START),
	        T("Rook, bishop and queen", "<p>These three are <b>sliding pieces</b>: they move as far as they like in a straight line, but cannot jump over other pieces.</p><ul><li><b>Rook</b>: straight along ranks and files.</li><li><b>Bishop</b>: diagonals - each bishop stays on one colour of square for the whole game.</li><li><b>Queen</b>: both of the above. The strongest piece.</li></ul><p>Click the queen to see her moves.</p>", "7k/8/8/8/3Q4/8/8/K7 w - - 0 1"),
	        T("The knight", "<p>The knight moves in an <b>L-shape</b>: two squares one way, one square sideways. It is the only piece that <b>jumps over</b> others. Because its attack pattern is unusual it is great at <i>forks</i>.</p>", "7k/8/8/8/3N4/8/8/K7 w - - 0 1", {}, {"d4b3", "d4b5", "d4c2", "d4c6", "d4e2", "d4e6", "d4f3", "d4f5"}),
	        T("Pawns", "<p>Pawns move <b>forward one square</b> (or two on their first move) but <b>capture diagonally</b>. They never move backwards. A pawn that reaches the far side is <b>promoted</b>.</p><p>Here the e4 pawn can push to e5 or capture on d5.</p>", "k7/8/8/3p4/4P3/8/8/K7 w - - 0 1", {}, {"e4e5", "e4d5"}),
	        T("The king", "<p>The king moves <b>one square in any direction</b>. It can never move into check, and it is the piece you must protect at all costs - the game ends when it is checkmated.</p>", "7k/8/8/8/3K4/8/8/8 w - - 0 1"),
	        Qz("concepts", 5)}},

	    {"b2-values", "Piece values and trades", "Count material so you know when a trade is good.", 0, {
	        T("What are the pieces worth?", "<p>Players use points to compare material:</p><ul><li>Pawn = <b>1</b></li><li>Knight = <b>3</b></li><li>Bishop = <b>3</b></li><li>Rook = <b>5</b></li><li>Queen = <b>9</b></li><li>King = priceless</li></ul><p>The numbers are guides, not laws: a strong attack or a passed pawn can be worth more than the points say.</p>"),
	        T("Is the capture good?", "<p>Before you capture, count: <b>what do I win, and what can they take back?</b></p><p>Here the white queen can take the pawn on d5 - but a pawn on c6 protects it. You would win 1 point and lose 9. Never capture with a valuable piece onto a protected square for a cheap target.</p>", "4k3/8/2p5/3p4/8/8/8/3QK3 w - - 0 1", {}, {"d1d5", "c6d5"}),
	        T("Good trades and bad trades", "<p>A trade is <b>even</b> if the points match (knight for bishop, rook for rook). It is <b>good</b> if you win more than you give (a pawn takes a knight), and <b>bad</b> if you give more than you get (rook for a pawn).</p><p><b>Rules of thumb:</b></p><ul><li>When ahead in material, trade pieces.</li><li>When behind, avoid trades and look for tricks.</li><li>Two minor pieces are usually worth more than a rook and a pawn.</li></ul>"),
	        P("hangingPiece", 3, "Win the free piece", "Each position has an enemy piece you can take safely. Count first: is it protected?"),
	        Qz("positions", 4)}},

	    {"b3-checkmate", "Check, checkmate and stalemate", "How games are won - and the draw to avoid.", 0, {
	        T("Check", "<p>A king that is attacked is <b>in check</b>. You must respond immediately in one of three ways:</p><ol><li><b>Move</b> the king to a safe square,</li><li><b>Block</b> the attack with another piece,</li><li><b>Capture</b> the attacking piece.</li></ol>"),
	        T("Checkmate", "<p>If you are in check and none of the three answers works, it is <b>checkmate</b> and the game is over. Here is the famous <i>Scholar's Mate</i>: the queen on h5 and the bishop on c4 both aim at f7, which only the king protects. Press <b>Play the idea</b>.</p>", "r1bqkb1r/pppp1ppp/2n2n2/4p2Q/2B1P3/8/PPPP1PPP/RNB1K1NR w KQkq - 4 4", {"h5f7"}),
	        T("Stalemate", "<p>If the player to move is <b>not</b> in check but has <b>no legal move</b>, the game is a <b>draw</b> by stalemate. It is the classic way to throw away a won game!</p><p>In this position Black to move has no legal moves. The king is not attacked, but every square is covered.</p>", "7k/5Q2/6K1/8/8/8/8/8 b - - 0 1", {}, {"f7g8", "f7g7", "f7h7", "g6g7", "g6h7"}),
	        P("mateIn1", 3, "Find the checkmate", "Look at every check. Can the king escape, can you capture the checker, can you block?"),
	        Qz("concepts", 4)}},

	    {"b4-special", "Castling, en passant and promotion", "The three special moves.", 0, {
	        T("Castling", "<p>Castling moves the king two squares toward a rook, and the rook jumps to the other side of the king. It protects the king <i>and</i> activates a rook in a single move.</p><p><b>Conditions:</b> neither the king nor that rook has moved; no pieces between them; the king is not in check and does not pass through or land on an attacked square.</p>", "r3k2r/8/8/8/8/8/8/R3K2R w KQkq - 0 1", {"e1g1"}, {"e1g1", "e1c1"}),
	        T("En passant", "<p>If an enemy pawn jumps <b>two squares</b> and lands right beside your pawn, you may capture it <i>as if it had moved only one square</i>. You must do it <b>immediately</b> or the chance is gone.</p>", "4k3/8/8/3pP3/8/8/8/4K3 w - d6 0 1", {"e5d6"}, {"e5d6"}),
	        T("Promotion", "<p>A pawn that reaches the last rank <b>must</b> become a queen, rook, bishop or knight. Almost always you choose the queen - but watch for stalemate, and sometimes a knight is better because it gives check.</p>", "8/P6k/8/8/8/8/8/K7 w - - 0 1", {"a7a8q"}),
	        Qz("concepts", 3)}},

	    {"b5-opening", "Opening principles", "How to start a game well.", 0, {
	        T("Four simple rules", "<ol><li><b>Fight for the centre</b> (d4, e4, d5, e5) with pawns and pieces.</li><li><b>Develop</b> your knights and bishops - get every piece into the game.</li><li><b>Castle</b> early (usually by move 10) to protect your king.</li><li><b>Don't waste time:</b> avoid moving the same piece twice, or bringing the queen out early.</li></ol>"),
	        T("A model opening", "<p>The Italian Game follows every rule: 1.e4 and 2.Nf3 fight for the centre and develop, 3.Bc4 aims at f7, and castling comes next. Notice how Black mirrors it.</p>", "r1bqkbnr/pppp1ppp/2n5/4p3/2B1P3/5N2/PPPP1PPP/RNBQK2R b KQkq - 3 3", {}, {"c4f7", "f3e5"}),
	        T("What goes wrong: the early queen", "<p>After 1.e4 e5 2.Qh5? the queen comes out too soon. Black simply develops with <b>tempo</b> (threatening the queen): ...Nc6, ...g6, ...Nf6. White has wasted moves while Black develops. Press <b>Play the idea</b>.</p>", "rnbqkbnr/pppp1ppp/8/4p2Q/4P3/8/PPPP1PPP/RNB1KBNR b KQkq - 1 2", {"b8c6", "f1c4", "g7g6", "h5f3", "g8f6"}),
	        T("Use the opening book", "<p>When you review a game, the coach marks theory moves as <b>Book</b> and tells you the name of your opening and the idea behind it. If you leave theory, it shows what the main line played. You do <i>not</i> need to memorise lines - understand the ideas.</p>"),
	        Qz("concepts", 4)}},

	    {"b6-mates", "Basic checkmates", "Mating patterns every player must know.", 0, {
	        T("Queen and king", "<p>The queen cannot mate alone: the king must help. Here the white king on f6 protects g7, so Qg7 is checkmate.</p>", "7k/8/5K2/8/8/8/8/6Q1 w - - 0 1", {"g1g7"}),
	        T("Two rooks: the ladder", "<p>Two rooks mate by taking turns, one rank at a time, like climbing a ladder. First cut the king off, then push it to the edge. Press <b>Play the idea</b>.</p>", "6k1/8/8/8/8/8/R7/1R4K1 w - - 0 1", {"b1b7", "g8f8", "a2a8"}),
	        T("Smothered mate", "<p>A king surrounded by its own pieces can be mated by a knight, which attacks from a square no piece can block. The knight check on f7 is mate.</p>", "6rk/6pp/8/6N1/8/8/8/6K1 w - - 0 1", {"g5f7"}),
	        P("mateIn1", 4, "Mate in one", "Find the checkmating move."),
	        P("mateIn2", 2, "Mate in two", "Now look two moves ahead: give a check or a quiet move that cannot be stopped.")}},

	    {"b7-safety", "Don't hang pieces: the blunder check", "The single habit that stops most losses.", 0, {
	        T("Most games are decided by blunders", "<p>At every level below master, most games are lost to <b>simple oversights</b> - a piece left hanging, a threat missed. The good news: a short routine fixes it.</p><p>A piece is <b>hanging</b> when it is attacked and not protected (or protected only by something worth more than the attacker).</p>"),
	        T("The three-question blunder check", "<p>Before <i>every</i> move:</p><ol><li><b>What did my opponent's last move do?</b> What does it attack or threaten?</li><li><b>What does my move leave undefended?</b></li><li><b>After my move, what can my opponent capture - and does he have any checks?</b></li></ol><p>The coach calls this 'asking what the opponent threatens'. It takes five seconds and saves games.</p>"),
	        T("Counting attackers and defenders", "<p>If a piece is attacked twice and defended once, it will be lost. Count from the cheapest piece up: the side to capture first wins if the sequence of exchanges nets them material. A knight attacked by a pawn is in danger even if it is protected.</p>"),
	        P("hangingPiece", 4, "Spot the loose piece", "Find the piece you can win for free."),
	        Qz("positions", 4)}},

	    {"b8-forks", "Forks", "Attack two things at once.", 0, {
	        T("What is a fork?", "<p>A <b>fork</b> is one move that attacks two or more enemy pieces. The opponent can only save one. Knights are the classic forkers, but queens, pawns and even kings can fork.</p><p>Here the knight jumps to c7 with check and attacks the rook on a8 as well. Press <b>Play the idea</b>.</p>", "r3k3/8/8/3N4/8/8/8/4K3 w - - 0 1", {"d5c7", "e8d8", "c7a8"}),
	        T("How to find forks", "<ul><li>Look for two pieces of the enemy that a knight (or queen) could attack together.</li><li>A <b>check</b> that also attacks something wins it: the king must answer first.</li><li>Before forking, make sure the forking piece is safe on its new square.</li></ul>"),
	        P("fork", 4, "Find the fork", "Look for the move that attacks two valuable targets."),
	        Qz("positions", 3)}},

	    {"b9-pins", "Pins and skewers", "Using the line attack.", 0, {
	        T("The pin", "<p>A <b>pin</b> attacks a piece that cannot (or should not) move because a more valuable piece stands behind it on the same line. If the piece behind is the king, it is an <b>absolute pin</b>: the pinned piece cannot legally move at all. Here the knight on e7 is pinned to the king.</p>", "4k3/4n3/8/8/8/8/4R3/4K3 w - - 0 1", {}, {"e2e7", "e7e8"}),
	        T("A pin against the queen", "<p>When a piece is pinned to something valuable but not the king (a <i>relative pin</i>), it can still move - but it would lose the piece behind it. Bg5 pins the knight on f6 to the queen on d8.</p>", "rnbqkb1r/pppp1ppp/4pn2/6B1/3P4/8/PPP1PPPP/RN1QKBNR w KQkq - 0 3", {}, {"g5f6", "f6d8"}),
	        T("The skewer", "<p>A <b>skewer</b> is a pin in reverse: you attack a <i>valuable</i> piece, it must move, and you win the piece behind it. Look for kings and queens lined up with other pieces on a rank, file or diagonal.</p>"),
	        P("pin", 3, "Use the pin", "Find the move that exploits the pinned piece."),
	        P("skewer", 2, "Skewer", "Attack the valuable piece so the one behind falls.")}},

	    {"b10-discovered", "Discovered attacks and back-rank mates", "Moves that reveal a second attack.", 0, {
	        T("Discovered attack", "<p>When one piece moves out of the way, a piece behind it attacks. If the moved piece also makes a threat, you create <b>two threats at once</b>. A <b>discovered check</b> is especially strong because the opponent must answer the check.</p><p>Here Bxh7+ captures the queen and also uncovers the rook's check on e8.</p>", "4k3/7q/8/8/4B3/8/8/4RK2 w - - 0 1", {"e4h7"}),
	        T("The back-rank mate", "<p>A king stuck on its first rank behind its own pawns is easy prey for a rook or queen. Protect yourself by making <b>luft</b> (a flight square) - one pawn move like h3 is enough.</p>", "6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1", {"d1d8"}),
	        P("discovered", 3, "Discover the attack", "Move the piece that uncovers a second attack."),
	        P("backRank", 2, "Back-rank tactics", "Exploit a king with no escape square."),
	        Qz("concepts", 4)}},

	    // =============================================================== INTERMEDIATE
	    {"i1-tactics2", "More tactics: deflection, decoy, overload, zwischenzug", "Four ideas that win material.", 1, {
	        T("Deflection and decoy", "<p>A <b>deflection</b> drags a defender away from its post (often with a sacrifice) so something else falls. A <b>decoy</b> lures an enemy piece (often the king) to a bad square. In both cases ask: <i>which piece is doing the defending, and can I force it away?</i></p>"),
	        T("Overload and removing the defender", "<p>An <b>overloaded</b> piece guards two things at once; attack one and the other drops. Similarly you can <b>remove the defender</b> by capturing it, then take what it guarded. Always list what each enemy piece protects.</p>"),
	        T("The in-between move (zwischenzug)", "<p>Before making the 'obvious' recapture, check for an <b>intermediate move</b> - usually a check or a bigger threat - that improves your position first. Likewise, when your opponent recaptures, ask whether he can do something better."),
	        P("sacrifice", 3, "Sacrificial tactics", "The key move gives something up first. Look at checks and captures."),
	        P("tactic", 4, "Mixed tactics", "Find the winning idea.")}},

	    {"i2-calc", "Calculating variations", "A method for thinking ahead without getting lost.", 1, {
	        T("Candidate moves", "<p>List <b>2-4 candidate moves</b> before you decide. Always begin with <b>forcing moves</b>: checks, captures, threats. They limit the opponent's options and are the easiest to calculate.</p>"),
	        T("The method", "<ol><li>Pick a candidate. Play it in your head.</li><li>Find the opponent's <b>best</b> reply (not the one you hope for).</li><li>Continue until the position is quiet (no captures or checks pending).</li><li>Evaluate: material, king safety, activity.</li><li>Compare candidates and choose.</li></ol><p>Common error: stopping the calculation in the middle of an exchange.</p>"),
	        T("Trust but verify", "<p>When something looks too good - a free queen - search for the trap: what check, capture or threat does the opponent have <i>after</i> you take? The coach's 'Great' and 'Brilliant' labels often mark positions where the engine saw a deeper idea than the obvious one.</p>"),
	        P("mateIn2", 3, "Calculate to mate", "Calculate every forcing line to the end."),
	        P("tactic", 3, "Calculate the tactic", "Find the best sequence.")}},

	    {"i3-pawns", "Pawn structure", "The skeleton of the position.", 1, {
	        T("Isolated pawn", "<p>An <b>isolated pawn</b> has no friendly pawn on an adjacent file, so pawns can never protect it. Pieces must guard it - a weakness in the endgame, but it often gives active piece play in the middlegame. Black's d5 pawn here is isolated.</p>", "4k3/pp3ppp/8/3p4/8/8/PP3PPP/4K3 w - - 0 1", {}, {}, {"d5"}),
	        T("Doubled pawns", "<p><b>Doubled pawns</b> (two on one file) cannot protect each other and are harder to advance. Don't accept them without compensation (an open file or the bishop pair).</p>", "4k3/pp3ppp/8/8/8/2P5/2P2PPP/4K3 w - - 0 1", {}, {}, {"c3", "c2"}),
	        T("Passed pawns", "<p>A <b>passed pawn</b> has no enemy pawn in front of it on its file or the adjacent files. It can run to promotion, so the enemy must always watch it. 'A passed pawn is a criminal which should be kept under lock and key' - Nimzowitsch. The best blockader is usually a knight.</p>", "4k3/pp3ppp/8/3P4/8/8/PP3PPP/4K3 w - - 0 1", {}, {}, {"d5"}),
	        T("Pawn chains and breaks", "<p>Pawns connected diagonally form a <b>chain</b>. Attack it at its <b>base</b>. A <b>pawn break</b> (e.g. ...c5 or ...f5) challenges the opponent's structure and opens lines - choose the break that helps your pieces."),
	        Qz("concepts", 4)}},

	    {"i4-pieces", "Knights, bishops and outposts", "Where do the minor pieces belong?", 1, {
	        T("Knight outposts", "<p>A knight on an <b>outpost</b> - a square no enemy pawn can attack, preferably protected by your own pawn - is a monster. The d5 knight here cannot be kicked away by pawns because Black has no c- or e-pawns.</p>", "4k3/pp3ppp/8/3N4/2P1P3/8/PP3PPP/4K3 w - - 0 1", {}, {}, {"d5"}),
	        T("Good and bad bishops", "<p>A bishop is <b>bad</b> if your own pawns stand on its colour of squares and block it. Keep pawns on the opposite colour. In open positions the <b>bishop pair</b> (both bishops) is a lasting advantage; in closed positions knights are often better.</p>"),
	        T("Piece activity", "<p>Ask of every piece: <b>how many useful squares does it control?</b> Improve your worst piece before launching an attack. The coach's 'piece activity' comments compare how many moves your pieces have after different choices.</p>"),
	        Qz("concepts", 4)}},

	    {"i5-files", "Rooks, open files and the 7th rank", "Where rooks belong.", 1, {
	        T("Open and semi-open files", "<p>An <b>open file</b> has no pawns; a <b>semi-open file</b> has only enemy pawns. Rooks belong there: they attack, and can invade. <b>Double your rooks</b> on the file for extra power.</p>", "4k3/ppp2ppp/8/8/8/8/PPP2PPP/3RK3 w - - 0 1", {"d1d7"}, {"d1d8"}),
	        T("The seventh rank", "<p>A rook on the <b>7th rank</b> (the opponent's second rank) attacks pawns from behind and pins the king to the back rank. It is often worth a pawn.</p>"),
	        P("endgame", 3, "Rook endgame tactics", "Activity decides."),
	        Qz("concepts", 3)}},

	    {"i6-attack", "Attacking the king", "How to build a mating attack.", 1, {
	        T("When to attack", "<p>Attack the king when you have an advantage elsewhere (development, centre control) <b>and</b> the enemy king is short of defenders. Don't attack just because you can - an attack launched without enough pieces fizzles.</p>"),
	        T("The ingredients", "<ul><li>Bring <b>more attackers than defenders</b> to the king's side.</li><li>Open lines (files and diagonals) toward the king.</li><li>Look for sacrifices only if you can calculate to the end.</li><li>Typical weak squares: f7/f2, h7/h2 and the squares around a fianchetto.</li></ul>"),
	        T("The golden rule", "<p>Count the forcing moves. If every defence is covered by a forcing line, go ahead; if one defence refutes the idea, don't. Brilliant sacrifices in this app are the ones the engine confirms."),
	        P("mate", 3, "Mating attacks", "Find the forced checkmate."),
	        P("sacrifice", 2, "Winning sacrifices", "Give something to get more.")}},

	    {"i7-defence", "King safety and defence", "Don't get mated.", 1, {
	        T("Keep the shelter", "<p>Pawns in front of a castled king are its shield. Every pawn move there (f, g, h pawns) creates weaknesses that attackers will use. Don't push them without a concrete reason. Keep the defenders (knight on f6/f3, bishop on e7/e2) near the king."),
	        T("How to defend", "<ol><li>Identify the <b>attacker's main idea</b>.</li><li>Trade off the attacking pieces (especially the queen).</li><li>Counter-attack in the centre if the king is safe enough.</li><li>Never remove the last defender of a key square.</li></ol>"),
	        P("backRank", 2, "Avoid back-rank disasters", ""),
	        P("hangingPiece", 3, "Stay alert", "Always check what the opponent is threatening.")}},

	    {"i8-kpk", "King and pawn endgames", "Opposition and key squares.", 1, {
	        T("The king is a fighting piece", "<p>In endgames, bring your king toward the centre and the action. King activity often decides the game."),
	        T("Opposition", "<p>The kings stand on the same file with <b>one square between them</b>. The side that does <b>not</b> have to move has the <b>opposition</b> and can push the enemy king back. Here White is to move, so Black has the opposition: White's king cannot advance on e4.</p>", "8/8/8/4k3/8/4K3/8/8 w - - 0 1", {}, {}, {"e4"}),
	        T("Zugzwang", "<p><b>Zugzwang</b> means every move you can make makes your position worse - but you must move. It is the core of K+P endgames and also appears with pieces. The side that wins the opposition forces the other king to give way."),
	        P("endgame", 4, "Endgame technique", "Activate the king and use the pawn."),
	        Qz("concepts", 3)}},

	    {"i9-rook-endings", "Rook endgames: Lucena and Philidor", "The two positions every player should know.", 1, {
	        T("Lucena: how to win", "<p>With a pawn on the 7th rank and your king in front of it, build a <b>bridge</b>: put the rook on the 4th rank to shield your king from checks. Press <b>Play the idea</b> to see the full winning method.</p>", "1K1k4/1P6/8/8/8/8/r7/2R5 w - - 0 1", {"c1d1", "d8e7", "d1d4", "a2a1", "b8c7", "a1c1", "c7b6", "c1b1", "b6c6", "b1c1", "c6b5", "c1b1", "d4b4"}),
	        T("Philidor: how to draw", "<p>When defending, put your rook on the <b>third rank</b> (from your side) to stop the enemy king advancing. When the pawn reaches that rank, switch to the back and check from behind. 'Rooks belong behind passed pawns' - yours or your enemy's.</p>"),
	        P("endgame", 3, "Rook endgames", "Use rook activity."),
	        Qz("concepts", 3)}},

	    {"i10-planning", "Making a plan", "What to do when there is no tactic.", 1, {
	        T("A plan in four steps", "<ol><li><b>Evaluate</b> the position: material, king safety, piece activity, pawn structure.</li><li>Find <b>weaknesses</b> (yours and theirs).</li><li>Improve your <b>worst piece</b>.</li><li>Create threats against the weakest enemy target; ask what the opponent wants and stop it.</li></ol>"),
	        T("Typical plans", "<ul><li><b>Minority attack:</b> attack with fewer pawns to create a weakness.</li><li><b>Open a file</b> for your rooks.</li><li><b>Trade</b> your bad pieces, keep your good ones.</li><li><b>Create a passed pawn</b> and support it.</li></ul>"),
	        Qz("concepts", 4)}},

	    // =============================================================== ADVANCED
	    {"a1-initiative", "Initiative and tempo", "Keep the opponent busy.", 2, {
	        T("What is the initiative?", "<p>You have the <b>initiative</b> when your moves create threats so your opponent has to respond - never getting time for his own plans. It is a dynamic advantage and perishable: use it before it fades. Typical sources: lead in development, open lines toward the king, a safer king."),
	        T("Using it", "<p>Keep making threats, and prefer forcing moves. If you must slow down, convert the initiative into something permanent: a pawn, a better structure, a safer king."),
	        P("sacrifice", 3, "Initiative tactics", ""),
	        Qz("concepts", 3)}},

	    {"a2-prophylaxis", "Prophylaxis", "Stopping the opponent's plan.", 2, {
	        T("Ask 'what does he want?'", "<p>Before choosing a move, ask what your opponent wants to do next. If you can stop it with a useful move - a quiet improving move that also takes away his best idea - do it. This is <b>prophylaxis</b>; Petrosian and Karpov built careers on it."),
	        T("Typical prophylactic moves", "<ul><li>A rook lift or king step that takes away a check.</li><li>A pawn move that stops a knight reaching an outpost.</li><li>Trading off the opponent's most active piece.</li></ul>"),
	        Qz("concepts", 3)}},

	    {"a3-exsac", "Exchange and positional sacrifices", "Giving material for lasting compensation.", 2, {
	        T("The exchange sacrifice", "<p>Giving a rook for a bishop or knight costs about <b>2 points</b> ('the exchange'). It is worth it when you get: a dominating minor piece, passed pawns, a safer king or the initiative. Strong players use it to destroy a pawn shield or fix a weakness."),
	        T("Soundness check", "<p>Ask: 'What exactly do I get?' If the answer is vague, the sacrifice is probably unsound. The coach's <b>Brilliant</b> label requires that the engine confirms the sacrifice, you remain at least equal, and the line is not trivial."),
	        P("sacrifice", 3, "Sacrificial combinations", ""),
	        Qz("concepts", 3)}},

	    {"a4-conversion", "Converting an advantage", "Technique when you are winning.", 2, {
	        T("Take away counterplay first", "<p>When winning, the main risk is <b>counterplay</b>. Before pushing, ask: what is my opponent's best try? Stop it, trade pieces (not pawns), put the king in safety, then advance. A slow, safe win is a win."),
	        T("Technique checklist", "<ul><li>Trade pieces, especially the opponent's active ones.</li><li>Create a second weakness to overload the defence.</li><li>Don't hurry: no need for risks.</li><li>Beware stalemate tricks.</li></ul>"),
	        P("endgame", 3, "Convert the endgame", ""),
	        Qz("concepts", 3)}},

	    {"a5-imbalances", "Imbalances and long-term planning", "Static versus dynamic factors.", 2, {
	        T("Reading the position", "<p>Chess strategy is about <b>imbalances</b> (Silman): minor-piece differences, pawn structure, space, material, control of key squares, development lead, initiative. <b>Static</b> advantages (structure, extra pawn) last; <b>dynamic</b> ones (initiative, development) fade - convert them in time."),
	        T("A practical approach", "<p>Find the biggest imbalance in favour of you and build the plan around it. If your opponent has the imbalance, aim to neutralise or trade it."),
	        Qz("concepts", 3)}},
	};
	return L;
}
inline const Lesson *findLesson(const std::string &id) {
	for (auto &l : allLessons()) if (l.id == id) return &l;
	return nullptr;
}

} // namespace ch

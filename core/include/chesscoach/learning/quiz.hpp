// quiz.hpp - quiz questions: a hand-written concept bank plus questions generated from verified positions.
#pragma once
#include "puzzles.hpp"

namespace ch {

struct QuizQ {
	std::string topic, prompt, fen, explain, lesson;
	std::vector<std::string> options;
	int correct = 0;
	int level = 0; // 0 beginner .. 2 advanced
};

inline std::vector<QuizQ> conceptBank() {
	auto Q = [](int lvl, const char *topic, const char *prompt, std::vector<const char *> opts, int correct, const char *explain, const char *lesson = "") {
		QuizQ q;
		q.level = lvl; q.topic = topic; q.prompt = prompt; q.correct = correct; q.explain = explain; q.lesson = lesson;
		for (auto *o : opts) q.options.push_back(o);
		return q;
	};
	return {
	    // ---------------- beginner
	    Q(0, "Basics", "How many points is a rook worth?", {"3", "5", "7", "9"}, 1, "Pawn 1, knight 3, bishop 3, rook 5, queen 9. These numbers help you judge trades.", "b2-values"),
	    Q(0, "Basics", "Which piece can jump over other pieces?", {"Bishop", "Rook", "Knight", "Queen"}, 2, "Only the knight jumps. Bishops, rooks and queens are blocked by anything in their way.", "b1-board"),
	    Q(0, "Basics", "What is the goal of the game?", {"Capture the most pieces", "Checkmate the enemy king", "Get a pawn to the other side", "Trade the queens"}, 1, "You win by checkmating the king: it is attacked and has no way out. Material only matters because it helps you do that.", "b3-checkmate"),
	    Q(0, "Basics", "What is stalemate?", {"The king is in check and cannot escape", "The player to move is not in check but has no legal move", "Both players repeat moves", "One player runs out of time"}, 1, "Stalemate is a draw. Be careful when you are far ahead: always leave your opponent a legal move unless it is checkmate.", "b3-checkmate"),
	    Q(0, "Special moves", "You cannot castle if...", {"your queen has moved", "your king has already moved", "your opponent has castled", "you have a pawn on e4"}, 1, "Castling is lost if the king or that rook has moved, if the king is in check, or if it must cross or land on an attacked square.", "b4-special"),
	    Q(0, "Special moves", "En passant can only be played...", {"at any time against any pawn", "immediately after an enemy pawn moves two squares past your pawn", "by a king", "on the first move of the game"}, 1, "If an enemy pawn jumps two squares and lands beside your pawn, you may capture it as if it had moved one square - but only on the very next move.", "b4-special"),
	    Q(0, "Opening", "Which is a good opening principle?", {"Move the queen out early", "Develop knights and bishops and castle", "Move the same piece many times", "Push all the pawns on one wing"}, 1, "Develop your pieces, fight for the centre and castle. An early queen can be chased around, wasting time.", "b5-opening"),
	    Q(0, "Opening", "Which four squares form the centre?", {"a1, a8, h1, h8", "d4, e4, d5, e5", "b2, b7, g2, g7", "c3, c6, f3, f6"}, 1, "Pieces on or aiming at d4, e4, d5, e5 control the most squares and reach both wings quickly.", "b5-opening"),
	    Q(0, "Safety", "What is a 'hanging' piece?", {"A piece that has not moved", "A piece that is attacked and not protected", "A piece on the edge", "A pinned piece"}, 1, "A hanging piece can be captured for free. Before every move, check that none of yours is hanging.", "b7-safety"),
	    Q(0, "Safety", "What is the very first thing to ask after your opponent moves?", {"Can I castle?", "What does that move threaten?", "Where is my queen?", "How many pawns do I have?"}, 1, "Most beginner losses come from ignoring the opponent's last move. Always look at what it attacks.", "b7-safety"),
	    Q(0, "Tactics", "What is a fork?", {"Two pawns on one file", "One piece attacking two or more targets at once", "A piece trapped in the corner", "Capturing with two pieces"}, 1, "A fork attacks two things; the opponent can only save one. Knights are especially good at it because their attack pattern is unusual.", "b8-forks"),
	    Q(0, "Tactics", "A piece that is pinned to the king...", {"can move anywhere", "cannot legally move off the line", "is captured automatically", "can only capture"}, 1, "An absolute pin: moving the pinned piece would expose your own king to check, which is illegal.", "b9-pins"),
	    Q(0, "Tactics", "Scholar's mate attacks which square?", {"e5", "f7 (or f2)", "a1", "d4"}, 1, "f7 is protected only by the king at the start. Queen and bishop together can mate there - defend with ...Nf6 or ...g6.", "b6-mates"),
	    Q(0, "Mates", "How do you prevent a back-rank mate?", {"Move the king to the centre", "Make 'luft': a flight square, e.g. play h3", "Trade all the pawns", "Never castle"}, 1, "A single pawn move gives the king an escape square so a rook check on the back rank is not mate.", "b10-discovered"),
	    Q(0, "Basics", "A pawn that reaches the last rank can become...", {"only a queen", "a queen, rook, bishop or knight", "a king", "nothing - it stays a pawn"}, 1, "Promotion is usually to a queen, but sometimes a knight is better (for a check or to avoid stalemate).", "b4-special"),
	    Q(0, "Basics", "A bishop...", {"moves like a knight", "stays on one colour of squares forever", "can change colour once", "moves one square only"}, 1, "A light-squared bishop never touches a dark square. That is why two bishops (the bishop pair) cover everything.", "b1-board"),
	    Q(0, "Endgame", "In a basic endgame with a rook or queen, what must you watch for?", {"Stalemate", "En passant", "Castling", "Promotion"}, 0, "When you have a lot of material and the opponent's king has few squares, one careless move can be a stalemate draw.", "b6-mates"),
	    // ---------------- intermediate
	    Q(1, "Pawns", "What is an isolated pawn?", {"A pawn that is blocked", "A pawn with no friendly pawns on adjacent files", "A pawn on the 7th rank", "The a-pawn"}, 1, "It cannot be protected by pawns, so pieces must defend it. It is a long-term weakness - but it also gives active piece play.", "i3-pawns"),
	    Q(1, "Pawns", "Why are doubled pawns usually weak?", {"They cannot protect each other and are harder to advance", "They are worth only half a point each", "They are always attacked", "They block the bishop"}, 0, "Doubled pawns control fewer squares and cannot protect one another. Sometimes the open file they give is worth it.", "i3-pawns"),
	    Q(1, "Pieces", "What is a knight outpost?", {"A square on the edge", "A square that no enemy pawn can attack, ideally protected by your pawn", "A fork square", "The starting square"}, 1, "A knight on a protected outpost deep in enemy territory is very hard to dislodge.", "i4-pieces"),
	    Q(1, "Pieces", "A 'good' bishop is one whose own pawns are...", {"on the same colour as the bishop", "on the opposite colour from the bishop", "all on one wing", "absent"}, 1, "Pawns on the same colour block the bishop. Keep your pawn chain on the other colour.", "i4-pieces"),
	    Q(1, "Pieces", "When is the bishop pair most valuable?", {"In closed positions", "In open positions with pawns on both wings", "Never", "Only in the opening"}, 1, "Two bishops cover both colours and long diagonals; open positions let them work.", "i4-pieces"),
	    Q(1, "Files", "Where does a rook want to be?", {"In the corner", "On an open or semi-open file, or the 7th rank", "Next to the king", "Behind its own pawns"}, 1, "Rooks need open lines. Doubling rooks on an open file or reaching the 7th rank is often decisive.", "i5-files"),
	    Q(1, "Tactics", "What is a zwischenzug?", {"A quiet pawn move", "An in-between move played before the expected recapture", "A draw offer", "A castling move"}, 1, "Instead of the obvious recapture you first insert a forcing move (usually a check) - and then recapture with a better version.", "i1-tactics2"),
	    Q(1, "Tactics", "An 'overloaded' defender is...", {"a piece with two jobs", "a piece with too many pawns around it", "a piece that moved twice", "a trapped queen"}, 0, "If the defender has to guard two things, attack one - the other falls.", "i1-tactics2"),
	    Q(1, "Strategy", "When you are ahead in material, you should generally...", {"trade pawns", "trade pieces", "avoid all trades", "attack at any cost"}, 1, "Trading pieces reduces counterplay and makes your extra material count more. Keep the pawns.", "a4-conversion"),
	    Q(1, "Calculation", "Why look at forcing moves (checks, captures, threats) first?", {"They are always best", "They limit the opponent's replies, so they are easier to calculate", "They look nicer", "The engine plays them"}, 1, "Forcing moves narrow the tree. Tactics are almost always hidden in forcing moves.", "i2-calc"),
	    Q(1, "Endgame", "The opposition in a king and pawn ending means...", {"kings facing each other with one square between, and the side NOT to move has it", "kings on the same colour", "the king in front of the pawn", "kings in opposite corners"}, 0, "Having the opposition lets your king step forward and push the enemy king back. It decides most K+P endings.", "i8-kpk"),
	    Q(1, "Endgame", "The Lucena position is a method to...", {"draw a rook ending", "win a rook ending with a pawn on the 7th (build a bridge)", "mate with two bishops", "promote a rook pawn"}, 1, "The stronger side shelters the king from checks by building a 'bridge' on the 4th rank.", "i9-rook-endings"),
	    Q(1, "Endgame", "In the Philidor defence of rook endings, the defender...", {"keeps the rook on the third rank to stop the enemy king advancing", "attacks the pawn from behind at once", "gives up the rook", "pushes the pawns"}, 0, "Rook on the third rank (from the defender's side), then switch to checks from behind once the pawn reaches that rank.", "i9-rook-endings"),
	    Q(1, "Endgame", "Which piece is usually best at blockading a passed pawn?", {"Bishop", "Knight", "Queen", "King"}, 1, "A blockading knight cannot be driven away by the pawn and loses little power when blocked.", "i3-pawns"),
	    Q(1, "Strategy", "A 'minority attack' means...", {"attacking with fewer pawns to create a weakness in the enemy structure", "attacking with fewer pieces", "a pawn storm with all pawns", "a sacrifice"}, 0, "Typical in the Queen's Gambit Exchange: two queenside pawns attack three to leave an isolated or backward pawn.", "i10-planning"),
	    Q(1, "Opening", "What do you gain by castling early?", {"Material", "King safety and a rook joining the centre", "A free tempo for attack", "A passed pawn"}, 1, "The king reaches safety behind its pawns and the rook leaves the corner.", "b5-opening"),
	    // ---------------- advanced
	    Q(2, "Strategy", "What is prophylaxis?", {"A sacrifice for the initiative", "A move that prevents the opponent's plan before it starts", "A pawn break", "An endgame technique"}, 1, "Ask 'what does my opponent want?' and make that harder. Petrosian and Karpov were masters.", "a2-prophylaxis"),
	    Q(2, "Strategy", "Which advantage is most permanent?", {"The initiative", "A lead in development", "A favourable pawn structure / extra pawn", "The move"}, 2, "Dynamic assets (initiative, development) fade; structural ones last. Convert dynamic advantages into static ones in time.", "a5-imbalances"),
	    Q(2, "Sacrifices", "An exchange sacrifice (rook for bishop or knight) gives up roughly...", {"nothing", "2 points of material, so it needs concrete compensation", "5 points", "9 points"}, 1, "Typical compensation: a dominating minor piece, pawns, a safer king, or an initiative.", "a3-exsac"),
	    Q(2, "Strategy", "What does the 'initiative' mean?", {"Having more material", "Making threats so the opponent must respond, with no time for their own plans", "Having the white pieces", "Being ahead on the clock"}, 1, "Use it or lose it: initiative is temporary, so cash it in for something concrete.", "a1-initiative"),
	    Q(2, "Endgame", "Zugzwang most often decides...", {"openings", "endgames, where every move can worsen the position", "positions with queens", "gambits"}, 1, "In reduced-material positions you often wish you could pass; the side forced to move loses.", "i8-kpk"),
	    Q(2, "Endgame", "King + bishop + rook pawn vs king is drawn when...", {"the bishop is the wrong colour for the promotion square and the defender reaches the corner", "always", "never", "the pawn is on the 5th"}, 0, "The 'wrong-coloured bishop' draw: the corner square cannot be attacked by the bishop, so the defending king hides there.", ""),
	    Q(2, "Conversion", "Before pushing for more when you are winning, you should...", {"sacrifice something", "ask what the opponent's best counter-chance is and remove it", "play faster", "offer a draw"}, 1, "Technique = take away counterplay first. This is the heart of Capablanca-style conversion.", "a4-conversion"),
	    Q(2, "Calculation", "Why does the engine sometimes prefer a quiet move over a winning-looking capture?", {"It is random", "The capture may allow a stronger counter-tactic or lose to a zwischenzug; calculation beats appearance", "It dislikes captures", "Quiet moves are always best"}, 1, "Never judge a move only by what it wins. Check the opponent's best reply, including checks and in-between moves.", "i2-calc"),
	};
}

// -------- generated questions from verified positions
inline std::string shuffleIn(std::vector<std::string> &opts, const std::string &correct, std::mt19937 &rng) {
	std::shuffle(opts.begin(), opts.end(), rng);
	return correct;
}

inline bool bestMoveQuestion(const Puzzle &p, std::mt19937 &rng, QuizQ &q) {
	Position pos;
	if (!pos.setFen(p.fen) || p.sol.empty()) return false;
	Move m;
	if (!findLegal(pos, p.sol[0], m)) return false;
	std::string right = pos.san(m);
	std::vector<std::string> pool;
	auto ms = pos.legal();
	std::shuffle(ms.begin(), ms.end(), rng);
	// plausible distractors first: captures, checks, other piece moves
	for (int pass = 0; pass < 2 && pool.size() < 3; pass++)
		for (auto &x : ms) {
			if (x == m) continue;
			bool plausible = capturedType(pos, x) || pos.after(x).inCheck();
			if ((pass == 0) != plausible) continue;
			std::string s = pos.san(x);
			if (std::find(pool.begin(), pool.end(), s) == pool.end() && s != right) pool.push_back(s);
			if (pool.size() >= 3) break;
		}
	if (pool.size() < 3) return false;
	q.options = pool;
	q.options.push_back(right);
	std::shuffle(q.options.begin(), q.options.end(), rng);
	q.correct = (int)(std::find(q.options.begin(), q.options.end(), right) - q.options.begin());
	q.fen = p.fen;
	q.topic = "Tactics";
	q.prompt = std::string(pos.stm == WHITE ? "White" : "Black") + " to move. What is the best move?";
	auto ex = explainSolution(p, true);
	q.explain = ex.empty() ? "" : ex[0];
	q.level = p.rating < 900 ? 0 : (p.rating < 1250 ? 1 : 2);
	return true;
}

inline bool themeQuestion(const Puzzle &p, std::mt19937 &rng, QuizQ &q) {
	static const std::vector<std::pair<std::string, std::string>> T = {{"fork", "A fork"}, {"pin", "A pin"}, {"skewer", "A skewer"}, {"discovered", "A discovered attack"}, {"backRank", "A back-rank mate"}, {"hangingPiece", "Winning a hanging piece"}, {"promotion", "Pawn promotion"}, {"smothered", "A smothered mate"}};
	std::string right, rightLabel;
	for (auto &t : T) if (p.hasTheme(t.first)) { right = t.first; rightLabel = t.second; break; }
	if (right.empty()) return false;
	std::vector<std::string> opts{rightLabel};
	auto sh = T;
	std::shuffle(sh.begin(), sh.end(), rng);
	for (auto &t : sh) if (t.first != right && !p.hasTheme(t.first) && opts.size() < 4) opts.push_back(t.second);
	std::shuffle(opts.begin(), opts.end(), rng);
	q.options = opts;
	q.correct = (int)(std::find(opts.begin(), opts.end(), rightLabel) - opts.begin());
	q.fen = p.fen;
	q.topic = "Tactics";
	Position pos;
	pos.setFen(p.fen);
	q.prompt = std::string(pos.stm == WHITE ? "White" : "Black") + " to move and wins. Which idea does the winning move use?";
	auto ex = explainSolution(p, true);
	q.explain = (ex.empty() ? "" : ex[0]) + " " + puzzleThemeHint(right);
	q.level = p.rating < 900 ? 0 : 1;
	return true;
}

inline bool freePieceQuestion(const Puzzle &p, std::mt19937 &rng, QuizQ &q) {
	Position pos;
	if (!pos.setFen(p.fen) || p.sol.empty() || !p.hasTheme("hangingPiece")) return false;
	Move m;
	if (!findLegal(pos, p.sol[0], m) || !capturedType(pos, m) || see(pos, m) < 3) return false;
	std::vector<std::string> opts;
	std::string right = sqName(m.to);
	std::vector<int> others;
	for (int s = 0; s < 64; s++) if (pos.b[s] && colorOf(pos.b[s]) != pos.stm && typeOf(pos.b[s]) != KING && s != m.to) others.push_back(s);
	if (others.size() < 3) return false;
	std::shuffle(others.begin(), others.end(), rng);
	auto label = [&](int s) { return std::string(pieceName(typeOf(pos.b[s]))) + " on " + sqName(s); };
	opts.push_back(label(m.to));
	for (int i = 0; i < 3; i++) opts.push_back(label(others[i]));
	std::string correct = opts[0];
	std::shuffle(opts.begin(), opts.end(), rng);
	q.options = opts;
	q.correct = (int)(std::find(opts.begin(), opts.end(), correct) - opts.begin());
	q.fen = p.fen;
	q.topic = "Safety";
	q.prompt = std::string(pos.stm == WHITE ? "White" : "Black") + " to move. Which enemy piece can be captured profitably?";
	q.explain = "The " + correct + " can be taken (" + pos.san(m) + ") and the exchange wins material. This is the same check you should run on your own pieces before every move.";
	q.lesson = "b7-safety";
	q.level = 0;
	return true;
}

inline bool materialQuestion(const Puzzle &p, std::mt19937 &rng, QuizQ &q) {
	Position pos;
	if (!pos.setFen(p.fen)) return false;
	int d = matDiff(pos, WHITE);
	auto txt = [](int v) { return v == 0 ? std::string("Material is equal") : std::string(v > 0 ? "White" : "Black") + " is ahead by " + std::to_string(std::abs(v)) + " point" + (std::abs(v) == 1 ? "" : "s"); };
	std::vector<int> vals{d};
	for (int dv : {1, -1, 2, -2, 3, -3}) {
		int c = d + dv;
		if (std::find(vals.begin(), vals.end(), c) == vals.end() && vals.size() < 4) vals.push_back(c);
	}
	std::shuffle(vals.begin(), vals.end(), rng);
	for (int v : vals) q.options.push_back(txt(v));
	q.correct = (int)(std::find(vals.begin(), vals.end(), d) - vals.begin());
	q.fen = p.fen;
	q.topic = "Material";
	q.prompt = "Count the material (pawn 1, knight 3, bishop 3, rook 5, queen 9). Who is ahead?";
	auto total = [&](int c) { int t = 0; for (int i = 0; i < 64; i++) if (pos.b[i] && colorOf(pos.b[i]) == c) t += pieceValue(typeOf(pos.b[i])); return t; };
	q.explain = "Add up each side's pieces (kings do not count): White has " + std::to_string(total(WHITE)) + " points, Black has " + std::to_string(total(BLACK)) + " points.";
	q.lesson = "b2-values";
	q.level = 0;
	return true;
}

// kind: "mixed", "concepts", "tactics", "positions"
inline std::vector<QuizQ> makeQuiz(const std::string &kind, int count, int level, std::mt19937 &rng) {
	std::vector<QuizQ> out;
	std::vector<QuizQ> concepts;
	for (auto &q : conceptBank()) if (q.level <= level && q.level >= std::max(0, level - 1)) concepts.push_back(q);
	if (concepts.size() < 5) concepts = conceptBank();
	std::shuffle(concepts.begin(), concepts.end(), rng);
	std::vector<const Puzzle *> pz;
	for (auto &p : builtinPuzzles()) pz.push_back(&p);
	std::shuffle(pz.begin(), pz.end(), rng);
	size_t ci = 0, pi = 0;
	int guard = 0;
	while ((int)out.size() < count && guard++ < 400) {
		int mode = kind == "concepts" ? 0 : (kind == "mixed" ? (int)(out.size() % 3 == 0 ? 0 : 1 + (out.size() % 2)) : 1);
		if (mode == 0 && ci < concepts.size()) { out.push_back(concepts[ci++]); continue; }
		if (pi >= pz.size()) pi = 0;
		const Puzzle &p = *pz[pi++];
		QuizQ q;
		bool ok = false;
		int r = (int)(rng() % 4);
		if (r == 0) ok = themeQuestion(p, rng, q);
		else if (r == 1) ok = freePieceQuestion(p, rng, q);
		else if (r == 2) ok = materialQuestion(p, rng, q);
		else ok = bestMoveQuestion(p, rng, q);
		if (!ok) ok = bestMoveQuestion(p, rng, q);
		if (ok) out.push_back(q);
		if (kind == "concepts" && ci >= concepts.size()) break;
	}
	return out;
}

} // namespace ch

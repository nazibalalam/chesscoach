// openings.hpp - pure C++17 interactive opening trainer built on ch::Book + tactics/SEE.
// Provides branching ECO trees, surprise sidelines, real-line trap challenges, move quizzes
// (best vs blunder), concept checks (why a move works), and instant engine-free blunder checks.
// Zero Android, JNI, JSON, or UI dependencies.
#pragma once
#include <algorithm>
#include <map>
#include <random>
#include <set>
#include <string>
#include <vector>

#include "../coaching/tactics_analysis.hpp"
#include "../engine/board.hpp"
#include "../engine/book.hpp"

namespace ch {

// ------------------------------------------------------------------ data types

struct ResolvedMove {
	std::string san;
	std::string uci;
	int from = -1;
	int to = -1;
	int promo = 0;
};

struct OpeningFamilyDef {
	std::string id;
	std::string eco;
	std::string name;
	std::string category; // "Open", "Semi-Open", "Closed", "Indian", "Flank"
	int side = WHITE;     // WHITE or BLACK (player's side to train)
	int difficulty = 0;   // 0 beginner, 1 intermediate, 2 advanced
	std::string tagline;
	std::string idea;
	std::vector<std::string> keyPlans;
	std::string mainLinePgn;
	std::vector<std::pair<std::string, std::string>> sidelines; // {label, fullPgn}
};

struct OpeningTrapDef {
	std::string id;
	std::string familyId;
	std::string title;
	std::string eco;
	int side = WHITE;            // player side to move in the trap position
	int difficulty = 0;
	std::string setupPgn;        // position just before player's critical decision
	std::string triggerNote;     // short note on the opponent's last move
	std::string objective;       // "avoid" or "punish"
	std::string prompt;
	std::vector<std::string> goodMovesSan; // accepted winning/safe replies
	std::vector<std::string> trapMovesSan; // bad moves that fall into the trap
	std::string refutationPgn;   // SAN line after a trap move (or after punish move)
	std::string explanation;
	std::string takeaway;
};

struct OpeningQuizOptionDef {
	std::string san;
	std::string quality; // "best", "ok", "inaccuracy", "blunder"
	std::string explain;
};

struct OpeningQuizDef {
	std::string id;
	std::string familyId;
	std::string title;
	std::string eco;
	int side = WHITE;
	int difficulty = 0;
	std::string setupPgn;
	std::string prompt;
	std::vector<OpeningQuizOptionDef> options;
};

struct OpeningConceptDef {
	std::string id;
	std::string familyId;
	std::string title;
	std::string eco;
	int side = WHITE;
	int difficulty = 0;
	std::string setupPgn;
	std::string highlightSan; // key move played from setupPgn
	std::string prompt;
	std::vector<std::string> options;
	int correctIndex = 0;
	std::string explain;
	std::string followupSan;  // optional arrow preview after highlightSan
};

// Resolved runtime DTOs
struct BookBranchInfo {
	std::string san;
	std::string uci;
	int from = -1;
	int to = -1;
	std::string nextFen;
	std::string nextName;
	std::string nextEco;
	int replyCount = 0;
	bool isMainline = false;
	bool isCuratedLine = false;
	bool isSurprise = false;
};

struct OpeningPositionInfo {
	std::string fen;
	std::string name;
	std::string eco;
	std::string idea;
	int ply = 0;
	bool isBook = false;
	std::vector<BookBranchInfo> branches;
};

struct OpeningMoveEval {
	bool legal = false;
	std::string severity; // "repertoire", "book", "sound", "inaccuracy", "tactical_blunder", "trap_blunder", "mate_blunder"
	std::string title;
	std::string explanation;
	std::string playedSan;
	std::string playedUci;
	std::string afterFen;
	std::string openingName;
	std::string openingEco;
	std::string bestSan;
	std::string bestUci;
	int bestFrom = -1;
	int bestTo = -1;
	int threatFrom = -1;
	int threatTo = -1;
	std::string threatSan;
	std::vector<std::string> refutationUcis;
	std::vector<std::string> refutationSans;
	int materialLoss = 0;
	bool inTrap = false;
	std::string trapId;
};

// ------------------------------------------------------------------ move helpers

inline bool playPgnLine(const std::string &pgn, Position &outPos, std::vector<ResolvedMove> *outMoves = nullptr) {
	Game g;
	std::string err;
	if (!parsePgn(pgn, g, err)) return false;
	Position cur = g.start;
	if (outMoves) outMoves->clear();
	for (const auto &m : g.moves) {
		if (outMoves) {
			outMoves->push_back({cur.san(m), m.uci(), m.from, m.to, m.promo});
		}
		cur = cur.after(m);
	}
	outPos = cur;
	return true;
}

inline bool resolveSanOn(const Position &pos, const std::string &san, ResolvedMove &out) {
	Move m;
	if (!pos.parseSan(san, m)) return false;
	out = {pos.san(m), m.uci(), m.from, m.to, m.promo};
	return true;
}

inline std::string resolveSanSequence(const Position &start, const std::string &pgnOrSans,
                                      std::vector<std::string> &outUcis,
                                      std::vector<std::string> &outSans) {
	outUcis.clear();
	outSans.clear();
	std::istringstream ss(pgnOrSans);
	std::string tok;
	Position cur = start;
	while (ss >> tok) {
		if (tok == "1-0" || tok == "0-1" || tok == "1/2-1/2" || tok == "*") break;
		if (std::isdigit((unsigned char)tok[0])) {
			size_t d = tok.rfind('.');
			if (d == std::string::npos) continue;
			tok = tok.substr(d + 1);
		}
		while (!tok.empty() && tok[0] == '.') tok.erase(0, 1);
		if (tok.empty()) continue;
		Move m;
		if (!cur.parseSan(tok, m)) break;
		outSans.push_back(cur.san(m));
		outUcis.push_back(m.uci());
		cur = cur.after(m);
	}
	return cur.fen();
}

inline std::string normalizeUci4(const std::string &u) {
	std::string out = u.size() >= 4 ? u.substr(0, 4) : u;
	for (char &c : out) c = (char)std::tolower((unsigned char)c);
	return out;
}

// ------------------------------------------------------------------ curated catalog

inline const std::vector<OpeningFamilyDef> &openingFamilies() {
	static const std::vector<OpeningFamilyDef> F = {
	    {
	        "italian_giuoco", "C53", "Italian Game: Giuoco Piano", "Open", WHITE, 0,
	        "Classical center play targeting f7 with rapid development.",
	        "Put a bishop on c4 eyeing f7, castle early, then prepare c3 and d4 to seize the center.",
	        {"Develop Bf1-c4, Ng1-f3, and castle before attacking", "Build the pawn center with c3 and d4", "Route Nb1-d2-f1-g3 toward the kingside"},
	        "1. e4 e5 2. Nf3 Nc6 3. Bc4 Bc5 4. c3 Nf6 5. d4 exd4 6. cxd4 Bb4+ 7. Bd2 Bxd2+ 8. Nbxd2 d5 9. exd5 Nxd5",
	        {
	            {"Giuoco Pianissimo", "1. e4 e5 2. Nf3 Nc6 3. Bc4 Bc5 4. c3 Nf6 5. d3 d6 6. O-O O-O 7. Re1 a6 8. Bb3"},
	            {"Evans Gambit", "1. e4 e5 2. Nf3 Nc6 3. Bc4 Bc5 4. b4 Bxb4 5. c3 Ba5 6. d4 exd4 7. O-O d6 8. cxd4 Bb6"},
	        },
	    },
	    {
	        "italian_two_knights", "C57", "Two Knights: Knight Attack", "Open", WHITE, 1,
	        "Sharp tactical assault straight at f7 right out of the opening.",
	        "Challenge Black immediately on f7 with Ng5; precise calculation beats natural-looking mistakes.",
	        {"Pressure f7 with both Bc4 and Ng5", "Punish 4...Bc5? or 5...Nxd5? with decisive tactics", "Against 5...Na5, keep the extra pawn safely and retreat carefully"},
	        "1. e4 e5 2. Nf3 Nc6 3. Bc4 Nf6 4. Ng5 d5 5. exd5 Na5 6. Bb5+ c6 7. dxc6 bxc6 8. Be2 h6 9. Nf3 e4 10. Ne5 Bd6",
	        {
	            {"Quiet 4.d3", "1. e4 e5 2. Nf3 Nc6 3. Bc4 Nf6 4. d3 Be7 5. O-O O-O 6. Re1 d6"},
	            {"Polerio 5...Nd4", "1. e4 e5 2. Nf3 Nc6 3. Bc4 Nf6 4. Ng5 d5 5. exd5 Nd4 6. c3 b5 7. Bf1 Nxd5"},
	        },
	    },
	    {
	        "ruy_lopez_morphy", "C84", "Ruy Lopez: Morphy Defence", "Open", WHITE, 1,
	        "The royal strategic fight over e5, space, and long-term pressure.",
	        "Pin or pressure the c6 knight defending e5, retreat the bishop safely, and build a classical pawn center with c3 and d4.",
	        {"Keep the Spanish bishop alive on the a2-g8 diagonal", "Use Re1 and Nbd2-f1-g3 to support the center", "Watch for the Open Variation and Marshall Attack sidelines"},
	        "1. e4 e5 2. Nf3 Nc6 3. Bb5 a6 4. Ba4 Nf6 5. O-O Be7 6. Re1 b5 7. Bb3 d6 8. c3 O-O 9. h3",
	        {
	            {"Berlin Defence", "1. e4 e5 2. Nf3 Nc6 3. Bb5 Nf6 4. O-O Nxe4 5. d4 Nd6 6. Bxc6 dxc6 7. dxe5 Nf5"},
	            {"Exchange Variation", "1. e4 e5 2. Nf3 Nc6 3. Bb5 a6 4. Bxc6 dxc6 5. O-O f6 6. d4 exd4 7. Nxd4"},
	        },
	    },
	    {
	        "scotch_classical", "C45", "Scotch Game", "Open", WHITE, 0,
	        "Open the center on move 3 and punish passive development.",
	        "Strike with d4 before Black consolidates. Open diagonals reward rapid piece activity and alert king safety.",
	        {"Open the center early with 3.d4", "Centralize the queen and bishops on active squares", "Against 4...Bc5, reinforce d4 with Be3 and c3"},
	        "1. e4 e5 2. Nf3 Nc6 3. d4 exd4 4. Nxd4 Bc5 5. Be3 Qf6 6. c3 Nge7 7. Bc4 Ne5 8. Be2 Qg6",
	        {
	            {"Mieses Variation", "1. e4 e5 2. Nf3 Nc6 3. d4 exd4 4. Nxd4 Nf6 5. Nxc6 bxc6 6. e5 Qe7 7. Qe2 Nd5"},
	            {"Scotch Gambit", "1. e4 e5 2. Nf3 Nc6 3. d4 exd4 4. Bc4 Bc5 5. c3 Nf6 6. e5 d5"},
	        },
	    },
	    {
	        "sicilian_najdorf", "B90", "Sicilian Defence: Najdorf", "Semi-Open", BLACK, 2,
	        "Dynamic counter-attacking masterpiece fought on opposite wings.",
	        "Use ...a6 to deny b5 to White's knights and prepare ...e5 or ...b5, turning the half-open c-file into lethal counterplay.",
	        {"Deny b5 before committing the dark-squared bishop", "Meet English Attack with ...e5 and ...Be6 or queenside ...b5", "Coordinate Rc8, ...Nbd7, and center breaks"},
	        "1. e4 c5 2. Nf3 d6 3. d4 cxd4 4. Nxd4 Nf6 5. Nc3 a6 6. Be3 e5 7. Nb3 Be6 8. f3 Be7 9. Qd2 O-O 10. O-O-O Nbd7",
	        {
	            {"6.Bg5 Mainline", "1. e4 c5 2. Nf3 d6 3. d4 cxd4 4. Nxd4 Nf6 5. Nc3 a6 6. Bg5 e6 7. f4 Be7 8. Qf3 Qc7"},
	            {"Classical 6.Be2", "1. e4 c5 2. Nf3 d6 3. d4 cxd4 4. Nxd4 Nf6 5. Nc3 a6 6. Be2 e5 7. Nb3 Be7 8. O-O O-O"},
	        },
	    },
	    {
	        "sicilian_dragon", "B76", "Sicilian Defence: Dragon", "Semi-Open", BLACK, 2,
	        "Razor-sharp fianchetto race along the h8-a1 diagonal.",
	        "Fianchetto ...Bg7 to fire at White's queenside while using the c-file and ...Rc8 to outrace White's h4-h5 attack.",
	        {"Activate Bg7 and Rc8 rapidly", "Counter opposite-side castling with ...b5 or ...Rxc3 sacrifices", "Watch sacrifices on e6 and h5-h6 pawn pushes"},
	        "1. e4 c5 2. Nf3 d6 3. d4 cxd4 4. Nxd4 Nf6 5. Nc3 g6 6. Be3 Bg7 7. f3 O-O 8. Qd2 Nc6 9. Bc4 Bd7 10. O-O-O Rc8",
	        {
	            {"Yugoslav 9.O-O-O", "1. e4 c5 2. Nf3 d6 3. d4 cxd4 4. Nxd4 Nf6 5. Nc3 g6 6. Be3 Bg7 7. f3 O-O 8. Qd2 Nc6 9. O-O-O"},
	            {"Classical Dragon", "1. e4 c5 2. Nf3 d6 3. d4 cxd4 4. Nxd4 Nf6 5. Nc3 g6 6. Be2 Bg7 7. O-O O-O 8. Be3 Nc6"},
	        },
	    },
	    {
	        "sicilian_alapin", "B22", "Sicilian Defence: Alapin", "Semi-Open", WHITE, 0,
	        "Sidestep massive Open Sicilian theory with a rock-solid d4 center.",
	        "Prepare d4 cleanly with 2.c3 so White recaptures with a pawn, securing central space and simple piece play.",
	        {"Support d4 with the c3 pawn", "Against 2...Nf6, advance 3.e5 Nd5 4.d4 cxd4 5.Nf3", "Enjoy easy development and central control"},
	        "1. e4 c5 2. c3 Nf6 3. e5 Nd5 4. d4 cxd4 5. Nf3 Nc6 6. cxd4 d6 7. Bc4 Nb6 8. Bb5 dxe5 9. Nxe5",
	        {
	            {"2...d5 Reply", "1. e4 c5 2. c3 d5 3. exd5 Qxd5 4. d4 Nf6 5. Nf3 e6 6. Bd3 Nc6 7. O-O"},
	            {"2...e6 Reply", "1. e4 c5 2. c3 e6 3. d4 d5 4. exd5 exd5 5. Nf3 Nc6 6. Bb5"},
	        },
	    },
	    {
	        "french_advance", "C02", "French Defence: Advance", "Semi-Open", BLACK, 1,
	        "Pound the base of White's d4-e5 pawn chain right away.",
	        "Pressure d4 relentlessly with ...c5, ...Nc6, ...Qb6, and ...Nh6-f5 while avoiding trapping your own light-squared bishop.",
	        {"Always attack the base (d4) with ...c5 and ...Nc6", "Pile up on d4 using ...Qb6 and ...Nf5", "Trade the bad light-squared bishop or maneuver via ...Bd7-b5"},
	        "1. e4 e6 2. d4 d5 3. e5 c5 4. c3 Nc6 5. Nf3 Qb6 6. a3 Nh6 7. b4 cxd4 8. cxd4 Nf5",
	        {
	            {"Milner-Barry Gambit", "1. e4 e6 2. d4 d5 3. e5 c5 4. c3 Nc6 5. Nf3 Qb6 6. Bd3 cxd4 7. cxd4 Bd7"},
	            {"French Exchange", "1. e4 e6 2. d4 d5 3. exd5 exd5 4. Nf3 Bd6 5. Bd3 Nf6 6. O-O O-O"},
	        },
	    },
	    {
	        "caro_kann_classical", "B18", "Caro-Kann: Classical", "Semi-Open", BLACK, 0,
	        "Solid fortress with the light-squared bishop free outside the chain.",
	        "Meet 1.e4 with ...c6 and ...d5, develop ...Bf5 before ...e6, and transition smoothly into strong endgames.",
	        {"Bring Bf5 outside the pawn chain before playing ...e6", "Tuck the bishop on h7/g6 after ...h6", "Challenge the center later with ...c5"},
	        "1. e4 c6 2. d4 d5 3. Nc3 dxe4 4. Nxe4 Bf5 5. Ng3 Bg6 6. h4 h6 7. Nf3 Nd7 8. h5 Bh7 9. Bd3 Bxd3 10. Qxd3 e6",
	        {
	            {"Advance 3.e5", "1. e4 c6 2. d4 d5 3. e5 Bf5 4. Nf3 e6 5. Be2 c5 6. Be3 Qb6"},
	            {"Exchange Variation", "1. e4 c6 2. d4 d5 3. exd5 cxd5 4. Bd3 Nc6 5. c3 Nf6 6. Bf4 Bg4"},
	        },
	    },
	    {
	        "scandinavian_qa5", "B01", "Scandinavian Defence", "Semi-Open", BLACK, 0,
	        "Immediate central challenge with a clear, easy-to-remember structure.",
	        "Hit e4 on move 1, tuck the queen safely on a5 after ...Qxd5 Nc3, and build a Caro-Kann-like light-square fortress.",
	        {"Keep the queen safe on a5 or d6", "Play ...c6 and ...Bf5 before closing the diagonal with ...e6", "Avoid getting hit by discovered attacks on the d-file"},
	        "1. e4 d5 2. exd5 Qxd5 3. Nc3 Qa5 4. d4 Nf6 5. Nf3 c6 6. Bc4 Bf5 7. Bd2 e6",
	        {
	            {"Modern 2...Nf6", "1. e4 d5 2. exd5 Nf6 3. d4 Nxd5 4. Nf3 Bg4 5. Be2 e6 6. O-O"},
	            {"3...Qd6 Retreat", "1. e4 d5 2. exd5 Qxd5 3. Nc3 Qd6 4. d4 Nf6 5. Nf3 a6"},
	        },
	    },
	    {
	        "queens_gambit_declined", "D35", "Queen's Gambit Declined", "Closed", WHITE, 1,
	        "Timeless central squeeze with minority-attack plans.",
	        "Offer the c4 pawn to fight for central space; in the Exchange Variation, launch the classic b4-b5 minority attack.",
	        {"Pin Nf6 with Bg5 to pressure d5", "Develop cleanly with e3, Bd3, Nge2 or Nf3", "Plan a minority attack (b4-b5) or central e4 break"},
	        "1. d4 d5 2. c4 e6 3. Nc3 Nf6 4. cxd5 exd5 5. Bg5 c6 6. Qc2 Be7 7. e3 Nbd7 8. Bd3 O-O",
	        {
	            {"Orthodox Mainline", "1. d4 d5 2. c4 e6 3. Nc3 Nf6 4. Bg5 Be7 5. e3 O-O 6. Nf3 Nbd7 7. Rc1 c6"},
	            {"Ragozin Defence", "1. d4 d5 2. c4 e6 3. Nc3 Nf6 4. Nf3 Bb4 5. Bg5 h6 6. Bh4 dxc4"},
	        },
	    },
	    {
	        "london_system", "D02", "London System", "Closed", WHITE, 0,
	        "Dependable pyramid setup ready for almost any Black reply.",
	        "Build Bf4, e3, c3, Nf3, Bd3, and Nbd2 in harmony, keeping the king safe while aiming for Ne5 or an e4 break.",
	        {"Develop Bf4 before closing the diagonal with e3", "Answer ...Qb6 by protecting b2 with Qb3 or Qc1", "Challenge the e5 outpost or push e4 once castled"},
	        "1. d4 d5 2. Nf3 Nf6 3. Bf4 e6 4. e3 c5 5. c3 Nc6 6. Nbd2 Bd6 7. Bg3 O-O 8. Bd3",
	        {
	            {"Early 2.Bf4", "1. d4 d5 2. Bf4 Nf6 3. e3 c5 4. c3 Nc6 5. Nd2 e6 6. Ngf3 Bd6 7. Bg3"},
	            {"Against ...g6", "1. d4 Nf6 2. Bf4 g6 3. e3 Bg7 4. Nf3 O-O 5. Be2 d6 6. O-O"},
	        },
	    },
	    {
	        "catalan_open", "E04", "Catalan Opening", "Closed", WHITE, 2,
	        "Positional masterclass with long-term pressure down the h1-a8 diagonal.",
	        "Combine Queen's Gambit space with a kingside fianchetto so Bg2 exerts relentless pressure on d5, c6, and b7.",
	        {"Keep Bg2 radiating down the long diagonal", "Regain c4 with tempo via Qc2 or a4", "Restrict Black's c5 break and light-squared bishop"},
	        "1. d4 Nf6 2. c4 e6 3. g3 d5 4. Bg2 Be7 5. Nf3 O-O 6. O-O dxc4 7. Qc2 a6 8. Qxc4 b5 9. Qc2 Bb7",
	        {
	            {"Closed Catalan", "1. d4 Nf6 2. c4 e6 3. g3 d5 4. Bg2 Be7 5. Nf3 O-O 6. O-O Nbd7 7. Qc2 c6"},
	            {"Early ...Bb4+", "1. d4 Nf6 2. c4 e6 3. g3 d5 4. Bg2 Bb4+ 5. Bd2 Be7 6. Nf3 O-O 7. O-O"},
	        },
	    },
	    {
	        "kings_indian_mar_del_plata", "E97", "King's Indian Defence", "Indian", BLACK, 2,
	        "Let White build a center, then unleash a fierce kingside storm.",
	        "Close the center with ...e5 after White takes space, then attack the king with ...Ne8/d7, ...f5, ...g5, and ...f4.",
	        {"Fianchetto ...Bg7 and castle quickly", "Lock the center when White plays d5", "Launch ...f5-f4 and ...g5-g4 before White breaks on c5"},
	        "1. d4 Nf6 2. c4 g6 3. Nc3 Bg7 4. e4 d6 5. Nf3 O-O 6. Be2 e5 7. O-O Nc6 8. d5 Ne7 9. Ne1 Nd7 10. Be3 f5",
	        {
	            {"Sämisch Setup", "1. d4 Nf6 2. c4 g6 3. Nc3 Bg7 4. e4 d6 5. f3 O-O 6. Be3 e5 7. d5"},
	            {"Fianchetto System", "1. d4 Nf6 2. c4 g6 3. Nf3 Bg7 4. g3 O-O 5. Bg2 d6 6. O-O Nbd7 7. Nc3 e5"},
	        },
	    },
	    {
	        "nimzo_indian_rubinstein", "E41", "Nimzo-Indian Defence", "Indian", BLACK, 1,
	        "Control e4 with pieces and inflict structural damage on c3.",
	        "Pin c3 immediately with ...Bb4 to fight for e4 without early central pawns, trading for doubled c-pawns when advantageous.",
	        {"Use ...Bb4 to clamp down on the e4 square", "Attack the doubled c4 pawn after ...Bxc3 and ...c5", "Challenge White's center with ...d5 or ...e5"},
	        "1. d4 Nf6 2. c4 e6 3. Nc3 Bb4 4. e3 O-O 5. Bd3 d5 6. Nf3 c5 7. O-O Nc6 8. a3 Bxc3 9. bxc3 dxc4 10. Bxc4 Qc7",
	        {
	            {"Classical 4.Qc2", "1. d4 Nf6 2. c4 e6 3. Nc3 Bb4 4. Qc2 O-O 5. a3 Bxc3+ 6. Qxc3 b6"},
	            {"Hübner Setup", "1. d4 Nf6 2. c4 e6 3. Nc3 Bb4 4. e3 c5 5. Bd3 Nc6 6. Nf3 Bxc3+ 7. bxc3 d6"},
	        },
	    },
	    {
	        "english_reversed_sicilian", "A20", "English Opening", "Flank", WHITE, 1,
	        "Flexible flank control ready to transpose into favorable Sicilian lines.",
	        "Control d5 from the c-file, fianchetto the king's bishop on g2, and enjoy an extra tempo compared to Black's Sicilian.",
	        {"Pair c4 with Nc3, g3, and Bg2 to clamp down on d5", "Wait for Black's setup before committing d3 or d4", "Expand on the queenside with Rb1 and b4"},
	        "1. c4 e5 2. Nc3 Nf6 3. Nf3 Nc6 4. g3 d5 5. cxd5 Nxd5 6. Bg2 Nb6 7. O-O Be7 8. d3 O-O",
	        {
	            {"Symmetrical English", "1. c4 c5 2. Nc3 Nc6 3. g3 g6 4. Bg2 Bg7 5. Nf3 e6 6. O-O Nge7"},
	            {"Anglo-Indian", "1. c4 Nf6 2. Nc3 e6 3. Nf3 d5 4. d4 Be7 5. Bf4 O-O"},
	        },
	    },
	};
	return F;
}

inline const std::vector<OpeningTrapDef> &openingTraps() {
	static const std::vector<OpeningTrapDef> T = {
	    {
	        "trap_scholars_mate", "italian_giuoco", "Scholar's Mate Blind Spot", "C20", BLACK, 0,
	        "1. e4 e5 2. Bc4 Nc6 3. Qh5",
	        "White just played 3.Qh5 threatening Qxf7#!",
	        "avoid",
	        "White threatens immediate checkmate on f7. Play the solid move that blocks the attack without hanging e5.",
	        {"g6", "Qe7", "Qf6"},
	        {"Nf6"},
	        "4. Qxf7#",
	        "3...Nf6? looks active by attacking the queen, but it leaves f7 completely undefended and walks into 4.Qxf7#!",
	        "Before counter-attacking a queen, always scan mate threats on f2/f7 first.",
	    },
	    {
	        "trap_legals_mate", "italian_giuoco", "Légal's Mate Refutation", "C41", WHITE, 0,
	        "1. e4 e5 2. Nf3 d6 3. Bc4 Bg4 4. Nc3 g6",
	        "Black just played 4...g6 instead of protecting against the f7 tactic.",
	        "punish",
	        "Black neglected f7 and pinned your knight on f3. Find the famous queen sacrifice that mates!",
	        {"Nxe5"},
	        {"h3", "d3"},
	        "5. Nxe5 Bxd1 6. Bxf7+ Ke7 7. Nd5#",
	        "5.Nxe5! ignores the pin on the queen: if 5...Bxd1?? then 6.Bxf7+ Ke7 7.Nd5# is pure checkmate. If Black takes 5...dxe5, 6.Qxg4 wins a clean pawn!",
	        "A pin to the queen isn't absolute if you can force mate on f7 and e7.",
	    },
	    {
	        "trap_damiano", "scotch_classical", "Damiano Defence Refutation", "C40", WHITE, 0,
	        "1. e4 e5 2. Nf3 f6",
	        "Black just played 2...f6?, weakening the e8-h5 diagonal badly.",
	        "punish",
	        "Black defended e5 with the f-pawn, opening the king's diagonal. Punish it right away!",
	        {"Nxe5", "Bc4"},
	        {"d4"},
	        "3. Nxe5 fxe5 4. Qh5+ g6 5. Qxe5+ Qe7 6. Qxh8",
	        "3.Nxe5! exposes Black's king. If 3...fxe5??, 4.Qh5+ forks the king and e5 pawn—after 4...g6 5.Qxe5+ Black drops the h8 rook!",
	        "Moving the f-pawn before castling opens the fatal e8-h5 diagonal.",
	    },
	    {
	        "trap_blackburne", "italian_giuoco", "Blackburne Shilling Trap", "C50", WHITE, 0,
	        "1. e4 e5 2. Nf3 Nc6 3. Bc4 Nd4",
	        "Black just offered the e5 pawn with 3...Nd4?!",
	        "avoid",
	        "Black's knight leaped away leaving e5 hanging. Is taking on e5 a gift or a trap?",
	        {"Nxd4", "O-O", "c3"},
	        {"Nxe5"},
	        "4. Nxe5 Qg5 5. Nxf7 Qxg2 6. Rf1 Qxe4+ 7. Be2 Nf3#",
	        "4.Nxe5? walks straight into 4...Qg5!, attacking both g2 and the knight on e5. If 5.Nxf7?? Qxg2 6.Rf1 Qxe4+ 7.Be2 Nf3# is a smothered mate!",
	        "When an opponent gives away a central pawn with an odd knight jump, check queen forks on g5/g2.",
	    },
	    {
	        "trap_petrov_queen", "ruy_lopez_morphy", "Petrov Lost Queen Trap", "C42", WHITE, 0,
	        "1. e4 e5 2. Nf3 Nf6 3. Nxe5 Nxe4",
	        "Black copied you blindly with 3...Nxe4? instead of playing 3...d6 first.",
	        "punish",
	        "Black imitated your capture without kicking your knight first. How do you win material on the spot?",
	        {"Qe2"},
	        {"d4", "d3", "Nc3"},
	        "4. Qe2 Nf6 5. Nc6+ Be7 6. Nxd8",
	        "4.Qe2! pins the e4 knight along the e-file. If Black retreats with 4...Nf6??, 5.Nc6+ unleashes a devastating discovered attack winning the Black queen!",
	        "Against mirror-image captures on the e-file, look immediately for Qe2.",
	    },
	    {
	        "trap_noahs_ark", "ruy_lopez_morphy", "Noah's Ark Trap", "C71", BLACK, 1,
	        "1. e4 e5 2. Nf3 Nc6 3. Bb5 a6 4. Ba4 d6 5. d4 b5 6. Bb3 Nxd4 7. Nxd4 exd4 8. Qxd4",
	        "White just recaptured greedily with 8.Qxd4? instead of 8.Bd5.",
	        "punish",
	        "White's b3 bishop is short on escape squares. Trap it with a clean forcing move!",
	        {"c5"},
	        {"Bb7", "Nf6"},
	        "8... c5 9. Qd5 Be6 10. Qc6+ Bd7 11. Qd5 c4",
	        "8...c5! attacks the queen while preparing ...c4 to seal the b3 bishop's coffin! After 9.Qd5 Be6 10.Qc6+ Bd7 11.Qd5 c4 White loses the bishop.",
	        "Always watch whether White's Ruy Lopez bishop still has the c2 retreat square.",
	    },
	    {
	        "trap_fishing_pole", "ruy_lopez_morphy", "Fishing Pole Trap", "C65", WHITE, 1,
	        "1. e4 e5 2. Nf3 Nc6 3. Bb5 Nf6 4. O-O Ng4 5. h3 h5",
	        "Black just ignored the knight attack with 5...h5?!",
	        "avoid",
	        "Black is dangling a 'free' knight on g4. Should you grab it with hxg4?",
	        {"d4", "c3", "Nc3", "Re1"},
	        {"hxg4"},
	        "6. hxg4 hxg4 7. Ne1 Qh4 8. f4 g3",
	        "6.hxg4?? opens the h-file straight to your king! After 6...hxg4, White's knight must flee and 7...Qh4 threatens unstoppable mate on h1/h2.",
	        "Don't capture a bait piece when it opens a rook file straight toward your castled king.",
	    },
	    {
	        "trap_fried_liver", "italian_two_knights", "Fried Liver Trap", "C57", BLACK, 1,
	        "1. e4 e5 2. Nf3 Nc6 3. Bc4 Nf6 4. Ng5 d5 5. exd5",
	        "White just took on d5 and still threatens Nxf7.",
	        "avoid",
	        "Recapturing on d5 looks completely natural—but it unleashes the brutal Fried Liver sacrifice! What is the sound theory move?",
	        {"Na5", "b5", "Nd4"},
	        {"Nxd5"},
	        "6. Nxf7 Kxf7 7. Qf3+ Ke6 8. Nc3",
	        "5...Nxd5?? allows 6.Nxf7! Kxf7 7.Qf3+ Ke6 8.Nc3, dragging your king into the center under lethal fire. Play 5...Na5! instead to deflect the c4 bishop.",
	        "In the Two Knights, never blindly recapture on d5 with the f6 knight when Ng5 & Bc4 eye f7.",
	    },
	    {
	        "trap_stafford", "ruy_lopez_morphy", "Stafford Gambit Pin Trap", "C42", WHITE, 1,
	        "1. e4 e5 2. Nf3 Nf6 3. Nxe5 Nc6 4. Nxc6 dxc6 5. d3 Bc5 6. Bg5",
	        "White just pinned your knight on f6—leaving f2 slightly exposed.",
	        "punish",
	        "White walked into the Stafford Gambit trap! Find the fearless tactical shot.",
	        {"Nxe4"},
	        {"h6", "O-O"},
	        "6... Nxe4 7. Bxd8 Bxf2+ 8. Ke2 Bg4#",
	        "6...Nxe4! mimics Légal's Mate in reverse: if 7.Bxd8?? then 7...Bxf2+ 8.Ke2 Bg4# is a stunning checkmate! Only 7.Be3 limits the damage.",
	        "A bishop leaving the kingside to pin Nf6 can leave f2 fatally vulnerable to ...Nxe4 and ...Bxf2+.",
	    },
	    {
	        "trap_elephant", "queens_gambit_declined", "Elephant Trap (QGD)", "D51", BLACK, 1,
	        "1. d4 d5 2. c4 e6 3. Nc3 Nf6 4. Bg5 Nbd7 5. cxd5 exd5 6. Nxd5",
	        "White grabbed the 'free' d5 pawn thinking your f6 knight is pinned to the queen!",
	        "punish",
	        "White fell for the classic Elephant Trap. Show why the pin on your queen isn't real!",
	        {"Nxd5"},
	        {"c6", "Be7"},
	        "6... Nxd5 7. Bxd8 Bb4+ 8. Qd2 Bxd2+ 9. Kxd2 Kxd8",
	        "6...Nxd5! sacrifices the queen temporarily: after 7.Bxd8??, 7...Bb4+ forces 8.Qd2 Bxd2+ 9.Kxd2 Kxd8—Black finishes a full piece ahead!",
	        "Always check intermezzo checks (...Bb4+) before trusting a pin in Queen's Gambit positions.",
	    },
	    {
	        "trap_lasker_albin", "queens_gambit_declined", "Albin Lasker Trap", "D08", BLACK, 2,
	        "1. d4 d5 2. c4 e5 3. dxe5 d4 4. e3",
	        "White challenged your advanced d4 pawn prematurely with 4.e3?",
	        "punish",
	        "White's diagonal to e1 is wide open. How do you set up the legendary underpromotion trap?",
	        {"Bb4+"},
	        {"dxe3", "Nc6"},
	        "4... Bb4+ 5. Bd2 dxe3 6. Bxb4 exf2+ 7. Ke2 fxg1=N+",
	        "4...Bb4+! drags White into tactical chaos: if 5.Bd2?? dxe3 6.Bxb4?? exf2+! 7.Ke2 fxg1=N+ (knight check!) wins the White queen!",
	        "In-between checks on the e1-a5 diagonal often turn simple pawn grabs into brutal tactics.",
	    },
	    {
	        "trap_caro_smothered", "caro_kann_classical", "Caro-Kann Smothered Mate", "B17", WHITE, 0,
	        "1. e4 c6 2. d4 d5 3. Nc3 dxe4 4. Nxe4 Nd7 5. Qe2 Ngf6",
	        "Black just played 5...Ngf6?, forgetting the e-file pin on the e7 pawn!",
	        "punish",
	        "Black's queen's knight blocked the king's escape square d7. Find checkmate in one!",
	        {"Nd6#"},
	        {"Nxf6+", "Nf3"},
	        "6. Nd6#",
	        "6.Nd6# is instant smothered checkmate! Black's e7 pawn is pinned to the e8 king by the White queen on e2, so it cannot capture the knight.",
	        "Whenever Qe2 aligns with an enemy king on e8, watch for Nd6# smothered mates.",
	    },
	    {
	        "trap_london_qb6", "london_system", "London ...Qb6 Fork Trap", "D02", WHITE, 0,
	        "1. d4 d5 2. Nf3 Nf6 3. Bf4 c5 4. e3 Nc6 5. c3 Qb6",
	        "Black's queen just hit the undefended b2 pawn left behind by your dark-squared bishop.",
	        "avoid",
	        "Black is attacking b2! Pick the move that defends b2 cleanly without falling behind tactically.",
	        {"Qb3", "Qc2", "Qc1", "b3"},
	        {"Nbd2"},
	        "6... Qxb2",
	        "6.Nbd2? ignores the b2 pawn and allows 6...Qxb2, winning a pawn while threatening the rook and attacking c3!",
	        "When your dark-squared bishop leaves c1 early, keep an eye on b2 whenever ...Qb6 appears.",
	    },
	    {
	        "trap_siberian", "sicilian_alapin", "Siberian Trap (Smith-Morra)", "B21", BLACK, 2,
	        "1. e4 c5 2. d4 cxd4 3. c3 dxc3 4. Nxc3 Nc6 5. Nf3 e6 6. Bc4 Qc7 7. O-O Nf6 8. Qe2 Ng4 9. h3",
	        "White just kicked your g4 knight with 9.h3?, ignoring the center and the c4 bishop!",
	        "punish",
	        "White's knight on f3 is overloaded defending h2 and the queen. Strike with the famous Siberian shot!",
	        {"Nd4"},
	        {"Nf6", "Nge5"},
	        "9... Nd4 10. hxg4 Nxe2+",
	        "9...Nd4! simultaneously attacks the White queen and threatens ...Nxf3+ with mate on h2! If 10.hxg4 Nxe2+ wins the queen; 10.Nxd4? Qh2# is mate!",
	        "A knight hitting h2 + queen deflection tactics are deadly against careless h3 moves.",
	    },
	    {
	        "trap_englund_mate", "london_system", "Englund Gambit Queen Trap", "A40", WHITE, 1,
	        "1. d4 e5 2. dxe5 Nc6 3. Nf3 Qe7 4. Bf4 Qb4+ 5. Bd2 Qxb2 6. Bc3",
	        "White just tried to trap your queen with 6.Bc3.",
	        "punish",
	        "White's bishop left the king's diagonal wide open. Strike back with a sharp pin!",
	        {"Bb4"},
	        {"Qxa1", "Qb6"},
	        "6... Bb4 7. Bxb4 Nxb4",
	        "6...Bb4! pins the c3 bishop directly to the White king on e1. If 7.Qd2 Bxc3 8.Qxc3 Qc1# is mate!",
	        "Don't panic when your queen is attacked—look for pins against the attacking piece.",
	    },
	    {
	        "trap_budapest_kieninger", "kings_indian_mar_del_plata", "Budapest Kieninger Trap", "A52", BLACK, 1,
	        "1. d4 Nf6 2. c4 e5 3. dxe5 Ng4 4. Bf4 Nc6 5. Nf3 Bb4+ 6. Nbd2 Qe7 7. a3 Ngxe5 8. axb4",
	        "White just greedily took your b4 bishop—forgetting the pinned e2 pawn!",
	        "punish",
	        "White's e2 pawn is pinned to the king by your queen on e7. Deliver mate in one!",
	        {"Nd3#"},
	        {"Nxb4"},
	        "8... Nd3#",
	        "8...Nd3# is an extraordinary smothered mate! White's e2 pawn is pinned to the e1 king by the queen on e7, so it cannot capture on d3!",
	        "Whenever an enemy queen stares down the e-file, always check if the e2/e7 pawn is pinned!",
	    },
	};
	return T;
}

// Fix side for Stafford trap so runtime side strictly matches setupPgn's side to move.
inline const std::vector<OpeningTrapDef> &resolvedOpeningTraps() {
	static const std::vector<OpeningTrapDef> FIXED = [] {
		std::vector<OpeningTrapDef> out = openingTraps();
		for (auto &t : out) {
			Position p;
			if (playPgnLine(t.setupPgn, p)) {
				t.side = p.stm;
			}
			if (t.id == "trap_stafford") {
				t.objective = "punish";
				t.triggerNote = "White just pinned your knight with 6.Bg5?, leaving f2 vulnerable.";
				t.prompt = "White walked into the Stafford Gambit trap! Find the fearless tactical shot.";
			}
			if (t.id == "trap_englund_mate") {
				t.objective = "punish";
				t.prompt = "White tried to trap your queen with 6.Bc3. Strike back with a devastating pin!";
			}
		}
		return out;
	}();
	return FIXED;
}

inline const std::vector<OpeningQuizDef> &openingQuizzes() {
	static const std::vector<OpeningQuizDef> Q = {
	    {
	        "quiz_italian_center", "italian_giuoco", "Italian Center Timing", "C53", WHITE, 0,
	        "1. e4 e5 2. Nf3 Nc6 3. Bc4 Bc5",
	        "What is the strongest classical move to prepare a central pawn storm?",
	        {
	            {"c3", "best", "Prepares d4 with pawn support, seizing the center and attacking Black's c5 bishop."},
	            {"d3", "ok", "Solid Giuoco Pianissimo, though less ambitious than preparing an immediate d4."},
	            {"Ng5", "blunder", "Without the d8-g5 diagonal blocked, 4.Ng5 leaves the knight completely hanging to 4...Qxg5!"},
	            {"h3", "inaccuracy", "Too slow on move 4; develops nothing and lets Black equalize easily with ...Nf6."},
	        },
	    },
	    {
	        "quiz_italian_f7", "italian_two_knights", "Defending the Two Knights", "C57", BLACK, 1,
	        "1. e4 e5 2. Nf3 Nc6 3. Bc4 Nf6 4. Ng5 d5 5. exd5",
	        "White threatens Nxf7 and already grabbed d5. Find the soundest counter-attacking move!",
	        {
	            {"Na5", "best", "The main theory move! Attacks the c4 bishop with tempo and avoids the Fried Liver."},
	            {"Nxd5", "blunder", "Allows 6.Nxf7! Kxf7 7.Qf3+ Ke6 8.Nc3 with a ferocious attack against Black's exposed king."},
	            {"b5", "ok", "A playable sharp gambit line, though Na5 is safer and the modern mainline."},
	            {"h6", "blunder", "After 6.Nxf7 Kxf7 7.dxc6+ Black loses the rook or faces a crushing discovered check."},
	        },
	    },
	    {
	        "quiz_ruy_lopez_reply", "ruy_lopez_morphy", "Meeting the Ruy Lopez", "C60", BLACK, 0,
	        "1. e4 e5 2. Nf3 Nc6 3. Bb5",
	        "Which move puts the question straight to White's bishop while keeping maximum flexibility?",
	        {
	            {"a6", "best", "Morphy's Defence! Forces White to decide between retreating or trading on c6 right away."},
	            {"Nf6", "ok", "The ultra-solid Berlin Defence—playable, though it requires knowing sharp endgames."},
	            {"f6", "blunder", "Weakens the e8-h5 diagonal terribly; 4.Nxe5! wins if Black recaptures."},
	            {"Bd6", "inaccuracy", "Blocks the d-pawn and traps the light-squared bishop passively behind it."},
	        },
	    },
	    {
	        "quiz_scotch_move3", "scotch_classical", "Scotch Counterplay", "C45", BLACK, 0,
	        "1. e4 e5 2. Nf3 Nc6 3. d4",
	        "White opens the center immediately. What is the clearest reply?",
	        {
	            {"exd4", "best", "Removes White's d4 tension and gives Black clean piece play against the open center."},
	            {"d6", "inaccuracy", "Concedes space and allows 4.dxe5 dxe5 5.Qxd8+ Kxd8, losing castling rights."},
	            {"f6", "blunder", "Weakens the kingside horribly; 4.dxe5 fxe5 5.Bc4 gives White a crushing attack."},
	            {"Nxd4", "inaccuracy", "Trades early into 4.Nxd4 exd4 5.Qxd4 where White gets a centralized queen with tempo."},
	        },
	    },
	    {
	        "quiz_najdorf_idea", "sicilian_najdorf", "Birth of the Najdorf", "B90", BLACK, 1,
	        "1. e4 c5 2. Nf3 d6 3. d4 cxd4 4. Nxd4 Nf6 5. Nc3",
	        "Which move defines the flexible Najdorf Variation and denies b5 to White's knights?",
	        {
	            {"a6", "best", "Stops Bb5+/Nb5 permanently and prepares ...e5 or queenside expansion with ...b5."},
	            {"g6", "ok", "Enters the sharp Dragon Variation—sound, though it invites the aggressive Yugoslav Attack."},
	            {"e5", "inaccuracy", "Premature! After 6.Bb5+ Nbd7 7.Nf5 Black suffers terrible light-square holes on d6/d5."},
	            {"h6", "inaccuracy", "Too passive; doesn't control b5 or fight for central squares."},
	        },
	    },
	    {
	        "quiz_alapin_reply", "sicilian_alapin", "Against 1...c5", "B22", WHITE, 0,
	        "1. e4 c5 2. c3 Nf6 3. e5 Nd5",
	        "You pushed e5 and chased the knight. How do you claim the center cleanly?",
	        {
	            {"d4", "best", "Seizes the entire center right now while supporting both pawns with the c3 pawn."},
	            {"Bc4", "ok", "Develops actively attacking d5, though playing d4 first is stronger."},
	            {"Nf3", "ok", "Solid, developing move that usually transposes after d4."},
	            {"c4", "inaccuracy", "Loses the d4 square forever and wastes a tempo moving the c-pawn twice."},
	        },
	    },
	    {
	        "quiz_french_base", "french_advance", "Attacking the Pawn Chain", "C02", BLACK, 0,
	        "1. e4 e6 2. d4 d5 3. e5",
	        "White just claimed space with 3.e5. What is Black's essential thematic strike?",
	        {
	            {"c5", "best", "Immediately undermines d4—the base of White's pawn chain!"},
	            {"f6", "inaccuracy", "Weakens e6 and the kingside before developing pieces; White gains strong play."},
	            {"Nc6", "inaccuracy", "Blocks the c-pawn! In the French, Black almost always pushes ...c5 before ...Nc6."},
	            {"b6", "inaccuracy", "Too slow; allows White to cement d4 comfortably with c3 and Bd3."},
	        },
	    },
	    {
	        "quiz_caro_bishop", "caro_kann_classical", "Freeing the Light-Squared Bishop", "B18", BLACK, 0,
	        "1. e4 c6 2. d4 d5 3. Nc3 dxe4 4. Nxe4",
	        "Before shutting the door with ...e6, which move solves the classic 'bad bishop' problem?",
	        {
	            {"Bf5", "best", "Develops the bishop outside the pawn chain while gaining tempo against the e4 knight."},
	            {"Nf6", "ok", "Playable Tartakower/Bronstein setup, though it often accepts doubled f-pawns."},
	            {"e6", "inaccuracy", "Traps the c8 bishop behind your own pawns—giving up the main perk of the Caro-Kann."},
	            {"Nd7", "ok", "Flexible Karpov setup preparing ...Ngf6 so Nxe4 recaptures cleanly."},
	        },
	    },
	    {
	        "quiz_london_defense", "london_system", "London Queen Alert", "D02", WHITE, 0,
	        "1. d4 d5 2. Nf3 Nf6 3. Bf4 c5 4. e3 Nc6 5. c3 Qb6",
	        "Black just attacked your unprotected b2 pawn! What is the cleanest London response?",
	        {
	            {"Qb3", "best", "Defends b2, challenges the enemy queen, and keeps strong central tension."},
	            {"Qc2", "ok", "Solidly covers b2 and watches the e4 break square."},
	            {"Nbd2", "blunder", "Leaves b2 hanging to 6...Qxb2!, losing a key pawn and hitting your rook."},
	            {"Be2", "blunder", "Ignores the threat completely—after 6...Qxb2 White loses a pawn and suffers initiative loss."},
	        },
	    },
	    {
	        "quiz_qgd_trap", "queens_gambit_declined", "Spot the Refutation", "D51", BLACK, 1,
	        "1. d4 d5 2. c4 e6 3. Nc3 Nf6 4. Bg5 Nbd7 5. cxd5 exd5 6. Nxd5",
	        "White thinks your knight on f6 is pinned. What should you play?",
	        {
	            {"Nxd5", "best", "Refutes the blunder! If 7.Bxd8, 7...Bb4+ forces Qd2 and wins a full piece."},
	            {"c6", "inaccuracy", "Misses the free knight! Lets White retreat safely with a clean extra pawn."},
	            {"Be7", "inaccuracy", "Unpins politely, leaving White up a central pawn for nothing."},
	            {"Bd6", "inaccuracy", "Misses the decisive Elephant Trap tactic on d5 and b4."},
	        },
	    },
	    {
	        "quiz_kid_storm", "kings_indian_mar_del_plata", "Launching the King's Indian", "E97", BLACK, 1,
	        "1. d4 Nf6 2. c4 g6 3. Nc3 Bg7 4. e4 d6 5. Nf3 O-O 6. Be2",
	        "White just finished kingside development. How does Black strike at the center right now?",
	        {
	            {"e5", "best", "The classic King's Indian central strike, challenging d4 and preparing ...f5 if White closes with d5."},
	            {"Nbd7", "ok", "Flexible, though it usually leads into the same ...e5 break a move later."},
	            {"Bg4", "inaccuracy", "Gives up the strong light-squared bishop lightly and lets White gain space with h3/d5."},
	            {"f5", "blunder", "Premature before ...e5! Opens up the king fatally after 7.exf5 gxf5 8.O-O."},
	        },
	    },
	    {
	        "quiz_nimzo_pin", "nimzo_indian_rubinstein", "Defining the Nimzo-Indian", "E20", BLACK, 0,
	        "1. d4 Nf6 2. c4 e6 3. Nc3",
	        "Which move embodies the hypermodern Nimzo-Indian plan to control e4 with pieces?",
	        {
	            {"Bb4", "best", "Pins the c3 knight, immediately fights for e4, and prepares to double White's pawns."},
	            {"d5", "ok", "Solid Queen's Gambit Declined transposition, but sidesteps the Nimzo fight."},
	            {"b6", "inaccuracy", "Allows 4.e4!, letting White build a giant pawn center immediately."},
	            {"c5", "ok", "Sharp Benoni/Modern Benoni invitation—playable but tactically risky after 4.d5."},
	        },
	    },
	};
	return Q;
}

inline const std::vector<OpeningConceptDef> &openingConcepts() {
	static const std::vector<OpeningConceptDef> C = {
	    {
	        "con_italian_bc4", "italian_giuoco", "Why Bc4 Aims at f7", "C50", WHITE, 0,
	        "1. e4 e5 2. Nf3 Nc6", "Bc4",
	        "Why does 3.Bc4 belong near the top of beginner-to-grandmaster opening play?",
	        {
	            "It targets f7—Black's weakest square defended only by the king.",
	            "It prepares to trap Black's queen on d8 immediately.",
	            "It prevents Black from ever developing the kingside knight.",
	            "It guarantees winning a pawn on move 4.",
	        },
	        0,
	        "At the start of the game, f7 is defended solely by the Black king. Bc4 develops actively while creating long-term tactical motifs against f7 and clearing the path to castle.",
	        "Bf7+",
	    },
	    {
	        "con_ruy_bb5", "ruy_lopez_morphy", "The Truth Behind 3.Bb5", "C60", WHITE, 0,
	        "1. e4 e5 2. Nf3 Nc6", "Bb5",
	        "Does 3.Bb5 immediately threaten to win Black's e5 pawn after Bxc6?",
	        {
	            "No—Black can recover e5 with ...Qd4! if White tries Bxc6 and Nxe5 too early.",
	            "Yes—it always wins a clean pawn on move 4.",
	            "It's played mainly to castle queenside safely.",
	            "It stops Black from pushing ...d6 permanently.",
	        },
	        0,
	        "Wait for the tactic: 3...a6 4.Bxc6 dxc6 5.Nxe5?? Qd4! forks the e5 knight and e4 pawn. Instead, Bb5 builds lasting indirect pressure on e5 and the center.",
	        "Bxc6",
	    },
	    {
	        "con_najdorf_a6", "sicilian_najdorf", "The Genius of ...a6", "B90", BLACK, 1,
	        "1. e4 c5 2. Nf3 d6 3. d4 cxd4 4. Nxd4 Nf6 5. Nc3", "a6",
	        "What is the #1 strategic purpose of this quiet-looking wing pawn move?",
	        {
	            "Stops Nb5/Bb5 permanently and prepares flexible ...e5 or ...b5 counterplay.",
	            "Prevents White's queen from attacking the rook on a8.",
	            "Prepares ...Ra7 to defend the kingside.",
	            "Forces an immediate queen trade in the center.",
	        },
	        0,
	        "In the Najdorf, keeping White's pieces out of b5 protects d6 and buys Black total flexibility to strike back with ...e5 (without worrying about Bb5+ or Nb5) or expand with ...b5.",
	        "e5",
	    },
	    {
	        "con_french_c5", "french_advance", "Attack the Base First", "C02", BLACK, 0,
	        "1. e4 e6 2. d4 d5 3. e5", "c5",
	        "Why is ...c5 almost mandatory in the French Advance?",
	        {
	            "It undermines d4, the base supporting White's advanced e5 pawn.",
	            "It prepares to castle queenside on the very next move.",
	            "It traps White's bishop on f1 inside the pawn chain.",
	            "It opens the h-file for Black's rook.",
	        },
	        0,
	        "Pawn chains are strongest at the tip (e5) and weakest at the base (d4). Stripping away d4 collapses White's space advantage and frees Black's pieces.",
	        "cxd4",
	    },
	    {
	        "con_caro_bf5", "caro_kann_classical", "Solving the Bad Bishop", "B18", BLACK, 0,
	        "1. e4 c6 2. d4 d5 3. Nc3 dxe4 4. Nxe4", "Bf5",
	        "Why does Black play ...Bf5 before ...e6?",
	        {
	            "To escape the pawn chain with tempo before ...e6 locks the diagonal.",
	            "To trade bishops for White's queen.",
	            "To protect the pawn on b7 from Nb5.",
	            "To avoid developing the knights altogether.",
	        },
	        0,
	        "Unlike the French Defence, the Caro-Kann keeps ...e6 delayed so the light-squared bishop gets an active post outside the pawn chain—usually tucking back safely via g6-h7.",
	        "Ng3",
	    },
	    {
	        "con_london_bf4", "london_system", "Early Bishop Exit", "D02", WHITE, 0,
	        "1. d4 d5 2. Nf3 Nf6", "Bf4",
	        "Why does the London System bring out Bf4 *before* playing e3?",
	        {
	            "So the dark-squared bishop isn't locked behind the e3 pawn chain.",
	            "To threaten immediate checkmate on c7.",
	            "Because e3 is illegal before moving the bishop.",
	            "To stop Black from ever playing ...c5.",
	        },
	        0,
	        "Once White plays e3 to build the rock-solid d4-e3-c3 pyramid, the c1 bishop would be trapped inside. Bringing it to f4 first solves that problem forever!",
	        "e3",
	    },
	    {
	        "con_catalan_g3", "catalan_open", "The Catalan Long Diagonal", "E04", WHITE, 1,
	        "1. d4 Nf6 2. c4 e6", "g3",
	        "What does fianchettoing Bg2 achieve against Queen's Gambit setups?",
	        {
	            "Sustained pressure along the h1-a8 diagonal against d5, c6, and b7.",
	            "A rapid checkmate against Black's king on f8.",
	            "Immediate exchange of both pairs of knights.",
	            "Guaranteed control of the h-file.",
	        },
	        0,
	        "Even if Black grabs the c4 pawn, the Catalan bishop radiates across the entire board—tying down Black's queenside development while White castles swiftly.",
	        "Bg2",
	    },
	    {
	        "con_nimzo_bb4", "nimzo_indian_rubinstein", "Fighting the Center With Pieces", "E20", BLACK, 1,
	        "1. d4 Nf6 2. c4 e6 3. Nc3", "Bb4",
	        "Why don't Nimzo-Indian players rush to push ...d5 immediately?",
	        {
	            "Pinning the c3 knight stops White's e4 push indirectly using piece pressure.",
	            "Because ...d5 hangs the queen right away.",
	            "To allow White to build a bigger center on purpose.",
	            "To keep the dark-squared bishop on the kingside.",
	        },
	        0,
	        "The Nimzo-Indian is a masterpiece of prophylaxis: by pinning c3, White cannot freely occupy e4 with a pawn, giving Black balanced play and potential structural targets.",
	        "e3",
	    },
	    {
	        "con_kid_e5", "kings_indian_mar_del_plata", "Closing the Center to Attack", "E97", BLACK, 2,
	        "1. d4 Nf6 2. c4 g6 3. Nc3 Bg7 4. e4 d6 5. Nf3 O-O 6. Be2", "e5",
	        "Why does Black invite White to clamp down with d5?",
	        {
	            "A locked center gives Black a safe base to launch a fierce ...f5 kingside attack.",
	            "It forces a quick draw by repetition.",
	            "It traps White's king on e1 forever.",
	            "It opens the e-file straight to White's queen.",
	        },
	        0,
	        "In closed-center pawn chains, attacks happen on the flank toward which your pawn chain points: White plays c5 on the queenside while Black storms the kingside with ...f5-f4 and ...g5.",
	        "d5",
	    },
	    {
	        "con_dragon_bg7", "sicilian_dragon", "The Fire-Breathing Dragon", "B76", BLACK, 1,
	        "1. e4 c5 2. Nf3 d6 3. d4 cxd4 4. Nxd4 Nf6 5. Nc3 g6 6. Be3", "Bg7",
	        "Why is the g7 bishop called the 'Dragon' bishop and prized above all else?",
	        {
	            "It slices straight through the center toward White's queenside castled king.",
	            "It locks White's h-pawn permanently on h2.",
	            "It defends the d8 queen from checks.",
	            "It forces White to trade queens immediately.",
	        },
	        0,
	        "The Bg7 acts like an extra attacking piece aimed down the long dark-square diagonal—supporting ...Rxc3 sacrifices and keeping both sides in a thrilling attacking race.",
	        "d5",
	    },
	    {
	        "con_alapin_c3", "sicilian_alapin", "The Quiet Anti-Sicilian", "B22", WHITE, 0,
	        "1. e4 c5", "c3",
	        "Why play the humble 2.c3 instead of immediately fighting with 2.Nf3 and 3.d4?",
	        {
	            "To recapture on d4 with a pawn and build a classic e4+d4 duo.",
	            "To prepare an instant queenside attack with Qa4.",
	            "To castle queenside by move 4.",
	            "To trap Black's c-pawn.",
	        },
	        0,
	        "2.c3 sidesteps dozens of razor-sharp Sicilian lines while preparing a strong pawn center that Black must challenge concretely with 2...d5 or 2...Nf6.",
	        "d4",
	    },
	    {
	        "con_english_c4", "english_reversed_sicilian", "A Reversed Sicilian With Tempo", "A20", WHITE, 1,
	        "1. c4 e5", "Nc3",
	        "Why is the English Opening called a flexible hypermodern weapon?",
	        {
	            "It clamps down on d5 while keeping central pawn breaks (d3/d4) undecided.",
	            "It forces Black to resign in under 15 moves.",
	            "It avoids ever developing the kingside bishop.",
	            "It gives up the c4 pawn permanently for an attack.",
	        },
	        0,
	        "Playing 1.c4 and 2.Nc3 (plus g3/Bg2) controls the vital d5 square from the flanks. White enjoys a Sicilian-style structure with an extra tempo in hand!",
	        "g3",
	    },
	};
	return C;
}

// ------------------------------------------------------------------ lookups

inline const OpeningFamilyDef *findOpeningFamily(const std::string &id) {
	for (const auto &f : openingFamilies()) if (f.id == id) return &f;
	return nullptr;
}

inline const OpeningTrapDef *findOpeningTrap(const std::string &id) {
	for (const auto &t : resolvedOpeningTraps()) if (t.id == id) return &t;
	return nullptr;
}

inline std::vector<ResolvedMove> familyMainMoves(const OpeningFamilyDef &f) {
	Position end;
	std::vector<ResolvedMove> ms;
	playPgnLine(f.mainLinePgn, end, &ms);
	return ms;
}

inline std::set<std::string> familyCuratedMoveKeys(const OpeningFamilyDef &f) {
	std::set<std::string> keys;
	auto addLine = [&](const std::string &pgn) {
		Game g;
		std::string err;
		if (!parsePgn(pgn, g, err)) return;
		Position cur = g.start;
		for (const auto &m : g.moves) {
			keys.insert(cur.key() + "|" + m.uci());
			cur = cur.after(m);
		}
	};
	addLine(f.mainLinePgn);
	for (const auto &sl : f.sidelines) addLine(sl.second);
	return keys;
}

// ------------------------------------------------------------------ branching ECO book explorer

inline OpeningPositionInfo inspectOpeningPosition(
    const std::string &fen,
    const std::string &familyId = "",
    const std::string &expectedUci = "") {
	OpeningPositionInfo info;
	Position pos;
	if (!pos.setFen(fen)) pos = Position();
	info.fen = pos.fen();

	const Book &book = Book::get();
	const BookEntry *entry = book.find(pos);
	if (entry) {
		info.name = entry->name;
		info.eco = entry->eco;
		info.ply = entry->ply;
		info.isBook = entry->ply > 0;
		const char *idea = openingIdea(entry->name);
		if (idea && *idea) info.idea = idea;
	}
	const OpeningFamilyDef *fam = familyId.empty() ? nullptr : findOpeningFamily(familyId);
	if (fam && info.idea.empty()) info.idea = fam->idea;
	if (fam && info.name.empty()) { info.name = fam->name; info.eco = fam->eco; }

	std::set<std::string> curated = fam ? familyCuratedMoveKeys(*fam) : std::set<std::string>{};
	std::string posKey = pos.key();
	std::string normExp = normalizeUci4(expectedUci);

	auto addBranch = [&](const Move &m, bool mainlineHint) {
		std::string uci = m.uci();
		for (const auto &b : info.branches) if (b.uci == uci) return;
		Position next = pos.after(m);
		const BookEntry *ne = book.find(next);
		BookBranchInfo bi;
		bi.san = pos.san(m);
		bi.uci = uci;
		bi.from = m.from;
		bi.to = m.to;
		bi.nextFen = next.fen();
		if (ne) {
			bi.nextName = ne->name;
			bi.nextEco = ne->eco;
			bi.replyCount = (int)ne->next.size();
		} else {
			bi.nextName = info.name;
			bi.nextEco = info.eco;
		}
		bi.isCuratedLine = curated.count(posKey + "|" + uci) > 0 ||
		                   (!normExp.empty() && normalizeUci4(uci) == normExp);
		bi.isMainline = mainlineHint || (!normExp.empty() && normalizeUci4(uci) == normExp);
		bi.isSurprise = !bi.isMainline && !bi.isCuratedLine;
		info.branches.push_back(std::move(bi));
	};

	// Ensure expected repertoire move appears first when present.
	if (!normExp.empty()) {
		Move em;
		if (findLegal(pos, expectedUci, em)) addBranch(em, true);
	}
	// Then include curated sideline continuations matching this exact position.
	if (fam) {
		auto scanLine = [&](const std::string &pgn, bool isMain) {
			Game g;
			std::string err;
			if (!parsePgn(pgn, g, err)) return;
			Position cur = g.start;
			for (const auto &m : g.moves) {
				if (cur.key() == posKey) addBranch(m, isMain);
				cur = cur.after(m);
			}
		};
		scanLine(fam->mainLinePgn, true);
		for (const auto &sl : fam->sidelines) scanLine(sl.second, false);
	}
	// Then include real ECO book continuations from a.tsv..e.tsv + built-in theory.
	if (entry) {
		for (size_t i = 0; i < entry->next.size(); i++) {
			Move m;
			if (pos.parseSan(entry->next[i], m)) {
				addBranch(m, info.branches.empty() && i == 0);
			}
		}
	}
	return info;
}

inline bool pickSparringReply(
    const std::string &fen,
    const std::string &familyId,
    const std::string &preferredUci,
    bool preferSurprise,
    std::mt19937 &rng,
    BookBranchInfo &out) {
	OpeningPositionInfo info = inspectOpeningPosition(fen, familyId, preferredUci);
	if (info.branches.empty()) return false;

	if (preferSurprise) {
		std::vector<BookBranchInfo> surprises;
		for (const auto &b : info.branches) {
			if (!b.isMainline || (!preferredUci.empty() && normalizeUci4(b.uci) != normalizeUci4(preferredUci))) {
				surprises.push_back(b);
			}
		}
		if (!surprises.empty()) {
			std::uniform_int_distribution<size_t> d(0, surprises.size() - 1);
			out = surprises[d(rng)];
			out.isSurprise = true;
			return true;
		}
	}

	if (!preferredUci.empty()) {
		std::string np = normalizeUci4(preferredUci);
		for (const auto &b : info.branches) {
			if (normalizeUci4(b.uci) == np) { out = b; return true; }
		}
	}
	// Weighted pick leaning toward mainline/curated lines while still mixing surprises.
	std::uniform_int_distribution<size_t> d(0, std::min<size_t>(info.branches.size() - 1, 3));
	out = info.branches[d(rng)];
	return true;
}

// ------------------------------------------------------------------ instant C++17 move evaluator

inline OpeningMoveEval evaluateOpeningMove(
    const std::string &prevFen,
    const std::string &userUci,
    const std::string &familyId = "",
    const std::string &expectedUci = "") {
	OpeningMoveEval ev;
	Position P;
	if (!P.setFen(prevFen)) {
		ev.severity = "inaccuracy";
		ev.title = "Invalid position";
		ev.explanation = "Could not inspect this position.";
		return ev;
	}
	Move m;
	if (!findLegal(P, userUci, m)) {
		ev.severity = "inaccuracy";
		ev.title = "Illegal move";
		ev.explanation = "That move is not legal from this position.";
		return ev;
	}
	ev.legal = true;
	int mover = P.stm;
	int capVal = seeVal(capturedType(P, m));
	ev.playedSan = P.san(m);
	ev.playedUci = m.uci();
	Position A = P.after(m);
	ev.afterFen = A.fen();

	const Book &book = Book::get();
	const BookEntry *afterEntry = book.find(A);
	if (afterEntry) {
		ev.openingName = afterEntry->name;
		ev.openingEco = afterEntry->eco;
	}

	// Best-known alternative (expected line move first, otherwise top ECO book reply).
	if (!expectedUci.empty()) {
		Move bm;
		if (findLegal(P, expectedUci, bm)) {
			ev.bestSan = P.san(bm);
			ev.bestUci = bm.uci();
			ev.bestFrom = bm.from;
			ev.bestTo = bm.to;
		}
	}
	if (ev.bestUci.empty()) {
		const BookEntry *be = book.find(P);
		if (be && !be->next.empty()) {
			Move bm;
			if (P.parseSan(be->next[0], bm)) {
				ev.bestSan = P.san(bm);
				ev.bestUci = bm.uci();
				ev.bestFrom = bm.from;
				ev.bestTo = bm.to;
			}
		}
	}

	// 1. Exact known opening trap check (matches position + trap move).
	std::string pKey = P.key();
	std::string u4 = normalizeUci4(ev.playedUci);
	for (const auto &tr : resolvedOpeningTraps()) {
		Position tp;
		if (!playPgnLine(tr.setupPgn, tp)) continue;
		if (tp.key() != pKey) continue;
		for (const auto &badSan : tr.trapMovesSan) {
			Move bm;
			if (P.parseSan(badSan, bm) && normalizeUci4(bm.uci()) == u4) {
				ev.inTrap = true;
				ev.trapId = tr.id;
				ev.severity = tr.explanation.find('#') != std::string::npos ? "mate_blunder" : "trap_blunder";
				ev.title = tr.title;
				ev.explanation = tr.explanation;
				resolveSanSequence(A, tr.refutationPgn, ev.refutationUcis, ev.refutationSans);
				if (ev.refutationUcis.empty()) {
					resolveSanSequence(P, tr.refutationPgn, ev.refutationUcis, ev.refutationSans);
				}
				// Extract immediate opponent reply arrow from after `m` if possible
				if (!ev.refutationUcis.empty()) {
					Move rm;
					if (findLegal(A, ev.refutationUcis[0], rm)) {
						ev.threatFrom = rm.from;
						ev.threatTo = rm.to;
						ev.threatSan = A.san(rm);
					} else if (ev.refutationUcis.size() >= 2 && findLegal(A, ev.refutationUcis[1], rm)) {
						ev.threatFrom = rm.from;
						ev.threatTo = rm.to;
						ev.threatSan = A.san(rm);
					}
				}
				return ev;
			}
		}
	}

	// 2. Matches active repertoire expected move.
	if (!expectedUci.empty() && u4 == normalizeUci4(expectedUci)) {
		ev.severity = "repertoire";
		ev.title = "On repertoire!";
		ev.explanation = ev.openingName.empty()
		    ? "Exact main-line move."
		    : ("Matches " + ev.openingName + (ev.openingEco.empty() ? "" : " (" + ev.openingEco + ")") + ".");
		return ev;
	}

	// 3. Instant mate & SEE material blunder check on the resulting position.
	auto threats = threatsAgainst(A, mover, 64);
	Threat worstMate, worstWin;
	bool hasMate = false, hasWin = false;
	for (const auto &t : threats) {
		if (t.kind == "mate" && !hasMate) { worstMate = t; hasMate = true; }
		else if (t.kind == "win" && (!hasWin || t.gain > worstWin.gain)) { worstWin = t; hasWin = true; }
	}
	if (hasMate) {
		ev.severity = "mate_blunder";
		ev.title = "Walks into checkmate!";
		ev.explanation = worstMate.text.empty()
		    ? ("Opponent can mate immediately with " + worstMate.san + ".")
		    : ("Immediate blunder: opponent " + worstMate.text + ".");
		ev.threatFrom = worstMate.m.from;
		ev.threatTo = worstMate.m.to;
		ev.threatSan = worstMate.san;
		ev.refutationUcis.push_back(worstMate.m.uci());
		ev.refutationSans.push_back(worstMate.san);
		ev.materialLoss = 1000;
		return ev;
	}
	if (hasWin && (worstWin.gain - capVal) >= 2) {
		int net = worstWin.gain - capVal;
		ev.severity = "tactical_blunder";
		ev.title = net >= 3 ? ("Hangs material (-" + std::to_string(net) + " pts)") : ("Drops material (-" + std::to_string(net) + " pawns)");
		ev.explanation = worstWin.text.empty()
		    ? ("Opponent can punish with " + worstWin.san + ".")
		    : ("Watch out: opponent " + worstWin.text + ".");
		ev.threatFrom = worstWin.m.from;
		ev.threatTo = worstWin.m.to;
		ev.threatSan = worstWin.san;
		ev.refutationUcis.push_back(worstWin.m.uci());
		ev.refutationSans.push_back(worstWin.san);
		ev.materialLoss = net;
		return ev;
	}

	// 4. Recognized ECO book transposition or sideline!
	if (afterEntry && afterEntry->ply > 0) {
		ev.severity = "book";
		ev.title = "Sound ECO book move";
		ev.explanation = "Transposes to " + afterEntry->name +
		                 (afterEntry->eco.empty() ? "" : " (" + afterEntry->eco + ")") +
		                 (ev.bestSan.empty() ? "." : (". Your main line here is " + ev.bestSan + "."));
		return ev;
	}

	// 5. Non-book opening principle heuristics (engine-free).
	int movedType = typeOf(P.b[m.from]);
	if (P.full <= 8 && movedType == QUEEN && capVal == 0 && !A.inCheck()) {
		ev.severity = "inaccuracy";
		ev.title = "Early queen sortie";
		ev.explanation = "Bringing the queen out early risks losing tempo to minor piece attacks." +
		                 (ev.bestSan.empty() ? "" : (" Consider " + ev.bestSan + " instead."));
		return ev;
	}
	if (P.full <= 6 && movedType == PAWN && (fileOf(m.from) == 5 || fileOf(m.from) == 6) && capVal == 0) {
		ev.severity = "inaccuracy";
		ev.title = "Weakens king shelter";
		ev.explanation = "Pushing the f- or g-pawn early exposes diagonals toward your king." +
		                 (ev.bestSan.empty() ? "" : (" Safer and stronger is " + ev.bestSan + "."));
		return ev;
	}
	if (hasWin && (worstWin.gain - capVal) >= 1) {
		ev.severity = "inaccuracy";
		ev.title = "Leaves a pawn hanging";
		ev.explanation = worstWin.text.empty()
		    ? ("Opponent may win a pawn with " + worstWin.san + ".")
		    : ("Slight slip: opponent " + worstWin.text + ".");
		ev.threatFrom = worstWin.m.from;
		ev.threatTo = worstWin.m.to;
		ev.threatSan = worstWin.san;
		ev.materialLoss = worstWin.gain - capVal;
		return ev;
	}

	ev.severity = "sound";
	ev.title = "Off book (no immediate blunder)";
	ev.explanation = ev.bestSan.empty()
	    ? "Leaves theory without dropping material immediately. Tap Analyze punish line to verify deeply."
	    : ("No instant tactical refutation found. Book theory prefers " + ev.bestSan + "—tap Analyze punish line to compare.");
	return ev;
}

} // namespace ch

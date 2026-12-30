// book.hpp - a compact opening book: names, theory moves and the ideas behind the main openings.
// Lookup is by *position* (not by move order) so transpositions are recognised.
#pragma once
#include <fstream>
#include <mutex>
#include <sstream>
#include <unordered_map>

#include "board.hpp"

namespace ch {

struct OpeningLine { const char *eco, *name, *moves; };

// Only mainstream, sound theory is listed. Shorter "base" lines come first so that early positions
// receive the family name; longer lines refine the name for deeper positions.
inline const std::vector<OpeningLine> &openingLines() {
	static const std::vector<OpeningLine> L = {
	    // ---- 1.e4 e5
	    {"C20", "King's Pawn Game", "1. e4 e5"},
	    {"C40", "King's Knight Opening", "1. e4 e5 2. Nf3"},
	    {"C44", "King's Pawn Game: Open Game", "1. e4 e5 2. Nf3 Nc6"},
	    {"C23", "Bishop's Opening", "1. e4 e5 2. Bc4 Nf6 3. d3 c6 4. Nf3 d5 5. Bb3"},
	    {"C25", "Vienna Game", "1. e4 e5 2. Nc3 Nf6 3. f4 d5 4. fxe5 Nxe4 5. Nf3 Be7 6. d4 O-O 7. Bd3 f5"},
	    {"C26", "Vienna Game: Falkbeer Variation", "1. e4 e5 2. Nc3 Nf6 3. g3 d5 4. exd5 Nxd5 5. Bg2 Nxc3 6. bxc3 Bd6"},
	    {"C30", "King's Gambit", "1. e4 e5 2. f4"},
	    {"C33", "King's Gambit Accepted", "1. e4 e5 2. f4 exf4 3. Nf3 g5 4. h4 g4 5. Ne5 Nf6 6. Bc4 d5 7. exd5 Bd6"},
	    {"C30", "King's Gambit Declined: Classical", "1. e4 e5 2. f4 Bc5 3. Nf3 d6 4. c3 Nf6 5. b4 Bb6 6. Bc4"},
	    {"C31", "King's Gambit: Falkbeer Countergambit", "1. e4 e5 2. f4 d5 3. exd5 e4 4. d3 Nf6 5. dxe4 Nxe4 6. Nf3"},
	    {"C41", "Philidor Defence", "1. e4 e5 2. Nf3 d6 3. d4 Nf6 4. Nc3 Nbd7 5. Bc4 Be7 6. O-O O-O 7. a4 c6"},
	    {"C41", "Philidor Defence: Exchange Variation", "1. e4 e5 2. Nf3 d6 3. d4 exd4 4. Nxd4 Nf6 5. Nc3 Be7 6. Be2 O-O 7. O-O Re8"},
	    {"C42", "Petrov's Defence", "1. e4 e5 2. Nf3 Nf6 3. Nxe5 d6 4. Nf3 Nxe4 5. d4 d5 6. Bd3 Be7 7. O-O Nc6 8. Re1 Bg4 9. c3 f5"},
	    {"C43", "Petrov's Defence: Modern Attack", "1. e4 e5 2. Nf3 Nf6 3. d4 Nxe4 4. Bd3 d5 5. Nxe5 Nd7 6. Nxd7 Bxd7 7. O-O Bd6 8. c4 c6"},
	    {"C44", "Ponziani Opening", "1. e4 e5 2. Nf3 Nc6 3. c3 Nf6 4. d4 Nxe4 5. d5 Ne7 6. Nxe5"},
	    {"C45", "Scotch Game", "1. e4 e5 2. Nf3 Nc6 3. d4 exd4 4. Nxd4"},
	    {"C45", "Scotch Game: Classical Variation", "1. e4 e5 2. Nf3 Nc6 3. d4 exd4 4. Nxd4 Bc5 5. Be3 Qf6 6. c3 Nge7 7. Bc4 Ne5 8. Be2 Qg6"},
	    {"C45", "Scotch Game: Mieses Variation", "1. e4 e5 2. Nf3 Nc6 3. d4 exd4 4. Nxd4 Nf6 5. Nxc6 bxc6 6. e5 Qe7 7. Qe2 Nd5 8. c4 Ba6 9. b3 g6"},
	    {"C44", "Scotch Gambit", "1. e4 e5 2. Nf3 Nc6 3. d4 exd4 4. Bc4 Bc5 5. c3 Nf6 6. e5 d5 7. Bb5 Ne4 8. Nxd4 Bd7"},
	    {"C46", "Four Knights Game", "1. e4 e5 2. Nf3 Nc6 3. Nc3 Nf6"},
	    {"C47", "Four Knights Game: Scotch Variation", "1. e4 e5 2. Nf3 Nc6 3. Nc3 Nf6 4. d4 exd4 5. Nxd4 Bb4 6. Nxc6 bxc6 7. Bd3 d5 8. exd5 cxd5 9. O-O O-O 10. Bg5 c6"},
	    {"C48", "Four Knights Game: Spanish Variation", "1. e4 e5 2. Nf3 Nc6 3. Nc3 Nf6 4. Bb5 Bb4 5. O-O O-O 6. d3 d6 7. Bg5 Bxc3 8. bxc3 Qe7"},
	    {"C50", "Italian Game", "1. e4 e5 2. Nf3 Nc6 3. Bc4"},
	    {"C50", "Italian Game: Giuoco Pianissimo", "1. e4 e5 2. Nf3 Nc6 3. Bc4 Bc5 4. c3 Nf6 5. d3 d6 6. O-O O-O 7. Re1 a6 8. Bb3 Ba7 9. h3 h6"},
	    {"C53", "Italian Game: Giuoco Piano", "1. e4 e5 2. Nf3 Nc6 3. Bc4 Bc5 4. c3 Nf6 5. d4 exd4 6. cxd4 Bb4+ 7. Bd2 Bxd2+ 8. Nbxd2 d5 9. exd5 Nxd5 10. Qb3 Nce7 11. O-O O-O 12. Rfe1 c6"},
	    {"C54", "Italian Game: Classical Variation", "1. e4 e5 2. Nf3 Nc6 3. Bc4 Bc5 4. c3 Nf6 5. d3 d6 6. b4 Bb6 7. a4 a6 8. Nbd2 O-O 9. h3"},
	    {"C51", "Evans Gambit", "1. e4 e5 2. Nf3 Nc6 3. Bc4 Bc5 4. b4 Bxb4 5. c3 Ba5 6. d4 exd4 7. O-O d6 8. cxd4 Bb6"},
	    {"C55", "Italian Game: Two Knights Defence", "1. e4 e5 2. Nf3 Nc6 3. Bc4 Nf6 4. d3 Be7 5. O-O O-O 6. Re1 d6"},
	    {"C57", "Italian Game: Two Knights, Knight Attack", "1. e4 e5 2. Nf3 Nc6 3. Bc4 Nf6 4. Ng5 d5 5. exd5 Na5 6. Bb5+ c6 7. dxc6 bxc6 8. Be2 h6 9. Nf3 e4 10. Ne5 Bd6"},
	    {"C60", "Ruy Lopez", "1. e4 e5 2. Nf3 Nc6 3. Bb5"},
	    {"C65", "Ruy Lopez: Berlin Defence", "1. e4 e5 2. Nf3 Nc6 3. Bb5 Nf6 4. O-O Nxe4 5. d4 Nd6 6. Bxc6 dxc6 7. dxe5 Nf5 8. Qxd8+ Kxd8 9. Nc3 Ke8 10. h3 Bd7"},
	    {"C65", "Ruy Lopez: Berlin Defence, Anti-Berlin", "1. e4 e5 2. Nf3 Nc6 3. Bb5 Nf6 4. d3 Bc5 5. c3 O-O 6. O-O d6 7. Re1 Ne7 8. Nbd2 Ng6"},
	    {"C68", "Ruy Lopez: Exchange Variation", "1. e4 e5 2. Nf3 Nc6 3. Bb5 a6 4. Bxc6 dxc6 5. O-O f6 6. d4 exd4 7. Nxd4 c5 8. Nb3 Qxd1 9. Rxd1"},
	    {"C70", "Ruy Lopez: Morphy Defence", "1. e4 e5 2. Nf3 Nc6 3. Bb5 a6 4. Ba4 Nf6"},
	    {"C78", "Ruy Lopez: Open Variation", "1. e4 e5 2. Nf3 Nc6 3. Bb5 a6 4. Ba4 Nf6 5. O-O Nxe4 6. d4 b5 7. Bb3 d5 8. dxe5 Be6 9. c3 Be7 10. Nbd2 Nc5 11. Bc2 Bg4"},
	    {"C84", "Ruy Lopez: Closed", "1. e4 e5 2. Nf3 Nc6 3. Bb5 a6 4. Ba4 Nf6 5. O-O Be7 6. Re1 b5 7. Bb3 d6 8. c3 O-O 9. h3 Nb8 10. d4 Nbd7"},
	    {"C93", "Ruy Lopez: Closed, Chigorin Variation", "1. e4 e5 2. Nf3 Nc6 3. Bb5 a6 4. Ba4 Nf6 5. O-O Be7 6. Re1 b5 7. Bb3 d6 8. c3 O-O 9. h3 Na5 10. Bc2 c5 11. d4 Qc7 12. Nbd2 cxd4 13. cxd4 Nc6"},
	    {"C89", "Ruy Lopez: Marshall Attack", "1. e4 e5 2. Nf3 Nc6 3. Bb5 a6 4. Ba4 Nf6 5. O-O Be7 6. Re1 b5 7. Bb3 O-O 8. c3 d5 9. exd5 Nxd5 10. Nxe5 Nxe5 11. Rxe5 c6 12. d3 Bd6 13. Re1 Qh4"},
	    // ---- Sicilian
	    {"B20", "Sicilian Defence", "1. e4 c5"},
	    {"B27", "Sicilian Defence: Open", "1. e4 c5 2. Nf3"},
	    {"B50", "Sicilian Defence: Modern Variations", "1. e4 c5 2. Nf3 d6"},
	    {"B56", "Sicilian Defence: Open", "1. e4 c5 2. Nf3 d6 3. d4 cxd4 4. Nxd4 Nf6 5. Nc3"},
	    {"B90", "Sicilian Defence: Najdorf Variation", "1. e4 c5 2. Nf3 d6 3. d4 cxd4 4. Nxd4 Nf6 5. Nc3 a6"},
	    {"B90", "Sicilian Defence: Najdorf, English Attack", "1. e4 c5 2. Nf3 d6 3. d4 cxd4 4. Nxd4 Nf6 5. Nc3 a6 6. Be3 e5 7. Nb3 Be6 8. f3 Be7 9. Qd2 O-O 10. O-O-O Nbd7 11. g4 b5"},
	    {"B96", "Sicilian Defence: Najdorf, 6.Bg5", "1. e4 c5 2. Nf3 d6 3. d4 cxd4 4. Nxd4 Nf6 5. Nc3 a6 6. Bg5 e6 7. f4 Be7 8. Qf3 Qc7 9. O-O-O Nbd7 10. g4 b5 11. Bxf6 Nxf6 12. g5 Nd7"},
	    {"B97", "Sicilian Defence: Najdorf, Poisoned Pawn", "1. e4 c5 2. Nf3 d6 3. d4 cxd4 4. Nxd4 Nf6 5. Nc3 a6 6. Bg5 e6 7. f4 Qb6 8. Qd2 Qxb2 9. Rb1 Qa3"},
	    {"B70", "Sicilian Defence: Dragon Variation", "1. e4 c5 2. Nf3 d6 3. d4 cxd4 4. Nxd4 Nf6 5. Nc3 g6"},
	    {"B76", "Sicilian Defence: Dragon, Yugoslav Attack", "1. e4 c5 2. Nf3 d6 3. d4 cxd4 4. Nxd4 Nf6 5. Nc3 g6 6. Be3 Bg7 7. f3 O-O 8. Qd2 Nc6 9. Bc4 Bd7 10. O-O-O Rc8 11. Bb3 Ne5 12. h4 h5 13. Bg5"},
	    {"B80", "Sicilian Defence: Scheveningen Variation", "1. e4 c5 2. Nf3 d6 3. d4 cxd4 4. Nxd4 Nf6 5. Nc3 e6 6. Be2 Be7 7. O-O O-O 8. f4 Nc6 9. Be3 Bd7"},
	    {"B60", "Sicilian Defence: Richter-Rauzer Variation", "1. e4 c5 2. Nf3 d6 3. d4 cxd4 4. Nxd4 Nf6 5. Nc3 Nc6 6. Bg5 e6 7. Qd2 a6 8. O-O-O Bd7 9. f4 Be7"},
	    {"B33", "Sicilian Defence: Sveshnikov Variation", "1. e4 c5 2. Nf3 Nc6 3. d4 cxd4 4. Nxd4 Nf6 5. Nc3 e5 6. Ndb5 d6 7. Bg5 a6 8. Na3 b5 9. Nd5 Be7 10. Bxf6 Bxf6 11. c3 O-O 12. Nc2 Bg5"},
	    {"B46", "Sicilian Defence: Taimanov Variation", "1. e4 c5 2. Nf3 e6 3. d4 cxd4 4. Nxd4 Nc6 5. Nc3 Qc7 6. Be3 a6 7. Qd2 Nf6 8. O-O-O Bb4"},
	    {"B42", "Sicilian Defence: Kan Variation", "1. e4 c5 2. Nf3 e6 3. d4 cxd4 4. Nxd4 a6 5. Bd3 Nc6 6. Nxc6 bxc6 7. O-O d5"},
	    {"B22", "Sicilian Defence: Alapin Variation", "1. e4 c5 2. c3 Nf6 3. e5 Nd5 4. d4 cxd4 5. Nf3 Nc6 6. cxd4 d6 7. Bc4 Nb6 8. Bb5 dxe5 9. Nxe5"},
	    {"B23", "Sicilian Defence: Closed", "1. e4 c5 2. Nc3 Nc6 3. g3 g6 4. Bg2 Bg7 5. d3 d6 6. Be3"},
	    {"B21", "Sicilian Defence: Smith-Morra Gambit", "1. e4 c5 2. d4 cxd4 3. c3 dxc3 4. Nxc3 Nc6 5. Nf3 d6 6. Bc4 e6 7. O-O Nf6 8. Qe2 Be7 9. Rd1 e5"},
	    {"B23", "Sicilian Defence: Grand Prix Attack", "1. e4 c5 2. Nc3 Nc6 3. f4 g6 4. Nf3 Bg7 5. Bc4 e6"},
	    {"B31", "Sicilian Defence: Rossolimo Variation", "1. e4 c5 2. Nf3 Nc6 3. Bb5 g6 4. Bxc6 dxc6 5. d3 Bg7 6. h3 Nf6 7. Nc3 Qc7"},
	    // ---- French / Caro-Kann / others
	    {"C00", "French Defence", "1. e4 e6 2. d4 d5"},
	    {"C02", "French Defence: Advance Variation", "1. e4 e6 2. d4 d5 3. e5 c5 4. c3 Nc6 5. Nf3 Qb6 6. a3 Nh6 7. b4 cxd4 8. cxd4 Nf5"},
	    {"C07", "French Defence: Tarrasch Variation", "1. e4 e6 2. d4 d5 3. Nd2 c5 4. exd5 exd5 5. Ngf3 Nc6 6. Bb5 Bd6 7. dxc5 Bxc5 8. O-O Nge7"},
	    {"C05", "French Defence: Tarrasch, Closed", "1. e4 e6 2. d4 d5 3. Nd2 Nf6 4. e5 Nfd7 5. Bd3 c5 6. c3 Nc6 7. Ne2 cxd4 8. cxd4 f6 9. exf6 Nxf6 10. Nf3 Bd6 11. O-O O-O"},
	    {"C15", "French Defence: Winawer Variation", "1. e4 e6 2. d4 d5 3. Nc3 Bb4 4. e5 c5 5. a3 Bxc3+ 6. bxc3 Ne7 7. Qg4 Qc7 8. Qxg7 Rg8 9. Qxh7 cxd4 10. Ne2 Nbc6 11. f4 Bd7 12. Qd3 dxc3 13. Qxc3 O-O-O"},
	    {"C11", "French Defence: Classical Variation", "1. e4 e6 2. d4 d5 3. Nc3 Nf6 4. Bg5 Be7 5. e5 Nfd7 6. Bxe7 Qxe7 7. f4 O-O 8. Nf3 c5"},
	    {"C01", "French Defence: Exchange Variation", "1. e4 e6 2. d4 d5 3. exd5 exd5 4. Nf3 Bd6 5. Bd3 Nf6 6. O-O O-O 7. Bg5 Bg4"},
	    {"B10", "Caro-Kann Defence", "1. e4 c6 2. d4 d5"},
	    {"B18", "Caro-Kann Defence: Classical Variation", "1. e4 c6 2. d4 d5 3. Nc3 dxe4 4. Nxe4 Bf5 5. Ng3 Bg6 6. h4 h6 7. Nf3 Nd7 8. h5 Bh7 9. Bd3 Bxd3 10. Qxd3 e6"},
	    {"B12", "Caro-Kann Defence: Advance Variation", "1. e4 c6 2. d4 d5 3. e5 Bf5 4. Nf3 e6 5. Be2 c5"},
	    {"B13", "Caro-Kann Defence: Panov Attack", "1. e4 c6 2. d4 d5 3. exd5 cxd5 4. c4 Nf6 5. Nc3 e6 6. Nf3 Bb4 7. cxd5 Nxd5 8. Bd2 Nc6"},
	    {"B13", "Caro-Kann Defence: Exchange Variation", "1. e4 c6 2. d4 d5 3. exd5 cxd5 4. Bd3 Nc6 5. c3 Nf6 6. Bf4 Bg4 7. Qb3 Qd7"},
	    {"B01", "Scandinavian Defence", "1. e4 d5 2. exd5 Qxd5 3. Nc3 Qa5 4. d4 Nf6 5. Nf3 c6 6. Bc4 Bf5"},
	    {"B01", "Scandinavian Defence: Modern Variation", "1. e4 d5 2. exd5 Nf6 3. d4 Nxd5 4. Nf3 Bg4 5. Be2 e6"},
	    {"B07", "Pirc Defence", "1. e4 d6 2. d4 Nf6 3. Nc3 g6 4. Nf3 Bg7 5. Be2 O-O 6. O-O c6"},
	    {"B09", "Pirc Defence: Austrian Attack", "1. e4 d6 2. d4 Nf6 3. Nc3 g6 4. f4 Bg7 5. Nf3 O-O 6. Bd3 Na6 7. O-O c5 8. d5 Nc7 9. a4 b6"},
	    {"B06", "Modern Defence", "1. e4 g6 2. d4 Bg7 3. Nc3 d6 4. Nf3 Nf6 5. Be2 O-O 6. O-O"},
	    {"B02", "Alekhine's Defence", "1. e4 Nf6 2. e5 Nd5 3. d4 d6 4. Nf3 Bg4 5. Be2 e6 6. O-O Be7 7. h3 Bh5"},
	    {"B03", "Alekhine's Defence: Four Pawns Attack", "1. e4 Nf6 2. e5 Nd5 3. d4 d6 4. c4 Nb6 5. f4 dxe5 6. fxe5 Nc6 7. Be3 Bf5 8. Nc3 e6 9. Nf3 Be7 10. Be2 O-O 11. O-O f6"},
	    // ---- 1.d4 d5
	    {"D00", "Queen's Pawn Game", "1. d4 d5"},
	    {"D02", "Queen's Pawn Game: Zukertort", "1. d4 d5 2. Nf3 Nf6"},
	    {"D06", "Queen's Gambit", "1. d4 d5 2. c4"},
	    {"D30", "Queen's Gambit Declined", "1. d4 d5 2. c4 e6"},
	    {"D35", "Queen's Gambit Declined: Exchange Variation", "1. d4 d5 2. c4 e6 3. Nc3 Nf6 4. cxd5 exd5 5. Bg5 c6 6. Qc2 Be7 7. e3 Nbd7 8. Bd3 O-O 9. Nge2 Re8"},
	    {"D58", "Queen's Gambit Declined: Orthodox Defence", "1. d4 d5 2. c4 e6 3. Nc3 Nf6 4. Bg5 Be7 5. e3 O-O 6. Nf3 Nbd7 7. Rc1 c6 8. Bd3 dxc4 9. Bxc4 Nd5 10. Bxe7 Qxe7 11. O-O Nxc3 12. Rxc3 e5"},
	    {"D31", "Queen's Gambit Declined: Ragozin Defence", "1. d4 d5 2. c4 e6 3. Nc3 Nf6 4. Nf3 Bb4 5. Bg5 h6 6. Bh4 dxc4"},
	    {"D52", "Queen's Gambit Declined: Cambridge Springs", "1. d4 d5 2. c4 e6 3. Nc3 Nf6 4. Bg5 Nbd7 5. e3 c6 6. Nf3 Qa5 7. Nd2 Bb4"},
	    {"D34", "Queen's Gambit Declined: Tarrasch Defence", "1. d4 d5 2. c4 e6 3. Nc3 c5 4. cxd5 exd5 5. Nf3 Nc6 6. g3 Nf6 7. Bg2 Be7 8. O-O O-O 9. Bg5 cxd4 10. Nxd4 h6 11. Be3 Re8"},
	    {"D20", "Queen's Gambit Accepted", "1. d4 d5 2. c4 dxc4 3. Nf3 Nf6 4. e3 e6 5. Bxc4 c5 6. O-O a6 7. Qe2 b5 8. Bb3 Bb7 9. Rd1 Nbd7"},
	    {"D10", "Slav Defence", "1. d4 d5 2. c4 c6 3. Nf3 Nf6 4. Nc3 dxc4 5. a4 Bf5 6. e3 e6 7. Bxc4 Bb4 8. O-O Nbd7 9. Qe2 Bg6"},
	    {"D43", "Semi-Slav Defence", "1. d4 d5 2. c4 c6 3. Nf3 Nf6 4. Nc3 e6 5. e3 Nbd7 6. Bd3 dxc4 7. Bxc4 b5 8. Bd3"},
	    {"D44", "Semi-Slav Defence: Botvinnik System", "1. d4 d5 2. c4 c6 3. Nf3 Nf6 4. Nc3 e6 5. Bg5 dxc4 6. e4 b5 7. e5 h6 8. Bh4 g5 9. Nxg5 hxg5 10. Bxg5 Nbd7 11. exf6 Bb7 12. g3 c5 13. d5 Qb6"},
	    {"D00", "London System", "1. d4 d5 2. Bf4 Nf6 3. e3 c5 4. c3 Nc6 5. Nd2 e6 6. Ngf3 Bd6 7. Bg3 O-O 8. Bd3 b6"},
	    {"D02", "London System: Zukertort", "1. d4 d5 2. Nf3 Nf6 3. Bf4 e6 4. e3 Be7 5. Bd3 O-O 6. Nbd2 c5 7. c3 Nc6"},
	    {"D05", "Colle System", "1. d4 d5 2. Nf3 Nf6 3. e3 e6 4. Bd3 c5 5. c3 Nc6 6. Nbd2 Bd6 7. O-O O-O 8. dxc5 Bxc5 9. e4"},
	    {"D01", "Veresov Opening", "1. d4 d5 2. Nc3 Nf6 3. Bg5 Nbd7 4. f3 c6 5. e4 dxe4 6. fxe4 e5"},
	    {"D08", "Queen's Gambit: Albin Countergambit", "1. d4 d5 2. c4 e5 3. dxe5 d4 4. Nf3 Nc6 5. g3 Be6"},
	    // ---- Indian systems
	    {"A45", "Indian Defence", "1. d4 Nf6"},
	    {"E00", "Indian Defence: Queen's Pawn", "1. d4 Nf6 2. c4 e6"},
	    {"E20", "Nimzo-Indian Defence", "1. d4 Nf6 2. c4 e6 3. Nc3 Bb4"},
	    {"E41", "Nimzo-Indian Defence: Rubinstein System", "1. d4 Nf6 2. c4 e6 3. Nc3 Bb4 4. e3 O-O 5. Bd3 d5 6. Nf3 c5 7. O-O Nc6 8. a3 Bxc3 9. bxc3 dxc4 10. Bxc4 Qc7 11. Bd3 e5"},
	    {"E32", "Nimzo-Indian Defence: Classical Variation", "1. d4 Nf6 2. c4 e6 3. Nc3 Bb4 4. Qc2 O-O 5. a3 Bxc3+ 6. Qxc3 b6 7. Bg5 Bb7"},
	    {"E12", "Queen's Indian Defence", "1. d4 Nf6 2. c4 e6 3. Nf3 b6 4. g3 Bb7 5. Bg2 Be7 6. O-O O-O 7. Nc3 Ne4"},
	    {"E11", "Bogo-Indian Defence", "1. d4 Nf6 2. c4 e6 3. Nf3 Bb4+ 4. Bd2 Qe7 5. g3 Nc6 6. Nc3 Bxc3 7. Bxc3"},
	    {"E04", "Catalan Opening", "1. d4 Nf6 2. c4 e6 3. g3 d5 4. Bg2 Be7 5. Nf3 O-O 6. O-O dxc4 7. Qc2 a6 8. Qxc4 b5 9. Qc2 Bb7"},
	    {"E06", "Catalan Opening: Closed", "1. d4 Nf6 2. c4 e6 3. g3 d5 4. Bg2 Be7 5. Nf3 O-O 6. O-O Nbd7 7. Qc2 c6"},
	    {"E60", "King's Indian Defence", "1. d4 Nf6 2. c4 g6 3. Nc3 Bg7 4. e4 d6"},
	    {"E97", "King's Indian Defence: Classical, Mar del Plata", "1. d4 Nf6 2. c4 g6 3. Nc3 Bg7 4. e4 d6 5. Nf3 O-O 6. Be2 e5 7. O-O Nc6 8. d5 Ne7 9. Ne1 Nd7 10. Be3 f5 11. f3 f4 12. Bf2 g5"},
	    {"E70", "King's Indian Defence: Sämisch Variation", "1. d4 Nf6 2. c4 g6 3. Nc3 Bg7 4. e4 d6 5. f3 O-O 6. Be3"},
	    {"E76", "King's Indian Defence: Four Pawns Attack", "1. d4 Nf6 2. c4 g6 3. Nc3 Bg7 4. e4 d6 5. f4 O-O 6. Nf3 c5 7. d5 e6"},
	    {"E62", "King's Indian Defence: Fianchetto Variation", "1. d4 Nf6 2. c4 g6 3. Nf3 Bg7 4. g3 O-O 5. Bg2 d6 6. O-O Nbd7 7. Nc3 e5 8. e4 c6"},
	    {"E73", "King's Indian Defence: Averbakh Variation", "1. d4 Nf6 2. c4 g6 3. Nc3 Bg7 4. e4 d6 5. Be2 O-O 6. Bg5 c5"},
	    {"D80", "Grünfeld Defence", "1. d4 Nf6 2. c4 g6 3. Nc3 d5"},
	    {"D85", "Grünfeld Defence: Exchange Variation", "1. d4 Nf6 2. c4 g6 3. Nc3 d5 4. cxd5 Nxd5 5. e4 Nxc3 6. bxc3 Bg7 7. Bc4 c5 8. Ne2 Nc6 9. Be3 O-O"},
	    {"D97", "Grünfeld Defence: Russian System", "1. d4 Nf6 2. c4 g6 3. Nc3 d5 4. Nf3 Bg7 5. Qb3 dxc4 6. Qxc4 O-O 7. e4 Bg4 8. Be3 Nfd7"},
	    {"A60", "Benoni Defence", "1. d4 Nf6 2. c4 c5 3. d5 e6 4. Nc3 exd5 5. cxd5 d6 6. e4 g6 7. Nf3 Bg7 8. Be2 O-O 9. O-O Re8 10. Nd2 Na6"},
	    {"A67", "Benoni Defence: Taimanov Variation", "1. d4 Nf6 2. c4 c5 3. d5 e6 4. Nc3 exd5 5. cxd5 d6 6. e4 g6 7. f4 Bg7 8. Bb5+ Nfd7"},
	    {"A57", "Benko Gambit", "1. d4 Nf6 2. c4 c5 3. d5 b5 4. cxb5 a6 5. bxa6 Bxa6 6. Nc3 d6 7. e4 Bxf1 8. Kxf1 g6 9. g3 Bg7 10. Kg2 O-O"},
	    {"A80", "Dutch Defence", "1. d4 f5"},
	    {"A91", "Dutch Defence: Classical Variation", "1. d4 f5 2. c4 Nf6 3. g3 e6 4. Bg2 Be7 5. Nf3 O-O 6. O-O d6 7. Nc3 Qe8 8. Re1 Qh5"},
	    {"A92", "Dutch Defence: Stonewall Variation", "1. d4 f5 2. c4 Nf6 3. g3 e6 4. Bg2 d5 5. Nf3 c6 6. O-O Bd6"},
	    {"A87", "Dutch Defence: Leningrad Variation", "1. d4 f5 2. g3 Nf6 3. Bg2 g6 4. Nf3 Bg7 5. O-O O-O 6. c4 d6 7. Nc3 Qe8"},
	    {"A45", "Trompowsky Attack", "1. d4 Nf6 2. Bg5 Ne4 3. Bf4 c5 4. f3 Qa5+ 5. c3 Nf6 6. d5"},
	    {"A46", "Indian Defence: London System", "1. d4 Nf6 2. Bf4 d5 3. e3 c5 4. c3 Nc6 5. Nd2 e6 6. Ngf3 Bd6 7. Bg3 O-O 8. Bd3"},
	    // ---- Flank openings
	    {"A10", "English Opening", "1. c4"},
	    {"A30", "English Opening: Symmetrical Variation", "1. c4 c5 2. Nc3 Nc6 3. g3 g6 4. Bg2 Bg7 5. Nf3 e6 6. O-O Nge7 7. d3 O-O 8. a3"},
	    {"A20", "English Opening: Reversed Sicilian", "1. c4 e5 2. Nc3 Nf6 3. Nf3 Nc6 4. g3 d5 5. cxd5 Nxd5 6. Bg2 Nb6 7. O-O Be7 8. d3 O-O"},
	    {"A15", "English Opening: Anglo-Indian Defence", "1. c4 Nf6 2. Nc3 e6 3. Nf3 d5 4. d4 Be7 5. Bf4 O-O 6. e3 c5"},
	    {"A04", "Zukertort Opening", "1. Nf3"},
	    {"A09", "Réti Opening", "1. Nf3 d5 2. c4 e6 3. g3 Nf6 4. Bg2 Be7 5. O-O O-O 6. b3 c5 7. Bb2"},
	    {"A07", "King's Indian Attack", "1. Nf3 d5 2. g3 c5 3. Bg2 Nc6 4. O-O e5 5. d3 Nf6 6. Nbd2 Be7 7. e4 O-O 8. Re1"},
	    {"A05", "Réti Opening: King's Indian Attack", "1. Nf3 Nf6 2. g3 g6 3. Bg2 Bg7 4. O-O O-O 5. d3 d6 6. Nbd2 Nc6 7. e4 e5"},
	    {"A02", "Bird Opening", "1. f4 d5 2. Nf3 Nf6 3. e3 g6 4. Be2 Bg7 5. O-O O-O 6. d3 c5"},
	    {"A01", "Nimzo-Larsen Attack", "1. b3 e5 2. Bb2 Nc6 3. e3 d5 4. Bb5"},
	};
	return L;
}

struct BookEntry {
	std::string name, eco;
	std::vector<std::string> next; // SAN moves that theory plays from this position
	int ply = 0;                   // how deep this position is (half-moves from the start)
};

class Book {
	struct DynamicLine {
		std::string eco, name, moves;
	};
	std::unordered_map<std::string, BookEntry> map_;
	std::vector<std::string> errors_;
	std::string loadedDir_;
	std::mutex mu_;

	void rebuildFrom(const std::vector<DynamicLine> &lines) {
		std::unordered_map<std::string, BookEntry> nextMap;
		std::vector<std::string> nextErrors;
		// pass 1: names that END a line are the most specific names for their position
		std::unordered_map<std::string, std::pair<std::string, std::string>> endName;
		struct Path {
			std::vector<std::string> san;
			std::vector<std::string> keys;
		};
		std::vector<Path> paths;
		paths.reserve(lines.size());
		for (const auto &l : lines) {
			Game g;
			std::string err;
			if (!parsePgn(l.moves, g, err) || g.moves.empty()) {
				nextErrors.push_back(l.name + ": " + (err.empty() ? "no moves" : err));
				paths.emplace_back();
				continue;
			}
			Path p;
			p.san.reserve(g.moves.size());
			p.keys.reserve(g.moves.size() + 1);
			Position cur = g.start;
			p.keys.push_back(cur.key());
			for (const auto &m : g.moves) {
				p.san.push_back(cur.san(m));
				cur = cur.after(m);
				p.keys.push_back(cur.key());
			}
			// Prefer the first (or canonical) ending name; Lichess TSVs put core names cleanly.
			auto it = endName.find(p.keys.back());
			if (it == endName.end()) {
				endName[p.keys.back()] = {l.name, l.eco};
			}
			paths.push_back(std::move(p));
		}
		// pass 2: fill the map, each unnamed position inherits the nearest named ancestor on its line
		for (size_t li = 0; li < paths.size(); li++) {
			const auto &p = paths[li];
			if (p.keys.size() < 2) continue;
			std::string curName = lines[li].name, curEco = lines[li].eco;
			std::vector<std::pair<std::string, std::string>> nm(p.keys.size(), {curName, curEco});
			std::string lastName, lastEco;
			bool have = false;
			for (size_t i = 0; i < p.keys.size(); i++) {
				auto it = endName.find(p.keys[i]);
				if (it != endName.end()) {
					lastName = it->second.first;
					lastEco = it->second.second;
					have = true;
				}
				if (have) nm[i] = {lastName, lastEco};
			}
			for (size_t i = 1; i < p.keys.size(); i++) {
				auto &e = nextMap[p.keys[i]];
				if (e.name.empty()) {
					e.name = nm[i].first;
					e.eco = nm[i].second;
					e.ply = (int)i;
				}
				if (i < p.keys.size() - 1) {
					auto &v = e.next;
					if (std::find(v.begin(), v.end(), p.san[i]) == v.end() && v.size() < 12) {
						v.push_back(p.san[i]);
					}
				}
			}
			auto &st = nextMap[p.keys[0]];
			if (st.name.empty()) st.name = "Starting position";
			if (std::find(st.next.begin(), st.next.end(), p.san[0]) == st.next.end()) {
				st.next.push_back(p.san[0]);
			}
		}
		map_ = std::move(nextMap);
		errors_ = std::move(nextErrors);
	}

	static std::vector<DynamicLine> builtInLines() {
		std::vector<DynamicLine> out;
		const auto &base = openingLines();
		out.reserve(base.size());
		for (const auto &l : base) out.push_back({l.eco, l.name, l.moves});
		return out;
	}

  public:
	Book() {
		rebuildFrom(builtInLines());
	}

	// Load lichess-org/chess-openings TSV volumes (a.tsv..e.tsv) from `dir`.
	// Format per line: eco\tname\tpgn (first header line skipped).
	// Returns the number of TSV opening lines loaded (0 if directory had no readable TSVs).
	size_t loadFromDir(const std::string &dir) {
		std::lock_guard<std::mutex> lk(mu_);
		if (dir.empty()) return 0;
		if (dir == loadedDir_ && !map_.empty()) return map_.size();
		std::vector<DynamicLine> tsvLines;
		static const char *files[] = {"a.tsv", "b.tsv", "c.tsv", "d.tsv", "e.tsv"};
		std::string baseDir = dir;
		while (baseDir.size() > 1 && baseDir.back() == '/') baseDir.pop_back();
		for (const char *fn : files) {
			std::ifstream in(baseDir + "/" + fn);
			if (!in) continue;
			std::string line;
			bool first = true;
			while (std::getline(in, line)) {
				if (!line.empty() && line.back() == '\r') line.pop_back();
				if (line.empty()) continue;
				if (first) {
					first = false;
					if (line.rfind("eco\t", 0) == 0) continue;
				}
				size_t t1 = line.find('\t');
				if (t1 == std::string::npos) continue;
				size_t t2 = line.find('\t', t1 + 1);
				if (t2 == std::string::npos) continue;
				std::string eco = line.substr(0, t1);
				std::string name = line.substr(t1 + 1, t2 - t1 - 1);
				std::string pgn = line.substr(t2 + 1);
				if (!eco.empty() && !name.empty() && !pgn.empty()) {
					tsvLines.push_back({std::move(eco), std::move(name), std::move(pgn)});
				}
			}
		}
		if (tsvLines.empty()) return 0;
		// Append built-in fallback lines so classic short family labels remain present if omitted.
		auto builtIn = builtInLines();
		tsvLines.insert(tsvLines.end(), builtIn.begin(), builtIn.end());
		rebuildFrom(tsvLines);
		loadedDir_ = dir;
		return map_.size();
	}

	static Book &get() { static Book b; return b; }
	const std::vector<std::string> &errors() const { return errors_; }
	size_t size() const { return map_.size(); }
	const BookEntry *find(const Position &p) const {
		auto it = map_.find(p.key());
		return it == map_.end() ? nullptr : &it->second;
	}
	// true if `p` (the position AFTER a move) is a known theory position
	bool isBook(const Position &p) const { auto e = find(p); return e && e->ply > 0; }
};

// ---- short, accurate descriptions of what each opening family is trying to do
struct OpeningIdea { const char *key; const char *text; };
inline const char *openingIdea(const std::string &name) {
	static const OpeningIdea I[] = {
	    {"Najdorf", "Black plays ...a6 to stop Nb5 and prepare ...e5 or ...b5, keeping a flexible, counter-attacking structure. White usually attacks on the kingside (English Attack with Be3, f3, Qd2, g4) while Black counter-attacks on the queenside and in the centre."},
	    {"Dragon", "Black fianchettoes the bishop on g7 to aim at White's queenside along the long diagonal. White castles queenside and attacks with h4-h5, while Black uses the open c-file and the dragon bishop for counterplay. It is sharp: both kings are attacked."},
	    {"Sicilian", "Black fights for the centre with a flank pawn instead of copying White. The d-file opens, so Black gets queenside counterplay along the c-file while White often attacks the king. Positions are unbalanced and tactical."},
	    {"Ruy Lopez", "White pins/pressures the knight that defends e5 and builds a lasting central initiative. Play is slow and strategic: White keeps a small space advantage and Black aims for solid pieces and later ...d5 or ...f5 breaks."},
	    {"Italian", "White develops the bishop to c4 toward f7 and aims for a quick d4 or a slow build-up with c3/d3. The classic ideas are central control, rapid development and castling before the opponent."},
	    {"Giuoco", "A patient Italian set-up: c3, d3, Re1 and Nbd2-f1-g3, preparing the d4 break at the right moment."},
	    {"Scotch", "White opens the centre immediately with d4. Open lines favour the side with better development, so both sides should develop quickly and watch their king."},
	    {"Petrov", "Black copies White and counter-attacks e4 instead of defending e5. It is a solid, symmetrical defence that is hard to beat; play often heads to equal endgames, so White needs patience."},
	    {"Philidor", "Black defends e5 with ...d6, a solid but slightly passive set-up. Black accepts less space in return for a safe structure and aims for ...exd4 or a later ...c6/...Nbd7."},
	    {"Four Knights", "Both sides develop all knights symmetrically. It is a classical, solid opening where the plan is to castle, play d3/d4 and complete development safely."},
	    {"Vienna", "White develops the queen's knight first, keeping the f-pawn free for f4 (an improved King's Gambit) with a fast attack on e5."},
	    {"King's Gambit", "White offers the f-pawn to deflect Black's e-pawn and open the f-file for a quick attack. It trades safety for initiative, so both kings are exposed."},
	    {"Bishop's Opening", "White develops the bishop toward f7 before the knight, keeping options of d3/Nf3 and a central break with f4 or d4."},
	    {"French", "Black builds a solid pawn chain with ...e6/...d5 and attacks White's centre with ...c5. Black's light-squared bishop is the 'bad piece', so Black often tries to exchange it or free the position; White gets space."},
	    {"Winawer", "Black pins the knight and, after ...Bxc3+, doubles White's pawns for the bishop pair and kingside pressure; White gets a space advantage and attacking chances on the kingside."},
	    {"Caro-Kann", "Black prepares ...d5 with ...c6, keeping a very solid structure and an easy development of the light-squared bishop outside the pawn chain. Endgames are good for Black."},
	    {"Scandinavian", "Black hits e4 at once with ...d5. After exd5 the queen recaptures, so Black must be careful about tempo losses to Nc3, but gets a solid, easy-to-understand game."},
	    {"Pirc", "Black lets White occupy the centre and plans to attack it later from the flanks with ...g6, ...Bg7 and ...c5 or ...e5. It is flexible but demands accurate timing."},
	    {"Modern", "The same idea as the Pirc with ...g6 and ...Bg7: Black delays ...Nf6 and challenges White's centre later."},
	    {"Alekhine", "Black provokes e5 so that White's pawns become targets, then attacks the overextended centre. White gets space but must keep the centre protected."},
	    {"Queen's Gambit Accepted", "Black takes the c4 pawn but cannot hold it for long; the plan is to give it back for free development and a solid centre, while White gets the centre and tries to regain the pawn."},
	    {"Queen's Gambit Declined", "Black declines the pawn and defends d5 with ...e6. The structure is solid; the typical battle is over the centre and the c- and e-files, with White enjoying slightly more space."},
	    {"Queen's Gambit", "White offers the c-pawn to deflect Black's d-pawn and gain a strong centre. If Black takes, White regains the pawn with good development."},
	    {"Slav", "Black defends d5 with ...c6 and keeps the light-squared bishop free to develop outside the pawn chain, a very solid way to meet the Queen's Gambit."},
	    {"London", "White builds a flexible, easy-to-learn pawn structure (Bf4, e3, c3, Nbd2, Bd3) that works against nearly everything, aiming for a safe position and a later e4 break."},
	    {"Colle", "White sets up e3/Bd3/Nbd2 and prepares the central break e4. A reliable system with a clear plan."},
	    {"Veresov", "White develops the knight to c3 and the bishop to g5 early, creating tension on d5 and aiming for a quick e4 break."},
	    {"Catalan", "White fianchettoes the king's bishop to put long-term pressure on Black's queenside and the c6/b7 squares, often winning back a pawn on c4 with a nagging initiative."},
	    {"Nimzo-Indian", "Black pins the knight on c3 to control e4 and prepares to double White's pawns. A flexible, respected defence: Black fights for the centre with pieces rather than pawns."},
	    {"Queen's Indian", "Black fianchettoes the queen's bishop to control e4 and the long diagonal, a solid defence where Black aims to hold the e4 square and the centre with pieces."},
	    {"Bogo-Indian", "Black pins the bishop-check, forcing a concession on the queenside. A safe way to reach an equal, flexible structure."},
	    {"King's Indian", "Black lets White take the centre, then attacks it with pieces and pawn breaks (...e5 or ...c5). A typical plan is a kingside pawn storm with ...f5 while White attacks on the queenside."},
	    {"Gr\xC3\xBCnfeld", "Black allows a big pawn centre and attacks it at once with pieces and ...c5, using the long diagonal bishop on g7. Dynamic play: if White's centre holds, Black is in trouble; if it falls, Black is better."},
	    {"Benoni", "Black accepts a space disadvantage for dynamic counterplay with ...b5 and pressure on the e- and c-files; the d5 pawn of White cramps Black but is a target."},
	    {"Benko", "Black sacrifices a pawn on the queenside for long-term pressure on the a- and b-files and the long diagonal."},
	    {"Dutch", "Black fights for e4 and the kingside with ...f5. It is aggressive but weakens the king's position and the e6 square."},
	    {"Trompowsky", "White attacks the knight early with Bg5, aiming to create an unbalanced structure and avoid the mainline theory."},
	    {"English", "White starts with c4 to control d5 and keeps the central pawn structure flexible. Play often transposes into other openings; the idea is a slow, strategic fight for the centre."},
	    {"R\xC3\xA9ti", "White develops pieces first (Nf3, g3, Bg2) and challenges the centre from the flanks instead of occupying it with pawns - 'hypermodern' play."},
	    {"King's Indian Attack", "A flexible set-up with Nf3, g3, Bg2, O-O, d3 and e4 that works against almost any Black defence; White attacks on the kingside."},
	    {"Bird", "White controls e5 with f4 and aims for a kingside initiative, accepting a slight weakening of the king's position."},
	    {"Zukertort", "A flexible first move that develops a knight and keeps the pawn structure open; the game often transposes to d4 or c4 systems."},
	    {"Larsen", "White fianchettoes the queen's bishop to pressure the long diagonal and e5 from a distance."},
	    {"King's Pawn Game", "White takes the centre with e4 and opens lines for the queen and bishop. Rapid development, castling early and fighting for d4/d5 are the main ideas."},
	    {"Queen's Pawn", "White takes space in the centre with d4 and keeps the position closed and solid; the usual plan is to develop, castle and fight for e4 or c4 breaks."},
	    {"Indian", "Black develops the knight and lets White build a centre, planning to attack it with pieces and pawn breaks."},
	};
	for (auto &i : I)
		if (name.find(i.key) != std::string::npos) return i.text;
	return "";
}

} // namespace ch

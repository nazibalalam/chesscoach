// verify_handmade: check hand-written puzzles with Stockfish and print the ones that hold up.
#include <fstream>
#include <sstream>
#include "../coach.hpp"
using namespace ch;
int main(int argc, char **argv) {
	std::ifstream in(argv[1]); std::string line, err; Engine e;
	if (!e.start("/usr/games/stockfish", err)) return 1;
	e.option("Threads","1"); e.option("Hash","64"); e.ready();
	while (std::getline(in, line)) {
		if (line.empty() || line[0]=='#') continue;
		std::vector<std::string> f; std::stringstream ss(line); std::string x; while (std::getline(ss,x,'|')) f.push_back(x);
		if (f.size()<4) continue;
		Position P; if (!P.setFen(f[0])) { std::cerr<<"BAD FEN "<<f[0]<<"\n"; continue; }
		std::vector<std::string> sol; std::stringstream s2(f[1]); while (s2>>x) sol.push_back(x);
		Position pos=P; bool ok=true; std::string why;
		for (size_t i=0;i<sol.size();i+=2) { // user moves only
			Move m; if(!findLegal(pos,sol[i],m)){ok=false;why="illegal "+sol[i];break;}
			Analysis a=evalPosition(e,pos,16,0,2);
			Score b=a.lines[0].score; 
			// the solution move must be as good as the engine's best (equal win%)
			Analysis after=evalPosition(e,pos.after(m),16,0,1); Score sm=after.lines.empty()?Score{}:after.lines[0].score.neg();
			if (winPct(sm) < winPct(b)-2){ok=false;why="not best at step "+std::to_string(i)+" best="+a.lines[0].pv[0];break;}
			if (i==0 && a.lines.size()>1 && !a.lines[1].pv.empty()) { double w2=winPct(a.lines[1].score); if (winPct(b)-w2 < 8 && !(b.mate)) {ok=false;why="not unique";break;} }
			pos=pos.after(m);
			if (i+1<sol.size()) { Move r; if(!findLegal(pos,sol[i+1],r)){ok=false;why="illegal reply";break;} pos=pos.after(r);} 
		}
		if (ok && (f[2].find("mate")!=std::string::npos)) { if(!(pos.legal().empty()&&pos.inCheck())){ok=false;why="solution does not end in mate";} }
		std::cerr<<(ok?"OK   ":"FAIL ")<<f[0]<<" "<<why<<"\n";
		if (ok) std::cout<<line<<"\n";
	}
}

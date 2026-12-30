// tree.hpp - game tree: the original game is never overwritten, every other move becomes a variation.
#pragma once
#include <algorithm>
#include <optional>
#include <vector>

#include "../coaching/coach.hpp"

namespace ch {

struct GameTree {
	struct Node {
		int parent = -1;
		std::vector<int> kids; // the original continuation (if any) is always first
		Move m;                // move that led here
		Position pos;
		bool original = false; // part of the game itself, not a side line
		bool dead = false;     // removed
		bool has = false;      // review valid
		Review review;
		std::optional<Score> eval; // white point of view
	};
	std::vector<Node> n;
	bool locked = false; // an imported game: user moves can never join the original line

	GameTree() { reset(Position()); }

	void reset(const Position &start) {
		n.assign(1, Node{});
		n[0].pos = start;
		n[0].original = true;
		locked = false;
	}

	bool alive(int id) const { return id >= 0 && id < (int)n.size() && !n[id].dead; }

	// Play `m` from node `from`. Re-uses an existing child, otherwise creates one.
	int add(int from, const Move &m) {
		if (!alive(from)) return from;
		for (int k : n[from].kids) if (alive(k) && n[k].m == m) return k;
		bool orig = !locked && n[from].original && (n[from].kids.empty() || !n[n[from].kids[0]].original);
		Node c;
		c.parent = from;
		c.m = m;
		c.pos = n[from].pos.after(m);
		c.original = orig;
		int id = (int)n.size();
		n.push_back(c);
		auto &k = n[from].kids;
		if (orig) k.insert(k.begin(), id);
		else k.push_back(id);
		return id;
	}

	// Replace everything with an imported game.
	void load(const Position &start, const std::vector<Move> &moves) {
		reset(start);
		int at = 0;
		for (auto &m : moves) at = add(at, m);
		locked = true;
	}

	std::vector<int> path(int id) const {
		std::vector<int> p;
		if (!alive(id)) return p;
		for (; id >= 0; id = n[id].parent) p.push_back(id);
		std::reverse(p.begin(), p.end());
		return p;
	}

	// root .. id, then onwards along the first continuation
	std::vector<int> lineThrough(int id) const {
		auto p = path(id);
		if (p.empty()) return {0};
		while (!n[p.back()].kids.empty()) p.push_back(n[p.back()].kids[0]);
		return p;
	}

	std::vector<int> mainLine() const {
		std::vector<int> p{0};
		while (!n[p.back()].kids.empty() && n[n[p.back()].kids[0]].original) p.push_back(n[p.back()].kids[0]);
		return p;
	}

	// last node of the original game on the way to `id`
	int branchPoint(int id) const {
		if (!alive(id)) return 0;
		while (id > 0 && !n[id].original) id = n[id].parent;
		return id;
	}

	// first non-original node at the start of the side line containing `id`
	int variationRoot(int id) const {
		if (!alive(id) || n[id].original) return -1;
		while (id > 0 && n[id].parent >= 0 && !n[n[id].parent].original) id = n[id].parent;
		return id;
	}

	void erase(int id) { // removes a node and everything after it
		if (id <= 0 || !alive(id)) return;
		auto &k = n[n[id].parent].kids;
		k.erase(std::remove(k.begin(), k.end(), id), k.end());
		std::vector<int> st{id};
		while (!st.empty()) {
			int x = st.back();
			st.pop_back();
			n[x].dead = true;
			for (int c : n[x].kids) st.push_back(c);
			n[x].kids.clear();
		}
	}
};

} // namespace ch

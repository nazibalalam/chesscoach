// json_util.hpp - tiny zero-dependency UTF-8 JSON builder for the JNI bridge.
#pragma once
#include <cmath>
#include <cstdio>
#include <sstream>
#include <string>
#include <vector>

namespace ch::jutil {

inline std::string escape(const std::string &s) {
	std::string out;
	out.reserve(s.size() + 8);
	for (unsigned char c : s) {
		switch (c) {
		case '"': out += "\\\""; break;
		case '\\': out += "\\\\"; break;
		case '\b': out += "\\b"; break;
		case '\f': out += "\\f"; break;
		case '\n': out += "\\n"; break;
		case '\r': out += "\\r"; break;
		case '\t': out += "\\t"; break;
		default:
			if (c < 0x20) {
				char buf[8];
				std::snprintf(buf, sizeof buf, "\\u%04x", c);
				out += buf;
			} else {
				out += static_cast<char>(c);
			}
		}
	}
	return out;
}

inline std::string str(const std::string &s) {
	return "\"" + escape(s) + "\"";
}

inline std::string num(double v) {
	if (!std::isfinite(v)) return "0";
	char buf[64];
	std::snprintf(buf, sizeof buf, "%.4f", v);
	std::string s(buf);
	while (s.find('.') != std::string::npos && s.back() == '0') s.pop_back();
	if (!s.empty() && s.back() == '.') s.pop_back();
	return s;
}

inline std::string strArray(const std::vector<std::string> &v) {
	std::string out = "[";
	for (size_t i = 0; i < v.size(); i++) {
		if (i) out += ",";
		out += str(v[i]);
	}
	out += "]";
	return out;
}

inline std::string intArray(const std::vector<int> &v) {
	std::string out = "[";
	for (size_t i = 0; i < v.size(); i++) {
		if (i) out += ",";
		out += std::to_string(v[i]);
	}
	out += "]";
	return out;
}

struct Obj {
	std::string buf = "{";
	bool first = true;
	Obj &kvRaw(const std::string &k, const std::string &rawVal) {
		if (!first) buf += ",";
		first = false;
		buf += str(k) + ":" + rawVal;
		return *this;
	}
	Obj &kv(const std::string &k, const std::string &v) { return kvRaw(k, str(v)); }
	Obj &kv(const std::string &k, const char *v) { return kvRaw(k, str(v ? v : "")); }
	Obj &kv(const std::string &k, int v) { return kvRaw(k, std::to_string(v)); }
	Obj &kv(const std::string &k, long v) { return kvRaw(k, std::to_string(v)); }
	Obj &kv(const std::string &k, double v) { return kvRaw(k, num(v)); }
	Obj &kv(const std::string &k, bool v) { return kvRaw(k, v ? "true" : "false"); }
	Obj &kv(const std::string &k, const std::vector<std::string> &v) { return kvRaw(k, strArray(v)); }
	Obj &kv(const std::string &k, const std::vector<int> &v) { return kvRaw(k, intArray(v)); }
	std::string done() const { return buf + "}"; }
};

inline std::string errorJson(const std::string &msg) {
	return Obj().kv("ok", false).kv("error", msg).done();
}

} // namespace ch::jutil

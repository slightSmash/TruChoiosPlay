/*
Copyright (C) 2026  slightSmash

This program is free software: you can redistribute it and/or modify
it under the terms of the GNU General Public License as published by
the Free Software Foundation, either version 3 of the License, or
(at your option) any later version.

This program is distributed in the hope that it will be useful,
but WITHOUT ANY WARRANTY; without even the implied warranty of
MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
GNU General Public License for more details.

You should have received a copy of the GNU General Public License
along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

#include "XspfFile.h"
#include <cstdio>
#include <fstream>
#include <sstream>
#include <sys/stat.h>
#include <algorithm>

namespace xspf {

// ---------- text helpers ----------
std::string escapeXml(const std::string& s) {
    std::string out;
    for (char c : s) {
        switch (c) {
            case '&':  out += "&amp;";  break;
            case '<':  out += "&lt;";   break;
            case '>':  out += "&gt;";   break;
            case '"':  out += "&quot;"; break;
            case '\'': out += "&apos;"; break;
            default:   out += c;
        }
    }
    return out;
}

std::string unescapeXml(const std::string& s) {
    static const struct { const char* from; char to; } table[] = {
        {"&lt;", '<'}, {"&gt;", '>'}, {"&quot;", '"'}, {"&apos;", '\''}, {"&amp;", '&'}};
    std::string out;
    for (size_t i = 0; i < s.size();) {
        bool done = false;
        if (s[i] == '&') {
            for (const auto& e : table) {
                const std::string from = e.from;
                if (s.compare(i, from.size(), from) == 0) {
                    out += e.to;
                    i += from.size();
                    done = true;
                    break;
                }
            }
        }
        if (!done) out += s[i++];
    }
    return out;
}

std::string pathToLocation(const std::string& path) {
    static const char* hex = "0123456789ABCDEF";
    std::string out = "file://";
    for (unsigned char c : path) {
        const bool safe = (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') ||
                          (c >= '0' && c <= '9') || c == '-' || c == '_' || c == '.' ||
                          c == '~' || c == '/';
        if (safe) {
            out += static_cast<char>(c);
        } else {
            out += '%';
            out += hex[c >> 4];
            out += hex[c & 15];
        }
    }
    return out;
}

static int hexVal(char c) {
    if (c >= '0' && c <= '9') return c - '0';
    if (c >= 'a' && c <= 'f') return c - 'a' + 10;
    if (c >= 'A' && c <= 'F') return c - 'A' + 10;
    return -1;
}

std::string locationToPath(const std::string& location) {
    std::string loc = location;
    if (loc.compare(0, 7, "file://") == 0) {
        loc = loc.substr(7);
    } else if (loc.empty() || loc[0] != '/') {
        return "";                                    // http://, content://, ... not supported
    }
    std::string out;
    for (size_t i = 0; i < loc.size(); ++i) {
        if (loc[i] == '%' && i + 2 < loc.size() + 0 && hexVal(loc[i + 1]) >= 0 && hexVal(loc[i + 2]) >= 0) {
            out += static_cast<char>(hexVal(loc[i + 1]) * 16 + hexVal(loc[i + 2]));
            i += 2;
        } else {
            out += loc[i];
        }
    }
    return out;
}

// ---------- reading ----------
static bool readAll(const std::string& path, std::string& out) {
    std::ifstream in(path, std::ios::binary);
    if (!in) return false;
    std::ostringstream ss;
    ss << in.rdbuf();
    out = ss.str();
    return true;
}

// returns the text between <tag> and </tag> starting the search at `from`
static bool nextTag(const std::string& xml, const std::string& tag, size_t& from, std::string& value) {
    const std::string open = "<" + tag + ">";
    const std::string close = "</" + tag + ">";
    const size_t a = xml.find(open, from);
    if (a == std::string::npos) return false;
    const size_t b = xml.find(close, a + open.size());
    if (b == std::string::npos) return false;
    value = unescapeXml(xml.substr(a + open.size(), b - (a + open.size())));
    from = b + close.size();
    return true;
}

bool read(const std::string& filePath, XtpPlaylist& out) {
    std::string xml;
    if (!readAll(filePath, xml)) return false;
    out = XtpPlaylist{};

    const size_t listStart = xml.find("<trackList");
    // playlist title = first <title> BEFORE the track list
    {
        size_t pos = 0;
        std::string t;
        if (nextTag(xml, "title", pos, t) && (listStart == std::string::npos || pos <= listStart)) out.title = t;
    }
    size_t pos = listStart == std::string::npos ? 0 : listStart;
    std::string loc;
    std::string lik;
    std::string p;
    while (nextTag(xml, "location", pos, loc)) {
        p="";
        if(nextTag(xml,"likely",pos,lik)) p = locationToPath(loc)+"#"+lik;else p = locationToPath(loc)+"#100";
        if (!p.empty()) out.tracks.push_back(p);
    }
    return true;
}
// ---------- writing ----------
bool write(const std::string& filePath, const XtpPlaylist& pl) {
    const std::string tmp = filePath + ".tmp";
    {
        std::ofstream out(tmp, std::ios::binary | std::ios::trunc);
        if (!out) return false;
        out << "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
            << "<playlist version=\"1\" xmlns=\"http://xspf.org/ns/0/\">\n"
            << "  <title>" << escapeXml(pl.title) << "</title>\n"
            << "  <trackList>\n";
        for (const auto& t : pl.tracks) {
            std::string dat,lik;
            dat=t.substr(0,t.find_last_of("#"));
            lik=t.substr(t.find_last_of("#")+1);
            const size_t slash = t.find_last_of('/');
            std::string name = slash == std::string::npos ? t : t.substr(slash + 1);
            const size_t dot = name.find_last_of('.');
            if (dot != std::string::npos && dot > 0) name = name.substr(0, dot);
            out << "    <track>\n"
                << "      <location>" << escapeXml(pathToLocation(dat)) << "</location>\n"
                << "      <title>" << escapeXml(name) << "</title>\n"
                << "      <likely>"<<lik<<"</likely>\n"
                << "    </track>\n";
        }
        out << "  </trackList>\n</playlist>\n";
        out.flush();
        if (!out) return false;
    }
    return std::rename(tmp.c_str(), filePath.c_str()) == 0;
}

static bool exists(const std::string& path) {
    struct stat st;
    return stat(path.c_str(), &st) == 0;
}

static std::string sanitizeFileName(const std::string& title) {
    std::string out;
    for (unsigned char c : title) {
        if (c < 32 || c == '/' || c == '\\' || c == ':' || c == '*' || c == '?' ||
            c == '"' || c == '<' || c == '>' || c == '|') out += '_';
        else out += static_cast<char>(c);
    }
    const size_t b = out.find_first_not_of(' ');
    if (b == std::string::npos) return "playlist";
    out = out.substr(b, out.find_last_not_of(' ') - b + 1);
    return out.size() > 80 ? out.substr(0, 80) : out;
}


bool appendTrack(const std::string& filePath, const std::string& songPath) {
    XtpPlaylist pl;
    if (!read(filePath, pl)) return false;
    std::size_t sz=pl.tracks.size();
    if (std::find(pl.tracks.begin(), pl.tracks.end(), songPath) != pl.tracks.end()) return false;

    pl.tracks.push_back(songPath+"#100");
    return write(filePath, pl);
}

bool removeTrack(const std::string& filePath, const std::string& songPath) {
    XtpPlaylist pl;
    if (!read(filePath, pl)) return false;
    int iter=0;
    for (const auto& t : pl.tracks){
        iter++;
        if(t.compare(0,songPath.length(),songPath)) {
            pl.tracks.erase(pl.tracks.begin() + iter);
            return write(filePath, pl);
        }
    }
//    auto it = std::find(pl.tracks.begin(), pl.tracks.end(), songPath);
    return false;
}

}  // namespace xspf
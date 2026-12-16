#pragma once
// ============================================================
//  XSPF playlist helper (READ / WRITE / EDIT playlist files).
//  Pure C++. The Kotlin app reads the same files, so anything you
//  write with these functions shows up in the Playlists tab
//  (call host_->notifyPlaylistsChanged() afterwards).
//
//  File format (XSPF, https://xspf.org): XML with a title and a list of
//  <track><location>file:///path/song.mp3</location></track>
//  In C++ tracks are plain absolute paths (e.g. "/storage/emulated/0/Music/a.mp3").
//
//  Limits: this is a small hand-written reader. It understands <title> and
//  <location> and the 5 basic XML escapes. Other tags are not preserved when
//  a file is rewritten (the Kotlin side behaves the same).
// ============================================================
#include <string>
#include <vector>


struct XtpPlaylist {
    std::string title;
    std::vector<std::string> tracks;     // absolute file paths
};

namespace xspf {

bool read(const std::string& filePath, XtpPlaylist& out);
bool write(const std::string& filePath, const XtpPlaylist& playlist);   // safe: temp file + rename

// Create a NEW playlist file inside `dir` (name made unique). Returns its path, or "" on failure.
std::string createNew(const std::string& dir, const std::string& title,
                      const std::vector<std::string>& tracks = {});

bool appendTrack(const std::string& filePath, const std::string& songPath);   // false if already there
bool removeTrack(const std::string& filePath, const std::string& songPath);

// helpers (also useful on their own)
std::string pathToLocation(const std::string& path);      // "/a b/c.mp3" -> "file:///a%20b/c.mp3"
std::string locationToPath(const std::string& location);  // reverse; "" if not a file location
std::string escapeXml(const std::string& s);
std::string unescapeXml(const std::string& s);

}  // namespace xspf

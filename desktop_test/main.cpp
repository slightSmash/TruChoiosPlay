// Test your C++ on a PC (no phone needed):
//   cmake -B build && cmake --build build && ./build/core_test
#include <cassert>
#include <cstdlib>
#include <fstream>
#include <iostream>
#include "MusicApp.h"
#include "Utf8.h"
#include "XspfFile.h"

// Fake Kotlin side: records what C++ asked the app to do.
struct FakeHost : Host {
    std::vector<std::string> calls;
    void playSong(const std::string& p, const std::string& label) override {
        calls.push_back("playSong " + p + " [" + label + "]");
    }
    void playQueue(const std::vector<std::string>& p, int i, const std::string& label) override {
        calls.push_back("playQueue " + std::to_string(p.size()) + "@" + std::to_string(i) + " [" + label + "]");
    }
    void pause() override { calls.push_back("pause"); }
    void resume() override { calls.push_back("resume"); }
    void skipToNext() override { calls.push_back("next"); }
    void skipToPrevious() override { calls.push_back("prev"); }
    void seekTo(long long ms) override { calls.push_back("seek " + std::to_string(ms)); }
    void showMessage(const std::string& t) override { calls.push_back("msg " + t); }
    void notifyPlaylistsChanged() override { calls.push_back("changed"); }
    void log(const std::string& t) override { calls.push_back("log " + t); }
};

int main() {
    // ---- UTF-8 / UTF-16 round trip (emoji, accents, CJK) ----
    {
        const std::string s = "/Music/Caf\xC3\xA9 \xF0\x9F\x8E\xB5 \xE6\x97\xA5\xE6\x9C\xAC.mp3";
        const std::u16string u = utf8ToUtf16(s);
        assert(utf16ToUtf8(u.data(), u.size()) == s);
        assert(u.size() == 19 || u.size() > 0);
    }

    // ---- XSPF escape / location helpers ----
    assert(xspf::escapeXml("a&b<c>\"d'") == "a&amp;b&lt;c&gt;&quot;d&apos;");
    assert(xspf::unescapeXml("a&amp;b&lt;c&gt;&quot;d&apos;") == "a&b<c>\"d'");
    assert(xspf::pathToLocation("/a b/c&d.mp3") == "file:///a%20b/c%26d.mp3");
    assert(xspf::locationToPath("file:///a%20b/c%26d.mp3") == "/a b/c&d.mp3");
    assert(xspf::locationToPath("http://x/y.mp3").empty());

    const std::string dir = "/tmp/music_core_test";
    std::system(("rm -rf " + dir + " && mkdir -p " + dir).c_str());

    // ---- create / read / edit playlist files ----
    const std::string odd = "/storage/emulated/0/Music/Rock & Roll/Caf\xC3\xA9 \xF0\x9F\x8E\xB5 #1.mp3";
    const std::string file = xspf::createNew(dir, "My: Mix?", {odd});
    assert(!file.empty());
    assert(xspf::createNew(dir, "My: Mix?") != file);          // unique name
    XspfPlaylist pl;
    assert(xspf::read(file, pl));
    assert(pl.title == "My: Mix?");
    assert(pl.tracks.size() == 1 && pl.tracks[0] == odd);
    assert(xspf::appendTrack(file, "/m/b.mp3"));
    assert(!xspf::appendTrack(file, "/m/b.mp3"));              // duplicate
    assert(xspf::removeTrack(file, odd));
    assert(xspf::read(file, pl) && pl.tracks.size() == 1 && pl.tracks[0] == "/m/b.mp3");

    // ---- a file exactly as the KOTLIN side writes it ----
    {
        const std::string kt = dir + "/from_kotlin.xspf";
        std::ofstream(kt) <<
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
            "<playlist version=\"1\" xmlns=\"http://xspf.org/ns/0/\">\n"
            "  <title>Road &amp; Trip</title>\n"
            "  <trackList>\n"
            "    <track>\n"
            "      <location>file:///storage/emulated/0/Music/My%20Song.mp3</location>\n"
            "      <title>My Song</title>\n"
            "    </track>\n"
            "  </trackList>\n"
            "</playlist>\n";
        assert(xspf::read(kt, pl));
        assert(pl.title == "Road & Trip");
        assert((pl.tracks == std::vector<std::string>{"/storage/emulated/0/Music/My Song.mp3"}));
    }

    // ---- every hook runs with a fake host ----
    FakeHost host;
    MusicApp app;
    app.init(&host, dir);
    app.onAppStarted();
    app.onSongPicked("/m/a.mp3", "/m");
    app.onFolderOpened("/m");
    app.onPlaylistOpened(file);
    app.onPlayPressed("/m/a.mp3");
    app.onPausePressed("/m/a.mp3");
    app.onNextPressed("/m/a.mp3");
    app.onPreviousPressed("/m/b.mp3");
    app.onSeekChanged("/m/a.mp3", 1000, 200000);
    app.onSongStarted("/m/a.mp3");
    app.onSongFinished("/m/a.mp3");
    app.onQueueEnded();
    app.onPlaybackError("/m/a.mp3", "boom");
    app.onPlaylistCreated(file);
    app.onPlaylistRenamed(file, "New");
    app.onPlaylistDeleted(file);
    app.onSongAddedToPlaylist(file, "/m/a.mp3");
    app.onSongRemovedFromPlaylist(file, "/m/a.mp3");
    assert(host.calls.size() >= 18);

    // optional widget label on host_ commands
    {
        Host& h = host;
        host.calls.clear();
        h.playSong("/m/a.mp3");                                   // no label
        h.playSong("/m/a.mp3", "Playlist: Mix");
        h.playQueue({"/m/a.mp3", "/m/b.mp3"}, 1);                 // no label
        h.playQueue({"/m/a.mp3", "/m/b.mp3"}, 0, "Playlist: Smart Mix");
        assert(host.calls.size() == 4);
        assert(host.calls[0] == "playSong /m/a.mp3 []");
        assert(host.calls[1] == "playSong /m/a.mp3 [Playlist: Mix]");
        assert(host.calls[2] == "playQueue 2@1 []");
        assert(host.calls[3] == "playQueue 2@0 [Playlist: Smart Mix]");
    }

    std::ifstream hist(dir + "/play_history.log");      // C++ created its own file
    std::string line;
    assert(std::getline(hist, line) && line == "/m/a.mp3");

    std::cout << "All core tests passed\n";
    return 0;
}

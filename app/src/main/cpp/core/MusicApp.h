
    #pragma once
// ============================================================
//  >>> THIS IS YOUR MAIN FILE <<<   (MusicApp.h + MusicApp.cpp)
//
//  Every time the user (or the player) does something, Kotlin calls ONE of
//  the on...() functions below. Write your algorithm inside them.
//  Each function already has a small default body you can replace.
//
//  To make the app DO something, use the host:
//      host_->playSong(path);  host_->playQueue(list, 0);  host_->pause();
//      host_->playQueue(list, 0, "Playlist: Smart Mix");   // optional widget label
//      host_->showMessage("hi");  host_->notifyPlaylistsChanged();
//
//  Playlist files live in playlistsDir_ (shared with Kotlin). You may read,
//  edit and create files there (see XspfFile.h for ready-made XSPF helpers).
//  Only *.xspf files are shown as playlists; other files (e.g. your own
//  history/stats files) are ignored by the UI, so use them freely.
//
//  RULES
//   - Plain C++ only: no <jni.h>, no Android headers.
//   - Hooks run one at a time on a background thread (never the UI thread),
//     so short work is fine. For long work start your own std::thread; the
//     Host methods may be called from any thread.
//   - Don't command the thing you are being notified about, or you create a
//     loop (e.g. calling host_->resume() inside onPlayPressed, or
//     host_->playSong() unconditionally inside onSongStarted).
//   - All paths are absolute file paths like /storage/emulated/0/Music/a.mp3.
// ============================================================
#include <string>
#include "Host.h"
    unsigned int selSong();
class MusicApp {
public:
    // Called once when the app process starts (before any hook below).
    void init(Host* host, const std::string& playlistsDir);

    // ----------------- app lifecycle -----------------
    void onAppStarted();                     // e.g. auto-play something at launch

    // ----------------- user picks something -----------------
    // source = folder path (file browser) or playlist file path (playlists tab)
    void onSongPicked(const std::string& songPath, const std::string& source);
    void onFolderOpened(const std::string& folderPath);
    void onPlaylistOpened(const std::string& playlistFilePath);

    // ----------------- player buttons / controls -----------------
    // currentSongPath is "" if nothing is loaded.
    void onPlayPressed(const std::string& currentSongPath);
    void onPausePressed(const std::string& currentSongPath);
    void onNextPressed(const std::string& currentSongPath);        // "forward"
    void onPreviousPressed(const std::string& currentSongPath);
    void onSeekChanged(const std::string& songPath, long long positionMs, long long durationMs);

    // ----------------- playback state changes -----------------
    void onSongStarted(const std::string& songPath);               // any new song began (any reason)
    void onSongFinished(const std::string& songPath);              // song played to its end
    void onQueueEnded();                                           // last song of the queue finished
    void onPlaybackError(const std::string& songPath, const std::string& message);

    // ----------------- playlist edits made in the UI -----------------
    void onPlaylistCreated(const std::string& playlistFilePath);
    void onPlaylistRenamed(const std::string& playlistFilePath, const std::string& newTitle);
    void onPlaylistDeleted(const std::string& playlistFilePath);
    void onSongAddedToPlaylist(const std::string& playlistFilePath, const std::string& songPath);
    void onSongRemovedFromPlaylist(const std::string& playlistFilePath, const std::string& songPath);

private:
    // ---- your own helpers / state go here ----
    void log(const std::string& message);
    void appendToHistoryFile(const std::string& songPath);

    Host* host_ = nullptr;
    std::string playlistsDir_;
};

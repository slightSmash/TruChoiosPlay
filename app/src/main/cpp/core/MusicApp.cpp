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

#include "MusicApp.h"
#include <fstream>
#include "XspfFile.h"
#include <random>
#include <cstdio>

unsigned int *curlik,*alwaslik,sz=0;
std::string *alwaspath,plyist="ERR pl not known",lispath;
void MusicApp::init(Host* host, const std::string& playlistsDir) {
    host_ = host;
    playlistsDir_ = playlistsDir;
    log("MusicApp ready, playlists folder: " + playlistsDir_);
}
unsigned int selSong(){
    XtpPlaylist toSave;
    toSave.title=plyist;
    std::random_device rd;
    std::mt19937 gen(rd());
    std::discrete_distribution<> dist(curlik, curlik + sz);
    unsigned int sel=dist(gen);
    curlik[sel]=0;
    alwaslik[sel]-=4;
    if(alwaslik[sel]<5){
        for(unsigned int i=0;i<sz;i++){
            alwaslik[i]+=100;
        }
    }
    for(unsigned int i=0;i<sz;i++){
        std::string pafs=alwaspath[i]+"#"+std::to_string(alwaslik[i]);
        toSave.tracks.push_back(pafs);
    }
    xspf::write(lispath,toSave);
    return sel;
}
// ----------------- helpers -----------------
void MusicApp::log(const std::string& message) {
    if (host_) host_->log(message);
}

// Example of C++ creating its own file in the shared folder (not a playlist,
// so the UI ignores it).
void MusicApp::appendToHistoryFile(const std::string& songPath) {
    std::ofstream out(playlistsDir_ + "/play_history.log", std::ios::app);
    if (out) out << songPath << '\n';
}

// ----------------- app lifecycle -----------------
void MusicApp::onAppStarted() {
    log("onAppStarted");
    // Example: host_->showMessage("Welcome back!");
    delete[] alwaspath;
    delete[] alwaslik;
    delete[] curlik;
}

// ----------------- user picks something -----------------
void MusicApp::onSongPicked(const std::string& songPath, const std::string& source) {
    log("onSongPicked: " + songPath + "  (from " + source + ")");
    // Kotlin already starts playing the picked song. To change that, call
    // host_->playSong(otherPath) or host_->playQueue(...) here.
    unsigned int curs;
    for(curs=0;curs<sz;curs++){
        if(alwaspath[curs]==songPath) break;
    }
    alwaslik[curs]+=6;
    curlik[curs]=0;
}

void MusicApp::onFolderOpened(const std::string& folderPath) {
    log("onFolderOpened: " + folderPath);
}

void MusicApp::onPlaylistOpened(const std::string& playlistFilePath) {
    log("onPlaylistOpened: " + playlistFilePath);
    // Example: read it with xspf::read(playlistFilePath, playlist) and analyse it.
    XtpPlaylist plist;
    lispath=playlistFilePath.substr(0,playlistFilePath.find_last_of("."))+".xtp";
    xspf::read(lispath,plist);
    sz=plist.tracks.size();
    plyist=playlistFilePath.substr(playlistFilePath.find_last_of("/"),playlistFilePath.find_last_of("."));
    delete[] curlik;
    delete[] alwaslik;
    delete[] alwaspath;
    curlik = new unsigned int[sz];
    for(int i=0;i<sz;i++){
        curlik[i]=std::stoul(plist.tracks[i].substr(plist.tracks[i].find_last_of("#")+1));
    }
    alwaslik = new unsigned int[sz];
    for(int i=0;i<sz;i++){
        alwaslik[i]=curlik[i];
    }
    alwaspath = new std::string[sz];
    for(int i=0;i<sz;i++){
        alwaspath[i]=plist.tracks[i].substr(0,plist.tracks[i].find_last_of("#"));
    }
    unsigned int tplay = selSong();
    host_->playSong(alwaspath[tplay],plyist);
}

// ----------------- player buttons / controls -----------------
void MusicApp::onPlayPressed(const std::string& currentSongPath) {
    log("onPlayPressed: " + currentSongPath);
}

void MusicApp::onPausePressed(const std::string& currentSongPath) {
    log("onPausePressed: " + currentSongPath);
}

void MusicApp::onNextPressed(const std::string& currentSongPath) {
    log("onNextPressed (forward) from: " + currentSongPath);
    // Kotlin already skips to the next song in the queue. To choose the song
    // yourself call host_->playSong(yourChoice).
    unsigned int curs;
    for(curs=0;curs<sz;curs++){
        if(alwaspath[curs]==currentSongPath) break;
    }
    alwaslik[curs]-=4;
    curlik[curs]=0;
    host_->playSong(alwaspath[selSong()],plyist);
}

void MusicApp::onPreviousPressed(const std::string& currentSongPath) {
    log("onPreviousPressed from: " + currentSongPath);
}

void MusicApp::onSeekChanged(const std::string& songPath, long long positionMs, long long durationMs) {
    log("onSeekChanged: " + songPath + " -> " + std::to_string(positionMs) + "/" +
        std::to_string(durationMs) + " ms");
}

// ----------------- playback state changes -----------------
void MusicApp::onSongStarted(const std::string& songPath) {
    log("onSongStarted: " + songPath);
    appendToHistoryFile(songPath);
}

void MusicApp::onSongFinished(const std::string& songPath) {
    log("onSongFinished: " + songPath);
    host_->playSong(alwaspath[selSong()]);
}

void MusicApp::onQueueEnded() {
    log("onQueueEnded");
    // Example: pick something new -> host_->playSong("/storage/emulated/0/Music/next.mp3");
    // With a label for the widget: host_->playQueue(songs, 0, "Playlist: Smart Mix");
}

void MusicApp::onPlaybackError(const std::string& songPath, const std::string& message) {
    log("onPlaybackError: " + songPath + " : " + message);
}

// ----------------- playlist edits made in the UI -----------------
void MusicApp::onPlaylistCreated(const std::string& playlistFilePath) {
    log("onPlaylistCreated: " + playlistFilePath);
    XtpPlaylist list;
    xspf::read(playlistFilePath,list);
    std::string file=playlistFilePath.substr(0,playlistFilePath.find_last_of("."))+".xtp";
    log(file);
    xspf::write(file,list);
}

void MusicApp::onPlaylistRenamed(const std::string& playlistFilePath, const std::string& newTitle) {
    log("onPlaylistRenamed: " + playlistFilePath + " -> " + newTitle);
}

void MusicApp::onPlaylistDeleted(const std::string& playlistFilePath) {
    log("onPlaylistDeleted: " + playlistFilePath);
    remove((playlistFilePath.substr(0,playlistFilePath.find_last_of("."))+".xtp").c_str());
}

void MusicApp::onSongAddedToPlaylist(const std::string& playlistFilePath, const std::string& songPath) {
    log("onSongAddedToPlaylist: " + songPath + " -> " + playlistFilePath);
    // Example of C++ editing a playlist file yourself:
       xspf::appendTrack(playlistFilePath.substr(0,playlistFilePath.find_last_of("."))+".xtp", songPath);
    //   host_->notifyPlaylistsChanged();   // tell the UI to reload
    log("done adding song");
}

void MusicApp::onSongRemovedFromPlaylist(const std::string& playlistFilePath, const std::string& songPath) {
    log("onSongRemovedFromPlaylist: " + songPath + " <- " + playlistFilePath);
    xspf::removeTrack(playlistFilePath,songPath);
}

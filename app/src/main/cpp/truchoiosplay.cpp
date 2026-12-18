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


// ============================================================
//  JNI BRIDGE (written for you - normally you do not edit this).
//   Kotlin -> C++ : one exported function per hook in MusicApp
//   C++ -> Kotlin : JniHost implements Host and calls Kotlin's HostCallbacks
//
//  Names must match: Java_<package with _>_NativeBridge_<kotlinName>
// ============================================================
#include <jni.h>
#include <android/log.h>
#include <exception>
#include <mutex>
#include <string>
#include <vector>
#include "Host.h"
#include "MusicApp.h"
#include "Utf8.h"

#define LOG_TAG "NativeCore"
#define LOGD(...) __android_log_print(ANDROID_LOG_DEBUG, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

static JavaVM* gVm = nullptr;

// ---------- string conversion (real UTF-8 <-> Java UTF-16) ----------
static std::string toStd(JNIEnv* env, jstring s) {
    if (s == nullptr) return "";
    const jchar* chars = env->GetStringChars(s, nullptr);
    if (chars == nullptr) return "";
    std::string out = utf16ToUtf8(reinterpret_cast<const char16_t*>(chars),
                                  static_cast<size_t>(env->GetStringLength(s)));
    env->ReleaseStringChars(s, chars);
    return out;
}

static jstring toJString(JNIEnv* env, const std::string& s) {
    const std::u16string u = utf8ToUtf16(s);
    return env->NewString(reinterpret_cast<const jchar*>(u.data()), static_cast<jsize>(u.size()));
}

// ---------- JNIEnv for ANY thread (attaches C++ threads automatically) ----------
namespace {
struct ThreadGuard {
    bool attached = false;
    ~ThreadGuard() { if (attached && gVm) gVm->DetachCurrentThread(); }
};
}  // namespace

static JNIEnv* getEnv() {
    if (gVm == nullptr) return nullptr;
    JNIEnv* env = nullptr;
    if (gVm->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_6) == JNI_OK) return env;
    thread_local ThreadGuard guard;
#ifdef __ANDROID__
    if (gVm->AttachCurrentThread(&env, nullptr) == JNI_OK) {
#else
    if (gVm->AttachCurrentThread(reinterpret_cast<void**>(&env), nullptr) == JNI_OK) {
#endif
        guard.attached = true;
        return env;
    }
    return nullptr;
}

// ---------- Host implementation: C++ -> Kotlin ----------
class JniHost : public Host {
public:
    bool bind(JNIEnv* env, jobject host) {
        std::lock_guard<std::mutex> lock(m_);
        if (obj_ != nullptr) env->DeleteGlobalRef(obj_);
        obj_ = env->NewGlobalRef(host);
        jclass cls = env->FindClass("com/slightsmash/truchoiosplay/HostCallbacks");
        if (cls == nullptr || obj_ == nullptr) { env->ExceptionClear(); return false; }
        mPlaySong_   = env->GetMethodID(cls, "playSong", "(Ljava/lang/String;Ljava/lang/String;)V");
        mPlayQueue_  = env->GetMethodID(cls, "playQueue", "([Ljava/lang/String;ILjava/lang/String;)V");
        mPause_      = env->GetMethodID(cls, "pause", "()V");
        mResume_     = env->GetMethodID(cls, "resume", "()V");
        mNext_       = env->GetMethodID(cls, "skipToNext", "()V");
        mPrevious_   = env->GetMethodID(cls, "skipToPrevious", "()V");
        mSeekTo_     = env->GetMethodID(cls, "seekTo", "(J)V");
        mMessage_    = env->GetMethodID(cls, "showMessage", "(Ljava/lang/String;)V");
        mPlaylists_  = env->GetMethodID(cls, "notifyPlaylistsChanged", "()V");
        env->DeleteLocalRef(cls);
        if (env->ExceptionCheck()) { env->ExceptionClear(); return false; }
        return true;
    }

    void playSong(const std::string& path, const std::string& label) override {
        std::lock_guard<std::mutex> lock(m_);
        JNIEnv* env = getEnv();
        if (!env || !obj_ || !mPlaySong_) return;
        jstring jp = toJString(env, path);
        jstring jl = toJString(env, label);
        env->CallVoidMethod(obj_, mPlaySong_, jp, jl);
        env->DeleteLocalRef(jp);
        env->DeleteLocalRef(jl);
        clearException(env);
    }

    void playQueue(const std::vector<std::string>& paths, int startIndex,
                   const std::string& label) override {
        std::lock_guard<std::mutex> lock(m_);
        JNIEnv* env = getEnv();
        if (!env || !obj_ || !mPlayQueue_) return;
        jclass strCls = env->FindClass("java/lang/String");
        jobjectArray arr = env->NewObjectArray(static_cast<jsize>(paths.size()), strCls, nullptr);
        for (size_t i = 0; i < paths.size(); ++i) {
            jstring s = toJString(env, paths[i]);
            env->SetObjectArrayElement(arr, static_cast<jsize>(i), s);
            env->DeleteLocalRef(s);
        }
        jstring jl = toJString(env, label);
        env->CallVoidMethod(obj_, mPlayQueue_, arr, static_cast<jint>(startIndex), jl);
        env->DeleteLocalRef(jl);
        env->DeleteLocalRef(arr);
        env->DeleteLocalRef(strCls);
        clearException(env);
    }

    void pause() override { callVoid(mPause_); }
    void resume() override { callVoid(mResume_); }
    void skipToNext() override { callVoid(mNext_); }
    void skipToPrevious() override { callVoid(mPrevious_); }

    void seekTo(long long positionMs) override {
        std::lock_guard<std::mutex> lock(m_);
        JNIEnv* env = getEnv();
        if (!env || !obj_) return;
        env->CallVoidMethod(obj_, mSeekTo_, static_cast<jlong>(positionMs));
        clearException(env);
    }

    void showMessage(const std::string& text) override { callString(mMessage_, text); }
    void notifyPlaylistsChanged() override { callVoid(mPlaylists_); }
    void log(const std::string& text) override { LOGD("%s", text.c_str()); }   // -> Logcat

private:
    void callVoid(jmethodID m) {
        std::lock_guard<std::mutex> lock(m_);
        JNIEnv* env = getEnv();
        if (!env || !obj_ || !m) return;
        env->CallVoidMethod(obj_, m);
        clearException(env);
    }
    void callString(jmethodID m, const std::string& s) {
        std::lock_guard<std::mutex> lock(m_);
        JNIEnv* env = getEnv();
        if (!env || !obj_ || !m) return;
        jstring js = toJString(env, s);
        env->CallVoidMethod(obj_, m, js);
        env->DeleteLocalRef(js);
        clearException(env);
    }
    static void clearException(JNIEnv* env) {
        if (env->ExceptionCheck()) { env->ExceptionDescribe(); env->ExceptionClear(); }
    }

    std::mutex m_;
    jobject obj_ = nullptr;
    jmethodID mPlaySong_ = nullptr, mPlayQueue_ = nullptr, mPause_ = nullptr, mResume_ = nullptr,
              mNext_ = nullptr, mPrevious_ = nullptr, mSeekTo_ = nullptr, mMessage_ = nullptr,
              mPlaylists_ = nullptr;
};

static JniHost gHost;
static MusicApp gApp;
static std::mutex gMutex;     // hooks run one at a time

// Run a hook; an exception must never cross into the JVM.
template <typename F>
static void runHook(const char* name, F f) {
    try {
        std::lock_guard<std::mutex> lock(gMutex);
        f();
    } catch (const std::exception& e) {
        LOGE("%s threw: %s", name, e.what());
    } catch (...) {
        LOGE("%s threw an unknown exception", name);
    }
}

// ---------- Kotlin -> C++ : one function per hook ----------
extern "C" {

JNIEXPORT void JNICALL
Java_com_slightsmash_truchoiosplay_NativeBridge_initialize(
        JNIEnv* env, jobject, jstring jdir, jobject jhost) {
    env->GetJavaVM(&gVm);
    const std::string dir = toStd(env, jdir);
    if (!gHost.bind(env, jhost)) { LOGE("Could not bind HostCallbacks"); return; }
    runHook("init", [&] { gApp.init(&gHost, dir); });
}

JNIEXPORT void JNICALL
Java_com_slightsmash_truchoiosplay_NativeBridge_onAppStarted(JNIEnv*, jobject) {
    runHook("onAppStarted", [&] { gApp.onAppStarted(); });
}

JNIEXPORT void JNICALL
Java_com_slightsmash_truchoiosplay_NativeBridge_onSongPicked(
        JNIEnv* env, jobject, jstring jsong, jstring jsource) {
    const std::string song = toStd(env, jsong), source = toStd(env, jsource);
    runHook("onSongPicked", [&] { gApp.onSongPicked(song, source); });
}

JNIEXPORT void JNICALL
Java_com_slightsmash_truchoiosplay_NativeBridge_onFolderOpened(JNIEnv* env, jobject, jstring jpath) {
    const std::string path = toStd(env, jpath);
    runHook("onFolderOpened", [&] { gApp.onFolderOpened(path); });
}

JNIEXPORT void JNICALL
Java_com_slightsmash_truchoiosplay_NativeBridge_onPlaylistOpened(JNIEnv* env, jobject, jstring jpath) {
    const std::string path = toStd(env, jpath);
    runHook("onPlaylistOpened", [&] { gApp.onPlaylistOpened(path); });
}

JNIEXPORT void JNICALL
Java_com_slightsmash_truchoiosplay_NativeBridge_onPlayPressed(JNIEnv* env, jobject, jstring jsong) {
    const std::string song = toStd(env, jsong);
    runHook("onPlayPressed", [&] { gApp.onPlayPressed(song); });
}

JNIEXPORT void JNICALL
Java_com_slightsmash_truchoiosplay_NativeBridge_onPausePressed(JNIEnv* env, jobject, jstring jsong) {
    const std::string song = toStd(env, jsong);
    runHook("onPausePressed", [&] { gApp.onPausePressed(song); });
}

JNIEXPORT void JNICALL
Java_com_slightsmash_truchoiosplay_NativeBridge_onNextPressed(JNIEnv* env, jobject, jstring jsong) {
    const std::string song = toStd(env, jsong);
    runHook("onNextPressed", [&] { gApp.onNextPressed(song); });
}

JNIEXPORT void JNICALL
Java_com_slightsmash_truchoiosplay_NativeBridge_onPreviousPressed(JNIEnv* env, jobject, jstring jsong) {
    const std::string song = toStd(env, jsong);
    runHook("onPreviousPressed", [&] { gApp.onPreviousPressed(song); });
}

JNIEXPORT void JNICALL
Java_com_slightsmash_truchoiosplay_NativeBridge_onSeekChanged(
        JNIEnv* env, jobject, jstring jsong, jlong positionMs, jlong durationMs) {
    const std::string song = toStd(env, jsong);
    runHook("onSeekChanged", [&] { gApp.onSeekChanged(song, positionMs, durationMs); });
}

JNIEXPORT void JNICALL
Java_com_slightsmash_truchoiosplay_NativeBridge_onSongStarted(JNIEnv* env, jobject, jstring jsong) {
    const std::string song = toStd(env, jsong);
    runHook("onSongStarted", [&] { gApp.onSongStarted(song); });
}

JNIEXPORT void JNICALL
Java_com_slightsmash_truchoiosplay_NativeBridge_onSongFinished(JNIEnv* env, jobject, jstring jsong) {
    const std::string song = toStd(env, jsong);
    runHook("onSongFinished", [&] { gApp.onSongFinished(song); });
}

JNIEXPORT void JNICALL
Java_com_slightsmash_truchoiosplay_NativeBridge_onQueueEnded(JNIEnv*, jobject) {
    runHook("onQueueEnded", [&] { gApp.onQueueEnded(); });
}

JNIEXPORT void JNICALL
Java_com_slightsmash_truchoiosplay_NativeBridge_onPlaybackError(
        JNIEnv* env, jobject, jstring jsong, jstring jmessage) {
    const std::string song = toStd(env, jsong), message = toStd(env, jmessage);
    runHook("onPlaybackError", [&] { gApp.onPlaybackError(song, message); });
}

JNIEXPORT void JNICALL
Java_com_slightsmash_truchoiosplay_NativeBridge_onPlaylistCreated(JNIEnv* env, jobject, jstring jpath) {
    const std::string path = toStd(env, jpath);
    runHook("onPlaylistCreated", [&] { gApp.onPlaylistCreated(path); });
}

JNIEXPORT void JNICALL
Java_com_slightsmash_truchoiosplay_NativeBridge_onPlaylistRenamed(
        JNIEnv* env, jobject, jstring jpath, jstring jtitle) {
    const std::string path = toStd(env, jpath), title = toStd(env, jtitle);
    runHook("onPlaylistRenamed", [&] { gApp.onPlaylistRenamed(path, title); });
}

JNIEXPORT void JNICALL
Java_com_slightsmash_truchoiosplay_NativeBridge_onPlaylistDeleted(JNIEnv* env, jobject, jstring jpath) {
    const std::string path = toStd(env, jpath);
    runHook("onPlaylistDeleted", [&] { gApp.onPlaylistDeleted(path); });
}

JNIEXPORT void JNICALL
Java_com_slightsmash_truchoiosplay_NativeBridge_onSongAddedToPlaylist(
        JNIEnv* env, jobject, jstring jpl, jstring jsong) {
    const std::string pl = toStd(env, jpl), song = toStd(env, jsong);
    runHook("onSongAddedToPlaylist", [&] { gApp.onSongAddedToPlaylist(pl, song); });
}

JNIEXPORT void JNICALL
Java_com_slightsmash_truchoiosplay_NativeBridge_onSongRemovedFromPlaylist(
        JNIEnv* env, jobject, jstring jpl, jstring jsong) {
    const std::string pl = toStd(env, jpl), song = toStd(env, jsong);
    runHook("onSongRemovedFromPlaylist", [&] { gApp.onSongRemovedFromPlaylist(pl, song); });
}

}  // extern "C"

#include <jni.h>
#include <string>
#include <cstring>
#include <cctype>
#include "checksum.h"

// C++: judul -> slug (sama dengan logika slug di versi web)
static std::string slugify(const std::string &s) {
    std::string out; bool dash = false;
    for (unsigned char c : s) {
        if (isalnum(c)) { out += (char) tolower(c); dash = false; }
        else if (!dash && !out.empty()) { out += '-'; dash = true; }
    }
    while (!out.empty() && out.back() == '-') out.pop_back();
    return out;
}

extern "C" JNIEXPORT jstring JNICALL
Java_id_nefusoft_anime_NativeBridge_slug(JNIEnv *env, jclass, jstring title) {
    const char *c = env->GetStringUTFChars(title, nullptr);
    std::string r = slugify(c);
    env->ReleaseStringUTFChars(title, c);
    return env->NewStringUTF(r.c_str());
}

extern "C" JNIEXPORT jint JNICALL
Java_id_nefusoft_anime_NativeBridge_hash(JNIEnv *env, jclass, jstring text) {
    const char *c = env->GetStringUTFChars(text, nullptr);
    uint32_t h = nefu_fnv1a((const unsigned char *) c, strlen(c));
    env->ReleaseStringUTFChars(text, c);
    return (jint) h;
}

// Level pengguna: level L butuh L*(L-1) episode (sama dengan profileManager.js)
extern "C" JNIEXPORT jint JNICALL
Java_id_nefusoft_anime_NativeBridge_level(JNIEnv *, jclass, jint watched) {
    int level = 1;
    while (level * (level - 1) <= watched) level++;
    return level - 1;
}

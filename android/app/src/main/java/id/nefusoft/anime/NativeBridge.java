package id.nefusoft.anime;

/** Jembatan Java -> C/C++ (JNI). */
public final class NativeBridge {
    static { System.loadLibrary("nefusoft_native"); }
    private NativeBridge() {}
    public static native String slug(String title);
    public static native int hash(String text);
    public static native int level(int watchedCount);
}

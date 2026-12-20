# Preserve LSPosed entry point and hook classes for Release builds
-keep class com.monofocus.xposed.XposedInit { *; }
-keep class com.monofocus.xposed.MonoFocusHookRouter { *; }
-keep class com.monofocus.xposed.TikTokHook { *; }
-keep class com.monofocus.xposed.YouTubeShortsHook { *; }
-keep class com.monofocus.xposed.FacebookReelsHook { *; }
-dontwarn de.robv.android.xposed.**

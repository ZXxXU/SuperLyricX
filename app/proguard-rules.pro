# Preserve source file names and line numbers for diagnostics
-keepattributes SourceFile,LineNumberTable

# Gson uses generic signatures for deserialization
-keepattributes Signature

# Xposed module entry loaded via java_init.list.
# Keep the entire Xposed-only entry / loader boundary isolated from R8 horizontal class merging:
# io.github.libxposed.api.* is compileOnly (present in LSPosed hook processes, absent in the
# normal app UI / XposedProvider process). If R8 merges Xposed-only classes or lambdas into
# app-process classes (e.g. androidx.lifecycle / Compose / Miuix), ART throws NoClassDefFoundError
# when resolving ModuleEntrance / XposedModule during app startup.
-keep class com.hchen.superlyricx.HookEntrance { *; }
-keep class com.hchen.hooktool.entry.** { *; }
-keep class * extends com.hchen.hooktool.entry.ModuleEntrance { *; }
-keep class com.hchen.superlyricx.plugin.app.** { *; }
-keep class com.hchen.superlyricx.service.core.SuperLyricSystemService { *; }

# Keep miuix-nav @Serializable route hierarchy and generated serializers
-keep class com.hchen.superlyricx.ui.navigation.** { *; }

# SuperLyricApi 3.x & 4.0 Binder/Parcelable models
-keep class com.hchen.superlyricapi.** { *; }

# 词幕 Provider SDK（io.github.proify.lyricon）
# Song/RichLyricLine/LyricWord 通过 kotlinx.serialization 生成序列化器，Provider 在
# system_server 里构造后经 Binder 传给词幕；R8 裁剪或重命名模型字段会导致序列化失败。
-keep class io.github.proify.lyricon.** { *; }
-keep class kotlinx.serialization.** { *; }
-keepclassmembers class io.github.proify.lyricon.lyric.model.** { *; }
-dontwarn io.github.proify.lyricon.**

# Stable Plugin SDK contract, unified HookTool 4.0 toolchain & lazy DexKit API exposed to .slxp plugins
-keep class com.hchen.superlyricx.plugin.api.** { *; }
-keep class org.luckypray.dexkit.** { *; }
-keep class com.hchen.hooktool.kt.** { *; }
-keep class com.hchen.hooktool.hook.** { *; }
-keep class com.hchen.hooktool.reflect.** { *; }
-keep class com.hchen.hooktool.host.** { *; }
-keep class com.hchen.hooktool.config.** { *; }
-keep class com.hchen.hooktool.log.** { *; }
-keep class kotlin.** { *; }
-keep class kotlinx.** { *; }
-keep class androidx.annotation.** { *; }

# Keep Gson DTOs in network module
-keepclassmembers class com.hchen.superlyricx.network.** {
    <init>(...);
    <fields>;
}

# Hidden APIs & compileOnly symbols
-dontwarn android.os.ServiceManager
-dontwarn de.robv.android.xposed.XposedHelpers
-dontwarn io.github.libxposed.api.**

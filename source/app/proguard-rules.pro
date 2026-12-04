# R8 收缩规则（2026-12-01 首次开启 minify/shrinkResources，见 D-162）
# 本工程无 Gson/反射自有类；keep 重点在「按名取用的资源」与「XML 中按全限定名 inflate 的自定义 View」。

-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,MethodParameters,SourceFile,LineNumberTable

# 本项目为开源属性工程：只做体积收缩，不做混淆，类名/方法名保持可读（崩溃栈可直接定位）。
-dontobfuscate

# 系统类反射（Typeface / WebView / Toolbar 等）与 apache legacy
-dontwarn org.apache.**
-dontwarn android.util.**
-dontwarn com.android.internal.**

# 自定义 View 在布局里以全限定类名出现，构造器不可被优化掉
-keep public class * extends android.view.View {
    public <init>(android.content.Context, android.util.AttributeSet);
    public <init>(android.content.Context, android.util.AttributeSet, int);
}

# Parcelable / Serializable 成员
-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}
-keepclassmembers class * implements java.io.Serializable {
    static final long serialVersionUID;
    private static final java.io.ObjectStreamField[] serialPersistentFields;
    private void writeObject(java.io.ObjectOutputStream);
    private void readObject(java.io.ObjectInputStream);
    java.lang.Object writeReplace();
    java.lang.Object readResolve();
}

# AppWidget：RemoteViews 按类名/资源名实例化
-keep class app.errang.com.poems.appwidget.** { *; }

# 反射读取的模型（PosterEntry.call 按名字调 getChaodai/getType/getNameStr 等）：
# 这类 getter 在编译期看不到调用点，R8 会当无用成员裁掉，必须整包保留。
-keep class app.errang.com.poems.poems.model.** { *; }
-keep class app.errang.com.poems.books.model.** { *; }

# 锁屏 Keyguard 交接用到的组件由 Manifest 声明（AGP 自动 keep），此处保留内部反射字段
-keepclassmembers class app.errang.com.poems.screenlocker.** { *; }

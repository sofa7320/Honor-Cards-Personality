# libxposed API 模块入口
-keep class io.github.ohmynfccard.hook.XposedEntry {
    <init>();
    *;
}

# libxposed service
-keep class io.github.libxposed.service.** {
    *;
}

# libxposed 注解
-keep @interface io.github.libxposed.annotation.** { *; }

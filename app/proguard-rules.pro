# libxposed API 模块入口
-keep class com.cardpersonality.honor.hook.Xposed102Entry {
    <init>();
    *;
}

# libxposed service
-keep class io.github.libxposed.service.** {
    *;
}

# libxposed 注解
-keep @interface io.github.libxposed.annotation.** { *; }

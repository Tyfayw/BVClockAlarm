# 本文件由 AI 生成，未经人工完整审查
# 保留 B 站接口所需的序列化模型；OkHttp 与 Media3 的默认规则已由官方库自带。
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**

# kotlinx.serialization 生成的序列化器
-keepclassmembers class **$$serializer { *; }
-keepclasseswithmembers class com.tyfayw.bvclockalarm.bilibili.** {
    public static final ** Companion;
}
-keep,includedescriptorclasses class com.tyfayw.bvclockalarm.bilibili.**$$serializer { *; }
-keepclassmembers class com.tyfayw.bvclockalarm.bilibili.** {
    *** Companion;
}

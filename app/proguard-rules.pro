# Сохранить сигнатуру обобщённого типа Continuation для suspend-функций
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation

# Сохранить сигнатуру обобщённого типа возвращаемого значения для методов интерфейса с аннотациями Retrofit
-if interface * { @retrofit2.http.* public *** *(...); }
-keep,allowoptimization,allowshrinking,allowobfuscation class <3>

# Сохранить атрибут Signature (основа для反射 Retrofit)
-keepattributes Signature

# Сохранить Call / Response
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response

-keep class com.alaka_ala.flora.data.network.cdn.** { *; }

# Gson-модели резервной копии профиля читаются рефлексией.
# @Keep уже стоит на DTO; правило страхует имена полей от переименования R8.
-keep class com.alaka_ala.flora.data.local.profile.backup.** { *; }

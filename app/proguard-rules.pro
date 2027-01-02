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
-keep class com.alaka_ala.flora.data.profile.local.backup.** { *; }

# Gson-состояние необязательного аккаунта Flora: очередь и «тень» синхронизации
# читаются рефлексией. Без правила R8 переименует поля, и после обновления
# приложения сохранённая очередь/«тень» перестанут разбираться.
-keep class com.alaka_ala.flora.domain.account.** { *; }
-keep class com.alaka_ala.flora.data.account.flora.FloraAccountManager$CachedAccount { *; }

# Gson-кэш дополнительного каталога Flora (SharedPreferences).
-keep class com.alaka_ala.flora.domain.catalog.** { *; }

# Исключим CollapseXEnxDataSource и Av1DecoderSupport из обфускации т.к.
# R8 слишком сильно уродует эти файлы, и плеер не находит их и не начинает парсинг collapse
-keep class com.alaka_ala.flora.domain.player.source.collapse.Av1DecoderSupport
-keep class com.alaka_ala.flora.domain.player.source.collapse.CollapseXEnxDataSource

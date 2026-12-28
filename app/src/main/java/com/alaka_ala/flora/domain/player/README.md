# Плеер: как добавить новый источник (балансер)

Общее ядро плеера. Телефон и ТВ используют одну логику получения данных и воспроизведения.
Новый источник = провайдер данных + значение в enum. **Новая Activity и правки UI не нужны.**

## Поток данных

```
CDN API (data/network/cdn/<name>)
    → <Name>PlayerDataProvider (source/<name>)
    → PlayerContent (models) — единая структура входящих данных
    → PlayerSession (каталог) + PlayerEngine (воспроизведение)
    → PlayerViewModel (ui/player)
    → PlayerActivity (Phone) / TvPlayerActivity (TV)
```

## Шаги

### 1. Сетевой слой (если нужен)

API, DTO и парсер нового CDN — в `data/network/cdn/<name>/`.
Сырые DTO не должны выходить за пределы провайдера.

### 2. Провайдер данных

Создай `source/<name>/<Name>PlayerDataProvider.kt`:

```kotlin
class NewPlayerDataProvider : PlayerDataProvider {

    override val id: PlayerSourceId = PlayerSourceId.NEW

    override suspend fun fetch(movieId: String): PlayerContent = withContext(Dispatchers.IO) {
        // Запросить CDN и смаппить ответ в PlayerContent:
        //   PlayerContent.Film(title, renditions)   — фильм
        //   PlayerContent.Serial(title, seasons)    — сериал
        //   PlayerContent.Error(message)            — ошибка загрузки
    }
}
```

Образцы: `source/collapse/CollapsePlayerDataProvider.kt`, `source/hdvb/HdvbPlayerDataProvider.kt`.

### 3. Регистрация источника

В `PlayerSource.kt`:
- добавь значение `NEW` в enum `PlayerSourceId`;
- добавь ветку в `PlayerSources.create()`.

Компилятор сам подскажет все `when`, где не хватает новой ветки.

### 4. Настройка плеера (если нужна)

В `PlayerEngineFactory.upstream()` добавь ветку для нового источника:
- без особых требований → `PlayerEngine.defaultUpstream(context)`;
- нужны заголовки/cookie → как `COLLAPSE` (`collapseUpstream`);
- ссылки требуют резолвинга токенов → как `HDVB` (`HdvbResolvingDataSource.factory`).

### 5. Запуск

Phone — `PlayerActivity.intent(...)`, TV — `TvPlayerActivity.intent(...)`.
Параметры одинаковые (общий `PlayerLaunch` в `ui/player`):

```kotlin
context.startActivity(
    PlayerActivity.intent(
        context = context,
        source = PlayerSourceId.NEW,
        movieId = kinopoiskId.toString(),
        type = movie.type,
    )
)
```

## Правила модели PlayerContent

- Озвучка — это `Rendition`.
- Дорожки внутри одного манифеста (как Collapse): у всех озвучек **один и тот же**
  `MediaStream`, отличается только `inBandAudioIndex`.
- У каждой озвучки свой файл (как HDVB): у каждого `Rendition` **свой** `MediaStream`.
- `stream == null` — этой озвучки нет у конкретной серии.
- `externalId` — внешний id озвучки, если стартовая озвучка передана id, а не индексом.
- Субтитры — `MediaStream.subtitles` (`SubtitleTrack`); панель показывает их автоматически.
- Заблокированный сезон — `Season.blocked = true` (исключается из каталога).

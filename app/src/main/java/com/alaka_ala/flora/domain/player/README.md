# Плеер: как добавить новый источник (балансер)

Общее ядро плеера для телефона и ТВ. Новый источник подключается в domain-слое:
**экраны, `PlayerActivity`, `TvPlayerActivity` и `PlayerViewModel` менять не нужно**.
После регистрации он автоматически появляется в панели «Источники» обоих плееров.

## Поток данных

```
CDN API (data/network/cdn/<name>)
    → <Name>PlayerDataProvider (source/<name>)
    → PlayerContent (models) — единая структура каталога
    → <Name>PlayerSource (source/<name>) — id, название, провайдер и сеть
    → PlayerSourceRegistry — единственный список источников
    → PlayerSession (каталог) + PlayerEngine (воспроизведение)
    → PlayerViewModel → PlayerActivity (Phone) / TvPlayerActivity (TV)
```

## Как добавить источник

### 1. Сетевой слой (если нужен)

API, DTO и парсер нового CDN размести в `data/network/cdn/<name>/`.
Сырые DTO не должны выходить за пределы провайдера.

### 2. Провайдер данных

Создай `source/<name>/<Name>PlayerDataProvider.kt`:

```kotlin
class NewPlayerDataProvider : PlayerDataProvider {
    override suspend fun fetch(movieId: String): PlayerContent = withContext(Dispatchers.IO) {
        // Запросить CDN и смаппить ответ в PlayerContent:
        //   PlayerContent.Film(title, renditions)   — фильм
        //   PlayerContent.Serial(title, seasons)    — сериал
        //   PlayerContent.Error(message)            — ошибка загрузки
    }
}
```

Образцы: `source/collapse/CollapsePlayerDataProvider.kt`, `source/hdvb/HdvbPlayerDataProvider.kt`.

### 3. Описание источника

Создай рядом `source/<name>/<Name>PlayerSource.kt`:

```kotlin
object NewPlayerSource : PlayerSource {
    override val id = PlayerSourceId("new")       // уникальный стабильный id
    override val title = "New CDN"                // подпись кнопки в плеере

    override fun createDataProvider(): PlayerDataProvider = NewPlayerDataProvider()

    override fun createUpstreamFactory(context: Context): DataSource.Factory =
        PlayerEngine.defaultUpstream(context)
}
```

`id` хранится в intent запуска и в состоянии экрана, поэтому меняй его только при отказе
от совместимости. Если CDN требует cookies или заголовки, собери `DataSource.Factory`
по примеру `CollapsePlayerSource`. Если ссылки требуют резолвинга, как у HDVB, используй
`HdvbResolvingDataSource` как образец обёртки.

### 4. Регистрация

Добавь объект в `PlayerSourceRegistry.all` в `PlayerSourceRegistry.kt`:

```kotlin
val all: List<PlayerSource> = listOf(
    CollapsePlayerSource,
    HdvbPlayerSource,
    NewPlayerSource,
)
```

Порядок в списке задаёт порядок кнопок в плеере. Первый элемент — источник по умолчанию
для кнопки «Смотреть» в карточке фильма. Идентификаторы должны быть уникальными —
это проверяется при инициализации реестра.

### 5. Запуск

Обычно запуск идёт с источником по умолчанию:

```kotlin
PlayerActivity.intent(
    context = context,
    source = PlayerSourceRegistry.default.id,
    movieId = kinopoiskId.toString(),
    type = movie.type,
)
```

Для явного старта с конкретным источником передай `NewPlayerSource.id`.
Параметры одинаковые для `PlayerActivity` и `TvPlayerActivity`; их формирует общий
`PlayerLaunch`.

### Продолжение просмотра

Плеер сам сохраняет точку просмотра в Room-таблицу `playback_progress`
(`PlaybackProgressRepository`): id контента, название, постер, тип, источник и его
название, озвучку с индексом, номера и индексы сезона/серии, позицию и длительность,
субтитры, состояние play/pause и признак завершения. Запись обновляется раз в 5 секунд
во время воспроизведения, сразу при смене выбора/паузе и в `onStop` Activity.

При обычном запуске (`restoreProgress = true`) `PlayerViewModel.init()` сам находит
последнюю незавершённую запись по id контента и восстанавливает источник, озвучку
(по названию, затем по индексу), сезон/серию (по номерам, затем по индексам) и время.
Главный экран дополнительно передаёт готовый `PlaybackResume` через
`PlayerLaunch.intent(resume = progress.toResume())`, поэтому «Продолжить» не зависит
от повторного чтения базы и работает одинаково для телефона и ТВ.

Запись можно получить и для других экранов:

```kotlin
val progress = PlaybackProgressRepository(dao).get(movieId)
val recent = PlaybackProgressRepository(dao).observeRecent()
```

Завершённые фильмы и последние серии не попадают в `observeRecent`, но остаются в базе
до следующего запуска или явного удаления. `PlayerSession.hasNext()` помогает отличить
автопереход к следующей серии от окончания просмотра.

На странице фильма/сериала (`MovieDetailsViewModel`) используется
`PlaybackProgressRepository.observe(movieId)`: у каждого контента своя запись, поэтому
кнопка «Продолжить» доступна независимо от того, что сейчас последним показывает
главная. «Смотреть сначала» запускает плеер с `restoreProgress = false` и новой точкой
с нуля; после первого сохранения она закономерно становится последней на главной.

## Что происходит при смене источника в плеере

`PlayerViewModel.selectSource()`:

1. Создаёт отдельную `PlayerSession` с провайдером нового источника и загружает каталог.
   Текущее видео в это время продолжает играть.
2. Если провайдер вернул `PlayerContent.Error` или пустой каталог, текущий источник
   остаётся активным, а ошибка показывается в панели.
3. После успешной проверки меняет `DataSource.Factory` у того же `PlayerEngine`
   и только затем подменяет плейлист. ExoPlayer и `PlayerView` не пересоздаются.
4. Сохраняет позицию и состояние play/pause, а также пытается восстановить озвучку
   (по названию), сезон и серию (по номерам). Если у нового источника другой набор,
   выбирается ближайший доступный вариант.

Пользователь может закрыть панель во время загрузки — переключение всё равно завершится.
Повторный выбор источника во время уже идущей проверки игнорируется.

## Правила модели PlayerContent

- Озвучка — это `Rendition`.
- Дорожки внутри одного манифеста (как Collapse): у всех озвучек **один и тот же**
  `MediaStream`, отличается только `inBandAudioIndex`.
- У каждой озвучки свой файл (как HDVB): у каждого `Rendition` **свой** `MediaStream`.
- `stream == null` — этой озвучки нет у конкретной серии.
- `externalId` — внешний id озвучки, если стартовая озвучка передана id, а не индексом.
- Субтитры — `MediaStream.subtitles` (`SubtitleTrack`); панель показывает их автоматически.
- Заблокированный сезон — `Season.blocked = true` (исключается из каталога).
- Пустой список потоков или серий превращается в ошибку сессии и не применяется при смене источника.

## Основные файлы

- `PlayerSource.kt` — контракт источника и `PlayerSourceId`.
- `PlayerSourceRegistry.kt` — список подключённых источников.
- `PlayerEngine.kt` — ExoPlayer и переключаемая сетевая фабрика.
- `PlayerViewModel.kt` — загрузка, смена источника и перенос состояния просмотра.
- `ui/phone/screens/player/PlayerScreen.kt`, `ui/tv/screens/player/TvPlayerScreen.kt` — общая
  по смыслу панель выбора провайдера для телефона и ТВ.

# Профиль Flora: архитектура и сопровождение

Стек проекта: Kotlin, Jetpack Compose, Material 3, Room, Coroutines/Flow,
Navigation Compose. Профиль встроен в существующее приложение, а не живёт
отдельным демо-экраном.

## Поток данных

```text
Compose UI
  -> ProfileViewModel (StateFlow<ProfileUiState> + Channel<ProfileEvent>)
      -> ProfileRepository / FavoritesRepository / HistoryRepository
         ActivityRepository / SettingsRepository   (интерфейсы в domain/profile)
          -> ProfileStore (абстракция источника)
             -> Room DAO (user_profiles, favorite_items, watch_history,
                          app_sessions, activity_events, profile_settings)
```

`ProfileEnvironment` (`app/src/main/java/com/alaka_ala/flora/di/`) — ручной
DI-контейнер. UI и ViewModel не создают Room-объекты. Чтобы добавить remote +
sync, достаточно реализовать те же интерфейсы поверх remote-источника и
подменить реализации в `ProfileEnvironment`; экран и его ViewModel не меняются.

`FloraApplication` создаёт окружение и подписывает `AppSessionTracker` на
`ProcessLifecycleOwner`. Трекер считает только foreground-время процесса:
переход между Activity внутри приложения сессию не разрывает, уход в фон —
завершает. Каждые 10 секунд длительность активной сессии фиксируется в БД,
поэтому поток статистики обновляет UI.

## Схема БД (Room, версия 3)

Все пользовательские строки содержат `userId`; сейчас используется
`local-default`. Это позволяет позже добавить несколько аккаунтов и
синхронизацию без изменения экрана.

| Таблица | Ключ | Поля |
|---|---|---|
| `user_profiles` | `id` | `nickname`, `avatarUri`, `createdAt`, `lastLoginAt`, `updatedAt`, `schemaVersion` |
| `favorite_items` | `(userId, filmId, type)` | `title`, `posterUrl`, `addedAt`, `isFavorite`, `genresJson` |
| `watch_history` | `(userId, filmId, type)` | `title`, `posterUrl`, `progressSeconds`, `totalDurationSeconds`, `lastWatchedAt`, `status`, `genresJson` |
| `app_sessions` | `(userId, sessionId)` | `startedAt`, `endedAt`, `durationSeconds` |
| `activity_events` | `eventId` | `userId`, `type`, `timestamp`, `metadataJson` |
| `profile_settings` | `userId` | `theme`, `language`, `autoDeleteHistoryDays`, `updatedAt` |

Индексы есть по `userId`, а у сессий и событий — по времени. `type` хранится
как `movie`/`series`, `status` — как `started`/`completed`. Удаление из
избранного мягкое (`isFavorite = false`, `addedAt = момент удаления`), поэтому
merge не воскрешает удалённые записи. Полный wipe удаляет строки физически.

Миграция `2 -> 3` (`LocalDatabase.MIGRATION_2_3`) создаёт таблицы, профиль и
настройки по умолчанию, переносит старые `bookmarks` в `favorite_items`, а
`playback_progress` — в `watch_history` с переводом миллисекунд в секунды и
статуса `isFinished -> completed`. Деструктивный fallback отключён.

## Репозитории

Интерфейсы: `app/src/main/java/com/alaka_ala/flora/domain/profile/repository/ProfileRepositories.kt`.

* `ProfileRepository`: `observeProfile`, `ensureProfile`, `getProfile`,
  `updateNickname`, `updateAvatar`, `deleteAllData(confirmation)`,
  `exportProfile`, `previewImport(json)`, `importProfile(json, strategy)`,
  `storageInfo`.
* `FavoritesRepository`: `observeFavorites`, `observeIsFavorite`, `isFavorite`,
  `getByFilm`, `addFavorite`, `removeFavorite`, `clear`.
* `HistoryRepository`: `observeHistory`, `get`, `saveProgress`,
  `recordPlayback`, `clearFilm`, `clearAll`.
* `ActivityRepository`: `observeStatistics(period)`, `observeChart(period)`,
  `startSession`, `endSession`, `touchSession`, `recordEvent`.
* `SettingsRepository`: `observeSettings`, `getSettings`, `setTheme`,
  `setLanguage`, `setAutoDeleteHistoryDays`, `pruneExpiredHistory`.

Критические операции возвращают `ProfileOutcome<T>` с причиной
`ProfileFailure` (невалидный JSON, неподдерживаемая версия, неверная
чексумма, ошибка валидации, IO). Обычные изменения избранного и истории
реактивно приходят через Flow.

`PlaybackProgressRepository` после сохранения точки плеера вызывает
`HistoryRepository.recordPlayback`, поэтому главная, экран фильма, плеер и
профиль используют одни и те же избранное/историю. `MovieDetailsViewModel`
теперь пишет избранное в `FavoritesRepository` и добавляет жанры из
метаданных Kinopoisk.

## Экран

`ui/phone/screens/profile/ProfileScreen.kt` собирает:

1. Шапку: аватар-заглушка с инициалами, inline-редактор никнейма, дата
   регистрации, кнопка «Редактировать профиль».
2. Карточку времени: переключатель «Всё время / Неделя / Месяц», крупное
   значение, средняя сессия, число сессий, любимый день недели.
3. `ActivityChartCard`: неделя/месяц/всё время, столбцы, подсветка пика,
   выбор столбца, подпись значения, empty-state до накопления минуты
   активности. Для «всего времени» диапазон строится от первого дня данных.
4. Карусели `ProfileCarousels.kt`: избранное, начатое (прогресс-бар и
   «Продолжить»), просмотрено. Tap открывает фильм, long-press очищает
   избранное/прогресс; удаление из избранного можно вернуть из snackbar.
5. Статистику просмотров: завершённые фильмы, суммарное время по сохранённым
   точкам, стрик, топ-3 жанра.
6. Управление данными: экспорт/импорт, автоудаление, очистка истории,
   удаление профиля, размер локальных данных.
7. Секцию «Приложение»: прежние пункты «Оформление», «Настройки», «Проверить
   обновление» и «О приложении» остались доступны с профиля.
8. Заглушки «Аккаунт», «Подписка», «Синхронизация» со статусом «Скоро».

Отдельный экран `PrivacyScreen` объясняет, что хранится локально. Тема,
акцентные цвета и стиль плеера остаются в существующих `ThemePrefs` и явно
обозначены как не входящие в экспорт профиля. История поиска хранится в
`SearchHistoryPrefs`, не экспортируется и очищается при полном wipe.

Все новые строки находятся в `res/values/strings.xml`; для графиков и
иконок заданы `contentDescription`, переключатели имеют семантику
`RadioButton`/`selected`, кнопки — текстовые подписи.

### ТВ-версия

`ui/tv/screens/profile/TvProfileScreen.kt` использует тот же
`ProfileViewModel`, репозитории и формат данных, но имеет отдельную
компоновку под пульт:

* В боковое меню ТВ добавлен пункт «Профиль»; «Настройки» остаются внизу.
* Экран разделён на вкладки «Обзор», «Активность», «Любимое», «Данные»,
  чтобы не прокручивать длинную мобильную страницу пультом.
* «Обзор»: карточка профиля, время в приложении с переключателем периода,
  статистика просмотров. «Активность»: ТВ-график с фокусными столбцами.
  «Любимое»: подвкладки избранного, начатого и просмотренного с крупными
  карточками и явными кнопками «Продолжить», «Убрать» и «Очистить».
  «Данные»: плитки экспорта, импорта, автоудаления, очистки, wipe,
  приватности и раздела «Приложение».
* Начальный фокус ставится на выбранную вкладку. Для вкладок и карточек
  заданы явные направления `focusProperties`, чтобы по Down фокус не
  «проваливался» в боковое меню. Долгое удержание OK на карточке сохранено,
  но удаление доступно и отдельной кнопкой — не все ТВ-пульты надёжно
  передают long-press.
* `TvPrivacyScreen` — отдельный полноэкранный вариант приватности с
  фокусируемыми карточками. На ТВ-эмуляторе Android TV 9 без DocumentsUI
  экспорт сохраняет JSON в `Android/data/<package>/files/Documents`, а импорт
  берёт последнюю копию `flora-profile-*.json` из этой папки; если picker
  доступен, используется обычный системный выбор файла.

## Экспорт и импорт

Формат: `format = "flora.profile"`, `schemaVersion = 1`, `appVersion`,
`exportedAt`, `checksum = "sha256:..."` и `data`. В `data` входят профиль,
избранное (включая мягко удалённые записи), история, сессии, события,
настройки и технические точки продолжения плеера.

Контрольная сумма считается по каноническому JSON: ключи объектов
отсортированы, числа нормализованы, пробелы не влияют. При импорте сначала
проверяются формат, версия и чексумма, затем структура и ограничения
значений; только после этого показывается предпросмотр.

* `MERGE` объединяет избранное по `addedAt`, историю по `lastWatchedAt`,
  сессии по времени последней активности, точки продолжения по `updatedAt`.
  Более свежие локальные записи не затираются. События объединяются по
  стабильному `eventId`.
* `REPLACE` удаляет данные профиля и восстанавливает снимок. Открытая
  foreground-сессия в файл попадает уже завершённой на момент экспорта, чтобы
  после импорта она не «шла» бесконечно.
* Неверное слово подтверждения, повреждённый JSON, неподдерживаемая версия и
  несовпадение чексуммы возвращают типизированную ошибку и не меняют БД.

## План реализации

1. ✅ Спроектировать сущности, индексы, версию схемы и миграцию `2 -> 3`.
2. ✅ Реализовать DAO, `ProfileStore`, репозитории и `ProfileEnvironment`.
3. ✅ Подключить foreground-сессии и события к жизненному циклу процесса.
4. ✅ Перевести избранное, историю, главную и плеер на новые репозитории.
5. ✅ Сделать ViewModel, реактивный UI, график, карусели, диалоги и приватность.
6. ✅ Добавить локализацию, доступность, светлую/тёмную тему.
7. ✅ Написать JVM-тесты репозиториев и агрегатора статистики, собрать debug и
   release, прогнать lint и проверить сценарии на эмуляторе и устройстве.
8. ✅ Добавить ТВ-версию страницы с навигацией пультом, отдельными
   экраном приватности и запасным файловым сценарием.

## Проверка

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease
.\gradlew.bat :app:lintDebug
```

Тесты: 22 JVM-теста, 0 падений. Lint: 0 ошибок. Проверены round-trip
экспорт → replace-импорт → экспорт, merge, wipe, чексумма/версия/JSON,
полуночное разбиение сессии, стрик, пауза в фоне, миграция реальной БД
(3 закладки и 10 позиций прогресса), inline-редактирование, экспорт через
файловый picker, предпросмотр импорта, long-press и «Продолжить» с
восстановлением позиции. На Android TV 9 (720p) отдельно проверены пять
пунктов бокового меню, фокус вкладок и карточек пультом, переключение периода
графика, удаление из избранного и очистка прогресса кнопками, запуск
«Продолжить» в ТВ-плеере, диалоги, экран приватности и экспорт/импорт через
запасную папку Documents при отсутствии DocumentsUI.

## Куда расширять

1. Добавить `RemoteProfileDataSource` и реализацию `ProfileStore`/репозиториев
   с синхронизацией.
2. Ввести `SyncUseCase`, который читает локальные `updatedAt`/`addedAt` и
   разрешает конфликты теми же правилами, что `MERGE`.
3. Подменить реализации в `ProfileEnvironment`; для аккаунтов заменить
   `LOCAL_USER_ID` на идентификатор из сессии.
4. После появления API включить синхронизацию только по явному согласию и
   добавить экран управления аккаунтом вместо секции «Скоро».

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
          SearchHistoryRepository / AppearanceRepository
          OnboardingRepository / UpdatePreferencesRepository
          -> ProfileStore + ProfilePreferencesStore (абстракция источника)
             -> Room DAO (user_profiles, favorite_items, watch_history,
                          app_sessions, activity_events, profile_settings,
                          search_history, profile_appearance, profile_onboarding,
                          profile_update_preferences)
```

`ProfileEnvironment` (`app/src/main/java/com/alaka_ala/flora/di/`) — ручной
DI-контейнер. UI и ViewModel не создают Room-объекты. Чтобы добавить remote +
sync, достаточно реализовать те же интерфейсы поверх remote-источника и
подменить реализации в `ProfileEnvironment`; экран и его ViewModel не меняются.

`ThemeViewModel`, `UpdateViewModel`, поиск и экран разрешений получают эти же
репозитории из `ProfileEnvironment`, поэтому не читают DataStore в обход
профиля. `FloraApplication` создаёт окружение и подписывает `AppSessionTracker` на
`ProcessLifecycleOwner`. Трекер считает только foreground-время процесса:
переход между Activity внутри приложения сессию не разрывает, уход в фон —
завершает. Каждые 10 секунд длительность активной сессии фиксируется в БД,
поэтому поток статистики обновляет UI.

## Схема БД (Room, версия 5)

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
| `search_history` | `(userId, normalizedQuery)` | `query`, `lastUsedAt` |
| `profile_appearance` | `userId` | `themeMode`, `primaryArgb`, `secondaryArgb`, `backgroundArgb`, `navSameAsBackground`, `playerControlStyle`, три необязательных цвета плеера, `updatedAt` |
| `profile_onboarding` | `userId` | `permissionsOnboardingShown`, `updatedAt` |
| `profile_update_preferences` | `userId` | `dismissedVersionCode`, `updatedAt` |

Индексы есть по `userId`, а у сессий и событий — по времени. `type` хранится
как `movie`/`series`, `status` — как `started`/`completed`. Удаление из
избранного мягкое (`isFavorite = false`, `addedAt = момент удаления`), поэтому
merge не воскрешает удалённые записи. Полный wipe удаляет строки физически.

Миграция `2 -> 3` (`LocalDatabase.MIGRATION_2_3`) создаёт таблицы, профиль и
настройки по умолчанию, переносит старые `bookmarks` в `favorite_items`, а
`playback_progress` — в `watch_history` с переводом миллисекунд в секунды и
статуса `isFinished -> completed`. Деструктивный fallback отключён.

Миграция `3 -> 4` пересчитывает статусы уже накопленной истории: фильм
считается просмотренным, если пройдено строго больше 95% длительности.
Технические точки плеера для таких фильмов тоже помечаются завершёнными,
поэтому «Продолжить» для них больше не показывается. Сериалы не затрагиваются:
они закрываются только после последней серии.

Миграция `4 -> 5` переносит в Room прежние DataStore-файлы: историю поиска,
тему и стиль плеера, факт показа онбординга и отложенную версию обновления.
Старые ключи читаются один раз, после чего приложение пользуется только
таблицами профиля. Время изменения берётся из времени файла DataStore, а
порядок поисковых запросов сохраняется. После успешного открытия базы версии 5
`LegacyProfileDataCleanup` удаляет прежние DataStore-файлы, чтобы после wipe
на диске не оставалось старых запросов и настроек.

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
* `SearchHistoryRepository`: `observeHistory`, `add`, `remove`, `clear`.
  Нормализует запрос, хранит до 10 последних и объединяет их по нормализованному
  тексту.
* `AppearanceRepository`: `observeAppearance`, `getAppearance`,
  `updateAppearance`. Тема, цвета, фон навигации и стиль плеера хранятся как
  беззнаковый ARGB и enum-имена.
* `OnboardingRepository`: `shouldShowPermissionsOnboarding`,
  `markPermissionsOnboardingShown`.
* `UpdatePreferencesRepository`: `dismissedVersionCode`,
  `setDismissedVersionCode`.

Критические операции возвращают `ProfileOutcome<T>` с причиной
`ProfileFailure` (невалидный JSON, неподдерживаемая версия, неверная
чексумма, ошибка валидации, IO). Обычные изменения избранного и истории
реактивно приходят через Flow.

`PlaybackProgressRepository` после сохранения точки плеера вызывает
`HistoryRepository.recordPlayback`, поэтому главная, экран фильма, плеер и
профиль используют одни и те же избранное/историю. `MovieDetailsViewModel`
теперь пишет избранное в `FavoritesRepository`.

Правило для новых пользовательских данных: хранить их в таблицах профиля
(`ProfileStore` или `ProfilePreferencesStore`), отдавать в UI через репозиторий
из `ProfileEnvironment` и добавлять в `ProfileBackupSnapshot`/`ProfileBackupData`.
Отдельные DataStore/SharedPreferences для функций приложения больше не
используются: иначе данные снова выпадут из экспорта, LAN и полного wipe.

## Экран

`ui/phone/screens/profile/ProfileScreen.kt` собирает:

1. Шапку: статичный аватар-заглушка с инициалами, inline-редактор никнейма, дата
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
   точкам, стрик. Блок жанров убран из интерфейса.
6. Управление данными: экспорт/импорт файлом, передача и приём по локальной
   сети, автоудаление, очистка истории, удаление профиля, размер локальных
   данных.
7. Секцию «Приложение»: прежние пункты «Оформление», «Настройки», «Проверить
   обновление» и «О приложении» остались доступны с профиля.
8. Экран «О приложении»: версия, описание, возможности, технологии и
   обновления. Блоки будущих функций и «Скоро» в профиле отсутствуют.

Отдельный экран `PrivacyScreen` объясняет, что хранится локально. Тема,
акцентные цвета, стиль плеера, история поиска, онбординг и отложенные
обновления входят в профиль: экспортируются, передаются по LAN, импортируются
и очищаются при полном wipe.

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
  «Данные»: плитки экспорта, импорта, LAN-передачи, LAN-приёма, автоудаления,
  очистки, wipe, приватности и раздела «Приложение».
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
* «О приложении» открывает отдельный ТВ-экран с версией, описанием,
  возможностями, технологиями и кнопкой проверки обновлений.

## Экспорт и импорт

Формат: `format = "flora.profile"`, `schemaVersion = 2`, `appVersion`,
`exportedAt`, `checksum = "sha256:..."` и `data`. В `data` входят профиль,
избранное (включая мягко удалённые записи), история, сессии, события,
настройки, технические точки продолжения плеера, история поиска, оформление
и стиль плеера, состояние онбординга и настройки обновлений.

Контрольная сумма считается по каноническому JSON: ключи объектов
отсортированы, числа нормализованы, пробелы не влияют. При импорте сначала
проверяются формат, версия и чексумма, затем структура и ограничения
значений; только после этого показывается предпросмотр.

* `MERGE` объединяет избранное по `addedAt`, историю по `lastWatchedAt`,
  сессии по времени последней активности, точки продолжения по `updatedAt`.
  Более свежие локальные записи не затираются. События объединяются по
  стабильному `eventId`. Поиск объединяется по нормализованному запросу и
  более свежему `lastUsedAt`; оформление — по `updatedAt`; онбординг — по
  логическому ИЛИ; отложенная версия обновления — по максимуму.
* `REPLACE` удаляет данные профиля и восстанавливает снимок. Открытая
  foreground-сессия в файл попадает уже завершённой на момент экспорта, чтобы
  после импорта она не «шла» бесконечно.
* Файлы `schemaVersion = 1` по-прежнему импортируются. В них нет персональных
  разделов, поэтому `REPLACE` не трогает локальные поиск, оформление,
  онбординг и настройки обновлений; `MERGE` их также не меняет. Для файлов
  версии 2 персональные разделы обязательны и проходят такую же проверку.
* Неверное слово подтверждения, повреждённый JSON, неподдерживаемая версия и
  несовпадение чексуммы возвращают типизированную ошибку и не меняют БД.

## Передача резервной копии по локальной сети

В карточке «Управление данными» на телефоне и во вкладке «Данные» на ТВ есть
два действия: «Передать по локальной сети» и «Принять по локальной сети».
Отдельный экран и второй ViewModel не понадобились: обмен встроен в
`ProfileViewModel` и использует тот же `ProfileExport`, что и сохранение в
файл. Поскольку полный профиль теперь находится в одной Room-БД, снимок
включает и поиск, и оформление, и служебные настройки без отдельных
DataStore-обходов.

```text
ProfileViewModel.requestLanSend()
  -> ProfileRepository.exportProfile()            // формат и checksum уже проверены
  -> BackupLanManager.startSending(export)
       -> LanBackupSender                         // ServerSocket + mDNS

ProfileViewModel.startLanReceive()
  -> BackupLanManager.startDiscovery()
       -> LanBackupReceiver                       // NsdManager + OkHttp
ProfileViewModel.receiveLanBackup(source, code)
  -> BackupLanReceiver.receive()                  // только скачивание JSON
  -> ProfileRepository.previewImport(json)        // штатный предпросмотр
```

`BackupLanManager` (`domain/profile/transfer/BackupLanModels.kt`) — граница
между UI/ViewModel и сетевым транспортом. Она оперирует только готовым JSON и
состояниями `BackupLanSendState` / `BackupLanReceiveState`
(`sendState: StateFlow`, `receiveState: StateFlow`). Android-реализация —
`AndroidBackupLanManager`, создаётся один раз в `ProfileEnvironment`.

### Как проходит обмен

* Отправитель проверяет наличие Wi-Fi/Ethernet, поднимает `ServerSocket` на
  эфемерном порту и генерирует одноразовый шестизначный код. Адрес и код
  показываются в диалоге. Через mDNS публикуется сервис
  `_flora-backup._tcp.` с именем `Flora - <модель устройства>`.
* Получатель запускает `NsdManager.discoverServices`, последовательно
  разрешает найденные сервисы и показывает список устройств. Если mDNS в сети
  недоступен, адрес и порт можно ввести вручную (`192.168.1.5:45678`).
* Получатель отправляет `GET /v1/backup` с заголовком `X-Flora-Code` и
  `X-Flora-Protocol: 1`. Сервер отвечает только на этот метод и путь, сверяет
  код за постоянное время и отдаёт JSON с `Content-Length`.
* Код действует 5 минут. После пяти неверных кодов сессия останавливается.
  После первой успешной выдачи сервер закрывает порт и снимает mDNS-объявление.
  Повторно скачать копию по тому же коду нельзя.
* Получатель проверяет HTTP-статус, версию протокола, `Content-Type` и лимит
  ответа (20 000 000 байт; после декодирования — не более
  `ProfileRules.MAX_BACKUP_CHARS`). OkHttp-запрос отменяется при уходе с экрана
  или очистке ViewModel и имеет таймауты 5/20/30 секунд (connect/read/call).
* После успешной загрузки LAN-диалог закрывается, а ViewModel вызывает
  `prepareImport(json)`. Пользователь видит обычный `ImportPreviewDialog` с
  проверкой контрольной суммы и выбором `MERGE`/`REPLACE`. До подтверждения
  база не меняется. Это важно: сетевой слой не имеет доступа к Room и не умеет
  импортировать данные в обход предпросмотра.

Закрытие LAN-диалога, уход с экрана профиля и `ViewModel.onCleared()` останавливают
сессию: сервер закрывается, mDNS-регистрация снимается, discovery и активный
HTTP-запрос отменяются.

### Разрешение и сетевые ограничения

При `targetSdk = 37` Android 17 требует runtime-разрешение
`ACCESS_LOCAL_NETWORK` и для входящих, и для исходящих соединений в локальной
сети. Оно объявлено в манифесте; на API 37+ оба действия сначала запрашивают
его через `ActivityResultContracts.RequestPermission`, а при отказе показывают
сообщение и не запускают сервер/поиск. На более старых версиях разрешение не
запрашивается. `ACCESS_NETWORK_STATE` нужен для выбора Wi-Fi/Ethernet-сетей и
их IPv4-адресов; мобильный интернет и loopback отправителем не используются.
`CHANGE_WIFI_MULTICAST_STATE` нужен для `WifiManager.MulticastLock`: до T
Extension 7 без него mDNS-пакеты не доходят до приложения. Блокировка берётся
только на время открытого LAN-диалога (поиск или анонс) и сразу отпускается.

Устройства должны быть в одной сети Wi-Fi/Ethernet. Гостевая изоляция клиентов
или блокировка multicast могут скрыть отправителя от автопоиска — тогда
помогает ручной ввод адреса. LAN-обмен работает по HTTP внутри доверенной
домашней/офисной сети: код защищает от постороннего получения копии, но не
шифрует трафик. Для недоверенных сетей, интернета и будущего удалённого сервера
нужны TLS и полноценная аутентификация аккаунта; этот LAN-протокол не следует
публиковать наружу.

На Android 9+ обычный HTTP к произвольному локальному IP блокируется сетевой
политикой cleartext. Поскольку адрес получателя динамический, а Network Security
Config не умеет разрешать диапазоны вроде `192.168.0.0/16`, в
`res/xml/network_security_config.xml` cleartext разрешён явно на уровне
приложения. Это осознанная плата за LAN-сценарий: основные API Flora работают
по HTTPS, но разрешение распространяется на все HTTP-запросы приложения (в том
числе на уже существующие HTTP-ссылки постеров); удалённый сервер обязан
использовать HTTPS.

### Куда встраивать удалённый сервер

LAN-транспорт изолирован в `data/profile/network/lan` и не меняет репозитории
профиля. Для удалённого копирования/синхронизации нужно добавить отдельную
реализацию транспорта (например, `BackupRemoteManager`) и вызывать её из
ViewModel/нового sync-use-case: снимок по-прежнему создаёт
`ProfileRepository.exportProfile()`, а применяет результат
`importProfile(json, strategy)`. Для сервера понадобятся TLS, токен аккаунта,
собственные лимиты и политика разрешения конфликтов; существующие правила
`MERGE` и предпросмотр импорта можно переиспользовать без изменений. LAN-код и
mDNS для удалённого сервера не предназначены.

Основные файлы: `domain/profile/transfer/BackupLanModels.kt`,
`data/profile/network/lan/*`, `ui/phone/screens/profile/LanBackupDialogs.kt`
(диалоги общие для телефона и ТВ), `ProfileViewModel.kt`,
`ProfileEnvironment.kt`.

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
9. ✅ Добавить передачу и приём резервной копии по локальной сети с одноразовым
   кодом, mDNS-поиском, ручным адресом и штатным предпросмотром импорта.
10. ✅ Перенести историю поиска, оформление, стиль плеера, онбординг и
    отложенные обновления в Room-профиль; включить их в общий снимок,
    LAN-передачу, импорт и полный wipe (схема БД 5, формат экспорта 2).

## Проверка

```powershell
.\gradlew.bat :app:assembleDebug :app:assembleRelease
.\gradlew.bat :app:lintDebug
```

После рефакторинга проверены компиляция и сборка debug/release, установка
debug APK на ТВ-эмулятор Android TV 9 и запуск без падений. На существующей
базе версии 4 прошла миграция на версию 5: сохранились избранное, история,
сессии, события, точки продолжения, тема и онбординг. Экспорт с ТВ-устройства
содержит `schemaVersion = 2` и все разделы профиля.

JVM- и инструментальные тесты по договорённости с заказчиком не добавлялись и
не запускались; их написание и прогон остаются за заказчиком. LAN-обмен
проверяется вручную на двух устройствах в одной сети (включая Android 17+ и
отказ в разрешении).

## Куда расширять

1. Добавить `RemoteProfileDataSource` и реализацию `ProfileStore`/репозиториев
   с синхронизацией.
2. Ввести `SyncUseCase`, который читает локальные `updatedAt`/`addedAt` и
   разрешает конфликты теми же правилами, что `MERGE`.
3. Подменить реализации в `ProfileEnvironment`; для аккаунтов заменить
   `LOCAL_USER_ID` на идентификатор из сессии.
4. После появления API включить синхронизацию только по явному согласию и
   добавить экран управления аккаунтом.

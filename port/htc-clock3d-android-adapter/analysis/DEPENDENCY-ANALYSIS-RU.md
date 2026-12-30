# HTC Sense Clock/Weather — технический разбор зависимостей

Источник оригинального виджета: `HtcClock3DWidget.apk`, ROM snapshot `MiCode/patchrom_sensation` commit `9ab16c8fad4a599ca4cd158b41cf1689762117a3`.

## Архитектура оригинала

- `WeatherClockWidgetView` наследуется от `com.htc.android.rosie.widget.Widget$Base`, а не от Android `AppWidgetProvider`.
- Rosie предоставляет host lifecycle, worker/handler, создание FX-сцен, обработку конфигурации, сенсоров, visibility, pause/resume и сохранение состояния.
- `ClockWidgetProvider` в пакете оригинального APK — пустой BroadcastReceiver; он не является стандартным AppWidgetProvider.
- `FxWeatherControls` находит named scene objects: hitboxes clock/weather, text labels города/погоды/температуры/date, forecast scene container, flip-hour/minute, weather-type и city-name timelines.

## Погодная логика

Оригинал вызывает `LocationCtrl` и `WeatherUtility`; ожидает current location, code/name/timezone, condition ID, current/high/low temperatures, last update, location service state, forecast и refresh. В оригинальном Weather APK обнаружены действия `com.htc.Weather.intent.action.LOCATE`, `MAIN`, `ADD_LOCATION`, `SEARCH` и `SEARCH_ONLY`. Ключи локаций: `com.htc.htclocationservice` и `com.htc.elroy.Weather`.

WeatherProvider использует authority `com.htc.provider.weather`; однако provider и его ROM-specific resources/data ещё не доказаны как переносимые на Android 16. Это не разрешает подменять его Sense4 Weather на этапе 1.

## Fusion FX runtime

Декомпиляция `com.htc.fusion.fx.jar` подтверждает:
- `FxView` — Android `FrameLayout`, который создаёт `FxSurfaceView` и `FxViewObject`.
- `FxView.pause/resume` управляет native rendering lifecycle.
- `FxScene`, `FxTimelineControl`, object tree, scene loading, timeline playback, markers, freeze/thaw — в основном native methods.
- `FxObject` загружает `mode10fx` через `System.loadLibrary("mode10fx")`.
- Требуемая версия native runtime проверяется как major/minor/build `1.1821.1`.

Следовательно, Java JAR и `.m10` assets не достаточны. Нужны оригинальные `libmode10*.so`, ABI/ELF/DT_NEEDED аудит и совместимый host для SurfaceView. Обычный `RemoteViews` не может исполнять эти сцены.

## Что реализовано в Android adapter

- Standard `AppWidgetProvider` host.
- Обновление времени/даты/часового пояса/локали.
- Временный RemoteViews layout для проверки установки и lifecycle.
- Tap по погодной зоне использует исходное HTC Weather LOCATE action, если старое HTC Weather установлено; fallback — launcher intent.
- В сборочном workflow добавлена упаковка оригинальных `.m10` из APK.

Это host bootstrap, а не faithful port: weather data, Fusion FX rendering, flip animation и weather effects ещё не работают. Sense4 Weather не подключён.

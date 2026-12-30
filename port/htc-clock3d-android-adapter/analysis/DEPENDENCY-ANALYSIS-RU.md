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


## Дополнительный аудит native runtime (2026-12-30)

Артефакт CI `htc-clock3d-original-source` (run `52733736999`, SHA-256 архива `d125658835841cb49ea1e04a4e10b62ec869ec5211b1eaf561a8c6520d4bcbad`) содержит оригинальный APK, декомпилированные системные/HTC-зависимости и ELF-отчёты.

### ABI и системные зависимости

- Все извлечённые `libmode10*.so` — ELF32, ARM, little-endian, EABI5; это 32-битный ARM runtime. ARM64-библиотек в исследованном комплекте нет.
- `libmode10fx.so` зависит не только от `libmode10.so`, но и от старых системных библиотек `libutils.so`, `libbinder.so`, `libskia.so`, `libandroid_runtime.so`, `libcutils.so`, `liblog.so`, `libdl.so`, а также libc/libm/libstdc++.
- `libmode10.so` и связанные рендереры дополнительно требуют старые платформенные компоненты: `libui.so`, `libgui.so`, `libsurfaceflinger_client.so`, `libhardware.so`, `libmedia.so`, EGL/GLES, ICU и HTC-вспомогательные библиотеки.
- Это не обычный изолированный JNI-модуль. Наличие 32-битной ABI само по себе не решает проблему: native runtime привязан к внутренним библиотекам Android старого поколения, которые не являются стабильным публичным NDK API и могут отсутствовать/быть недоступны приложению из linker namespace на Android 16. Простое копирование .so в APK не считается рабочим решением.

### Погодные классы

- Найдены и декомпилированы `com.htc.util.weather.WeatherLocation` и `WeatherUtility` в `HTCExtension.jar`.
- Реализация `WeatherUtility` обращается к HTC ContentProvider по authority `com.htc.provider.weather`; модель `WeatherLocation` — DTO для кода, имени, страны/штата, координат и часового пояса.
- Класс `LocationCtrl`, на который ссылается оригинальный widget, в исследованных декомпилированных зависимостях не найден. Его реализация остаётся неразрешённой; возможно, она находится в ещё не извлечённом системном пакете/службе HTC.
- WeatherProvider использует ROM-specific базу/ресурсы (в частности, helper обращается к `/system/etc/WPDB.zip`). Значит, перенос одной Java-модели или установка старого Weather.apk не воспроизводит полный источник погоды.

### Техническое решение по следующему этапу

Не включать старые .so в Android adapter и не выдавать запуск native Fusion FX за подтверждённый. Сначала определить ABI устройства и доступность legacy platform libraries; затем провести минимальный изолированный JNI load-test на целевой Android 16. Если runtime не загружается из-за отсутствующих/запрещённых platform libraries, не пытаться обходить системный linker копированием системных .so: переходить к отдельному renderer-порту, сохраняя оригинальные сцены/таймлайны как спецификацию поведения. Погодный слой пока проектировать как отдельный совместимый адаптер; Sense4 Weather v0.2.2 подключать только после завершения самостоятельного порта часов/погоды на этапе 1.


### Целевое устройство

Официальная спецификация RugOne Xever 7 указывает MediaTek Dimensity 7025 / MT6855V/AT и ядра Cortex-A78/A55 (ARMv8), Android 16. Это подтверждает современную ARMv8-платформу, но **не доказывает**, что прошивка сохраняет 32-битный userspace/ABI `armeabi-v7a`. Для окончательного вывода нужен фактический `ro.product.cpu.abilist` на устройстве. Даже при наличии `armeabi-v7a` остаётся отдельная проблема приватных старых системных библиотек из списка выше.

# HTC Sense Clock/Weather — Android host adapter

Standalone Android AppWidget host for the original HTC Sense 3D clock/weather implementation. This is an integration scaffold, not yet a faithful runtime port: original HTC Rosie/Fusion FX classes are not yet executable on Android 16.


Текущий host adapter умеет стандартный AppWidget lifecycle, обновление по смене времени/часового пояса/даты/локали и переход по оригинальному HTC Weather action, если старое приложение установлено. RemoteViews — временная проверочная оболочка, не замена оригинальной Fusion FX сцены. См. `legacy-source/` и `analysis/`.

## Загрузка оригинальных M10-сцен в Android

В репозитории теперь есть двухступенчатый мост данных:

1. Декодер читает исходные бинарные M10 v14 и сохраняет дерево/сырые payload:
   `python tools/decode_m10_v14_properties.py <каталог-с-M10> --json build/m10-decoded.json`
2. Экспортёр формирует компактные JSON-модели для Android:
   `python tools/export_m10_android_runtime.py build/m10-decoded.json --output-dir port/htc-clock3d-android-adapter/app/src/main/assets/htc_m10`
3. Android загружает сцену через `HtcM10SceneAssetLoader.load(context.getAssets(), "clock_weather_half.m10")`.
4. Контролы доступны по имени через `scene.control("имя")`; анимированные свойства содержат `HtcM10DecodedTrack` и могут вычисляться на абсолютном кадре.

Экспортёр сохраняет неполные терминальные записи отдельно от полноценных ключей. Неизвестные бинарные свойства остаются в виде raw hex. Это намеренно: недостающие компоненты кватерниона и другие поля не синтезируются.

**Состояние сборки:** CI извлекает четыре исходные M10-сцены из `Widgets+HTC.zip`, декодирует и экспортирует их в `app/src/main/assets/htc_m10/`, после чего эти runtime assets включаются в APK. Это загрузка декодированной модели, а не полноценный проигрыватель Fusion FX; отрисовка текстур, материалов, вложенных сцен и нативных эффектов ещё впереди.
## Связка TimelineControl и событий M10

Экспортёр теперь переносит в runtime JSON:
- исходный offset каждого контрола;
- список маркеров с frame/type/name и признаком усечения;
- сырые wrapper words playback-свойств и их float32-представление (без назначения неподтверждённых единиц/семантики).

В Android-модели `HtcM10SceneAssetLoader.Scene` доступны `timeline(name)` и `timelines()`. Каждый `FxTimelineControl` содержит маркеры и playback metadata. `Marker.actionHint()` сопоставляет только известные имена событий; числовой type остаётся отдельным наблюдаемым значением.

`HtcM10TimelineCursor` связывает маркеры с внешним временем проигрывания: при переходе кадров от A к B вызывает listener для событий в диапазоне (A, B]. Усечённые маркеры не запускаются. Класс намеренно не угадывает PlaybackMode, частоту кадров, реверс или автоматический запуск вложенных timeline — для этого ещё нужны подтверждённые правила оригинального Fusion FX.
## Связь контролов и timeline-событий

Runtime JSON также содержит фактические M10 offset-связи: `parent_offset` и `child_offsets`. Они строятся по дереву записей, а не по предположению о совпадении имён. В Android `Control` сохраняет эти ссылки, поэтому renderer сможет обходить исходную иерархию и отличать вложенный контрол от корневого.

Для `FxTimelineControl` доступны:
- маркеры `frame/type/name`;
- playback wrapper words без преждевременного назначения им единиц;
- связи родительского и дочерних контролов;
- декодированные анимационные треки.

`HtcM10TimelineCursor` сообщает listener о маркерах, пересечённых внешним временем проигрывания. Это событийная связка, не самостоятельный проигрыватель: кадровую частоту, цикл/реверс, автоматическое исполнение дочерних таймлайнов и поведение нативного Fusion FX пока нельзя считать восстановленными.


## Связь M10-свойств с Android Canvas

`HtcM10ControlFrame` вычисляет статические и анимированные свойства контрола на заданном абсолютном кадре. Для анимированных свойств функция интерполяции задаётся явно; `frame_delta_to_next` не трактуется как easing ID.

`HtcM10RenderTransform` извлекает подтверждённую 2D-проекцию:
- X/Y из Position;
- X/Y масштаба из Scale;
- прозрачность из Opacity;
- Visible и Layer, если они присутствуют.

Исходные M10-координаты сохраняются. Масштаб сцены в пиксели, начало координат и стиль текста передаются `HtcM10CanvasRenderer` вызывающим кодом: пока не подтверждены исходный viewport, HTC-шрифты, pivot/rotation order и Fusion FX материалы, renderer не подменяет их догадками. `HtcM10CanvasRenderer` уже умеет выводить переданные динамические строки для контролов `FxTextLabel` в Bitmap через Android Canvas, применяя рассчитанные Position/Scale/Opacity/Visible/Layer. Это первый рабочий путь от модели M10 к Android-графике, но не финальный визуальный порт.

Локальные JVM-тесты используют полноценную `org.json` реализацию, потому что mockable `android.jar` не реализует конструкторы JSON-классов.

## Подключение M10-сцены к AppWidget

`WidgetRenderer` теперь загружает `clock_weather_half.m10.json` при обновлении виджета и передаёт ориентационно-зависимые имена `FxTextLabel` в `HtcM10CanvasRenderer.renderClockWeatherLabels`. Renderer берёт исходные M10 Position/Scale/Opacity/Visible/Layer и выводит Bitmap, который устанавливается в прозрачный `ImageView` поверх host-разметки AppWidget. Координаты проецируются относительно фактических якорей подписей выбранной ориентации, а не объявляются dp или выдуманным размером исходной сцены.

На текущем этапе к исходным контролам подключены дата и состояние отсутствия погоды. Временной `TextClock` остаётся host-запасным механизмом для цифрового времени. Город, температура и условие не подставляются фиктивными значениями: они появятся после восстановления оригинального HTC weather data path. Переворот цифр, оригинальные текстуры/шрифты, материалы, 3D-поворот и Fusion FX timeline playback пока не реализованы. Успешная CI-сборка подтверждает компиляцию и упаковку исходных M10 assets, но не заменяет проверку на устройстве.

# HTC Sense Clock/Weather — Android host adapter

Standalone Android AppWidget host for the original HTC Sense 3D clock/weather implementation. The branch now loads the original M10 scenes and textures, drives the recovered digit-flip timelines, renders the scene through an Android Canvas compatibility renderer, and uses the recovered New Desire weather source. It remains a compatibility renderer rather than an executable native HTC Rosie/Fusion runtime; full visual and device parity are not yet established.


Текущий host adapter обслуживает AppWidget lifecycle и обновления времени/часового пояса/даты/локали. Оригинальная M10-сцена отрисовывается в Bitmap через совместимый Canvas renderer; RemoteViews остаётся только оболочкой для Bitmap и интерактивных областей. Это ещё не запуск нативного Fusion FX runtime. См. `legacy-source/` и `analysis/`.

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

При успешной загрузке M10-сцены `WidgetRenderer` передаёт в неё дату, город, условие, текущую температуру и дневные максимум/минимум из `WeatherSnapshot`; при наличии WMO-кода дополнительно загружается соответствующая оригинальная погодная M10-сцена. `HtcM10ClockDigitRenderSink` соединяет sampled digit timelines с `HtcM10CanvasRenderer`, который рисует текстуры, перспективные подписи и слои сцены в Bitmap. В этом режиме стандартный `TextClock` скрывается; он не является основным отображением часов.

Для этой сцены сериализованный Type 0 уже подтверждённо превращается `Mask::Load()` в runtime Type 2 и проходит через `Mask::PointInMask`; отдельная ветвь Type 1 визуального sprite clipping пока остаётся общей возможностью renderer, а не требованием этого hitbox. Другие незавершённые области — полная общая очередь depth-sort для текста и спрайтов одного слоя, точные HTC font metrics/line layout и полная совместимость материалов/эффектов. Это Android-реализация поведения M10, а не оригинальный исполняемый Fusion runtime; CI не заменяет проверку на устройстве.

## Связка перелистывания часов и M10 TimelineControl

Для `clock_weather_half.m10` восстановлены две независимые точки входа:
- `timeline.flip_minu` — минуты;
- `timeline.flip_ho` — часы.

В каждой ветке присутствует дочерний `timeline.tile_flip_anim_minu` / `timeline.tile_flip_anim_ho` с маркером `Flip` на кадре 0. Под ним находятся четыре повторно именованных `tile_all_` timeline-контрола; у них есть реальные quaternion/opacity/position tracks и переключатели `single` / `doub`. Из-за повторения имени `tile_all_` поиск только по имени терял бы три из четырёх слоёв. Поэтому runtime теперь индексирует каждый контрол по исходному M10 offset, а `HtcM10ControlFrame` и `HtcM10TimelineExecutor.FrameSink` передают состояния по этому уникальному ключу.

`HtcClockDigitPlaybackController` связывает смену времени с `HtcDigitFlipRuntime`: отдельно вычисляет изменение разрядов минут и часов, выбирает один или два шага и запускает соответствующий исходный корневой timeline. Для одного изменившегося разряда используется скорость 0.5, для двух — 1.0; последовательность DigitControl выполняет тихий сброс кадра 0 и затем проход 0..10 с callback. Длительность кадра задаётся хостом явно: сырой `FramesPerSecond` из M10 пока не трактуется как подтверждённая частота.

Это восстановленная и протестированная связь **изменение времени → DigitControl → корневой M10 timeline → дочерние timeline/четыре offset-идентифицированных слоя → кадры для renderer**. `HtcM10ClockDigitRenderSink` передаёт эти кадры в Bitmap renderer вместе с исходными M10 текстурами и трансформациями; `TextClock` скрывается, когда сцена успешно отрисована. Это воспроизводит flip-переход через Canvas, но ещё не является нативным Fusion FX: остаются точная общая depth-sort очередь, исходные font metrics, часть материалов/эффектов и проверка на реальном устройстве.

## Погодный источник и интерактивная область

- `NewDesireWeatherProvider` использует исходный New Desire Open-Meteo pipeline, last-known network/GPS/passive location и его WMO-to-icon mapping. Day/night определяется по sunrise/sunset и `utc_offset_seconds`; подписи условий берутся из исходной таблицы `zq3`, русские варианты перенесены из `assets/lang/ru.txt`. Sense4 Weather пока намеренно не подключён.
- Исходный `FxHitbox` `button.weather.hitbox` и дочерняя маска используются для вычисления прямоугольной погодной click-зоны. В runtime JSON сохранены два списка по 21 вершине для keyframes 30/31; renderer выбирает активный список и проецирует его через родительский transform, scene fit и camera. `RemoteViews` не поддерживает произвольный полигон касания, поэтому используется его экранный bounding rectangle с небольшим запасом; остальная площадь виджета открывает часы.
- Нажатие на погодную область пока открывает `HtcWeatherSetupActivity` для разрешения геолокации/настройки. Полноценная отдельная страница прогноза ещё не портирована.

## Последняя проверка

- `Test HTC Clock 3D Android adapter`, run [#52866734586](https://github.com/egkonovalov/HTC-Calendar-Widget/actions/runs/52866734586): JVM/native-analysis test workflow passed.
- `Build HTC Sense Clock Android adapter`, run [#52866734659](https://github.com/egkonovalov/HTC-Calendar-Widget/actions/runs/52866734659): M10 extraction, playback-script tests, Android build and artifact packaging passed.
- APK artifact inspection confirmed two `MaskVertices` lists with 21 vectors each, one shared `MaskNormals` list and one shared `MaskPlanes` list. Device-side visual/touch verification is still outstanding.
# HTC Sense Clock + Weather — восстановленные связи и вызовы Fusion FX

Дата: 2026-12-30

## Источники и границы применимости

Сопоставлены:
- четыре оригинальные M10 v14 сцены из Widgets+HTC.zip: clock_weather_half, clock_weather_small, weather_scene, weather_full;
- декодированная иерархия и timeline graph из GitHub Actions run #35;
- smali оригинального HtcClock3DWidget.apk и декомпилированный FxTimelineControl.java из артефакта htc-clock3d-original-source (run 52733736999).

Код оригинального виджета — достоверный источник поведения старого HTC Fusion FX host. Он не доказывает, что все имена/параметры один-в-один совпадают с New Desire M10 v14. В частности, в старом APK используются flip_minute/flip_hour, а в v14 сценах — flip_minu/flip_ho. Совпадение сценария вероятно, но привязка сделана по структуре и поведению, не по буквальному имени.

## 1. Связь дерева часов

В clock_weather_half.m10 и clock_weather_small.m10 восстановлена одинаковая схема:

- корневой timeline.tiltan;
- дочерние timeline.flip_minu и timeline.flip_ho;
- каждый flip timeline содержит свой timeline.tile_flip_anim_minu или timeline.tile_flip_anim_ho;
- каждый tile_flip_anim содержит top_0, top_1, bottom_0, bottom_1;
- внутри цифровых верхних/нижних таймлайнов располагаются отдельные tile_all_ и вложенные timeline.fir / timeline.seco; нижние варианты также содержат timeline.am_;
- timeline.tiltan содержит два отдельных Clock_weather_type. Каждый из них содержит timeline.info и timeline.weather_type.

Повторяющиеся Clock_weather_type, timeline.info, timeline.weather_type и tile_all_ — разные экземпляры с разными offset. Runtime обязан адресовать контрол по экземпляру/пути, а не только по строковому имени.

У tile_all_ найдены маркеры single и doub (в одном источнике последнее имя обрезано до doub). Там же находятся Rotation и Opacity кривые, а у некоторых экземпляров — Position. Это связывает переключение single/double digit-layout с анимированными трансформациями самого tile.

## 2. Связь погодной сцены

В weather_scene.m10 четыре независимых верхнеуровневых timeline control:
- timeline.forecast_01_fir
- timeline.forecast_02_fir
- timeline.forecast_03_fir
- timeline.forecast_04_fir

Каждый содержит одну и ту же последовательность маркеров:
- frame 0 — Build (type 31)
- frame 30 — Idle (type 11)
- frame 40 — Exit (type 21)
- frame 61 — Build_L (type 31)
- frame 92 — Idle_L (type 11)
- frame 103 — Exit (type 21)

У каждого из четырёх таймлайнов есть собственные Position, Rotation, Scale и Opacity tracks. Количество ключей одинаковое по типам: Position 1, Rotation 53, Scale 34, Opacity 12. Позиции X различаются для четырёх forecast slots. Это не один общий timeline с четырьмя детьми: по дереву это четыре самостоятельных controls.

Важное наблюдение: marker frames 30/40/61/92/103 попадают внутрь длинных интервалов некоторых кривых (например, Rotation/Scale имеют разреженный переход после frame 19). Значит, runtime должен уметь вычислять значение между ключами; простого выбора ближайшего sample недостаточно. Конкретная native interpolation ещё не установлена.

weather_full.m10 содержит один корневой timeline.tiltan с маркерами tilt_P на frame 0 и tilt на frame 13.

## 3. Что делает оригинальный DigitControl

Декомпиляция DigitControl.smali подтверждает следующий сценарий:
1. Контроллер получает корневой timeline для цифр и находит потомков tile_flip_anim, bottom_0..bottom_3 и top_0..top_3.
2. Дочерние timeline controls переводятся в синхронный режим (setAsync(false)); контроллер отдельно находит вложенный tile timeline.
3. При установке исходного числа задаёт цифры через setFrame и видимость верхних/нижних/центральных слоёв, затем фиксирует начальный кадр вызовом playFrames(0, 0, 0, 1.0, false) и устанавливает frame 10 без события.
4. При смене цифры сначала сбрасывает root на frame 0 без события, затем проигрывает playFrames(0, 10, 0, playbackSpeed, true).
5. Для каждого digit slot центральный timeline получает frame единиц; first получает десятки, second — единицы. Если число меньше 10 и maxNumber не равен 24, показывается центральная одиночная цифра. В остальных случаях показываются два digit-слота; поэтому 24-часовой режим всегда оставляет ведущий ноль (например, 03).
6. playbackSpeed равен 1.0 при flipCount=2 и 0.5 при остальных вариантах. После завершения playback listener продолжает последовательность переходов, если ещё остались шаги.

Это важнее абстрактного «перевернуть карточку»: оригинал отдельно управляет двумя digit-слотами, промежуточными верхними/нижними половинами, центральной цифрой, видимостью single/double варианта и событием завершения. В Android adapter добавлены проверяемые реализации этого call sequence и digit-layout selection: HtcClockPlaybackScript.java и HtcDigitLayoutState.java.

### Наклон устройства

DigitControl получает Marker tilt у root timeline. doTiltChanged(angle) вызывает WidgetHelper.convertTiltAngleToFrame(angle, marker.StartFrame, marker.EndFrame), затем устанавливает вычисленный frame на root timeline. Это подтверждает, что tilt — не обязательно воспроизведение marker целиком: это непрерывное позиционирование по диапазону marker frames.

## 4. Что делает оригинальный WeatherView

Декомпиляция WeatherView.smali подтверждает:
- для выбранного погодного состояния создаётся отдельная FxScene, она устанавливается в scenecontainer, затем на timeline.s_<condition> запускается marker In;
- для солнечного состояния дополнительно ищется timeline sunlight и запускается marker weather_overlay_light;
- длина строки максимума/минимума температуры определяет marker timeline.weather_type:
  - длина 1 или 2 символа → position_1;
  - длина 3 → position_2;
  - длина 4 и больше → position_3;
- текст города, погоды и температуры обновляется отдельно от запуска погодной анимации; error/no-weather visibility paths также отдельные.

Это подтверждает назначение position_1/2/3 в clock/weather scenes: маркеры выбирают компоновку погодного текстового блока в зависимости от длины отображаемой температуры.

## 5. Подтверждённые параметры API

Оригинальный FxTimelineControl convenience overload:
- playMarker(name) = playbackMode 0 (STOP_AT_END), speed 1.0, triggerEvent true, delay 0, timeMapFunction 0;
- playFrames(start,end) использует те же defaults.

Перечень режимов подтверждён enum:
- -1 NOT_SET
- 0 STOP_AT_END
- 1 LOOPING
- 2 PING_PONG

Перечень timeMap/easing функций 0..40 находится в FusionFxTimeMapFunction.java. Однако это параметр вызова воспроизведения. Его нельзя выводить из frame_delta_to_next. PlaybackState=30.0 лишь численно коррелирует с EASE_OUT_ELASTIC(30); сериализационная связь не доказана, поэтому в runtime не подставляется.

## 6. Что теперь можно реализовать без догадок

- адресацию экземпляров timeline по offset/path;
- граф родителей и дочерних timeline controls;
- обработку известных marker names как сценарных команд;
- digit flip sequence (reset → play 0..10 → playback-complete continuation);
- tilt-to-frame mapping, если доступны StartFrame/EndFrame marker;
- weather label layout selection по длине температуры;
- загрузку и выбор tracks Position/Rotation/Scale/Opacity по frame.

## 7. Что остаётся открытым

- точная функция преобразования угла в frame из Rosie WidgetHelper;
- оригинальный native interpolation для M10 curve values, включая quaternion handling;
- вызовы, которыми New Desire runtime запускает Build/Idle/Exit в v14 forecast controls;
- фактические texture/scene bindings и полная композиция world transforms;
- доказательство бинарной совместимости старого stock HTC host с M10 v14.

Sense4 Weather не подключался. Это восстановление относится к самостоятельной логике сцены/анимации HTC.


## Проверка реализации

- GitHub Actions run #36 (ID 52769340993): успешно собран связанный граф всех четырёх M10 v14 сцен, включая родителей/детей timeline controls и полные decoded tracks. Артефакт: htc-original-m10-v14-decoded (ID 18248169602).
- GitHub Actions run #44 (ID 52769942886): успешно прошли unit-тесты восстановленных playback scripts и сборка Android host adapter. APK-артефакт: htc-sense-clock-stage1-host-debug (ID 18249290864).
- Это проверяет код, тесты и сборку, но не запуск на RugOne Xever 7. Android host по-прежнему не является полным Fusion FX renderer и не воспроизводит всю 3D сцену.

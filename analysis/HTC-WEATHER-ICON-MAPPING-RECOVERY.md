# Восстановление погодных кодов и HTC weather scene IDs

Дата: 2026-12-30  
Источник New Desire: APK `New Desire Launcher 0.1.23-ru_sign.apk`, decompiled class `defpackage/ir3.java`, method `g(int wmoCode, boolean night)`.  
Источник HTC: `Widgets+HTC.zip`, пакет `com.htc.widget3d.weather-v417057806.apk`.

## 1. Восстановленная таблица New Desire (WMO → внутренний iconId)

Это точная логика метода `ir3.g`. Значение справа — ID изображения/состояния каталога New Desire, а не номер HTC M10-сцены.

| WMO | New Desire day | New Desire night |
|---|---:|---:|
| 0 | 1 | 33 |
| 1 | 2 | 34 |
| 2 | 3 | 35 |
| 3 | 7 | 38 |
| 45, 48 | 11 | 37 |
| 51, 53, 55, 80, 81, 82 | 12 | 39 |
| 56, 57, 66, 67 | 26 | 26 |
| 61, 63, 65 | 18 | 40 |
| 71, 73, 75 | 22 | 44 |
| 77 | 19 | 43 |
| 85, 86 | 20 | 43 |
| 95 | 15 | 41 |
| 96, 99 | 16 | 42 |
| неизвестный код | 7 | 38 |

Реализация добавлена в проект:
`app/src/main/java/com/egkonovalov/htcsenseclock/NewDesireWeatherIconMap.java`.

Важное замечание: оригинальный decompiled method использует WMO weather codes, но его fallback для всех неописанных кодов — состояние «облачно» (ID 7 днём / 38 ночью). Град и ледяной дождь (56/57/66/67) не меняются между днём и ночью (ID 26).

## 2. Что обнаружено в оригинальном HTC пакете

В `assets/Port` лежат:
- `weather_scene.m10` — основная погодная сцена;
- `weather_full.m10` — сцена/ресурс полного погодного состояния;
- 44 именованных M10-ресурса `weather_m_01.m10` … `weather_m_54.m10` (с пропусками в нумерации).

Фактически присутствуют ID:
`01, 02, 03, 04, 05, 06, 07, 08, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 29, 30, 31, 32, 33, 34, 35, 36, 37, 38, 39, 40, 41, 42, 43, 44, 51, 52, 53, 54`.

Все 44 файла имеют разные SHA-256 (пары в архиве — исходная копия и apktool extraction, они совпадают попарно). Это отдельные бинарные HTC M10 ресурсы, а не простые PNG-иконки.

## 3. Что уже можно утверждать, а что пока нельзя

**Подтверждено:**
- New Desire предоставляет WMO→New Desire iconId mapping.
- HTC поставляет собственный набор именованных M10 погодных ресурсов.
- Числовые диапазоны частично похожи, но прямого соответствия между New Desire iconId и HTC `weather_m_XX` нет.
- HTC сцена использует Fusion FX/M10 и HTC weather model/provider, а не New Desire icon catalogue.

**Пока не подтверждено:**
- точная семантика каждого HTC `weather_m_XX` (ясно/облачно/ливень/снег и т.п.);
- какое значение HTC WeatherProvider/WeatherUtility выбирает конкретный M10-файл;
- соответствие New Desire WMO-кодов оригинальным HTC погодным кодам;
- можно ли извлечь визуальные сцены/анимации из M10 без оригинального Fusion FX runtime.

Поэтому я не создаю ложную таблицу WMO→HTC M10 по совпадению номеров.

## 4. Следующий технический этап

1. Декомпилировать `HTCExtension.jar` / соответствующий HTC weather utility из исходной ROM-ветки и найти таблицу погодных условий/иконок.
2. Исследовать ресурсы `weather_scene.m10` и `weather_m_XX.m10` с помощью M10Tools/Virtuous Ten Studio либо доступного парсера; извлечь имена объектов, texture/material references и timeline names.
3. Связать HTC weather code → HTC scene ID → визуальные состояния/анимации.
4. Только после этого добавить отдельный адаптер New Desire WMO → HTC weather code/scene ID. Не смешивать New Desire iconId с HTC scene IDs.

Sense4 Weather v0.2.2 остаётся отложенным до завершения самостоятельного оригинального HTC widget runtime.


## 5. Сопоставление с оригинальными HTC M10 (важное уточнение)

В HTC APK имена файлов `weather_m_01.m10`, `weather_m_02.m10` … совпадают с официальной нумерацией AccuWeather icon IDs. Официальная таблица AccuWeather описывает те же номера и значения для дневных/ночных состояний (например, 1 Sunny, 7 Cloudy, 11 Fog, 15 T-storms, 18 Rain, 22 Snow, 33 Clear night, 38 Mostly cloudy night, 41/42 ночные грозы, 43/44 ночные снежные состояния). См. [официальную таблицу AccuWeather](https://developer.accuweather.com/documentation/weather-icons).

Это вместе с фактическим перечнем HTC ресурсов даёт прямое соответствие номера сцены и номера AccuWeather icon ID для всех ID 1–44, которые присутствуют в архиве. Следовательно, выход метода New Desire `ir3.g` можно направлять на HTC `weather_m_XX.m10` по тому же числовому ID. Это не предположение о похожих картинках: совпадает вся система нумерации, включая дневные и ночные пары.

Добавлен мост:
- `WmoToHtcWeatherScene.sceneId(wmoCode, night)` возвращает номер HTC M10 сцены;
- `WmoToHtcWeatherScene.assetName(wmoCode, night)` возвращает точное имя ресурса `weather_m_XX.m10`.

Ограничение: HTC-ресурсы 51–54 не выдаются текущим методом New Desire и их точную семантику пока не подтверждали исходным HTC `WeatherUtility`. Они остаются отдельными HTC расширениями.

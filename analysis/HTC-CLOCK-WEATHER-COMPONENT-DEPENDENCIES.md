# Анализ компонентов HTC Clock + Weather

Дата: 2026-12-30  
Исходный архив: `Widgets+HTC.zip`, SHA-256 `e0954bae2b402dcc3276ca905112e9a64b5823ddd02769c4e798a375a1d1bd08`  
Workflow: [run #3](https://github.com/egkonovalov/HTC-Calendar-Widget/actions/runs/52747331441)  
Artifact: `htc-clock-weather-source-components`, SHA-256 `cdd321f0b510e9675eb37aff4a34446e2b65d11473843224fefd4fb18daea2c4`

## 1. Что подтвердилось

### Clock widget
Пакет `com.htc.clock3dwidget`, версия `3.0.2220212449.472614.423116`:
- содержит 16 M10-сцен, включая `clock_weather_half.m10` и `clock_weather_small.m10`;
- содержит графические preview для разных вариантов циферблата;
- объявляет процесс `com.htc.android.rosie.widget`;
- объявляет `ClockWidgetService` с permission `com.htc.launcher.permission.BIND_WIDGET_SERVICE`;
- регистрирует Rosie update receiver и экран настроек виджета;
- в самом APK нет `classes.dex` и native `.so`.

### Weather widget
Пакет `com.htc.widget3d.weather`, версия `4.0.2220273323.471566.471566`:
- содержит 48 M10-сцен, включая `weather_scene.m10`, `weather_full.m10`, `cloud_flythru.m10` и серию `weather_m_XX.m10`;
- объявляет тот же процесс `com.htc.android.rosie.widget`;
- содержит `WeatherWidgetService`, связанный с Rosie BIND_WIDGET_SERVICE;
- требует HTC weather permissions `htc.permission.weather.USE_DATA` и `htc.permission.weather.RECEIVER`;
- в самом APK нет `classes.dex` и native `.so`.

### HTC Weather application
Пакет `com.htc.Weather`, версия `4.0.2220272439.475984.420949`:
- содержит UI приложения погоды и объявляет действие `com.htc.Weather.intent.action.LOCATE`;
- запрашивает HTC permissions `htc.permission.weather.RECEIVER` и `htc.permission.weather.USE_DATA`;
- APK из архива также не содержит `classes.dex` и native `.so`.

### Rosie launcher
Пакет `com.htc.launcher`, версия `4.5.2221172154.491903.491903`:
- содержит M10-сцены контейнеров и областей размещения виджетов;
- объявляет собственные permissions для сканирования и подключения виджетов, включая `com.htc.launcher.permission.BIND_WIDGET_SERVICE`;
- содержит providers и services Rosie/виджетной инфраструктуры;
- в исследованном APK отсутствуют `classes.dex` и native `.so`.

## 2. Архитектурный вывод

Эти APK — преимущественно пакеты ресурсов и деклараций компонентов, а не самостоятельные реализации виджетов. Clock и Weather widget рассчитаны на HTC Rosie host и HTC Fusion FX runtime. Одной установки или копирования M10/PNG недостаточно: отсутствующая реализация находится в системных компонентах HTC, которые не входят в четыре исследованных APK.

Это согласуется с уже установленными зависимостями оригинального Clock 3D:
- Rosie widget host и его lifecycle/worker API;
- Fusion FX scene/timeline/rendering API и native engine;
- HTC weather model/provider и location service;
- системная конфигурация weather database/provider.

## 3. Что нельзя считать доказанным

- Успешное извлечение ресурсов не означает, что оригинальный виджет уже портирован или запускается на Android 16.
- Наличие ARM ABI на устройстве само по себе не доказывает совместимость старого Fusion FX native engine с Android 16.
- M10-файлы пока не декодированы в редактируемые сцены.
- Функциональность оригинальной анимации flip/weather не воспроизведена в адаптере.
- Sense4 Weather пока не подключался; этот этап остаётся отложенным до завершения самостоятельного порта оригинального виджета.

## 4. Следующий технический шаг

Нужно искать не дополнительные PNG, а недостающую исполняемую часть HTC Sense: Rosie/Fusion FX framework и native runtime, а также HTC weather provider/location service. Приоритет — проверить, есть ли в New Desire Launcher APK или в связанных с ним исходных/системных архивах эти компоненты, и сопоставить их версии с M10 assets.

До обнаружения и проверки этих зависимостей текущий Android AppWidget scaffold остаётся только тестовой оболочкой и не должен называться завершённым портом.

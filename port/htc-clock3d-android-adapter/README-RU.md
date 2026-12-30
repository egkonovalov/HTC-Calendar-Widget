# HTC Sense Clock/Weather — Android host adapter

Standalone Android AppWidget host for the original HTC Sense 3D clock/weather implementation. This is an integration scaffold, not yet a faithful runtime port: original HTC Rosie/Fusion FX classes are not yet executable on Android 16.


Текущий host adapter умеет стандартный AppWidget lifecycle, обновление по смене времени/часового пояса/даты/локали и переход по оригинальному HTC Weather action, если старое приложение установлено. RemoteViews — временная проверочная оболочка, не замена оригинальной Fusion FX сцены. См. `legacy-source/` и `analysis/`.

# Hilt, Room, WorkManager, OkHttp and kotlinx.serialization ship their own rules.

# Glance creates the class behind a widget tap by name.
-keep class * implements androidx.glance.appwidget.action.ActionCallback { public <init>(); }

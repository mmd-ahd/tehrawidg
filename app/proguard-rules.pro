# Hilt, Room, WorkManager, OkHttp and kotlinx.serialization ship their own rules.

# Glance creates the class behind a widget tap by name.
-keep class * implements androidx.glance.appwidget.action.ActionCallback { public <init>(); }

# Glance stores the name of each widget class to know which home screen widgets belong to it. If R8 renames or merges
# these classes, an app update turns one kind of widget into another.
-keepnames class * extends androidx.glance.appwidget.GlanceAppWidget

# Keep application-specific rules here.

# SDL's Android Java glue exposes methods and callbacks called from native JNI.
-keep class org.libsdl.app.** { *; }

# Room and Compose ship their own consumer rules. Add app-specific keep rules here.

# Tesseract4Android's native code reads and writes Java fields and calls back by name, and the library ships no rules.
-keep class com.googlecode.tesseract.android.** { *; }
-keep class com.googlecode.leptonica.android.** { *; }

# Glance finds a widget's copies on the home screen by its class. Merged, Quick log was drawn over Bills due.
-keep class * extends androidx.glance.appwidget.GlanceAppWidget

# Glance makes these by name when a widget's button is tapped. Its own rule keeps the class but not the way to make one.
-keep class * extends androidx.glance.appwidget.action.ActionCallback { <init>(); }

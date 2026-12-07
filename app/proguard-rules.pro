-keepattributes *Annotation*
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
-keepclassmembers class com.adanahava.weather.data.remote.** { *; }
-keepclassmembers class com.adanahava.weather.domain.model.** { *; }

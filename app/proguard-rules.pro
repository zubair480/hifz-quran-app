# Keep kotlinx.serialization generated serializers
-keepclassmembers class com.hifz.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.hifz.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

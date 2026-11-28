# kotlinx.serialization ships its own consumer rules; keep the engine's @Serializable models.
-keep,includedescriptorclasses class org.khmerkb.core.**$$serializer { *; }
-keepclassmembers class org.khmerkb.core.** {
    *** Companion;
}
-keepclasseswithmembers class org.khmerkb.core.** {
    kotlinx.serialization.KSerializer serializer(...);
}

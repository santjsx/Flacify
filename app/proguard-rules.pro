# Room ProGuard rules
-keepclassmembers class * extends androidx.room.RoomDatabase {
    <init>();
}
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }

# Media3 ProGuard rules
-keep class androidx.media3.session.** { *; }
-keep class androidx.media3.exoplayer.** { *; }
-keep class androidx.media3.common.** { *; }
-keep class androidx.media3.datasource.** { *; }

# Coil ProGuard rules
-keep class coil.** { *; }

# Dagger Hilt & ViewModel
-keep class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}

# Native JNI methods
-keepclasseswithmembernames class * {
    native <methods>;
}

# Persisted DataStore enum names
-keepclassmembers enum com.flacify.music.core.data.repository.ThemeMode { *; }
-keepclassmembers enum com.flacify.music.core.designsystem.theme.AuraTheme { *; }
-keepclassmembers enum com.flacify.music.core.model.AlbumSortOption { *; }
-keepclassmembers enum com.flacify.music.core.model.ArtistDetailSortOption { *; }


-keep class com.shortblocker.app.service.ShortBlockerAccessibilityService { *; }
-keep class com.shortblocker.app.data.UpdateCheckWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class * extends androidx.room.RoomDatabase {
    public <init>();
}
-keep class androidx.work.impl.WorkDatabase_Impl {
    public <init>();
}

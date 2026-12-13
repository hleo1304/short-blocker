-keep class com.shortblocker.app.service.ShortBlockerAccessibilityService { *; }
-keep class com.shortblocker.app.data.UpdateCheckWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

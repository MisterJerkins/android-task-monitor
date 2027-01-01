# Shizuku creates the service by reflection.
-keep,allowobfuscation class app.taskmonitor.core.privileged.service.PrivilegedServiceBinder {
    public <init>(android.content.Context);
}

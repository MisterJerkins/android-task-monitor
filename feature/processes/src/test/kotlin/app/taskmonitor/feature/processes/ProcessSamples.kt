package app.taskmonitor.feature.processes

import app.taskmonitor.core.metrics.ProcessId
import app.taskmonitor.core.metrics.ProcessSample
import app.taskmonitor.core.monitor.apps.AppInfo
import app.taskmonitor.core.monitor.process.ProcessTable
import app.taskmonitor.core.monitor.process.Reach
import app.taskmonitor.core.monitor.process.RunningProcess

/** A small believable phone. */
internal object ProcessSamples {

    const val OWN = "com.example.monitor"
    private const val MB = 1024L * 1024

    fun app(name: String, label: String, isPartOfSystem: Boolean = false, isEssential: Boolean = false) =
        AppInfo("com.example.$name", label, userId = 0, isPartOfSystem, isEssential, updatedAt = 0)

    val music = app("music", "Music")
    val browser = app("browser", "Browser")
    val maps = app("maps", "Maps and navigation")
    val chat = app("chat", "Chat")
    val home = app("home", "Home", isPartOfSystem = true, isEssential = true)
    val services = app("services", "System services", isPartOfSystem = true)
    val own = AppInfo(OWN, "Task Monitor", 0, isPartOfSystem = false, isEssential = false, updatedAt = 0)

    fun process(
        pid: Int,
        name: String,
        app: AppInfo? = null,
        parent: Int = 300,
        load: Float? = 0f,
        megabytes: Int = 1,
        disk: Long? = 0,
        user: Int = if (app == null) 1000 else 10_100,
        oomScore: Int? = 900,
        state: Char = 'S',
        nice: Int = 0,
    ) = RunningProcess(
        sample = ProcessSample(
            id = ProcessId(pid, startTicks = pid * 10L),
            parentPid = parent,
            userId = user,
            name = name,
            state = state,
            cpuTicks = pid * 7L,
            threads = 12,
            nice = nice,
            ownMemory = megabytes * MB,
            readBytes = disk?.let { 240 * MB },
            writtenBytes = disk?.let { 12 * MB },
            oomScore = oomScore,
        ),
        app = app,
        load = load,
        diskSpeed = disk,
    )

    val processes = listOf(
        process(1, "/system/bin/init", parent = 0, user = 0, megabytes = 3, oomScore = -1000),
        process(2, "kthreadd", parent = 0, user = 0, load = 0.004f, megabytes = 0, disk = null, oomScore = null),
        process(300, "zygote64", parent = 1, user = 0, megabytes = 60, oomScore = -1000),
        process(310, "/system/bin/surfaceflinger", parent = 1, load = 0.021f, megabytes = 48, oomScore = -1000),
        process(489, "system_server", load = 0.034f, megabytes = 260, disk = 37_000, oomScore = -900),
        process(700, "com.example.home", home, load = 0.002f, megabytes = 96, oomScore = 600),
        process(720, "com.example.services", services, load = 0.011f, megabytes = 180, oomScore = 200),
        process(721, "com.example.services:push", services, megabytes = 60, oomScore = 500),
        process(900, "com.example.browser", browser, load = 0.17f, megabytes = 412, disk = 2_400_000, oomScore = 0),
        process(901, "com.example.browser:sandboxed_process0", browser, load = 0.28f, megabytes = 655, disk = 12_000, oomScore = 0),
        process(902, "com.example.browser:gpu", browser, load = 0.032f, megabytes = 120, oomScore = 0),
        process(950, "com.example.music", music, load = 0.018f, megabytes = 143, disk = 160_000, oomScore = 200),
        process(980, "com.example.maps", maps, megabytes = 88, oomScore = 935),
        process(990, "com.example.chat", chat, load = 0.001f, megabytes = 71, oomScore = 905),
        process(995, OWN, own, load = 0.012f, megabytes = 64, oomScore = 0),
    )

    fun table(reach: Reach = Reach.Root, processes: List<RunningProcess> = ProcessSamples.processes) =
        ProcessTable(timeMillis = 100_000, processes, reach, openPackages = setOf(browser.packageName, music.packageName, OWN))
}

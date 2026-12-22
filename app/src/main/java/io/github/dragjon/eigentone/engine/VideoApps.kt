package io.github.dragjon.eigentone.engine

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.SystemClock

/**
 * The apps that play video, whose sound skips the stage so it stays in step with the picture. A video app holds its
 * picture back by the delay it can see on its own sound, and once the stage has taken that sound it can't see the
 * Bluetooth delay after it, so the picture would run ahead.
 *
 * Apps that call themselves video apps, plus well-known ones that don't, and gallery apps, which play videos too.
 */
object VideoApps {
    private val KNOWN = setOf(
        "com.google.android.youtube", "com.google.android.youtube.tv", "app.revanced.android.youtube",
        "com.netflix.mediaclient", "com.amazon.avod.thirdpartyclient", "com.disney.disneyplus", "com.hulu.plus",
        "com.wbd.stream", "com.hbo.hbonow", "tv.twitch.android.app", "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill", "org.videolan.vlc", "com.mxtech.videoplayer.ad", "com.mxtech.videoplayer.pro",
        "com.plexapp.android", "com.vimeo.android.videoapp", "com.dailymotion.dailymotion", "tv.pluto.android",
        "com.crunchyroll.crunchyroid", "tv.danmaku.bili", "com.bilibili.app.in", "com.google.android.videos",
        "com.samsung.android.video", "com.sec.android.gallery3d", "com.google.android.apps.photos",
        "is.xyz.mpv", "com.brouken.player", "org.jellyfin.mobile", "com.instagram.android",
    )

    private var cached: List<Int> = emptyList()
    private var cachedFor = ""
    private var cachedAt = 0L

    /** The user ids of [packages], leaving out any that aren't installed. */
    fun uidsOf(context: Context, packages: Set<String>): List<Int> = packages.mapNotNull { pkg ->
        runCatching { context.packageManager.getApplicationInfo(pkg, 0).uid }.getOrNull()
    }

    /**
     * The user ids of the apps that skip the stage, sorted, looked up again at most once a minute: video apps, and
     * games when [games]. A game can't hold its picture back for the sound at all, so any delay is heard.
     */
    fun uids(context: Context, video: Boolean, games: Boolean): List<Int> {
        if (!video && !games) return emptyList()
        val key = "$video$games"
        val now = SystemClock.elapsedRealtime()
        if (key == cachedFor && now - cachedAt < 60_000) return cached
        val pm = context.packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        fun isGame(info: ApplicationInfo) = info.category == ApplicationInfo.CATEGORY_GAME || info.flags and ApplicationInfo.FLAG_IS_GAME != 0
        fun isVideo(info: ApplicationInfo) = info.category == ApplicationInfo.CATEGORY_VIDEO || info.packageName in KNOWN
        cached = runCatching {
            pm.queryIntentActivities(launcher, 0)
                .mapNotNull { it.activityInfo?.applicationInfo }
                .filter { (video && isVideo(it)) || (games && isGame(it)) }
                .map { it.uid }
                .filter { it >= android.os.Process.FIRST_APPLICATION_UID }
                .distinct()
                .sorted()
        }.getOrDefault(cached)
        cachedFor = key
        cachedAt = now
        return cached
    }
}

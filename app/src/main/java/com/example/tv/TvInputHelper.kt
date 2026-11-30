package com.example.tv

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.media.tv.TvContract
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager
import android.net.Uri
import android.os.Build
import com.example.data.LauncherPrefs
import com.example.model.InstalledAppInfo
import com.example.model.TvSourceOption

object TvInputHelper {

    private val knownTvPackages = listOf(
        "com.google.android.tv",
        "com.android.tv",
        "com.mediatek.wwtv.tvcenter",
        "com.tcl.tv",
        "com.hisense.tv",
        "com.vestel.tv",
        "com.realtek.tv",
        "com.droidlogic.tv",
        "com.droidlogic.tvinput",
        "com.amlogic.tv",
        "com.sony.dtv.tvx",
        "com.tpv.tv",
        "com.philips.tv",
        "com.skyworth.tv",
        "com.changhong.tv",
        "com.haier.tv",
        "org.dtvkit.inputsource"
    )

    private val knownYouTubePackages = listOf(
        "com.google.android.youtube.tv",
        "com.liskovsoft.smarttubetv.beta",
        "com.liskovsoft.smarttubetv",
        "com.teamsmart.videomanager.tv",
        "com.google.android.youtube",
        "app.revanced.android.youtube",
        "org.schabi.newpipe"
    )

    private val tvKeywords = listOf(
        "tv izle", "canlı tv", "live tv", "televizyon", "uydu", "satellite", "dtv", "tuner", "kanallar"
    )

    fun queryInstalledApps(context: Context, includeHidden: Boolean, hiddenSet: Set<String>): List<InstalledAppInfo> {
        val pm = context.packageManager
        val selfPkg = context.packageName
        val map = LinkedHashMap<String, InstalledAppInfo>()

        val leanbackIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        queryActivities(pm, leanbackIntent).forEach { info ->
            val pkg = info.activityInfo.packageName
            if (pkg != selfPkg && (includeHidden || !hiddenSet.contains(pkg))) {
                map[pkg] = InstalledAppInfo(
                    label = info.loadLabel(pm).toString(),
                    packageName = pkg,
                    activityName = info.activityInfo.name,
                    isTvApp = true
                )
            }
        }

        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        queryActivities(pm, launcherIntent).forEach { info ->
            val pkg = info.activityInfo.packageName
            if (pkg != selfPkg && !map.containsKey(pkg) && (includeHidden || !hiddenSet.contains(pkg))) {
                map[pkg] = InstalledAppInfo(
                    label = info.loadLabel(pm).toString(),
                    packageName = pkg,
                    activityName = info.activityInfo.name,
                    isTvApp = false
                )
            }
        }

        return map.values.sortedBy { it.label.lowercase() }
    }

    fun discoverYouTubeApps(context: Context): List<InstalledAppInfo> {
        val all = queryInstalledApps(context, includeHidden = true, hiddenSet = emptySet())
        val matched = all.filter { app ->
            val pkgLower = app.packageName.lowercase()
            val lblLower = app.label.lowercase()
            knownYouTubePackages.any { it.equals(pkgLower, ignoreCase = true) } ||
                (pkgLower.contains("youtube") && !pkgLower.contains("kids") && !pkgLower.contains("music")) ||
                pkgLower.contains("smarttube") ||
                lblLower.contains("youtube") ||
                lblLower.contains("smarttube")
        }
        return matched.sortedWith(
            compareBy<InstalledAppInfo> { app ->
                val idx = knownYouTubePackages.indexOfFirst { it.equals(app.packageName, ignoreCase = true) }
                if (idx >= 0) idx else 100
            }.thenByDescending { it.isTvApp }
        )
    }

    fun discoverAllTvSources(context: Context): List<TvSourceOption> {
        val options = mutableListOf<TvSourceOption>()
        options.add(
            TvSourceOption(
                key = "",
                label = "Otomatik Algıla (Önerilen)",
                subtitle = "En kararlı TV / Uydu uygulamasını otomatik seçer"
            )
        )

        val pm = context.packageManager
        val seen = HashSet<String>()

        // 1. Installed OEM Live TV / "TV izle" activities first (most reliable, never shows "No channels")
        val leanbackActivities = queryActivities(pm, Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER))
        val standardActivities = queryActivities(pm, Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER))
        val allActivities = leanbackActivities + standardActivities

        val tvMatchedOptions = mutableListOf<TvSourceOption>()
        val otherAppOptions = mutableListOf<TvSourceOption>()

        allActivities.forEach { info ->
            val pkg = info.activityInfo.packageName
            val cls = info.activityInfo.name
            val key = "ACT:$pkg/$cls"
            if (pkg == context.packageName || !seen.add(key)) return@forEach

            val label = info.loadLabel(pm).toString()
            val lower = label.lowercase()
            val isTvMatch = knownTvPackages.any { pkg.startsWith(it, ignoreCase = true) } ||
                tvKeywords.any { lower.contains(it) } ||
                lower == "tv" ||
                pkg.contains(".tv.") || pkg.endsWith(".tv") || pkg.contains("dtv")

            val opt = TvSourceOption(
                key = key,
                label = label,
                subtitle = if (isTvMatch) "Önerilen TV Uygulaması ($pkg)" else "Uygulama: $pkg"
            )
            if (isTvMatch) tvMatchedOptions.add(opt) else otherAppOptions.add(opt)
        }

        options.addAll(tvMatchedOptions)

        // 2. Android TV Input Framework (TIF) inputs
        val tvInputManager = context.getSystemService(Context.TV_INPUT_SERVICE) as? TvInputManager
        if (tvInputManager != null) {
            runCatching {
                tvInputManager.tvInputList.forEach { input ->
                    val label = input.loadLabel(context)?.toString()?.takeIf { it.isNotBlank() }
                        ?: input.id
                    val typeLabel = when (input.type) {
                        TvInputInfo.TYPE_TUNER -> "TIF Dahili Uydu / Tuner"
                        TvInputInfo.TYPE_HDMI -> "TIF HDMI Girişi"
                        TvInputInfo.TYPE_COMPONENT -> "TIF Component"
                        TvInputInfo.TYPE_COMPOSITE -> "TIF AV / Composite"
                        else -> "TIF Girişi (${input.id.substringAfterLast('/')})"
                    }
                    options.add(
                        TvSourceOption(
                            key = "TIF:${input.id}",
                            label = "$label (TIF)",
                            subtitle = typeLabel
                        )
                    )
                }
            }
        }

        // 3. Remaining installed apps in case OEM named the TV/Satellite app unusually
        options.addAll(otherAppOptions)
        return options
    }

    fun launchTelevision(context: Context, prefs: LauncherPrefs): Boolean {
        val preferred = prefs.preferredTvTarget.trim()
        if (preferred.isNotEmpty() && tryLaunchKey(context, preferred)) {
            prefs.lastWorkingTvTarget = preferred
            prefs.saveLastWatched("Televizyon", "TV_KEY", preferred)
            return true
        }

        // Reuse last working target to prevent jumping between inputs or flaky "no channels" screens
        val lastWorking = prefs.lastWorkingTvTarget.trim()
        if (lastWorking.isNotEmpty() && lastWorking != preferred && tryLaunchKey(context, lastWorking)) {
            prefs.saveLastWatched("Televizyon", "TV_KEY", lastWorking)
            return true
        }

        // 1. Prioritize direct OEM Live TV / Satellite Activity (avoids flaky TvContract "Kanal yok" URI bugs)
        val pm = context.packageManager
        val allActivities = queryActivities(
            pm,
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        ) + queryActivities(
            pm,
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        )

        val matchedTv = allActivities
            .filter { it.activityInfo.packageName != context.packageName }
            .sortedBy { info ->
                val pkg = info.activityInfo.packageName.lowercase()
                val label = info.loadLabel(pm).toString().lowercase()
                when {
                    label.contains("tv izle") || label.contains("canlı tv") || label.contains("live tv") -> 0
                    knownTvPackages.any { pkg.startsWith(it) } -> 1
                    tvKeywords.any { label.contains(it) } || label == "tv" -> 2
                    pkg.endsWith(".tv") || pkg.contains("dtv") -> 3
                    else -> 99
                }
            }
            .firstOrNull { info ->
                val pkg = info.activityInfo.packageName.lowercase()
                val label = info.loadLabel(pm).toString().lowercase()
                knownTvPackages.any { pkg.startsWith(it) } ||
                    tvKeywords.any { label.contains(it) } ||
                    label == "tv" ||
                    pkg.endsWith(".tv") ||
                    pkg.contains("dtv")
            }

        if (matchedTv != null) {
            val key = "ACT:${matchedTv.activityInfo.packageName}/${matchedTv.activityInfo.name}"
            if (tryLaunchKey(context, key)) {
                prefs.lastWorkingTvTarget = key
                prefs.saveLastWatched(matchedTv.loadLabel(pm).toString(), "TV_KEY", key)
                return true
            }
        }

        // 2. Fallback: TIF tuner provider package / channels URI
        val tvInputManager = context.getSystemService(Context.TV_INPUT_SERVICE) as? TvInputManager
        if (tvInputManager != null) {
            val tuner = runCatching {
                tvInputManager.tvInputList.firstOrNull { it.type == TvInputInfo.TYPE_TUNER }
                    ?: tvInputManager.tvInputList.firstOrNull()
            }.getOrNull()

            if (tuner != null) {
                val key = "TIF:${tuner.id}"
                if (tryLaunchKey(context, key)) {
                    prefs.lastWorkingTvTarget = key
                    val lbl = tuner.loadLabel(context)?.toString() ?: "Uydu Yayını"
                    prefs.saveLastWatched(lbl, "TV_KEY", key)
                    return true
                }
            }
        }

        // 3. Final fallback: generic Channels URI
        val channelsIntent = Intent(Intent.ACTION_VIEW, TvContract.Channels.CONTENT_URI).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        if (tryStartActivity(context, channelsIntent)) {
            prefs.saveLastWatched("Televizyon", "URI", TvContract.Channels.CONTENT_URI.toString())
            return true
        }

        return false
    }

    private fun tryLaunchKey(context: Context, key: String): Boolean {
        return when {
            key.startsWith("ACT:") -> {
                val rest = key.removePrefix("ACT:")
                val pkg = rest.substringBefore("/")
                val cls = rest.substringAfter("/", "")
                launchApp(context, pkg, cls)
            }
            key.startsWith("TIF:") -> {
                val inputId = key.removePrefix("TIF:")
                // Prefer launching the TIF service's companion package first if it exists, avoiding empty channel dialog
                val pkg = inputId.substringBefore("/")
                if (pkg.isNotBlank() && launchPackage(context, pkg)) {
                    return true
                }
                val uri = TvContract.buildChannelsUriForInput(inputId)
                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                tryStartActivity(context, intent)
            }
            else -> false
        }
    }

    fun launchPackage(context: Context, packageName: String): Boolean {
        val pm = context.packageManager
        val leanback = pm.getLeanbackLaunchIntentForPackage(packageName)
        if (leanback != null) {
            leanback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            if (tryStartActivity(context, leanback)) return true
        }
        val standard = pm.getLaunchIntentForPackage(packageName)
        if (standard != null) {
            standard.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            if (tryStartActivity(context, standard)) return true
        }

        // Direct activity lookup fallback when getLaunchIntentForPackage returns null on TVs
        val resolved = queryActivities(pm, Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER))
            .firstOrNull { it.activityInfo.packageName == packageName }
            ?: queryActivities(pm, Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER))
                .firstOrNull { it.activityInfo.packageName == packageName }

        if (resolved != null) {
            return launchApp(context, packageName, resolved.activityInfo.name)
        }
        return false
    }

    fun launchApp(context: Context, packageName: String, activityName: String?): Boolean {
        if (!activityName.isNullOrBlank()) {
            val leanbackExplicit = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
                component = ComponentName(packageName, activityName)
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
            }
            if (tryStartActivity(context, leanbackExplicit)) return true

            val launcherExplicit = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = ComponentName(packageName, activityName)
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
            }
            if (tryStartActivity(context, launcherExplicit)) return true

            val plainExplicit = Intent().apply {
                component = ComponentName(packageName, activityName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            if (tryStartActivity(context, plainExplicit)) return true
        }
        return launchPackage(context, packageName)
    }

    fun resolvePreferredYouTubePackage(context: Context, prefs: LauncherPrefs): String? {
        val preferred = prefs.preferredYouTubePackage.trim()
        if (preferred.isNotEmpty()) {
            val installed = discoverYouTubeApps(context).any { it.packageName == preferred }
            if (installed) return preferred
        }
        return discoverYouTubeApps(context).firstOrNull()?.packageName
    }

    fun launchYouTubeApp(context: Context, prefs: LauncherPrefs): Boolean {
        // 1. Preferred or dynamically discovered YouTube TV / SmartTube app (NEVER browser first)
        val discovered = discoverYouTubeApps(context)
        val orderedPkgs = buildList {
            val pref = prefs.preferredYouTubePackage.trim()
            if (pref.isNotEmpty()) add(pref)
            discovered.forEach { if (it.packageName != pref) add(it.packageName) }
            knownYouTubePackages.forEach { if (!contains(it)) add(it) }
        }

        for (pkg in orderedPkgs) {
            if (launchPackage(context, pkg)) return true
        }

        // 2. Native vnd.youtube scheme fallback (handled by YouTube app if present, never opens Chrome)
        val vndIntent = Intent(Intent.ACTION_VIEW, Uri.parse("vnd.youtube://")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return tryStartActivity(context, vndIntent)
    }

    fun launchYouTubeVideo(context: Context, videoId: String, prefs: LauncherPrefs): Boolean {
        val targetPkg = resolvePreferredYouTubePackage(context, prefs)
        if (!targetPkg.isNullOrBlank()) {
            val directHttps = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=$videoId")).apply {
                setPackage(targetPkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (tryStartActivity(context, directHttps)) return true

            val directVnd = Intent(Intent.ACTION_VIEW, Uri.parse("vnd.youtube:$videoId")).apply {
                setPackage(targetPkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (tryStartActivity(context, directVnd)) return true
        }

        val vndIntent = Intent(Intent.ACTION_VIEW, Uri.parse("vnd.youtube:$videoId")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (tryStartActivity(context, vndIntent)) return true

        // Last resort if only a generic player handles youtube URLs
        for (pkg in knownYouTubePackages) {
            val pkgIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=$videoId")).apply {
                setPackage(pkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (tryStartActivity(context, pkgIntent)) return true
        }
        return false
    }

    fun resumeLastWatched(context: Context, prefs: LauncherPrefs): Boolean {
        val type = prefs.lastWatchedType
        val payload = prefs.lastWatchedPayload
        if (type.isBlank() || payload.isBlank()) return false
        return when (type) {
            "TV_KEY" -> tryLaunchKey(context, payload)
            "WEBVIEW" -> {
                val url = payload.substringAfter("|", payload)
                val title = payload.substringBefore("|", "").takeIf { payload.contains("|") && it.isNotBlank() }
                val intent = Intent(context, com.example.WebViewActivity::class.java).apply {
                    putExtra(com.example.WebViewActivity.EXTRA_URL, url)
                    if (!title.isNullOrBlank()) putExtra(com.example.WebViewActivity.EXTRA_TITLE, title)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                tryStartActivity(context, intent)
            }
            "URI" -> tryStartActivity(context, Intent(Intent.ACTION_VIEW, Uri.parse(payload)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            "YT_VIDEO" -> launchYouTubeVideo(context, payload, prefs)
            "APP" -> {
                val pkg = payload.substringBefore("/")
                val cls = payload.substringAfter("/", "")
                launchApp(context, pkg, cls.ifBlank { null })
            }
            else -> false
        }
    }

    private fun tryStartActivity(context: Context, intent: Intent): Boolean {
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        } catch (_: Throwable) {
            false
        }
    }

    @Suppress("DEPRECATION")
    private fun queryActivities(pm: PackageManager, intent: Intent): List<ResolveInfo> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            pm.queryIntentActivities(intent, 0)
        }
    }
}

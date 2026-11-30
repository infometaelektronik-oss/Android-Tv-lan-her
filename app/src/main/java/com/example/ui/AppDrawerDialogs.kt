package com.example.ui

import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.R
import com.example.WebViewActivity
import com.example.data.LauncherPrefs
import com.example.data.SeriesChannelsCatalog
import com.example.model.InstalledAppInfo
import com.example.model.TvSourceOption
import com.example.tv.TvInputHelper
import com.example.util.WebViewPrewarmer
import kotlinx.coroutines.CoroutineScope

object AppDrawerDialogs {

    fun showAllAppsDialog(
        context: Context,
        prefs: LauncherPrefs,
        onAppsChanged: () -> Unit
    ) {
        val dialog = Dialog(context, R.style.SadeTvDialog)
        dialog.setContentView(R.layout.dialog_list)

        val tvTitle = dialog.findViewById<TextView>(R.id.tvDialogTitle)
        val tvSub = dialog.findViewById<TextView>(R.id.tvDialogSubtitle)
        val rv = dialog.findViewById<RecyclerView>(R.id.rvDialogList)
        val btnClose = dialog.findViewById<Button>(R.id.btnDialogClose)

        tvTitle.text = context.getString(R.string.card_all_apps)
        tvSub.visibility = View.VISIBLE
        tvSub.text = "Açmak için OK • Ana ekrana sabitlemek veya gizlemek için uzun basın"
        btnClose.setOnClickListener { dialog.dismiss() }

        val apps = TvInputHelper.queryInstalledApps(
            context = context,
            includeHidden = false,
            hiddenSet = prefs.hiddenPackages
        )

        val pm = context.packageManager
        rv.layoutManager = GridLayoutManager(context, 4)
        rv.adapter = object : RecyclerView.Adapter<AppGridHolder>() {
            override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AppGridHolder {
                val v = LayoutInflater.from(parent.context)
                    .inflate(R.layout.item_app_grid, parent, false)
                return AppGridHolder(v)
            }

            override fun getItemCount(): Int = apps.size

            override fun onBindViewHolder(holder: AppGridHolder, position: Int) {
                val app = apps[position]
                holder.tvName.text = app.label
                val icon = runCatching { pm.getApplicationIcon(app.packageName) }.getOrNull()
                holder.ivIcon.setImageDrawable(icon)

                holder.itemView.setOnClickListener {
                    dialog.dismiss()
                    if (TvInputHelper.launchApp(context, app.packageName, app.activityName)) {
                        prefs.saveLastWatched(app.label, "APP", "${app.packageName}/${app.activityName}")
                    }
                }
                holder.itemView.setOnLongClickListener {
                    showAppActionDialog(context, prefs, app) {
                        dialog.dismiss()
                        onAppsChanged()
                        showAllAppsDialog(context, prefs, onAppsChanged)
                    }
                    true
                }
            }
        }
        dialog.show()
        rv.post { rv.getChildAt(0)?.requestFocus() }
    }

    fun showSeriesChannelsDialog(
        context: Context,
        prefs: LauncherPrefs,
        scope: CoroutineScope
    ): Dialog {
        val channels = SeriesChannelsCatalog.channels
        WebViewPrewarmer.prewarmHosts(channels.map { it.url }, scope)

        val dialog = Dialog(context, R.style.SadeTvDialog)
        dialog.setContentView(R.layout.dialog_series_channels)

        val btnClose = dialog.findViewById<Button>(R.id.btnSeriesDialogClose)
        val rv = dialog.findViewById<RecyclerView>(R.id.rvSeriesChannels)

        btnClose.setOnClickListener { dialog.dismiss() }

        rv.layoutManager = GridLayoutManager(context, 3)
        rv.adapter = object : RecyclerView.Adapter<SeriesChannelHolder>() {
            override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SeriesChannelHolder {
                val v = LayoutInflater.from(parent.context)
                    .inflate(R.layout.item_series_channel, parent, false)
                return SeriesChannelHolder(v)
            }

            override fun getItemCount(): Int = channels.size

            override fun onBindViewHolder(holder: SeriesChannelHolder, position: Int) {
                val channel = channels[position]
                holder.ivLogo.setImageResource(channel.logoRes)
                holder.tvName.text = channel.name
                holder.tvSubtitle.text = channel.subtitle
                holder.itemView.setOnClickListener {
                    dialog.dismiss()
                    val title = "${channel.name} Dizileri"
                    prefs.saveLastWatched(title, "WEBVIEW", "$title|${channel.url}")
                    val intent = Intent(context, WebViewActivity::class.java).apply {
                        putExtra(WebViewActivity.EXTRA_URL, channel.url)
                        putExtra(WebViewActivity.EXTRA_TITLE, title)
                        putExtra(WebViewActivity.EXTRA_LOGO_RES, channel.logoRes)
                    }
                    context.startActivity(intent)
                }
            }
        }

        dialog.show()
        rv.post { rv.getChildAt(0)?.requestFocus() }
        return dialog
    }

    fun showSearchDialog(
        context: Context,
        prefs: LauncherPrefs,
        initialQuery: String = "",
        onVoiceSearchRequested: (EditText) -> Unit
    ): Dialog {
        val dialog = Dialog(context, R.style.SadeTvDialog)
        dialog.setContentView(R.layout.dialog_search)

        val btnClose = dialog.findViewById<Button>(R.id.btnCloseSearch)
        val etQuery = dialog.findViewById<EditText>(R.id.etSearchQuery)
        val btnVoice = dialog.findViewById<Button>(R.id.btnVoiceSearch)
        val tvEmpty = dialog.findViewById<TextView>(R.id.tvSearchEmpty)
        val rv = dialog.findViewById<RecyclerView>(R.id.rvSearchResults)

        val allApps = TvInputHelper.queryInstalledApps(
            context = context,
            includeHidden = true,
            hiddenSet = emptySet()
        )
        val pm = context.packageManager
        val filtered = mutableListOf<InstalledAppInfo>()
        filtered.addAll(allApps)

        val adapter = object : RecyclerView.Adapter<DialogRowAdapter.Holder>() {
            override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DialogRowAdapter.Holder {
                val v = LayoutInflater.from(parent.context)
                    .inflate(R.layout.item_dialog_row, parent, false)
                return DialogRowAdapter.Holder(v)
            }

            override fun getItemCount(): Int = filtered.size

            override fun onBindViewHolder(holder: DialogRowAdapter.Holder, position: Int) {
                val app = filtered[position]
                holder.tvTitle.text = app.label
                holder.tvDesc.visibility = View.VISIBLE
                holder.tvDesc.text = app.packageName
                holder.tvValue.visibility = View.VISIBLE
                holder.tvValue.text = if (app.isTvApp) "TV" else "Aç"
                val icon = runCatching { pm.getApplicationIcon(app.packageName) }.getOrNull()
                if (icon != null) {
                    holder.ivIcon.visibility = View.VISIBLE
                    holder.ivIcon.setImageDrawable(icon)
                } else {
                    holder.ivIcon.visibility = View.GONE
                }
                holder.itemView.setOnClickListener {
                    dialog.dismiss()
                    if (TvInputHelper.launchApp(context, app.packageName, app.activityName)) {
                        prefs.saveLastWatched(app.label, "APP", "${app.packageName}/${app.activityName}")
                    } else {
                        Toast.makeText(context, "${app.label} açılamadı", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

        fun applyFilter(q: String) {
            val clean = q.trim().lowercase()
            filtered.clear()
            if (clean.isEmpty()) {
                filtered.addAll(allApps)
            } else {
                filtered.addAll(allApps.filter {
                    it.label.lowercase().contains(clean) || it.packageName.lowercase().contains(clean)
                })
            }
            tvEmpty.visibility = if (filtered.isEmpty()) View.VISIBLE else View.GONE
            adapter.notifyDataSetChanged()
        }

        rv.layoutManager = LinearLayoutManager(context)
        rv.adapter = adapter

        etQuery.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                applyFilter(s?.toString() ?: "")
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        if (initialQuery.isNotBlank()) {
            etQuery.setText(initialQuery)
            etQuery.setSelection(initialQuery.length)
        } else {
            applyFilter("")
        }

        btnClose.setOnClickListener { dialog.dismiss() }
        btnVoice.setOnClickListener { onVoiceSearchRequested(etQuery) }

        dialog.show()
        etQuery.requestFocus()
        return dialog
    }

    fun showDefaultLauncherWizard(
        context: Context,
        prefs: LauncherPrefs,
        onRequestRoleHome: () -> Unit,
        onOpenSystemHome: () -> Unit
    ): Dialog {
        val dialog = Dialog(context, R.style.SadeTvDialog)
        dialog.setContentView(R.layout.dialog_launcher_wizard)

        val btnSet = dialog.findViewById<Button>(R.id.btnWizardSetDefault)
        val btnSystem = dialog.findViewById<Button>(R.id.btnWizardSystemHome)
        val btnLater = dialog.findViewById<Button>(R.id.btnWizardLater)
        val btnNever = dialog.findViewById<Button>(R.id.btnWizardNever)

        btnSet.setOnClickListener {
            dialog.dismiss()
            onRequestRoleHome()
        }
        btnSystem.setOnClickListener {
            dialog.dismiss()
            onOpenSystemHome()
        }
        btnLater.setOnClickListener {
            dialog.dismiss()
        }
        btnNever.setOnClickListener {
            prefs.dismissLauncherWizard = true
            dialog.dismiss()
        }

        dialog.show()
        btnSet.requestFocus()
        return dialog
    }

    private fun showAppActionDialog(
        context: Context,
        prefs: LauncherPrefs,
        app: InstalledAppInfo,
        onUpdated: () -> Unit
    ) {
        val isPinned = prefs.pinnedPackages.contains(app.packageName)
        val rows = listOf(
            DialogRowItem(
                title = if (isPinned) "Ana Ekrandan Kaldır" else "Ana Ekrana Sabitle",
                desc = "Ana ekran satırında hızlı erişim",
                onClick = {
                    val list = prefs.pinnedPackages.toMutableList()
                    if (isPinned) list.remove(app.packageName) else list.add(app.packageName)
                    prefs.pinnedPackages = list
                    Toast.makeText(
                        context,
                        if (isPinned) "${app.label} ana ekrandan kaldırıldı" else "${app.label} ana ekrana eklendi",
                        Toast.LENGTH_SHORT
                    ).show()
                    onUpdated()
                }
            ),
            DialogRowItem(
                title = "Bu Uygulamayı Gizle",
                desc = "Tüm Uygulamalar listesinden gizler (Ayarlardan geri açılabilir)",
                onClick = {
                    val hidden = prefs.hiddenPackages.toMutableSet()
                    hidden.add(app.packageName)
                    prefs.hiddenPackages = hidden
                    val pinned = prefs.pinnedPackages.toMutableList()
                    pinned.remove(app.packageName)
                    prefs.pinnedPackages = pinned
                    Toast.makeText(context, "${app.label} gizlendi", Toast.LENGTH_SHORT).show()
                    onUpdated()
                }
            )
        )
        showSimpleRowDialog(context, app.label, null, rows)
    }

    fun showHiddenAppsManager(
        context: Context,
        prefs: LauncherPrefs,
        onChanged: () -> Unit
    ) {
        val allApps = TvInputHelper.queryInstalledApps(
            context = context,
            includeHidden = true,
            hiddenSet = emptySet()
        )
        val hidden = prefs.hiddenPackages.toMutableSet()
        val rows = allApps.map { app ->
            val isHidden = hidden.contains(app.packageName)
            DialogRowItem(
                title = app.label,
                desc = app.packageName,
                value = if (isHidden) "Gizli" else "Görünür",
                onClick = {
                    if (hidden.contains(app.packageName)) {
                        hidden.remove(app.packageName)
                    } else {
                        hidden.add(app.packageName)
                    }
                    prefs.hiddenPackages = hidden
                    onChanged()
                }
            )
        }
        showSimpleRowDialog(
            context = context,
            title = context.getString(R.string.settings_hidden_apps),
            subtitle = "Gizlemek veya tekrar göstermek için uygulamaya basın",
            rows = rows,
            refreshOnClick = { showHiddenAppsManager(context, prefs, onChanged) }
        )
    }

    fun showTvSourcePicker(
        context: Context,
        prefs: LauncherPrefs,
        onSelected: (TvSourceOption) -> Unit
    ) {
        val sources = TvInputHelper.discoverAllTvSources(context)
        val current = prefs.preferredTvTarget
        val rows = sources.map { src ->
            DialogRowItem(
                title = src.label,
                desc = src.subtitle,
                value = if (src.key == current) "Seçili" else null,
                onClick = {
                    prefs.preferredTvTarget = src.key
                    if (src.key.isBlank()) {
                        prefs.lastWorkingTvTarget = ""
                    } else {
                        prefs.lastWorkingTvTarget = src.key
                    }
                    onSelected(src)
                }
            )
        }
        showSimpleRowDialog(
            context = context,
            title = context.getString(R.string.settings_tv_input),
            subtitle = "Sabit kalacak dahili uydu / TV uygulamasını seçin",
            rows = rows
        )
    }

    fun showYouTubeAppPicker(
        context: Context,
        prefs: LauncherPrefs,
        onSelected: (String) -> Unit
    ) {
        val apps = TvInputHelper.discoverYouTubeApps(context)
        val current = prefs.preferredYouTubePackage
        val rows = mutableListOf<DialogRowItem>()
        rows.add(
            DialogRowItem(
                title = "Otomatik Seç (Önerilen)",
                desc = "Yüklü YouTube TV veya SmartTube uygulamasını açar",
                value = if (current.isBlank()) "Seçili" else null,
                onClick = {
                    prefs.preferredYouTubePackage = ""
                    onSelected("Otomatik")
                }
            )
        )
        apps.forEach { app ->
            rows.add(
                DialogRowItem(
                    title = app.label,
                    desc = app.packageName,
                    value = if (app.packageName == current) "Seçili" else null,
                    onClick = {
                        prefs.preferredYouTubePackage = app.packageName
                        onSelected(app.label)
                    }
                )
            )
        }
        showSimpleRowDialog(
            context = context,
            title = context.getString(R.string.settings_youtube_app),
            subtitle = if (apps.isEmpty()) "Yüklü YouTube uygulaması bulunamadı" else "Karttan açılacak YouTube uygulamasını seçin",
            rows = rows
        )
    }

    fun showSimpleRowDialog(
        context: Context,
        title: String,
        subtitle: String?,
        rows: List<DialogRowItem>,
        refreshOnClick: (() -> Unit)? = null
    ): Dialog {
        val dialog = Dialog(context, R.style.SadeTvDialog)
        dialog.setContentView(R.layout.dialog_list)
        val tvTitle = dialog.findViewById<TextView>(R.id.tvDialogTitle)
        val tvSub = dialog.findViewById<TextView>(R.id.tvDialogSubtitle)
        val rv = dialog.findViewById<RecyclerView>(R.id.rvDialogList)
        val btnClose = dialog.findViewById<Button>(R.id.btnDialogClose)

        tvTitle.text = title
        if (!subtitle.isNullOrBlank()) {
            tvSub.visibility = View.VISIBLE
            tvSub.text = subtitle
        }
        btnClose.setOnClickListener { dialog.dismiss() }

        rv.layoutManager = LinearLayoutManager(context)
        rv.adapter = DialogRowAdapter(rows) {
            dialog.dismiss()
            refreshOnClick?.invoke()
        }
        dialog.show()
        rv.post { rv.getChildAt(0)?.requestFocus() }
        return dialog
    }

    private class AppGridHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivIcon: ImageView = view.findViewById(R.id.ivAppIcon)
        val tvName: TextView = view.findViewById(R.id.tvAppName)
    }

    private class SeriesChannelHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivLogo: ImageView = view.findViewById(R.id.ivChannelLogo)
        val tvName: TextView = view.findViewById(R.id.tvChannelName)
        val tvSubtitle: TextView = view.findViewById(R.id.tvChannelSubtitle)
    }
}

data class DialogRowItem(
    val title: String,
    val desc: String? = null,
    val value: String? = null,
    val iconRes: Int = 0,
    val onClick: () -> Unit
)

class DialogRowAdapter(
    private val rows: List<DialogRowItem>,
    private val afterClick: (() -> Unit)? = null
) : RecyclerView.Adapter<DialogRowAdapter.Holder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val v = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_dialog_row, parent, false)
        return Holder(v)
    }

    override fun getItemCount(): Int = rows.size

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val row = rows[position]
        holder.tvTitle.text = row.title
        if (row.desc.isNullOrBlank()) {
            holder.tvDesc.visibility = View.GONE
        } else {
            holder.tvDesc.visibility = View.VISIBLE
            holder.tvDesc.text = row.desc
        }
        if (row.value.isNullOrBlank()) {
            holder.tvValue.visibility = View.GONE
        } else {
            holder.tvValue.visibility = View.VISIBLE
            holder.tvValue.text = row.value
        }
        if (row.iconRes != 0) {
            holder.ivIcon.visibility = View.VISIBLE
            holder.ivIcon.setImageResource(row.iconRes)
        } else {
            holder.ivIcon.visibility = View.GONE
        }
        holder.itemView.setOnClickListener {
            row.onClick()
            afterClick?.invoke()
        }
    }

    class Holder(view: View) : RecyclerView.ViewHolder(view) {
        val ivIcon: ImageView = view.findViewById(R.id.ivRowIcon)
        val tvTitle: TextView = view.findViewById(R.id.tvRowTitle)
        val tvDesc: TextView = view.findViewById(R.id.tvRowDesc)
        val tvValue: TextView = view.findViewById(R.id.tvRowValue)
    }
}

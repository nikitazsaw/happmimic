package app.rawline.mobile.happmimic

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Space
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import app.rawline.mobile.SagerNet
import app.rawline.mobile.aidl.ISagerNetService
import app.rawline.mobile.aidl.SpeedDisplayData
import app.rawline.mobile.bg.BaseService
import app.rawline.mobile.bg.SagerConnection
import app.rawline.mobile.database.DataStore
import app.rawline.mobile.database.GroupRepo
import app.rawline.mobile.database.ProfileManager
import app.rawline.mobile.database.ProxyGroup
import app.rawline.mobile.database.ProxyEntity
import app.rawline.mobile.database.SagerDatabase
import app.rawline.mobile.ui.MainActivity
import app.rawline.mobile.ui.SubscribeFlows
import app.rawline.mobile.ui.VpnRequestActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.matsuri.nb4a.utils.CoreLog
import java.net.InetAddress
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HappMimicActivity : AppCompatActivity(), SagerConnection.Callback {

    private lateinit var p: HappPalette
    private lateinit var rootView: LinearLayout
    private lateinit var contentHost: FrameLayout
    private lateinit var bottomBar: LinearLayout

    private var tab = "home"
    private var subScreen: String? = null
    private var profileFilter: String? = null
    private var serviceState: BaseService.State = BaseService.State.Idle
    private var summaryProfileName: String? = null
    private var summaryProfileId: Long = 0L
    private var speed: SpeedDisplayData? = null
    private var lastStateMessage: String? = null
    private var serverRows: List<ServerRow> = emptyList()

    private val connection = SagerConnection(SagerConnection.CONNECTION_ID_MAIN_ACTIVITY_FOREGROUND, true)
    private val connect = registerForActivityResult(VpnRequestActivity.StartService()) { denied ->
        if (denied) toast("Доступ к VPN не выдан")
        refresh()
    }

    private fun dp(v: Int) = HappTheme.dp(this, v)
    private fun compact() = HappTheme.compact(this)
    private fun pad(v: Int) = if (compact()) (v * 3) / 4 else v
    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        p = HappTheme.palette(this)
        HappTheme.applyWindow(this, p)
        serviceState = DataStore.serviceState
        rootView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(p.bg)
        }
        contentHost = FrameLayout(this)
        rootView.addView(contentHost, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        bottomBar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        rootView.addView(bottomBar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        setContentView(rootView)
        ViewCompat.setOnApplyWindowInsetsListener(rootView) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(0, bars.top, 0, bars.bottom)
            insets
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (subScreen != null) {
                    subScreen = null
                    refresh()
                } else if (tab != "home") {
                    tab = "home"
                    refresh()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
        connection.connect(this, this)
        refresh()
        loadSummary()
    }

    override fun onResume() {
        super.onResume()
        serviceState = DataStore.serviceState
        loadSummary()
        if (::contentHost.isInitialized) refresh()
    }

    override fun onStart() {
        connection.updateConnectionId(SagerConnection.CONNECTION_ID_MAIN_ACTIVITY_FOREGROUND)
        super.onStart()
    }

    override fun onStop() {
        connection.updateConnectionId(SagerConnection.CONNECTION_ID_MAIN_ACTIVITY_BACKGROUND)
        super.onStop()
    }

    override fun onDestroy() {
        connection.disconnect(this)
        super.onDestroy()
    }

    override fun cbSpeedUpdate(stats: SpeedDisplayData) {
        speed = stats
        if (tab == "home" && ::contentHost.isInitialized) refresh()
    }

    override fun cbSelectorUpdate(id: Long) {
        summaryProfileId = id
        if (::contentHost.isInitialized) refresh()
    }

    override fun stateChanged(state: BaseService.State, profileName: String?, msg: String?) {
        serviceState = state
        lastStateMessage = if (state == BaseService.State.Stopped && !msg.isNullOrBlank()) msg else null
        if (!profileName.isNullOrBlank()) summaryProfileName = profileName
        if (::contentHost.isInitialized) refresh()
    }

    override fun onServiceConnected(service: ISagerNetService) {
        runCatching { serviceState = BaseService.State.values()[service.state] }
        if (::contentHost.isInitialized) refresh()
    }

    override fun onServiceDisconnected() {
        serviceState = BaseService.State.Idle
        if (::contentHost.isInitialized) refresh()
    }

    override fun onBinderDied() {
        connection.disconnect(this)
        connection.connect(this, this)
    }

    private fun loadSummary() {
        val id = DataStore.selectedProxy
        summaryProfileId = id
        lifecycleScope.launch {
            val name = withContext(Dispatchers.IO) {
                runCatching { ProfileManager.getProfile(id)?.outbound?.displayName() }.getOrNull()
            }
            if (name != summaryProfileName) {
                summaryProfileName = name
                if (tab == "home" && ::contentHost.isInitialized) refresh()
            }
        }
    }

    private fun openLegacy(screen: String? = null) {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        intent.putExtra(MainActivity.EXTRA_RETURN_TO_HAPP, true)
        if (screen != null) intent.putExtra(MainActivity.EXTRA_OPEN_SCREEN, screen)
        startActivity(intent)
    }

    private fun refresh() {
        p = HappTheme.palette(this)
        HappTheme.applyWindow(this, p)
        rootView.setBackgroundColor(p.bg)
        buildBottomBar()
        contentHost.removeAllViews()
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(p.bg)
            clipToPadding = false
        }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(pad(16)), dp(pad(14)), dp(pad(16)), dp(pad(20)))
        }
        scroll.addView(column, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        contentHost.addView(scroll, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        when (tab) {
            "home" -> renderHome(column)
            "protocols" -> renderProtocols(column)
            "profiles" -> renderProfiles(column)
            "stats" -> renderStats(column)
            else -> renderMore(column)
        }
    }

    private fun buildBottomBar() {
        bottomBar.removeAllViews()
        bottomBar.setBackgroundColor(p.card)
        bottomBar.setPadding(dp(4), dp(4), dp(4), dp(4))
        val items = listOf("home" to "Главная", "protocols" to "Протоколы", "profiles" to "Профили", "stats" to "Статистика", "more" to "Ещё")
        for ((id, label) in items) {
            val active = tab == id
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(0, dp(7), 0, dp(7))
                isClickable = true
                setOnClickListener {
                    tab = id
                    subScreen = null
                    refresh()
                }
            }
            val dot = View(this).apply {
                background = HappTheme.rounded(this@HappMimicActivity, if (active) p.accent else Color.TRANSPARENT, 6)
            }
            item.addView(dot, LinearLayout.LayoutParams(dp(20), dp(3)).apply { bottomMargin = dp(5) })
            val text = HappTheme.text(this, label, if (compact()) 10.5f else 11.5f, if (active) p.accent else p.muted, active)
            text.gravity = Gravity.CENTER
            item.addView(text)
            bottomBar.addView(item, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
    }

    private fun addHeader(column: LinearLayout, title: String, subtitle: String) {
        column.addView(HappTheme.text(this, title, if (compact()) 22f else 26f, p.text, true))
        val sub = HappTheme.text(this, subtitle, if (compact()) 12f else 13f, p.muted)
        sub.setPadding(0, dp(4), 0, dp(if (compact()) 10 else 14))
        column.addView(sub)
    }

    private fun addCard(column: LinearLayout, topMargin: Int = 10): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(pad(14)), dp(pad(13)), dp(pad(14)), dp(pad(13)))
            background = HappTheme.rounded(this@HappMimicActivity, p.card, 18, p.border, 1)
        }
        column.addView(card, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            this.topMargin = dp(topMargin)
        })
        return card
    }

    private fun actionButton(text: String, primary: Boolean = false, onClick: () -> Unit): Button {
        return Button(this).apply {
            this.text = text
            isAllCaps = false
            textSize = if (compact()) 12.5f else 13.5f
            setTextColor(if (primary) p.onAccent else p.text)
            background = HappTheme.rounded(this@HappMimicActivity, if (primary) p.accent else p.cardAlt, 14, if (primary) null else p.border, 1)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            minHeight = dp(if (compact()) 38 else 44)
            minimumHeight = dp(if (compact()) 38 else 44)
            stateListAnimator = null
            setOnClickListener { onClick() }
        }
    }

    private fun chip(text: String, active: Boolean, onClick: () -> Unit): TextView {
        return HappTheme.text(this, text, if (compact()) 11.5f else 12.5f, if (active) p.onAccent else p.text, active).apply {
            setPadding(dp(12), dp(7), dp(12), dp(7))
            background = HappTheme.rounded(this@HappMimicActivity, if (active) p.accent else p.cardAlt, 14, if (active) null else p.border, 1)
            setOnClickListener { onClick() }
        }
    }

    private fun row(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    // ------------------------------------------------------------------------------------------------ home

    class ServerRow(val group: ProxyGroup, val profile: ProxyEntity)

    private fun renderHome(column: LinearLayout) {
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val brand = HappTheme.text(this, "HappMimic", if (compact()) 20f else 23f, p.text, true)
        top.addView(brand, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        top.addView(topIcon("＋") { showAddMenu() })
        top.addView(topIcon("⚙") { tab = "more"; subScreen = "settings"; refresh() })
        column.addView(top)

        val stateText = when (serviceState) {
            BaseService.State.Connected -> "ПОДКЛЮЧЕН"
            BaseService.State.Connecting -> "ПОДКЛЮЧЕНИЕ…"
            BaseService.State.Stopping -> "ОТКЛЮЧЕНИЕ…"
            BaseService.State.Stopped -> "ОСТАНОВЛЕН"
            else -> "НЕ ПОДКЛЮЧЁН"
        }
        val connected = serviceState.connected
        val stateView = HappTheme.text(this, stateText, if (compact()) 15f else 16.5f, if (connected) p.success else p.muted, true)
        stateView.setPadding(dp(2), dp(if (compact()) 8 else 12), dp(2), 0)
        column.addView(stateView)
        val message = lastStateMessage
        val activeName = when {
            message != null -> "Ошибка: $message"
            summaryProfileName != null -> summaryProfileName!!
            summaryProfileId != 0L -> "Профиль #$summaryProfileId"
            else -> "Профиль не выбран"
        }
        column.addView(HappTheme.text(this, activeName, if (compact()) 11.5f else 12.5f, if (message != null) p.danger else if (connected) p.text else p.muted).apply {
            setPadding(dp(2), dp(2), dp(2), 0)
            maxLines = 3
        })
        if (connected) {
            val s = speed
            val seconds = ((android.os.SystemClock.elapsedRealtime() - DataStore.mobileConnectedAt) / 1000).coerceAtLeast(0)
            val elapsed = String.format(Locale.US, "%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
            val line = if (s != null) "↓ ${speedText(s.rxRateProxy)}   ↑ ${speedText(s.txRateProxy)}   $elapsed" else elapsed
            column.addView(HappTheme.text(this, line, if (compact()) 12f else 13f, p.accent).apply { setPadding(dp(2), dp(2), dp(2), 0) })
        }

        val powerHost = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(0, dp(if (compact()) 8 else 12), 0, dp(4))
        }
        val powerButton = TextView(this).apply {
            text = "⏻"
            textSize = if (compact()) 34f else 40f
            setTextColor(if (serviceState.canStop) p.success else p.text)
            gravity = Gravity.CENTER
            background = HappTheme.rounded(this@HappMimicActivity, p.card, 34, if (serviceState.canStop) p.success else p.border, 2)
            isClickable = true
            setOnClickListener { toggleConnection() }
        }
        powerHost.addView(powerButton, LinearLayout.LayoutParams(dp(if (compact()) 84 else 96), dp(if (compact()) 84 else 96)))
        column.addView(powerHost, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val listTitle = HappTheme.text(this, "Список серверов", if (compact()) 14.5f else 16f, p.text, true)
        listTitle.setPadding(dp(2), dp(if (compact()) 10 else 14), dp(2), dp(4))
        column.addView(listTitle)
        val listHost = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        column.addView(listHost)
        listHost.addView(HappTheme.text(this, "Загрузка серверов…", 13f, p.muted).apply { setPadding(dp(2), dp(8), dp(2), 0) })
        lifecycleScope.launch {
            val rows = runCatching { loadServerRows() }.getOrDefault(emptyList())
            if (tab == "home") renderServerList(listHost, rows)
        }

        val identity = HappTheme.text(this, "HWID: ${hwid()}", if (compact()) 11f else 12f, p.muted)
        identity.setPadding(dp(2), dp(12), dp(2), dp(2))
        identity.ellipsize = android.text.TextUtils.TruncateAt.MIDDLE
        identity.setOnClickListener { SagerNet.trySetPrimaryClip(hwid()); toast("HWID скопирован") }
        column.addView(identity)

        val importRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(10), 0, dp(4)) }
        importRow.addView(actionButton("Из буфера", primary = true) { importClipboard() }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(6) })
        importRow.addView(actionButton("QR-код") { openLegacy(null) }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        column.addView(importRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    private fun topIcon(symbol: String, onClick: () -> Unit): TextView = HappTheme.text(this, symbol, 20f, p.text, false).apply {
        setPadding(dp(12), dp(6), dp(12), dp(6))
        isClickable = true
        setOnClickListener { onClick() }
    }

    private fun speedText(value: Long) = android.text.format.Formatter.formatShortFileSize(this, value) + "/s"

    private fun hwid(): String = runCatching {
        app.rawline.mobile.group.RequestIdentity.applyCustomHwidParams(app.rawline.mobile.group.DeviceDetails.get(), DataStore.subCustomHwidParams).hwid
    }.getOrDefault("")

    private suspend fun loadServerRows(): List<ServerRow> = withContext(Dispatchers.IO) {
        val groups = runCatching { GroupRepo.all() }.getOrDefault(emptyList())
        groups.flatMap { group ->
            val members = runCatching { ProfileManager.members(group.id) }.getOrDefault(emptyList())
            members.map { ServerRow(group, it) }
        }
    }

    private fun renderServerList(host: LinearLayout, rows: List<ServerRow>) {
        host.removeAllViews()
        if (rows.isEmpty()) {
            val empty = addCard(host, 8)
            empty.addView(HappTheme.text(this, "Список серверов пуст", if (compact()) 14f else 15.5f, p.text, true))
            empty.addView(HappTheme.text(this, "Добавьте подписку или профиль: «Из буфера», «QR-код» или «＋» сверху.", if (compact()) 12f else 13f, p.muted).apply { setPadding(0, dp(5), 0, 0) })
            return
        }
        val selected = DataStore.selectedProxy
        var lastGroupId = Long.MIN_VALUE
        for (entry in rows) {
            if (entry.group.id != lastGroupId) {
                lastGroupId = entry.group.id
                val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                header.addView(HappTheme.text(this, entry.group.displayName(), if (compact()) 12f else 13f, p.muted, true), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                if (entry.group.isSubscription) {
                    val info = entry.group.subInfo
                    if (info.valid && info.hasQuota && info.total > 0) {
                        header.addView(HappTheme.text(this, "${formatBytes(info.used)} / ${formatBytes(info.total)}", 11f, p.muted))
                    }
                }
                host.addView(header, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) })
            }
            host.addView(serverCard(entry, entry.profile.id == selected))
        }
    }

    private fun serverCard(entry: ServerRow, isSelected: Boolean): LinearLayout {
        val outbound = runCatching { entry.profile.outbound }.getOrNull()
        val name = outbound?.displayName().orEmpty().ifEmpty { "Профиль #${entry.profile.id}" }
        val type = outbound?.displayType().orEmpty().ifEmpty { outbound?.type.orEmpty() }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(pad(12)), dp(pad(10)), dp(pad(12)), dp(pad(10)))
            background = HappTheme.rounded(this@HappMimicActivity, p.card, 14, if (isSelected) p.accent else p.border, if (isSelected) 2 else 1)
            isClickable = true
            setOnClickListener {
                DataStore.selectedProxy = entry.profile.id
                summaryProfileId = entry.profile.id
                summaryProfileName = name
                HappProtocols.matching(outbound)?.let { HappTheme.setSelectedProtocol(this@HappMimicActivity, it.id) }
                toast(if (serviceState.canStop) "Сервер применится при следующем подключении" else "Выбран: $name")
                refresh()
            }
        }
        val left = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        left.addView(HappTheme.text(this, name, if (compact()) 13f else 14.5f, p.text, true))
        left.addView(HappTheme.text(this, listOf(type, entry.group.displayName()).filter { it.isNotEmpty() }.joinToString(" · "), if (compact()) 10.5f else 11.5f, p.muted).apply { setPadding(0, dp(2), 0, 0) })
        card.addView(left, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        if (isSelected) card.addView(HappTheme.text(this, "●", 14f, p.accent, true))
        card.setOnLongClickListener {
            if (HappProtocols.configurable(outbound)) {
                startActivity(Intent(this, HappProfileConfigActivity::class.java).putExtra(HappProfileConfigActivity.EXTRA_PROFILE_ID, entry.profile.id))
                true
            } else false
        }
        return card
    }

    private fun showAddMenu() {
        val items = arrayOf("Из буфера обмена", "По URL / подписке", "QR-код", "Ручные настройки (все функции)")
        AlertDialog.Builder(this)
            .setTitle("Добавить профиль или подписку")
            .setItems(items) { _, which ->
                when (which) {
                    0 -> importClipboard()
                    1 -> importUrl()
                    else -> openLegacy(null)
                }
            }.show()
    }

    private fun toggleConnection() {
        if (serviceState.canStop) {
            SagerNet.stopService()
        } else {
            try {
                connect.launch(null)
            } catch (_: Exception) {
                VpnRequestActivity.showConsentUnavailable(this)
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ protocols

    private fun renderProtocols(column: LinearLayout) {
        addHeader(column, "Протоколы", "Девять протоколов. Выбрать можно только реально подключённые реализации.")
        val selectedId = HappTheme.selectedProtocol(this)
        val list = HappProtocols.all
        var i = 0
        while (i < list.size) {
            val first = list[i]
            if (first.fullWidth) {
                column.addView(protocolCard(first, selectedId == first.id, true), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dp(8)
                })
                i += 1
            } else {
                val rowView = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                rowView.addView(protocolCard(first, selectedId == first.id, false), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                    rightMargin = dp(5)
                })
                if (i + 1 < list.size) {
                    val second = list[i + 1]
                    rowView.addView(protocolCard(second, selectedId == second.id, false), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                        leftMargin = dp(5)
                    })
                } else {
                    rowView.addView(Space(this), LinearLayout.LayoutParams(0, 1, 1f))
                }
                column.addView(rowView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = dp(8)
                })
                i += 2
            }
        }
        val selected = HappProtocols.byId(selectedId)
        val card = addCard(column, 14)
        card.addView(HappTheme.text(this, "Выбран: ${selected.title}", 14.5f, p.text, true))
        card.addView(HappTheme.text(this, "${selected.transport} — ${selected.description}", if (compact()) 12f else 13f, p.muted).apply {
            setPadding(0, dp(4), 0, dp(10))
        })
        card.addView(actionButton("Открыть профили протокола", primary = true) {
            profileFilter = selected.id
            tab = "profiles"
            subScreen = null
            refresh()
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        column.addView(HappTheme.text(this, "RoVS, Jorey и ToTS отмечены как «в разработке» и станут доступны только после интеграции и проверки реального трафика.", 11.5f, p.muted).apply {
            setPadding(dp(2), dp(10), dp(2), 0)
        })
    }

    private fun protocolCard(protocol: HappProtocol, selected: Boolean, fullWidth: Boolean): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(if (compact()) 10 else 14), dp(if (compact()) 10 else 13), dp(if (compact()) 10 else 14), dp(if (compact()) 10 else 13))
            minimumHeight = dp(if (compact()) 112 else 138)
            background = HappTheme.rounded(this@HappMimicActivity, p.card, 18, if (selected) p.accent else p.border, if (selected) 2 else 1)
            alpha = if (protocol.available) 1f else 0.68f
            isClickable = true
            setOnClickListener {
                if (protocol.available) {
                    HappTheme.setSelectedProtocol(this@HappMimicActivity, protocol.id)
                    toast("Выбран протокол ${protocol.title}")
                    refresh()
                } else {
                    toast("${protocol.title} ещё не интегрирован — статус «в разработке»")
                }
            }
        }
        val top = row()
        val title = HappTheme.text(this, protocol.title, if (compact()) 14.5f else 16f, p.text, true)
        top.addView(title, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        if (selected) {
            top.addView(HappTheme.text(this, "✓", 18f, p.accent, true))
        }
        card.addView(top)
        val transport = HappTheme.text(this, protocol.transport, if (compact()) 10f else 10.5f, if (protocol.available) p.accent else p.muted, true)
        transport.setPadding(0, dp(4), 0, dp(4))
        card.addView(transport)
        card.addView(HappTheme.text(this, protocol.description, if (compact()) 11.5f else 12.5f, p.muted))
        if (!protocol.available) {
            val badge = HappTheme.text(this, protocol.note.uppercase(Locale.ROOT), 9.5f, p.warning, true)
            badge.setPadding(0, dp(7), 0, 0)
            card.addView(badge)
        } else if (fullWidth) {
            val badge = HappTheme.text(this, "ДОСТУПЕН", 9.5f, p.success, true)
            badge.setPadding(0, dp(7), 0, 0)
            card.addView(badge)
        }
        return card
    }

    // ------------------------------------------------------------------------------------------------ profiles

    private fun renderProfiles(column: LinearLayout) {
        addHeader(column, "Профили", "Импорт, подписки и настройки подключений")
        val actions = row()
        actions.addView(actionButton("Из буфера") { importClipboard() }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        actions.addView(Space(this), LinearLayout.LayoutParams(dp(6), 1))
        actions.addView(actionButton("По URL") { importUrl() }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        actions.addView(Space(this), LinearLayout.LayoutParams(dp(6), 1))
        actions.addView(actionButton("Все функции") { openLegacy("profiles") }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        column.addView(actions, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) })

        val chips = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        chips.addView(chip("Все", profileFilter == null) { profileFilter = null; refresh() })
        chips.addView(Space(this), LinearLayout.LayoutParams(dp(8), 1))
        val selectedProtocol = HappProtocols.byId(HappTheme.selectedProtocol(this))
        if (selectedProtocol.available) {
            chips.addView(chip(selectedProtocol.title, profileFilter == selectedProtocol.id) {
                profileFilter = if (profileFilter == selectedProtocol.id) null else selectedProtocol.id
                refresh()
            })
        }
        column.addView(chips, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) })

        val listHost = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        column.addView(listHost, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        listHost.addView(HappTheme.text(this, "Загрузка профилей…", 13f, p.muted).apply { setPadding(0, dp(14), 0, 0) })
        val filter = profileFilter
        lifecycleScope.launch {
            val profiles = withContext(Dispatchers.IO) {
                runCatching { ProfileManager.members(GroupRepo.currentId()) }.getOrDefault(emptyList())
            }
            renderProfileList(listHost, profiles, filter)
        }
    }

    private fun renderProfileList(host: LinearLayout, profiles: List<ProxyEntity>, filter: String?) {
        host.removeAllViews()
        val selected = DataStore.selectedProxy
        val shown = profiles.filter { profile ->
            val outbound = runCatching { profile.outbound }.getOrNull() ?: return@filter filter == null
            filter == null || HappProtocols.matches(filter, outbound)
        }
        if (shown.isEmpty()) {
            val empty = addCard(host, 12)
            empty.addView(HappTheme.text(this, if (profiles.isEmpty()) "Профилей пока нет" else "Нет профилей для выбранного протокола", 15f, p.text, true))
            empty.addView(HappTheme.text(this, "Импортируйте ссылку из буфера или по URL. Подписки, QR и файлы — в разделе «Все функции».", if (compact()) 12f else 13f, p.muted).apply {
                setPadding(0, dp(5), 0, 0)
            })
            return
        }
        for (profile in shown) {
            val outbound = runCatching { profile.outbound }.getOrNull() ?: continue
            val card = addCard(host, 10)
            val top = row()
            val title = HappTheme.text(this, outbound.displayName().ifEmpty { "Профиль #${profile.id}" }, if (compact()) 14.5f else 16f, p.text, true)
            top.addView(title, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            if (profile.id == selected) top.addView(HappTheme.text(this, "АКТИВНЫЙ", 9.5f, p.accent, true))
            card.addView(top)
            val type = outbound.displayType().ifEmpty { outbound.type }
            val addr = outbound.displayAddress()
            card.addView(HappTheme.text(this, listOf(type, addr).filter { it.isNotBlank() }.joinToString(" · "), if (compact()) 11.5f else 12.5f, p.accent).apply {
                setPadding(0, dp(4), 0, dp(8))
            })
            val buttons = row()
            buttons.addView(actionButton("Настроить", primary = true) {
                startActivity(Intent(this, HappProfileConfigActivity::class.java).putExtra(HappProfileConfigActivity.EXTRA_PROFILE_ID, profile.id))
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            buttons.addView(Space(this), LinearLayout.LayoutParams(dp(8), 1))
            buttons.addView(actionButton("Сделать активным") {
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) {
                        runCatching {
                            DataStore.selectedProxy = profile.id
                            DataStore.currentProfile = profile.id
                        }
                    }
                    toast("Активный профиль: ${outbound.displayName().ifEmpty { "#${profile.id}" }}")
                    loadSummary()
                    refresh()
                }
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            card.addView(buttons)
        }
    }

    private fun importClipboard() {
        val manager = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val text = manager?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString()?.trim().orEmpty()
        if (text.isEmpty()) {
            toast("Буфер обмена пуст")
            return
        }
        SubscribeFlows.importText(this, text)
    }

    private fun importUrl() {
        val input = EditText(this).apply {
            hint = "https://… или ссылка профиля"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            setTextColor(p.text)
            setHintTextColor(p.muted)
        }
        AlertDialog.Builder(this)
            .setTitle("Импорт по URL")
            .setMessage("Введите ссылку на подписку или профиль. Поддерживаются форматы HappMimic и исходных протоколов.")
            .setView(input)
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Импортировать") { _, _ ->
                val url = input.text?.toString()?.trim().orEmpty()
                if (url.isEmpty()) toast("Пустая ссылка") else SubscribeFlows.importText(this, url)
            }
            .show()
    }

    // ------------------------------------------------------------------------------------------------ stats

    private fun formatBytes(bytes: Long): String {
        if (bytes < 1024) return "$bytes Б"
        val units = arrayOf("КБ", "МБ", "ГБ", "ТБ")
        var value = bytes.toDouble() / 1024.0
        var index = 0
        while (value >= 1024.0 && index < units.lastIndex) {
            value /= 1024.0
            index++
        }
        return String.format(Locale.US, "%.2f %s", value, units[index])
    }

    private fun renderStats(column: LinearLayout) {
        addHeader(column, "Статистика", "Реальные счётчики трафика профилей")
        val host = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        column.addView(host)
        host.addView(HappTheme.text(this, "Загрузка статистики…", 13f, p.muted).apply { setPadding(0, dp(12), 0, 0) })
        lifecycleScope.launch {
            val profiles = withContext(Dispatchers.IO) {
                runCatching { ProfileManager.members(GroupRepo.currentId()) }.getOrDefault(emptyList())
            }
            host.removeAllViews()
            val rx = profiles.sumOf { it.rx }
            val tx = profiles.sumOf { it.tx }
            val grid = LinearLayout(this@HappMimicActivity).apply { orientation = LinearLayout.HORIZONTAL }
            grid.addView(statBox("Скачано", formatBytes(rx), p.success), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(5) })
            grid.addView(statBox("Отдано", formatBytes(tx), p.accent), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(5) })
            host.addView(grid, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) })
            val grid2 = LinearLayout(this@HappMimicActivity).apply { orientation = LinearLayout.HORIZONTAL }
            grid2.addView(statBox("Всего", formatBytes(rx + tx), p.text), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(5) })
            grid2.addView(statBox("Профилей", profiles.size.toString(), p.text), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(5) })
            host.addView(grid2, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) })

            val active = profiles.firstOrNull { it.id == DataStore.selectedProxy }
            val activeCard = addCard(host, 10)
            activeCard.addView(HappTheme.text(this@HappMimicActivity, "Активный профиль", 14.5f, p.text, true))
            if (active != null) {
                val name = runCatching { active.outbound.displayName() }.getOrDefault("#${active.id}")
                activeCard.addView(HappTheme.text(this@HappMimicActivity, name, 13.5f, p.accent).apply { setPadding(0, dp(5), 0, 2) })
                activeCard.addView(HappTheme.text(this@HappMimicActivity, "↓ ${formatBytes(active.rx)}   ↑ ${formatBytes(active.tx)}", 13f, p.muted))
            } else {
                activeCard.addView(HappTheme.text(this@HappMimicActivity, "Не выбран. Выберите профиль на вкладке «Профили».", 13f, p.muted).apply { setPadding(0, dp(5), 0, 0) })
            }
            val note = addCard(host, 10)
            note.addView(HappTheme.text(this@HappMimicActivity, "Счётчики обновляются ядром при прохождении трафика. Демонстрационные значения не используются.", if (compact()) 12f else 13f, p.muted))
            note.addView(actionButton("Открыть графики и трафик") { openLegacy("stats") }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) })
        }
    }

    private fun statBox(label: String, value: String, valueColor: Int): LinearLayout {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(11), dp(12), dp(11))
            background = HappTheme.rounded(this@HappMimicActivity, p.card, 16, p.border, 1)
        }
        box.addView(HappTheme.text(this, label, 11.5f, p.muted))
        box.addView(HappTheme.text(this, value, if (compact()) 18f else 20f, valueColor, true).apply { setPadding(0, dp(4), 0, 0) })
        return box
    }

    // ------------------------------------------------------------------------------------------------ more

    private fun renderMore(column: LinearLayout) {
        when (subScreen) {
            "diagnostics" -> renderDiagnostics(column)
            "logs" -> renderLogs(column)
            "settings" -> renderSettings(column)
            "about" -> renderAbout(column)
            else -> {
                addHeader(column, "Ещё", "Диагностика, журналы, настройки и расширенные функции")
                moreItem(column, "Диагностика", "Сеть, DNS, проверка разрешения имён") { subScreen = "diagnostics"; refresh() }
                moreItem(column, "Журналы", "Последние записи ядра и подключений") { subScreen = "logs"; refresh() }
                moreItem(column, "Настройки", "Темы, компактный режим, аккаунты TURN") { subScreen = "settings"; refresh() }
                moreItem(column, "Аккаунты TURN", "VK, MAX и VK Teams для MRTT и relay-профилей") { openLegacy("account_lab") }
                moreItem(column, "Подписки и профили", "QR, файлы, ручное создание, резервные копии") { openLegacy("profiles") }
                moreItem(column, "Маршрутизация и ядро", "Расширенные настройки VPN, DNS и правил") { openLegacy("settings") }
                moreItem(column, "О HappMimic", "Версия, лицензия и атрибуция") { subScreen = "about"; refresh() }
            }
        }
    }

    private fun moreItem(column: LinearLayout, title: String, subtitle: String, onClick: () -> Unit) {
        val card = addCard(column, 9)
        card.setClickable(true)
        card.setOnClickListener { onClick() }
        val top = row()
        top.addView(HappTheme.text(this, title, if (compact()) 14.5f else 16f, p.text, true), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        top.addView(HappTheme.text(this, "›", 22f, p.muted))
        card.addView(top)
        card.addView(HappTheme.text(this, subtitle, if (compact()) 11.5f else 12.5f, p.muted).apply { setPadding(0, dp(3), 0, 0) })
    }

    private fun subHeader(column: LinearLayout, title: String) {
        val back = HappTheme.text(this, "← Назад", 13f, p.accent, true).apply {
            setPadding(0, dp(4), 0, dp(10))
            setOnClickListener { subScreen = null; refresh() }
        }
        column.addView(back)
        column.addView(HappTheme.text(this, title, if (compact()) 22f else 25f, p.text, true))
        column.addView(Space(this), LinearLayout.LayoutParams(1, dp(10)))
    }

    private fun renderDiagnostics(column: LinearLayout) {
        subHeader(column, "Диагностика")
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val network = cm?.activeNetwork
        val caps = if (network != null) cm?.getNetworkCapabilities(network) else null
        val props = if (network != null) cm?.getLinkProperties(network) else null
        val netType = when {
            caps == null -> "нет активной сети"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Мобильная сеть"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "другая"
        }
        val card = addCard(column, 0)
        card.addView(HappTheme.text(this, "Текущая сеть", 14.5f, p.text, true))
        val dns = props?.dnsServers?.joinToString(", ") { it.hostAddress ?: it.toString() }.orEmpty().ifEmpty { "не определены" }
        card.addView(HappTheme.text(this, "Тип: $netType\nИнтерфейс: ${props?.interfaceName ?: "—"}\nDNS: $dns\nМаршрутов: ${props?.routes?.size ?: 0}\nVPN-сервис: ${serviceState.name}", if (compact()) 12f else 13f, p.muted).apply {
            setPadding(0, dp(6), 0, dp(10))
        })
        card.addView(actionButton("Обновить") { refresh() }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val dnsCard = addCard(column)
        dnsCard.addView(HappTheme.text(this, "Проверка DNS", 14.5f, p.text, true))
        val input = EditText(this).apply {
            setText("ya.ru")
            hint = "домен"
            setTextColor(p.text)
            setHintTextColor(p.muted)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        }
        dnsCard.addView(input, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) })
        val result = HappTheme.text(this, "Тест ещё не выполнялся.", if (compact()) 12f else 13f, p.muted)
        result.setPadding(0, dp(8), 0, dp(8))
        dnsCard.addView(result)
        dnsCard.addView(actionButton("Проверить DNS", primary = true) {
            val host = input.text?.toString()?.trim().orEmpty()
            if (host.isEmpty()) {
                result.text = "Введите домен."
                return@actionButton
            }
            result.text = "Проверка $host…"
            result.setTextColor(p.muted)
            lifecycleScope.launch {
                val started = System.nanoTime()
                val answer = withContext(Dispatchers.IO) {
                    runCatching { InetAddress.getAllByName(host).joinToString(", ") { it.hostAddress ?: it.toString() } }
                }
                val ms = (System.nanoTime() - started) / 1_000_000
                runCatching { result.text = answer.fold({ "Успех за $ms мс: $it" }, { "Ошибка: ${it.message ?: it.javaClass.simpleName}" }) }
                result.setTextColor(if (answer.isSuccess) p.success else p.danger)
            }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        column.addView(HappTheme.text(this, "Проверка разрешения имени выполняется через текущую сеть устройства. Отсутствие ошибки не гарантирует отсутствие утечек DNS.", 11.5f, p.muted).apply {
            setPadding(dp(2), dp(10), dp(2), 0)
        })
        column.addView(actionButton("Расширенная диагностика ядра") { openLegacy("diagnostics") }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) })
    }

    private fun renderLogs(column: LinearLayout) {
        subHeader(column, "Журналы")
        val textView = HappTheme.text(this, "Загрузка журнала…", 11.5f, p.muted).apply {
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
            setPadding(dp(2), dp(8), dp(2), dp(8))
        }
        val card = addCard(column, 0)
        card.addView(textView)
        val buttons = row()
        buttons.addView(actionButton("Обновить") {
            lifecycleScope.launch { loadLogs(textView) }
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        buttons.addView(Space(this), LinearLayout.LayoutParams(dp(8), 1))
        buttons.addView(actionButton("Полный журнал", primary = true) { openLegacy("logs") }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        column.addView(buttons, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) })
        lifecycleScope.launch { loadLogs(textView) }
    }

    private suspend fun loadLogs(textView: TextView) {
        val text = withContext(Dispatchers.IO) {
            runCatching {
                val file = CoreLog.file
                if (!file.exists()) "Журнал пока пуст." else {
                    val lines = file.readLines().takeLast(160)
                    lines.joinToString("\n").ifBlank { "Журнал пока пуст." }
                }
            }.getOrElse { "Не удалось прочитать журнал: ${it.message}" }
        }
        runCatching { textView.text = text }
    }

    private fun renderSettings(column: LinearLayout) {
        subHeader(column, "Настройки")
        val themeCard = addCard(column, 0)
        themeCard.addView(HappTheme.text(this, "Тема оформления", 14.5f, p.text, true))
        val current = HappTheme.themeKey(this)
        val options = listOf(
            "midnight" to "Midnight Green",
            "amoled" to "AMOLED Black",
            "dark" to "Dark",
            "light" to "Light",
            "system" to "System Default",
        )
        for ((key, label) in options) {
            val rowView = row()
            rowView.setPadding(0, dp(9), 0, dp(9))
            rowView.isClickable = true
            rowView.setOnClickListener {
                HappTheme.setTheme(this, key)
                recreate()
            }
            val dot = View(this).apply {
                background = HappTheme.rounded(this@HappMimicActivity, if (current == key) p.accent else p.border, 9, if (current == key) null else p.muted, 1)
            }
            rowView.addView(dot, LinearLayout.LayoutParams(dp(14), dp(14)).apply { rightMargin = dp(10) })
            rowView.addView(HappTheme.text(this, label, 13.5f, if (current == key) p.accent else p.text, current == key), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            if (current == key) rowView.addView(HappTheme.text(this, "✓", 16f, p.accent, true))
            themeCard.addView(rowView)
        }

        val compactCard = addCard(column)
        val compactRow = row()
        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(HappTheme.text(this, "Компактный режим", 14.5f, p.text, true))
        texts.addView(HappTheme.text(this, "Меньше отступов, плотнее карточки. Не разрывает VPN.", 11.5f, p.muted))
        compactRow.addView(texts, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val sw = Switch(this).apply {
            isChecked = HappTheme.compact(this@HappMimicActivity)
            setOnCheckedChangeListener { _, checked ->
                HappTheme.setCompact(this@HappMimicActivity, checked)
                refresh()
            }
        }
        compactRow.addView(sw)
        compactCard.addView(compactRow)

        val accountsCard = addCard(column)
        accountsCard.addView(HappTheme.text(this, "TURN и аккаунты", 14.5f, p.text, true))
        accountsCard.addView(HappTheme.text(this, "Добавление аккаунтов VK, MAX и VK Teams для MRTT и relay-протоколов.", 12f, p.muted).apply { setPadding(0, dp(4), 0, dp(10)) })
        accountsCard.addView(actionButton("Аккаунты TURN", primary = true) { openLegacy("account_lab") }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val legacyCard = addCard(column)
        legacyCard.addView(HappTheme.text(this, "Расширенные функции", 14.5f, p.text, true))
        legacyCard.addView(HappTheme.text(this, "Маршрутизация, подписки, импорт/экспорт, резервные копии, развёртывание серверов, виджеты и полный журнал.", 12f, p.muted).apply { setPadding(0, dp(4), 0, dp(10)) })
        legacyCard.addView(actionButton("Открыть все функции") { openLegacy(null) }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    private fun renderAbout(column: LinearLayout) {
        subHeader(column, "О HappMimic")
        val card = addCard(column, 0)
        card.addView(HappTheme.text(this, "HappMimic ${app.rawline.mobile.BuildConfig.VERSION_NAME}", 18f, p.text, true))
        card.addView(HappTheme.text(this, "Форк Happ. Самостоятельный Android VPN-клиент с ребрендингом и поддержкой девяти протоколов.", 13f, p.muted).apply { setPadding(0, dp(6), 0, dp(8)) })
        card.addView(HappTheme.text(this, "Лицензия GPL-3.0. Лицензии и уведомления сторонних компонентов сохранены в приложении и репозитории. Исходный код: github.com/nikitazsaw/happmimic", 12.5f, p.muted))
    }
}

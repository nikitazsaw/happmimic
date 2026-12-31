package app.rawline.mobile.happmimic

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams
import android.widget.Button
import android.widget.FrameLayout
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Space
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.PopupMenu
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import app.rawline.mobile.database.DataStore
import app.rawline.mobile.database.ProfileManager
import app.rawline.mobile.database.ProxyEntity
import app.rawline.mobile.outbound.Outbound
import app.rawline.mobile.outbound.types.Csqtt
import app.rawline.mobile.outbound.types.DnsTunnel
import app.rawline.mobile.outbound.types.Mrtt
import app.rawline.mobile.outbound.types.Qwdtt
import app.rawline.mobile.outbound.types.WdttPlus
import app.rawline.mobile.ui.MainActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class HappProfileConfigActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_PROFILE_ID = "profile_id"
    }

    private lateinit var p: HappPalette
    private var profileId = 0L
    private var profile: ProxyEntity? = null
    private var outbound: Outbound? = null
    private lateinit var formHost: LinearLayout

    private var selectedMode = "wg"
    private var selectedProvider = "teams"
    private var rawPortEt: EditText? = null
    private var wgPortEt: EditText? = null
    private var localPortEt: EditText? = null
    private var passwordEt: EditText? = null
    private var workersEt: EditText? = null
    private var sniEt: EditText? = null
    private var teamsSwitch: Switch? = null
    private var tcpSwitch: Switch? = null
    private var masqueSwitch: Switch? = null

    private fun dp(v: Int) = HappTheme.dp(this, v)
    private fun compact() = HappTheme.compact(this)
    private fun pad(v: Int) = if (compact()) (v * 3) / 4 else v
    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        p = HappTheme.palette(this)
        HappTheme.applyWindow(this, p)
        profileId = intent.getLongExtra(EXTRA_PROFILE_ID, 0L)
        lifecycleScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching { ProfileManager.getProfile(profileId) }.getOrNull()
            }
            if (loaded == null) {
                toast("Профиль не найден")
                finish()
                return@launch
            }
            profile = loaded
            outbound = loaded.outbound
            setContentView(buildRoot())
            buildForm()
        }
    }

    private fun buildRoot(): LinearLayout {
        val bg = if (p.light) p.bg else Color.parseColor("#030604")
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(10), dp(10), dp(8))
        }
        val close = HappTheme.text(this, "✕", 20f, p.text, true).apply {
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setOnClickListener { finish() }
        }
        top.addView(close)
        val title = HappTheme.text(this, "Конфигурация профиля", if (compact()) 16f else 18f, p.text, true)
        title.setPadding(dp(4), 0, 0, 0)
        top.addView(title, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val menu = HappTheme.text(this, "⋮", 24f, p.text, true).apply {
            setPadding(dp(14), dp(4), dp(14), dp(8))
            setOnClickListener { showMenu(it) }
        }
        top.addView(menu)
        root.addView(top)
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(bg)
        }
        formHost = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(pad(16)), dp(4), dp(pad(16)), dp(pad(24)))
        }
        scroll.addView(formHost, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(0, bars.top, 0, bars.bottom)
            insets
        }
        return root
    }

    private fun showMenu(anchor: android.view.View) {
        val popup = PopupMenu(this, anchor)
        popup.menu.add("Сохранить")
        popup.menu.add("Сбросить изменения")
        popup.menu.add("Сделать активным")
        popup.menu.add("Удалить профиль")
        popup.setOnMenuItemClickListener { item ->
            when (item.title.toString()) {
                "Сохранить" -> save()
                "Сбросить изменения" -> reloadProfile()
                "Сделать активным" -> makeActive()
                "Удалить профиль" -> confirmDelete()
            }
            true
        }
        popup.show()
    }

    private fun reloadProfile() {
        lifecycleScope.launch {
            val loaded = withContext(Dispatchers.IO) { runCatching { ProfileManager.getProfile(profileId) }.getOrNull() }
            if (loaded != null) {
                profile = loaded
                outbound = loaded.outbound
                buildForm()
                toast("Изменения сброшены")
            }
        }
    }

    private fun makeActive() {
        val id = profileId
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    DataStore.selectedProxy = id
                    DataStore.currentProfile = id
                }
            }
            toast("Профиль выбран активным")
        }
    }

    private fun confirmDelete() {
        val current = profile ?: return
        AlertDialog.Builder(this)
            .setTitle("Удалить профиль?")
            .setMessage("Профиль «${current.name ?: "#$profileId"}» будет удалён без возможности восстановления.")
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Удалить") { _, _ ->
                lifecycleScope.launch {
                    val ok = withContext(Dispatchers.IO) {
                        runCatching { ProfileManager.deleteProfile(current.groupId, current.id) }.isSuccess
                    }
                    if (ok) {
                        toast("Профиль удалён")
                        finish()
                    } else {
                        toast("Не удалось удалить профиль")
                    }
                }
            }
            .show()
    }

    private fun card(): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(pad(14)), dp(pad(12)), dp(pad(14)), dp(pad(12)))
            background = HappTheme.rounded(this@HappProfileConfigActivity, p.card, 18, p.border, 1)
        }
        formHost.addView(card, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(10)
        })
        return card
    }

    private fun inputCard(label: String, value: String, hint: String, number: Boolean = false, password: Boolean = false, enabled: Boolean = true, helper: String? = null): EditText {
        val card = card()
        card.addView(HappTheme.text(this, label, 13.5f, p.text, true))
        if (helper != null) {
            card.addView(HappTheme.text(this, helper, 11.5f, p.muted).apply { setPadding(0, dp(2), 0, 0) })
        }
        val et = EditText(this).apply {
            setText(value)
            this.hint = hint
            textSize = if (compact()) 13f else 14f
            setTextColor(if (enabled) p.text else p.muted)
            setHintTextColor(p.muted)
            inputType = when {
                password -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                number -> InputType.TYPE_CLASS_NUMBER
                else -> InputType.TYPE_CLASS_TEXT
            }
            isEnabled = enabled
            alpha = if (enabled) 1f else 0.45f
            background = HappTheme.rounded(this@HappProfileConfigActivity, p.cardAlt, 12, p.border, 1)
            setPadding(dp(11), dp(9), dp(11), dp(9))
        }
        card.addView(et, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) })
        if (password) {
            val show = HappTheme.text(this, "Показать пароль", 11.5f, p.accent, true).apply {
                setPadding(0, dp(7), 0, 0)
                setOnClickListener {
                    val visible = et.inputType == (InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)
                    et.inputType = if (visible) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                    else InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                    et.setSelection(et.text.length)
                    text = if (visible) "Показать пароль" else "Скрыть пароль"
                }
            }
            card.addView(show)
        }
        return et
    }

    private fun switchCard(label: String, subtitle: String, checked: Boolean): Switch {
        val card = card()
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(HappTheme.text(this, label, 13.5f, p.text, true))
        texts.addView(HappTheme.text(this, subtitle, 11.5f, p.muted).apply { setPadding(0, dp(3), 0, 0) })
        row.addView(texts, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val sw = Switch(this).apply { isChecked = checked }
        row.addView(sw)
        card.addView(row)
        return sw
    }

    private fun chipRow(labels: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        for ((index, pair) in labels.withIndex()) {
            val (value, text) = pair
            val active = value == selected
            val chip = HappTheme.text(this, text, if (compact()) 11.5f else 12.5f, if (active) p.onAccent else p.text, active).apply {
                setPadding(dp(12), dp(7), dp(12), dp(7))
                background = HappTheme.rounded(this@HappProfileConfigActivity, if (active) p.accent else p.cardAlt, 14, if (active) null else p.border, 1)
                setOnClickListener { onSelect(value) }
            }
            row.addView(chip)
            if (index < labels.lastIndex) row.addView(Space(this), LinearLayout.LayoutParams(dp(8), 1))
        }
        return row
    }

    private fun selectableChips(labels: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val chips = mutableListOf<Pair<String, TextView>>()
        fun paint(sel: String) {
            for ((value, tv) in chips) {
                val active = value == sel
                tv.setTextColor(if (active) p.onAccent else p.text)
                tv.background = HappTheme.rounded(this@HappProfileConfigActivity, if (active) p.accent else p.cardAlt, 14, if (active) null else p.border, 1)
                tv.typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, if (active) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
            }
        }
        for ((index, pair) in labels.withIndex()) {
            val (value, text) = pair
            val chip = HappTheme.text(this, text, if (compact()) 11.5f else 12.5f, p.text).apply {
                setPadding(dp(12), dp(7), dp(12), dp(7))
                setOnClickListener {
                    paint(value)
                    onSelect(value)
                }
            }
            chips += value to chip
            row.addView(chip)
            if (index < labels.lastIndex) row.addView(Space(this), LinearLayout.LayoutParams(dp(8), 1))
        }
        paint(selected)
        return row
    }

    private fun openLegacy(screen: String?) {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        if (screen != null) intent.putExtra(MainActivity.EXTRA_OPEN_SCREEN, screen)
        startActivity(intent)
    }

    private fun buildForm() {
        formHost.removeAllViews()
        rawPortEt = null; wgPortEt = null; localPortEt = null; passwordEt = null; workersEt = null; sniEt = null
        teamsSwitch = null; tcpSwitch = null; masqueSwitch = null
        val currentProfile = profile ?: return
        val o = outbound ?: return
        val q = o as? Qwdtt
        val wp = o as? WdttPlus
        val cs = o as? Csqtt
        val mr = o as? Mrtt
        val isPlainQwdtt = q != null && cs == null && mr == null && wp == null && o.type == "qwdtt"
        val isSoar = o is DnsTunnel && o.type == "soar"

        formHost.addView(HappTheme.text(this, o.displayName().ifEmpty { currentProfile.name ?: "Профиль #$profileId" }, if (compact()) 19f else 22f, p.text, true))
        formHost.addView(HappTheme.text(this, o.displayType().ifEmpty { o.type }, 12.5f, p.accent).apply { setPadding(0, dp(4), 0, 0) })

        if (q == null) {
            val info = card()
            info.addView(HappTheme.text(this, "Базовые параметры недоступны", 14.5f, p.text, true))
            val reason = if (isSoar) "Протокол Soar использует собственные поля DNS-туннеля (домен, ключ, резолверы); они задаются в расширенном редакторе профиля."
            else "Для протокола ${o.type} поля WG/RAW/TURN этого экрана не используются ядром."
            info.addView(HappTheme.text(this, reason, 12.5f, p.muted).apply { setPadding(0, dp(5), 0, dp(10)) })
            val btn = Button(this).apply {
                text = "Открыть расширенный редактор"
                isAllCaps = false
                setTextColor(p.onAccent)
                background = HappTheme.rounded(this@HappProfileConfigActivity, p.accent, 14)
                setOnClickListener { openLegacy("profiles") }
            }
            info.addView(btn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            return
        }

        selectedMode = q.mode
        selectedProvider = mr?.provider ?: if (q.preferMax) "max" else if (q.preferTeams) "teams" else "vk"

        val supportsMode = isPlainQwdtt || wp != null
        if (supportsMode) {
            // 1. Mode WG / Raw
            val modeCard = card()
            modeCard.addView(HappTheme.text(this, "Режим", 13.5f, p.text, true))
            modeCard.addView(HappTheme.text(this, "WG или Raw. В режиме WG порт RAW неактивен.", 11.5f, p.muted).apply { setPadding(0, dp(3), 0, dp(8)) })
            modeCard.addView(selectableChips(listOf("wg" to "WG", "raw" to "Raw"), selectedMode) { value ->
                selectedMode = value
                rawPortEt?.let { et ->
                    val enabled = value == "raw"
                    et.isEnabled = enabled
                    et.alpha = if (enabled) 1f else 0.45f
                    et.setTextColor(if (enabled) p.text else p.muted)
                }
            })

            // 2. RAW port (disabled in WG)
            rawPortEt = inputCard(
                "Порт RAW", q.rawPort.toString(), "56003", number = true,
                enabled = selectedMode == "raw",
                helper = if (selectedMode == "wg") "Неактивен в режиме WG" else "Порт RAW-туннеля (по умолчанию 56003)",
            )

            // 3. WG port
            val wgValue = wp?.wgPort ?: q.serverPort
            wgPortEt = inputCard("Порт WG", wgValue.toString(), "56004", number = true, helper = "Порт WG/DTLS (по умолчанию 56004)")
        }

        // 4. Local port
        if (wp != null || mr != null) {
            val localValue = wp?.localPort ?: mr?.clientPort ?: 9000
            localPortEt = inputCard("Локальный порт", localValue.toString(), "9000", number = true, helper = "Локальный порт клиента (по умолчанию 9000)")
        }

        // 5. Password
        passwordEt = inputCard("Пароль", q.password, "Пароль подключения", password = true, helper = "Скрыт точками. Не попадает в журналы и экспорт без подтверждения.")

        // 6-7. TURN source + add account
        if (mr != null) {
            val sourceCard = card()
            sourceCard.addView(HappTheme.text(this, "Источник TURN", 13.5f, p.text, true))
            sourceCard.addView(HappTheme.text(this, "VK, MAX или VK Teams без аккаунта. Без привязки профиль работает от аккаунта VK.", 11.5f, p.muted).apply { setPadding(0, dp(3), 0, dp(8)) })
            sourceCard.addView(selectableChips(listOf("vk" to "VK", "max" to "MAX", "teams" to "VK Teams"), selectedProvider) { value ->
                selectedProvider = value
            })
        } else {
            teamsSwitch = switchCard("Источник TURN", "VK Teams без аккаунта (вместо аккаунта VK).", q.preferTeams)
        }
        val accountCard = card()
        accountCard.addView(HappTheme.text(this, "TURN-аккаунт", 13.5f, p.text, true))
        accountCard.addView(HappTheme.text(this, "Свой аккаунт VK или MAX можно привязать в разделе «Аккаунты TURN» и выбрать источником для профиля.", 11.5f, p.muted).apply { setPadding(0, dp(3), 0, dp(9)) })
        val addAccount = Button(this).apply {
            text = "Добавить TURN аккаунт"
            isAllCaps = false
            setTextColor(p.text)
            background = HappTheme.rounded(this@HappProfileConfigActivity, p.cardAlt, 14, p.border, 1)
            setOnClickListener { openLegacy("account_lab") }
        }
        accountCard.addView(addAccount, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        // 8. Workers
        val workerHelper = when {
            cs != null -> "5–100 (5 или кратно 10). По умолчанию 36."
            wp != null -> "9–108, кратно 9. По умолчанию 36."
            mr != null -> "1–100. По умолчанию 36."
            else -> "9–162, кратно 9. По умолчанию 36."
        }
        workersEt = inputCard("Воркеры", q.workers.toString(), "36", number = true, helper = workerHelper)

        // 9-10. TCP/TLS
        val tcpChecked = when {
            wp != null -> wp.tcpOnly
            cs != null -> cs.turnTransport == "tcp_tls"
            mr != null -> mr.turnTransport == "tcp"
            else -> q.turnTcp
        }
        tcpSwitch = switchCard("TCP/TLS", "Отключить внешний UDP и использовать TCP/TLS", tcpChecked)

        // 11. External SNI
        if (wp != null) {
            sniEt = inputCard("Внешний SNI", wp.turnSni, "ya.ru", helper = "SNI для внешнего TURN (по умолчанию ya.ru)")
        }

        // 12-13. MASQUE fallback
        if (wp != null) {
            masqueSwitch = switchCard("Резерв MASQUE", "Резерв через Cloudflare", wp.rtMasque)
        }

        val unsupported = mutableListOf<String>()
        if (!supportsMode) { unsupported += "Режим WG/Raw"; unsupported += "Порт RAW"; unsupported += "Порт WG" }
        if (wp == null && mr == null) unsupported += "Локальный порт"
        if (wp == null) { unsupported += "Внешний SNI"; unsupported += "Резерв MASQUE" }
        val hintCard = card()
        if (unsupported.isNotEmpty()) {
            hintCard.addView(HappTheme.text(this, "Недоступно для ${o.displayType().ifEmpty { o.type }}", 12.5f, p.warning, true))
            hintCard.addView(HappTheme.text(this, unsupported.distinct().joinToString(", ") + ". Эти параметры не используются ядром выбранного протокола и скрыты, чтобы не создавать фиктивных переключателей.", 11.5f, p.muted).apply { setPadding(0, dp(4), 0, 0) })
        } else {
            hintCard.addView(HappTheme.text(this, "Все параметры выше применяются к выбранному профилю и сохраняются отдельно для него.", 11.5f, p.muted))
        }

        val save = Button(this).apply {
            text = "Сохранить настройки"
            isAllCaps = false
            textSize = 14f
            setTextColor(p.onAccent)
            background = HappTheme.rounded(this@HappProfileConfigActivity, p.accent, 16)
            setOnClickListener { save() }
        }
        formHost.addView(save, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(50)).apply { topMargin = dp(14) })
    }

    private fun parsePort(et: EditText?, label: String): Int? {
        val value = et?.text?.toString()?.trim()?.toIntOrNull()
        if (value == null || value !in 1..65535) {
            toast("$label: укажите порт 1–65535")
            return null
        }
        return value
    }

    private fun save() {
        val currentProfile = profile ?: return
        val o = outbound ?: return
        val q = o as? Qwdtt
        if (q == null) {
            toast("Для этого протокола нет полей базовой конфигурации")
            return
        }
        val wp = o as? WdttPlus
        val cs = o as? Csqtt
        val mr = o as? Mrtt
        val isPlainQwdtt = cs == null && mr == null && wp == null && o.type == "qwdtt"

        val password = passwordEt?.text?.toString().orEmpty()
        if (password.isEmpty()) {
            toast("Пароль не может быть пустым")
            return
        }

        val supportsMode = isPlainQwdtt || wp != null
        val rawPort = if (supportsMode) (if (selectedMode == "raw") parsePort(rawPortEt, "Порт RAW") ?: return else q.rawPort) else q.rawPort
        val wgPort = if (supportsMode) parsePort(wgPortEt, "Порт WG") ?: return else q.serverPort
        val localPort = if (wp != null || mr != null) parsePort(localPortEt, "Локальный порт") ?: return else null
        val workers = workersEt?.text?.toString()?.trim()?.toIntOrNull()
        if (workers == null) {
            toast("Воркеры: введите число")
            return
        }
        val workersOk = when {
            cs != null -> workers in 5..100 && (workers == 5 || workers % 10 == 0)
            wp != null -> workers in 9..108 && workers % 9 == 0
            mr != null -> workers in 1..100
            else -> workers in 9..162 && workers % 9 == 0
        }
        if (!workersOk) {
            toast("Недопустимое число воркеров для этого протокола")
            return
        }
        val sni = sniEt?.text?.toString()?.trim()
        if (wp != null && sni != null && sni.isNotEmpty() && !sni.matches(Regex("[A-Za-z0-9]([A-Za-z0-9.-]*[A-Za-z0-9])?"))) {
            toast("Внешний SNI: некорректное имя")
            return
        }

        if (wp != null) {
            wp.mode = selectedMode
            wp.rawPort = rawPort
            wp.wgPort = wgPort
            wp.localPort = localPort ?: wp.localPort
            wp.password = password
            wp.preferTeams = teamsSwitch?.isChecked ?: wp.preferTeams
            wp.workers = workers
            wp.tcpOnly = tcpSwitch?.isChecked ?: wp.tcpOnly
            if (sni != null) wp.turnSni = sni
            wp.rtMasque = masqueSwitch?.isChecked ?: wp.rtMasque
        } else if (cs != null) {
            cs.password = password
            cs.preferTeams = teamsSwitch?.isChecked ?: cs.preferTeams
            cs.preferMax = false
            cs.workers = workers
            val tcp = tcpSwitch?.isChecked ?: false
            cs.turnTransport = if (tcp) "tcp_tls" else "udp"
            cs.turnTcp = tcp
        } else if (mr != null) {
            mr.password = password
            mr.provider = selectedProvider
            mr.workers = workers
            mr.turnTransport = if (tcpSwitch?.isChecked == true) "tcp" else "udp"
            mr.turnTcp = mr.turnTransport == "tcp"
            mr.clientPort = localPort ?: mr.clientPort
        } else if (isPlainQwdtt) {
            q.mode = selectedMode
            q.rawPort = rawPort
            q.serverPort = wgPort
            q.password = password
            q.preferTeams = teamsSwitch?.isChecked ?: q.preferTeams
            q.preferMax = false
            q.workers = workers
            q.turnTcp = tcpSwitch?.isChecked ?: q.turnTcp
        } else {
            toast("Этот профиль не поддерживает данные поля")
            return
        }

        currentProfile.putOutbound(o)
        lifecycleScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { ProfileManager.updateOutbound(currentProfile) }.getOrDefault(false)
            }
            if (ok) {
                toast("Настройки сохранены")
                finish()
            } else {
                toast("Не удалось сохранить настройки")
            }
        }
    }
}

package app.rawline.mobile.happmimic

import app.rawline.mobile.outbound.Outbound
import app.rawline.mobile.outbound.types.Csqtt
import app.rawline.mobile.outbound.types.DnsTunnel
import app.rawline.mobile.outbound.types.Mrtt
import app.rawline.mobile.outbound.types.Qwdtt
import app.rawline.mobile.outbound.types.WdttPlus

data class HappProtocol(
    val id: String,
    val title: String,
    val transport: String,
    val description: String,
    val available: Boolean,
    val fullWidth: Boolean = false,
    val note: String = "",
)

object HappProtocols {
    val all = listOf(
        HappProtocol("wdtt", "WDTT", "VK TURN · DTLS", "Под видом звонка VK", true),
        HappProtocol("qwdtt", "qWDTT", "VK TURN · DTLS", "Тот же звонок, больше потоков", true),
        HappProtocol("csqtt", "CSQTT", "VK TURN · RTP", "Медиапоток звонка", true),
        HappProtocol("rovs", "RoVS", "VK TURN · RTP", "Звонок VK, свежие фиксы", false, note = "в разработке"),
        HappProtocol("soar", "Soar", "DNS", "Когда работает только DNS", true),
        HappProtocol("jorey", "Jorey", "KCP · TLS", "Под видом HTTPS / WSS", false, note = "в разработке"),
        HappProtocol("mrtt", "MRTT", "VK / MAX · TURN", "Звонок VK или MAX", true),
        HappProtocol("tots_vb", "ToTS · ВБ Чат", "TURN/UDP", "Пакеты внутри звонка", false, note = "в разработке"),
        HappProtocol("tots_max", "ToTS · VK Workspace / MAX", "WORKSPACE / MAX", "Через VK WorkSpace и MAX", false, fullWidth = true, note = "в разработке"),
    )

    fun byId(id: String?): HappProtocol = all.firstOrNull { it.id == id } ?: all.first()

    fun matching(outbound: Outbound?): HappProtocol? = when {
        outbound == null -> null
        outbound is Csqtt -> byId("csqtt")
        outbound is Mrtt -> byId("mrtt")
        outbound is DnsTunnel && outbound.type == "soar" -> byId("soar")
        outbound is WdttPlus -> byId("wdtt")
        outbound is Qwdtt && outbound.type == "wdtt" -> byId("wdtt")
        outbound is Qwdtt -> byId("qwdtt")
        else -> null
    }

    fun configurable(outbound: Outbound?): Boolean =
        outbound is Qwdtt || outbound is WdttPlus || outbound is Csqtt || outbound is Mrtt

    fun matches(protocolId: String, outbound: Outbound): Boolean {
        return when (protocolId) {
            "wdtt" -> outbound is WdttPlus || (outbound is Qwdtt && outbound.type == "wdtt")
            "qwdtt" -> outbound is Qwdtt && outbound !is Csqtt && outbound !is Mrtt && outbound !is WdttPlus && outbound.type == "qwdtt"
            "csqtt" -> outbound is Csqtt
            "soar" -> outbound is DnsTunnel && outbound.type == "soar"
            "mrtt" -> outbound is Mrtt
            else -> false
        }
    }
}

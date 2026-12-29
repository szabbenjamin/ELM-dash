package hu.elmdash.elm

/** Only emission-related read requests. No writes or clearing service. */
enum class FaultService(val command: String, val response: Int) {
    STORED("03", 0x43), PENDING("07", 0x47)
}

object TroubleCodes {
    private val spaces = Regex("\\s+")
    private val octets = Regex("(?:[0-9A-F]{2})+")
    private data class Message(val size: Int, val bytes: MutableList<Int>, var next: Int = 1)

    /** Null denotes missing, truncated or rejected data. An explicit zero reply is an empty list. */
    fun parse(raw: String, service: FaultService): List<String>? {
        val messages = mutableListOf<List<Int>>()
        val partial = mutableMapOf<String, Message>()
        val lines = raw.uppercase().replace("SEARCHING...", "").replace("BUS INIT: OK", "")
        for (line in lines.split('\r', '\n', '>')) {
            val tokens = line.trim().split(spaces)
            if (line.isBlank() || tokens.joinToString("") == service.command) continue
            val header = when {
                tokens.first().length in listOf(3, 8) && tokens.size > 1 -> 1
                tokens.size >= 6 && tokens[0] == "18" && tokens[1] == "DA" -> 4
                else -> 0
            }
            if (tokens.take(header).any { h -> h.any { it.digitToIntOrNull(16) == null } }) return null
            val hex = tokens.drop(header).joinToString("")
            if (!octets.matches(hex)) return null
            val data = hex.chunked(2).map { it.toInt(16) }
            if (header == 0) {
                // ATH1 on ISO 9141/KWP and J1850 includes three header bytes and one checksum.
                when {
                    data.first() == service.response -> messages.add(data)
                    data.size >= 7 && data.size % 2 == 1 && data[3] == service.response -> messages.add(data.drop(3).dropLast(1))
                    else -> return null
                }
                continue
            }
            val ecu = tokens.take(header).joinToString("")
            val pci = data.first()
            when (pci shr 4) {
                0 -> {
                    if (pci !in 2..6 || pci % 2 != 0 || data.size !in (pci + 1)..8 || ecu in partial) return null
                    messages.add(data.subList(1, pci + 1))
                }
                1 -> {
                    if (data.size != 8 || ecu in partial) return null
                    val length = (pci and 15) * 256 + data[1]
                    if (length !in 8..512 || length % 2 != 0 || data[2] != service.response) return null
                    partial[ecu] = Message(length, data.drop(2).toMutableList())
                }
                2 -> {
                    val message = partial[ecu] ?: return null
                    if (pci and 15 != message.next || data.size !in 2..8) return null
                    message.next = (message.next + 1) and 15
                    message.bytes.addAll(data.drop(1).take(message.size - message.bytes.size))
                    if (message.bytes.size == message.size) {
                        messages.add(message.bytes)
                        partial.remove(ecu)
                    } else if (data.size != 8) return null
                }
                else -> return null
            }
        }
        if (partial.isNotEmpty() || messages.isEmpty()) return null
        val codes = linkedSetOf<String>()
        for (message in messages) {
            if (message.firstOrNull() != service.response || message.size < 2) return null
            // CAN has a count byte, whereas older protocols return only pairs, padded with 0000.
            val counted = message.size % 2 == 0
            val start = if (counted) 2 else 1
            if (counted && message[1] * 2 != message.size - start) return null
            for (i in start until message.size step 2) {
                val a = message[i]
                val b = message[i + 1]
                if (a == 0 && b == 0) {
                    if (counted) return null
                    continue
                }
                codes += "PCBU"[a shr 6] + "%04X".format((a and 63) * 256 + b)
            }
        }
        return codes.toList()
    }
}

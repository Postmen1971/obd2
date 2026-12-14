package de.aze.obd.core.elm

/**
 * Zerlegt ELM327-Antworttext (Header aus) in Nachrichten.
 *
 * - Einzelne Zeilen ohne Index sind je eine Nachricht (ggf. von verschiedenen Steuergeräten).
 * - CAN-Mehrfachrahmen: erst eine Längenzeile (z. B. "008"), dann "0: ..", "1: .." –
 *   diese werden zu einer Nachricht zusammengesetzt und auf die Länge gekürzt.
 */
object HexFrames {

    fun parse(text: String): List<IntArray> {
        val messages = mutableListOf<IntArray>()
        var multi: MutableList<Int>? = null
        var multiLength = -1

        fun flushMulti() {
            val m = multi ?: return
            val bytes = if (multiLength in 1..m.size) m.subList(0, multiLength) else m
            messages += bytes.toIntArray()
            multi = null
            multiLength = -1
        }

        for (rawLine in text.replace("\r", "\n").lines()) {
            val line = rawLine.trim().uppercase()
            if (line.isEmpty()) continue
            val compact = line.replace(" ", "")

            // Längenzeile eines Mehrfachrahmens: genau 3 Hex-Zeichen
            if (compact.length == 3 && compact.all { it.isHex() }) {
                flushMulti()
                multi = mutableListOf()
                multiLength = compact.toInt(16)
                continue
            }

            val colon = compact.indexOf(':')
            if (colon in 1..2 && compact.substring(0, colon).all { it.isHex() }) {
                val data = hexBytes(compact.substring(colon + 1)) ?: continue
                if (multi == null) multi = mutableListOf()
                multi!!.addAll(data.toList())
                continue
            }

            flushMulti()
            hexBytes(compact)?.let { messages += it }
        }
        flushMulti()
        return messages
    }

    private fun hexBytes(s: String): IntArray? {
        if (s.isEmpty() || s.length % 2 != 0 || !s.all { it.isHex() }) return null
        return IntArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16) }
    }

    private fun Char.isHex() = this in '0'..'9' || this in 'A'..'F'
}

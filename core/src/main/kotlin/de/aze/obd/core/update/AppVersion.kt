package de.aze.obd.core.update

/** Versionsvergleich für Updates, z. B. "v1.2.0" > "1.1.9". */
data class AppVersion(val parts: List<Int>) : Comparable<AppVersion> {

    override fun compareTo(other: AppVersion): Int {
        val n = maxOf(parts.size, other.parts.size)
        for (i in 0 until n) {
            val a = parts.getOrElse(i) { 0 }
            val b = other.parts.getOrElse(i) { 0 }
            if (a != b) return a.compareTo(b)
        }
        return 0
    }

    override fun toString(): String = parts.joinToString(".")

    companion object {
        fun parse(text: String): AppVersion? {
            val clean = text.trim().removePrefix("v").removePrefix("V").substringBefore('-').substringBefore('+')
            val parts = clean.split('.').map { it.toIntOrNull() ?: return null }
            return if (parts.isEmpty()) null else AppVersion(parts)
        }

        fun isNewer(candidate: String, installed: String): Boolean {
            val c = parse(candidate) ?: return false
            val i = parse(installed) ?: return true
            return c > i
        }
    }
}

package id.hpdealfinder.data

import java.text.Normalizer

/**
 * Banyak akun menulis dengan huruf hias (𝗣𝗥𝗢𝗠𝗢, ＰＲＯＭＯ, Ⓟⓡⓞⓜⓞ). Bagi komputer itu bukan huruf biasa, sehingga
 * kata "promo", tanggal, dan nama tempatnya tidak terbaca pencarian maupun pengenal promo.
 */
object PlainText {
    /** Ganti huruf dan angka hias menjadi huruf biasa; emoji dan tanda baca lain tidak disentuh. */
    fun unstyle(text: String): String {
        if (text.none(::mayBeStyled)) return text
        val out = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val codePoint = text.codePointAt(i)
            if (isStyled(codePoint)) {
                out.append(Normalizer.normalize(String(Character.toChars(codePoint)), Normalizer.Form.NFKC))
            } else {
                out.appendCodePoint(codePoint)
            }
            i += Character.charCount(codePoint)
        }
        return out.toString()
    }

    /** Cuplikan yang tidak memotong kata atau angka: "cuma 10K" tidak pernah jadi "cuma 1". */
    fun excerpt(text: String, limit: Int): String {
        if (text.length <= limit) return text
        val cut = text.take(limit)
        val end = if (text[limit].isWhitespace()) limit else cut.indexOfLast { it.isWhitespace() }
        return cut.take(if (end > limit / 2) end else limit).trimEnd(' ', ',', '-', ':', '\n') + "…"
    }

    /** Seperti [excerpt], tetapi berhenti di koma: "…setiap Selasa dan…" menyesatkan, lebih baik tidak disebut. */
    fun excerptAtClause(text: String, limit: Int): String {
        if (text.length <= limit) return text
        val end = text.take(limit).lastIndexOf(", ")
        return if (end > limit / 2) text.take(end) + "…" else excerpt(text, limit)
    }

    /** Tanpa "https://" hanya alamat berhuruf kecil: "J.CO/Dunkin" dan "Tiket.com/Traveloka" nama, bukan tautan. */
    private val LINK = Regex(
        "[\\[(<]\\s*[Hh]ttps?://\\S+\\s*[\\])>]|[Hh]ttps?://\\S+|(?<![\\p{L}\\p{N}@.])(?:[a-z0-9-]+\\.)+" +
            "(?:com|co|id|ee|net|org|me|ly|link|app|io|gl|gle|shop|store|site|info|biz|xyz|to|be|gg|ai|dev|tv|cc|page|bio|sh|so|us|sg|my)/\\S*"
    )

    /** Alamat tautan bukan kalimat: "github.com/…/releases" bukan kabar rilis, dan "shp.ee/6rb" bukan harga. */
    fun withoutLinks(text: String): String = LINK.replace(text, " ")

    private fun mayBeStyled(c: Char): Boolean = c == '\uD835' || c in '\uFF01'..'\uFF5E' || c in '\u24B6'..'\u24E9'

    private fun isStyled(codePoint: Int): Boolean =
        codePoint in 0x1D400..0x1D7FF || codePoint in 0xFF01..0xFF5E || codePoint in 0x24B6..0x24E9
}

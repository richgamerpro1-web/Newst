package id.hpdealfinder

import id.hpdealfinder.data.AiNewsJudge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Kabar AI yang berguna dipisahkan dari obrolan yang cuma menyebut ChatGPT atau Claude. */
class AiNewsJudgeTest {

    @Test
    fun announcementsGuidesAndOffersAreWorthReading() {
        listOf(
            "OpenAI merilis fitur baru di ChatGPT, kini tersedia untuk semua pengguna gratis",
            "Anthropic launches a new Claude model with a 40% lower price",
            "Cara membuat poster promo pakai Gemini: tulis promptnya, unggah foto menu, lalu minta tiga variasi",
            "4 repo GitHub untuk belajar AI gratis:\n1. dasar python\n2. contoh prompt\n3. agen sederhana\n4. evaluasi model",
            "Coba Claude Code gratis seminggu https://claude.ai/referral/AbCdEf1234"
        ).forEach { assertTrue(it, AiNewsJudge.isWorthReading(it)) }
    }

    @Test
    fun smallTalkIsNot() {
        listOf(
            "wkwk aku curhat ke ChatGPT malah disuruh tidur 😭",
            "Ada yang tau cara balikin akun Claude?",
            "tapi kalau pakai Claude bisa buat video juga nggak? terus kalau akunnya gratis bisa?",
            "@temanku iya kak, aku juga pakai Gemini kok",
            "ChatGPT Prompt",
            "Comment “plane” for prompt ✅ made using the new AI video model, now available",
            "I think you're using ChatGPT for everything lol",
            "Adanya itu aja Mas, cara ngoptimasi konten biar disebut AI. Jadi bukan jenis website, web apa pun bisa dioptimasi asal isinya lengkap dan jelas.",
            "yeahhh edit stiker pakai chatgpt, promptnya dari otak sendiri haaha",
            "Pasangan vintage nih, prompt below. Ada dua prompt ya, silakan dicoba 😊",
            "Cobain game buatanku https://github.com/uji/game/releases/download/v0.7.1/game.apk, dibuat pakai Claude, kritik dan sarannya ditunggu"
        ).forEach { assertFalse(it, AiNewsJudge.isWorthReading(it)) }
    }

    @Test
    fun evenVerifiedAccountsNeedSomethingAboutAi() {
        listOf(
            "Comment “plane” for prompt ✅ Made using the new AI video model, now available on their site, try it now",
            "Culture shock di kantor baru:\n- Ditawari kopi tiap hari\n- Kerjaan diapresiasi\n- Jam kerja fleksibel\n- Makan siang disediakan\n- Boleh kerja dari rumah\n- Dapat akun AI juga",
            "Culture shock di kantor baru:\n- Ditimpuk kopi tiap hari\n- Kerjaan diapresiasi\n- Waktu ibadah tidak dibatasi\n- Jam kerja fleksibel\n- Fasilitas AI pro no limit\nKalau kalian apa culture shock-nya?"
        ).forEach { assertFalse(it, AiNewsJudge.isWorthReading(it, isVerified = true)) }
        assertTrue(AiNewsJudge.isWorthReading("GPT-6 and Claude Opus 5 are now generally available in the editor.", isVerified = true))
    }

    @Test
    fun productNamesAreWrittenTheWayTheyAreSpelled() {
        assertEquals("ChatGPT", AiNewsJudge.productIn("fitur baru chatgpt dan gemini"))
        assertEquals("yang disebut lebih dulu", "Gemini", AiNewsJudge.productIn("GEMINI menyusul ChatGPT"))
        assertEquals("Hugging Face", AiNewsJudge.productIn("model baru di hugging face"))
        assertNull(AiNewsJudge.productIn("Tips memakai AI buat kerja"))
        assertNull("'cursory' bukan Cursor", AiNewsJudge.productIn("a cursory look at AI"))
    }
}

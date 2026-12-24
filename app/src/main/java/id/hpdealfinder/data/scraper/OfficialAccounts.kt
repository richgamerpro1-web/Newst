package id.hpdealfinder.data.scraper

import id.hpdealfinder.data.search.SearchQuery

/**
 * Akun Threads resmi yang rajin mengumumkan promo sendiri (dicek 22 Desember 2026). Saat orang mencari mereknya,
 * profil akunnya ikut dibuka, jadi pengumuman terbaru didapat langsung dari sumbernya.
 */
object OfficialAccounts {
    private val BY_WORD: Map<String, String> = mapOf(
        "mcd" to "mcdonaldsid", "mcdonald" to "mcdonaldsid", "mcdonalds" to "mcdonaldsid", "mekdi" to "mcdonaldsid",
        "burger" to "mcdonaldsid",
        "kfc" to "kfcindonesia", "ayam" to "kfcindonesia",
        "alfamart" to "alfamart", "alfa" to "alfamart", "indomaret" to "indomaret", "minimarket" to "indomaret",
        "hypermart" to "hypermart_id", "supermarket" to "hypermart_id",
        "uniqlo" to "uniqloindonesia", "baju" to "uniqloindonesia", "miniso" to "minisoindo", "mainan" to "minisoindo",
        "cgv" to "cgv.id", "bioskop" to "cgv.id", "film" to "cgv.id",
        "jco" to "jcoindonesia", "donat" to "jcoindonesia",
        "kopi" to "fore.coffee", "fore" to "fore.coffee", "kopi kenangan" to "kopikenangan.id", "chatime" to "chatimeindo",
        "sociolla" to "sociolla", "skincare" to "sociolla", "makeup" to "sociolla",
        "gojek" to "gojekindonesia", "gofood" to "gojekindonesia", "gopay" to "gojekindonesia",
        "grab" to "grabid", "grabfood" to "grabid",
        "kota kasablanka" to "kotakasablanka", "kokas" to "kotakasablanka",
        "gandaria city" to "gandariacity", "gancit" to "gandariacity",
        "mall of indonesia" to "mallofindonesia", "moi" to "mallofindonesia",
        "tunjungan plaza" to "tunjungan_plaza", "tunjungan" to "tunjungan_plaza", "aeon" to "aeonmallbsdcity", "bsd" to "aeonmallbsdcity",
        "central park" to "centralparkmall", "pondok indah mall" to "pondokindahmall.id", "pim" to "pondokindahmall.id",
        "chatgpt" to "openai", "openai" to "openai", "gpt" to "openai", "gemini" to "google", "google" to "google"
    )

    fun matching(query: SearchQuery, limit: Int = 2): List<String> =
        (query.handles + query.terms.mapNotNull { BY_WORD[it.typed] }).distinct().take(limit)
}

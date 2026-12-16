package com.karursdo.pincode.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/* Text helpers — identical rules to the web directory (/locality) so both give the same results. */

private val WS = Regex("\\s+")
fun clean(v: String?): String = (v ?: "").replace(WS, " ").trim()

/** Exact search key: letters + digits only. */
fun key(s: String?): String = clean(s).lowercase().replace("(lb)", "").replace(Regex("[^a-z0-9]+"), "")

/** Sound-alike key for Tamil place-name spellings (Kulithalai ≈ Kulittalai). */
fun phon(s: String?): String {
    var k = key(s).replace(Regex("[0-9]"), "")
    k = k.replace("zh", "l").replace("th", "t").replace("dh", "d").replace("sh", "s").replace("ch", "c")
        .replace("w", "v").replace("y", "i").replace("ee", "i").replace("oo", "u").replace("aa", "a")
        .replace("ph", "p").replace("kh", "k").replace("gh", "g").replace("bh", "b")
    k = k.replace(Regex("(.)\\1+"), "$1").replace("ai", "a").replace("ei", "e")
    k = k.replace(Regex("pudur|puthur|pudhur|putur"), "putur").replace(Regex("palaiyam|palayam|palaym"), "palayam")
        .replace(Regex("kovil|koil"), "kovil").replace(Regex("(nur|noor)$"), "nur")
    return k
}

fun officeKey(n: String): String =
    phon(clean(n).replace(Regex("\\(.*?\\)"), "").replace(Regex("\\b[HSBhsb]\\.?[Oo]\\.?$"), ""))

fun fmtPin(p: String?): String = if (p.isNullOrBlank()) "—" else if (p.length == 6) p.substring(0, 3) + " " + p.substring(3) else p

private val DF = SimpleDateFormat("dd MMM yyyy", Locale("en", "IN"))
private val DTF = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale("en", "IN"))
fun fmtDate(ms: Long?): String = if (ms == null || ms <= 0) "" else DF.format(Date(ms))
fun fmtDateTime(ms: Long?): String = if (ms == null || ms <= 0) "" else DTF.format(Date(ms))

fun niceName(raw: String): String {
    val s = clean(raw)
    return if (s == s.uppercase() || s == s.lowercase())
        s.lowercase().split(" ").joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
    else s.replaceFirstChar { it.uppercase() }
}

fun plural(n: Int, one: String, many: String) = "%,d %s".format(n, if (n == 1) one else many)

private val ID_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
fun uid(prefix: String): String {
    val r = java.security.SecureRandom()
    return prefix + "-" + (1..6).map { ID_CHARS[r.nextInt(ID_CHARS.length)] }.joinToString("")
}

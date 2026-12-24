package com.karursdo.pincode.data

/* How a PIN Directory name is written — a port of Leave Orders/locality-names.js, which the website
 * (/locality and /locality/data) uses. Keep the two in step: NamesParityTest checks this file against
 * outputs of the JavaScript on every real name (app/src/test/resources/names-fixture.tsv).
 * The regexes and word lists below are generated from the JavaScript. */
object Names {
    private val IC = setOf(RegexOption.IGNORE_CASE)
    private val ACR = setOf("VIP", "MGR", "VOC", "KK", "KMC", "KVB", "TNEB", "EB", "PACCS", "PACS", "PHC", "GH", "NH", "LIC", "SBI", "IOB", "ICICI", "HDFC", "IDFC", "UCO", "IOCL", "BPCL", "HPCL", "BSNL", "TNPL", "VAO", "PWD", "RTO", "ADW", "GHSS", "HSS", "PUMS", "PUPS", "CSI", "RC", "ESI", "ITI", "TVS", "TNSTC", "SIPCOT", "AP", "KG", "KR", "KP", "KN", "RS", "SKS", "NKN", "AKC", "LRG", "LGB", "PKG", "VKG", "KGB", "OKR", "VGB", "SNM", "MLA", "AWPS", "NCPM", "NSK", "BC", "CAK", "AK", "APR", "AVP", "VMG", "TNHB", "CBCID", "SBCID", "IDC", "NDC", "KVSS", "OMYA", "SF", "CF", "MM", "TRD", "ATM", "ICDS", "BDO", "DEO", "CEO", "DSP", "SP", "TV", "KPR", "SRM", "SRV", "VKA")
    private val KEEP = setOf("st", "rd", "dr", "mr", "mrs", "ms", "smt", "nr", "pvt", "ltd", "bldg", "mkt", "extn", "thru", "hr", "jn", "sr", "jr", "crs", "strt", "opp", "bhd", "nxt", "km", "kms", "sqr")
    private val SMALL = setOf("of", "and", "the", "for", "to", "in", "at", "on", "by", "or", "near")
    val FIRM = Regex("""\b(schools?|college|universit\w*|society|socity|bank|temples?|kovil|koil|church\w*|mosque|masjid|darga|offices?|hospital|clinic|medicals?|pharmacy|mills?|tex|textiles?|traders?|trading|company|industr\w*|enterprises?|agenc\w*|stores?|shops?|hall|mahal|hotels?|restaurants?|hostels?|centre|center|station|substation|paccs|pacs|cooperative|co-?operative|coperative|depot|factory|ltd|limited|pvt|private|corporation|board|union|panchayath?|vao|ang[ae]n[wv]+adi|balvadi|balwadi|police|court|library|bunk|petrol|fuels?|motors?|garage|metals?|bricks|blocks|packers|packag\w*|process(ing)?|unit|coach|services?|sales|trust|sangam|convent|matric\w*|academy|institut\w*|polytechnic|iti|lodge|theat(re|er)|bakery|kalyana|marriage|godown|warehouse|plant|farms?|dairy|milk|bsnl|tneb|tnpl|ration|veterinary|phc|ghss|hss|pups|adw|kvb|sbi|iob|icici|hdfc|axis|lic|construction|shelter|showroom|agro|spinning|weaving|exports?|imports?|fashions?|home|residency|apartments?|church|mutt|ashram|seminary|nursery|creche|quarters|camp|tower|complex|plaza|mall|market|bazaar|gas|lpg|cinemas?|works|workshop|press|printers|studio|cable|finance|chit|fund|insurance|courier|transports?|travels|logistics|hardwares?|electricals?|electronics|furniture|jewel\w*|gold|silks?|sarees?|readymades?|tailors?|steels?|cements?|timber|saw|rice|oil|flour|sugar|cotton|yarn|tiles|granites?|quarry|crusher|blue|hollow|hallow|bus|lorry|auto|tractors?|lubricators?|mission|foundation|hr|sec|middle|primary|elementary|higher|government|govt|panchayatunion|commission\w*|director|inspector|disability|welfare|agriculture|agricultural|horticulture|cooperatives?|credit|teachers?|pension\w*|pums|pups|mines|packs|chits|grama|educational|statistics|resource|development|ccc|dam|gh|mobiles?|dairies|polymers?|chamber|committee|market\w*|pues|churuch|apartments?|mandapam|cooperative|sosaity)\b""", IC)
    private val GENERIC = Regex("""\b(the|of|and|for|in|at|a|an|govt|government|panchayat|panchayath|union|primary|middle|high|higher|secondary|elementary|aided|school|schools|hr|sec|girls|boys|matric|matriculation|cooperative|co|operative|coperative|credit|society|socity|agricultural|agriculture|bank|office|offices|vao|health|centre|center|sub|post|temple|church|mosque|hostel|social|justice|veterinary|hospital|anganvadi|anganwadi|ration|shop|library|police|station|milk|producers|adw|pups|ghss|hss|phc|paccs|pacs|tneb|eb|assistant|director|inspector|staff|teachers|for|new|old|main|branch|primaryschool)\b""", IC)
    private val PLACE_END = Regex("""(pa[td]{1,2}[iy]|patty|palayam|palaiyam|pudur|puthur|pudhur|puram|nallur|kurichi|kurichy|kulam|kottai|medu|valasu|chatram|chathiram|pettai|kadu|malai|thurai|mangalam|samudram|nagar|nagaram|ur|oor|vadi|vasal|vayal|pakkam|kalam|kovil|koil|thottam|thoppu|pallam|pallai)${"$"}""", IC)
    private val VOWEL = Regex("[aeiouy]", IC)

    /** "Vip nagar ,Athur" → "VIP Nagar, Athur" — capitals and punctuation only; key() does not change. */
    fun tidy(raw: String?): String {
        var s = clean(raw).replace(Regex("\\s+([,.;:)])"), "$1").replace(Regex("([,;])(?=[A-Za-z0-9])"), "$1 ")
            .replace(Regex("\\(\\s+"), "(").replace(Regex("[\\s,;:\\-]+$"), "")
            .replace(Regex("([a-z]{3,})\\.$", IC), "$1").replace(Regex("\\s+"), " ")
        // written all in capitals: start from lower case (initials come back from the list)
        if (Regex("[A-Z]{3}").containsMatchIn(s) && s == s.uppercase()) s = s.lowercase()
        var first = true
        val src = s
        return Regex("[A-Za-z]+").replace(src) { m ->
            val w = m.value; val at = m.range.first
            val prev = if (at > 0) src[at - 1] else ' '
            val isFirst = first; first = false
            val u = w.uppercase(); val lo = w.lowercase()
            when {
                prev.isDigit() && lo in setOf("st", "nd", "rd", "th") -> lo
                prev == '\'' -> w
                u in ACR -> u
                w == lo || (w.length > 5 && w == u) || Regex("^[A-Z]?[a-z]+[A-Z]").containsMatchIn(w) -> when {
                    !isFirst && lo in SMALL -> lo
                    w.length in 2..4 && !VOWEL.containsMatchIn(w) && lo !in KEEP -> u
                    w == u && w.length <= 5 -> w
                    else -> lo.replaceFirstChar { it.uppercase() }
                }
                Regex("^[A-Z][a-z]+$").matches(w) && w.length in 2..4 && !VOWEL.containsMatchIn(w) && lo !in KEEP -> u
                else -> w
            }
        }
    }

    private val AREA_END = Regex("""\b(nagar|colony|layout|lay out|street|extension|extn|road|salai|garden|gardens|city|avenue|enclave|park|cross|puram|pudur|puthur|patti|patty|palayam|kadu|medu|valasu|thottam|kalam|kulam|ur)\.?\s*(\d+(st|nd|rd|th)?\s*(cross|street)?)?$""", IC)
    private val AREA_WORD = Regex("""\b(street|nagar|colony|layout|lay out|theru|road|salai|veedhi|extension|extn|garden|gardens|avenue|enclave|cross|park)\b""", IC)
    /** Typed as an area but clearly an addressee (school, bank, office, temple…) — it is saved and published as one.
     *  Names that end like an area ("LIC Colony", "KVB Gayathri Nagar") stay areas. */
    fun looksFirm(raw: String?): Boolean {
        val n = clean(raw)
        if (!FIRM.containsMatchIn(n) || AREA_WORD.containsMatchIn(n)) return false
        // a village name after the institution still makes an addressee: "Govt Primary School Kannipatti"
        val head = n.replace(Regex("[\\s,\\-]*\\S+$"), "")
        return !AREA_END.containsMatchIn(n) || (head.contains(' ') && FIRM.containsMatchIn(head))
    }

    /** One spelling for the commonest village ending: "Chinnagoundampaty" → "Chinnagoundampatti". */
    fun spell(raw: String?): String = Regex("(patty|paty|pety|pattty)\\b", IC).replace(clean(raw)) { if (it.value[0] == 'P') "Patti" else "patti" }
    fun area(raw: String?): String = spell(tidy(raw))

    fun placeOf(o: Office?): String = if (o == null) "" else clean(o.n.replace(Regex("\\s*\\([^)]*\\)\\s*"), " ").replace(Regex("\\b[HSB]\\.?\\s?O\\.?\\s*$", IC), ""))

    private fun lev(a: String, b: String): Int {
        if (a == b) return 0; if (a.isEmpty()) return b.length; if (b.isEmpty()) return a.length
        var p = IntArray(b.length + 1) { it }
        for (i in 1..a.length) { val c = IntArray(b.length + 1); c[0] = i
            for (j in 1..b.length) c[j] = minOf(p[j] + 1, c[j - 1] + 1, p[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1); p = c }
        return p[b.length]
    }
    private fun sim(x: String, y: String): Double { val a = phon(x); val b = phon(y); return 1.0 - lev(a, b).toDouble() / maxOf(a.length, b.length, 1) }

    /** Does an addressee name already say where it is (its office's place, or a village / area)? */
    fun hasPlace(nm: String, o: Office?, isPlace: ((String) -> Boolean)? = null): Boolean {
        val words = clean(nm).replace(Regex("[^A-Za-z0-9 ]"), " ").split(Regex("\\s+")).filter { it.isNotEmpty() }
        val plain = words.filter { !FIRM.containsMatchIn(it) && GENERIC.replace(it, "") != "" }
        val op = placeOf(o)
        if (op.isNotEmpty() && plain.isNotEmpty() && (phon(plain.joinToString(" ")).contains(phon(op)) || sim(plain.joinToString(" "), op) >= 0.8)) return true
        if (op.isNotEmpty() && op.split(Regex("\\s+")).any { w -> w.length >= 5 && !FIRM.containsMatchIn(w) && plain.any { phon(it) == phon(w) } }) return true
        for (n in 3 downTo 1) for (i in 0..(plain.size - n)) {
            if (i < 0) continue
            val g = plain.subList(i, i + n).joinToString(" "); val gk = key(g)
            if (gk.length < 5) continue
            if (gk.length >= 6 && PLACE_END.containsMatchIn(gk)) return true
            if (isPlace != null && isPlace(g)) return true
        }
        return false
    }
    /** An addressee carries its place: "Library" under Paluvanji B.O → "Library, Paluvanji". */
    fun withPlace(nm: String?, o: Office?, isPlace: ((String) -> Boolean)? = null): String {
        val op = placeOf(o); val n = area(nm)
        return if (op.isEmpty() || hasPlace(n, o, isPlace)) n else "$n, $op"
    }

    /** Mistakes that are never right; an entry with one is not accepted. Empty when fine. */
    fun entryProblem(raw: String?, firm: Boolean): String {
        val nm = clean(raw)
        if (Regex("[^\\x00-\\x7F]").containsMatchIn(nm)) return "Type the name in English letters only."
        if (Regex("\\d\\s*(?:[,'&]|and)\\s*\\d|\\b\\d+\\s*(?:to|-)\\s*\\d+\\s*(?:st|nd|rd|th)?\\s*cross", IC).containsMatchIn(nm))
            return "Several crosses / parts in one entry — add each one separately (e.g. \"Gandhi Nagar 1st Cross\", then \"Gandhi Nagar 2nd Cross\")."
        if (Regex("\\d+\\s*/\\s*\\d*|\\bhouse\\b|\\bd\\.?\\s?no\\b|\\bdoor\\b|\\bplot\\b|\\d{3,}\\s*to\\s*\\d+", IC).containsMatchIn(nm))
            return "Leave out door / house numbers — type the area name only."
        val seps = Regex("[,&;+]").findAll(nm).count()
        if (firm) {
            if (seps >= 1 && nm.split(Regex("[,&;+]|\\band\\b", IC)).count { FIRM.containsMatchIn(it) } >= 2) return "Several addressees in one entry — add each one separately."
        } else if (seps >= 2 || Regex("&|[A-Za-z]\\s*/\\s*[A-Za-z]").containsMatchIn(nm)) return "Several places in one entry — add each one separately."
        return ""
    }
}

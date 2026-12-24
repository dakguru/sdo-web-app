package com.karursdo.pincode.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/**
 * The whole Karur Division directory in memory: bundled/official lists + live postman beats
 * + published records. Built exactly like the web directory's indexData(), so the app and
 * https://krrsdo.vercel.app/locality always agree.
 */
class Directory private constructor(
    val generated: String,
    val sources: Map<String, String>,
    val officeList: List<Office>,
    private val raw: MutableList<RawLoc>,
) {
    val off = LinkedHashMap<String, Office>()
    val kids = HashMap<String, MutableList<Office>>()
    val pins = sortedMapOf<String, MutableList<Office>>()
    var locs: List<Loc> = emptyList(); private set
    val lbk = HashMap<String, Loc>()
    val oloc = HashMap<String, MutableList<LocAtOffice>>()
    var records: List<Record> = emptyList(); private set
    var liveBeats = false; private set

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): Directory {
            val root = json.parseToJsonElement(text).jsonObject
            val sources = (root["sources"] as? JsonObject)?.mapValues { (_, v) -> (v as? JsonObject)?.str("name") ?: "" } ?: emptyMap()
            val offices = root.arr("offices").map { it.jsonObject }.map { o ->
                Office(o.str("id"), o.str("n"), o.str("t"), o.str("p"), o.str("pa"), o.str("sd"), o.str("d"), o.str("tk"),
                    o.str("dl").ifBlank { "D" }, o.str("ad"), o.dbl("la"), o.dbl("lo"), o.str("ph"), o.str("pv"))
            }
            val locs = root.arr("loc").map { it.jsonObject }.map { L ->
                RawLoc(L.str("n"), L.arr("m").map { it.jsonObject }.map { m ->
                    Mapping(m.str("o"), m.str("k"), m.str("s"), m.str("r"), m.strOrNull("b"), m.bool("lb"), m.strOrNull("x"), m.strOrNull("sp"))
                }.toMutableList())
            }
            return Directory(root.str("generated"), sources, offices, locs.toMutableList())
        }
    }

    /** Postman-beat areas maintained on /deliveryareas replace the bundled snapshot. */
    fun overlayBeats(rows: List<JsonObject>) {
        if (rows.isEmpty()) return
        val offByKey = officeList.filter { it.t != "BO" }.associateBy { it.pk }
        data class Fresh(val name: String, val o: String, val b: String, val r: String)
        val fresh = mutableListOf<Fresh>()
        for (r in rows) {
            val o = offByKey[officeKey(r.str("office_name"))] ?: continue
            val beat = r.str("beat_no")
            r.strList("areas").forEachIndexed { i, a -> fresh += Fresh(clean(a), o.id, "Postman Beat $beat", "Beat $beat, area ${i + 1}") }
        }
        if (fresh.isEmpty()) return
        val list = raw
        val byK = HashMap<String, RawLoc>(); list.forEach { byK[key(it.n)] = it }
        list.forEach { L -> L.m.removeAll { it.s == "DA" } }
        for (f in fresh) {
            if (f.name.isEmpty()) continue
            val k = key(f.name); if (k.isEmpty()) continue
            var L = byK[k]
            if (L == null) { L = RawLoc(niceName(f.name), mutableListOf()); byK[k] = L; list += L }
            if (L.m.none { it.o == f.o && it.b == f.b }) L.m += Mapping(f.o, "beat", "DA", f.r, f.b)
        }
        list.removeAll { it.m.isEmpty() }
        liveBeats = true
    }

    fun index(recs: List<Record>) {
        records = recs
        off.clear(); kids.clear(); pins.clear(); lbk.clear(); oloc.clear()
        for (o in officeList) {
            off[o.id] = o
            if (o.pa.isNotEmpty()) kids.getOrPut(o.pa) { mutableListOf() } += o
            if (o.p.isNotEmpty()) pins.getOrPut(o.p) { mutableListOf() } += o
        }
        for (o in off.values) {
            o.dv = null
            if (!o.nonDelivery) continue
            val d = pins[o.p].orEmpty().filter { it.id != o.id && it.t != "BO" && !it.nonDelivery }
            if (d.size == 1) o.dv = d[0].id
        }
        val map = LinkedHashMap<String, Loc>()
        for (L in raw) {
            val l = Loc(L.n, key(L.n)); l.m = L.m.map { it.copy() }.toMutableList(); map[l.k] = l
        }
        for (r in recs) {
            if (!r.active) continue
            var l = map[r.locKey]
            if (l == null && (r.action == "add" || r.action == "alias")) { l = Loc(r.locality, r.locKey); map[l.k] = l }
            if (l == null) continue
            r.aliases.forEach { a -> val c = clean(a); if (c.isNotEmpty() && c !in l.al) l.al += c }
            if (r.category != null) l.cat = r.category
            if (r.remarks != null && r.action != "retire") l.rem = r.remarks
            val stamp = Stamp(r.verifiedBy, r.verifiedAt)
            when {
                r.action == "add" && r.officeId != null && off.containsKey(r.officeId) -> {
                    var m = l.m.find { it.o == r.officeId && it.ret == null }
                    if (m == null) {
                        // a clean-up rename / beat change keeps what the mapping was (village, beat area…)
                        val was = l.m.find { it.o == r.officeId && it.ret != null }
                            ?: map[key(r.aliases.firstOrNull())]?.m?.find { it.o == r.officeId && it.ret != null }
                        val kind = if (r.category == FIRM) "firm" else if (was != null && was.k != "firm") was.k else "added"
                        m = Mapping(r.officeId, kind, was?.s ?: "APP", was?.r ?: ("Request " + (r.requestId ?: "")), r.beat)
                        l.m += m
                    }
                    m.v = stamp
                }
                r.action == "verify" && r.officeId != null -> l.m.filter { it.o == r.officeId }.forEach { it.v = stamp }
                r.action == "retire" && r.officeId != null -> l.m.filter { it.o == r.officeId }.forEach { it.ret = Stamp(r.verifiedBy, r.verifiedAt, r.remarks); it.v = null }
            }
        }
        val out = mutableListOf<Loc>()
        for (l in map.values) {
            if (l.m.none { it.ret == null }) continue
            l.m = l.m.filter { off.containsKey(it.o) }.toMutableList()
            l.live = l.m.filter { it.ret == null }
            if (l.live.isEmpty()) continue
            l.n = Names.tidy(l.n)          // capitals / punctuation fixed for display; the key does not change
            l.ph = phon(l.n)
            l.ak = l.al.map { key(it) to phon(it) }
            l.w = clean(l.n).lowercase().split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }
            l.offices = l.live.map { it.o }.distinct()
            l.pins = l.offices.mapNotNull { off[it]?.p }.distinct()
            lbk[l.k] = l
            out += l
            val best = HashMap<String, Mapping>()
            fun rank(m: Mapping) = (if (m.v != null) 0 else 10) + (if (m.k == "office") 5 else 0)
            for (m in l.live) { val b = best[m.o]; if (b == null || rank(m) < rank(b)) best[m.o] = m }
            for ((oid, m) in best) oloc.getOrPut(oid) { mutableListOf() } += LocAtOffice(l, m)
        }
        locs = out
    }

    /* ---------- relationships ---------- */
    fun dvOf(o: Office?): Office? = o?.dv?.let { off[it] }
    fun pinDelivery(p: String) = pins[p].orEmpty().filter { it.t != "BO" && !it.nonDelivery }
    fun parentOf(o: Office): Office? = off[o.pa]
    fun headOf(o: Office): Office? {
        val par = parentOf(o)
        return when (o.t) { "BO" -> par?.let { parentOf(it) }; "SO" -> par; else -> null }
    }
    fun locCount(o: Office) = oloc[o.id]?.size ?: 0
    fun pinLocCount(p: String) = pins[p].orEmpty().sumOf { locCount(it) }
    fun pinOfficesSorted(p: String) = pins[p].orEmpty().sortedWith(
        compareBy<Office>({ TYPE_ORDER[it.t] }, { if (it.nonDelivery) 1 else 0 }, { it.n }))
    fun sourceName(id: String) = if (id == "APP") "Verified submission in this directory" else sources[id] ?: id

    /* ---------- stats ---------- */
    val officeLinks get() = locs.sumOf { it.live.size }
    val verifiedLinks get() = locs.sumOf { l -> l.live.count { it.v != null } }
    val multiOffice get() = locs.count { it.offices.size > 1 }

    /* ---------- search ---------- */
    data class LocHit(val loc: Loc, val score: Double, val similar: Boolean, val alias: String?)
    data class OfficeHit(val office: Office, val score: Double, val similar: Boolean)

    private fun score(k: String, p: String, q: String, pq: String): Double {
        if (k.isEmpty()) return 0.0
        if (k == q) return 100.0
        if (k.startsWith(q)) return 86 - minOf(10.0, (k.length - q.length) / 3.0)
        if (k.contains(q)) return 58 - minOf(8.0, k.indexOf(q) / 3.0)
        if (pq.length >= 4) {
            if (p == pq) return 47.0
            if (p.startsWith(pq)) return 40.0
            if (pq.length >= 5 && p.contains(pq)) return 30.0
        }
        return 0.0
    }

    fun searchLocs(raw: String, type: String? = null): List<LocHit> {
        val q = key(raw); if (q.isEmpty()) return emptyList()
        val pq = phon(raw)
        val words = clean(raw).lowercase().split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }
        val out = mutableListOf<LocHit>()
        for (l in locs) {
            var s = score(l.k, l.ph, q, pq)
            if (s < 86 && words.size > 1 && words.all { w -> l.w.any { it.startsWith(w) } }) s = maxOf(s, 64.0)
            else if (s < 58 && words.size == 1 && l.w.any { it.startsWith(q) }) s = maxOf(s, 62.0)
            var alias: String? = null
            l.ak.forEachIndexed { i, (ak, ap) -> val sa = score(ak, ap, q, pq) - 2; if (sa > s) { s = sa; alias = l.al[i] } }
            if (s <= 0) continue
            if (type != null && l.live.none { off[it.o]?.t == type }) continue
            out += LocHit(l, s, s < 50 && !l.k.contains(q) && alias == null, alias)
        }
        return out.sortedWith(compareByDescending<LocHit> { it.score }.thenBy { it.loc.n.length }.thenBy { it.loc.n })
    }

    fun searchOffices(raw: String, type: String? = null, subDiv: String? = null): List<OfficeHit> {
        val q = key(raw); val pq = phon(raw)
        val pool = officeList.mapNotNull { off[it.id] }.filter { (type == null || it.t == type) && (subDiv == null || it.sd == subDiv) }
        if (q.isEmpty()) return pool.map { OfficeHit(it, 0.0, false) }
        if (q.all { it.isDigit() }) return pool.filter { it.p.startsWith(q) }.map { OfficeHit(it, 50.0, false) }
        return pool.mapNotNull { o -> val s = score(o.k, o.pk, q, pq); if (s > 0) OfficeHit(o, s, s < 50 && !o.k.contains(q)) else null }
            .sortedWith(compareByDescending<OfficeHit> { it.score }.thenBy { TYPE_ORDER[it.office.t] }.thenBy { it.office.n })
    }

    fun searchPins(raw: String): List<String> {
        val q = raw.filter { it.isDigit() }
        if (q.isEmpty() && raw.isNotBlank()) {
            // a place or office name: list the PINs it belongs to
            val set = LinkedHashSet<String>()
            searchOffices(raw).take(10).forEach { set += it.office.p }
            searchLocs(raw).take(15).forEach { set += it.loc.pins }
            return set.toList()
        }
        return pins.keys.filter { it.startsWith(q) }
    }
}

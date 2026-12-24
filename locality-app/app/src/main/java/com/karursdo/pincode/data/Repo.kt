package com.karursdo.pincode.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class Session(val username: String, val displayName: String, val role: String) {
    val isManager get() = role.uppercase() in MANAGER_ROLES
    val actor get() = "$displayName ($role)"
}

/** One pending change in the Add / Modify Area tray. */
data class Change(
    val officeId: String, val kind: String, val name: String, val k: String,
    val newName: String? = null, val beat: String? = null, val why: String? = null, val type: String = "area",
    val toOfficeId: String? = null,
)

/** A batch of changes saved on the phone while offline. [rows] are the finished request rows, ids included,
 *  so sending the same batch twice can never create a duplicate request. */
data class Queued(
    val id: String, val officeId: String, val name: String, val username: String?, val publish: Boolean,
    val rows: JsonArray, val at: Long, val error: String? = null,
) {
    val count get() = rows.size
    val reqs get() = rows.mapNotNull { (it as? JsonObject)?.let(Req::from) }
}

/** What happened to a batch: sent (and maybe published) or saved to send later. */
data class SendResult(val published: Int, val queued: Boolean)

private const val DATA_URL = "https://krrsdo.vercel.app/leave-orders/locality-data.json"
/** Latest published app version; bump it whenever a new APK goes to /locality/android. */
private const val UPDATE_URL = "https://krrsdo.vercel.app/leave-orders/locality-app.json"
private const val SITE = "https://krrsdo.vercel.app/"

/** A newer app version announced on the website. */
data class AppUpdate(val code: Int, val name: String, val url: String, val notes: List<String>)

/** App-wide state. Compose reads the mutable state directly; work runs in coroutines from the UI. */
object Repo {
    private lateinit var prefs: SharedPreferences
    private lateinit var files: File
    private lateinit var assets: android.content.res.AssetManager

    var dir by mutableStateOf<Directory?>(null); private set
    var version by mutableIntStateOf(0); private set
    var syncing by mutableStateOf(false); private set
    var lastSync by mutableStateOf(0L); private set
    var online by mutableStateOf(true); private set
    var session by mutableStateOf<Session?>(null); private set
    var openRequests by mutableIntStateOf(0); private set
    val basket = mutableStateListOf<Change>()
    val outbox = mutableStateListOf<Queued>()
    var flushing by mutableStateOf(false); private set
    /** Set when the website lists a newer version than the one installed. */
    var update by mutableStateOf<AppUpdate?>(null); private set
    private val flushLock = kotlinx.coroutines.sync.Mutex()

    fun init(ctx: Context) {
        prefs = ctx.getSharedPreferences("pin_dir", Context.MODE_PRIVATE)
        files = ctx.filesDir
        assets = ctx.assets
        lastSync = prefs.getLong("last_sync", 0)
        session = prefs.getString("s_user", null)?.let { Session(it, prefs.getString("s_name", it) ?: it, prefs.getString("s_role", "USER") ?: "USER") }
        runCatching {
            val saved = prefs.getString("basket", null)
            if (saved != null) Json.parseToJsonElement(saved).let { it as JsonArray }.forEach { e ->
                val o = e as JsonObject
                basket += Change(o.str("o"), o.str("kind"), o.str("name"), o.str("k"), o.strOrNull("newName"), o.strOrNull("beat"),
                    o.strOrNull("why"), o.str("type").ifBlank { "area" }, o.strOrNull("to"))
            }
        }
        runCatching {
            val f = File(files, "outbox.json")
            if (f.exists()) (Json.parseToJsonElement(f.readText()) as JsonArray).forEach { e ->
                val o = e as JsonObject
                outbox += Queued(o.str("id"), o.str("o"), o.str("name"), o.strOrNull("user"), o.bool("publish"),
                    o["rows"] as JsonArray, o.lng("at"), o.strOrNull("error"))
            }
        }
    }

    private fun saveOutbox() {
        val a = buildJsonArray {
            outbox.forEach { q ->
                add(buildJsonObject {
                    put("id", q.id); put("o", q.officeId); put("name", q.name); q.username?.let { put("user", it) }
                    put("publish", q.publish); put("rows", q.rows); put("at", q.at); q.error?.let { put("error", it) }
                })
            }
        }
        File(files, "outbox.json").writeText(a.toString())
    }

    /** No connection at all (as opposed to the server refusing the request). */
    private fun isOffline(e: Throwable) = e is java.io.IOException && e !is ApiException

    var lastOffice: String?
        get() = prefs.getString("last_office", null)
        set(v) { prefs.edit().putString("last_office", v).apply() }
    var myName: String
        get() = prefs.getString("my_name", "") ?: ""
        set(v) { prefs.edit().putString("my_name", v).apply() }
    fun beatFor(officeId: String) = prefs.getString("beat_$officeId", "") ?: ""
    fun setBeat(officeId: String, beat: String) = prefs.edit().putString("beat_$officeId", beat).apply()
    var myRequests: List<String>
        get() = (prefs.getString("mine", "") ?: "").split(",").filter { it.isNotBlank() }
        set(v) { prefs.edit().putString("mine", v.take(200).joinToString(",")).apply() }

    fun saveBasket() {
        val a = buildJsonArray {
            basket.forEach { c ->
                add(buildJsonObject {
                    put("o", c.officeId); put("kind", c.kind); put("name", c.name); put("k", c.k)
                    c.newName?.let { put("newName", it) }; c.beat?.let { put("beat", it) }; c.why?.let { put("why", it) }
                    put("type", c.type); c.toOfficeId?.let { put("to", it) }
                })
            }
        }
        prefs.edit().putString("basket", a.toString()).apply()
    }

    /* =====================================================================
       Loading: cached copy first (instant, offline), then the network.
       ===================================================================== */
    suspend fun load() {
        if (dir == null) withContext(Dispatchers.Default) {
            val cached = File(files, "locality-data.json")
            val text = if (cached.exists()) cached.readText() else assets.open("locality-data.json").bufferedReader().use { it.readText() }
            val d = runCatching { Directory.parse(text) }.getOrElse { Directory.parse(assets.open("locality-data.json").bufferedReader().use { it.readText() }) }
            File(files, "beats.json").takeIf { it.exists() }?.let { f -> runCatching { d.overlayBeats(parseRows(f.readText())) } }
            d.index(cachedRecords())
            withContext(Dispatchers.Main) { dir = d; version++ }
        }
        refresh()
    }

    private fun parseUpdate(t: String): AppUpdate? = runCatching {
        val o = Json.parseToJsonElement(t) as JsonObject
        val url = (o["url"] as? JsonPrimitive)?.content?.takeIf { it.startsWith(SITE) } ?: (SITE + "locality/android")
        AppUpdate(
            code = (o["versionCode"] as JsonPrimitive).content.toInt(),
            name = (o["versionName"] as? JsonPrimitive)?.content.orEmpty(),
            url = url,
            notes = (o["notes"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content }.orEmpty(),
        )
    }.getOrNull()

    private fun parseRows(t: String) = (Json.parseToJsonElement(t) as? JsonArray)?.mapNotNull { it as? JsonObject } ?: emptyList()
    private fun cachedRecords(): List<Record> = runCatching {
        parseRows(File(files, "records.json").readText()).map { Record.from(it) }
    }.getOrDefault(emptyList())

    suspend fun refresh() {
        if (syncing) return
        syncing = true
        try {
            var latest: AppUpdate? = null
            val ok = withContext(Dispatchers.IO) {
                coroutineScope {
                    val upd = async { runCatching { httpGet(UPDATE_URL) }.getOrNull() }
                    val data = async { runCatching { httpGet(DATA_URL) }.getOrNull() }
                    val recs = async { runCatching { Supabase.selectAll("app_locality_records", "select=*&order=verified_at_ms.asc,id.asc") }.getOrNull() }
                    val beats = async { runCatching { Supabase.select("app_delivery_beats", "select=office_name,beat_no,areas&order=office_name,beat_no") }.getOrNull() }
                    val text = data.await(); val r = recs.await(); val b = beats.await()
                    if (text != null && runCatching { Directory.parse(text) }.isSuccess) File(files, "locality-data.json").writeText(text)
                    if (r != null) File(files, "records.json").writeText(JsonArray(r).toString())
                    if (b != null && b.isNotEmpty()) File(files, "beats.json").writeText(JsonArray(b).toString())
                    latest = upd.await()?.let(::parseUpdate)
                    text != null || r != null
                }
            }
            latest?.let { update = it.takeIf { u -> u.code > com.karursdo.pincode.BuildConfig.VERSION_CODE } }
            online = ok
            if (ok) { lastSync = System.currentTimeMillis(); prefs.edit().putLong("last_sync", lastSync).apply() }
            rebuild()
            if (session != null) runCatching { openRequests = loadRequests("open").size }
        } finally { syncing = false }
        if (online && outbox.isNotEmpty()) flushOutbox()
    }

    private suspend fun rebuild() {
        val d = withContext(Dispatchers.Default) {
            val f = File(files, "locality-data.json")
            val text = if (f.exists()) f.readText() else assets.open("locality-data.json").bufferedReader().use { it.readText() }
            val d = Directory.parse(text)
            File(files, "beats.json").takeIf { it.exists() }?.let { runCatching { d.overlayBeats(parseRows(it.readText())) } }
            d.index(cachedRecords())
            d
        }
        dir = d; version++
    }

    private fun httpGet(url: String): String {
        val c = (URL(url).openConnection() as HttpURLConnection).apply { connectTimeout = 15000; readTimeout = 30000; useCaches = false }
        try {
            if (c.responseCode !in 200..299) throw java.io.IOException("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    }

    /* =====================================================================
       Staff sign-in (portal accounts in app_users, PBKDF2-HMAC-SHA256)
       ===================================================================== */
    sealed interface LoginResult { data object Ok : LoginResult; data class Fail(val msg: String) : LoginResult }

    suspend fun login(username: String, password: String): LoginResult = withContext(Dispatchers.IO) {
        val u = clean(username).lowercase()
        if (u.isEmpty() || password.isEmpty()) return@withContext LoginResult.Fail("Enter your username and password")
        val rows = try {
            Supabase.select("app_users", "username=eq.${enc(u)}&select=username,password_hash,salt,iterations,display_name,role,active")
        } catch (e: Exception) { return@withContext LoginResult.Fail(Supabase.friendly(e)) }
        val r = rows.firstOrNull() ?: return@withContext LoginResult.Fail("Wrong username or password")
        if (!r.bool("active")) return@withContext LoginResult.Fail("This account is disabled")
        val ok = verify(password, r.str("salt"), r.lng("iterations").toInt().takeIf { it > 0 } ?: 120000, r.str("password_hash"))
        if (!ok) return@withContext LoginResult.Fail("Wrong username or password")
        val s = Session(r.str("username"), r.str("display_name").ifBlank { r.str("username") }, r.str("role").ifBlank { "USER" })
        prefs.edit().putString("s_user", s.username).putString("s_name", s.displayName).putString("s_role", s.role).apply()
        withContext(Dispatchers.Main) { session = s }
        runCatching { val n = loadRequests("open").size; withContext(Dispatchers.Main) { openRequests = n } }
        LoginResult.Ok
    }

    fun logout() {
        prefs.edit().remove("s_user").remove("s_name").remove("s_role").apply()
        session = null; openRequests = 0
    }

    private fun verify(password: String, saltB64: String, iter: Int, expectedB64: String): Boolean {
        val salt = runCatching { Base64.decode(saltB64, Base64.NO_WRAP) }.getOrNull() ?: return false
        val expected = runCatching { Base64.decode(expectedB64, Base64.NO_WRAP) }.getOrNull() ?: return false
        return MessageDigest.isEqual(expected, pbkdf2(password, salt, iter))
    }
    private fun pbkdf2(password: String, salt: ByteArray, iter: Int): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, iter, 256)
        try { return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded } finally { spec.clearPassword() }
    }
    private fun enc(s: String) = java.net.URLEncoder.encode(s, "UTF-8")

    /* =====================================================================
       Submitting changes
       ===================================================================== */
    suspend fun send(changes: List<Change>, name: String, publishNow: Boolean): SendResult {
        val d = dir ?: return SendResult(0, false)
        val now = System.currentTimeMillis()
        val s = session
        val rows = changes.mapIndexed { i, c ->
            val o = d.off[c.officeId]!!
            val to = c.toOfficeId?.let { d.off[it] }
            val cur = c.kind == "modify" || c.kind == "delete" || c.kind == "correction"
            val prop = c.kind == "new" || c.kind == "firm" || c.kind == "modify"
            buildJsonObject {
                put("id", uid("LR")); put("kind", c.kind); put("locality", c.name); put("loc_key", c.k)
                put("current_office_id", if (cur) JsonPrimitive(o.id) else JsonNull)
                put("current_pin", if (cur) JsonPrimitive(o.p) else JsonNull)
                put("proposed_office_id", when { c.kind == "correction" -> JsonPrimitive(to?.id); prop -> JsonPrimitive(o.id); else -> JsonNull })
                put("proposed_pin", when { c.kind == "correction" -> JsonPrimitive(to?.p); prop -> JsonPrimitive(o.p); else -> JsonNull })
                put("new_name", c.newName?.let { JsonPrimitive(it) } ?: JsonNull)
                put("entry_type", if (c.type == "firm" || c.kind == "firm") "firm" else "area")
                put("beat", c.beat?.takeIf { it.isNotBlank() }?.let { JsonPrimitive(it) } ?: JsonNull)
                put("aliases", JsonArray(emptyList()))
                put("category", if (c.kind == "firm") JsonPrimitive(FIRM) else JsonNull)
                put("details", when (c.kind) {
                    "delete" -> c.why?.takeIf { it.isNotBlank() } ?: "Remove from ${o.n}"
                    "modify" -> "Rename \"${c.name}\" to \"${c.newName}\""
                    "correction" -> (c.why?.takeIf { it.isNotBlank() }?.let { "$it — " } ?: "") + "Move from ${o.n} to ${to?.n}"
                    else -> "Add to ${o.n}"
                })
                put("submitted_by", name); put("submitter_office", o.n)
                put("submitter_user", s?.username?.let { JsonPrimitive(it) } ?: JsonNull)
                put("status", "Submitted"); put("created_at_ms", now + i); put("updated_at_ms", now + i)
            }
        }
        val q = Queued(uid("LQ"), changes.first().officeId, name, s?.username, publishNow && s != null, JsonArray(rows), now)
        myRequests = rows.map { it.str("id") } + myRequests
        return try {
            SendResult(deliver(q), false)
        } catch (e: Exception) {
            if (!isOffline(e)) throw e
            outbox += q; saveOutbox(); online = false
            SendResult(0, true)
        }
    }

    /** Sends one batch: the requests, an audit line, then (signed-in staff only) publishes them. */
    private suspend fun deliver(q: Queued): Int {
        Supabase.upsert("app_locality_requests", q.rows)
        val s = session
        audit("submit", q.name + (q.username?.let { " [$it]" } ?: ""), null, q.officeId, null,
            buildJsonObject { put("count", q.count); put("source", "Android app") })
        var published = 0
        if (q.publish && s != null && s.username == q.username) for (r in q.reqs) { approve(r, "Entered and approved by ${s.actor}"); published++ }
        return published
    }

    /** Sends every saved batch, oldest first. Stops at the first sign of no connection; a batch the
     *  server refuses keeps its error and is tried again next time. Returns how many batches went. */
    suspend fun flushOutbox(): Int {
        if (outbox.isEmpty() || !flushLock.tryLock()) return 0
        flushing = true
        var sent = 0; var published = 0
        try {
            for (q in outbox.toList()) {
                try {
                    published += deliver(q); outbox.remove(q); sent++; online = true
                } catch (e: Exception) {
                    if (isOffline(e)) { online = false; break }
                    val i = outbox.indexOf(q); if (i >= 0) outbox[i] = q.copy(error = Supabase.friendly(e))
                }
                saveOutbox()
            }
        } finally { flushing = false; flushLock.unlock() }
        if (sent > 0) { lastFlush = sent; if (published > 0) afterReview() }
        return sent
    }
    /** Batches sent by the last automatic flush, for a one-time "sent" notice in the UI. */
    var lastFlush by mutableIntStateOf(0)

    /** Saved requests as review rows, so the office editor and duplicate check can show them. */
    fun savedFor(officeId: String): List<Req> = outbox.flatMap { it.reqs }.filter { it.currentOfficeId == officeId || it.proposedOfficeId == officeId }


    private suspend fun audit(action: String, actor: String, locKey: String?, officeId: String?, requestId: String?, detail: JsonElement?) {
        runCatching {
            Supabase.upsert("app_locality_audit", buildJsonObject {
                put("action", action); put("actor", actor)
                put("loc_key", locKey?.let { JsonPrimitive(it) } ?: JsonNull)
                put("office_id", officeId?.let { JsonPrimitive(it) } ?: JsonNull)
                put("request_id", requestId?.let { JsonPrimitive(it) } ?: JsonNull)
                put("detail", detail ?: JsonNull); put("at_ms", System.currentTimeMillis())
            })
        }
    }

    /* =====================================================================
       Review (any signed-in portal user)
       ===================================================================== */
    suspend fun loadRequests(group: String): List<Req> {
        val st = when (group) {
            "open" -> "&status=in.(Submitted,%22Under%20Review%22,%22Clarification%20Required%22)"
            "done" -> "&status=in.(Approved,Implemented)"
            "rejected" -> "&status=eq.Rejected"
            else -> ""
        }
        return Supabase.select("app_locality_requests", "select=*&order=created_at_ms.desc&limit=500$st").map { Req.from(it) }
    }

    suspend fun loadMine(): List<Req> {
        val ids = myRequests; if (ids.isEmpty()) return emptyList()
        return Supabase.select("app_locality_requests", "id=in.(${ids.take(150).joinToString(",") { enc(it) }})&select=*&order=created_at_ms.desc").map { Req.from(it) }
    }

    suspend fun officePending(officeId: String): List<Req> = runCatching {
        Supabase.select("app_locality_requests",
            "or=(proposed_office_id.eq.${enc(officeId)},current_office_id.eq.${enc(officeId)})&status=in.(Submitted,%22Under%20Review%22,%22Clarification%20Required%22)&select=*&order=created_at_ms.desc")
            .map { Req.from(it) }
    }.getOrDefault(emptyList())

    fun canApprove(r: Req) = when (r.kind) {
        "alias" -> true
        "modify" -> r.currentOfficeId != null && !r.newName.isNullOrBlank()
        "delete" -> r.currentOfficeId != null
        else -> r.proposedOfficeId != null
    }

    suspend fun approve(r: Req, note: String) {
        val s = session ?: throw IllegalStateException("Sign in first")
        val d = dir
        val now = System.currentTimeMillis()
        val recs = mutableListOf<JsonObject>()
        fun rec(action: String, office: String?, locality: String = r.locality, locKey: String = r.locKey, aliases: List<String> = r.aliases, remarks: String? = null, verifiedAt: Long = now) {
            recs += buildJsonObject {
                put("id", uid("LV")); put("action", action); put("locality", locality); put("loc_key", locKey)
                put("office_id", office?.let { JsonPrimitive(it) } ?: JsonNull)
                put("aliases", JsonArray(aliases.map { JsonPrimitive(it) }))
                put("category", (if (r.kind == "firm" || (r.kind in setOf("new", "missing") && Names.looksFirm(Names.tidy(r.locality)))) FIRM else r.category)?.let { JsonPrimitive(it) } ?: JsonNull)
                put("remarks", remarks?.let { JsonPrimitive(it) } ?: JsonNull)
                put("request_id", r.id); put("verified_by", s.actor); put("verified_at_ms", verifiedAt); put("active", true)
                put("beat", r.beat?.let { JsonPrimitive(it) } ?: JsonNull)
            }
        }
        val n = note.ifBlank { null }
        // sent as an area but clearly an addressee (school, bank, office…): published as an addressee
        val isFirm = r.kind == "firm" || r.category == FIRM || (r.kind in setOf("new", "missing") && Names.looksFirm(Names.tidy(r.locality)))
        // the name it is published under — same rules as the website (Names.kt ⇄ locality-names.js)
        val isPlace: (String) -> Boolean = { g -> d?.lbk?.get(key(g))?.live?.any { it.k != "firm" } == true }
        fun pub(raw: String?, officeId: String?): String =
            if (isFirm) Names.withPlace(raw, d?.off?.get(officeId), isPlace) else Names.area(raw)
        when (r.kind) {
            "alias" -> rec("alias", r.currentOfficeId, remarks = n)
            "delete" -> rec("retire", r.currentOfficeId, aliases = emptyList(), remarks = "Removed" + (r.details?.let { ": $it" } ?: "") + (n?.let { " — $it" } ?: ""))
            "modify" -> {
                val nn = pub(r.newName, r.proposedOfficeId ?: r.currentOfficeId)
                rec("retire", r.currentOfficeId, aliases = emptyList(), remarks = "Renamed to $nn")
                // Records apply in verified_at_ms, id order (ids are random), so the add is stamped
                // 1 ms after the retire — otherwise a beat-only or case-only edit, whose loc_key is
                // unchanged, could be retired after it was re-added and vanish from the directory.
                val nk = key(nn)
                rec("add", r.currentOfficeId, locality = nn, locKey = nk,
                    aliases = if (nk == r.locKey) r.aliases else listOf(r.locality) + r.aliases,
                    remarks = n, verifiedAt = now + 1)
            }
            else -> {
                if (r.kind == "correction" && r.currentOfficeId != null)
                    rec("retire", r.currentOfficeId, aliases = emptyList(), remarks = "Corrected to " + (d?.off?.get(r.proposedOfficeId)?.n ?: "") + (n?.let { " — $it" } ?: ""))
                val nm = pub(r.locality, r.proposedOfficeId); val nk = key(nm)
                rec("add", r.proposedOfficeId, locality = nm, locKey = nk,
                    aliases = if (nk == r.locKey) r.aliases else listOf(Names.tidy(r.locality)) + r.aliases, remarks = n)
            }
        }
        Supabase.upsert("app_locality_records", JsonArray(recs))
        Supabase.patch("app_locality_requests", "id=eq.${enc(r.id)}", buildJsonObject {
            put("status", "Implemented"); put("review_note", n ?: "Approved and published")
            put("reviewed_by", s.actor); put("reviewed_at_ms", now); put("updated_at_ms", now)
        })
        audit("approve", s.actor, r.locKey, r.proposedOfficeId ?: r.currentOfficeId, r.id, buildJsonObject {
            put("kind", r.kind); put("locality", r.locality); put("source", "Android app")
        })
    }

    suspend fun setStatus(r: Req, status: String, note: String) {
        val s = session ?: throw IllegalStateException("Sign in first")
        val now = System.currentTimeMillis()
        Supabase.patch("app_locality_requests", "id=eq.${enc(r.id)}", buildJsonObject {
            put("status", status); put("review_note", note.ifBlank { r.reviewNote ?: "" })
            put("reviewed_by", s.actor); put("reviewed_at_ms", now); put("updated_at_ms", now)
        })
        audit(status.lowercase().replace(' ', '_'), s.actor, r.locKey, null, r.id, buildJsonObject { put("status", status); put("note", note) })
    }

    suspend fun afterReview() {
        runCatching { openRequests = loadRequests("open").size }
        refresh()
    }

    /* =====================================================================
       Login accounts (Admin / ASP / PA only)
       ===================================================================== */
    suspend fun users(): List<AppUser> =
        Supabase.select("app_users", "select=username,display_name,role,active,must_change_password&order=username").map { AppUser.from(it) }

    private fun hashFields(password: String): JsonObject {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = pbkdf2(password, salt, 120000)
        return buildJsonObject {
            put("password_hash", Base64.encodeToString(hash, Base64.NO_WRAP))
            put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            put("iterations", 120000)
        }
    }

    suspend fun addUser(username: String, name: String, role: String, password: String, mustChange: Boolean) = withContext(Dispatchers.Default) {
        val u = clean(username).lowercase()
        require(Regex("^[a-z0-9._-]{3,32}$").matches(u)) { "Username: 3–32 letters, digits, . _ -" }
        require(password.length >= 6) { "Password must be at least 6 characters" }
        if (Supabase.select("app_users", "username=eq.${enc(u)}&select=username").isNotEmpty()) throw IllegalArgumentException("Username $u already exists")
        val now = System.currentTimeMillis()
        val row = buildJsonObject {
            put("username", u); put("display_name", clean(name).ifBlank { u }); put("role", role)
            put("active", true); put("must_change_password", mustChange)
            put("created_at", now); put("updated_at_ms", now)
            hashFields(password).forEach { (k, v) -> put(k, v) }
        }
        Supabase.upsert("app_users", JsonArray(listOf(row)))
        audit("user_add", session?.actor ?: "", null, null, null, buildJsonObject { put("username", u); put("role", role) })
    }

    suspend fun updateUser(username: String, name: String? = null, role: String? = null, active: Boolean? = null, password: String? = null, mustChange: Boolean? = null) =
        withContext(Dispatchers.Default) {
            if (password != null) require(password.length >= 6) { "Password must be at least 6 characters" }
            val v = buildJsonObject {
                name?.let { put("display_name", clean(it)) }; role?.let { put("role", it) }; active?.let { put("active", it) }
                mustChange?.let { put("must_change_password", it) }
                password?.let { hashFields(it).forEach { (k, x) -> put(k, x) } }
                put("updated_at_ms", System.currentTimeMillis())
            }
            Supabase.patch("app_users", "username=eq.${enc(username)}", v)
            audit("user_edit", session?.actor ?: "", null, null, null, buildJsonObject {
                put("username", username); role?.let { put("role", it) }; active?.let { put("active", it) }; if (password != null) put("password", "reset")
            })
        }

    suspend fun deleteUser(username: String) {
        Supabase.delete("app_users", "username=eq.${enc(username)}")
        audit("user_delete", session?.actor ?: "", null, null, null, buildJsonObject { put("username", username) })
    }
}

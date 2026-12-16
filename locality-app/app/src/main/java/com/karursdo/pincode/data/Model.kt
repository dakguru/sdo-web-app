package com.karursdo.pincode.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull

/* ---------- JSON access helpers (the dataset mixes numbers and strings) ---------- */
fun JsonObject.str(k: String): String = when (val e = this[k]) {
    null, is JsonNull -> ""
    is JsonPrimitive -> e.contentOrNull ?: ""
    else -> e.toString()
}
fun JsonObject.strOrNull(k: String): String? = str(k).ifBlank { null }
fun JsonObject.dbl(k: String): Double? = (this[k] as? JsonPrimitive)?.doubleOrNull
fun JsonObject.lng(k: String): Long = (this[k] as? JsonPrimitive)?.let { it.longOrNull ?: it.doubleOrNull?.toLong() } ?: 0L
fun JsonObject.bool(k: String): Boolean = (this[k] as? JsonPrimitive)?.let { it.booleanOrNull ?: (it.contentOrNull == "1") } ?: false
fun JsonObject.arr(k: String): List<JsonElement> = (this[k] as? JsonArray) ?: emptyList()
fun JsonObject.strList(k: String): List<String> = arr(k).mapNotNull { (it as? JsonPrimitive)?.contentOrNull }

/* ---------- directory model ---------- */
class Office(
    val id: String, val n: String, val t: String, val p: String, val pa: String, val sd: String,
    val d: String, val tk: String, val dl: String, val ad: String, val la: Double?, val lo: Double?,
    val ph: String, val pv: String,
) {
    val k = key(n)
    val pk = officeKey(n)
    var dv: String? = null            // delivery office for a non-delivery office
    val nonDelivery get() = dl == "ND"
    val typeLabel get() = TYPE_LABEL[t] ?: t
}

val TYPE_LABEL = mapOf("HO" to "Head Post Office", "SO" to "Sub Post Office", "BO" to "Branch Post Office")
val TYPE_ORDER = mapOf("HO" to 0, "SO" to 1, "BO" to 2)

data class Stamp(val by: String, val at: Long, val why: String? = null)

class Mapping(
    val o: String, val k: String, var s: String, val r: String,
    var b: String? = null, val lb: Boolean = false, val x: String? = null, val sp: String? = null,
) {
    var v: Stamp? = null
    var ret: Stamp? = null
    fun copy() = Mapping(o, k, s, r, b, lb, x, sp)
}

class Loc(val n: String, val k: String) {
    val al = mutableListOf<String>()
    var m = mutableListOf<Mapping>()
    var cat: String? = null
    var rem: String? = null
    // derived
    var live: List<Mapping> = emptyList()
    var ph = ""
    var ak: List<Pair<String, String>> = emptyList()
    var w: List<String> = emptyList()
    var offices: List<String> = emptyList()
    var pins: List<String> = emptyList()
    val verified get() = live.any { it.v != null }
}

class RawLoc(var n: String, val m: MutableList<Mapping>)

data class LocAtOffice(val loc: Loc, val m: Mapping)

data class Kind(val title: String, val desc: String)
val KIND = mapOf(
    "office" to Kind("Post office village", "The village / area the post office is named after"),
    "fixed" to Kind("Fixed village", "Fixed village in the BO village sorting list"),
    "unfixed" to Kind("Unfixed village", "Unfixed village in the BO village sorting list"),
    "village" to Kind("Village", "Village in the sub division sorting list"),
    "delivery" to Kind("Delivery area", "Delivery area in the SO delivery list"),
    "beat" to Kind("Postman beat area", "Delivery area of a postman beat"),
    "closed" to Kind("Area of a closed office", "The office here has closed; the area is now delivered by this office"),
    "added" to Kind("Area (added)", "Added through Add / Modify Area and approved"),
    "firm" to Kind("Addressee / Office / Firm", "Addressee, office or firm served by this post office"),
)
const val FIRM = "Addressee / Firm"

/* ---------- published records (app_locality_records) ---------- */
class Record(
    val id: String, val action: String, val locality: String, val locKey: String, val officeId: String?,
    val aliases: List<String>, val category: String?, val remarks: String?, val requestId: String?,
    val verifiedBy: String, val verifiedAt: Long, val active: Boolean, val beat: String?,
) {
    companion object {
        fun from(o: JsonObject) = Record(
            o.str("id"), o.str("action"), o.str("locality"), o.str("loc_key"), o.strOrNull("office_id"),
            o.strList("aliases"), o.strOrNull("category"), o.strOrNull("remarks"), o.strOrNull("request_id"),
            o.str("verified_by"), o.lng("verified_at_ms"), o.bool("active"), o.strOrNull("beat"),
        )
    }
}

/* ---------- requests (app_locality_requests) ---------- */
class Req(
    val id: String, val kind: String, val locality: String, val locKey: String,
    val currentOfficeId: String?, val proposedOfficeId: String?, val newName: String?, val beat: String?,
    val aliases: List<String>, val category: String?, val details: String?,
    val submittedBy: String, val submitterOffice: String?, val status: String,
    val reviewNote: String?, val reviewedBy: String?, val reviewedAt: Long, val createdAt: Long,
) {
    val open get() = status in OPEN_STATUSES
    companion object {
        fun from(o: JsonObject) = Req(
            o.str("id"), o.str("kind"), o.str("locality"), o.str("loc_key"),
            o.strOrNull("current_office_id"), o.strOrNull("proposed_office_id"), o.strOrNull("new_name"), o.strOrNull("beat"),
            o.strList("aliases"), o.strOrNull("category"), o.strOrNull("details"),
            o.str("submitted_by"), o.strOrNull("submitter_office"), o.str("status"),
            o.strOrNull("review_note"), o.strOrNull("reviewed_by"), o.lng("reviewed_at_ms"), o.lng("created_at_ms"),
        )
    }
}
val OPEN_STATUSES = setOf("Submitted", "Under Review", "Clarification Required")
val KIND_TITLE = mapOf(
    "correction" to "Move to another office", "new" to "New area", "missing" to "Missing area",
    "alias" to "Alternative name", "firm" to "New addressee / firm", "modify" to "Rename area", "delete" to "Remove area",
)

/* ---------- login accounts (app_users) ---------- */
class AppUser(
    val username: String, val displayName: String, val role: String, val active: Boolean, val mustChange: Boolean,
) {
    val isManager get() = role.uppercase() in MANAGER_ROLES
    companion object {
        fun from(o: JsonObject) = AppUser(
            o.str("username"), o.str("display_name").ifBlank { o.str("username") }, o.str("role").ifBlank { "USER" },
            o.bool("active"), o.bool("must_change_password"),
        )
    }
}
val MANAGER_ROLES = setOf("ADMIN", "ASP", "PA")
val ROLES = listOf(
    "ADMIN" to "Administrator", "ASP" to "Assistant Superintendent (ASP)", "PA" to "Postal Assistant (PA)",
    "MO" to "Mail Overseer (MO)", "SUPERVISOR" to "Supervisor", "USER" to "User",
)

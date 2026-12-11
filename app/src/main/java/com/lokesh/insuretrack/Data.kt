package com.lokesh.insuretrack

import android.content.Context
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.UUID

val FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy")
val TYPES = listOf("Two-wheeler", "Four-wheeler", "Other")

data class Policy(
    val id: String = UUID.randomUUID().toString(),
    val owner: String = "",
    val type: String = "Four-wheeler",
    val regNo: String = "",
    val insurer: String = "",
    val policyNo: String = "",
    val expiry: LocalDate = LocalDate.now().plusYears(1),
    val premium: String = "",
    val notes: String = ""
) {
    fun daysLeft(): Long = ChronoUnit.DAYS.between(LocalDate.now(), expiry)
}

fun typeIcon(t: String) = when (t) { "Two-wheeler" -> "🏍️"; "Four-wheeler" -> "🚗"; else -> "🚚" }

fun toast(ctx: Context, s: String) = Toast.makeText(ctx, s, Toast.LENGTH_SHORT).show()

object Store {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("insuretrack", Context.MODE_PRIVATE)

    fun load(ctx: Context): List<Policy> =
        runCatching { fromJson(prefs(ctx).getString("policies", "[]") ?: "[]") }.getOrDefault(emptyList())

    fun save(ctx: Context, list: List<Policy>) =
        prefs(ctx).edit().putString("policies", toJson(list)).apply()

    fun toJson(list: List<Policy>): String = JSONArray().apply {
        list.forEach { p ->
            put(JSONObject().apply {
                put("id", p.id); put("owner", p.owner); put("type", p.type); put("regNo", p.regNo)
                put("insurer", p.insurer); put("policyNo", p.policyNo); put("expiry", p.expiry.toString())
                put("premium", p.premium); put("notes", p.notes)
            })
        }
    }.toString(2)

    fun fromJson(raw: String): List<Policy> {
        val arr = JSONArray(raw)
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Policy(
                id = o.optString("id", UUID.randomUUID().toString()),
                owner = o.optString("owner"), type = o.optString("type", "Other"),
                regNo = o.optString("regNo"), insurer = o.optString("insurer"),
                policyNo = o.optString("policyNo"), expiry = LocalDate.parse(o.getString("expiry")),
                premium = o.optString("premium"), notes = o.optString("notes")
            )
        }
    }
}

package com.rehabbrace.app.model

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Permanent local storage for all mapped 3D pain hotspots.
 * Saved spots persist across app restarts and can be edited/deleted as pain reduces.
 */
object PainMarkerStore {
    private const val PREF = "e_rahab_pain_markers"
    private const val KEY = "markers_json"

    fun load(context: Context): List<PainMarker> {
        val raw = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .getString(KEY, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val side = runCatching { ArmSide.valueOf(o.getString("side")) }.getOrDefault(ArmSide.RIGHT)
                    add(
                        PainMarker(
                            id = o.getString("id"),
                            side = side,
                            region = o.getString("region"),
                            x = o.getDouble("x").toFloat(),
                            y = o.getDouble("y").toFloat(),
                            z = o.getDouble("z").toFloat(),
                            elbowAngleDeg = o.getDouble("elbow").toFloat(),
                            twistAngleDeg = o.getDouble("twist").toFloat(),
                            intensity = o.getInt("intensity"),
                            timestampMs = o.optLong("ts", System.currentTimeMillis()),
                        )
                    )
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun saveAll(context: Context, list: List<PainMarker>) {
        val arr = JSONArray()
        list.forEach { m ->
            arr.put(
                JSONObject()
                    .put("id", m.id)
                    .put("side", m.side.name)
                    .put("region", m.region)
                    .put("x", m.x.toDouble())
                    .put("y", m.y.toDouble())
                    .put("z", m.z.toDouble())
                    .put("elbow", m.elbowAngleDeg.toDouble())
                    .put("twist", m.twistAngleDeg.toDouble())
                    .put("intensity", m.intensity)
                    .put("ts", m.timestampMs)
            )
        }
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putString(KEY, arr.toString())
            .apply()
    }
}

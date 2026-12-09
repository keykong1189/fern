package com.vidlingo.core.diarization

import kotlin.math.sqrt

/**
 * Agglomerative clustering with centroid linkage and cosine distance,
 * mirroring pyannote 3.1 config (threshold 0.7046).
 *
 * Each unit is a solo-speech snippet with an L2-normalized embedding.
 * P1.4 adds [clusterLocal]: 15-minute windows with 3 clusters per window and
 * centroid-based ID alignment across windows. Short clips keep the original
 * global clustering, so the 30s / 3-speaker baseline is unchanged.
 */
class SpeakerClusterer(private val threshold: Float = 0.7046f) {

    data class Unit(val startMs: Int, val endMs: Int, val embedding: FloatArray)

    private class Cluster(val members: MutableList<Int>) {
        lateinit var centroid: FloatArray
    }

    /** Original global clustering. Long files use [clusterLocal] instead. */
    fun cluster(units: List<Unit>): IntArray = clusterWithLimit(units, MAX_LONG_SPEAKERS)

    /**
     * Windowed clustering: at most [maxPerWindow] speakers per [windowMs],
     * then align each window's cluster IDs to previously seen centroids.
     * This avoids a 1h37m global centroid swallowing minor speakers while
     * keeping IDs stable across windows.
     */
    fun clusterLocal(
        units: List<Unit>,
        windowMs: Long = 900_000L,
        maxPerWindow: Int = 3,
        mapThreshold: Float = 0.60f,
        localThreshold: Float = 0.65f,
    ): IntArray {
        if (units.isEmpty()) return IntArray(0)
        val localClusterer = SpeakerClusterer(localThreshold)
        val out = IntArray(units.size)
        val globalCentroids = mutableListOf<FloatArray>()
        val globalCounts = mutableListOf<Int>()
        var pos = 0L
        while (pos <= units.maxOf { it.startMs }.toLong()) {
            val end = pos + windowMs
            val indices = units.indices.filter { units[it].startMs >= pos && units[it].startMs < end }
            if (indices.isNotEmpty()) {
                val subset = indices.map { units[it] }
                val localIds = localClusterer.clusterWithLimit(subset, maxPerWindow, forceCap = true)
                val localCentroids = HashMap<Int, FloatArray>()
                val localCounts = HashMap<Int, Int>()
                for (i in indices.indices) {
                    val lab = localIds[i]
                    localCentroids.getOrPut(lab) { FloatArray(units[indices[i]].embedding.size) }
                    localCounts[lab] = (localCounts[lab] ?: 0) + 1
                    val e = units[indices[i]].embedding
                    val c = localCentroids[lab]!!
                    for (k in e.indices) c[k] += e[k]
                }
                for ((lab, c) in localCentroids) {
                    val n = localCounts[lab] ?: 1
                    for (k in c.indices) c[k] /= n
                    normalize(c)

                    var best = -1
                    var bestSim = Float.NEGATIVE_INFINITY
                    for (g in globalCentroids.indices) {
                        val sim = cosine(c, globalCentroids[g])
                        if (sim > bestSim) { bestSim = sim; best = g }
                    }
                    if (best < 0 || bestSim < mapThreshold) {
                        best = globalCentroids.size
                        globalCentroids += c.copyOf()
                        globalCounts += n
                    } else {
                        val old = globalCounts[best]
                        val merged = FloatArray(c.size) { k ->
                            (globalCentroids[best][k] * old + c[k] * n) / (old + n)
                        }
                        normalize(merged)
                        globalCentroids[best] = merged
                        globalCounts[best] = old + n
                    }
                    for (i in indices.indices) {
                        if (localIds[i] == lab) out[indices[i]] = best
                    }
                }
            }
            pos = end
        }
        return out
    }

    internal fun clusterWithLimit(
        units: List<Unit>,
        maxSpeakers: Int,
        forceCap: Boolean = false,
    ): IntArray {
        if (units.isEmpty()) return IntArray(0)
        if (units.size == 1) return intArrayOf(0)

        val clusters = MutableList(units.size) { i -> Cluster(mutableListOf(i)) }
        for (i in units.indices) clusters[i].centroid = units[i].embedding.copyOf()

        while (clusters.size > 1) {
            var bestI = -1
            var bestJ = -1
            var bestDist = Float.MAX_VALUE
            for (i in clusters.indices) {
                for (j in i + 1 until clusters.size) {
                    val d = 1f - cosine(clusters[i].centroid, clusters[j].centroid)
                    if (d < bestDist) {
                        bestDist = d
                        bestI = i
                        bestJ = j
                    }
                }
            }
            if (bestDist > threshold) break

            val a = clusters[bestI]
            val b = clusters[bestJ]
            val total = a.members.size + b.members.size
            val merged = FloatArray(a.centroid.size)
            for (k in merged.indices) {
                merged[k] = (a.centroid[k] * a.members.size + b.centroid[k] * b.members.size) / total
            }
            normalize(merged)
            a.members.addAll(b.members)
            a.centroid = merged
            clusters.removeAt(bestJ)
        }

        val result = IntArray(units.size)
        for (clusterId in clusters.indices) {
            for (unitIdx in clusters[clusterId].members) result[unitIdx] = clusterId
        }

        // P1.4 长片：单调阈值会裂出碎片簇；把最小簇逐个并入 embedding
        // 最近的保留簇。短片（30s/6 units）不触发，基准不变。
        if ((forceCap || units.size >= 40) && clusters.size > maxSpeakers) {
            val removed = HashSet<Int>()
            while (clusters.size - removed.size > maxSpeakers) {
                val active = clusters.indices.filter { it !in removed }
                val smallest = active.minByOrNull { clusters[it].members.size }!!
                val candidates = active.filter { it != smallest }
                // 逐 member 按自身 embedding 最近邻并入，而不是整簇按 centroid
                // 合并；后者会把小簇整体推向大簇，长片只剩一个 S1。
                for (unitIdx in clusters[smallest].members) {
                    var nearest = candidates.first()
                    var bestSim = Float.NEGATIVE_INFINITY
                    for (c in candidates) {
                        val sim = cosine(units[unitIdx].embedding, clusters[c].centroid)
                        if (sim > bestSim) { bestSim = sim; nearest = c }
                    }
                    result[unitIdx] = nearest
                }
                // 之前几轮并入 smallest 的 unit 也必须跟着迁移，否则最后
                // remap 时它们的旧 ID 已不在 survivors 里，会留下 -1。
                for (i in result.indices) {
                    if (result[i] == smallest) {
                        var nearest = candidates.first()
                        var bestSim = Float.NEGATIVE_INFINITY
                        for (c in candidates) {
                            val sim = cosine(units[i].embedding, clusters[c].centroid)
                            if (sim > bestSim) { bestSim = sim; nearest = c }
                        }
                        result[i] = nearest
                    }
                }
                removed += smallest
            }
            val order = clusters.indices.filter { it !in removed }
                .sortedBy { clusters[it].members.minOrNull() ?: Int.MAX_VALUE }
            val remap = IntArray(clusters.size) { -1 }
            order.forEachIndexed { newId, oldId -> remap[oldId] = newId }
            for (i in result.indices) result[i] = remap[result[i]]
        }
        return result
    }

    private fun normalize(v: FloatArray) {
        val norm = sqrt(v.sumOf { (it * it).toDouble() }).toFloat()
        if (norm > 1e-8f) for (k in v.indices) v[k] /= norm
    }

    private fun cosine(a: FloatArray, b: FloatArray): Float {
        var dot = 0f
        var na = 0f
        var nb = 0f
        for (i in a.indices) {
            dot += a[i] * b[i]
            na += a[i] * a[i]
            nb += b[i] * b[i]
        }
        val denom = sqrt(na.toDouble() * nb.toDouble()).toFloat()
        return if (denom > 1e-8f) dot / denom else 0f
    }

    private companion object {
        const val MAX_LONG_SPEAKERS = 4
    }
}

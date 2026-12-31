package com.haooz.softglass.shape

import androidx.compose.runtime.Immutable
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * 胶囊端头的精确几何（px），参数取自 [G2Continuity.createHorizontalCapsulePathSegments]。
 *
 * 局部系以端心为原点，x 指向形状内部，y 按中轴折叠为 `|y - 中心|`，只描述上半侧。
 * 轮廓为直边（`y = radius`）→ 肩部贝塞尔（[edgeX] → [arcStart]）→ 90° 圆弧
 * （[arcStart] → [arcEnd]，圆心在原点、半径 [radius]），两端点分别落在 45° 与中轴上。
 */
@Immutable
class G2CapsuleGeometry(
    /** 端头半径（= 短边一半）。 */
    val radius: Double,
    /** 直边与肩部贝塞尔的切点，相对端心的水平距离。 */
    val edgeX: Double,
    /** 肩部贝塞尔控制点。 */
    val c1: Point,
    val c2: Point,
    /** 圆弧靠肩部的一端（45°），另一端恒为 `(-radius, 0)`。 */
    val arcStart: Point,
    val arcEnd: Point,
    /** 长轴竖直，调用方需交换 x / y。 */
    val vertical: Boolean,
) {

    val radiusUniform: Float = radius.toFloat()

    val edgeUniform: Float = edgeX.toFloat()

    /** `float4 uCapBez`。 */
    val bezierUniform: FloatArray = floatArrayOf(
        c1.x.toFloat(), c1.y.toFloat(), c2.x.toFloat(), c2.y.toFloat(),
    )

    /** `float2 uCapA`。 */
    val arcStartUniform: FloatArray = floatArrayOf(arcStart.x.toFloat(), arcStart.y.toFloat())

    /** `float uCapAxis`：1 表示长轴竖直。 */
    val axisUniform: Float = if (vertical) 1f else 0f

    /**
     * 折叠系下的有符号距离（外正内负）；`(ax, bx)` 相对端心，`bx >= 0`。
     *
     * 与 shader 的 `capsuleEndSd` 逐项一致，供测试与无 GPU 环境使用。
     */
    fun distance(ax: Double, bx: Double, iterations: Int = 6): Double = signed(ax, bx, iterations).first

    /** 最近点处的外法线（折叠系）。 */
    fun normal(ax: Double, bx: Double, iterations: Int = 6): Pair<Double, Double> =
        signed(ax, bx, iterations).second

    /**
     * 世界系（控件中心为原点、y 向下）下的有符号距离，外正内负。
     *
     * 折叠系 x 指向内部、y 朝外，折回时仅翻转 x（`∂q.x/∂p.x = -sign(p.x)`、`∂q.y/∂p.y = +sign(p.y)`）；
     * 与 shader 的 `glassSd` 胶囊分支一致，供测试逐点校验。
     */
    fun worldDistance(px: Double, py: Double, halfLong: Double, iterations: Int = 6): Double {
        val (qx, qy) = fold(px, py, halfLong)
        return distance(qx, qy, iterations)
    }

    /** 世界系下的外法线；折回规则见 [worldDistance]。 */
    fun worldNormal(px: Double, py: Double, halfLong: Double, iterations: Int = 6): Pair<Double, Double> {
        val (qx, qy) = fold(px, py, halfLong)
        val (lx, ly) = normal(qx, qy, iterations)
        // 折叠系 → 世界系：翻转 x、保留 y；长轴竖直时交换两分量。
        val sx = if (vertical) py else px
        val sy = if (vertical) px else py
        val nx = if (sx < 0.0) lx else -lx
        val ny = if (sy < 0.0) -ly else ly
        return if (vertical) ny to nx else nx to ny
    }

    private fun fold(px: Double, py: Double, halfLong: Double): Pair<Double, Double> {
        val sx = if (vertical) py else px
        val sy = if (vertical) px else py
        return (halfLong - radius - kotlin.math.abs(sx)) to kotlin.math.abs(sy)
    }

    private fun signed(ax: Double, bx: Double, iterations: Int): Pair<Double, Pair<Double, Double>> {
        var best = Double.MAX_VALUE
        var bqx = 0.0
        var bqy = 0.0
        var nqx = 0.0
        var nqy = 0.0

        fun offer(qx: Double, qy: Double, nx: Double, ny: Double) {
            val d = hypot(ax - qx, bx - qy)
            if (d < best) {
                best = d; bqx = qx; bqy = qy; nqx = nx; nqy = ny
            }
        }

        // 直边：y = radius，法线朝外（+y）
        offer(max(ax, edgeX), radius, 0.0, 1.0)

        var cx = 0.0
        var cy = 0.0
        var tx = 0.0
        var ty = 0.0
        cubicHit(ax, bx, edgeX, radius, c1.x, c1.y, c2.x, c2.y, arcStart.x, arcStart.y, iterations) { px, py, dx, dy ->
            cx = px; cy = py; tx = dx; ty = dy
        }
        run {
            // 外法线为切线顺时针旋转 90°：(ty, -tx)
            val l = max(hypot(tx, ty), 1e-9)
            offer(cx, cy, ty / l, -tx / l)
        }

        val rr = max(hypot(ax, bx), 1e-9)
        val inSpan = (arcStart.x * bx - arcStart.y * ax) >= 0.0 &&
            (ax * arcEnd.y - bx * arcEnd.x) >= 0.0
        if (inSpan) {
            offer(ax / rr * radius, bx / rr * radius, ax / rr, bx / rr)
        } else {
            val toStart = hypot(ax - arcStart.x, bx - arcStart.y)
            val toEnd = hypot(ax - arcEnd.x, bx - arcEnd.y)
            if (toStart <= toEnd) offer(arcStart.x, arcStart.y, ax / rr, bx / rr)
            else offer(arcEnd.x, arcEnd.y, ax / rr, bx / rr)
        }

        val s = (ax - bqx) * nqx + (bx - bqy) * nqy
        return (if (s < 0.0) -1.0 else 1.0) * best to (nqx to nqy)
    }

    private inline fun cubicHit(
        qx: Double,
        qy: Double,
        p0x: Double,
        p0y: Double,
        p1x: Double,
        p1y: Double,
        p2x: Double,
        p2y: Double,
        p3x: Double,
        p3y: Double,
        iterations: Int,
        result: (Double, Double, Double, Double) -> Unit,
    ) {
        var t = 0.5
        repeat(iterations) {
            val mt = 1.0 - t
            val bx = mt * mt * mt * p0x + 3.0 * mt * mt * t * p1x + 3.0 * mt * t * t * p2x + t * t * t * p3x
            val by = mt * mt * mt * p0y + 3.0 * mt * mt * t * p1y + 3.0 * mt * t * t * p2y + t * t * t * p3y
            val d1x = 3.0 * (mt * mt * (p1x - p0x) + 2.0 * mt * t * (p2x - p1x) + t * t * (p3x - p2x))
            val d1y = 3.0 * (mt * mt * (p1y - p0y) + 2.0 * mt * t * (p2y - p1y) + t * t * (p3y - p2y))
            val d2x = 6.0 * (mt * (p2x - 2.0 * p1x + p0x) + t * (p3x - 2.0 * p2x + p1x))
            val d2y = 6.0 * (mt * (p2y - 2.0 * p1y + p0y) + t * (p3y - 2.0 * p2y + p1y))
            val f = (bx - qx) * d1x + (by - qy) * d1y
            val fp = d1x * d1x + d1y * d1y + (bx - qx) * d2x + (by - qy) * d2y
            if (fp < 1e-9) return@repeat
            t = (t - f / fp).coerceIn(0.0, 1.0)
        }
        val mt = 1.0 - t
        val bx = mt * mt * mt * p0x + 3.0 * mt * mt * t * p1x + 3.0 * mt * t * t * p2x + t * t * t * p3x
        val by = mt * mt * mt * p0y + 3.0 * mt * mt * t * p1y + 3.0 * mt * t * t * p2y + t * t * t * p3y
        val d1x = 3.0 * (mt * mt * (p1x - p0x) + 2.0 * mt * t * (p2x - p1x) + t * t * (p3x - p2x))
        val d1y = 3.0 * (mt * mt * (p1y - p0y) + 2.0 * mt * t * (p2y - p1y) + t * t * (p3y - p2y))
        result(bx, by, d1x, d1y)
    }
}

/**
 * 胶囊端头的精确距离场。
 *
 * 短边一半被半径占满时形状走 [Continuity.createRoundedRectanglePathSegments] 的胶囊拓扑，
 * 端头为「肩部贝塞尔 + 90° 圆弧 + 对称肩部」，单角场无法表达，此处按同一组剖面参数给出端头几何。
 */
object G2CapsuleField {

    /**
     * 由控件尺寸求端头几何；长轴取较长边，[vertical] 为真时需交换 x / y。
     *
     * 比例规则与 [G2Continuity.createHorizontalCapsulePathSegments] 一致，肩部放不下时退向圆形。
     */
    fun of(
        width: Float,
        height: Float,
        continuity: G2Continuity = Continuity.Default as G2Continuity,
    ): G2CapsuleGeometry {
        val halfW = width * 0.5
        val halfH = height * 0.5
        val vertical = halfH > halfW
        val halfLong = if (vertical) halfH else halfW
        val r = if (vertical) halfW else halfH
        val cap = continuity.capsuleProfile
        val ratio = if (r > 0.0) ((halfLong / r - 1.0) / cap.extendedFraction).coerceIn(0.0, 1.0) else 0.0
        val extFrac = cap.extendedFraction * ratio
        // 肩部收在圆弧自身曲率上，与 createHorizontalCapsulePathSegments 一致
        val bez = G2Profile(extFrac, cap.arcFraction, cap.bezierCurvatureScale, 1.0).baseBezier

        // 剖面系 (X 沿边、Y 自边向内) → 端心折叠系 (x 指向内部, y = 1 - Y)
        fun map(p: Point) = Point(-p.x * r, (1.0 - p.y) * r)

        return G2CapsuleGeometry(
            radius = r,
            edgeX = extFrac * r,
            c1 = map(bez.p1),
            c2 = map(bez.p2),
            arcStart = map(bez.p3),
            arcEnd = Point(-r, 0.0),
            vertical = vertical,
        )
    }

    /** 折叠系下的有符号距离场，依赖 `uCapEdge`/`uCapBez`/`uCapA`/`uCapR`。 */
    const val SDF_GLSL: String = """
float capsuleEndSdP(float2 q, float capR, float capEdge, float4 capBez, float2 capA, out float2 nrm) {
    float best = 1e20;
    float2 bq = float2(0.0);
    float2 bn = float2(0.0, 1.0);
    float r = capR;

    // 直边 y = r
    g2Offer(q, float2(max(q.x, capEdge), r), float2(0.0, 1.0), best, bq, bn);

    // 肩部贝塞尔：(capEdge, r) → capA
    float2 hit;
    float2 tan;
    g2CubicHit(q, float2(capEdge, r), capBez.xy, capBez.zw, capA, hit, tan);
    g2Offer(q, hit, float2(tan.y, -tan.x) / max(length(tan), 1e-6), best, bq, bn);

    // 端点圆弧：capA → (-r, 0)，圆心在端心
    float rr = max(length(q), 1e-6);
    float2 ae = float2(-r, 0.0);
    bool inSpan = (capA.x * q.y - capA.y * q.x) >= 0.0 &&
        (q.x * ae.y - q.y * ae.x) >= 0.0;
    if (inSpan) {
        g2Offer(q, q / rr * r, q / rr, best, bq, bn);
    } else if (length(q - capA) <= length(q - ae)) {
        g2Offer(q, capA, q / rr, best, bq, bn);
    } else {
        g2Offer(q, ae, q / rr, best, bq, bn);
    }

    nrm = bn;
    return dot(q - bq, bn) < 0.0 ? -best : best;
}

float capsuleEndSd(float2 q, out float2 nrm) {
    return capsuleEndSdP(q, uCapR, uCapEdge, uCapBez, uCapA, nrm);
}
"""
}

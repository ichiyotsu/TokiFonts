package com.haooz.softglass.shape

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Size
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 单个 G2 角在角部局部系下的精确几何。
 *
 * 局部系以角点为原点，[extentH] 沿水平边向内、[extentV] 沿垂直边向内，四角共用一份、`abs(p)` 折叠后对称。
 * 轮廓为直边 → [a1]/[a2] 贝塞尔 → 圆弧（[arcCenter]/[arcRadius]）→ [b1]/[b2] 贝塞尔 → 直边，
 * 与 [G2Continuity] 的 Path 逐点重合；贝塞尔方向与 Path 一致，外法线可由切线旋转 +90° 得到。
 */
@Immutable
class G2CornerGeometry(
    /** 沿水平边占用的长度（px）。 */
    val extentH: Double,
    /** 沿垂直边占用的长度（px）。 */
    val extentV: Double,
    /** 水平侧贝塞尔控制点。 */
    val a1: Point,
    val a2: Point,
    /** 水平侧贝塞尔终点，即圆弧起点。 */
    val aEnd: Point,
    /** 垂直侧贝塞尔控制点。 */
    val b1: Point,
    val b2: Point,
    /** 垂直侧贝塞尔起点，即圆弧终点。 */
    val bStart: Point,
    val arcCenter: Point,
    val arcRadius: Double,
) {

    /** `float2 uExt`。 */
    val extentUniform: FloatArray = floatArrayOf(extentH.toFloat(), extentV.toFloat())

    /** `float4 uBezA`。 */
    val bezierAUniform: FloatArray = floatArrayOf(
        a1.x.toFloat(), a1.y.toFloat(), a2.x.toFloat(), a2.y.toFloat(),
    )

    /** `float4 uBezB`。 */
    val bezierBUniform: FloatArray = floatArrayOf(
        b1.x.toFloat(), b1.y.toFloat(), b2.x.toFloat(), b2.y.toFloat(),
    )

    /** `float4 uEnds`：圆弧两端（水平侧终点、垂直侧起点）。 */
    val endsUniform: FloatArray = floatArrayOf(
        aEnd.x.toFloat(), aEnd.y.toFloat(), bStart.x.toFloat(), bStart.y.toFloat(),
    )

    /** `float4 uArc`：圆心 + 半径。 */
    val arcUniform: FloatArray = floatArrayOf(
        arcCenter.x.toFloat(), arcCenter.y.toFloat(), arcRadius.toFloat(), 0f,
    )

    /**
     * 角部局部系下的有符号距离；`(ax, bx)` 为到两条边的向内距离。
     *
     * 与 shader 的 `g2CornerSd` 逐项一致，供测试与无 GPU 环境使用。
     */
    fun distance(ax: Double, bx: Double, iterations: Int = 6): Double = signed(ax, bx, iterations).first

    /** 最近点处的外法线（角部局部系）。 */
    fun normal(ax: Double, bx: Double, iterations: Int = 6): Pair<Double, Double> =
        signed(ax, bx, iterations).second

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

        offer(max(ax, extentH), 0.0, 0.0, -1.0)
        offer(0.0, max(bx, extentV), -1.0, 0.0)

        val a0x = extentH
        val a0y = 0.0
        var cx = 0.0
        var cy = 0.0
        var tx = 0.0
        var ty = 0.0
        cubicHit(ax, bx, a0x, a0y, a1.x, a1.y, a2.x, a2.y, aEnd.x, aEnd.y, iterations) { px, py, dx, dy ->
            cx = px; cy = py; tx = dx; ty = dy
        }
        run {
            val l = max(hypot(tx, ty), 1e-9)
            offer(cx, cy, -ty / l, tx / l)
        }
        cubicHit(ax, bx, bStart.x, bStart.y, b1.x, b1.y, b2.x, b2.y, 0.0, extentV, iterations) { px, py, dx, dy ->
            cx = px; cy = py; tx = dx; ty = dy
        }
        run {
            val l = max(hypot(tx, ty), 1e-9)
            offer(cx, cy, -ty / l, tx / l)
        }

        val vx = ax - arcCenter.x
        val vy = bx - arcCenter.y
        val rr = max(hypot(vx, vy), 1e-9)
        val sx = aEnd.x - arcCenter.x
        val sy = aEnd.y - arcCenter.y
        val ex = bStart.x - arcCenter.x
        val ey = bStart.y - arcCenter.y
        val inSpan = (sx * vy - sy * vx) <= 0.0 && (vx * ey - vy * ex) <= 0.0
        if (inSpan) {
            offer(arcCenter.x + vx / rr * arcRadius, arcCenter.y + vy / rr * arcRadius, vx / rr, vy / rr)
        } else {
            val toA = hypot(ax - aEnd.x, bx - aEnd.y)
            val toB = hypot(ax - bStart.x, bx - bStart.y)
            if (toA <= toB) offer(aEnd.x, aEnd.y, vx / rr, vy / rr) else offer(bStart.x, bStart.y, vx / rr, vy / rr)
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
 * G2 圆角的精确距离场。
 *
 * 玻璃本体与描边/高光共用：轮廓、倒角宽度、法线与折射位移均由它给出，几何与 [G2Continuity] 的 Path 同源。
 */
object G2CornerField {

    /**
     * 由半径与控件尺寸求角部几何（px），比例规则与 [G2Continuity.createRoundedRectanglePathSegments] 一致。
     *
     * 仅覆盖圆角矩形：半径等于短边一半时 `Continuity` 改走胶囊拓扑，不属于单个角，调用方需自行避免。
     * 要求 `arcFraction < 1`；[G2Profile.RoundedRectangle] 为 5/9、[G2Profile.Capsule] 为 0，
     * 传 [G2Profile.Circular] 会使贝塞尔退化，场不可用。
     */
    fun of(
        radiusPx: Float,
        size: Size,
        continuity: G2Continuity = Continuity.Default as G2Continuity,
    ): G2CornerGeometry {
        val maxRadius = (min(size.width, size.height) * 0.5f).toDouble()
        val r = radiusPx.toDouble().coerceIn(0.0, maxRadius)
        val ext = continuity.profile.extendedFraction
        val centerX = size.width * 0.5
        val centerY = size.height * 0.5
        val ratioH = if (r > 0.0) ((centerX / r - 1.0) / ext).coerceIn(0.0, 1.0) else 1.0
        val ratioV = if (r > 0.0) ((centerY / r - 1.0) / ext).coerceIn(0.0, 1.0) else 1.0
        return build(r, ratioH, ratioV, continuity)
    }

    /**
     * 两侧都放得下完整圆角时的角部几何（`ratioH = ratioV = 1`），与控件尺寸无关。
     */
    fun fullCorner(
        radiusPx: Float,
        continuity: G2Continuity = Continuity.Default as G2Continuity,
    ): G2CornerGeometry = build(radiusPx.toDouble().coerceAtLeast(0.0), 1.0, 1.0, continuity)

    private fun build(
        r: Double,
        ratioH: Double,
        ratioV: Double,
        continuity: G2Continuity,
    ): G2CornerGeometry {
        val profile = continuity.profile
        val cap = continuity.capsuleProfile
        val ext = profile.extendedFraction
        val ratio = min(ratioH, ratioV)

        val extFrac = lerp(cap.extendedFraction, ext, ratio)
        val extH = r * (1.0 + extFrac * ratioH)
        val extV = r * (1.0 + extFrac * ratioV)
        val arcFrac = lerp(cap.arcFraction, profile.arcFraction, ratio)
        val arcKScale = 1.0 + (profile.arcCurvatureScale - 1.0) * ratio

        // 肩部收在圆弧自身曲率上，与 G2Continuity 同一不变式
        val bezH = G2Profile(extFrac * ratioH, arcFrac, arcKScale, arcKScale).baseBezier
        val bezV = G2Profile(extFrac * ratioV, arcFrac, arcKScale, arcKScale).baseBezier

        // 局部系 (u 向右、v 向下) → 角部系 (a = r(1-u), b = r·v)
        fun h(p: Point) = Point(r - p.x * r, p.y * r)
        fun v(p: Point) = Point(p.y * r, r - p.x * r)

        // 圆弧半径 r/k，圆心沿对角线朝角点偏移 r(1-1/k)，扫角以 45° 为中心
        val radiusScale = 1.0 / arcKScale
        val arcR = r * radiusScale
        val arcCx = r - r * (1.0 - radiusScale) / sqrt(2.0)
        val arcCorner = Point(arcCx, arcCx)
        val startAngle = -PI * 0.5 + PI * 0.25 * (1.0 - arcFrac)
        val sweep = PI * 0.5 * arcFrac
        fun arcPoint(angle: Double): Point {
            // 角部系 x 轴与局部系反向，角度取共轭。
            val a = PI - angle
            return Point(arcCorner.x + arcR * cos(a), arcCorner.y + arcR * sin(a))
        }

        val aEnd = arcPoint(startAngle)
        val bStart = arcPoint(startAngle + sweep)

        return G2CornerGeometry(
            extentH = extH,
            extentV = extV,
            a1 = h(bezH.p1),
            a2 = h(bezH.p2),
            aEnd = aEnd,
            b1 = v(bezV.p2),
            b2 = v(bezV.p1),
            bStart = bStart,
            arcCenter = arcCorner,
            arcRadius = arcR,
        )
    }

    /** 角部局部系的有符号距离场，依赖 `uExt`/`uBezA`/`uBezB`/`uEnds`/`uArc`。 */
    const val SDF_GLSL: String = """
float g2CornerSdP(float2 q, float2 ext, float4 bezA, float4 bezB, float4 ends, float4 arc, out float2 nrm) {
    float best = 1e20;
    float2 bq = float2(0.0);
    float2 bn = float2(0.0, -1.0);
    float2 n;

    g2Offer(q, float2(max(q.x, ext.x), 0.0), float2(0.0, -1.0), best, bq, bn);
    g2Offer(q, float2(0.0, max(q.y, ext.y)), float2(-1.0, 0.0), best, bq, bn);

    float2 hit;
    float2 tan;
    g2CubicHit(q, float2(ext.x, 0.0), bezA.xy, bezA.zw, ends.xy, hit, tan);
    n = float2(-tan.y, tan.x) / max(length(tan), 1e-6);
    g2Offer(q, hit, n, best, bq, bn);

    g2CubicHit(q, ends.zw, bezB.xy, bezB.zw, float2(0.0, ext.y), hit, tan);
    n = float2(-tan.y, tan.x) / max(length(tan), 1e-6);
    g2Offer(q, hit, n, best, bq, bn);

    float2 v = q - arc.xy;
    float rr = max(length(v), 1e-6);
    float2 vs = ends.xy - arc.xy;
    float2 ve = ends.zw - arc.xy;
    bool inSpan = (vs.x * v.y - vs.y * v.x) <= 0.0 && (v.x * ve.y - v.y * ve.x) <= 0.0;
    if (inSpan) {
        g2Offer(q, arc.xy + v / rr * arc.z, v / rr, best, bq, bn);
    } else if (length(q - ends.xy) <= length(q - ends.zw)) {
        g2Offer(q, ends.xy, v / rr, best, bq, bn);
    } else {
        g2Offer(q, ends.zw, v / rr, best, bq, bn);
    }

    nrm = bn;
    return dot(q - bq, bn) < 0.0 ? -best : best;
}

float g2CornerSd(float2 q, out float2 nrm) {
    return g2CornerSdP(q, uExt, uBezA, uBezB, uEnds, uArc, nrm);
}
"""
}

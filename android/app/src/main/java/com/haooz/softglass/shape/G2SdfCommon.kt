package com.haooz.softglass.shape

/**
 * [G2CornerField] 与 [G2CapsuleField] 共用的贝塞尔 / 最近点工具（GLSL）。
 *
 * 多个场拼进同一 shader 时重复定义会编译失败，需由调用方在拼接前引入一次。
 */
object G2SdfCommon {

    const val HELPERS_GLSL: String = """
float2 g2Cubic(float2 p0, float2 p1, float2 p2, float2 p3, float t) {
    float mt = 1.0 - t;
    return mt * mt * mt * p0 + 3.0 * mt * mt * t * p1 + 3.0 * mt * t * t * p2 + t * t * t * p3;
}

float2 g2CubicD1(float2 p0, float2 p1, float2 p2, float2 p3, float t) {
    float mt = 1.0 - t;
    return 3.0 * (mt * mt * (p1 - p0) + 2.0 * mt * t * (p2 - p1) + t * t * (p3 - p2));
}

float2 g2CubicD2(float2 p0, float2 p1, float2 p2, float2 p3, float t) {
    return 6.0 * ((1.0 - t) * (p2 - 2.0 * p1 + p0) + t * (p3 - 2.0 * p2 + p1));
}

void g2CubicHit(float2 q, float2 p0, float2 p1, float2 p2, float2 p3,
                out float2 hit, out float2 tan) {
    float t = 0.5;
    for (int i = 0; i < 6; i++) {
        float2 b = g2Cubic(p0, p1, p2, p3, t);
        float2 d1 = g2CubicD1(p0, p1, p2, p3, t);
        float2 d2 = g2CubicD2(p0, p1, p2, p3, t);
        float f = dot(b - q, d1);
        float fp = dot(d1, d1) + dot(b - q, d2);
        if (fp < 1e-6) { break; }
        t = clamp(t - f / fp, 0.0, 1.0);
    }
    hit = g2Cubic(p0, p1, p2, p3, t);
    tan = g2CubicD1(p0, p1, p2, p3, t);
}

void g2Offer(float2 q, float2 hit, float2 n, inout float best, inout float2 bq, inout float2 bn) {
    float d = length(q - hit);
    if (d < best) { best = d; bq = hit; bn = n; }
}
"""
}

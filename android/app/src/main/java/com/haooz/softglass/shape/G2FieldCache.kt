package com.haooz.softglass.shape

import androidx.compose.ui.geometry.Size

/**
 * 角部 / 端头几何的记忆化缓存（模块内部使用）。
 *
 * [G2CornerField.of] 与 [G2CapsuleField.of] 的结果只由尺寸与半径决定，但每次都要重跑三角函数、
 * 开方并分配十几个对象。玻璃面板除动画期间外尺寸稳定，逐绘制重算纯属重复劳动；这里按最近使用
 * 保留少量条目，命中时零分配，未命中才真正求值。
 *
 * 纯函数缓存：同一组入参必然得到同一个几何对象，数值与直接调用完全一致，只省掉重复求值。
 * 条目数按「一屏内同时存在的不同尺寸」取，满了就从最久未用的位置覆盖。
 */
internal object G2FieldCache {

    private const val MAX_ENTRIES = 8

    private val cornerRadius = FloatArray(MAX_ENTRIES)
    private val cornerWidth = FloatArray(MAX_ENTRIES)
    private val cornerHeight = FloatArray(MAX_ENTRIES)
    private val cornerValue = arrayOfNulls<G2CornerGeometry>(MAX_ENTRIES)
    private var cornerCount = 0
    private var cornerCursor = 0
    private var cornerHint = -1

    private val capsuleWidth = FloatArray(MAX_ENTRIES)
    private val capsuleHeight = FloatArray(MAX_ENTRIES)
    private val capsuleValue = arrayOfNulls<G2CapsuleGeometry>(MAX_ENTRIES)
    private var capsuleCount = 0
    private var capsuleCursor = 0
    private var capsuleHint = -1

    /** 等价于 `G2CornerField.of(radiusPx, Size(width, height))`（默认连续性）。 */
    fun corner(radiusPx: Float, width: Float, height: Float): G2CornerGeometry {
        // 同一面板连续绘制时几乎总命中这一条，避免线性扫描
        val hint = cornerHint
        if (hint >= 0 &&
            cornerRadius[hint] == radiusPx &&
            cornerWidth[hint] == width &&
            cornerHeight[hint] == height
        ) {
            return cornerValue[hint]!!
        }
        for (i in 0 until cornerCount) {
            if (cornerRadius[i] == radiusPx &&
                cornerWidth[i] == width &&
                cornerHeight[i] == height
            ) {
                cornerHint = i
                return cornerValue[i]!!
            }
        }
        val geometry = G2CornerField.of(radiusPx, Size(width, height))
        val slot = allocateCornerSlot()
        cornerRadius[slot] = radiusPx
        cornerWidth[slot] = width
        cornerHeight[slot] = height
        cornerValue[slot] = geometry
        cornerHint = slot
        return geometry
    }

    /** 等价于 `G2CapsuleField.of(width, height)`（默认连续性）。 */
    fun capsule(width: Float, height: Float): G2CapsuleGeometry {
        val hint = capsuleHint
        if (hint >= 0 && capsuleWidth[hint] == width && capsuleHeight[hint] == height) {
            return capsuleValue[hint]!!
        }
        for (i in 0 until capsuleCount) {
            if (capsuleWidth[i] == width && capsuleHeight[i] == height) {
                capsuleHint = i
                return capsuleValue[i]!!
            }
        }
        val geometry = G2CapsuleField.of(width, height)
        val slot = allocateCapsuleSlot()
        capsuleWidth[slot] = width
        capsuleHeight[slot] = height
        capsuleValue[slot] = geometry
        capsuleHint = slot
        return geometry
    }

    private fun allocateCornerSlot(): Int =
        if (cornerCount < MAX_ENTRIES) cornerCount++ else (cornerCursor++ % MAX_ENTRIES).also {
            // 游标推进时把提示位指向被覆盖的槽，避免提示位长期指向已失效条目（只影响性能，不影响正确性）
            if (cornerHint == it) cornerHint = -1
        }

    private fun allocateCapsuleSlot(): Int =
        if (capsuleCount < MAX_ENTRIES) capsuleCount++ else (capsuleCursor++ % MAX_ENTRIES).also {
            if (capsuleHint == it) capsuleHint = -1
        }
}

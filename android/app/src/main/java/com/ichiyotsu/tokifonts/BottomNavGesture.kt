package com.ichiyotsu.tokifonts

import kotlin.math.roundToInt

/** Physical pointer position -> centered logical slot, even for RTL. */
internal fun bottomNavSlot(x: Float, itemWidth: Float, count: Int, rtl: Boolean): Float {
    require(itemWidth > 0f && count > 0)
    val fromStart = if (rtl) itemWidth * count - x else x
    return (fromStart / itemWidth - .5f).coerceIn(0f, count - 1f)
}

internal fun bottomNavIndex(slot: Float, count: Int): Int = slot.roundToInt().coerceIn(0, count - 1)

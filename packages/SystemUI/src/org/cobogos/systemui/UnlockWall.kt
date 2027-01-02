/*
 * SPDX-FileCopyrightText: The CobogOS contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package org.cobogos.systemui

import android.R as AndroidR
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import com.android.internal.widget.LockPatternView
import org.cobogos.brise.resources.R as BriseR

/** The blocks of a wall [room] wide, with [count] in a row, and where each one starts and has its middle. */
internal class Wall(room: Float, count: Int, private val gap: Float) {
    val side = (room - (count - 1) * gap) / count

    fun start(index: Int) = index * (side + gap)

    fun middle(index: Int) = start(index) + side / 2
}

/**
 * The pattern, as a wall of blocks. Android's own view keeps the work, which is to follow the finger and
 * to say what it passed. Here is only how it is drawn: the blocks passed take the Accent, and a line
 * joins them.
 */
class UnlockWall(context: Context, attributes: AttributeSet?) : LockPatternView(context, attributes) {
    private val gap = resources.getDimension(BriseR.dimen.brise_tile_gap)
    private val radius = resources.getDimension(BriseR.dimen.brise_radius_control)
    private val innerRadius = resources.getDimension(BriseR.dimen.brise_radius_inner)
    private val accent = context.getColor(AndroidR.color.system_primary_container_dark)
    private val block = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
    private val joined = Path()
    private var told: OnPatternListener? = null
    private var passed: List<Cell> = emptyList()
    private var count = 3
    private var hidden = false
    private var dots = true

    init {
        super.setOnPatternListener(
            object : OnPatternListener {
                override fun onPatternStart(inputMode: InputMode) {
                    told?.onPatternStart(inputMode)
                }

                override fun onPatternCleared() {
                    passed = emptyList()
                    told?.onPatternCleared()
                }

                override fun onPatternCellAdded(pattern: List<Cell>, inputMode: InputMode) {
                    passed = pattern
                    told?.onPatternCellAdded(pattern, inputMode)
                }

                override fun onPatternDetected(pattern: List<Cell>, inputMode: InputMode, patternSize: Byte) {
                    told?.onPatternDetected(pattern, inputMode, patternSize)
                }
            }
        )
    }

    override fun setOnPatternListener(listener: OnPatternListener?) {
        told = listener
    }

    override fun setLockPatternSize(size: Byte) {
        super.setLockPatternSize(size)
        count = size.toInt()
        passed = emptyList()
    }

    /** The user chose that what is drawn is not shown. */
    override fun setInStealthMode(inStealthMode: Boolean) {
        super.setInStealthMode(inStealthMode)
        hidden = inStealthMode
    }

    override fun setVisibleDots(visibleDots: Boolean) {
        super.setVisibleDots(visibleDots)
        dots = visibleDots
    }

    /** A wrong pattern does not stay to be read: the wall is empty again, and shakes. */
    override fun setDisplayMode(displayMode: DisplayMode) {
        super.setDisplayMode(displayMode)
        if (displayMode == DisplayMode.Wrong) {
            clearPattern()
            Unlock.shake(this)
        }
    }

    override fun onDraw(canvas: Canvas) {
        val wall = Wall(width.toFloat(), count, gap)
        val shown = if (hidden) emptyList() else passed
        val dot = wall.side * DOT
        for (row in 0 until count) {
            for (column in 0 until count) {
                val on = shown.any { it.row == row && it.column == column }
                block.color = if (on) accent else Unlock.KEY
                canvas.square(wall.start(column), wall.start(row), wall.side, radius)
                if (!dots) continue
                block.color = if (on) Color.WHITE else EMPTY
                canvas.square(wall.middle(column) - dot / 2, wall.middle(row) - dot / 2, dot, innerRadius)
            }
        }
        if (shown.size < 2) return
        joined.rewind()
        shown.forEachIndexed { index, cell ->
            val x = wall.middle(cell.column)
            val y = wall.middle(cell.row)
            if (index == 0) joined.moveTo(x, y) else joined.lineTo(x, y)
        }
        line.strokeWidth = width * LINE
        canvas.drawPath(joined, line)
    }

    private fun Canvas.square(start: Float, top: Float, side: Float, corner: Float) =
        drawRoundRect(start, top, start + side, top + side, corner, corner, block)

    private companion object {
        /** The square in the middle of a block, and the line, as shares of the block and of the wall. */
        const val DOT = 0.26f
        const val LINE = 0.02f

        val EMPTY = Color.argb(0.45f, 1f, 1f, 1f)
    }
}

package com.myankey.ime

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.Rect
import android.util.AttributeSet
import android.util.TypedValue
import android.view.MotionEvent
import android.widget.FrameLayout
import android.widget.TextView
import kotlin.math.hypot

class SwipeKeyboardContainer @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    var isSwipeEnabled: Boolean = false
    var trailColor: Int = Color.parseColor("#007BFF")
        set(value) {
            field = value
            trailPaint.color = value
        }

    var onSwipeCompleted: ((List<Char>) -> Unit)? = null

    private val letterKeys = mutableListOf<Pair<TextView, () -> Char?>>()
    private val points = mutableListOf<PointF>()
    private val visitedChars = mutableListOf<Char>()

    private var downX = 0f
    private var downY = 0f
    private var startedOnLetterKey = false
    private var isSwiping = false
    private val tempRect = Rect()
    private val containerLocation = IntArray(2)
    private val keyLocation = IntArray(2)
    private val touchSlopPx = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, 22f, resources.displayMetrics
    )

    private val trailPath = Path()
    private val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = trailColor
        style = Paint.Style.STROKE
        strokeWidth = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 5.5f, resources.displayMetrics)
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        alpha = 185
    }

    fun registerLetterKey(view: TextView, charProvider: () -> Char?) {
        letterKeys.add(view to charProvider)
    }

    fun clearRegisteredKeys() {
        letterKeys.clear()
    }

    private fun findLetterAt(x: Float, y: Float): Char? {
        getLocationInWindow(containerLocation)
        val winX = containerLocation[0] + x.toInt()
        val winY = containerLocation[1] + y.toInt()
        for ((tv, provider) in letterKeys) {
            if (!tv.isShown) continue
            tv.getLocationInWindow(keyLocation)
            val left = keyLocation[0]
            val top = keyLocation[1]
            tempRect.set(left, top, left + tv.width, top + tv.height)
            if (tempRect.contains(winX, winY)) {
                return provider()
            }
        }
        return null
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (!isSwipeEnabled || letterKeys.isEmpty()) {
            return super.dispatchTouchEvent(ev)
        }

        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                isSwiping = false
                points.clear()
                visitedChars.clear()
                val ch = findLetterAt(ev.x, ev.y)
                startedOnLetterKey = ch != null
                if (ch != null) {
                    visitedChars.add(ch)
                    points.add(PointF(ev.x, ev.y))
                }
                return super.dispatchTouchEvent(ev)
            }
            MotionEvent.ACTION_MOVE -> {
                if (!startedOnLetterKey) {
                    return super.dispatchTouchEvent(ev)
                }
                val currentCh = findLetterAt(ev.x, ev.y)
                val dist = hypot(ev.x - downX, ev.y - downY)
                if (!isSwiping) {
                    val movedToDifferentKey = currentCh != null &&
                        visitedChars.isNotEmpty() &&
                        currentCh != visitedChars.first()
                    if (movedToDifferentKey && dist >= touchSlopPx) {
                        isSwiping = true
                        // Cancel the initial key press/popup cleanly
                        val cancelEvent = MotionEvent.obtain(ev).apply {
                            action = MotionEvent.ACTION_CANCEL
                        }
                        super.dispatchTouchEvent(cancelEvent)
                        cancelEvent.recycle()
                    }
                }
                if (isSwiping) {
                    points.add(PointF(ev.x, ev.y))
                    if (points.size > 48) {
                        points.removeAt(0)
                    }
                    if (currentCh != null && (visitedChars.isEmpty() || visitedChars.last() != currentCh)) {
                        visitedChars.add(currentCh)
                    }
                    invalidate()
                    return true
                }
                return super.dispatchTouchEvent(ev)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (isSwiping) {
                    val result = visitedChars.toList()
                    isSwiping = false
                    startedOnLetterKey = false
                    points.clear()
                    visitedChars.clear()
                    invalidate()
                    if (ev.actionMasked == MotionEvent.ACTION_UP && result.size >= 2) {
                        onSwipeCompleted?.invoke(result)
                    }
                    return true
                }
                startedOnLetterKey = false
                points.clear()
                visitedChars.clear()
                return super.dispatchTouchEvent(ev)
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)
        if (isSwiping && points.size >= 2) {
            trailPath.reset()
            trailPath.moveTo(points[0].x, points[0].y)
            for (i in 1 until points.size) {
                val prev = points[i - 1]
                val curr = points[i]
                val midX = (prev.x + curr.x) / 2f
                val midY = (prev.y + curr.y) / 2f
                trailPath.quadTo(prev.x, prev.y, midX, midY)
            }
            val last = points.last()
            trailPath.lineTo(last.x, last.y)
            canvas.drawPath(trailPath, trailPaint)
        }
    }
}

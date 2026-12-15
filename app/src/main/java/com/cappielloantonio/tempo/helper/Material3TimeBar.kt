package com.cappielloantonio.tempo.helper

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.TimeBar
import com.google.android.material.color.MaterialColors
import java.util.concurrent.CopyOnWriteArraySet
import kotlin.math.max
import kotlin.math.min

/**
 * Material 3 Expressive media progress bar implementing Media3 [TimeBar].
 * Features rounded pill tracks, a vertical pill handle with Material 3 thumb-track gaps,
 * a subtle buffered track, and an end stop indicator.
 */
@OptIn(UnstableApi::class)
class Material3TimeBar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr), TimeBar {

    private val listeners = CopyOnWriteArraySet<TimeBar.OnScrubListener>()

    private var duration: Long = C.TIME_UNSET
    private var position: Long = 0L
    private var bufferedPosition: Long = 0L
    private var scrubPosition: Long = 0L
    private var scrubbing: Boolean = false

    private val density = resources.displayMetrics.density
    private val trackHeightPx = 5f * density
    private val trackRadiusPx = trackHeightPx / 2f
    private val thumbWidthPx = 4f * density
    private val thumbHeightIdlePx = 20f * density
    private val thumbHeightActivePx = 26f * density
    private val thumbRadiusPx = thumbWidthPx / 2f
    private val thumbGapPx = 5f * density
    private val stopDotRadiusPx = 1.6f * density
    private val horizontalInsetPx = 8f * density
    private val minTouchHeightPx = (36f * density).toInt()

    private val activeColor = MaterialColors.getColor(this, com.google.android.material.R.attr.colorPrimary, 0xFF6750A4.toInt())
    private val inactiveColor = MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurfaceVariant, 0xFFE7E0EC.toInt())
    private val bufferedColor = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSecondaryContainer, 0xFF4A4458.toInt())

    private val playedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = activeColor
        style = Paint.Style.FILL
    }
    private val unplayedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = inactiveColor
        style = Paint.Style.FILL
    }
    private val bufferedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = (bufferedColor and 0x00FFFFFF) or (0x4D shl 24)
        style = Paint.Style.FILL
    }
    private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = activeColor
        style = Paint.Style.FILL
    }
    private val stopDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = (activeColor and 0x00FFFFFF) or (0x99 shl 24)
        style = Paint.Style.FILL
    }

    private val trackRect = RectF()
    private val thumbRect = RectF()

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredHeight = max(minTouchHeightPx, paddingTop + paddingBottom + (thumbHeightActivePx + 8f * density).toInt())
        val height = resolveSize(desiredHeight, heightMeasureSpec)
        val width = getDefaultSize(suggestedMinimumWidth, widthMeasureSpec)
        setMeasuredDimension(width, height)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val barLeft = paddingLeft + horizontalInsetPx
        val barRight = width - paddingRight - horizontalInsetPx
        val barWidth = barRight - barLeft
        if (barWidth <= 0f) return

        val centerY = height / 2f
        val top = centerY - trackHeightPx / 2f
        val bottom = centerY + trackHeightPx / 2f

        val safeDuration = if (duration > 0L && duration != C.TIME_UNSET) duration else 0L
        val currentPos = if (scrubbing) scrubPosition else position
        val progressFraction = if (safeDuration > 0L) (currentPos.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f) else 0f
        val bufferedFraction = if (safeDuration > 0L) (bufferedPosition.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f) else 0f

        val thumbCenterX = barLeft + barWidth * progressFraction
        val activeRight = min(barRight, thumbCenterX - thumbWidthPx / 2f - thumbGapPx)
        val inactiveLeft = max(barLeft, thumbCenterX + thumbWidthPx / 2f + thumbGapPx)

        // Inactive track (right side of thumb)
        if (barRight > inactiveLeft) {
            trackRect.set(inactiveLeft, top, barRight, bottom)
            canvas.drawRoundRect(trackRect, trackRadiusPx, trackRadiusPx, unplayedPaint)

            // Buffered portion on inactive track
            val bufferedX = barLeft + barWidth * bufferedFraction
            if (bufferedX > inactiveLeft) {
                trackRect.set(inactiveLeft, top, min(barRight, bufferedX), bottom)
                canvas.drawRoundRect(trackRect, trackRadiusPx, trackRadiusPx, bufferedPaint)
            }

            // Material 3 end stop indicator dot
            val dotX = barRight - trackRadiusPx
            if (dotX > inactiveLeft + stopDotRadiusPx * 2f) {
                canvas.drawCircle(dotX, centerY, stopDotRadiusPx, stopDotPaint)
            }
        }

        // Active played track (left side of thumb)
        if (activeRight > barLeft) {
            trackRect.set(barLeft, top, activeRight, bottom)
            canvas.drawRoundRect(trackRect, trackRadiusPx, trackRadiusPx, playedPaint)
        }

        // Material 3 vertical pill handle
        val thumbHeight = if (scrubbing) thumbHeightActivePx else thumbHeightIdlePx
        thumbRect.set(
            thumbCenterX - thumbWidthPx / 2f,
            centerY - thumbHeight / 2f,
            thumbCenterX + thumbWidthPx / 2f,
            centerY + thumbHeight / 2f
        )
        canvas.drawRoundRect(thumbRect, thumbRadiusPx, thumbRadiusPx, thumbPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled || duration <= 0L || duration == C.TIME_UNSET) {
            return false
        }
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                scrubbing = true
                scrubPosition = positionForX(event.x)
                for (listener in listeners) {
                    listener.onScrubStart(this, scrubPosition)
                }
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (scrubbing) {
                    scrubPosition = positionForX(event.x)
                    for (listener in listeners) {
                        listener.onScrubMove(this, scrubPosition)
                    }
                    invalidate()
                    return true
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (scrubbing) {
                    val canceled = event.actionMasked == MotionEvent.ACTION_CANCEL
                    if (!canceled) {
                        scrubPosition = positionForX(event.x)
                        position = scrubPosition
                    }
                    scrubbing = false
                    parent?.requestDisallowInterceptTouchEvent(false)
                    for (listener in listeners) {
                        listener.onScrubStop(this, scrubPosition, canceled)
                    }
                    invalidate()
                    return true
                }
            }
        }
        return super.onTouchEvent(event)
    }

    private fun positionForX(x: Float): Long {
        val barLeft = paddingLeft + horizontalInsetPx
        val barRight = width - paddingRight - horizontalInsetPx
        val barWidth = (barRight - barLeft).coerceAtLeast(1f)
        val fraction = ((x - barLeft) / barWidth).coerceIn(0f, 1f)
        return (duration * fraction).toLong()
    }

    override fun addListener(listener: TimeBar.OnScrubListener) {
        listeners.add(listener)
    }

    override fun removeListener(listener: TimeBar.OnScrubListener) {
        listeners.remove(listener)
    }

    override fun setKeyTimeIncrement(time: Long) = Unit

    override fun setKeyCountIncrement(count: Int) = Unit

    override fun setPosition(position: Long) {
        if (this.position != position) {
            this.position = position
            if (!scrubbing) invalidate()
        }
    }

    override fun setBufferedPosition(bufferedPosition: Long) {
        if (this.bufferedPosition != bufferedPosition) {
            this.bufferedPosition = bufferedPosition
            invalidate()
        }
    }

    override fun setDuration(duration: Long) {
        if (this.duration != duration) {
            this.duration = duration
            invalidate()
        }
    }

    override fun getPreferredUpdateDelay(): Long {
        val barWidth = (width - paddingLeft - paddingRight - 2 * horizontalInsetPx).toInt()
        return if (barWidth <= 0 || duration <= 0L || duration == C.TIME_UNSET) {
            Long.MAX_VALUE
        } else {
            duration / barWidth
        }
    }

    override fun setAdGroupTimesMs(adGroupTimesMs: LongArray?, playedAdGroups: BooleanArray?, adGroupCount: Int) = Unit
}

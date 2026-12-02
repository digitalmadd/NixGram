/*

 This is the source code of exteraGram for Android.

 We do not and cannot prevent the use of our code,
 but be respectful and credit the original author.

 Copyright @exteraGram, 2022-2026

 Licensed under the GNU GPL v. 3 or later, with the additional terms
 in ADDITIONAL_TERMS.md at the root of the repository.

*/

package com.exteragram.messenger.preferences.appearance.components;

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.TextPaint
import android.graphics.Typeface
import android.view.View

import com.exteragram.messenger.utils.ui.CustomFont
import org.telegram.ui.ActionBar.Theme

/**
 * Fake chat preview that renders the currently selected font, straight from a canvas.
 */
class FontPreviewCell(context: Context) : View(context) {

    var font: Typeface? = CustomFont.getRegular()
        set(value) {
            field = value
            invalidate()
        }

    private val density = resources.displayMetrics.density
    private val textSize = 13.5f * density
    private val lineHeight = textSize * 1.3f
    private val timeSize = 10f * density
    private val timeLineHeight = timeSize * 1.2f
    private val bubblePadding = 9f * density
    private val bubbleRadius = 18f * density
    private val senderGap = 6f * density

    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { isAntiAlias = true }
    private val timePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { isAntiAlias = true }
    private val senderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { isAntiAlias = true }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int): Int {
        val width = View.MeasureSpec.getSize(widthMeasureSpec)
        val height = if (View.MeasureSpec.getMode(heightMeasureSpec) == View.MeasureSpec.EXACTLY) {
            View.MeasureSpec.getSize(heightMeasureSpec)
        } else {
            (196 * density).toInt()
        }
        setMeasuredDimension(width, height)
        return width
    }

    override fun onDraw(canvas: Canvas) {
        val width = width
        val height = height
        val radius = bubbleRadius.coerceAtMost(height / 4f)
        val cardBounds = RectF(0f, 0f, width.toFloat(), height.toFloat())
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Theme.getColor(Theme.key_windowBackgroundWhite) }
        canvas.drawRoundRect(cardBounds, radius, radius, cardPaint)

        val typeface = font ?: Typeface.DEFAULT
        textPaint.typeface = typeface
        timePaint.typeface = typeface
        senderPaint.typeface = Typeface.create(typeface, Typeface.BOLD)
        textPaint.textSize = textSize
        timePaint.textSize = timeSize
        senderPaint.textSize = 11f * density

        val textColorIn = Theme.getColor(Theme.key_chat_messageTextIn)
        val textColorOut = Theme.getColor(Theme.key_chat_messageTextOut)
        val bubbleIn = Theme.getColor(Theme.key_chat_inBubble)
        val bubbleOut = Theme.getColor(Theme.key_chat_outBubble)
        val timeIn = Theme.getColor(Theme.key_chat_inTimeText)
        val timeOut = Theme.getColor(Theme.key_chat_outTimeText)
        val textPaintIn = textPaint.apply { color = textColorIn }
        val textPaintOut = textPaint.apply { color = textColorOut }
        val timePaintIn = timePaint.apply { color = timeIn }
        val timePaintOut = timePaint.apply { color = timeOut }

        val horizontalPadding = 14f * density
        val topPadding = 14f * density
        val bubbleMaxWidth = (width - horizontalPadding * 2 - 6f * density).coerceAtMost(width * 0.66f)

        var y = topPadding
        // Incoming bubble with its sender above.
        val senderText = "Боб Харрис"
        val incomingText = "Знаешь, который час?"
        val incomingTime = "12:43"
        val senderTextHeight = senderPaint.textSize * 1.25f
        canvas.drawText(
            senderText,
            horizontalPadding,
            y + senderTextHeight,
            senderPaint.apply { color = textColorIn }
        )
        y += senderTextHeight + senderGap
        val incomingHeight = bubbleHeight(incomingText, textPaintIn, bubbleMaxWidth)
        drawBubble(canvas, incomingText, horizontalPadding, y, bubbleMaxWidth, bubbleIn, textPaintIn, incomingTime, timePaintIn, timeIn)
        y += incomingHeight + 10f * density

        // Outgoing bubble.
        val outgoingText = "В Токио утро 😎"
        val outgoingTime = "12:43"
        val outgoingHeight = bubbleHeight(outgoingText, textPaintOut, bubbleMaxWidth)
        val outgoingWidth = bubbleWidth(outgoingText, textPaintOut, bubbleMaxWidth)
        drawBubble(
            canvas, outgoingText,
            width - horizontalPadding - outgoingWidth,
            y,
            bubbleMaxWidth,
            bubbleOut, textPaintOut,
            outgoingTime, timePaintOut, timeOut,
            outgoing = true
        )
    }

    private fun bubbleHeight(text: CharSequence, paint: Paint, maxWidth: Float): Float {
        val layout = android.text.StaticLayout(
            text,
            paint,
            maxWidth.toInt(),
            android.text.StaticLayout.Alignment.ALIGN_NORMAL,
            0f,
            lineHeight,
            true
        )
        return layout.getHeight().toFloat() + bubblePadding * 2 + timeLineHeight * 0.9f
    }

    private fun bubbleWidth(text: CharSequence, paint: Paint, maxWidth: Float): Float {
        val layout = android.text.StaticLayout(
            text,
            paint,
            maxWidth.toInt(),
            android.text.StaticLayout.Alignment.ALIGN_NORMAL,
            0f,
            lineHeight,
            true
        )
        return (layout.getLineWidth(0) + bubblePadding * 2).coerceAtLeast(50f * density).coerceAtMost(maxWidth)
    }

    private fun drawBubble(
        canvas: Canvas,
        text: CharSequence,
        x: Float,
        y: Float,
        maxWidth: Float,
        bubbleColor: Int,
        textPaint: Paint,
        time: String,
        timePaint: Paint,
        timeColor: Int,
        outgoing: Boolean = false,
    ) {
        val height = bubbleHeight(text, textPaint, maxWidth)
        val width = bubbleWidth(text, textPaint, maxWidth).coerceAtMost(maxWidth)
        val bounds = RectF(x, y, x + width, y + height)
        val bubblePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bubbleColor }
        canvas.drawRoundRect(bounds, bubbleRadius, bubbleRadius, bubblePaint)
        canvas.drawText(text, x + bubblePadding, y + bubblePadding + textPaint.textSize * 0.85f, textPaint)
        val timeX = (x + width - bubblePadding - timePaint.measureText(time, 0f, time.length.toFloat())).coerceAtLeast(x + bubblePadding)
        canvas.drawText(time, timeX, y + height - bubblePadding - timePaint.textSize * 0.85f, timePaint)
    }
}

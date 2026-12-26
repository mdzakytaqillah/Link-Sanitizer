package com.dt.linksanitizer.xml

import android.content.Context
import android.util.AttributeSet
import android.view.ViewGroup
import kotlin.math.max

/**
 * Lightweight wrapping ViewGroup for interactive URL block chips.
 * Avoids pulling in FlexboxLayout / Material Components in the XML variant.
 */
class FlowLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ViewGroup(context, attrs, defStyleAttr) {

    private val horizontalSpacingPx: Int = dpToPx(8)
    private val verticalSpacingPx: Int = dpToPx(8)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val widthMode = MeasureSpec.getMode(widthMeasureSpec)
        val availableWidth = if (widthMode == MeasureSpec.UNSPECIFIED) {
            Int.MAX_VALUE
        } else {
            MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight
        }

        var lineWidth = 0
        var lineHeight = 0
        var totalWidth = 0
        var totalHeight = 0

        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child.visibility == GONE) continue

            measureChild(child, widthMeasureSpec, heightMeasureSpec)
            val cw = child.measuredWidth
            val ch = child.measuredHeight

            if (lineWidth > 0 && lineWidth + horizontalSpacingPx + cw > availableWidth) {
                totalWidth = max(totalWidth, lineWidth)
                totalHeight += lineHeight + verticalSpacingPx
                lineWidth = cw
                lineHeight = ch
            } else {
                lineWidth = if (lineWidth == 0) cw else lineWidth + horizontalSpacingPx + cw
                lineHeight = max(lineHeight, ch)
            }
        }

        totalWidth = max(totalWidth, lineWidth) + paddingLeft + paddingRight
        totalHeight += lineHeight + paddingTop + paddingBottom

        setMeasuredDimension(
            resolveSize(totalWidth, widthMeasureSpec),
            resolveSize(totalHeight, heightMeasureSpec)
        )
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val maxWidth = r - l - paddingRight
        var x = paddingLeft
        var y = paddingTop
        var lineHeight = 0

        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child.visibility == GONE) continue

            val cw = child.measuredWidth
            val ch = child.measuredHeight

            if (x > paddingLeft && x + cw > maxWidth) {
                x = paddingLeft
                y += lineHeight + verticalSpacingPx
                lineHeight = 0
            }

            child.layout(x, y, x + cw, y + ch)
            x += cw + horizontalSpacingPx
            lineHeight = max(lineHeight, ch)
        }
    }

    private fun dpToPx(dp: Int): Int {
        return (dp * resources.displayMetrics.density).toInt()
    }
}

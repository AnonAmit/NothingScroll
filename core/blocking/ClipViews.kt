package dev.nothingscroll

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.Button
import android.widget.FrameLayout
import android.widget.TextView
import kotlin.math.abs

/**
 * The visible lock owns the complete touch stream. Nothing is sent to the player.
 * The first vertical drag counts once, regardless of the number of move events.
 */
@SuppressLint("ViewConstructor", "ClickableViewAccessibility")
internal class ClipLock(context: Context, onBack: () -> Unit, private val onSwipe: () -> Unit) :
    FrameLayout(context) {
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var downY = 0f
    private var tracking = false

    init {
        val scale = resources.displayMetrics.density
        val pad = (16 * scale).toInt()
        val badge = Button(context).apply {
            text = "‹  Back    ·    One clip    ·    Swipes off"
            contentDescription = "Back. One clip is playing. Player taps and swipes are locked."
            isAllCaps = false
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(pad, pad / 2, pad, pad / 2)
            minimumHeight = 3 * pad
            background = GradientDrawable().apply {
                setColor(0xe6191919.toInt())
                cornerRadius = 28 * scale
                setStroke(scale.toInt().coerceAtLeast(1), 0xff666666.toInt())
            }
            setOnClickListener { onBack() }
        }
        addView(badge, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
            topMargin = (40 * scale).toInt()
            leftMargin = pad
            rightMargin = pad
        })
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downY = event.y; tracking = true }
            MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP -> {
                if (tracking && abs(event.y - downY) > slop) {
                    tracking = false
                    onSwipe()
                }
                if (event.actionMasked == MotionEvent.ACTION_UP) tracking = false
            }
            MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> tracking = false
        }
        return true
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean =
        event.actionMasked == MotionEvent.ACTION_SCROLL || super.onGenericMotionEvent(event)
}

/** A shelf gesture can only request a single scroll of the underlying Home list. */
@SuppressLint("ViewConstructor", "AppCompatCustomView")
internal class ShelfCover(context: Context, onTap: () -> Unit, var scroll: (Boolean) -> Unit) :
    TextView(context) {
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var startY = 0f
    private var startX = 0f
    private var tracking = false
    private var moved = false

    init {
        gravity = Gravity.CENTER
        textSize = 13f
        setTextColor(0xffababab.toInt())
        setBackgroundColor(0xff121212.toInt())
        setOnClickListener { onTap() }
    }

    override fun performClick(): Boolean = super.performClick()

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startY = event.y
                startX = event.x
                tracking = true
                moved = false
            }
            MotionEvent.ACTION_MOVE -> {
                if (abs(event.y - startY) > slop || abs(event.x - startX) > slop) moved = true
            }
            MotionEvent.ACTION_UP -> if (tracking) {
                tracking = false
                val dy = event.y - startY
                val dx = event.x - startX
                if (abs(dy) > 2 * slop && abs(dy) > abs(dx)) scroll(dy < 0)
                else if (!moved && abs(dy) <= slop && abs(dx) <= slop) performClick()
            }
            MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> tracking = false
        }
        return true
    }
}

/** A quiet lock glyph distinguishes a protected cell from a broken black tab. */
@SuppressLint("ViewConstructor")
internal class TabCover(context: Context, onTap: () -> Unit) : View(context) {
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xffababab.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 1.7f
        strokeCap = Paint.Cap.ROUND
    }
    init {
        setBackgroundColor(0xff101010.toInt())
        contentDescription = context.getString(R.string.tab_hidden)
        setOnClickListener { onTap() }
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val scale = minOf(resources.displayMetrics.density, minOf(width,height)/28f)
        canvas.save()
        canvas.translate(width/2f,height/2f)
        canvas.scale(scale,scale)
        canvas.drawRoundRect(-7f,-2f,7f,9f,2f,2f,ink)
        canvas.drawArc(-4f,-10f,4f,0f,180f,180f,false,ink)
        canvas.drawLine(-4f,-5f,-4f,-2f,ink)
        canvas.drawLine(4f,-5f,4f,-2f,ink)
        canvas.drawLine(0f,2.5f,0f,4.5f,ink)
        canvas.restore()
    }
}

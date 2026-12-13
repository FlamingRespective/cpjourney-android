package net.cpjourney.play

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat

/**
 * Virtual controls overlay for mobile gameplay.
 * Provides a virtual joystick and action buttons.
 */
class ControlsOverlay @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    // Joystick properties
    private var joystickCenterX = 0f
    private var joystickCenterY = 0f
    private var joystickRadius = 120f
    private var joystickKnobRadius = 50f
    private var joystickActive = false
    private var joystickPointerId = -1
    private var knobOffsetX = 0f
    private var knobOffsetY = 0f

    // Action buttons (A, B, X, Y)
    private var buttonRadius = 60f
    private var buttonSpacing = 30f
    private var buttons = mutableListOf<ActionButton>()
    private var activeButtonPointers = mutableMapOf<Int, Int>() // pointerId -> buttonIndex

    // Paint objects
    private val backgroundPaint = Paint().apply {
        isAntiAlias = true
        color = ContextCompat.getColor(context, R.color.controls_bg)
        alpha = 180
    }
    private val joystickBasePaint = Paint().apply {
        isAntiAlias = true
        color = ContextCompat.getColor(context, R.color.joystick_base)
        alpha = 150
    }
    private val joystickKnobPaint = Paint().apply {
        isAntiAlias = true
        color = ContextCompat.getColor(context, R.color.joystick_knob)
        alpha = 220
    }
    private val buttonPaint = Paint().apply {
        isAntiAlias = true
        color = ContextCompat.getColor(context, R.color.button_bg)
        alpha = 180
    }
    private val buttonPressedPaint = Paint().apply {
        isAntiAlias = true
        color = ContextCompat.getColor(context, R.color.button_pressed)
        alpha = 255
    }
    private val buttonTextPaint = Paint().apply {
        isAntiAlias = true
        color = ContextCompat.getColor(context, R.color.button_text)
        textSize = 28f
        textAlign = Paint.Align.CENTER
    }

    // Callback for control events
    private var controlListener: ControlListener? = null

    interface ControlListener {
        fun onJoystickMove(x: Float, y: Float) // -1 to 1 range
        fun onJoystickRelease()
        fun onButtonPress(buttonIndex: Int)
        fun onButtonRelease(buttonIndex: Int)
    }

    fun setControlListener(listener: ControlListener?) {
        controlListener = listener
    }

    init {
        setupButtons()
    }

    private fun setupButtons() {
        // Define action buttons: A (jump/interact), B (cancel/back), X (action), Y (special)
        buttons = mutableListOf(
            ActionButton("A", 0), // Jump / Interact
            ActionButton("B", 1), // Cancel / Back
            ActionButton("X", 2), // Action / Throw
            ActionButton("Y", 3)  // Special / Emote
        )
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)

        // Position joystick on bottom-left
        val padding = 40f
        joystickCenterX = padding + joystickRadius
        joystickCenterY = h - padding - joystickRadius

        // Position buttons on bottom-right in a diamond layout
        val startX = w - padding - buttonRadius
        val startY = h - padding - buttonRadius

        // Diamond formation for 4 buttons
        buttons.forEachIndexed { index, button ->
            when (index) {
                0 -> { // A - bottom
                    button.x = startX
                    button.y = startY
                }
                1 -> { // B - left
                    button.x = startX - buttonRadius * 2 - buttonSpacing
                    button.y = startY - buttonRadius - buttonSpacing / 2
                }
                2 -> { // X - right
                    button.x = startX + buttonRadius * 2 + buttonSpacing
                    button.y = startY - buttonRadius - buttonSpacing / 2
                }
                3 -> { // Y - top
                    button.x = startX
                    button.y = startY - buttonRadius * 2 - buttonSpacing
                }
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        // Draw joystick base
        canvas.drawCircle(joystickCenterX, joystickCenterY, joystickRadius, joystickBasePaint)

        // Draw joystick knob
        val knobX = joystickCenterX + knobOffsetX
        val knobY = joystickCenterY + knobOffsetY
        canvas.drawCircle(knobX, knobY, joystickKnobRadius, joystickKnobPaint)

        // Draw action buttons
        buttons.forEachIndexed { index, button ->
            val paint = if (button.pressed) buttonPressedPaint else buttonPaint
            canvas.drawCircle(button.x, button.y, buttonRadius, paint)

            // Draw button label
            canvas.drawText(
                button.label,
                button.x,
                button.y + buttonTextPaint.textSize / 3,
                buttonTextPaint
            )
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val action = event.actionMasked
        val pointerIndex = event.actionIndex
        val pointerId = event.getPointerId(pointerIndex)
        val x = event.getX(pointerIndex)
        val y = event.getY(pointerIndex)

        when (action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                // Check joystick
                if (!joystickActive && isInJoystick(x, y)) {
                    joystickActive = true
                    joystickPointerId = pointerId
                    updateJoystick(x, y)
                    return true
                }

                // Check buttons
                buttons.forEachIndexed { index, button ->
                    if (isInButton(x, y, button)) {
                        button.pressed = true
                        activeButtonPointers[pointerId] = index
                        controlListener?.onButtonPress(index)
                        // Haptic feedback
                        performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
                        invalidate()
                        return true
                    }
                }
            }

            MotionEvent.ACTION_MOVE -> {
                // Handle joystick movement
                if (joystickActive) {
                    val ptrIndex = event.findPointerIndex(joystickPointerId)
                    if (ptrIndex >= 0) {
                        val moveX = event.getX(ptrIndex)
                        val moveY = event.getY(ptrIndex)
                        updateJoystick(moveX, moveY)
                    }
                }

                // Handle button drag (cancel if moved out)
                activeButtonPointers.forEach { (ptrId, btnIndex) ->
                    val ptrIdx = event.findPointerIndex(ptrId)
                    if (ptrIdx >= 0) {
                        val moveX = event.getX(ptrIdx)
                        val moveY = event.getY(ptrIdx)
                        val button = buttons[btnIndex]
                        if (!isInButton(moveX, moveY, button)) {
                            // Moved out of button - cancel
                            button.pressed = false
                            controlListener?.onButtonRelease(btnIndex)
                        }
                    }
                }
                invalidate()
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                // Release joystick
                if (joystickActive && pointerId == joystickPointerId) {
                    joystickActive = false
                    joystickPointerId = -1
                    knobOffsetX = 0f
                    knobOffsetY = 0f
                    controlListener?.onJoystickRelease()
                    invalidate()
                    return true
                }

                // Release buttons
                activeButtonPointers.remove(pointerId)?.let { btnIndex ->
                    buttons[btnIndex].pressed = false
                    controlListener?.onButtonRelease(btnIndex)
                    invalidate()
                    return true
                }
            }
        }

        return super.onTouchEvent(event)
    }

    private fun isInJoystick(x: Float, y: Float): Boolean {
        val dx = x - joystickCenterX
        val dy = y - joystickCenterY
        return dx * dx + dy * dy <= joystickRadius * joystickRadius
    }

    private fun isInButton(x: Float, y: Float, button: ActionButton): Boolean {
        val dx = x - button.x
        val dy = y - button.y
        return dx * dx + dy * dy <= buttonRadius * buttonRadius
    }

    private fun updateJoystick(x: Float, y: Float) {
        var dx = x - joystickCenterX
        var dy = y - joystickCenterY
        val distance = Math.hypot(dx.toDouble(), dy.toDouble()).toFloat()

        if (distance > joystickRadius - joystickKnobRadius) {
            val angle = Math.atan2(dy.toDouble(), dx.toDouble())
            dx = (Math.cos(angle) * (joystickRadius - joystickKnobRadius)).toFloat()
            dy = (Math.sin(angle) * (joystickRadius - joystickKnobRadius)).toFloat()
        }

        knobOffsetX = dx
        knobOffsetY = dy

        // Normalize to -1 to 1 range
        val normalizedX = dx / (joystickRadius - joystickKnobRadius)
        val normalizedY = dy / (joystickRadius - joystickKnobRadius)

        controlListener?.onJoystickMove(normalizedX, normalizedY)
        invalidate()
    }

    /**
     * Show or hide controls with animation.
     */
    fun setControlsVisible(visible: Boolean, animated: Boolean = true) {
        if (animated) {
            animate().alpha(if (visible) 1f else 0f).duration = 200
        } else {
            alpha = if (visible) 1f else 0f
        }
        isClickable = visible
    }

    /**
     * Action button data class.
     */
    private data class ActionButton(
        val label: String,
        val index: Int,
        var x: Float = 0f,
        var y: Float = 0f,
        var pressed: Boolean = false
    )
}
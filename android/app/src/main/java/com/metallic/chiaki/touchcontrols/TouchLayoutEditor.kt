// SPDX-License-Identifier: LicenseRef-AGPL-3.0-only-OpenSSL

package com.metallic.chiaki.touchcontrols

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration

internal object TouchLayoutPreferences
{
	private const val PREFS_NAME = "touch_controls_layout"

	private fun prefs(context: Context) =
		context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

	private fun key(view: View, axis: String) = "${view.id}_$axis"

	fun load(context: Context, views: List<View>)
	{
		val prefs = prefs(context)
		for(view in views)
		{
			view.translationX = prefs.getFloat(key(view, "x"), 0f)
			view.translationY = prefs.getFloat(key(view, "y"), 0f)
			view.scaleX = prefs.getFloat(key(view, "scale_x"), 1f)
			view.scaleY = prefs.getFloat(key(view, "scale_y"), 1f)
			view.alpha = prefs.getFloat(key(view, "alpha"), 1f)
			setTrueOpacity(view, prefs.getBoolean(key(view, "opaque"), false))
		}
	}

	fun save(context: Context, views: List<View>)
	{
		val editor = prefs(context).edit()
		for(view in views)
		{
			putOrRemove(editor, key(view, "x"), view.translationX)
			putOrRemove(editor, key(view, "y"), view.translationY)
			putOrRemove(editor, key(view, "scale_x"), view.scaleX, 1f)
			putOrRemove(editor, key(view, "scale_y"), view.scaleY, 1f)
			putOrRemove(editor, key(view, "alpha"), view.alpha, 1f)
			putOrRemove(editor, key(view, "opaque"), isTrueOpaque(view))
		}
		editor.apply()
	}

	fun clear(context: Context, views: List<View>)
	{
		prefs(context).edit().clear().apply()
		for(view in views)
		{
			view.translationX = 0f
			view.translationY = 0f
			view.scaleX = 1f
			view.scaleY = 1f
			view.alpha = 1f
			setTrueOpacity(view, false)
		}
	}

	private fun putOrRemove(editor: SharedPreferences.Editor, key: String, value: Float, default: Float = 0f)
	{
		if(value == default)
			editor.remove(key)
		else
			editor.putFloat(key, value)
	}

	private fun putOrRemove(editor: SharedPreferences.Editor, key: String, value: Boolean, default: Boolean = false)
	{
		if(value == default)
			editor.remove(key)
		else
			editor.putBoolean(key, value)
	}
}

internal class TouchLayoutOverlay(context: Context, private val controls: List<View>) : View(context)
{
	private val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
		style = Paint.Style.STROKE
		strokeWidth = context.resources.displayMetrics.density
		color = Color.argb(220, 0, 200, 255)
	}

	private val overlayLocation = IntArray(2)
	private val viewLocation = IntArray(2)
	private val bounds = RectF()
	private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

	var onControlTapped: ((View?) -> Unit)? = null

	private var draggedView: View? = null
	private var dragStartX = 0f
	private var dragStartY = 0f
	private var draggedViewStartX = 0f
	private var draggedViewStartY = 0f
	private var isDragging = false

	init
	{
		isClickable = true
	}

	override fun onDraw(canvas: Canvas)
	{
		super.onDraw(canvas)

		getLocationOnScreen(overlayLocation)
		for(view in controls)
		{
			if(view.visibility != View.VISIBLE)
				continue
			view.getLocationOnScreen(viewLocation)
			val left = (viewLocation[0] - overlayLocation[0]).toFloat()
			val top = (viewLocation[1] - overlayLocation[1]).toFloat()
			bounds.set(left, top, left + view.width * view.scaleX, top + view.height * view.scaleY)
			canvas.drawRect(bounds, outlinePaint)
		}
	}

	private fun findTarget(x: Float, y: Float): View?
	{
		getLocationOnScreen(overlayLocation)
		return controls.asSequence()
			.filter { it.visibility == View.VISIBLE }
			.mapNotNull { view ->
				view.getLocationOnScreen(viewLocation)
				val left = (viewLocation[0] - overlayLocation[0]).toFloat()
				val top = (viewLocation[1] - overlayLocation[1]).toFloat()
				val right = left + view.width * view.scaleX
				val bottom = top + view.height * view.scaleY
				if(x < left || x >= right || y < top || y >= bottom)
					return@mapNotNull null
				val dx = x - (left + right) * 0.5f
				val dy = y - (top + bottom) * 0.5f
				view to (dx * dx + dy * dy)
			}
			.minByOrNull { it.second }?.first
	}

	override fun onTouchEvent(event: MotionEvent): Boolean
	{
		when(event.actionMasked)
		{
			MotionEvent.ACTION_DOWN -> {
				val view = findTarget(event.x, event.y)
				draggedView = view
				isDragging = false
				dragStartX = event.x
				dragStartY = event.y
				if(view != null)
				{
					draggedViewStartX = view.translationX
					draggedViewStartY = view.translationY
				}
			}

			MotionEvent.ACTION_MOVE -> {
				val view = draggedView ?: return true
				if(!isDragging)
				{
					if(Math.abs(event.x - dragStartX) <= touchSlop &&
						Math.abs(event.y - dragStartY) <= touchSlop)
						return true
					isDragging = true
				}
				view.translationX = draggedViewStartX + event.x - dragStartX
				view.translationY = draggedViewStartY + event.y - dragStartY
				invalidate()
			}

			MotionEvent.ACTION_UP -> {
				if(!isDragging)
					onControlTapped?.invoke(draggedView)
				draggedView = null
				isDragging = false
			}

			MotionEvent.ACTION_CANCEL -> {
				draggedView = null
				isDragging = false
			}
		}
		return true
	}
}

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
		}
	}

	fun save(context: Context, views: List<View>)
	{
		val editor = prefs(context).edit()
		for(view in views)
		{
			putOrRemove(editor, key(view, "x"), view.translationX)
			putOrRemove(editor, key(view, "y"), view.translationY)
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
		}
	}

	private fun putOrRemove(editor: SharedPreferences.Editor, key: String, value: Float)
	{
		if(value == 0f)
			editor.remove(key)
		else
			editor.putFloat(key, value)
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

	private var draggedView: View? = null
	private var dragStartX = 0f
	private var dragStartY = 0f
	private var draggedViewStartX = 0f
	private var draggedViewStartY = 0f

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
			bounds.set(left, top, left + view.width, top + view.height)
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
				val right = left + view.width
				val bottom = top + view.height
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
				if(view != null)
				{
					dragStartX = event.x
					dragStartY = event.y
					draggedViewStartX = view.translationX
					draggedViewStartY = view.translationY
				}
			}

			MotionEvent.ACTION_MOVE -> {
				val view = draggedView ?: return true
				view.translationX = draggedViewStartX + event.x - dragStartX
				view.translationY = draggedViewStartY + event.y - dragStartY
				invalidate()
			}

			MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> draggedView = null
		}
		return true
	}
}

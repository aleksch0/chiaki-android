// SPDX-License-Identifier: LicenseRef-AGPL-3.0-only-OpenSSL

package com.metallic.chiaki.touchcontrols

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.fragment.app.Fragment
import androidx.lifecycle.LiveData
import androidx.lifecycle.Observer
import com.metallic.chiaki.R
import com.metallic.chiaki.databinding.FragmentControlsBinding
import com.metallic.chiaki.lib.ControllerState
import io.reactivex.Observable
import io.reactivex.rxkotlin.Observables.combineLatest
import io.reactivex.subjects.BehaviorSubject
import io.reactivex.subjects.Subject
import kotlin.math.roundToInt

abstract class TouchControlsFragment : Fragment()
{
	protected var ownControllerState = ControllerState()
		set(value)
		{
			val diff = field != value
			field = value
			if(diff)
				ownControllerStateSubject.onNext(ownControllerState)
		}

	protected val ownControllerStateSubject: Subject<ControllerState>
			= BehaviorSubject.create<ControllerState>().also { it.onNext(ownControllerState) }

	// to delay attaching to the touchpadView until it's available
	protected val controllerStateProxy: Subject<Observable<ControllerState>>
			= BehaviorSubject.create<Observable<ControllerState>>().also { it.onNext(ownControllerStateSubject) }
	val controllerState: Observable<ControllerState> get() =
		controllerStateProxy.flatMap { it }

	var onScreenControlsEnabled: LiveData<Boolean>? = null
}

class DefaultTouchControlsFragment : TouchControlsFragment()
{
	private var _binding: FragmentControlsBinding? = null
	private val binding get() = _binding!!

	private var editMode = false
	private lateinit var controls: List<View>
	private lateinit var layoutOverlay: TouchLayoutOverlay
	private lateinit var editButton: Button
	private lateinit var resetButton: Button
	private lateinit var controlPanel: LinearLayout
	private lateinit var sizeSlider: SeekBar
	private lateinit var opacitySlider: SeekBar
	private lateinit var sizeValue: TextView
	private lateinit var opacityValue: TextView
	private var selectedControl: View? = null

	override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
		FragmentControlsBinding.inflate(inflater, container, false).let {
			_binding = it
			controllerStateProxy.onNext(
				combineLatest(ownControllerStateSubject, binding.touchpadView.controllerState) { a, b -> a or b }
			)
			it.root
		}

	override fun onViewCreated(view: View, savedInstanceState: Bundle?)
	{
		super.onViewCreated(view, savedInstanceState)
		setupLayoutEditing(view as ViewGroup)
		binding.dpadView.stateChangeCallback = this::dpadStateChanged
		binding.crossButtonView.buttonPressedCallback = buttonStateChanged(ControllerState.BUTTON_CROSS)
		binding.moonButtonView.buttonPressedCallback = buttonStateChanged(ControllerState.BUTTON_MOON)
		binding.pyramidButtonView.buttonPressedCallback = buttonStateChanged(ControllerState.BUTTON_PYRAMID)
		binding.boxButtonView.buttonPressedCallback = buttonStateChanged(ControllerState.BUTTON_BOX)
		binding.l1ButtonView.buttonPressedCallback = buttonStateChanged(ControllerState.BUTTON_L1)
		binding.r1ButtonView.buttonPressedCallback = buttonStateChanged(ControllerState.BUTTON_R1)
		binding.l3ButtonView.buttonPressedCallback = buttonStateChanged(ControllerState.BUTTON_L3)
		binding.r3ButtonView.buttonPressedCallback = buttonStateChanged(ControllerState.BUTTON_R3)
		binding.optionsButtonView.buttonPressedCallback = buttonStateChanged(ControllerState.BUTTON_OPTIONS)
		binding.shareButtonView.buttonPressedCallback = buttonStateChanged(ControllerState.BUTTON_SHARE)
		binding.psButtonView.buttonPressedCallback = buttonStateChanged(ControllerState.BUTTON_PS)

		binding.l2ButtonView.buttonPressedCallback = { ownControllerState = ownControllerState.copy().apply { l2State = if(it) 255U else 0U } }
		binding.r2ButtonView.buttonPressedCallback = { ownControllerState = ownControllerState.copy().apply { r2State = if(it) 255U else 0U } }

		val quantizeStick = { f: Float ->
			(Short.MAX_VALUE * f).toInt().toShort()
		}

		binding.leftAnalogStickView.stateChangedCallback = { ownControllerState = ownControllerState.copy().apply {
			leftX = quantizeStick(it.x)
			leftY = quantizeStick(it.y)
		}}

		binding.rightAnalogStickView.stateChangedCallback = { ownControllerState = ownControllerState.copy().apply {
			rightX = quantizeStick(it.x)
			rightY = quantizeStick(it.y)
		}}

		onScreenControlsEnabled?.observe(viewLifecycleOwner, Observer {
			view.visibility = if(it) View.VISIBLE else View.GONE
		})
	}

	private fun setupLayoutEditing(root: ViewGroup)
	{
		controls = listOf(
			binding.crossButtonView,
			binding.moonButtonView,
			binding.pyramidButtonView,
			binding.boxButtonView,
			binding.dpadView,
			binding.leftAnalogStickView,
			binding.rightAnalogStickView,
			binding.touchpadView,
			binding.l1ButtonView,
			binding.l2ButtonView,
			binding.r1ButtonView,
			binding.r2ButtonView,
			binding.l3ButtonView,
			binding.r3ButtonView,
			binding.psButtonView,
			binding.shareButtonView,
			binding.optionsButtonView
		)
		// Face buttons are laid out in a smaller container, so allow them to be moved outside it.
		binding.faceButtonsLayout.clipChildren = false

		TouchLayoutPreferences.load(requireContext(), controls)

		layoutOverlay = TouchLayoutOverlay(requireContext(), controls).apply {
			visibility = View.GONE
			onControlTapped = { selectControl(it) }
		}
		root.addView(layoutOverlay, ConstraintLayout.LayoutParams(
			ViewGroup.LayoutParams.MATCH_PARENT,
			ViewGroup.LayoutParams.MATCH_PARENT
		).apply {
			leftToLeft = ConstraintLayout.LayoutParams.PARENT_ID
			rightToRight = ConstraintLayout.LayoutParams.PARENT_ID
			topToTop = ConstraintLayout.LayoutParams.PARENT_ID
			bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
		})

		setupControlPanel(root)

		val buttonBar = LinearLayout(requireContext()).apply {
			orientation = LinearLayout.HORIZONTAL
			gravity = Gravity.CENTER
		}
		editButton = makeLayoutButton(getString(R.string.touch_layout_edit)) {
			setEditMode(!editMode)
		}
		resetButton = makeLayoutButton(getString(R.string.touch_layout_reset)) {
			TouchLayoutPreferences.clear(requireContext(), controls)
			selectControl(null)
			layoutOverlay.invalidate()
		}
		resetButton.visibility = View.GONE
		buttonBar.addView(editButton)
		buttonBar.addView(resetButton)

		root.addView(buttonBar, ConstraintLayout.LayoutParams(
			ViewGroup.LayoutParams.WRAP_CONTENT,
			ViewGroup.LayoutParams.WRAP_CONTENT
		).apply {
			startToStart = ConstraintLayout.LayoutParams.PARENT_ID
			endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
			topToTop = ConstraintLayout.LayoutParams.PARENT_ID
			topMargin = dp(2)
		})
	}

	private fun setupControlPanel(root: ViewGroup)
	{
		sizeSlider = SeekBar(requireContext()).apply {
			max = 150
			progress = 50
		}
		opacitySlider = SeekBar(requireContext()).apply {
			max = 80
			progress = 80
		}
		sizeValue = makeSliderValue()
		opacityValue = makeSliderValue()

		controlPanel = LinearLayout(requireContext()).apply {
			orientation = LinearLayout.VERTICAL
			setPadding(dp(12), dp(6), dp(12), dp(6))
			background = GradientDrawable().apply {
				cornerRadius = dp(6).toFloat()
				setColor(Color.argb(200, 0, 0, 0))
				setStroke(dp(1), Color.argb(220, 255, 255, 255))
			}
			visibility = View.GONE
			addView(makeSliderRow(getString(R.string.touch_layout_size), sizeSlider, sizeValue))
			addView(makeSliderRow(getString(R.string.touch_layout_opacity), opacitySlider, opacityValue))
		}

		root.addView(controlPanel, ConstraintLayout.LayoutParams(
			dp(260),
			ViewGroup.LayoutParams.WRAP_CONTENT
		).apply {
			startToStart = ConstraintLayout.LayoutParams.PARENT_ID
			endToEnd = ConstraintLayout.LayoutParams.PARENT_ID
			bottomToBottom = ConstraintLayout.LayoutParams.PARENT_ID
			bottomMargin = dp(12)
		})

		sizeSlider.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
			override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean)
			{
				val percent = progress + 50
				sizeValue.text = "$percent%"
				val control = selectedControl ?: return
				control.scaleX = percent / 100f
				control.scaleY = percent / 100f
				layoutOverlay.invalidate()
			}

			override fun onStartTrackingTouch(seekBar: SeekBar?) {}
			override fun onStopTrackingTouch(seekBar: SeekBar?) {}
		})

		opacitySlider.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
			override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean)
			{
				val percent = progress + 20
				opacityValue.text = "$percent%"
				selectedControl?.alpha = percent / 100f
			}

			override fun onStartTrackingTouch(seekBar: SeekBar?) {}
			override fun onStopTrackingTouch(seekBar: SeekBar?) {}
		})
	}

	private fun makeSliderRow(label: String, seekBar: SeekBar, value: TextView): LinearLayout
	{
		val context = requireContext()
		return LinearLayout(context).apply {
			orientation = LinearLayout.HORIZONTAL
			gravity = Gravity.CENTER_VERTICAL
			addView(TextView(context).apply {
				text = label
				textSize = 12f
				setTextColor(Color.WHITE)
			}, LinearLayout.LayoutParams(dp(64), ViewGroup.LayoutParams.WRAP_CONTENT))
			addView(seekBar, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
			addView(value, LinearLayout.LayoutParams(dp(48), ViewGroup.LayoutParams.WRAP_CONTENT))
		}
	}

	private fun makeSliderValue(): TextView = TextView(requireContext()).apply {
		textSize = 12f
		setTextColor(Color.WHITE)
		gravity = Gravity.END
	}

	private fun selectControl(view: View?)
	{
		selectedControl = view
		if(view == null || !editMode)
		{
			controlPanel.visibility = View.GONE
			return
		}

		controlPanel.visibility = View.VISIBLE
		val size = (view.scaleX * 100).roundToInt().coerceIn(50, 200)
		sizeSlider.progress = size - 50
		sizeValue.text = "$size%"

		val opacity = (view.alpha * 100).roundToInt().coerceIn(20, 100)
		opacitySlider.progress = opacity - 20
		opacityValue.text = "$opacity%"
	}

	private fun makeLayoutButton(text: String, onClick: () -> Unit): Button =
		Button(requireContext()).apply {
			this.text = text
			textSize = 11f
			isAllCaps = false
			setTextColor(Color.WHITE)
			minWidth = 0
			minimumWidth = 0
			minHeight = 0
			minimumHeight = 0
			setPadding(dp(10), 0, dp(10), 0)
			stateListAnimator = null
			background = GradientDrawable().apply {
				cornerRadius = dp(4).toFloat()
				setColor(Color.argb(160, 0, 0, 0))
				setStroke(dp(1), Color.argb(220, 255, 255, 255))
			}
			layoutParams = LinearLayout.LayoutParams(
				ViewGroup.LayoutParams.WRAP_CONTENT,
				dp(28)
			).apply {
				marginStart = dp(4)
				marginEnd = dp(4)
			}
			setOnClickListener { onClick() }
		}

	private fun setEditMode(enabled: Boolean)
	{
		editMode = enabled
		layoutOverlay.visibility = if(enabled) View.VISIBLE else View.GONE
		resetButton.visibility = if(enabled) View.VISIBLE else View.GONE
		editButton.text = getString(if(enabled) R.string.touch_layout_done else R.string.touch_layout_edit)
		if(enabled)
			layoutOverlay.invalidate()
		else
			TouchLayoutPreferences.save(requireContext(), controls)
		selectControl(null)
	}

	private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

	private fun dpadStateChanged(direction: DPadView.Direction?)
	{
		ownControllerState = ownControllerState.copy().apply {
			buttons = ((buttons
						and ControllerState.BUTTON_DPAD_LEFT.inv()
						and ControllerState.BUTTON_DPAD_RIGHT.inv()
						and ControllerState.BUTTON_DPAD_UP.inv()
						and ControllerState.BUTTON_DPAD_DOWN.inv())
					or when(direction)
					{
						DPadView.Direction.UP -> ControllerState.BUTTON_DPAD_UP
						DPadView.Direction.DOWN -> ControllerState.BUTTON_DPAD_DOWN
						DPadView.Direction.LEFT -> ControllerState.BUTTON_DPAD_LEFT
						DPadView.Direction.RIGHT -> ControllerState.BUTTON_DPAD_RIGHT
						DPadView.Direction.LEFT_UP -> ControllerState.BUTTON_DPAD_LEFT or ControllerState.BUTTON_DPAD_UP
						DPadView.Direction.LEFT_DOWN -> ControllerState.BUTTON_DPAD_LEFT or ControllerState.BUTTON_DPAD_DOWN
						DPadView.Direction.RIGHT_UP -> ControllerState.BUTTON_DPAD_RIGHT or ControllerState.BUTTON_DPAD_UP
						DPadView.Direction.RIGHT_DOWN -> ControllerState.BUTTON_DPAD_RIGHT or ControllerState.BUTTON_DPAD_DOWN
						null -> 0U
					})
		}
	}

	private fun buttonStateChanged(buttonMask: UInt) = { pressed: Boolean ->
		ownControllerState = ownControllerState.copy().apply {
			buttons =
				if(pressed)
					buttons or buttonMask
				else
					buttons and buttonMask.inv()

		}
	}
}
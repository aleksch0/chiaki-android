// SPDX-License-Identifier: LicenseRef-AGPL-3.0-only-OpenSSL

package com.metallic.chiaki.touchcontrols

import android.os.Bundle
import android.os.Handler
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import com.metallic.chiaki.R

class TouchLayoutEditorActivity : AppCompatActivity(), View.OnSystemUiVisibilityChangeListener
{
	companion object
	{
		private const val HIDE_UI_TIMEOUT_MS = 2000L
	}

	private val uiVisibilityHandler = Handler()
	private val hideSystemUIRunnable = Runnable { hideSystemUI() }

	override fun onCreate(savedInstanceState: Bundle?)
	{
		super.onCreate(savedInstanceState)
		setContentView(R.layout.activity_touch_layout_editor)
		window.decorView.setOnSystemUiVisibilityChangeListener(this)
		if(savedInstanceState == null)
		{
			supportFragmentManager.beginTransaction()
				.replace(R.id.layoutEditorFragment, DefaultTouchControlsFragment.newLayoutEditorInstance())
				.commit()
		}
	}

	override fun onResume()
	{
		super.onResume()
		hideSystemUI()
	}

	override fun onDestroy()
	{
		uiVisibilityHandler.removeCallbacks(hideSystemUIRunnable)
		super.onDestroy()
	}

	override fun onWindowFocusChanged(hasFocus: Boolean)
	{
		super.onWindowFocusChanged(hasFocus)
		if(hasFocus)
			hideSystemUI()
	}

	override fun onSystemUiVisibilityChange(visibility: Int)
	{
		if(visibility and View.SYSTEM_UI_FLAG_FULLSCREEN == 0)
		{
			uiVisibilityHandler.removeCallbacks(hideSystemUIRunnable)
			uiVisibilityHandler.postDelayed(hideSystemUIRunnable, HIDE_UI_TIMEOUT_MS)
		}
	}

	private fun hideSystemUI()
	{
		window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_IMMERSIVE
				or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
				or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
				or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
				or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
				or View.SYSTEM_UI_FLAG_FULLSCREEN)
	}
}

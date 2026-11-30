// SPDX-License-Identifier: LicenseRef-AGPL-3.0-only-OpenSSL

package com.metallic.chiaki.touchcontrols

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.metallic.chiaki.R

class TouchLayoutEditorActivity : AppCompatActivity()
{
	override fun onCreate(savedInstanceState: Bundle?)
	{
		super.onCreate(savedInstanceState)
		setContentView(R.layout.activity_touch_layout_editor)
		if(savedInstanceState == null)
		{
			supportFragmentManager.beginTransaction()
				.replace(R.id.layoutEditorFragment, DefaultTouchControlsFragment.newLayoutEditorInstance())
				.commit()
		}
	}
}

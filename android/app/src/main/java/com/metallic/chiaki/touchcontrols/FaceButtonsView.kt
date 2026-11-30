// SPDX-License-Identifier: LicenseRef-AGPL-3.0-only-OpenSSL

package com.metallic.chiaki.touchcontrols

import android.content.Context
import android.util.AttributeSet
import androidx.constraintlayout.widget.ConstraintLayout

/**
 * Container for the four face buttons.
 *
 * The layout editor treats this whole container as one control, while the
 * individual ButtonViews inside it keep handling their own touches and
 * callbacks.
 */
class FaceButtonsView @JvmOverloads constructor(
	context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0
) : ConstraintLayout(context, attrs, defStyleAttr)
{
	init
	{
		// Allow the buttons to move outside of their original bounds while editing.
		clipChildren = false
	}
}

// SPDX-License-Identifier: LicenseRef-AGPL-3.0-only-OpenSSL

package com.metallic.chiaki.touchcontrols

import android.graphics.ColorMatrixColorFilter
import android.graphics.drawable.Drawable
import android.view.View
import android.view.ViewGroup

interface TrueOpacityControl
{
	var trueOpacity: Boolean
}

// The control colors are intentionally translucent (for example #22ffffff).
// Scaling the alpha channel makes every non-transparent pixel fully opaque
// without changing the RGB color of the control artwork.
private val trueOpacityColorFilter = ColorMatrixColorFilter(floatArrayOf(
	1f, 0f, 0f, 0f, 0f,
	0f, 1f, 0f, 0f, 0f,
	0f, 0f, 1f, 0f, 0f,
	0f, 0f, 0f, 255f, 0f))

internal fun Drawable.setTrueOpacity(enabled: Boolean)
{
	colorFilter = if(enabled) trueOpacityColorFilter else null
}

internal fun setTrueOpacity(view: View, enabled: Boolean)
{
	if(enabled)
		view.alpha = 1f
	if(view is TrueOpacityControl)
		view.trueOpacity = enabled
	if(view is ViewGroup)
	{
		for(i in 0 until view.childCount)
			setTrueOpacity(view.getChildAt(i), enabled)
	}
}

internal fun isTrueOpaque(view: View): Boolean =
	if(view is TrueOpacityControl)
		view.trueOpacity
	else if(view is ViewGroup)
		(0 until view.childCount).all { isTrueOpaque(view.getChildAt(it)) }
	else
		false

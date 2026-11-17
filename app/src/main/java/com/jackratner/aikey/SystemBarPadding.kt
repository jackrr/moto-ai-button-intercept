package com.jackratner.aikey

import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets

fun View.padForSystemBars(padding: Int) {
    (this as? ViewGroup)?.clipToPadding = false
    setOnApplyWindowInsetsListener { v, insets ->
        val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
        v.setPadding(bars.left + padding, bars.top + padding, bars.right + padding, bars.bottom + padding)
        insets
    }
}

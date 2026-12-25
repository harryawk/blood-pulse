package com.harryawk.pulsekotlin

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.view.View

class MainActivity : Activity() {
    private val state = PulseState()
    private lateinit var page: PulseView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        savedInstanceState?.let(state::restore)
        if (Build.VERSION.SDK_INT >= 30) window.setDecorFitsSystemWindows(false)
        else @Suppress("DEPRECATION") {
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        }
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        page = PulseView(this, state)
        setContentView(page)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        state.save(outState)
    }

    @Deprecated("Simplest back handling that works on every supported version")
    override fun onBackPressed() {
        if (state.tab == TAB_BREATHE) @Suppress("DEPRECATION") super.onBackPressed()
        else page.act { state.tab = TAB_BREATHE }
    }
}

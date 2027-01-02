/*
 * SPDX-FileCopyrightText: The CobogOS contributors
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.wm.shell.transition

import android.os.Binder
import android.os.Handler
import android.os.Looper
import android.view.SurfaceControl
import android.view.WindowManager.TRANSIT_OPEN
import android.view.WindowManager.TRANSIT_TO_BACK
import android.view.WindowManager.TRANSIT_TO_FRONT
import android.window.TransitionInfo
import android.window.TransitionInfo.FLAG_IS_WALLPAPER
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Test
import org.mockito.Mockito.RETURNS_SELF
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

/** What is behind the Tiles while Home comes back. It is in this package because the Shell lets no other make its handler. */
class WallpaperBehindHomeTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val wallpaper = mock<SurfaceControl>()

    /** What the Shell does before the first frame of a transition in which the wallpaper does [mode]. */
    private fun begin(mode: Int): SurfaceControl.Transaction {
        val start = mock<SurfaceControl.Transaction>(defaultAnswer = RETURNS_SELF)
        val info = TransitionInfo(TRANSIT_OPEN, 0)
        info.addRootLeash(0, mock(), 0, 0)
        info.addChange(
            TransitionInfo.Change(null, wallpaper).apply {
                setMode(mode)
                flags = FLAG_IS_WALLPAPER
            }
        )
        instrumentation.runOnMainSync {
            DefaultTransitionHandler(
                    instrumentation.targetContext,
                    mock(),
                    mock(),
                    mock(),
                    mock(),
                    mock(),
                    Handler(Looper.getMainLooper()),
                    mock(),
                    mock(),
                    mock(),
                )
                .startAnimation(Binder(), info, start, mock(defaultAnswer = RETURNS_SELF), mock())
        }
        return start
    }

    @Test
    fun the_wallpaper_is_there_from_the_first_frame() {
        verify(begin(TRANSIT_TO_FRONT)).setAlpha(eq(wallpaper), eq(1f))
    }

    /** The Shell gives every window of a transition a layer above 0. */
    @Test
    fun the_wallpaper_is_under_every_window() {
        verify(begin(TRANSIT_TO_FRONT)).setLayer(eq(wallpaper), eq(0))
    }

    @Test
    fun a_wallpaper_that_leaves_is_left_alone() {
        verify(begin(TRANSIT_TO_BACK), never()).setAlpha(any(), any())
        verify(begin(TRANSIT_TO_BACK), never()).setLayer(any(), any())
    }
}

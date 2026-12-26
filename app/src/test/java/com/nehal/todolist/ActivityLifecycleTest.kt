package com.nehal.todolist

import androidx.test.core.app.ApplicationProvider
import com.nehal.todolist.MainActivity
import com.nehal.todolist.QuickAddActivity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ActivityLifecycleTest {

    @Test
    fun mainActivityCanBeRecreatedWithoutFinishing() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        try {
            val originalActivity = controller.get()
            assertFalse(originalActivity.isFinishing)

            controller.recreate()

            assertNotSame(originalActivity, controller.get())
            assertFalse(controller.get().isFinishing)
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test
    fun quickAddActivityCanBeRecreatedWithoutFinishing() {
        val controller = Robolectric.buildActivity(QuickAddActivity::class.java).setup()
        try {
            val originalActivity = controller.get()
            assertFalse(originalActivity.isFinishing)

            controller.recreate()

            assertNotSame(originalActivity, controller.get())
            assertFalse(controller.get().isFinishing)
        } finally {
            controller.pause().stop().destroy()
        }
    }
}

package org.fossify.messages.helpers

import android.app.Activity
import android.app.Application
import android.app.Instrumentation
import android.os.Bundle
import android.os.PersistableBundle
import java.util.IdentityHashMap

/**
 * Stops Fossify Commons' "fake version of the app" dialog on final commons activities
 * (Customize colors, blocked numbers, …) that Nameh cannot subclass.
 */
internal object CommonsSideloadGuard {
    fun install(app: Application) {
        app.registerActivityLifecycleCallbacks(LifecycleHook())
        if (!CommonsPackageSpoof.supportsPreCreateHook()) {
            installInstrumentationHook()
        }
    }

    private class LifecycleHook : Application.ActivityLifecycleCallbacks {
        private val restores = IdentityHashMap<Activity, () -> Unit>()

        override fun onActivityPreCreated(activity: Activity, savedInstanceState: Bundle?) {
            if (!CommonsPackageSpoof.isCommonsActivity(activity)) return
            restores[activity] = CommonsPackageSpoof.installOn(activity)
        }

        override fun onActivityPostCreated(activity: Activity, savedInstanceState: Bundle?) {
            restores.remove(activity)?.invoke()
        }

        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
        override fun onActivityStarted(activity: Activity) = Unit
        override fun onActivityResumed(activity: Activity) = Unit
        override fun onActivityPaused(activity: Activity) = Unit
        override fun onActivityStopped(activity: Activity) = Unit
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
        override fun onActivityDestroyed(activity: Activity) {
            restores.remove(activity)?.invoke()
        }
    }

    /**
     * API 26–28 have no onActivityPreCreated. Wrapping Instrumentation.callActivityOnCreate
     * runs after attach and before onCreate, which is enough for the package-name check.
     */
    private fun installInstrumentationHook() {
        try {
            val activityThreadClass = Class.forName("android.app.ActivityThread")
            val activityThread = activityThreadClass.getMethod("currentActivityThread").invoke(null)
                ?: return
            val field = activityThreadClass.getDeclaredField("mInstrumentation").apply {
                isAccessible = true
            }
            val original = field.get(activityThread) as? Instrumentation ?: return
            if (original is GuardInstrumentation) return
            field.set(activityThread, GuardInstrumentation(original))
        } catch (_: Throwable) {
            // SimpleActivity screens stay protected; commons screens may still warn on API 26–28.
        }
    }

    private class GuardInstrumentation(
        private val base: Instrumentation
    ) : Instrumentation() {
        init {
            // Inherit thread/context state so execStartActivity and friends keep working.
            for (name in INSTRUMENTATION_FIELDS) {
                try {
                    val field = Instrumentation::class.java.getDeclaredField(name).apply {
                        isAccessible = true
                    }
                    field.set(this, field.get(base))
                } catch (_: Throwable) {
                }
            }
        }

        override fun callActivityOnCreate(activity: Activity, icicle: Bundle?) {
            withSpoof(activity) { base.callActivityOnCreate(activity, icicle) }
        }

        override fun callActivityOnCreate(
            activity: Activity,
            icicle: Bundle?,
            persistentState: PersistableBundle?
        ) {
            withSpoof(activity) {
                base.callActivityOnCreate(activity, icicle, persistentState)
            }
        }

        private inline fun withSpoof(activity: Activity, block: () -> Unit) {
            if (!CommonsPackageSpoof.isCommonsActivity(activity)) {
                block()
                return
            }
            val restore = CommonsPackageSpoof.installOn(activity)
            try {
                block()
            } finally {
                restore()
            }
        }

        companion object {
            private val INSTRUMENTATION_FIELDS = arrayOf(
                "mThread",
                "mMessageQueue",
                "mInstrContext",
                "mAppContext",
                "mWatcher",
                "mUiAutomationConnection",
            )
        }
    }
}

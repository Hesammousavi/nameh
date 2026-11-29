package org.fossify.messages.helpers

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import java.lang.reflect.Field

/**
 * Fossify Commons treats any package that does not start with `org.fossify.` as a "fake"
 * build and sometimes shows a warning that points users at fossify.org. Nameh's real id is
 * `ir.nameh.app`, so those screens must see the upstream package name only for that check.
 *
 * Commons activities such as CustomizationActivity are final, so we cannot subclass them.
 * Instead [installOn] briefly wraps the activity base context before their onCreate runs.
 */
internal object CommonsPackageSpoof {
    const val UPSTREAM_PACKAGE = "org.fossify.messages"

    private val baseContextField: Field by lazy {
        ContextWrapper::class.java.getDeclaredField("mBase").apply { isAccessible = true }
    }

    fun shouldSpoof(vararg skipClassNames: String): Boolean {
        val skip = skipClassNames.toHashSet() + CommonsPackageSpoof::class.java.name
        val caller = Throwable("commons package probe").stackTrace.firstOrNull { frame ->
            frame.className !in skip
        } ?: return false
        return caller.className == BASE_SIMPLE_ACTIVITY &&
            (caller.methodName == "onCreate" || caller.methodName == "startCustomizationActivity")
    }

    fun isCommonsActivity(activity: Activity): Boolean =
        activity.javaClass.name.startsWith(COMMONS_ACTIVITIES_PREFIX)

    /**
     * Makes [activity].packageName report [UPSTREAM_PACKAGE] until [restore] is called.
     * Safe to call only after the activity has a base context (after attach).
     */
    fun installOn(activity: Activity): () -> Unit {
        val current = baseContextField.get(activity) as? Context ?: return {}
        if (current is SpoofPackageContext) return {}
        baseContextField.set(activity, SpoofPackageContext(current))
        return {
            val wrapped = baseContextField.get(activity) as? SpoofPackageContext
            if (wrapped != null) {
                baseContextField.set(activity, wrapped.unwrap())
            }
        }
    }

    fun supportsPreCreateHook(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    private const val BASE_SIMPLE_ACTIVITY =
        "org.fossify.commons.activities.BaseSimpleActivity"

    private const val COMMONS_ACTIVITIES_PREFIX = "org.fossify.commons.activities."

    private class SpoofPackageContext(base: Context) : ContextWrapper(base) {
        fun unwrap(): Context = baseContext

        override fun getPackageName(): String = UPSTREAM_PACKAGE

        override fun getApplicationContext(): Context {
            val app = super.getApplicationContext()
            return if (app === this || app is SpoofPackageContext) app
            else SpoofPackageContext(app)
        }
    }
}

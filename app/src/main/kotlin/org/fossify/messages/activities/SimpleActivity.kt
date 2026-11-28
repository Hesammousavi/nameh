package org.fossify.messages.activities

import android.os.Bundle
import org.fossify.commons.activities.BaseSimpleActivity
import org.fossify.messages.R

open class SimpleActivity : BaseSimpleActivity() {
    private var inBaseOnCreate = false

    /**
     * Fossify Commons' BaseSimpleActivity.onCreate shows "you are using a fake version of the app" at random,
     * and at the first launch, whenever the package name does not start with "org.fossify.". That flags every fork,
     * Nameh included. Its single read of the package name there is answered with the upstream prefix; every other
     * caller, including Android itself, still gets the real name.
     */
    override fun getPackageName(): String {
        if (inBaseOnCreate && isCalledFromBaseOnCreate()) return UPSTREAM_PACKAGE
        return super.getPackageName()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        inBaseOnCreate = true
        try {
            super.onCreate(savedInstanceState)
        } finally {
            inBaseOnCreate = false
        }
    }

    /**
     * The caller is the first stack frame outside this class. Counting a fixed number of frames broke in the
     * shrunk release build, where R8 inlines the helper methods and moves the frames.
     */
    private fun isCalledFromBaseOnCreate(): Boolean {
        val own = SimpleActivity::class.java.name
        val caller = Throwable("caller probe").stackTrace.firstOrNull { it.className != own } ?: return false
        return caller.className == BaseSimpleActivity::class.java.name && caller.methodName == "onCreate"
    }

    override fun getAppIconIDs() = arrayListOf(
        R.mipmap.ic_launcher_red,
        R.mipmap.ic_launcher_pink,
        R.mipmap.ic_launcher_purple,
        R.mipmap.ic_launcher_deep_purple,
        R.mipmap.ic_launcher_indigo,
        R.mipmap.ic_launcher_blue,
        R.mipmap.ic_launcher_light_blue,
        R.mipmap.ic_launcher_cyan,
        R.mipmap.ic_launcher_teal,
        R.mipmap.ic_launcher,
        R.mipmap.ic_launcher_light_green,
        R.mipmap.ic_launcher_lime,
        R.mipmap.ic_launcher_yellow,
        R.mipmap.ic_launcher_amber,
        R.mipmap.ic_launcher_orange,
        R.mipmap.ic_launcher_deep_orange,
        R.mipmap.ic_launcher_brown,
        R.mipmap.ic_launcher_blue_grey,
        R.mipmap.ic_launcher_grey_black
    )

    override fun getAppLauncherName() = getString(R.string.app_launcher_name)

    override fun getRepositoryName() = "Messages"

    private companion object {
        const val UPSTREAM_PACKAGE = "org.fossify.messages"
    }
}

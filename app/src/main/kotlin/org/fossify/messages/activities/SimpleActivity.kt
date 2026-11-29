package org.fossify.messages.activities

import android.os.Bundle
import org.fossify.commons.activities.BaseSimpleActivity
import org.fossify.messages.R
import org.fossify.messages.helpers.CommonsPackageSpoof

open class SimpleActivity : BaseSimpleActivity() {
    private var inBaseOnCreate = false

    /**
     * Fossify Commons' BaseSimpleActivity.onCreate shows "you are using a fake version of the app"
     * at random whenever the package name does not start with "org.fossify.". That flags every fork,
     * Nameh included. Its single read of the package name there is answered with the upstream prefix;
     * every other caller, including Android itself, still gets the real name.
     *
     * A flag is used instead of only stack walking: R8 can inline helpers and shift frames in release.
     */
    override fun getPackageName(): String {
        if (inBaseOnCreate || CommonsPackageSpoof.shouldSpoof(
                SimpleActivity::class.java.name,
                CommonsPackageSpoof::class.java.name
            )
        ) {
            return CommonsPackageSpoof.UPSTREAM_PACKAGE
        }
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
}

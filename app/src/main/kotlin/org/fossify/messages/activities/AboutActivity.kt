package org.fossify.messages.activities

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.annotation.DrawableRes
import androidx.core.net.toUri
import org.fossify.commons.extensions.adjustAlpha
import org.fossify.commons.extensions.applyColorFilter
import org.fossify.commons.extensions.beGone
import org.fossify.commons.extensions.beVisible
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.launchActivityIntent
import org.fossify.commons.extensions.updateTextColors
import org.fossify.commons.extensions.viewBinding
import org.fossify.commons.helpers.NavigationIcon
import org.fossify.messages.BuildConfig
import org.fossify.messages.R
import org.fossify.messages.databinding.ActivityAboutBinding
import org.fossify.messages.databinding.ItemAboutFaqBinding
import org.fossify.messages.databinding.ItemDetailsRowBinding
import org.fossify.messages.helpers.AboutContent

/** About Nameh: version, how to reach the project, and the frequently asked questions. */
class AboutActivity : SimpleActivity() {

    private val binding by viewBinding(ActivityAboutBinding::inflate)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)

        setupEdgeToEdge(padBottomSystem = listOf(binding.aboutNestedScrollview))
        setupMaterialScrollListener(
            scrollingView = binding.aboutNestedScrollview,
            topAppBar = binding.aboutAppbar,
        )

        binding.aboutVersion.text = getString(R.string.about_version, BuildConfig.VERSION_NAME)
        setupContact()
        setupFaq()
    }

    override fun onResume() {
        super.onResume()
        setupTopAppBar(binding.aboutAppbar, NavigationIcon.Arrow)
        updateTextColors(binding.aboutHolder)
        binding.aboutVersion.setTextColor(getProperTextColor().adjustAlpha(MUTED_ALPHA))
        binding.aboutContactHeading.setTextColor(getProperPrimaryColor())
        binding.aboutFaqHeading.setTextColor(getProperPrimaryColor())
    }

    private fun setupContact() {
        val mail = Intent(Intent.ACTION_SENDTO, "mailto:${AboutContent.EMAIL}".toUri())
        addLink(R.drawable.ic_nameh_mail, AboutContent.EMAIL, keepLtr = true, intent = mail)
        addLink(
            R.drawable.ic_nameh_bug,
            getString(R.string.about_issues),
            intent = Intent(Intent.ACTION_VIEW, AboutContent.ISSUES_URL.toUri())
        )
        addLink(
            R.drawable.ic_nameh_code,
            getString(R.string.about_github),
            intent = Intent(Intent.ACTION_VIEW, AboutContent.REPO_URL.toUri())
        )
    }

    private fun addLink(@DrawableRes icon: Int, title: String, intent: Intent, keepLtr: Boolean = false) {
        val row = ItemDetailsRowBinding.inflate(layoutInflater, binding.aboutContactCard, false)
        row.rowIcon.setImageResource(icon)
        row.rowIcon.applyColorFilter(getProperTextColor())
        row.rowChevron.applyColorFilter(getProperTextColor().adjustAlpha(MUTED_ALPHA))
        row.rowTitle.text = title
        row.rowTitle.setTextColor(getProperTextColor())
        if (keepLtr) {
            // an address reads left to right even on a right-to-left screen
            row.rowTitle.textDirection = View.TEXT_DIRECTION_LTR
            row.rowTitle.textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        }
        row.root.setOnClickListener { launchActivityIntent(intent) }
        binding.aboutContactCard.addView(row.root)
    }

    private fun setupFaq() {
        val collapsed = if (resources.configuration.layoutDirection == View.LAYOUT_DIRECTION_RTL) -TURN else TURN
        AboutContent.faq.forEach { item ->
            val row = ItemAboutFaqBinding.inflate(layoutInflater, binding.aboutFaqCard, false)
            row.faqTitle.setText(item.title)
            row.faqTitle.setTextColor(getProperTextColor())
            row.faqText.setText(item.text)
            row.faqText.setTextColor(getProperTextColor().adjustAlpha(BODY_ALPHA))
            row.faqChevron.applyColorFilter(getProperTextColor().adjustAlpha(MUTED_ALPHA))
            row.faqChevron.rotation = collapsed
            row.faqHeader.setOnClickListener {
                val open = row.faqText.visibility != View.VISIBLE
                if (open) row.faqText.beVisible() else row.faqText.beGone()
                row.faqChevron.rotation = if (open) -collapsed else collapsed
            }
            binding.aboutFaqCard.addView(row.root)
        }
    }

    private companion object {
        const val MUTED_ALPHA = 0.6f
        const val BODY_ALPHA = 0.85f
        const val TURN = 90f
    }
}

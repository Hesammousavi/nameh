package org.fossify.messages.helpers

import androidx.annotation.StringRes
import org.fossify.messages.R

/** What the About page says: where to reach the project and the frequently asked questions. */
object AboutContent {
    const val EMAIL = "hi@hesam.dev"
    const val REPO_URL = "https://github.com/Hesammousavi/nameh"
    const val ISSUES_URL = "$REPO_URL/issues"

    class Faq(@StringRes val title: Int, @StringRes val text: Int)

    val faq = listOf(
        Faq(R.string.about_faq_1_title, R.string.about_faq_1_text),
        Faq(R.string.about_faq_2_title, R.string.about_faq_2_text),
        Faq(R.string.about_faq_3_title, R.string.about_faq_3_text),
        Faq(R.string.about_faq_4_title, R.string.about_faq_4_text),
        Faq(R.string.about_faq_5_title, R.string.about_faq_5_text),
        Faq(R.string.about_faq_6_title, R.string.about_faq_6_text),
        Faq(R.string.about_faq_7_title, R.string.about_faq_7_text),
        Faq(R.string.about_faq_8_title, R.string.about_faq_8_text),
        Faq(R.string.about_faq_9_title, R.string.about_faq_9_text),
        Faq(R.string.about_faq_10_title, R.string.about_faq_10_text),
        Faq(R.string.about_faq_11_title, R.string.about_faq_11_text),
        Faq(R.string.about_faq_12_title, R.string.about_faq_12_text),
    )
}

package org.fossify.messages.classifier

/**
 * Word lists and weights used by [SmsClassifier]. All text here is already in the normalized form produced by
 * [TextNormalizer] (ASCII digits, Persian yeh/kaf, plain alef, no ZWNJ: a half-space is a plain space).
 *
 * These lists were tuned against a real Iranian inbox, but one inbox is a small, biased sample. Improve them
 * with pull requests: add a word, add a test in SmsClassifierTest that fails without it.
 */
object ClassifierRules {
    /** Promotion score needed when only one strong marketing signal is present. */
    const val PROMO_THRESHOLD = 3

    /** Two strong marketing signals are enough on their own. */
    const val STRONG_HITS_ALONE = 2

    /** Iranian advertisers must include an opt-out instruction such as "لغو 11"; it is decisive on its own. */
    val OPT_OUT: List<Regex> = listOf(
        Regex("لغو\\s*[=:\\-]?\\s*\\d{1,3}(?!\\d)"),
        Regex("لغو\\s*عضویت"),
        Regex("برای\\s*لغو\\s*(ارسال|دریافت)?"),
        Regex("\\b(stop|unsubscribe)\\b"),
        // value-added-service lines confirm a cancellation and then try to win the subscriber back
        Regex("عضویت\\s*مجدد"),
        Regex("فعال\\s*سازی\\s*مجدد\\s*(:|ارسال|عدد)"),
    )

    /**
     * Bills and due dates sometimes arrive through an advertising line that appends «لغو 11». With no marketing
     * word in the text they are still service messages.
     */
    val SERVICE_NOTICE_WORDS: List<String> = listOf("سررسید", "صورتحساب", "بدهی", "مهلت پرداخت", "رهگیری")

    /** Each distinct word found is one strong hit and adds [MARKETING_WEIGHT]. */
    val MARKETING_WORDS: List<String> = listOf(
        "تخفیف", "حراج", "جشنواره", "فروش ویژه", "پیشنهاد ویژه", "پیشنهاد شگفت", "شگفت انگیز", "هدیه", "قرعه کشی",
        "برنده", "جایزه", "جوایز", "مسابقه", "رایگان", "ارسال رایگان", "بدون هزینه", "همین حالا", "همین الان", "فرصت",
        "کمپین", "ثبت نام کنید", "ثبت نام کن", "عضو شوید", "شرکت کن", "بخرید", "بخر", "فعال کن", "سفارش دهید",
        "هدیه بگیر", "نیم بها", "اینستاگرام", "instagram", "نصب اپ", "کد تخفیف", "اعتبار هدیه", "پکیج",
        "off", "sale",
        // subtle advertising: no discount word, only the pitch
        "فرصت استثنایی", "موجودی محدود", "تعداد محدود", "فقط تا", "تا پایان امروز", "تا آخر هفته", "ویژه شما",
        "خرید اول", "اولین خرید", "سبد خرید", "کوپن", "کش بک", "کشبک", "cashback", "بلک فرایدی", "black friday",
        "باشگاه مشتریان", "مشتریان ویژه", "خرید اقساطی", "وبینار", "کارگاه آموزشی", "دوره آموزشی",
        "همایش", "نمایشگاه", "شعبه جدید", "بازدید کنید", "مشاوره رایگان", "برنده شوید", "شانس", "قرعه",
    )
    const val MARKETING_WEIGHT = 2

    /**
     * Weak words are common in ordinary service messages too (a bill says «لینک مشاهده صورتحساب»), so they only add
     * to a message that already has a strong signal: 1 each, up to [WEAK_CAP]. Matched as whole words.
     */
    val WEAK_WORDS: List<String> = listOf(
        "عضویت", "اپلیکیشن", "اپ", "لینک", "جدید", "سایت", "مشاهده", "کلیک", "دانلود", "ویژه", "درصد",
        "مشتری", "گرامی", "همراه", "امتیاز", "پیشنهاد", "محصول", "کالا", "فروشگاه", "مشاوره", "اطلاعات بیشتر",
        "ثبت نام", "نصب",
    )
    const val WEAK_CAP = 3

    /**
     * Four weak words and a link, from an automated sender, read as an advertisement even with no strong word:
     * «اپلیکیشن جدید ما را نصب کنید، پیشنهاد ویژه در سایت». Bills and due dates are excluded by the caller.
     */
    const val WEAK_ONLY_HITS = 4

    /** Messages from a sender that has sent this many opt-out lines are treated as advertising from then on. */
    const val ADVERTISER_OPT_OUTS = 2

    val LINK = Regex("https?://|\\bwww\\.|\\b[a-z0-9-]+\\.(ir|com|app|me|link|net|org)\\b")
    val SHORT_LINK = Regex("\\b(bit\\.ly|tinyurl\\.com|t\\.co|goo\\.gl)\\b|\\b[a-z0-9-]+\\.ir/[a-z0-9]{3,10}\\b")
    const val LINK_WEIGHT = 1
    const val SHORT_LINK_WEIGHT = 1
    const val OPT_OUT_WEIGHT = 10

    /** Official messages almost never use emoji, marketing does. Three or more is a strong signal by itself. */
    val EMOJI = Regex("[\\u2600-\\u27BF\\uD83C-\\uD83E][\\uDC00-\\uDFFF]?")
    const val EMOJI_STRONG_COUNT = 3
    const val EMOJI_STRONG_WEIGHT = 2
    const val EMOJI_WEAK_WEIGHT = 1

    /**
     * Explicit one-time-code wording. «کد تخفیف» is deliberately not part of these. Because even an OTP can arrive
     * through an advertising line that appends «لغو 11», these win over the opt-out rule.
     */
    val OTP_PHRASES = Regex(
        "(کد\\s*(تایید|تاییدیه|تائید|ورود|فعال\\s*سازی|احراز|امنیتی|یکبار\\s*مصرف|یک\\s*بار\\s*مصرف|اعتبار\\s*سنجی|" +
            "بازیابی|دسترسی|محرمانه)" +
            "|رمز\\s*(عبور\\s*)?(یکبار\\s*مصرف|یک\\s*بار\\s*مصرف|پویا|دوم\\s*پویا|ورود|موقت)" +
            "|اختیار\\s*(کسی|دیگران|افراد\\s*دیگر|شخص\\s*دیگر)\\s*قرار\\s*ندهید" +
            "|verification\\s*code|security\\s*code|login\\s*code|one[\\s-]?time|\\botp\\b|your\\s+(\\w+\\s+)?code" +
            "|code\\s*(is|:)|password\\s*(is|:))"
    )

    /** «کد: 123456» or «رمز 12345»: a looser form that is only trusted when the text has no opt-out line. */
    val OTP_LOOSE = Regex("(کد|رمز)\\s*[:：]\\s*\\d{4,8}|(?<![\\p{L}\\d])رمز\\s+\\d{5,8}")

    val CODE = Regex("(?<![\\d,.])\\d{4,8}(?![\\d,]|\\.\\d)")

    /** A debit/credit/balance message is a transaction when it has one of these verbs and an amount. */
    val STRONG_TRANSACTION_WORDS: List<String> = listOf(
        "برداشت", "واریز", "مانده", "موجودی", "کارمزد", "انتقال وجه", "حواله", "بستانکار", "بدهکار", "پایا", "ساتنا",
        "سپرده", "تراکنش",
    )

    /** These need an account/card token as well, because ads also say «خرید» and «پرداخت». */
    val WEAK_TRANSACTION_WORDS: List<String> = listOf("خرید", "پرداخت", "شارژ", "قبض")

    /** «کارت» must not match «سیم کارت» (a SIM card is not a bank card). */
    val ACCOUNT_TOKENS = Regex("(?<!سیم)(?<!سیم )کارت|حساب|\\*{2,}\\s*\\d{3,4}|\\d{4}\\s*\\*{2,}|شبا|\\bir\\d{4,}")
    val AMOUNT = Regex("\\d{1,3}(,\\d{3})+|\\d{4,}\\s*(ریال|تومان)|(ریال|تومان)")
}

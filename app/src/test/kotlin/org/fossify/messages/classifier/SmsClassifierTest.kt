package org.fossify.messages.classifier

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Synthetic fixtures only: no real user messages belong in this repository. */
class SmsClassifierTest {

    private fun classify(
        body: String,
        address: String = "30001234",
        contact: Boolean = false,
        override: SmsCategory? = null,
    ) = SmsClassifier.classify(address, body, contact, override)

    // ---- one-time codes

    @Test
    fun otpWithPersianDigitsIsServiceOtp() {
        val r = classify("کد تایید ورود به حساب شما: ۴۸۲۹۱۳\nاین کد را به هیچ کس ندهید.")
        assertEquals(SmsCategory.SERVICE, r.category)
        assertEquals(SmsSubtype.OTP, r.subtype)
    }

    @Test
    fun otpInEnglishIsServiceOtp() {
        val r = classify("Your Snapp code is 1234. Do not share it.", address = "Snapp")
        assertEquals(SmsCategory.SERVICE, r.category)
        assertEquals(SmsSubtype.OTP, r.subtype)
    }

    @Test
    fun otpWordingWithoutACodeIsNotOtp() {
        val r = classify("کد تایید را وارد کنید تا ثبت نام کامل شود")
        assertTrue(r.subtype != SmsSubtype.OTP)
    }

    @Test
    fun discountCodeIsNotAnOtp() {
        val r = classify("کد تخفیف ۵۰۰۰ برای شما فعال شد. تخفیف ویژه تا فردا")
        assertEquals(SmsCategory.PROMO, r.category)
    }

    @Test
    fun extractsTheCodeFromAnOtpMessage() {
        assertEquals("482913", SmsClassifier.extractOtp("کد تایید ورود: ۴۸۲۹۱۳"))
        assertNull(SmsClassifier.extractOtp("تخفیف ۵۰ درصد برای شما"))
    }

    // ---- promotions

    @Test
    fun optOutPhraseAloneMakesAPromotion() {
        listOf("لغو 11", "لغو۱۱", "لغو ۱۱", "لغو=11", "لغو  11", "لغو١١").forEach { tail ->
            val r = classify("سلام. پیشنهاد جدید برای شما $tail")
            assertEquals("tail=$tail", SmsCategory.PROMO, r.category)
        }
    }

    @Test
    fun marketingMessageWithoutOptOutIsAPromotion() {
        val r = classify("جشنواره فروش ویژه شروع شد! تا ۷۰ درصد تخفیف. همین حالا بخرید")
        assertEquals(SmsCategory.PROMO, r.category)
    }

    @Test
    fun aSingleWeakMarketingWordIsNotEnough() {
        val r = classify("سفارش شما ارسال شد. برای مشاهده وضعیت وارد اپ شوید")
        assertTrue(r.category != SmsCategory.PROMO)
    }

    @Test
    fun englishWordsNeedWordBoundaries() {
        val r = classify("Your office visit is confirmed for tomorrow", address = "Clinic")
        assertTrue(r.category != SmsCategory.PROMO)
    }

    // ---- transactions

    @Test
    fun debitMessageIsServiceTransaction() {
        val r = classify("بانک ملی: برداشت 1,250,000 ریال از حساب شما. مانده 8,430,000 ریال", address = "200010")
        assertEquals(SmsCategory.SERVICE, r.category)
        assertEquals(SmsSubtype.TRANSACTION, r.subtype)
    }

    @Test
    fun creditMessageWithMarketingWordStillWinsAsTransaction() {
        val r = classify("واریز 5,000,000 ریال به حساب شما. فرصت ویژه وام برای مشتریان", address = "200010")
        assertEquals(SmsCategory.SERVICE, r.category)
        assertEquals(SmsSubtype.TRANSACTION, r.subtype)
    }

    @Test
    fun theSameSenderCanSendAdsAndTransactions() {
        val ad = classify("بانک ملی: وام ویژه با تخفیف کارمزد. لغو 11", address = "200010")
        val tx = classify("بانک ملی: برداشت 100,000 ریال از حساب شما", address = "200010")
        assertEquals(SmsCategory.PROMO, ad.category)
        assertEquals(SmsCategory.SERVICE, tx.category)
    }

    // ---- cases found by running the classifier over a real inbox

    @Test
    fun otpWithAnOptOutFooterIsStillAnOtp() {
        val r = classify("کد اعتبارسنجی: Code: 123456 کد محرمانه است. لغو11", address = "+985000123456")
        assertEquals(SmsCategory.SERVICE, r.category)
        assertEquals(SmsSubtype.OTP, r.subtype)
    }

    @Test
    fun otpWordingVariantsAreRecognised() {
        listOf(
            "کد تأیید شما در فروشگاه: 1234",
            "کد تائید: 12345",
            "رمز عبور یک بار مصرف : 48291 Portal.example.ir",
            "این کد را در اختیار کسی قرار ندهید. کد روبیکا: 123456",
            "کد دسترسی به اطلاعات محرمانه! 53921",
            "رمز: 12345678",
        ).forEach { body ->
            val r = classify(body, address = "9830123")
            assertEquals(body, SmsSubtype.OTP, r.subtype)
        }
    }

    @Test
    fun looseCodeFormIsNotTrustedWhenThereIsAnOptOutLine() {
        val r = classify("با کد: 1234 تخفیف بگیر! لغو 11")
        assertEquals(SmsCategory.PROMO, r.category)
    }

    @Test
    fun aBillWithALinkIsNotAPromotion() {
        val r = classify(
            "عزیز، صورتحساب دوره آبان ماه شما صادر شد. مبلغ قابل پرداخت: 120000 ریال " +
                "مهلت پرداخت تا ۱۵ آذر لینک مشاهده صورتحساب: https://x.ir/abc"
        )
        assertTrue(r.category != SmsCategory.PROMO)
    }

    @Test
    fun emojiHeavyMarketingWithoutOptOutIsAPromotion() {
        val r = classify("🏁 ماراتن اینترنت شروع شد! 🎁 ۱۰ گیگ مصرف کن، ۲ گیگ هدیه بگیر! 🔥", address = "Operator")
        assertEquals(SmsCategory.PROMO, r.category)
    }

    @Test
    fun simCardAdvertisementIsNotATransaction() {
        val r = classify(
            "فقط با ۹۹۰ هزار تومان، سیم کارت اعتباری بخر! 📱 بسته خوشامد سه‌ماهه 🤩 " +
                "خرید و فعالسازی: https://x.ir"
        )
        assertEquals(SmsCategory.PROMO, r.category)
        assertTrue(r.subtype != SmsSubtype.TRANSACTION)
    }

    @Test
    fun installmentAdvertisementIsNotATransaction() {
        val r = classify("اعتبار ۱۰ میلیون تومانی در ۴ قسط، فرصت محدود! همین الان فعال کن")
        assertEquals(SmsCategory.PROMO, r.category)
    }

    @Test
    fun aDueDateReminderWithAnOptOutFooterIsAServiceMessage() {
        val r = classify("عزیز، سررسید سرویس اعتباری فرا رسیده است. دیدن و پرداخت صورتحساب: https://x.ir/a لغو11")
        assertEquals(SmsCategory.SERVICE, r.category)
    }

    @Test
    fun simReactivationConfirmationIsNotAResubscribeAd() {
        val r = classify(
            "فعال سازی مجدد سیم کارت شما با موفقیت انجام شد. برای استفاده، دستگاه را خاموش و روشن کنید.",
            address = "Irancell"
        )
        assertTrue(r.category != SmsCategory.PROMO)
    }

    @Test
    fun resubscribeNoticeIsTreatedAsPromotional() {
        val r = classify("مشترک گرامی عضویت شما لغو گردید. برای عضویت مجدد عدد 11 را ارسال نمایید.")
        assertEquals(SmsCategory.PROMO, r.category)
    }

    @Test
    fun aRealDebitStaysATransactionEvenWithOneMarketingWord() {
        val r = classify("برداشت 2,500,000 ریال از حساب شما. فرصت ویژه وام برای شما", address = "30001234")
        assertEquals(SmsSubtype.TRANSACTION, r.subtype)
    }

    // ---- who sent it

    @Test
    fun knownContactIsAlwaysPersonal() {
        val r = classify("تخفیف ویژه لغو 11", contact = true)
        assertEquals(SmsCategory.PERSONAL, r.category)
    }

    @Test
    fun overrideBeatsEveryRule() {
        assertEquals(SmsCategory.PROMO, classify("کد تایید 123456", override = SmsCategory.PROMO).category)
        assertEquals(SmsCategory.PERSONAL, classify("تخفیف لغو 11", override = SmsCategory.PERSONAL).category)
    }

    @Test
    fun mobileNumbersAreRecognisedInAllWrittenForms() {
        listOf("09121234567", "+989121234567", "989121234567", "00989121234567").forEach { number ->
            assertEquals(number, SmsCategory.PERSONAL, classify("سلام، فردا جلسه داریم؟", address = number).category)
        }
    }

    @Test
    fun serviceLinesAndAlphanumericSendersFallBackToService() {
        listOf("30007070", "+9890007141", "Snapp", "1000440330").forEach { sender ->
            assertEquals(sender, SmsCategory.SERVICE, classify("اطلاعیه مهم", address = sender).category)
        }
    }

    @Test
    fun foreignLongNumbersAreTreatedAsPersonal() {
        val r = classify("Hi, I'm an assistant. Chat with me.", address = "+18339913448")
        assertEquals(SmsCategory.PERSONAL, r.category)
    }

    // ---- subtle advertising

    @Test
    fun pitchWithoutDiscountWordIsPromotion() {
        val r = classify("فرصت استثنایی! موجودی محدود است، همین امروز به فروشگاه ما سر بزنید.")
        assertEquals(SmsCategory.PROMO, r.category)
    }

    @Test
    fun weakWordsWithLinkFromAutomatedSenderArePromotion() {
        val r = classify("مشتری گرامی، اپلیکیشن جدید ما را نصب کنید و محصول پیشنهادی را ببینید https://a.example.ir")
        assertEquals(SmsCategory.PROMO, r.category)
        assertTrue(r.reasons.contains("weak_words"))
    }

    @Test
    fun weakWordsWithLinkFromAPersonStayPersonal() {
        val r = classify(
            "مشتری گرامی، اپلیکیشن جدید ما را نصب کنید و محصول پیشنهادی را ببینید: https://shop.example.ir",
            address = "09121234567"
        )
        assertEquals(SmsCategory.PERSONAL, r.category)
    }

    @Test
    fun billWithLinkIsNotAPromotion() {
        val r = classify("مشتری گرامی، صورتحساب جدید صادر شد. مشاهده در سایت و اپلیکیشن https://b.example.ir")
        assertEquals(SmsCategory.SERVICE, r.category)
    }

    @Test
    fun knownAdvertiserMessageWithoutOptOutIsPromotion() {
        val plain = classify("سلام، مجموعه ما همچنان در کنار شماست.")
        assertEquals(SmsCategory.SERVICE, plain.category)
        val r = SmsClassifier.classify("30001234", "سلام، مجموعه ما همچنان در کنار شماست.", knownAdvertiser = true)
        assertEquals(SmsCategory.PROMO, r.category)
    }

    @Test
    fun knownAdvertiserNeverHidesCodesOrTransactions() {
        val otp = SmsClassifier.classify("30001234", "کد تایید شما: 482913", knownAdvertiser = true)
        assertEquals(SmsSubtype.OTP, otp.subtype)
        val debit = SmsClassifier.classify("30001234", "برداشت 1,200,000 ریال از حساب 1234", knownAdvertiser = true)
        assertEquals(SmsSubtype.TRANSACTION, debit.subtype)
        val bill = SmsClassifier.classify("30001234", "سررسید قبض شما فردا است", knownAdvertiser = true)
        assertEquals(SmsCategory.SERVICE, bill.category)
    }

    // ---- normalizer

    @Test
    fun normalizerMapsDigitsAndLetterVariants() {
        assertEquals("لغو 11", TextNormalizer.normalize("لغو ۱۱"))
        assertEquals("لغو 11", TextNormalizer.normalize("لغو ١١"))
        assertEquals("کد", TextNormalizer.normalize("كد"))
        assertEquals("می شود", TextNormalizer.normalize("می‌شود"))
        assertEquals("یک", TextNormalizer.normalize("يك"))
    }
}

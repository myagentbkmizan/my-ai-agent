package com.myagent.assistant

/** Evaluates exposure against a limit explicitly supplied by the user. */
object CasinoBankrollPolicy {
    data class Report(
        val bankroll: Double,
        val totalExposure: Double,
        val exposurePercent: Double,
        val configuredLimitPercent: Double,
        val withinLimit: Boolean,
        val maximumStakePerRoundAtLimit: Double
    )

    fun assess(
        bankroll: Double,
        stakePerRound: Double,
        rounds: Int,
        maxExposurePercent: Double
    ): Report {
        require(bankroll.isFinite() && bankroll > 0.0) { "Bankroll ধনাত্মক ও সীমিত সংখ্যার হতে হবে।" }
        require(stakePerRound.isFinite() && stakePerRound > 0.0) { "প্রতি রাউন্ডের stake ধনাত্মক হতে হবে।" }
        require(rounds in 1..100_000) { "রাউন্ড সংখ্যা ১ থেকে ১,০০,০০০-এর মধ্যে হতে হবে।" }
        require(maxExposurePercent.isFinite() && maxExposurePercent in 0.0..100.0) {
            "Exposure limit ০ থেকে ১০০ শতাংশের মধ্যে দিন।"
        }
        val exposure = stakePerRound * rounds
        val allowedExposure = bankroll * maxExposurePercent / 100.0
        require(exposure.isFinite() && allowedExposure.isFinite()) { "Exposure হিসাবের সীমা অতিক্রম হয়েছে।" }
        val percent = exposure / bankroll * 100.0
        val maxStake = allowedExposure / rounds
        require(percent.isFinite() && maxStake.isFinite()) { "Exposure শতাংশ হিসাব করা যায়নি।" }
        return Report(
            bankroll = bankroll,
            totalExposure = exposure,
            exposurePercent = percent,
            configuredLimitPercent = maxExposurePercent,
            withinLimit = exposure <= allowedExposure,
            maximumStakePerRoundAtLimit = maxStake
        )
    }
}

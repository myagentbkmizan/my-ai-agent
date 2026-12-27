package com.myagent.assistant

import java.util.Locale
import kotlin.math.sqrt

/**
 * Generic expected-value calculator for user-supplied casino game rules.
 * It does not predict random outcomes, recommend wagers, or place bets.
 *
 * payoutMultiplier is the total amount returned per unit stake when that
 * outcome occurs (e.g. 2.0 means the stake plus an equal profit).
 */
object CasinoProbabilityEngine {
    data class Outcome(
        val label: String,
        val probability: Double,
        val payoutMultiplier: Double
    )

    data class Report(
        val stakePerRound: Double,
        val rounds: Int,
        val totalStake: Double,
        val expectedReturn: Double,
        val expectedNet: Double,
        val houseEdgePercent: Double,
        val standardDeviationPerRound: Double
    )

    fun analyze(stakePerRound: Double, rounds: Int, outcomes: List<Outcome>): Report {
        require(stakePerRound.isFinite() && stakePerRound > 0.0) {
            "প্রতি রাউন্ডের বাজি ধনাত্মক ও সীমিত সংখ্যার হতে হবে।"
        }
        require(rounds in 1..100_000) { "রাউন্ড সংখ্যা ১ থেকে ১,০০,০০০-এর মধ্যে দিন।" }
        require(outcomes.isNotEmpty() && outcomes.size <= 50) {
            "১ থেকে ৫০টি outcome দিতে হবে।"
        }
        require(outcomes.all { outcome ->
            outcome.label.isNotBlank() && outcome.label.length <= 80 &&
                outcome.probability.isFinite() && outcome.probability in 0.0..1.0 &&
                outcome.payoutMultiplier.isFinite() && outcome.payoutMultiplier >= 0.0
        }) { "Outcome-এর label, probability বা payout multiplier ভুল।" }

        val probabilityTotal = outcomes.sumOf { it.probability }
        require(probabilityTotal.isFinite() && kotlin.math.abs(probabilityTotal - 1.0) <= 0.000001) {
            "সব outcome-এর probability যোগফল ১ হতে হবে।"
        }

        val expectedMultiplier = outcomes.sumOf { it.probability * it.payoutMultiplier }
        val expectedNetMultiplier = expectedMultiplier - 1.0
        val varianceMultiplier = outcomes.sumOf { outcome ->
            val net = outcome.payoutMultiplier - 1.0
            outcome.probability * (net - expectedNetMultiplier) * (net - expectedNetMultiplier)
        }
        val totalStake = stakePerRound * rounds
        val expectedReturn = totalStake * expectedMultiplier
        val expectedNet = totalStake * expectedNetMultiplier
        val standardDeviation = stakePerRound * sqrt(varianceMultiplier)
        require(totalStake.isFinite() && expectedReturn.isFinite() && expectedNet.isFinite() &&
            varianceMultiplier.isFinite() && standardDeviation.isFinite()) {
            "এই ইনপুটে হিসাবের সীমা অতিক্রম হয়েছে।"
        }

        return Report(
            stakePerRound = stakePerRound,
            rounds = rounds,
            totalStake = totalStake,
            expectedReturn = expectedReturn,
            expectedNet = expectedNet,
            houseEdgePercent = (1.0 - expectedMultiplier) * 100.0,
            standardDeviationPerRound = standardDeviation
        )
    }

    fun europeanRouletteStraightUp(stake: Double, rounds: Int = 1): Report =
        analyze(stake, rounds, listOf(
            Outcome("জয়", 1.0 / 37.0, 36.0),
            Outcome("হার", 36.0 / 37.0, 0.0)
        ))

    fun americanRouletteStraightUp(stake: Double, rounds: Int = 1): Report =
        analyze(stake, rounds, listOf(
            Outcome("জয়", 1.0 / 38.0, 36.0),
            Outcome("হার", 37.0 / 38.0, 0.0)
        ))

    fun format(report: Report): String = buildString {
        append("ক্যাসিনো গেমের সম্ভাব্যতা বিশ্লেষণ (তাত্ত্বিক গড়)\n")
        append(String.format(Locale.US, "মোট বাজি: %.2f | প্রত্যাশিত ফেরত: %.2f\n", report.totalStake, report.expectedReturn))
        append(String.format(Locale.US, "প্রত্যাশিত নেট ফল: %.2f | House Edge: %.2f%%\n", report.expectedNet, report.houseEdgePercent))
        append(String.format(Locale.US, "প্রতি রাউন্ডে সম্ভাব্য ফলের standard deviation: %.2f\n", report.standardDeviationPerRound))
        append("এটি প্রদত্ত probability ও payout-এর গাণিতিক বিশ্লেষণ; পরবর্তী RNG ফলের পূর্বাভাস বা জয়ের নিশ্চয়তা নয়।")
    }
}

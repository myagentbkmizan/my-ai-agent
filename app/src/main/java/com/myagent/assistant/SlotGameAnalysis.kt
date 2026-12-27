package com.myagent.assistant

import java.util.Locale

/**
 * Transparent slot-math helper. It never predicts RNG outcomes or initiates wagers.
 */
object SlotGameAnalysis {
    data class Report(
        val rtpPercent: Double,
        val betPerSpin: Double,
        val spins: Int,
        val expectedReturn: Double,
        val expectedLoss: Double,
        val houseEdgePercent: Double
    )

    fun calculate(rtpPercent: Double, betPerSpin: Double, spins: Int): Report {
        require(rtpPercent in 0.0..100.0) { "RTP ০ থেকে ১০০ শতাংশের মধ্যে দিন।" }
        require(betPerSpin > 0.0) { "প্রতি স্পিনের বাজি শূন্যের বেশি হতে হবে।" }
        require(spins in 1..100000) { "স্পিন সংখ্যা ১ থেকে ১০০,০০০-এর মধ্যে দিন।" }
        val totalStake = betPerSpin * spins
        val expectedReturn = totalStake * rtpPercent / 100.0
        val edge = 100.0 - rtpPercent
        return Report(rtpPercent, betPerSpin, spins, expectedReturn, totalStake - expectedReturn, edge)
    }

    fun format(report: Report): String = buildString {
        append("স্লট গেমের গাণিতিক বিশ্লেষণ (তাত্ত্বিক গড়)\n")
        append(String.format(Locale.US, "RTP: %.2f%% | House Edge: %.2f%%\n", report.rtpPercent, report.houseEdgePercent))
        append("মোট বাজি: ").append(money(report.betPerSpin * report.spins)).append("\n")
        append("তাত্ত্বিক গড় ফেরত: ").append(money(report.expectedReturn)).append("\n")
        append("তাত্ত্বিক গড় ক্ষতি: ").append(money(report.expectedLoss)).append("\n")
        append("এটি বহুবারের গাণিতিক প্রত্যাশা, পরের স্পিনের ফল নয়। কোনো জয়ের নিশ্চয়তা বা RNG পূর্বাভাস নয়।")
    }

    private fun money(value: Double): String = String.format(Locale.US, "%.2f", value)
}

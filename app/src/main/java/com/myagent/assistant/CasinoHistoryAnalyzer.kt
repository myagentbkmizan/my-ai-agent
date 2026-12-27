package com.myagent.assistant

import java.util.Locale

/** Summarizes user-supplied completed rounds; history is not used to predict future RNG results. */
object CasinoHistoryAnalyzer {
    data class RoundRecord(val stake: Double, val returned: Double)

    data class Report(
        val rounds: Int,
        val wins: Int,
        val losses: Int,
        val pushes: Int,
        val totalStake: Double,
        val totalReturned: Double,
        val netResult: Double,
        val winRatePercent: Double,
        val netReturnPercent: Double
    )

    fun analyze(records: List<RoundRecord>): Report {
        require(records.size <= 100_000) { "সর্বোচ্চ ১,০০,০০০টি history record বিশ্লেষণ করা যাবে।" }
        require(records.all { it.stake.isFinite() && it.stake > 0.0 && it.returned.isFinite() && it.returned >= 0.0 }) {
            "প্রতিটি record-এ ধনাত্মক stake এবং শূন্য বা ধনাত্মক returned amount দিন।"
        }
        val wins = records.count { it.returned > it.stake }
        val losses = records.count { it.returned < it.stake }
        val pushes = records.size - wins - losses
        val totalStake = records.sumOf { it.stake }
        val totalReturned = records.sumOf { it.returned }
        val net = totalReturned - totalStake
        require(totalStake.isFinite() && totalReturned.isFinite() && net.isFinite()) {
            "History total হিসাবের সীমা অতিক্রম হয়েছে।"
        }
        val rounds = records.size
        return Report(
            rounds = rounds,
            wins = wins,
            losses = losses,
            pushes = pushes,
            totalStake = totalStake,
            totalReturned = totalReturned,
            netResult = net,
            winRatePercent = if (rounds == 0) 0.0 else wins.toDouble() / rounds * 100.0,
            netReturnPercent = if (totalStake == 0.0) 0.0 else net / totalStake * 100.0
        )
    }

    fun format(report: Report): String = buildString {
        append("ব্যবহারকারীর দেওয়া গেম ইতিহাসের সারাংশ\n")
        append("রাউন্ড: ${report.rounds} | জয়: ${report.wins} | হার: ${report.losses} | Push: ${report.pushes}\n")
        append(String.format(Locale.US, "Win rate: %.2f%% | Net return: %.2f%%\n", report.winRatePercent, report.netReturnPercent))
        append(String.format(Locale.US, "মোট stake: %.2f | ফেরত: %.2f | Net result: %.2f\n", report.totalStake, report.totalReturned, report.netResult))
        append("এটি অতীতের রেকর্ডের হিসাব; ভবিষ্যৎ ফল বা RNG পূর্বাভাস নয়।")
    }
}

package com.myagent.assistant

/** Game coverage catalogue; variable rules require user-supplied probabilities and payouts. */
object CasinoGameCatalog {
    data class Game(
        val id: String,
        val name: String,
        val requiredInputs: List<String>,
        val analysisNote: String
    )

    private val games = listOf(
        Game("slots", "Slots", listOf("published RTP", "stake per spin", "spin count"), "RTP is a long-run theoretical average, not a next-spin prediction."),
        Game("crash", "Crash", listOf("cash-out multiplier", "probability of reaching multiplier", "stake"), "Use verified game rules or user-supplied probability; do not infer the next crash point."),
        Game("roulette", "Roulette", listOf("European/American wheel", "bet type", "payout"), "Wheel variant changes the probability and house edge."),
        Game("blackjack", "Blackjack", listOf("table rules", "win/push/loss probabilities", "payout"), "Strategy, deck count, dealer rules and player decisions affect the odds."),
        Game("poker", "Poker", listOf("format", "player count", "win probability", "fees/rake"), "Skill, opponents and rake matter; a fixed house edge is not assumed."),
        Game("teen_patti", "Teen Patti", listOf("variant", "player count", "win probability", "payout/commission"), "Variant-specific rules and player count must be supplied."),
        Game("baccarat", "Baccarat", listOf("bet type", "table variant", "payout/commission"), "Banker, Player and Tie bets have different probabilities and payouts."),
        Game("dice", "Dice", listOf("dice rules", "winning combinations", "payout"), "Exact dice rules and payout table are required.")
    )

    fun all(): List<Game> = games

    fun find(id: String): Game? =
        games.firstOrNull { it.id == id.trim().lowercase(java.util.Locale.ROOT) }
}

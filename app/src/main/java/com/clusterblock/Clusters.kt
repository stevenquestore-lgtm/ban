package com.clusterblock

data class Cluster(val id: Int, val name: String, val host: String, val port: Int)

object Clusters {
    const val PREFS = "clusters"
    const val KEY_BLOCKED = "blocked"

    // Чтобы добавить ещё кластер, допишите id в диапазон (0..5 и т.д.)
    val all: List<Cluster> = (0..4).map {
        Cluster(it, "RU C$it", "login$it.tanksblitz.ru", 20016)
    }
}

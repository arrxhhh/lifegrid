package `in`.lifegrid.app

data class Route(val name: String, val id: String = "")

class Nav(
    val go: (Route) -> Unit,
    val back: () -> Unit,
    val tab: (String) -> Unit,
    val toast: (String) -> Unit
)

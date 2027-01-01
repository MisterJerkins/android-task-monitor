package app.taskmonitor.core.metrics

/** [root] and everything it has started, parents before their children. */
fun <T> treeOf(root: T, all: List<T>, sampleOf: (T) -> ProcessSample): List<T> {
    val children = all.groupBy { sampleOf(it).parentPid }
    val tree = mutableListOf(root)
    var next = 0
    while (next < tree.size) tree += children[sampleOf(tree[next++]).id.pid].orEmpty()
    return tree
}

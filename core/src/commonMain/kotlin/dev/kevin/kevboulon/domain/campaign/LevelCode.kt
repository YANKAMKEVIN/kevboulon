package dev.kevin.kevboulon.domain.campaign

import dev.kevin.kevboulon.domain.model.Cell
import dev.kevin.kevboulon.domain.model.Level
import dev.kevin.kevboulon.domain.model.Pattern
import dev.kevin.kevboulon.domain.model.Plank

/**
 * Écriture compacte d'un niveau, pour figer dans le code les niveaux générés de la route.
 * `"57|10 30 22|10-30:02:1 ...|0 2"` : largeur et hauteur, trous (x puis y), planches
 * (de-à, rangs des trous, motif), puis les trous qui portent un boulon.
 */
object LevelCode {
    fun encode(level: Level): String {
        val holes = level.holes.joinToString(" ") { cell(it) }
        val planks =
            level.planks.joinToString(" ") { p ->
                "${cell(p.from)}-${cell(p.to)}:${p.holes.joinToString("")}:${p.pattern.ordinal}"
            }
        return "${level.width}${level.height}|$holes|$planks|${level.bolts.sorted().joinToString(" ")}"
    }

    fun decode(code: String): Level {
        val (size, holes, planks, bolts) = code.split("|")
        return Level(
            width = size[0].digitToInt(),
            height = size[1].digitToInt(),
            holes = holes.split(" ").map(::parseCell),
            planks =
                planks.split(" ").mapIndexed { id, text ->
                    val (span, ranks, pattern) = text.split(":")
                    val (from, to) = span.split("-")
                    Plank(id, parseCell(from), parseCell(to), ranks.map { it.digitToInt() }, Pattern.entries[pattern.toInt()])
                },
            bolts = if (bolts.isEmpty()) emptySet() else bolts.split(" ").map { it.toInt() }.toSet(),
        )
    }

    private fun cell(c: Cell): String = "${c.x}${c.y}"

    private fun parseCell(text: String): Cell = Cell(text[0].digitToInt(), text[1].digitToInt())
}

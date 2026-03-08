package de.agrarmonitor.parser

import org.springframework.stereotype.Component
import org.w3c.dom.Element
import org.w3c.dom.Document
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Parses FS25 farmlands_*.xml (NEW in FS25 – does not exist in FS22).
 *
 * These files record which farmland plots belong to which farm.
 * Filename pattern: farmlands_[savegameIndex].xml  (or just farmlands.xml)
 */
@Component
class FarmlandsParser {

    data class Farmland(
        val id: Int,
        val farmId: Int,       // 0 = not owned
        val price: Long
    )

    data class FarmlandsSavegame(
        val farmlands: List<Farmland>
    )

    fun parse(savegameDir: File): FarmlandsSavegame {
        // FS25 stores this as "farmlands.xml" inside the savegame folder
        val candidates = listOf(
            File(savegameDir, "farmlands.xml"),
            File(savegameDir, "farmlands_savegame.xml")
        )
        val file = candidates.firstOrNull { it.exists() } ?: return FarmlandsSavegame(emptyList())

        return try {
            val doc = parseXml(file)
            val root = doc.documentElement
            val nodes = root.getElementsByTagName("farmland")
            val list = mutableListOf<Farmland>()

            for (i in 0 until nodes.length) {
                val elem = nodes.item(i) as? Element ?: continue
                list.add(
                    Farmland(
                        id     = elem.getAttribute("id").toIntOrNull()     ?: i,
                        farmId = elem.getAttribute("farmId").toIntOrNull() ?: 0,
                        price  = elem.getAttribute("price").toLongOrNull() ?: 0L
                    )
                )
            }
            FarmlandsSavegame(list)
        } catch (e: Exception) {
            println("[FarmlandsParser] Error: ${e.message}")
            FarmlandsSavegame(emptyList())
        }
    }

    private fun parseXml(file: File): Document {
        val dbf = DocumentBuilderFactory.newInstance()
        return dbf.newDocumentBuilder().parse(file)
    }
}

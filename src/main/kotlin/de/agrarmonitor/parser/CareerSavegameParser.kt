package de.agrarmonitor.parser

import org.springframework.stereotype.Component
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.NodeList
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Parses FS25 careerSavegame.xml.
 *
 * FS22 → FS25 change:
 *   FS22: farmersInfo.xml  → <statistics money="123" playerName="..." mapId="..." />
 *   FS25: careerSavegame.xml → <farms><farm farmId="1" money="123" name="..." /></farms>
 *                              <mapId>...</mapId>
 *                              → players now in separate players.xml
 */
@Component
class CareerSavegameParser {

    data class FarmInfo(
        val farmId: Int,
        val name: String,
        val money: Double,
        val loan: Double = 0.0,
        val color: Int = 1
    )

    data class CareerSavegame(
        val farms: List<FarmInfo>,
        val mapId: String,
        val savegameName: String,
        val savegameIndex: Int,
        val playTime: Double,
        val slotUsage: Int,
        val slotTotal: Int,
        val traveledDistance: Double,
        val harvestedCrops: Double,
        val seedsUsed: Double
    )

    /**
     * Parse careerSavegame.xml from the given savegame directory.
     */
    fun parse(savegameDir: File): CareerSavegame? {
        // FS25 primary file
        val careerFile = File(savegameDir, "careerSavegame.xml")
        if (!careerFile.exists()) return null

        return try {
            val doc = parseXml(careerFile)
            val root = doc.documentElement

            CareerSavegame(
                farms          = parseFarms(root),
                mapId          = getTextContent(root, "mapId") ?: "",
                savegameName   = root.getAttribute("savegameName").ifEmpty { savegameDir.name },
                savegameIndex  = savegameDir.name.removePrefix("savegame").toIntOrNull() ?: 1,
                playTime       = root.getAttribute("playTime").toDoubleOrNull() ?: 0.0,
                slotUsage      = parseSlotSystem(root, "usedSlots"),
                slotTotal      = parseSlotSystem(root, "totalSlots"),
                traveledDistance = parseStatistic(root, "traveledDistance"),
                harvestedCrops   = parseStatistic(root, "harvestedCrops"),
                seedsUsed        = parseStatistic(root, "seedsUsed")
            )
        } catch (e: Exception) {
            println("[CareerSavegameParser] Error parsing ${careerFile.path}: ${e.message}")
            null
        }
    }

    private fun parseFarms(root: Element): List<FarmInfo> {
        val result = mutableListOf<FarmInfo>()
        val farmsNode = root.getElementsByTagName("farms")
        if (farmsNode.length == 0) {
            // Fallback: single-player savegame without explicit <farms> block
            // Check for legacy FS22-style <statistics money="..." />
            val statsNodes = root.getElementsByTagName("statistics")
            if (statsNodes.length > 0) {
                val stats = statsNodes.item(0) as? Element
                val money = stats?.getAttribute("money")?.toDoubleOrNull() ?: 0.0
                result.add(FarmInfo(farmId = 1, name = "Farm", money = money))
            }
            return result
        }

        val farmsElem = farmsNode.item(0) as? Element ?: return result
        val farmNodes = farmsElem.getElementsByTagName("farm")
        for (i in 0 until farmNodes.length) {
            val farmElem = farmNodes.item(i) as? Element ?: continue
            result.add(
                FarmInfo(
                    farmId = farmElem.getAttribute("farmId").toIntOrNull() ?: 1,
                    name   = farmElem.getAttribute("name").ifEmpty { "Farm" },
                    money  = farmElem.getAttribute("money").toDoubleOrNull() ?: 0.0,
                    loan   = farmElem.getAttribute("loan").toDoubleOrNull() ?: 0.0,
                    color  = farmElem.getAttribute("color").toIntOrNull() ?: 1,
                )
            )
        }
        return result
    }

    private fun parseSlotSystem(root: Element, attr: String): Int {
        val nodes = root.getElementsByTagName("slotSystem")
        if (nodes.length == 0) return 0
        return (nodes.item(0) as? Element)?.getAttribute(attr)?.toIntOrNull() ?: 0
    }

    private fun parseStatistic(root: Element, attrName: String): Double {
        val statsNodes = root.getElementsByTagName("statistics")
        if (statsNodes.length == 0) return 0.0
        return (statsNodes.item(0) as? Element)?.getAttribute(attrName)?.toDoubleOrNull() ?: 0.0
    }

    private fun getTextContent(root: Element, tagName: String): String? {
        val nodes = root.getElementsByTagName(tagName)
        if (nodes.length == 0) return null
        return nodes.item(0)?.textContent?.trim()
    }

    private fun parseXml(file: File): Document {
        val dbf = DocumentBuilderFactory.newInstance()
        val db = dbf.newDocumentBuilder()
        return db.parse(file)
    }
}

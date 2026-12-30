package com.example.data.ai

import com.example.data.model.AiRoutingMode
import com.example.data.model.BlockEntity
import com.example.data.model.SectionEntity
import com.example.data.model.ValidityStatus

data class BudgetedContextResult(
    val text: String,
    val includedBlocks: Int,
    val totalCandidateBlocks: Int,
    val wasTruncated: Boolean,
)

/**
 * Construit un contexte projet borné sur des frontières exactes de blocs :
 * priorise les blocs épinglés puis VALID avant TO_VERIFY, sans jamais couper un bloc au milieu.
 */
object AiContextBudgeter {
    const val CLOUD_BUDGET_CHARS = 18_000
    const val LOCAL_BUDGET_CHARS = 9_000

    fun budgetCharsFor(routingMode: AiRoutingMode, hasLocalPreferred: Boolean = false): Int {
        return when {
            routingMode == AiRoutingMode.LOCAL_ONLY -> LOCAL_BUDGET_CHARS
            routingMode == AiRoutingMode.LOCAL_FIRST && hasLocalPreferred -> LOCAL_BUDGET_CHARS
            else -> CLOUD_BUDGET_CHARS
        }
    }

    fun buildAssistantContext(
        sections: List<SectionEntity>,
        blocks: List<BlockEntity>,
        maxChars: Int = CLOUD_BUDGET_CHARS,
    ): BudgetedContextResult {
        val candidates = blocks.filter { it.validityStatus != ValidityStatus.INVALID }
        if (candidates.isEmpty()) {
            return BudgetedContextResult("", 0, 0, false)
        }

        val sectionMap = sections.associateBy { it.id }
        val prioritized = candidates.sortedWith(
            compareByDescending<BlockEntity> { it.isPinned }
                .thenBy {
                    when (it.validityStatus) {
                        ValidityStatus.VALID -> 0
                        ValidityStatus.TO_VERIFY -> 1
                        ValidityStatus.INVALID -> 2
                    }
                }
                .thenBy { sectionMap[it.sectionId]?.sortOrder ?: Int.MAX_VALUE }
                .thenBy { it.sortOrder }
        )

        val selected = mutableListOf<BlockEntity>()
        var usedChars = 0
        for (block in prioritized) {
            val secName = sectionMap[block.sectionId]?.name ?: "Boîte de réception"
            val approxBlockCost = secName.length + block.title.length + block.content.length + 96
            if (selected.isEmpty() && approxBlockCost > maxChars) {
                val allowedContent = (maxChars - 160).coerceAtLeast(200)
                selected.add(block.copy(content = block.content.take(allowedContent) + "…"))
                usedChars += maxChars
                break
            }
            if (usedChars + approxBlockCost > maxChars) {
                continue
            }
            selected.add(block)
            usedChars += approxBlockCost
        }

        val selectedOrdered = candidates.filter { orig -> selected.any { it.id == orig.id } }
            .map { orig -> selected.first { it.id == orig.id } }

        val formatted = AiPrompts.formatBlocksForContext(sections, selectedOrdered, includeIds = true)
        val truncated = selectedOrdered.size < candidates.size ||
            selectedOrdered.anyIndexedChanged(candidates)

        val finalOut = if (truncated) {
            "$formatted\n\n[Contexte priorisé : ${selectedOrdered.size}/${candidates.size} blocs inclus pour respecter la fenêtre modèle]"
        } else {
            formatted
        }
        return BudgetedContextResult(
            text = finalOut,
            includedBlocks = selectedOrdered.size,
            totalCandidateBlocks = candidates.size,
            wasTruncated = truncated,
        )
    }

    private fun List<BlockEntity>.anyIndexedChanged(originals: List<BlockEntity>): Boolean {
        val byId = originals.associateBy { it.id }
        return any { b -> byId[b.id]?.content?.length != b.content.length }
    }
}

package com.cal.solve.ai

import com.cal.solve.contracts.ModelPackSpec

/**
 * Verified, ungated, Apache-2.0 Gemma 4 E2B multimodal bundle pinned to an exact
 * Hugging Face commit SHA so upstream updates can never silently break checksums.
 *
 * Verified against Hugging Face tree API on 2026-12-30:
 * - Repo: litert-community/gemma-4-E2B-it-litert-lm (gated = false, license = apache-2.0)
 * - Revision: c6a1202a829ddd234650c1adaebfa7215c935c8b
 * - Size: 2,481,831,936 bytes (~2.31 GiB)
 * - SHA-256: 3bbd6af6e175fec302cf1a0ebbbf13a0dd15a446215e20abec980042d9f27415
 */
object GemmaModelSpecs {
    val GEMMA_4_E2B_IT = ModelPackSpec(
        id = "gemma-4-e2b-it-multimodal",
        displayName = "Gemma 4 E2B (Vision + Audio + Text)",
        license = "Apache-2.0",
        huggingFaceRepo = "litert-community/gemma-4-E2B-it-litert-lm",
        pinnedRevision = "c6a1202a829ddd234650c1adaebfa7215c935c8b",
        fileName = "gemma-4-E2B-it.litertlm",
        downloadUrl = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/c6a1202a829ddd234650c1adaebfa7215c935c8b/gemma-4-E2B-it.litertlm",
        expectedSizeBytes = 2_481_831_936L,
        expectedSha256 = "3bbd6af6e175fec302cf1a0ebbbf13a0dd15a446215e20abec980042d9f27415",
    )
}

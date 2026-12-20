package id.hpdealfinder

import id.hpdealfinder.data.ai.AiProviderId
import id.hpdealfinder.data.ai.CatalogModel
import id.hpdealfinder.data.ai.CostRoute
import id.hpdealfinder.data.ai.FreeAiGuardState
import id.hpdealfinder.data.ai.FreeAiPolicy
import id.hpdealfinder.data.ai.costRoute

/** Katalog uji: semua model tanpa akun tertulis jelas "anonymous" (gratis tervalidasi). */
internal val allKeylessFreeCatalog: List<CatalogModel> = AiProviderId.entries
    .filter { it.costRoute == CostRoute.KEYLESS_NO_ACCOUNT }
    .map { CatalogModel(setOf(it.modelId), "anonymous", false, it.modelId) }

/** Status setelah cek katalog sukses pada [nowMillis]: semua model tanpa akun lolos Free Tier Validator. */
internal fun verifiedGuard(nowMillis: Long, base: FreeAiGuardState = FreeAiGuardState()): FreeAiGuardState =
    FreeAiPolicy.applyCatalog(base, allKeylessFreeCatalog, nowMillis)

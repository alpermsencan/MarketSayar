package com.marketsayar.app.parser

import com.marketsayar.app.model.ParsedTag
import kotlin.math.abs

/**
 * Stabilizes live camera OCR readings so items are added automatically ("tak tak")
 * without flickering, false positives, or accidental duplicates when holding steady on one tag.
 */
class ScanStabilizer(
    private val requiredMatches: Int = 2,
    private val matchWindowMs: Long = 1400L,
    private val cooldownMs: Long = 1600L,
    private val clearResetMs: Long = 700L
) {
    sealed class Result {
        data object Idle : Result()
        data class Reading(val tag: ParsedTag, val progress: Float) : Result()
        data class Confirmed(val tag: ParsedTag) : Result()
        data object Cooldown : Result()
    }

    private var candidatePrice: Double? = null
    private var candidateBestName: String? = null
    private var matchCount: Int = 0
    private var lastMatchTimeMs: Long = 0L

    private var lastConfirmedPrice: Double? = null
    private var lastConfirmedTimeMs: Long = 0L
    private var emptySinceMs: Long? = null

    fun onFrame(tag: ParsedTag?, nowMs: Long = System.currentTimeMillis()): Result {
        if (tag == null) {
            if (emptySinceMs == null) {
                emptySinceMs = nowMs
            } else if (nowMs - emptySinceMs!! >= clearResetMs) {
                // Camera moved away from the previous tag -> unlock immediately for next item
                lastConfirmedPrice = null
                resetCandidate()
            }
            return Result.Idle
        }

        emptySinceMs = null

        // If we are still pointing at the exact same tag right after confirming it, stay in cooldown
        val sameAsLastConfirmed = lastConfirmedPrice != null &&
            abs(lastConfirmedPrice!! - tag.price) < 0.01

        if (sameAsLastConfirmed) {
            // Keep locked while staring at the exact same price tag
            return Result.Cooldown
        }

        // Brief global cooldown between distinct tags so hand movement doesn't trigger mid-transition
        if (nowMs - lastConfirmedTimeMs < cooldownMs && lastConfirmedPrice != null) {
            return Result.Cooldown
        }

        val matchesCurrentCandidate = candidatePrice != null &&
            abs(candidatePrice!! - tag.price) < 0.01 &&
            (nowMs - lastMatchTimeMs) <= matchWindowMs

        if (matchesCurrentCandidate) {
            matchCount++
            lastMatchTimeMs = nowMs
            candidateBestName = pickBetterName(candidateBestName, tag.productName)
        } else {
            candidatePrice = tag.price
            candidateBestName = tag.productName
            matchCount = 1
            lastMatchTimeMs = nowMs
        }

        return if (matchCount >= requiredMatches) {
            val confirmed = ParsedTag(
                productName = candidateBestName,
                price = candidatePrice!!
            )
            lastConfirmedPrice = confirmed.price
            lastConfirmedTimeMs = nowMs
            resetCandidate()
            Result.Confirmed(confirmed)
        } else {
            Result.Reading(
                tag = ParsedTag(candidateBestName, candidatePrice!!),
                progress = matchCount.toFloat() / requiredMatches.toFloat()
            )
        }
    }

    fun reset() {
        resetCandidate()
        lastConfirmedPrice = null
        lastConfirmedTimeMs = 0L
        emptySinceMs = null
    }

    private fun resetCandidate() {
        candidatePrice = null
        candidateBestName = null
        matchCount = 0
        lastMatchTimeMs = 0L
    }

    private fun pickBetterName(existing: String?, incoming: String?): String? {
        if (existing.isNullOrBlank()) return incoming
        if (incoming.isNullOrBlank()) return existing
        return if (incoming.length > existing.length) incoming else existing
    }
}

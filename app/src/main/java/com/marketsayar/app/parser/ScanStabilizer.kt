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
    private var candidateIsPerKg: Boolean = false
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
                lastConfirmedPrice = null
                resetCandidate()
            }
            return Result.Idle
        }

        emptySinceMs = null

        val sameAsLastConfirmed = lastConfirmedPrice != null &&
            abs(lastConfirmedPrice!! - tag.price) < 0.01

        if (sameAsLastConfirmed) {
            return Result.Cooldown
        }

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
            candidateIsPerKg = candidateIsPerKg || tag.isPerKg
        } else {
            candidatePrice = tag.price
            candidateBestName = tag.productName
            candidateIsPerKg = tag.isPerKg
            matchCount = 1
            lastMatchTimeMs = nowMs
        }

        return if (matchCount >= requiredMatches) {
            val confirmed = ParsedTag(
                productName = candidateBestName,
                price = candidatePrice!!,
                isPerKg = candidateIsPerKg
            )
            lastConfirmedPrice = confirmed.price
            lastConfirmedTimeMs = nowMs
            resetCandidate()
            Result.Confirmed(confirmed)
        } else {
            Result.Reading(
                tag = ParsedTag(candidateBestName, candidatePrice!!, candidateIsPerKg),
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
        candidateIsPerKg = false
        matchCount = 0
        lastMatchTimeMs = 0L
    }

    private fun pickBetterName(existing: String?, incoming: String?): String? {
        if (existing.isNullOrBlank()) return incoming
        if (incoming.isNullOrBlank()) return existing
        return if (incoming.length > existing.length) incoming else existing
    }
}

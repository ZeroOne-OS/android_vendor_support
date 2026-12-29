/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.support.nrsa

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.util.Log

/**
 * The 5G standalone (SA) switch of a SIM.
 *
 * Settings and the Quick Settings tile only talk to a content provider. Which modem interface is
 * behind it is up to the device: a device that can switch SA ships a provider with [AUTHORITY]
 * which answers [METHOD_GET] and [METHOD_SET]. Without one, the switch and the tile stay away.
 *
 * [isEnabled] and [setEnabled] wait for the modem, so never call them on the main thread.
 */
object NrSa {
    const val AUTHORITY = "org.zeroone.support.nrsa"

    /** Takes the subscription id as argument. Answers with [KEY_ENABLED], or null if unknown. */
    const val METHOD_GET = "get"

    /**
     * Takes the subscription id as argument and the wish as [KEY_ENABLED]. Answers with
     * [KEY_SUCCESS].
     */
    const val METHOD_SET = "set"

    const val KEY_ENABLED = "enabled"
    const val KEY_SUCCESS = "success"

    /** Changes when SA was switched, no matter by whom. */
    @JvmField val CONTENT_URI: Uri = Uri.parse("content://$AUTHORITY")

    private const val TAG = "NrSa"

    /** Whether this device can switch SA at all. */
    @JvmStatic
    fun isSupported(context: Context): Boolean =
        context.packageManager.resolveContentProvider(AUTHORITY, 0) != null

    /** Whether the modem may use SA networks for this SIM, or null if it does not say. */
    @JvmStatic
    fun isEnabled(context: Context, subId: Int): Boolean? {
        val answer = call(context, METHOD_GET, subId, null) ?: return null
        return if (answer.containsKey(KEY_ENABLED)) answer.getBoolean(KEY_ENABLED) else null
    }

    /** Returns whether the modem has taken the change. */
    @JvmStatic
    fun setEnabled(context: Context, subId: Int, enabled: Boolean): Boolean {
        val wish = Bundle().apply { putBoolean(KEY_ENABLED, enabled) }
        return call(context, METHOD_SET, subId, wish)?.getBoolean(KEY_SUCCESS) ?: false
    }

    private fun call(context: Context, method: String, subId: Int, extras: Bundle?): Bundle? =
        try {
            context.contentResolver.call(CONTENT_URI, method, subId.toString(), extras)
        } catch (e: RuntimeException) {
            Log.e(TAG, "$method failed for subscription $subId", e)
            null
        }
}

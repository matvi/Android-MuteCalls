package com.mutecontact.app.data.contacts

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.ContactsContract
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * Writes the per-contact CUSTOM_RINGTONE field so the system's own dialer plays the
 * group/override's selected ringtone for calls Mute Contact lets through (§6, Option C).
 * This is a real, documented ContactsContract mechanism used by the stock Contacts app's
 * own "set ringtone for this contact" feature - Mute Contact doesn't play the ringtone
 * itself, it just tells the system which one to use for that contact.
 *
 * Requires WRITE_CONTACTS. Silently no-ops if it isn't granted; the call is still
 * allowed to ring (via RingerOverrideController's volume/ringer-mode override), it just
 * plays whichever ringtone the system would otherwise use for that number.
 */
class DeviceContactRingtoneWriter @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun setCustomRingtone(lookupKey: String, ringtoneUri: String?) {
        try {
            val lookupUri = Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_LOOKUP_URI, lookupKey)
            val contactUri = ContactsContract.Contacts.lookupContact(context.contentResolver, lookupUri) ?: return
            val values = ContentValues().apply {
                put(ContactsContract.Contacts.CUSTOM_RINGTONE, ringtoneUri)
            }
            context.contentResolver.update(contactUri, values, null, null)
        } catch (e: SecurityException) {
            Log.w(TAG, "Cannot set custom ringtone for $lookupKey: WRITE_CONTACTS not granted", e)
        }
    }

    private companion object {
        const val TAG = "RingtoneWriter"
    }
}

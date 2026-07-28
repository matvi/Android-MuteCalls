package com.mutecontact.app.data.contacts

import android.content.Context
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.database.getStringOrNull
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** A contact as read live from the device address book - no app-owned copy of this data
 *  is persisted (NFR-11). */
data class DeviceContact(
    val lookupKey: String,
    val displayName: String,
    val phoneNumbers: List<String>,
)

/**
 * Reads contacts directly from ContactsContract via the ContentResolver. Requires
 * READ_CONTACTS to be granted - callers should check permission state first via
 * ContactsPermission and treat an empty result as "no permission" vs. "no contacts"
 * at the UI layer.
 */
class DeviceContactsDataSource @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun getAllContacts(): List<DeviceContact> = try {
        queryAllContacts()
    } catch (e: SecurityException) {
        // READ_CONTACTS not granted yet; caller is responsible for gating this on
        // permission state, this is just a defensive fallback against timing races.
        emptyList()
    }

    private fun queryAllContacts(): List<DeviceContact> {
        val resolver = context.contentResolver
        val contacts = LinkedHashMap<String, MutableList<String>>()
        val names = HashMap<String, String>()

        resolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
                ContactsContract.CommonDataKinds.Phone.NUMBER,
            ),
            null,
            null,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
        )?.use { cursor ->
            val lookupKeyIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY)
            val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
            val numberIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)

            while (cursor.moveToNext()) {
                val lookupKey = cursor.getStringOrNull(lookupKeyIdx) ?: continue
                val name = cursor.getStringOrNull(nameIdx) ?: continue
                val number = cursor.getStringOrNull(numberIdx) ?: continue

                names[lookupKey] = name
                contacts.getOrPut(lookupKey) { mutableListOf() }.add(number)
            }
        }

        return contacts.map { (lookupKey, numbers) ->
            DeviceContact(lookupKey, names[lookupKey].orEmpty(), numbers)
        }
    }

    /** Resolves a raw incoming-call number to a device contact, using the same lookup
     *  the system dialer uses (handles formatting variations better than a raw match). */
    fun findByPhoneNumber(rawNumber: String): DeviceContact? = try {
        queryByPhoneNumber(rawNumber)
    } catch (e: SecurityException) {
        null
    }

    private fun queryByPhoneNumber(rawNumber: String): DeviceContact? {
        val uri: Uri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(rawNumber),
        )
        context.contentResolver.query(
            uri,
            arrayOf(
                ContactsContract.PhoneLookup.LOOKUP_KEY,
                ContactsContract.PhoneLookup.DISPLAY_NAME,
            ),
            null,
            null,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val lookupKeyIdx = cursor.getColumnIndexOrThrow(ContactsContract.PhoneLookup.LOOKUP_KEY)
                val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.PhoneLookup.DISPLAY_NAME)
                val lookupKey = cursor.getStringOrNull(lookupKeyIdx)
                val name = cursor.getStringOrNull(nameIdx)
                if (lookupKey != null && name != null) {
                    return DeviceContact(lookupKey, name, phoneNumbers = listOf(rawNumber))
                }
            }
        }
        return null
    }
}

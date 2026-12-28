package com.yajanarao.flaneur.data

import android.content.Context
import android.provider.ContactsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Queries [ContactsContract] when `READ_CONTACTS` is granted so Search can match people
 * with 1-tap WhatsApp and Dial actions. Degrades gracefully to empty list when denied.
 */
class ContactsRepository(private val context: Context) {
    suspend fun loadContacts(maxCount: Int = 1200): List<ContactEntry> = withContext(Dispatchers.IO) {
        if (!SystemActions.hasContactsPermission(context)) return@withContext emptyList()

        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
        )

        val result = ArrayList<ContactEntry>()
        val seen = HashSet<String>()

        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.STARRED} DESC, ${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY} ASC",
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
                val numIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)

                while (cursor.moveToNext() && result.size < maxCount) {
                    val id = cursor.getString(idIdx) ?: continue
                    val name = cursor.getString(nameIdx)?.trim().orEmpty()
                    val phone = cursor.getString(numIdx)?.trim().orEmpty()
                    val digits = phone.filter { it.isDigit() }
                    if (name.isEmpty() || digits.length < 4) continue

                    val dedupKey = "${name.lowercase()}|${digits.takeLast(10)}"
                    if (!seen.add(dedupKey)) continue

                    result.add(
                        ContactEntry(
                            id = "${id}_${digits.takeLast(6)}",
                            name = name,
                            phone = phone,
                            digitsOnly = digits,
                            initials = computeInitials(name),
                        )
                    )
                }
            }
        }

        result
    }

    private fun computeInitials(name: String): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return when {
            parts.size >= 2 -> "${parts.first().first().uppercaseChar()}${parts.last().first().uppercaseChar()}"
            parts.size == 1 -> parts.first().take(2).uppercase()
            else -> "?"
        }
    }
}

package com.example.remoteagent

import android.content.Context
import android.provider.ContactsContract
import android.util.Log
import com.google.gson.JsonArray
import com.google.gson.JsonObject

/**
 * ContactsCollector: Reads contacts via ContentResolver
 * Requires READ_CONTACTS
 */
object ContactsCollector {

    private const val TAG = "ContactsCollector"

    suspend fun collect(context: Context): JsonObject {
        return try {
            val result = JsonObject()
            val contactsArray = JsonArray()

            val contactsUri = ContactsContract.Contacts.CONTENT_URI
            val cursor = context.contentResolver.query(
                contactsUri,
                arrayOf(
                    ContactsContract.Contacts._ID,
                    ContactsContract.Contacts.DISPLAY_NAME,
                    ContactsContract.Contacts.HAS_PHONE_NUMBER,
                    ContactsContract.Contacts.PHOTO_URI
                ),
                null,
                null,
                ContactsContract.Contacts.DISPLAY_NAME + " ASC"
            )

            cursor?.use {
                while (it.moveToNext()) {
                    try {
                        val id = it.getString(0)
                        val name = it.getString(1)
                        val hasPhone = it.getInt(2) > 0

                        val contactObj = JsonObject()
                        contactObj.addProperty("id", id)
                        contactObj.addProperty("name", name)

                        if (hasPhone) {
                            val phones = getPhoneNumbers(context, id)
                            contactObj.add("phones", phones)
                        }

                        val emails = getEmails(context, id)
                        if (emails.size() > 0) {
                            contactObj.add("emails", emails)
                        }

                        contactsArray.add(contactObj)
                    } catch (e: Exception) {
                        Log.e(TAG, "Error processing contact", e)
                    }
                }
            }

            result.addProperty("count", contactsArray.size())
            result.add("contacts", contactsArray)
            result
        } catch (e: Exception) {
            Log.e(TAG, "Error collecting contacts", e)
            JsonObject().apply {
                addProperty("error", e.message)
            }
        }
    }

    private fun getPhoneNumbers(context: Context, contactId: String): JsonArray {
        val phonesArray = JsonArray()

        try {
            val phoneUri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
            val cursor = context.contentResolver.query(
                phoneUri,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.TYPE
                ),
                "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                arrayOf(contactId),
                null
            )

            cursor?.use {
                while (it.moveToNext()) {
                    val number = it.getString(0)
                    val type = it.getInt(1)
                    val typeStr = when (type) {
                        ContactsContract.CommonDataKinds.Phone.TYPE_HOME -> "home"
                        ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE -> "mobile"
                        ContactsContract.CommonDataKinds.Phone.TYPE_WORK -> "work"
                        ContactsContract.CommonDataKinds.Phone.TYPE_OTHER -> "other"
                        else -> "unknown"
                    }

                    val phoneObj = JsonObject()
                    phoneObj.addProperty("number", number)
                    phoneObj.addProperty("type", typeStr)
                    phonesArray.add(phoneObj)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error getting phone numbers", e)
        }

        return phonesArray
    }

    private fun getEmails(context: Context, contactId: String): JsonArray {
        val emailsArray = JsonArray()

        try {
            val emailUri = ContactsContract.CommonDataKinds.Email.CONTENT_URI
            val cursor = context.contentResolver.query(
                emailUri,
                arrayOf(
                    ContactsContract.CommonDataKinds.Email.ADDRESS,
                    ContactsContract.CommonDataKinds.Email.TYPE
                ),
                "${ContactsContract.CommonDataKinds.Email.CONTACT_ID} = ?",
                arrayOf(contactId),
                null
            )

            cursor?.use {
                while (it.moveToNext()) {
                    val email = it.getString(0)
                    val type = it.getInt(1)
                    val typeStr = when (type) {
                        ContactsContract.CommonDataKinds.Email.TYPE_HOME -> "home"
                        ContactsContract.CommonDataKinds.Email.TYPE_WORK -> "work"
                        ContactsContract.CommonDataKinds.Email.TYPE_OTHER -> "other"
                        else -> "unknown"
                    }

                    val emailObj = JsonObject()
                    emailObj.addProperty("email", email)
                    emailObj.addProperty("type", typeStr)
                    emailsArray.add(emailObj)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error getting emails", e)
        }

        return emailsArray
    }
}

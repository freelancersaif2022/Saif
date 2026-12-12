package com.saif.sam.control

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.saif.sam.core.Translit

/** Looks up a contact by spoken name, tolerant of Bengali / Hindi script and nicknames. */
object ContactFinder {
    data class Contact(val name: String, val number: String)

    fun find(ctx: Context, spoken: String): Contact? {
        val digits = spoken.filter { it.isDigit() || it == '+' }
        if (digits.count { it.isDigit() } >= 5) return Contact(digits, digits)
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return null
        val all = mutableListOf<Contact>()
        ctx.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
            null, null, null
        )?.use { cur ->
            while (cur.moveToNext()) {
                val n = cur.getString(0) ?: continue
                val num = cur.getString(1) ?: continue
                all += Contact(n, num)
            }
        }
        if (all.isEmpty()) return null
        val q = spoken.trim()
        var best: Contact? = null; var bestScore = 0.0
        for (c in all) {
            var s = Translit.similarity(q, c.name)
            // first-name match ("call Rahul" -> "Rahul Sharma")
            c.name.split(' ').firstOrNull()?.let { s = maxOf(s, Translit.similarity(q, it) - 0.02) }
            if (s > bestScore) { bestScore = s; best = c }
        }
        return if (bestScore >= 0.7) best else null
    }
}

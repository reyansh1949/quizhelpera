package com.example.quizhelper

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Binder
import android.os.Bundle

class SharedLogProvider : ContentProvider() {
    override fun onCreate(): Boolean {
        val ctx = context ?: return false
        Logger.init(ctx)
        return true
    }

    private fun isAllowedPeer(): Boolean {
        val uidPackages = context?.packageManager
            ?.getPackagesForUid(Binder.getCallingUid())
            ?: return false
        return uidPackages.contains("com.example.captchahelper")
    }

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        if (!isAllowedPeer()) return null
        return when (method) {
            "get_logs" -> Bundle().apply {
                putString("logs", Logger.localText())
            }
            "clear_logs" -> Bundle().apply {
                Logger.clearLocal()
                putBoolean("cleared", true)
            }
            else -> null
        }
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
        selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?,
        selectionArgs: Array<out String>?): Int = 0
}

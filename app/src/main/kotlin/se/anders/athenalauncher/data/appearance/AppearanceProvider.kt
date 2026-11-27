package se.anders.athenalauncher.data.appearance

import android.content.ContentProvider
import android.content.ContentValues
import android.content.UriMatcher
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import se.anders.athenalauncher.AthenaApplication
import se.anders.athenalauncher.data.settings.Settings

/** FR-070: the only thing the launcher shares with other Athena apps, and how. */
object AppearanceBridge {
    const val AUTHORITY = "com.anderslarm.athenalauncher.appearance"
    const val PATH = "appearance"
    /** A getter, not a field: Uri.parse needs Android, and the constants above must stay usable in plain JVM tests. */
    val URI: Uri get() = Uri.parse("content://$AUTHORITY/$PATH")
    const val VERSION = 1

    const val COL_VERSION = "version"
    const val COL_THEME_MODE = "themeMode"
    const val COL_TYPEFACE = "typeface"
    const val COL_TEXT_SCALE = "textScalePercent"
    val COLUMNS = arrayOf(COL_VERSION, COL_THEME_MODE, COL_TYPEFACE, COL_TEXT_SCALE)
}

/** The one row, in [AppearanceBridge.COLUMNS] order. Only appearance values: nothing else may be added here without a spec change. */
fun appearanceRow(settings: Settings): Array<Any> = arrayOf(
    AppearanceBridge.VERSION,
    settings.themeMode.name,
    settings.typeface.name,
    settings.textScalePercent,
)

/**
 * Read-only view of the theme, typeface and text size for sibling apps signed with the same key (FR-070).
 * The manifest guards it with a signature-level read permission; writes are rejected outright.
 */
class AppearanceProvider : ContentProvider() {
    private val matcher = UriMatcher(UriMatcher.NO_MATCH).apply { addURI(AppearanceBridge.AUTHORITY, AppearanceBridge.PATH, 1) }

    override fun onCreate(): Boolean = true

    override fun query(uri: Uri, projection: Array<String>?, selection: String?, selectionArgs: Array<String>?, sortOrder: String?): Cursor {
        val cursor = MatrixCursor(AppearanceBridge.COLUMNS)
        if (matcher.match(uri) != 1) return cursor
        val app = context?.applicationContext as? AthenaApplication ?: return cursor
        val settings = runBlocking { app.container.settings.settings.first() }
        cursor.addRow(appearanceRow(settings))
        cursor.setNotificationUri(context!!.contentResolver, AppearanceBridge.URI)
        return cursor
    }

    override fun getType(uri: Uri): String? =
        if (matcher.match(uri) == 1) "vnd.android.cursor.item/vnd.${AppearanceBridge.AUTHORITY}" else null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException("read-only")
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<String>?): Int = throw UnsupportedOperationException("read-only")
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<String>?): Int = throw UnsupportedOperationException("read-only")
}

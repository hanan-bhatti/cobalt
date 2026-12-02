package com.hanan_bhatti.cobalt.backup

import android.app.Application
import android.content.Context
import android.content.ContentProvider
import android.content.ContentValues
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.os.CancellationSignal
import android.os.Bundle
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.DocumentsProvider
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28],application=Application::class)
class DocumentBackupStorageTest {
    private fun fixture(run: (Context, File, BackupTestDocumentsProvider, String) -> Unit) {
        val context=ApplicationProvider.getApplicationContext<Context>();val root=File(context.cacheDir,"document-test-${UUID.randomUUID()}").also {it.mkdirs()}
        val provider=BackupTestDocumentsProvider().apply {directory=root}
        val authority="com.hanan_bhatti.cobalt.backup.test"
        provider.attachInfo(context,ProviderInfo().apply {this.authority=authority;exported=true;grantUriPermissions=true;readPermission="android.permission.MANAGE_DOCUMENTS";writePermission=readPermission})
        // Robolectric's legacy resolver calls the old query overload, which DocumentsProvider rejects.
        // Adapt that dispatch to the modern overload Android's binder normally uses.
        val adapter=LegacyDocumentQueryAdapter(provider)
        adapter.attachInfo(context,ProviderInfo().apply {this.authority=authority;exported=true;grantUriPermissions=true})
        ShadowContentResolver.registerProviderInternal(authority,adapter)
        try { run(context,root,provider,"content://$authority/tree/root") } finally {root.deleteRecursively()}
    }
    @Test fun documentTreeCreatesReadsListsAndDeletesVerifiedObjects() = fixture { context,root,_,uri ->
            val storage=DocumentBackupStorage(context,uri)
            storage.write("objects/test.bin",byteArrayOf(1,2,3))
            assertArrayEquals(byteArrayOf(1,2,3),storage.read("objects/test.bin"));assertTrue(storage.exists("objects/test.bin"))
            assertEquals("test.bin",storage.list("objects").single().name)
            assertEquals(3L,storage.list("objects").single().bytes)
            assertTrue(runCatching {storage.write("objects/test.bin",byteArrayOf(4))}.isFailure)
            assertTrue(runCatching {storage.read("objects/test.bin",2)}.isFailure)
            storage.delete("objects/test.bin");assertFalse(storage.exists("objects/test.bin"));assertTrue(storage.list("objects").isEmpty())
            val old=File(root,"objects/.pending-abandoned").also {it.writeBytes(byteArrayOf(1));it.setLastModified(1000)}
            val fresh=File(root,"objects/.pending-active").also {it.writeBytes(byteArrayOf(2))}
            // A new storage instance sees staging left by a previous process.
            val reopened=DocumentBackupStorage(context,uri)
            reopened.cleanupPending("objects",System.currentTimeMillis()-48*60*60*1000L)
            assertFalse(old.exists());assertTrue(fresh.exists());assertTrue(reopened.list("objects").isEmpty())
    }
    @Test fun deniedFolderListingIsReportedInsteadOfLookingLikeAnEmptyBackup() = fixture { context,root,provider,uri ->
        val storage=DocumentBackupStorage(context,uri)
        storage.write("existing.bin",byteArrayOf(1,2,3))
        provider.childQueryFailure=SecurityException("The tree grant was revoked")
        val failure=runCatching {DocumentBackupStorage(context,uri).list("")}.exceptionOrNull()
        assertTrue(failure is SecurityException)
        assertEquals("Folder access was lost. Choose the save location again, then retry.",backupFailureMessage(org.robolectric.RuntimeEnvironment.getApplication(), failure!!))
        assertArrayEquals(byteArrayOf(1,2,3),File(root,"existing.bin").readBytes())
        assertEquals(listOf("existing.bin"),root.listFiles()!!.map {it.name})
    }
    @Test fun failedProviderQueryStopsReadingWithoutClaimingFilesAreMissing() = fixture { context,root,provider,uri ->
        val storage=DocumentBackupStorage(context,uri)
        storage.write("existing.bin",byteArrayOf(4,5,6))
        provider.childQueryFailure=java.io.IOException("Document provider unavailable")
        val failure=runCatching {DocumentBackupStorage(context,uri).exists("existing.bin")}.exceptionOrNull()
        assertTrue(failure is java.io.IOException)
        assertArrayEquals(byteArrayOf(4,5,6),File(root,"existing.bin").readBytes())
    }
    @Test fun disconnectedFolderCannotBeOpenedAsANewEmptyRepository() = fixture { context,root,_,uri ->
        root.deleteRecursively()
        val failure=runCatching {DocumentBackupStorage(context,uri).list("")}.exceptionOrNull()
        assertTrue(failure is BackupStorageException)
        assertEquals("access",(failure as BackupStorageException).code)
    }
    @Test fun fiveHundredFilesAreListedAndReadWithoutPerFileMetadataQueries() = fixture { context,root,provider,uri ->
        val objects=File(root,"objects").also {assertTrue(it.mkdir())}
        repeat(500) { index -> File(objects,"item-$index.bin").writeBytes(ByteArray(index % 31 + 1) {index.toByte()}) }
        val storage=DocumentBackupStorage(context,uri)
        val entries=storage.list("objects")
        assertEquals(500,entries.size)
        assertEquals(objects.listFiles()!!.sumOf {it.length()},entries.sumOf {it.bytes})
        assertTrue(entries.all {it.modified>0 && !it.directory})
        repeat(500) { index ->
            assertTrue(storage.exists("objects/item-$index.bin"))
            assertArrayEquals(ByteArray(index % 31 + 1) {index.toByte()},storage.read("objects/item-$index.bin"))
        }
        assertEquals(entries,storage.list("objects"))
        assertTrue("Metadata queries must stay bounded as the library grows: ${provider.documentQueries}",provider.documentQueries<=4)
        assertTrue("Directory listings must stay bounded: ${provider.childQueries}",provider.childQueries<=2)
    }
}
private class LegacyDocumentQueryAdapter(private val documents:DocumentsProvider):ContentProvider() {
    override fun onCreate()=true
    override fun query(uri:Uri,projection:Array<out String>?,selection:String?,selectionArgs:Array<out String>?,sortOrder:String?):Cursor? =
        documents.query(uri,projection,Bundle.EMPTY,null)
    override fun call(method:String,arg:String?,extras:Bundle?):Bundle? = documents.call(method,arg,extras)
    override fun getType(uri:Uri):String? = documents.getType(uri)
    override fun openFile(uri:Uri,mode:String):ParcelFileDescriptor? = documents.openFile(uri,mode)
    override fun insert(uri:Uri,values:ContentValues?):Uri? = throw UnsupportedOperationException()
    override fun delete(uri:Uri,selection:String?,selectionArgs:Array<out String>?):Int = throw UnsupportedOperationException()
    override fun update(uri:Uri,values:ContentValues?,selection:String?,selectionArgs:Array<out String>?):Int = throw UnsupportedOperationException()
}
class BackupTestDocumentsProvider:DocumentsProvider() {
    lateinit var directory:File
    var childQueryFailure:Exception?=null
    var documentQueries=0
    var childQueries=0
    override fun onCreate()=true
    private fun file(id:String)=if(id=="root")directory else File(directory,id.removePrefix("root/"))
    override fun isChildDocument(parentDocumentId:String,documentId:String):Boolean {
        val parent=file(parentDocumentId).canonicalPath
        val child=file(documentId).canonicalPath
        return child==parent || child.startsWith(parent+File.separator)
    }
    private fun rows(files:List<File>,projection:Array<out String>?):Cursor {
        val names=projection ?: arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE,DocumentsContract.Document.COLUMN_SIZE,DocumentsContract.Document.COLUMN_LAST_MODIFIED,DocumentsContract.Document.COLUMN_FLAGS)
        return MatrixCursor(names).apply {files.forEach {f->val id=if(f==directory)"root" else "root/"+f.relativeTo(directory).invariantSeparatorsPath
            val data: Map<String, Any?> = mapOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID to id,DocumentsContract.Document.COLUMN_DISPLAY_NAME to f.name,DocumentsContract.Document.COLUMN_MIME_TYPE to if(f.isDirectory)DocumentsContract.Document.MIME_TYPE_DIR else "application/octet-stream",DocumentsContract.Document.COLUMN_SIZE to f.length(),DocumentsContract.Document.COLUMN_LAST_MODIFIED to f.lastModified(),DocumentsContract.Document.COLUMN_FLAGS to (DocumentsContract.Document.FLAG_SUPPORTS_DELETE or DocumentsContract.Document.FLAG_SUPPORTS_WRITE or DocumentsContract.Document.FLAG_DIR_SUPPORTS_CREATE))
            addRow(names.map {data[it]}.toTypedArray())
        }}
    }
    override fun queryRoots(projection:Array<out String>?):Cursor=MatrixCursor(arrayOf(DocumentsContract.Root.COLUMN_ROOT_ID))
    override fun queryDocument(documentId:String,projection:Array<out String>?):Cursor {
        documentQueries++
        return rows(listOf(file(documentId)).filter {it.exists()},projection)
    }
    override fun queryChildDocuments(parentDocumentId:String,projection:Array<out String>?,sortOrder:String?):Cursor {
        childQueries++
        childQueryFailure?.let {throw it}
        return rows(file(parentDocumentId).listFiles().orEmpty().toList(),projection)
    }
    override fun openDocument(documentId:String,mode:String,signal:CancellationSignal?):ParcelFileDescriptor=ParcelFileDescriptor.open(file(documentId),ParcelFileDescriptor.parseMode(mode))
    override fun createDocument(parentDocumentId:String,mimeType:String,displayName:String):String {
        require('/' !in displayName);val target=File(file(parentDocumentId),displayName)
        check(if(mimeType==DocumentsContract.Document.MIME_TYPE_DIR)target.mkdir()else target.createNewFile());return "root/"+target.relativeTo(directory).invariantSeparatorsPath
    }
    override fun deleteDocument(documentId:String){check(file(documentId).delete())}
}

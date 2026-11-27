package com.example.backup

import com.example.R
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import okhttp3.Credentials
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.MediaType.Companion.toMediaType
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.concurrent.TimeUnit

internal fun InputStream.readLimited(limit: Int, sizeHint: Long = 0, progress: (Long) -> Unit = {}): ByteArray {
    require(limit >= 0)
    var initial: ByteArray? = null
    var extra = -1
    if (sizeHint in 1..limit.toLong()) {
        val data = ByteArray(sizeHint.toInt())
        var offset = 0
        while (offset < data.size) {
            val count = read(data, offset, data.size - offset)
            if (count < 0) return data.copyOf(offset)
            if (count == 0) continue
            offset += count; progress(offset.toLong())
        }
        extra = read()
        if (extra < 0) return data
        require(data.size < limit) { throw BackupFormatException(R.string.backup_storage_file_size_limit) }
        // Provider sizes and HTTP Content-Length are allocation hints, never integrity proofs.
        initial = data
    }
    val out = java.io.ByteArrayOutputStream(minOf(limit, 8192))
    if (initial != null) { out.write(initial); out.write(extra); progress(out.size().toLong()) }
    val buffer = ByteArray(minOf(limit.toLong() + 1, 65536).toInt())
    while (true) { val n = read(buffer); if (n < 0) break; if (n == 0) continue
        require(out.size().toLong() + n <= limit) { throw BackupFormatException(R.string.backup_storage_file_size_limit) }; out.write(buffer, 0, n); progress(out.size().toLong()) }
    return out.toByteArray()
}
internal fun safeBackupPath(path: String): List<String> {
    require(path.length <= 240 && !path.startsWith('/') && !path.endsWith('/') && path.isNotBlank())
    return path.split('/').also { require(it.all { part -> part.matches(Regex("[A-Za-z0-9_.-]+")) && part != "." && part != ".." }) }
}
data class BackupEntry(val name: String, val bytes: Long, val modified: Long = 0, val directory: Boolean = false)
/** Writes are immutable, read back by the repository before a checkpoint is published. */
interface BackupStorage {
    fun read(path: String, limit: Int = 2 * 1024 * 1024): ByteArray
    fun exists(path: String): Boolean
    fun write(path: String, data: ByteArray)
    fun list(path: String): List<BackupEntry>
    fun delete(path: String)
    /** Only abandoned local staging is eligible; providers without reliable ages keep it. */
    fun cleanupPending(path: String, cutoff: Long, maximum: Int = 64) {}
}
class FileBackupStorage(private val root: File) : BackupStorage {
    private fun file(path: String): File { safeBackupPath(path); return File(root, path).canonicalFile.also { require(it.path.startsWith(root.canonicalPath + File.separator)) } }
    override fun read(path: String, limit: Int): ByteArray {
        val target = file(path)
        if (!target.isFile) throw BackupStorageException("missing", R.string.backup_storage_a_backup_file_is_missing_try_an)
        return target.inputStream().use { it.readLimited(limit, target.length()) }
    }
    override fun exists(path: String) = file(path).isFile
    override fun write(path: String, data: ByteArray) {
        val target = file(path); check(target.parentFile!!.isDirectory || target.parentFile!!.mkdirs())
        if (target.exists()) throw BackupStorageException("exists", R.string.backup_storage_a_backup_file_already_exists_check_the)
        val temp = File(target.parentFile, ".pending-${java.util.UUID.randomUUID()}")
        try { FileOutputStream(temp).use { it.write(data); it.fd.sync() }; check(temp.renameTo(target)) }
        finally { temp.delete() }
    }
    override fun list(path: String): List<BackupEntry> {
        val directory = if(path.isEmpty())root else file(path)
        if (!directory.exists()) return emptyList()
        val files = directory.listFiles() ?: throw BackupStorageException("access", R.string.backup_storage_the_save_location_could_not_be_read)
        return files.filterNot { it.name.startsWith('.') }.map { BackupEntry(it.name, it.length(), it.lastModified(), it.isDirectory) }
    }
    override fun delete(path: String) { val f = file(path); if (f.exists()) check(f.delete()) }
    override fun cleanupPending(path: String, cutoff: Long, maximum: Int) {
        val directory = if (path.isEmpty()) root else file(path)
        directory.listFiles().orEmpty().filter {
            it.isFile && it.name.startsWith(".pending-") && it.lastModified() in 1..cutoff
        }.take(maximum.coerceIn(0, 256)).forEach { check(it.delete()) }
    }
}
class DocumentBackupStorage(private val context: Context, uri: String) : BackupStorage {
    private data class Document(val uri: Uri, val entry: BackupEntry)
    private val resolver = context.contentResolver
    private val projection = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID,
        DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE,
        DocumentsContract.Document.COLUMN_SIZE, DocumentsContract.Document.COLUMN_LAST_MODIFIED)
    private val tree = Uri.parse(uri)
    private val root = metadata(DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree)))
    private val directories = hashMapOf("" to root)
    private val listings = HashMap<Uri, MutableMap<String, Document>>()
    init {
        check(root.entry.directory) { throw BackupStateException(R.string.backup_storage_device_folder_unavailable) }
    }
    private fun entry(cursor: android.database.Cursor): BackupEntry {
        val name = cursor.getString(1) ?: throw BackupStorageException("access", R.string.backup_storage_a_backup_file_could_not_be_read)
        val mime = cursor.getString(2) ?: throw BackupStorageException("access", R.string.backup_storage_a_backup_file_could_not_be_read)
        return BackupEntry(name, if (cursor.isNull(3)) 0 else cursor.getLong(3),
            if (cursor.isNull(4)) 0 else cursor.getLong(4), mime == DocumentsContract.Document.MIME_TYPE_DIR)
    }
    private fun metadata(uri: Uri): Document = resolver.query(uri, projection, null, null, null)?.use { cursor ->
        if (!cursor.moveToFirst()) throw BackupStorageException("access", R.string.backup_storage_the_save_location_cannot_be_opened_choose)
        Document(uri, entry(cursor))
    } ?: throw BackupStorageException("access", R.string.backup_storage_the_save_location_cannot_be_opened_choose)
    private fun children(dir: Document): MutableMap<String, Document> {
        listings[dir.uri]?.let {return it}
        val result = LinkedHashMap<String, Document>()
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(dir.uri, DocumentsContract.getDocumentId(dir.uri))
        // One provider query supplies the complete listing. DocumentFile's individual metadata
        // getters each make another binder query, which stalls larger backups and cleanup.
        resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                val entry = entry(cursor)
                check(!result.containsKey(entry.name)) { throw BackupStateException(R.string.backup_storage_device_folder_duplicates) }
                require(result.size < 100000) { throw BackupFormatException(R.string.backup_storage_folder_file_limit) }
                val id = cursor.getString(0) ?: throw BackupStorageException("access", R.string.backup_storage_a_backup_file_could_not_be_read)
                result[entry.name] = Document(DocumentsContract.buildDocumentUriUsingTree(dir.uri, id), entry)
            }
        } ?: throw BackupStorageException("access", R.string.backup_storage_the_save_location_could_not_be_read)
        listings[dir.uri]=result
        return result
    }
    private fun createDocument(parent: Document, mimeType: String, name: String): Uri? =
        DocumentsContract.createDocument(resolver, parent.uri, mimeType, name)
    private fun directory(parts: List<String>, create: Boolean): Document? {
        var current = root; var prefix = ""
        for (part in parts) {
            prefix = if (prefix.isEmpty()) part else "$prefix/$part"
            val parent=current
            current = directories[prefix] ?: (children(current)[part] ?: if (create)
                createDocument(current, DocumentsContract.Document.MIME_TYPE_DIR, part)?.let(::metadata)?.also {
                    check(it.entry.name == part) { throw BackupStateException(R.string.backup_storage_device_folder_wrong_name) }
                    children(parent)[part] = it
                } else null)?.also { directories[prefix] = it } ?: return null
            check(current.entry.directory) { throw BackupStateException(R.string.backup_storage_device_folder_reselect) }
        }
        return current
    }
    private fun document(path: String): Document? { val parts = safeBackupPath(path); return directory(parts.dropLast(1), false)?.let { children(it)[parts.last()] } }
    override fun read(path: String, limit: Int): ByteArray {
        val doc = document(path) ?: throw BackupStorageException("missing", R.string.backup_storage_a_backup_file_is_missing_try_an)
        return (resolver.openInputStream(doc.uri) ?: throw BackupStateException(R.string.backup_storage_device_file_open_failed)).use { it.readLimited(limit, doc.entry.bytes) }
    }
    override fun exists(path: String) = document(path)?.entry?.directory == false
    override fun write(path: String, data: ByteArray) {
        val parts = safeBackupPath(path); val parent = directory(parts.dropLast(1), true) ?: throw BackupStateException(R.string.backup_storage_device_folder_create_failed)
        val inventory = children(parent)
        if (inventory[parts.last()] != null) throw BackupStorageException("exists", R.string.backup_storage_a_backup_file_already_exists_run_a)
        val pending = createDocument(parent, "application/octet-stream", ".pending-${java.util.UUID.randomUUID()}")
            ?: throw BackupStateException(R.string.backup_storage_device_folder_read_only)
        var promoted = false
        var final: Uri? = null
        fun writeFile(uri: Uri) {
            resolver.openFileDescriptor(uri, "wt")?.use { fd ->
                FileOutputStream(fd.fileDescriptor).use { output ->
                    output.write(data); output.flush()
                    try { output.fd.sync() } catch (_: java.io.SyncFailedException) {}
                }
            } ?: throw BackupStateException(R.string.backup_storage_device_file_write_failed)
        }
        try {
            writeFile(pending)
            val renamed = try { DocumentsContract.renameDocument(resolver, pending, parts.last()) }
                catch (_: UnsupportedOperationException) { null }
            val targetUri = if (renamed != null) {
                promoted = true
                renamed
            } else {
                // Some providers cannot rename. A torn fallback file is rejected by authentication on retry.
                createDocument(parent, "application/octet-stream", parts.last())
                    ?: throw BackupStateException(R.string.backup_storage_device_file_create_failed)
            }
            final = targetUri
            if (!promoted) writeFile(targetUri)
            val written = metadata(targetUri)
            check(written.entry.name == parts.last() && !written.entry.directory) { throw BackupStateException(R.string.backup_storage_device_file_wrong_name) }
            // Retain the updated inventory. Re-listing all files after every object makes a 500-item backup quadratic.
            require(inventory.size < 100000) { throw BackupFormatException(R.string.backup_storage_folder_file_limit) }
            inventory[parts.last()] = written
        } catch (failure: Throwable) { runCatching { final?.let { DocumentsContract.deleteDocument(resolver, it) } }; listings.remove(parent.uri); throw failure }
        finally { if (!promoted) runCatching { DocumentsContract.deleteDocument(resolver, pending) } }
    }
    override fun list(path: String): List<BackupEntry> = directory(if(path.isEmpty())emptyList() else safeBackupPath(path), false)?.let {
        children(it).values.map { document -> document.entry }.filterNot { entry -> entry.name.startsWith(".pending-") }
    } ?: emptyList()
    override fun delete(path: String) {
        val parts = safeBackupPath(path)
        val parent = directory(parts.dropLast(1), false) ?: return
        val inventory = children(parent)
        inventory[parts.last()]?.let { check(DocumentsContract.deleteDocument(resolver, it.uri)) { throw BackupStateException(R.string.backup_storage_device_old_file_delete_failed) } }
        inventory.remove(parts.last())
    }
    override fun cleanupPending(path: String, cutoff: Long, maximum: Int) {
        val parent = directory(if (path.isEmpty()) emptyList() else safeBackupPath(path), false) ?: return
        val inventory = children(parent)
        val abandoned = inventory.filter { (name, file) ->
            name.startsWith(".pending-") && !file.entry.directory && file.entry.modified in 1..cutoff
        }.keys.take(maximum.coerceIn(0, 256))
        for (name in abandoned) {
            check(DocumentsContract.deleteDocument(resolver, inventory.getValue(name).uri)) { throw BackupStateException(R.string.backup_storage_device_temp_file_delete_failed) }
            inventory.remove(name)
        }
    }
}
class WebDavBackupStorage(base: String, user: String, password: String, private val client: OkHttpClient = client(),
    private val transfer: (Long, Long, String) -> Unit = { _, _, _ -> },
    private val checkCancelled: () -> Unit = {},
    private val observeCall: (okhttp3.Call, Boolean) -> Unit = { _, _ -> }
) : BackupStorage {
    private val root = base.trimEnd('/').toHttpUrl().also {
        require(it.isHttps && it.username.isEmpty() && it.password.isEmpty() && it.query == null && it.fragment == null) { throw BackupFormatException(R.string.backup_storage_address_invalid) }
    }
    private val authentication = Credentials.basic(user, password, Charsets.UTF_8)
    private val knownDirectories = HashSet<String>()
    companion object {
        fun client(): OkHttpClient = sharedClient
        private val sharedClient: OkHttpClient by lazy {
            OkHttpClient.Builder().connectTimeout(20, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS).followRedirects(false).followSslRedirects(false)
            .addInterceptor { chain ->
                // Login Flow v2 uses this name for the account access grant.
                chain.proceed(chain.request().newBuilder()
                    .header("User-Agent", "Cobalt/${com.example.BuildConfig.VERSION_NAME} (Android)").build())
            }.build()
        }
    }
    private fun url(path: String) = if(path.isEmpty())root else root.newBuilder().apply { safeBackupPath(path).forEach(::addPathSegment) }.build()
    private fun request(method: String, path: String, data: ByteArray? = null) = Request.Builder().url(url(path))
        .header("Authorization", authentication).method(method, data?.toRequestBody("application/octet-stream".toMediaType())).build()
    private inline fun <T> execute(request: Request, block: (okhttp3.Response) -> T): T {
        checkCancelled()
        val call = client.newCall(request)
        observeCall(call, true)
        try { return call.execute().use(block) }
        finally { observeCall(call, false) }
    }
    private fun failure(code: Int, method: String = "request"): Nothing = throw BackupStorageException(
        when (code) { 404 -> "missing"; 412 -> "exists"; 507 -> "full"; 401, 403 -> "access";
            408, 429, 500, 502, 503, 504 -> "retry"; else -> "connection" },
        when (code) {
            401 -> R.string.backup_storage_cloud_sign_in_expired_connect_your_cloud
            403 -> R.string.backup_storage_cloud_access_was_denied_check_your_account
            404 -> R.string.backup_storage_a_cloud_backup_file_is_missing_check
            405, 501 -> R.string.backup_storage_the_provider_does_not_support_this_webdav
            408, 504 -> R.string.backup_storage_the_cloud_server_took_too_long_to
            409 -> R.string.backup_storage_the_cloud_folder_could_not_be_created
            412 -> R.string.backup_storage_a_cloud_file_changed_during_backup_retry
            429 -> R.string.backup_storage_the_cloud_provider_is_limiting_requests_wait
            500, 502, 503 -> R.string.backup_storage_the_cloud_provider_is_temporarily_unavailable_try
            507 -> R.string.backup_storage_cloud_storage_is_full_free_space_or
            in 300..399 -> R.string.backup_storage_the_cloud_address_redirects_elsewhere_enter_the
            else -> R.string.backup_storage_the_cloud_request_failed_check_your_provider
        },
        httpStatus = code, httpMethod = method
    )
    private fun ensureDirectory(directory: okhttp3.HttpUrl, createParents: Boolean = true) {
        val text = directory.toString()
        if (text in knownDirectories) return
        val code = execute(Request.Builder().url(directory).header("Authorization", authentication)
            .method("MKCOL", ByteArray(0).toRequestBody()).build()) { it.code }
        when (code) {
            201, 200, 204, 405 -> knownDirectories.add(text)
            409 -> {
                // Start at the chosen collection. API prefixes such as Nextcloud's
                // /remote.php are endpoints, not folders that may be created.
                // Only a missing-parent response justifies walking upwards.
                if (!createParents || directory.encodedPath == "/") failure(code, "MKCOL")
                val parent = directory.newBuilder().removePathSegment(directory.pathSegments.lastIndex).build()
                ensureDirectory(parent)
                ensureDirectory(directory, createParents = false)
            }
            else -> failure(code, "MKCOL")
        }
    }
    private fun ensure(path: String) {
        val parts = safeBackupPath(path)
        var prefix = root
        ensureDirectory(prefix)
        for (segment in parts.dropLast(1)) {
            prefix = prefix.newBuilder().addPathSegment(segment).build()
            ensureDirectory(prefix)
        }
    }
    override fun read(path: String, limit: Int): ByteArray {
        checkCancelled()
        transfer(0, 0, "Reading cloud files")
        return execute(request("GET", path)) {
            if (!it.isSuccessful) failure(it.code, "GET")
            knownDirectories.add(root.toString())
            val body = it.body ?: throw BackupStateException(R.string.backup_storage_cloud_file_empty)
            val size = body.contentLength().coerceAtLeast(0)
            transfer(0, size, "Downloading")
            body.byteStream().use { stream -> stream.readLimited(limit, size) { received ->
                checkCancelled()
                transfer(received, size, "Downloading")
            } }
        }
    }
    override fun exists(path: String): Boolean {
        checkCancelled()
        transfer(0, 0, "Checking cloud files")
        return execute(request("HEAD", path)) { if (it.code == 404) false else { if (!it.isSuccessful) failure(it.code, "HEAD"); true } }
    }
    override fun write(path: String, data: ByteArray) {
        checkCancelled()
        transfer(0, 0, "Preparing cloud folder")
        ensure(path)
        val body = object : okhttp3.RequestBody() {
            override fun contentType() = "application/octet-stream".toMediaType()
            override fun contentLength() = data.size.toLong()
            override fun writeTo(sink: okio.BufferedSink) {
                var offset = 0
                transfer(0, data.size.toLong(), "Uploading")
                while (offset < data.size) {
                    checkCancelled()
                    val count = minOf(256 * 1024, data.size - offset)
                    sink.write(data, offset, count)
                    offset += count
                    transfer(offset.toLong(), data.size.toLong(), "Uploading")
                }
                sink.flush()
                transfer(offset.toLong(), data.size.toLong(), "Waiting for server")
            }
        }
        val put = Request.Builder().url(url(path)).header("Authorization", authentication)
            .header("If-None-Match", "*").put(body).build()
        execute(put) { if (!it.isSuccessful) failure(it.code, "PUT") }
        checkCancelled()
        transfer(data.size.toLong(), data.size.toLong(), "Verifying cloud write")
    }
    override fun list(path: String): List<BackupEntry> {
        checkCancelled()
        transfer(0, 0, "Reading cloud folders")
        val query = Request.Builder().url(url(path)).header("Authorization", authentication).header("Depth", "1")
            .method("PROPFIND", "<?xml version=\"1.0\"?><d:propfind xmlns:d=\"DAV:\"><d:prop><d:resourcetype/><d:getcontentlength/><d:getlastmodified/></d:prop></d:propfind>".toRequestBody("application/xml".toMediaType())).build()
        return execute(query) { response ->
            if (response.code == 404) return emptyList()
            if (response.code != 207) failure(response.code, "PROPFIND")
            knownDirectories.add(url(path).toString())
            val body = response.body ?: throw BackupStateException(R.string.backup_storage_cloud_listing_empty)
            val length = body.contentLength().coerceAtLeast(0)
            transfer(0, length, "Downloading")
            val bytes = body.byteStream().use { stream -> stream.readLimited(32 * 1024 * 1024, length) { received ->
                checkCancelled(); transfer(received, length, "Downloading")
            } }
            require(!bytes.toString(Charsets.UTF_8).contains(Regex("<!DOCTYPE|<!ENTITY",RegexOption.IGNORE_CASE))) { throw BackupFormatException(R.string.backup_storage_xml_unsupported) }
            val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }.newPullParser()
            parser.setInput(bytes.inputStream(), "UTF-8")
            val result = ArrayList<BackupEntry>(); var href = ""; var size = 0L; var modified = 0L; var directory = false
            while (parser.eventType != XmlPullParser.END_DOCUMENT) {
                require(parser.eventType != XmlPullParser.DOCDECL) { throw BackupFormatException(R.string.backup_storage_response_unsupported) }
                if (parser.eventType == XmlPullParser.START_TAG) when (parser.name) {
                    "response" -> { href = ""; size = 0; modified = 0; directory = false }
                    "href" -> href = parser.nextText()
                    "getcontentlength" -> size = parser.nextText().toLongOrNull() ?: 0
                    "getlastmodified" -> modified = runCatching { java.time.ZonedDateTime.parse(parser.nextText(), java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() }.getOrDefault(0)
                    "collection" -> directory = true
                }
                if (parser.eventType == XmlPullParser.END_TAG && parser.name == "response") {
                    val resolved = url(path).resolve(href)
                    val parentPath = url(path).encodedPath.trimEnd('/') + "/"
                    if (resolved != null && resolved.isHttps && resolved.host == root.host && resolved.port==root.port && resolved.encodedPath.startsWith(parentPath)) {
                        val remainder = resolved.encodedPath.removePrefix(parentPath).trimEnd('/')
                        if (remainder.isNotEmpty() && '/' !in remainder) {
                            val name = Uri.decode(remainder)
                            if (name.matches(Regex("[A-Za-z0-9_.-]+")) && name != "." && name != "..") result.add(BackupEntry(name, size, modified, directory))
                        }
                    }
                    require(result.size <= 100000) { throw BackupFormatException(R.string.backup_storage_folder_file_limit) }
                }
                parser.next()
            }
            result.distinctBy { it.name }
        }
    }
    override fun delete(path: String) { execute(request("DELETE", path)) { if (!it.isSuccessful && it.code != 404) failure(it.code, "DELETE") } }
}

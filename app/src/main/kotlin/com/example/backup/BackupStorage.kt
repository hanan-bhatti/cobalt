package com.example.backup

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
        require(data.size < limit) { "This backup file exceeds the supported size." }
        // Provider sizes and HTTP Content-Length are allocation hints, never integrity proofs.
        initial = data
    }
    val out = java.io.ByteArrayOutputStream(minOf(limit, 8192))
    if (initial != null) { out.write(initial); out.write(extra); progress(out.size().toLong()) }
    val buffer = ByteArray(minOf(limit.toLong() + 1, 65536).toInt())
    while (true) { val n = read(buffer); if (n < 0) break; if (n == 0) continue
        require(out.size().toLong() + n <= limit) { "This backup file exceeds the supported size." }; out.write(buffer, 0, n); progress(out.size().toLong()) }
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
        if (!target.isFile) throw BackupStorageException("missing", "A backup file is missing. Try an older restore point or back up again to repair it.")
        return target.inputStream().use { it.readLimited(limit, target.length()) }
    }
    override fun exists(path: String) = file(path).isFile
    override fun write(path: String, data: ByteArray) {
        val target = file(path); check(target.parentFile!!.isDirectory || target.parentFile!!.mkdirs())
        if (target.exists()) throw BackupStorageException("exists", "A backup file already exists. Check the backup before retrying.")
        val temp = File(target.parentFile, ".pending-${java.util.UUID.randomUUID()}")
        try { FileOutputStream(temp).use { it.write(data); it.fd.sync() }; check(temp.renameTo(target)) }
        finally { temp.delete() }
    }
    override fun list(path: String): List<BackupEntry> {
        val directory = if(path.isEmpty())root else file(path)
        if (!directory.exists()) return emptyList()
        val files = directory.listFiles() ?: throw BackupStorageException("access", "The save location could not be read. Check folder access, then retry.")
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
        check(root.entry.directory) { "The save location cannot be opened. Choose the folder again, then retry." }
    }
    private fun entry(cursor: android.database.Cursor): BackupEntry {
        val name = cursor.getString(1) ?: throw BackupStorageException("access", "A backup file could not be read. Check folder access, then retry.")
        val mime = cursor.getString(2) ?: throw BackupStorageException("access", "A backup file could not be read. Check folder access, then retry.")
        return BackupEntry(name, if (cursor.isNull(3)) 0 else cursor.getLong(3),
            if (cursor.isNull(4)) 0 else cursor.getLong(4), mime == DocumentsContract.Document.MIME_TYPE_DIR)
    }
    private fun metadata(uri: Uri): Document = resolver.query(uri, projection, null, null, null)?.use { cursor ->
        if (!cursor.moveToFirst()) throw BackupStorageException("access", "The save location cannot be opened. Choose the folder again, then retry.")
        Document(uri, entry(cursor))
    } ?: throw BackupStorageException("access", "The save location cannot be opened. Choose the folder again, then retry.")
    private fun children(dir: Document): MutableMap<String, Document> {
        listings[dir.uri]?.let {return it}
        val result = LinkedHashMap<String, Document>()
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(dir.uri, DocumentsContract.getDocumentId(dir.uri))
        // One provider query supplies the complete listing. DocumentFile's individual metadata
        // getters each make another binder query, which stalls larger backups and cleanup.
        resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                val entry = entry(cursor)
                check(!result.containsKey(entry.name)) { "The folder contains duplicate backup files. Choose a separate folder." }
                require(result.size < 100000) { "This backup folder has too many files. Choose a new folder." }
                val id = cursor.getString(0) ?: throw BackupStorageException("access", "A backup file could not be read. Check folder access, then retry.")
                result[entry.name] = Document(DocumentsContract.buildDocumentUriUsingTree(dir.uri, id), entry)
            }
        } ?: throw BackupStorageException("access", "The save location could not be read. Check folder access, then retry.")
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
                    check(it.entry.name == part) { "The backup folder could not use its requested name. Choose a separate folder." }
                    children(parent)[part] = it
                } else null)?.also { directories[prefix] = it } ?: return null
            check(current.entry.directory) { "The backup folder cannot be opened. Choose it again." }
        }
        return current
    }
    private fun document(path: String): Document? { val parts = safeBackupPath(path); return directory(parts.dropLast(1), false)?.let { children(it)[parts.last()] } }
    override fun read(path: String, limit: Int): ByteArray {
        val doc = document(path) ?: throw BackupStorageException("missing", "A backup file is missing. Try an older restore point or back up again to repair it.")
        return (resolver.openInputStream(doc.uri) ?: error("The backup file could not be opened. Choose the folder again.")).use { it.readLimited(limit, doc.entry.bytes) }
    }
    override fun exists(path: String) = document(path)?.entry?.directory == false
    override fun write(path: String, data: ByteArray) {
        val parts = safeBackupPath(path); val parent = directory(parts.dropLast(1), true) ?: error("The backup folder could not be created.")
        val inventory = children(parent)
        if (inventory[parts.last()] != null) throw BackupStorageException("exists", "A backup file already exists. Run a backup check.")
        val pending = createDocument(parent, "application/octet-stream", ".pending-${java.util.UUID.randomUUID()}")
            ?: error("The backup folder is read-only. Choose another folder.")
        var promoted = false
        var final: Uri? = null
        fun writeFile(uri: Uri) {
            resolver.openFileDescriptor(uri, "wt")?.use { fd ->
                FileOutputStream(fd.fileDescriptor).use { output ->
                    output.write(data); output.flush()
                    try { output.fd.sync() } catch (_: java.io.SyncFailedException) {}
                }
            } ?: error("The backup file could not be written. Check folder access.")
        }
        try {
            writeFile(pending)
            val renamed = try { DocumentsContract.renameDocument(resolver, pending, parts.last()) }
                catch (_: UnsupportedOperationException) { null }
            if (renamed != null) { promoted = true; final = renamed } else {
                // Some providers cannot rename. A torn fallback file is rejected by authentication on retry.
                final = createDocument(parent, "application/octet-stream", parts.last()) ?: error("The backup file could not be created.")
                writeFile(final!!)
            }
            val written = metadata(final!!)
            check(written.entry.name == parts.last() && !written.entry.directory) { "A backup file could not use its requested name. Check for duplicate files, then retry." }
            // Retain the updated inventory. Re-listing all files after every object makes a 500-item backup quadratic.
            require(inventory.size < 100000) { "This backup folder has too many files. Choose a new folder." }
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
        inventory[parts.last()]?.let { check(DocumentsContract.deleteDocument(resolver, it.uri)) { "An old backup file could not be removed. Check folder access." } }
        inventory.remove(parts.last())
    }
    override fun cleanupPending(path: String, cutoff: Long, maximum: Int) {
        val parent = directory(if (path.isEmpty()) emptyList() else safeBackupPath(path), false) ?: return
        val inventory = children(parent)
        val abandoned = inventory.filter { (name, file) ->
            name.startsWith(".pending-") && !file.entry.directory && file.entry.modified in 1..cutoff
        }.keys.take(maximum.coerceIn(0, 256))
        for (name in abandoned) {
            check(DocumentsContract.deleteDocument(resolver, inventory.getValue(name).uri)) { "Temporary backup files could not be removed. Check folder access." }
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
        require(it.isHttps && it.username.isEmpty() && it.password.isEmpty() && it.query == null && it.fragment == null) { "Use an HTTPS folder address without a password or query in the address." }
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
            401 -> "Cloud sign-in expired. Connect your cloud folder again."
            403 -> "Cloud access was denied. Check your account and folder permissions."
            404 -> "A cloud backup file is missing. Check the folder address and run a backup check."
            405, 501 -> "The provider does not support this WebDAV operation. Check that this is a WebDAV folder address."
            408, 504 -> "The cloud server took too long to respond. Retry when the server is available."
            409 -> "The cloud folder could not be created. Check the folder address and parent-folder permissions."
            412 -> "A cloud file changed during backup. Retry to check the existing copy."
            429 -> "The cloud provider is limiting requests. Wait a few minutes, then retry."
            500, 502, 503 -> "The cloud provider is temporarily unavailable. Try again later."
            507 -> "Cloud storage is full. Free space or choose another folder."
            in 300..399 -> "The cloud address redirects elsewhere. Enter the final HTTPS folder address."
            else -> "The cloud request failed. Check your provider and try again."
        } + " (HTTP $code · $method)"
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
            val body = it.body ?: error("The cloud file is empty. Run a backup check.")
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
            val body = response.body ?: error("The cloud folder listing is empty. Try again.")
            val length = body.contentLength().coerceAtLeast(0)
            transfer(0, length, "Downloading")
            val bytes = body.byteStream().use { stream -> stream.readLimited(32 * 1024 * 1024, length) { received ->
                checkCancelled(); transfer(received, length, "Downloading")
            } }
            require(!bytes.toString(Charsets.UTF_8).contains(Regex("<!DOCTYPE|<!ENTITY",RegexOption.IGNORE_CASE))) {"The cloud folder returned an unsupported XML response."}
            val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }.newPullParser()
            parser.setInput(bytes.inputStream(), "UTF-8")
            val result = ArrayList<BackupEntry>(); var href = ""; var size = 0L; var modified = 0L; var directory = false
            while (parser.eventType != XmlPullParser.END_DOCUMENT) {
                require(parser.eventType != XmlPullParser.DOCDECL) { "The cloud folder returned an unsupported response." }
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
                    require(result.size <= 100000) { "This backup folder has too many files. Choose a new folder." }
                }
                parser.next()
            }
            result.distinctBy { it.name }
        }
    }
    override fun delete(path: String) { execute(request("DELETE", path)) { if (!it.isSuccessful && it.code != 404) failure(it.code, "DELETE") } }
}

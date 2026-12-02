package com.hanan_bhatti.cobalt.backup

import android.app.Application
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.MockResponse
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[28],application=Application::class)
class WebDavBackupStorageTest {
    private fun fixture(path: String = "/backup", run:(MockWebServer,WebDavBackupStorage)->Unit) {
        val certificate=HeldCertificate.Builder().addSubjectAlternativeName("localhost").build()
        val serverCertificates=HandshakeCertificates.Builder().heldCertificate(certificate).build()
        val clientCertificates=HandshakeCertificates.Builder().addTrustedCertificate(certificate.certificate).build()
        MockWebServer().use {server->server.useHttps(serverCertificates.sslSocketFactory(),false);server.start()
            val client=WebDavBackupStorage.client().newBuilder().sslSocketFactory(clientCertificates.sslSocketFactory(),clientCertificates.trustManager).build()
            run(server,WebDavBackupStorage(server.url(path).toString(),"user","app-password",client))
        }
    }
    @Test fun immutableWriteCreatesDirectoriesAndUsesConditionalPut()=fixture {server,storage->
        server.enqueue(MockResponse().setResponseCode(201));server.enqueue(MockResponse().setResponseCode(201));server.enqueue(MockResponse().setResponseCode(201))
        storage.write("objects/object.bin",byteArrayOf(1,2))
        assertEquals("MKCOL",server.takeRequest().method);assertEquals("MKCOL",server.takeRequest().method)
        val put=server.takeRequest();assertEquals("PUT",put.method);assertEquals("*",put.getHeader("If-None-Match"));assertEquals("/backup/objects/object.bin",put.path)
    }
    @Test fun nextcloudCollectionDoesNotAttemptToCreateItsApiEndpoints() = fixture("/remote.php/dav/files/user/cobalt") { server, storage ->
        repeat(3) { server.enqueue(MockResponse().setResponseCode(201)) }
        storage.write("objects/object.bin", byteArrayOf(1, 2))
        assertEquals("/remote.php/dav/files/user/cobalt", server.takeRequest().path)
        assertEquals("/remote.php/dav/files/user/cobalt/objects", server.takeRequest().path)
        val put = server.takeRequest()
        assertEquals("PUT", put.method)
        assertEquals("/remote.php/dav/files/user/cobalt/objects/object.bin", put.path)
        assertEquals(3, server.requestCount)
    }
    @Test fun missingNestedParentsAreCreatedOnlyAfterConflictAndThenRetried() = fixture("/dav/new/nested") { server, storage ->
        listOf(409, 409, 405, 201, 201, 201, 201).forEach { server.enqueue(MockResponse().setResponseCode(it)) }
        storage.write("objects/object.bin", byteArrayOf(1, 2))
        val requests = List(7) { server.takeRequest() }
        assertEquals(listOf("/dav/new/nested", "/dav/new", "/dav", "/dav/new", "/dav/new/nested",
            "/dav/new/nested/objects", "/dav/new/nested/objects/object.bin"), requests.map { it.path })
        assertEquals("PUT", requests.last().method)
        assertEquals("*", requests.last().getHeader("If-None-Match"))
    }
    @Test fun redirectsDoNotSendCredentialsToAnotherServer()=fixture {server,storage->
        server.enqueue(MockResponse().setResponseCode(302).addHeader("Location","https://example.com/secrets"))
        assertTrue(runCatching {storage.read("file.bin")}.isFailure);assertEquals(1,server.requestCount)
    }
    @Test fun nextcloudLoginAndCloudRequestsIdentifyCobalt() = fixture { server, storage ->
        server.enqueue(MockResponse().setResponseCode(404))
        assertFalse(storage.exists("file.bin"))
        val request = server.takeRequest()
        assertTrue(request.getHeader("User-Agent").orEmpty().startsWith("Cobalt/"))
        assertFalse(request.getHeader("User-Agent").orEmpty().contains("okhttp", ignoreCase = true))
    }
    @Test fun failedTransferDoesNotPretendThatAFileExists()=fixture {server,storage->
        server.enqueue(MockResponse().setResponseCode(404));assertFalse(storage.exists("file.bin"))
        server.enqueue(MockResponse().setResponseCode(507));assertTrue(runCatching {storage.read("file.bin")}.isFailure)
    }
    @Test fun propfindListsOnlyImmediateSameOriginFilesAndRejectsEntities()=fixture {server,storage->
        server.enqueue(MockResponse().setResponseCode(207).setBody("""<d:multistatus xmlns:d="DAV:"><d:response><d:href>/backup/objects/one.bin</d:href><d:propstat><d:prop><d:getcontentlength>10</d:getcontentlength></d:prop></d:propstat></d:response><d:response><d:href>/backup/objects/nested/two.bin</d:href></d:response><d:response><d:href>https://elsewhere.invalid/backup/objects/secret.bin</d:href></d:response></d:multistatus>"""))
        val result=storage.list("objects");assertEquals(listOf(BackupEntry("one.bin",10)),result)
        server.enqueue(MockResponse().setResponseCode(207).setBody("""<!DOCTYPE x [<!ENTITY secret SYSTEM "file:///etc/passwd">]><x>&secret;</x>"""))
        assertTrue(runCatching {storage.list("objects")}.isFailure)
    }
}

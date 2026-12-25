
package org.openrefine.wikibase.updates;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;
import static org.testng.Assert.expectThrows;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.fasterxml.jackson.core.JsonParseException;
import mockwebserver3.MockResponse;
import mockwebserver3.MockWebServer;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;
import org.wikidata.wdtk.datamodel.helpers.Datamodel;
import org.wikidata.wdtk.wikibaseapi.BasicApiConnection;
import org.wikidata.wdtk.wikibaseapi.WikibaseDataEditor;
import org.wikidata.wdtk.wikibaseapi.WikibaseDataFetcher;
import org.wikidata.wdtk.wikibaseapi.apierrors.MediaWikiApiErrorException;

import org.openrefine.wikibase.editing.EditBatchProcessor;
import org.openrefine.wikibase.editing.MediaFileUtils;
import org.openrefine.wikibase.editing.NewEntityLibrary;
import org.openrefine.wikibase.testing.TestingData;

public class NewFileUploadTest {

    private static final String TOKEN = "{\"query\":{\"tokens\":{\"csrftoken\":\"token\"}}}";
    private static final String MISSING = "{\"query\":{\"pages\":{\"-1\":{\"ns\":6,\"title\":\"File:Foo.png\",\"missing\":\"\"}}}}";
    private static final String SUMMARY = "Upload ([[:toollabs:editgroups-commons/b/OR/123456789ab|details]])";

    private static final String PAGE = "{\"query\":{\"pages\":{\"42\":{\"pageid\":42,\"ns\":6,\"title\":\"File:Foo.png\"}}}}";
    private static final String SUCCESS = "{\"upload\":{\"result\":\"Success\",\"filename\":\"Foo.png\",\"pageid\":42}}";
    private static final String STASHED = """
            {"upload":{"result":"Success","filekey":"fresh.png",
            "imageinfo":{"sha1":"a9993e364706816aba3e25717850c26c9cd0d89d"}}}
            """;
    private static final String FOUND = """
            {"query":{"userinfo":{"id":7},"pages":{"42":{"pageid":42,"ns":6,"title":"File:Foo.png",
            "imagerepository":"local","imageinfo":[{"userid":7,"comment":"%s",
            "sha1":"a9993e364706816aba3e25717850c26c9cd0d89d"}]}}}}
            """.formatted(SUMMARY);

    private Path source;
    private MockWebServer server;
    private WikibaseDataEditor editor;
    private MediaFileUtils files;
    private MediaInfoEdit edit;

    @BeforeMethod
    public void setUp() throws IOException {
        server = new MockWebServer();
        server.start();
        editor = mock(WikibaseDataEditor.class);
        files = new MediaFileUtils(new BasicApiConnection(server.url("/api.php").toString()));
        files.setMaxLagWaitTime(0);
        edit = makeEdit(server.url("/image.png").toString());
    }

    private MediaInfoEdit makeEdit(String path) {
        return new MediaInfoEditBuilder(TestingData.makeNewMediaInfoIdValue(1234L, "new file"))
                .addFileName("Foo.png")
                .addFilePath(path)
                .addLabel(Datamodel.makeMonolingualTextValue("Example", "en"), false)
                .addWikitext("{{wikitext}}")
                .addContributingRowId(123)
                .build();
    }

    private void localFile(boolean chunked) throws IOException {
        source = Files.writeString(Files.createTempFile("upload", ".png"), "abc");
        edit = spy(makeEdit(source.toString()));
        when(edit.shouldUploadInChunks()).thenReturn(chunked);
    }

    @AfterMethod
    public void tearDown() throws IOException {
        server.close();
        if (source != null) {
            Files.deleteIfExists(source);
            source = null;
        }
    }

    private void respond(String body) {
        server.enqueue(new MockResponse.Builder().body(body).build());
    }

    private void html(int status) {
        server.enqueue(new MockResponse.Builder().code(status).body("<html>Gateway error</html>").build());
    }

    private String upload() throws Exception {
        return edit.uploadNewFile(editor, files, SUMMARY, List.of(), 0, 0).getId();
    }

    private String request() throws InterruptedException {
        return server.takeRequest().getBody().utf8();
    }

    private void assertConfirmed(int requests) throws Exception {
        respond("{}"); // purge
        assertEquals(upload(), "M42");
        assertEquals(server.getRequestCount(), requests);
        verify(editor).editEntityDocument(any(), eq(false), eq(SUMMARY), eq(List.of()));
    }

    @DataProvider
    public Object[][] htmlStatuses() {
        return new Object[][] { { 502 }, { 200 } };
    }

    @Test(dataProvider = "htmlStatuses", timeOut = 15000)
    public void missingAfterHtmlIsUncertain(int status) throws Exception {
        respond(TOKEN);
        respond(STASHED);
        html(status);
        respond(MISSING);
        respond(MISSING);
        respond(MISSING);

        IOException error = expectThrows(IOException.class, this::upload);
        assertTrue(error.getMessage().contains("before retrying"), error.toString());
        assertTrue(error.getCause() instanceof JsonParseException);
        assertEquals(server.getRequestCount(), 6);
        assertTrue(request().contains("meta=tokens"));
        assertTrue(request().contains("stash=1"));
        assertTrue(request().contains("action=upload"));
        for (int i = 0; i < 3; i++) {
            assertTrue(request().contains("prop=imageinfo"));
        }
        verifyNoInteractions(editor);
    }

    @Test(timeOut = 15000)
    public void confirmedUrlUploadResumesMetadata() throws Exception {
        respond(TOKEN);
        respond(STASHED);
        html(502);
        respond(MISSING);
        respond(FOUND);

        assertConfirmed(6);
        assertTrue(request().contains("meta=tokens"));
        String upload = request();
        assertTrue(upload.contains("action=upload") && upload.contains("url="));
        assertTrue(upload.contains("stash=1"));
        assertFalse(upload.contains("ignorewarnings"));
        String publish = request();
        assertTrue(publish.contains("filekey=fresh.png"));
        assertFalse(publish.contains("url=") || publish.contains("ignorewarnings"));
        assertTrue(request().contains("prop=imageinfo"));
        assertTrue(request().contains("prop=imageinfo"));
        assertTrue(request().contains("pageids=42"));
    }

    @Test(timeOut = 15000)
    public void confirmedLocalUploadChecksContents() throws Exception {
        localFile(false);
        respond(TOKEN);
        respond(STASHED);
        html(200);
        respond(FOUND);

        assertConfirmed(5);
        assertTrue(request().contains("meta=tokens"));
        assertTrue(request().contains("name=\"file\""));
        assertTrue(request().contains("filekey=fresh.png"));
        String query = request();
        assertTrue(query.contains("sha1") && query.contains("iiend="));
        assertTrue(request().contains("action=purge"));
    }

    @DataProvider
    public Object[][] conflicts() {
        return new Object[][] {
                { FOUND.replace("\"userid\":7", "\"userid\":8") },
                { FOUND.replace(SUMMARY, "another edit") },
                { FOUND.replace("a9993e36", "00000000") },
                { FOUND.replace("local", "shared") },
                { FOUND.replace("Foo.png", "Unrelated.png") },
                { PAGE }, { "{}" }
        };
    }

    @Test(dataProvider = "conflicts", timeOut = 15000)
    public void conflictingOrIncompleteLookupStops(String body) throws Exception {
        localFile(false);
        respond(TOKEN);
        respond(STASHED);
        html(502);
        respond(body);

        IOException error = expectThrows(IOException.class, this::upload);
        assertTrue(error.getMessage().contains("Foo.png"));
        assertTrue(error.getCause() instanceof JsonParseException);
        assertEquals(server.getRequestCount(), 4);
        verifyNoInteractions(editor);
    }

    @Test(timeOut = 15000)
    public void lookupFailurePreservesBothCauses() throws Exception {
        respond(TOKEN);
        respond(STASHED);
        html(502);
        respond("{\"error\":{\"code\":\"readapidenied\",\"info\":\"No access\"}}");

        IOException error = expectThrows(IOException.class, this::upload);
        assertTrue(error.getCause() instanceof JsonParseException);
        assertTrue(error.getSuppressed()[0] instanceof MediaWikiApiErrorException);
        assertEquals(server.getRequestCount(), 4);
        verifyNoInteractions(editor);
    }

    @DataProvider
    public Object[][] sources() {
        return new Object[][] { { "local" }, { "url" }, { "chunk" } };
    }

    @Test(dataProvider = "sources", timeOut = 15000)
    public void restartOnlyAnUnpublishedStash(String kind) throws Exception {
        if (!kind.equals("url")) {
            localFile(kind.equals("chunk"));
        }
        respond(TOKEN);
        html(502);
        respond(MISSING);
        respond(STASHED);
        respond(SUCCESS);
        respond(PAGE);

        assertConfirmed(7);
        assertTrue(request().contains("meta=tokens"));
        String stash = kind.equals("url") ? "stash=1" : "name=\"stash\"";
        String first = request();
        assertTrue(first.contains(stash));
        assertFalse(first.contains("ignorewarnings"));
        assertTrue(request().contains("prop=imageinfo"));
        String restarted = request();
        assertTrue(restarted.contains(stash));
        assertFalse(restarted.contains("filekey"));
        String publish = request();
        assertTrue(publish.contains("filekey=fresh.png"));
        assertTrue(publish.contains("comment=") && publish.contains("text="));
        assertFalse(publish.contains("stash=") || publish.contains("url="));
        assertFalse(publish.contains("ignorewarnings"));
        assertTrue(request().contains("titles="));
        assertTrue(request().contains("action=purge"));
    }

    @Test(timeOut = 15000)
    public void failureCommittingChunksMustNotRestartStash() throws Exception {
        localFile(true);
        respond(TOKEN);
        respond("{\"upload\":{\"result\":\"Success\",\"filekey\":\"first.png\"}}");
        html(502);
        respond(MISSING);
        respond(MISSING);
        respond(MISSING);

        expectThrows(IOException.class, this::upload);
        assertEquals(server.getRequestCount(), 6);
        verifyNoInteractions(editor);
    }

    @Test(timeOut = 15000)
    public void secondStashFailureStops() throws Exception {
        localFile(true);
        respond(TOKEN);
        html(502);
        respond(MISSING);
        html(502);
        respond(MISSING);

        expectThrows(IOException.class, this::upload);
        assertEquals(server.getRequestCount(), 5);
        verifyNoInteractions(editor);
    }

    @Test(timeOut = 15000)
    public void tokenFailureIsNotAnUploadFailure() throws Exception {
        html(502);
        expectThrows(JsonParseException.class, this::upload);
        assertEquals(server.getRequestCount(), 1);
    }

    @Test(timeOut = 15000)
    public void rejectionRetriesStayBounded() throws Exception {
        respond(TOKEN);
        respond(STASHED);
        respond("{\"error\":{\"code\":\"badtoken\",\"info\":\"Bad token\"}}");
        respond(TOKEN);
        respond("{\"error\":{\"code\":\"maxlag\",\"info\":\"Lag\",\"lag\":6}}");
        html(502);
        respond(MISSING);
        respond(MISSING);
        respond(MISSING);

        expectThrows(IOException.class, this::upload);
        assertEquals(server.getRequestCount(), 9);
        assertTrue(request().contains("meta=tokens"));
        assertTrue(request().contains("stash=1"));
        assertTrue(request().contains("action=upload"));
        assertTrue(request().contains("meta=tokens"));
        assertTrue(request().contains("action=upload"));
        assertTrue(request().contains("action=upload"));
        verifyNoInteractions(editor);
    }

    @DataProvider
    public Object[][] rejectedUploads() {
        return new Object[][] {
                { "{\"error\":{\"code\":\"permissiondenied\",\"info\":\"Denied\"}}", "permissiondenied" },
                { "{\"upload\":{\"result\":\"Warning\",\"warnings\":{\"exists\":\"Foo.png\"},\"filekey\":\"key\"}}", "Warning" }
        };
    }

    @Test(dataProvider = "rejectedUploads", timeOut = 15000)
    public void noRecoveryForRejection(String body, String code) throws Exception {
        respond(TOKEN);
        respond(body);
        assertEquals(expectThrows(MediaWikiApiErrorException.class, this::upload).getErrorCode(), code);
        assertEquals(server.getRequestCount(), 2);
        verifyNoInteractions(editor);
    }

    @Test(dataProvider = "rejectedUploads", timeOut = 15000)
    public void rejectionAtPublicationDoesNotOverrideWarnings(String body, String code) throws Exception {
        respond(TOKEN);
        respond(STASHED);
        respond(body);
        assertEquals(expectThrows(MediaWikiApiErrorException.class, this::upload).getErrorCode(), code);
        assertEquals(server.getRequestCount(), 3);
        assertTrue(request().contains("meta=tokens"));
        assertTrue(request().contains("stash=1"));
        String publish = request();
        assertTrue(publish.contains("filekey=fresh.png"));
        assertFalse(publish.contains("ignorewarnings"));
        verifyNoInteractions(editor);
    }

    @Test(timeOut = 15000)
    public void incompleteTransferCannotPublish() throws Exception {
        respond(TOKEN);
        respond("{\"upload\":{\"result\":\"Continue\",\"filekey\":\"partial.png\"}}");

        IOException error = expectThrows(IOException.class, this::upload);
        assertTrue(error.getMessage().contains("before retrying"));
        assertEquals(server.getRequestCount(), 2);
        verifyNoInteractions(editor);
    }

    @Test(timeOut = 15000)
    public void fileKeyAloneCannotConfirmPublication() throws Exception {
        respond(TOKEN);
        respond(STASHED);
        respond(STASHED);
        respond(FOUND);

        assertConfirmed(5);
        assertTrue(request().contains("meta=tokens"));
        assertTrue(request().contains("stash=1"));
        assertTrue(request().contains("filekey=fresh.png"));
        assertTrue(request().contains("prop=imageinfo"));
        assertTrue(request().contains("pageids=42"));
    }

    @Test(timeOut = 15000)
    public void existingPageAfterTransferErrorCannotBelongToOurStash() throws Exception {
        respond(TOKEN);
        html(200);
        respond(FOUND);

        IOException error = expectThrows(IOException.class, this::upload);
        assertTrue(error.getCause() instanceof JsonParseException);
        assertEquals(server.getRequestCount(), 3);
        verifyNoInteractions(editor);
    }

    @Test(timeOut = 15000)
    public void noRecoveryForReplacement() throws Exception {
        respond(TOKEN);
        html(502);
        expectThrows(JsonParseException.class, () -> files.uploadRemoteFile(server.url("/image.png").url(),
                "Foo.png", "wikitext", SUMMARY, List.of(), true));
        assertEquals(server.getRequestCount(), 2);
    }

    @Test(timeOut = 15000)
    public void incompleteLastChunkCannotPublish() throws Exception {
        localFile(true);
        respond(TOKEN);
        respond("{\"upload\":{\"result\":\"Continue\",\"offset\":1,\"filekey\":\"partial.png\"}}");

        IOException error = expectThrows(IOException.class, this::upload);
        assertTrue(error.getMessage().contains("before retrying"));
        assertEquals(server.getRequestCount(), 2);
        verifyNoInteractions(editor);
    }

    @DataProvider
    public Object[][] lookupFailures() {
        return new Object[][] {
                { "<html>Gateway error</html>", JsonParseException.class },
                { "{\"error\":{\"code\":\"readapidenied\",\"info\":\"No access\"}}", MediaWikiApiErrorException.class }
        };
    }

    @Test(dataProvider = "lookupFailures", timeOut = 15000)
    public void failedPageCheckAfterSuccessDoesNotSuggestAnotherUpload(String body, Class<?> failure) throws Exception {
        respond(TOKEN);
        respond(STASHED);
        respond(SUCCESS);
        respond(body);

        IOException error = expectThrows(IOException.class, this::upload);
        assertTrue(error.getMessage().contains("Upload succeeded"), error.toString());
        assertTrue(error.getMessage().contains("Foo.png"));
        assertTrue(error.getMessage().contains("before retrying"));
        assertTrue(failure.isInstance(error.getCause()));
        assertEquals(server.getRequestCount(), 4);
        verifyNoInteractions(editor);
    }

    @Test(timeOut = 15000)
    public void successfulUploadDoesNotWaitForeverForPage() throws Exception {
        respond(TOKEN);
        respond(STASHED);
        respond(SUCCESS);
        for (int i = 0; i < 10; i++) {
            respond(MISSING);
        }
        IOException error = expectThrows(IOException.class, this::upload);
        assertTrue(error.getMessage().contains("before retrying"));
        assertEquals(server.getRequestCount(), 13);
        verifyNoInteractions(editor);
    }

    @Test(timeOut = 15000)
    public void missingStashChecksumCannotConfirmUrl() throws Exception {
        respond(TOKEN);
        respond("{\"upload\":{\"result\":\"Success\",\"filekey\":\"first.png\"}}");
        html(502);
        respond(FOUND);

        expectThrows(IOException.class, this::upload);
        assertEquals(server.getRequestCount(), 4);
        verifyNoInteractions(editor);
    }

    @Test(timeOut = 15000)
    public void interruptionDuringRecoveryStopsBeforeRestart() throws Exception {
        localFile(true);
        respond(TOKEN);
        html(502);
        respond(MISSING);
        files = spy(files);
        doAnswer(invocation -> {
            Object result = invocation.callRealMethod();
            Thread.currentThread().interrupt();
            return result;
        }).when(files).findNewUpload(any(), any(), any());

        expectThrows(InterruptedException.class, this::upload);
        assertEquals(server.getRequestCount(), 3);
        verifyNoInteractions(editor);
    }

    @Test(timeOut = 15000)
    public void metadataTagFailureDoesNotReplayUpload() throws Exception {
        respond(TOKEN);
        respond(STASHED);
        html(502);
        respond(FOUND);
        when(editor.editEntityDocument(any(), eq(false), eq(SUMMARY), eq(List.of("tag"))))
                .thenThrow(new MediaWikiApiErrorException("badtags", "Unknown tag"));
        EditBatchProcessor processor = new EditBatchProcessor(mock(WikibaseDataFetcher.class), editor, files.getApiConnection(),
                List.of(edit), new NewEntityLibrary(), SUMMARY, 5, List.of("tag", "fallback"), 10, 0);

        EditBatchProcessor.EditResult result = processor.performEdit();
        assertEquals(result.getErrorCode(), "metadata-badtags");
        assertEquals(server.getRequestCount(), 4);
        assertEquals(processor.remainingEdits(), 0);
        verify(editor).editEntityDocument(any(), eq(false), eq(SUMMARY), eq(List.of("tag")));
    }

    @Test(timeOut = 15000)
    public void rejectionsDoNotRenewTheStashRestartBudget() throws Exception {
        localFile(true);
        respond(TOKEN);
        respond("{\"error\":{\"code\":\"badtoken\",\"info\":\"Bad token\"}}");
        respond(TOKEN);
        html(502);
        respond(MISSING);
        respond("{\"error\":{\"code\":\"maxlag\",\"info\":\"Lag\",\"lag\":6}}");
        html(502);
        respond(MISSING);

        IOException failure = expectThrows(IOException.class, this::upload);
        assertEquals(failure.getSuppressed().length, 1);
        assertEquals(server.getRequestCount(), 8);
        verifyNoInteractions(editor);
    }

    @Test(timeOut = 15000)
    public void uncertainUploadIsReportedOnItsRow() throws Exception {
        respond(TOKEN);
        respond(STASHED);
        html(502);
        respond(PAGE);
        EditBatchProcessor processor = new EditBatchProcessor(mock(WikibaseDataFetcher.class), editor, files.getApiConnection(),
                List.of(edit), new NewEntityLibrary(), SUMMARY, 5, List.of(), 10, 0);

        EditBatchProcessor.EditResult result = processor.performEdit();
        assertEquals(result.getErrorCode(), "network-error");
        assertTrue(result.getErrorMessage().contains("Check the file on the wiki before retrying"));
        assertTrue(result.getCorrespondingRowIds().contains(123));
        assertEquals(server.getRequestCount(), 4);
        assertEquals(processor.remainingEdits(), 0);
    }
}

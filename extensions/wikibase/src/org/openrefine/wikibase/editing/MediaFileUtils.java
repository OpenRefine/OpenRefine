
package org.openrefine.wikibase.editing;

import java.io.Closeable;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.net.URL;
import java.nio.file.Files;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import org.apache.commons.io.input.BoundedInputStream;
import org.apache.commons.lang3.tuple.ImmutablePair;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.wikidata.wdtk.datamodel.helpers.Datamodel;
import org.wikidata.wdtk.datamodel.interfaces.MediaInfoIdValue;
import org.wikidata.wdtk.wikibaseapi.ApiConnection;
import org.wikidata.wdtk.wikibaseapi.WikibaseDataFetcher;
import org.wikidata.wdtk.wikibaseapi.apierrors.MaxlagErrorException;
import org.wikidata.wdtk.wikibaseapi.apierrors.MediaWikiApiErrorException;
import org.wikidata.wdtk.wikibaseapi.apierrors.TokenErrorException;

import com.google.refine.util.ParsingUtilities;

/**
 * Collection of wrappers around MediaWiki actions which are not supported by WDTK.
 * 
 * @author Antonin Delpeuch
 *
 */
public class MediaFileUtils {

    static final Logger logger = LoggerFactory.getLogger(MediaFileUtils.class);

    protected ApiConnection apiConnection;
    protected String csrfToken = null;
    protected int maxLagWaitTime = 5000; // ms
    protected String filePrefix = "File:"; // configurable?
    protected double backoffFactor = 1.5;
    protected int maxRetries = 14;

    public MediaFileUtils(ApiConnection wdtkConnection) {
        apiConnection = wdtkConnection;
    }

    public ApiConnection getApiConnection() {
        return apiConnection;
    }

    /**
     * Sets how long we should wait before retrying in case of a maxlag error.
     * 
     * @param milliseconds
     */
    public void setMaxLagWaitTime(int milliseconds) {
        maxLagWaitTime = milliseconds;
    }

    /**
     * Purge the cache associated with a given MediaWiki page.
     * 
     * @throws MediaWikiApiErrorException
     * @throws IOException
     */
    public void purgePage(long pageid) throws IOException, MediaWikiApiErrorException {
        Map<String, String> parameters = new HashMap<>();
        parameters.put("action", "purge");
        parameters.put("pageids", Long.toString(pageid));
        parameters.put("errorformat", "raw");
        int retries = maxRetries;
        long backOffTime = maxLagWaitTime;
        while (retries > 0) {
            try {
                JsonNode response = apiConnection.sendJsonRequest("POST", parameters);
                boolean rateLimitError = response != null && StreamSupport.stream(response.path("warnings").spliterator(), false)
                        .anyMatch(warning -> warning.has("code") && "ratelimited".equals(warning.get("code").asText()));
                if (!rateLimitError) {
                    return;
                }
            } catch (MediaWikiApiErrorException | IOException e) {
            }
            retries--;
            if (retries > 0) {
                logger.info(String.format("-- purgePage:API error. %d attempts left. Pausing %d secs before retry.", retries,
                        backOffTime / 1000));
                try {
                    Thread.sleep(backOffTime);
                } catch (InterruptedException e1) {
                    Thread.currentThread().interrupt();
                    retries = 0;
                }
                backOffTime *= (long) backoffFactor;
            }
        }
        if (retries <= 0) {
            throw new MediaWikiApiErrorException("page", "Purge failed");
        }
    }

    /**
     * Upload a local file to the MediaWiki instance.
     * 
     * @param path
     *            the path to the local file
     * @param fileName
     *            its filename once stored on the wiki
     * @param wikitext
     *            the accompanying wikitext for the file
     * @param summary
     *            the edit summary associated with the upload
     * @param tags
     *            tags to apply to the edit
     * @param shouldChunk
     *            whether the file should be uploaded in chunks
     * @param newVersion
     *            true when we expect the file to already exist, in which case we want to upload a new version
     * @return
     * @throws IOException
     * @throws MediaWikiApiErrorException
     */
    public MediaUploadResponse uploadLocalFile(File path, String fileName, String wikitext, String summary, List<String> tags,
            boolean shouldChunk, boolean newVersion)
            throws IOException, MediaWikiApiErrorException {
        if (shouldChunk) {
            try (ChunkedFile chunkedFile = new ChunkedFile(path)) {
                logger.info("Uploading large file in chunks.");
                return uploadLocalFileChunked(chunkedFile, fileName, wikitext, summary, tags, newVersion);
            }
        }

        Map<String, String> parameters = new HashMap<>();
        parameters.put("action", "upload");
        parameters.put("tags", String.join("|", tags));
        parameters.put("comment", summary);
        parameters.put("filename", fileName);
        parameters.put("text", wikitext);
        parameters.put("token", getCsrfToken());
        Map<String, ImmutablePair<String, java.io.File>> files = new HashMap<>();
        files.put("file", new ImmutablePair<String, File>(fileName, path));

        return uploadSingleFile(parameters, files, newVersion);
    }

    /**
     * Upload a local file to the MediaWiki instance in chunks.
     * 
     * @param path
     *            ChunkedFile of the local file
     * @param fileName
     *            its filename once stored on the wiki
     * @param wikitext
     *            the accompanying wikitext for the file
     * @param summary
     *            the edit summary associated with the upload
     * @param tags
     *            tags to apply to the edit
     * @return
     * @throws IOException
     * @throws MediaWikiApiErrorException
     */
    protected MediaUploadResponse uploadLocalFileChunked(ChunkedFile path, String fileName, String wikitext, String summary,
            List<String> tags, boolean newVersion)
            throws IOException, MediaWikiApiErrorException {
        MediaUploadResponse response = null;
        int i = 1;
        long totalChunks = (long) Math.ceil((double) path.getLength() / path.chunkSize);
        logger.debug("# of chunks: " + totalChunks);
        for (File chunk = path.readChunk(); chunk != null; chunk = path.readChunk()) {
            Map<String, String> parameters = new HashMap<>();
            parameters.put("action", "upload");
            parameters.put("token", getCsrfToken());
            parameters.put("stash", "1");
            parameters.put("filename", fileName);
            parameters.put("filesize", String.valueOf(path.getLength()));
            if (response == null) {
                // In the first request we don't have offset or file key.
                parameters.put("offset", "0");
            } else {
                parameters.put("offset", String.valueOf(response.offset));
                parameters.put("filekey", response.filekey);
            }
            Map<String, ImmutablePair<String, java.io.File>> files = new HashMap<>();
            String chunkName = "chunk-" + i + path.getExtension();
            files.put("chunk", new ImmutablePair<String, File>(chunkName, chunk));
            try {
                response = uploadFile(parameters, files, newVersion);
            } finally {
                chunk.delete();
            }
            response.checkForErrors();
            double percent = (double) i / totalChunks * 100.0;
            logger.debug(i + "/" + totalChunks + " chunks uploaded (" + String.format("%.2f", percent) + " %).");
            i++;
        }

        if (!newVersion && response != null && "Continue".equals(response.result) && response.offset != path.getLength()) {
            throw new IOException("The transfer of " + fileName + " is incomplete. Check the file on the wiki before retrying.");
        }
        logger.info("All chunks uploaded.");
        Map<String, String> parameters = new HashMap<>();
        parameters.put("action", "upload");
        parameters.put("token", getCsrfToken());
        parameters.put("filename", fileName);
        parameters.put("tags", String.join("|", tags));
        parameters.put("comment", summary);
        parameters.put("text", wikitext);
        return publishStash(parameters, response, newVersion);
    }

    /**
     * Upload a file that the MediaWiki server fetches directly from the supplied URL. The URL domain must likely be
     * whitelisted before.
     * 
     * @param url
     *            the URL of the file to upload
     * @param fileName
     *            its filename once stored on the wiki
     * @param wikitext
     *            the accompanying wikitext for the file
     * @param summary
     *            the edit summary associated with the upload
     * @param tags
     *            tags to apply to the edit
     * @param newVersion
     *            true when we expect the file to exist already, in which case we want to upload a new version
     * @return
     * @throws IOException
     * @throws MediaWikiApiErrorException
     */
    public MediaUploadResponse uploadRemoteFile(URL url, String fileName, String wikitext, String summary, List<String> tags,
            boolean newVersion)
            throws IOException, MediaWikiApiErrorException {
        Map<String, String> parameters = new HashMap<>();
        parameters.put("action", "upload");
        parameters.put("tags", String.join("|", tags));
        parameters.put("comment", summary);
        parameters.put("filename", fileName);
        parameters.put("text", wikitext);
        parameters.put("token", getCsrfToken());
        parameters.put("url", url.toExternalForm());
        Map<String, ImmutablePair<String, java.io.File>> files = Collections.emptyMap();

        return uploadSingleFile(parameters, files, newVersion);
    }

    /**
     * Separate the transfer from publication. If the transfer response is lost, starting a new stash cannot create a
     * second file revision. Replacements keep their original warning and overwrite handling.
     */
    private MediaUploadResponse uploadSingleFile(Map<String, String> parameters, Map<String, ImmutablePair<String, File>> files,
            boolean newVersion) throws IOException, MediaWikiApiErrorException {
        if (newVersion) {
            return uploadFile(parameters, files, true);
        }
        Map<String, String> transfer = new HashMap<>();
        transfer.put("action", "upload");
        transfer.put("filename", parameters.get("filename"));
        transfer.put("token", parameters.get("token"));
        transfer.put("stash", "1");
        if (parameters.containsKey("url")) {
            transfer.put("url", parameters.remove("url"));
        }
        MediaUploadResponse stash = uploadFile(transfer, files, false);
        stash.checkForErrors();
        if (!"Success".equals(stash.result)) {
            throw new IOException(
                    "The transfer of " + parameters.get("filename") + " is incomplete. Check the file on the wiki before retrying.");
        }
        return publishStash(parameters, stash, false);
    }

    private MediaUploadResponse publishStash(Map<String, String> parameters, MediaUploadResponse stash, boolean newVersion)
            throws IOException, MediaWikiApiErrorException {
        if (Thread.currentThread().isInterrupted()) {
            throw new InterruptedIOException("Upload interrupted before publication.");
        }
        if (stash == null || stash.filekey == null || stash.filekey.isBlank()) {
            throw new IOException("MediaWiki did not return a file key for " + parameters.get("filename")
                    + ". Check the file on the wiki before retrying.");
        }
        // The token may have been refreshed during the transfer.
        parameters.put("token", getCsrfToken());
        parameters.put("filekey", stash.filekey);
        return sendUploadRequest(parameters, null, newVersion, stash.sha1);
    }

    /**
     * Edits the text contents of a wiki page
     * 
     * @param pageId
     *            the pageId of the page to edit
     * @param wikitext
     *            the new contents which should override the existing one
     * @param summary
     *            the edit summary
     * @param tags
     *            any tags that should be applied to the edit
     * @return the revision id created by the edit
     * @throws IOException
     *             if a network error happened
     * @throws MediaWikiApiErrorException
     *             if the editing failed for some reason, after a few retries
     */
    public long editPage(long pageId, String wikitext, String summary, List<String> tags) throws IOException, MediaWikiApiErrorException {
        Map<String, String> parameters = new HashMap<>();
        parameters.put("action", "edit");
        parameters.put("tags", String.join("|", tags));
        parameters.put("summary", summary);
        parameters.put("pageid", Long.toString(pageId));
        parameters.put("text", wikitext);
        parameters.put("bot", "true");
        parameters.put("token", getCsrfToken());

        int retries = maxRetries;
        long backOffTime = maxLagWaitTime;
        MediaWikiApiErrorException lastException = null;
        while (retries > 0) {
            try {
                JsonNode response = apiConnection.sendJsonRequest("POST", parameters);
                if (response.has("edit") && response.get("edit").has("newrevid")) {
                    return response.get("edit").get("newrevid").asLong(0L);
                } else {
                    throw new IllegalStateException("Could not find the revision id in MediaWiki's response");
                }
            } catch (MediaWikiApiErrorException e) {
                lastException = e;
            }
            retries--;
            if (retries > 0) {
                try {
                    logger.info(String.format("-- editPage:API error. %d attempts left. Pausing %d secs before retry.", retries,
                            backOffTime / 1000));
                    Thread.sleep(backOffTime);
                } catch (InterruptedException e1) {
                    Thread.currentThread().interrupt();
                    retries = 0;
                }
                backOffTime *= (long) backoffFactor;
            }
        }
        throw lastException;
    }

    /**
     * Checks which of the provided page names already exist on the wiki.
     *
     * @param pageNames
     *            the page names (including namespace prefix)
     * @return
     * @throws IOException
     * @throws MediaWikiApiErrorException
     */
    public Set<String> checkIfPageNamesExist(List<String> pageNames) throws IOException, MediaWikiApiErrorException {
        // the site IRI provided to the fetcher is not important because it will not be exposed to the user
        WikibaseDataFetcher fetcher = new WikibaseDataFetcher(apiConnection, "http://some.site/iri");
        return fetcher.getMediaInfoIdsByFileName(pageNames).entrySet().stream()
                .filter(entry -> entry.getValue() != null)
                .map(Map.Entry::getKey)
                .collect(Collectors.toSet());
    }

    /**
     * A response was lost or unreadable during an upload, as opposed to an error fetching a token or reading a chunk.
     */
    public static class UploadFailure extends IOException {

        public final boolean stashing;
        private final String sha1;
        private final Instant started;

        UploadFailure(Map<String, String> parameters, Instant started, String sha1, IOException cause) {
            super("Could not confirm the upload of " + parameters.get("filename") + ". Check the file on the wiki before retrying.", cause);
            stashing = parameters.containsKey("stash");
            this.sha1 = sha1;
            this.started = started;
        }
    }

    /**
     * A missing page is distinct from a failed lookup or a file that cannot be attributed to this upload. The ordinary
     * page-name check alone cannot make that distinction.
     */
    public Optional<MediaUploadResponse> findNewUpload(String filename, String summary, UploadFailure failure)
            throws IOException, MediaWikiApiErrorException {
        String title = filename.startsWith(filePrefix) ? filename : filePrefix + filename;
        Map<String, String> parameters = new HashMap<>();
        parameters.put("action", "query");
        parameters.put("titles", title);
        parameters.put("prop", "imageinfo");
        parameters.put("iiprop", "userid|comment|sha1");
        parameters.put("iiend", failure.started.truncatedTo(ChronoUnit.SECONDS).toString());
        parameters.put("meta", "userinfo");

        JsonNode query = apiConnection.sendJsonRequest("POST", parameters).path("query");
        JsonNode pages = query.path("pages");
        if (!pages.isObject() || pages.size() != 1) {
            throw new IOException("Expected a single file page in the upload lookup.");
        }
        JsonNode page = pages.elements().next();
        JsonNode normalization = query.path("normalized").path(0);
        if (title.equals(normalization.path("from").textValue())) {
            title = normalization.path("to").asText();
        }
        if (page.path("ns").asInt(-1) != 6 || !title.equals(page.path("title").textValue()) || page.has("invalid")) {
            throw new IOException("Unexpected title in the upload lookup.");
        }
        if (page.has("missing") && !page.has("imageinfo") && !page.has("pageid") && page.path("imagerepository").asText().isEmpty()) {
            return Optional.empty();
        }

        JsonNode image = page.path("imageinfo").path(0);
        long userId = query.path("userinfo").path("id").asLong();
        if (failure.stashing || page.has("missing") || page.path("pageid").asLong() <= 0 || image.has("filemissing")
                || !"local".equals(page.path("imagerepository").textValue()) || userId <= 0 || userId != image.path("userid").asLong()
                || summary == null || !summary.equals(image.path("comment").textValue())) {
            throw new IOException("The file page does not identify this upload.");
        }
        // Use the exact bytes stashed by MediaWiki, including when MediaWiki fetched a URL on our behalf.
        if (failure.sha1 == null || !failure.sha1.matches("[0-9a-f]{40}") || !failure.sha1.equals(image.path("sha1").textValue())) {
            throw new IOException("The published file could not be matched to the temporary upload.");
        }
        MediaUploadResponse response = new MediaUploadResponse();
        response.result = "Success";
        response.filename = filename;
        response.pageid = page.get("pageid").asLong();
        return Optional.of(response);
    }

    /**
     * Internal method, common to both local and remote file upload.
     * 
     * @param parameters
     * @param files
     * @return
     * @throws IOException
     * @throws MediaWikiApiErrorException
     */
    protected MediaUploadResponse uploadFile(Map<String, String> parameters, Map<String, ImmutablePair<String, java.io.File>> files,
            boolean newVersion)
            throws IOException, MediaWikiApiErrorException {
        return sendUploadRequest(parameters, files, newVersion, null);
    }

    private MediaUploadResponse sendUploadRequest(Map<String, String> parameters, Map<String, ImmutablePair<String, File>> files,
            boolean newVersion, String stashedSha1) throws IOException, MediaWikiApiErrorException {
        int retries = 3;
        long backOffTime = maxLagWaitTime;
        MediaWikiApiErrorException lastException = null;
        while (retries > 0) {
            Instant started = Instant.now();
            try {
                JsonNode json = apiConnection.sendJsonRequest("POST", parameters, files);
                JsonNode uploadNode = json == null ? null : json.get("upload");
                if (uploadNode == null || uploadNode.isNull()) {
                    throw new IOException("The server did not return an 'upload' field in the JSON response.");
                }
                MediaUploadResponse response = ParsingUtilities.mapper.treeToValue(uploadNode, MediaUploadResponse.class);
                if (!newVersion && !parameters.containsKey("stash")
                        && (response.result == null || "Continue".equals(response.result)
                                || ("Success".equals(response.result) && (response.filename == null || response.filename.isBlank())))) {
                    throw new IOException("The server did not confirm publication of the file.");
                }
                response.sha1 = uploadNode.path("imageinfo").path("sha1").textValue();
                if (response.hasAllowedWarnings() && newVersion) {
                    logger.info("Ignoring warnings: " + response.warnings);
                    Map<String, String> ignoreWarningsParameters = new HashMap<>();
                    ignoreWarningsParameters.putAll(parameters);
                    ignoreWarningsParameters.put("ignorewarnings", "1");
                    ignoreWarningsParameters.remove("url");
                    ignoreWarningsParameters.put("filekey", response.filekey);
                    return uploadFile(ignoreWarningsParameters, null, newVersion);
                }

                return response;
            } catch (IOException e) {
                if (newVersion) {
                    throw e;
                }
                throw new UploadFailure(parameters, started, stashedSha1, e);
            } catch (TokenErrorException e) {
                lastException = e;
                // if the token was invalid, try again with a fresh one
                csrfToken = null;
                parameters.put("token", getCsrfToken());
            } catch (MaxlagErrorException e) { // wait for 5 seconds
                lastException = e;
                try {
                    Thread.sleep(backOffTime);
                } catch (InterruptedException e1) {
                    Thread.currentThread().interrupt();
                    retries = 0;
                }
                backOffTime *= (long) backoffFactor;
            }
            retries--;
        }
        throw lastException;
    }

    protected String getCsrfToken() throws IOException, MediaWikiApiErrorException {
        if (csrfToken != null) {
            return csrfToken;
        }
        return fetchCsrfToken();
    }

    protected String fetchCsrfToken() throws IOException, MediaWikiApiErrorException {
        Map<String, String> params = new HashMap<>();
        params.put("action", "query");
        params.put("meta", "tokens");
        params.put("type", "csrf");

        JsonNode root = apiConnection.sendJsonRequest("POST", params);
        csrfToken = root.path("query").path("tokens").path("csrftoken").textValue();
        return csrfToken;
    }

    public static class MediaUploadResponse {

        @JsonProperty("result")
        public String result;
        @JsonProperty("filename")
        public String filename;
        @JsonProperty("pageid")
        public long pageid;
        @JsonProperty("offset")
        public long offset;
        @JsonProperty("filekey")
        public String filekey;
        @JsonProperty("warnings")
        public Map<String, JsonNode> warnings;

        @JsonIgnore
        private String sha1;
        @JsonIgnore
        private MediaInfoIdValue mid = null;

        /**
         * Checks that the upload was successful, and if not raise an exception
         * 
         * @throws MediaWikiApiErrorException
         */
        public void checkForErrors() throws MediaWikiApiErrorException {
            if ("Continue".equals(result)) {
                return;
            }

            if (!"Success".equals(result)) {
                throw new MediaWikiApiErrorException(result,
                        "The file upload action returned the '" + result + "' error code. Warnings are: " + Objects.toString(warnings));
            }
            if (filename == null && filekey == null) {
                throw new MediaWikiApiErrorException(result,
                        "The MediaWiki API did not return any filename or filekey for the uploaded file");
            }
        }

        /**
         * Retrieves the Mid, either from the upload response or by issuing another call to obtain it from the filename
         * through the supplied connection.
         * 
         * This should not be needed anymore when this is already exposed in the API response of the upload action.
         * https://phabricator.wikimedia.org/T307096
         * 
         * @param connection
         * @return
         * @throws MediaWikiApiErrorException
         * @throws IOException
         */
        public MediaInfoIdValue getMid(ApiConnection connection, String siteIri) throws IOException, MediaWikiApiErrorException {
            if (mid == null) {
                if (pageid == 0) {
                    WikibaseDataFetcher fetcher = new WikibaseDataFetcher(connection, siteIri);
                    mid = fetcher.getMediaInfoIdByFileName(filename);
                } else {
                    mid = Datamodel.makeMediaInfoIdValue(String.format("M%d", pageid), siteIri);
                }
            }
            return mid;
        }

        /**
         * Checks if warnings are allowed for the purpose of uploading a new version of the file. If there are any
         * warnings they must all be allowed.
         *
         * @return
         */
        public boolean hasAllowedWarnings() {

            if ("Success".equals(result)) {
                return false;
            }

            if (warnings == null) {
                return false;
            }

            Set<String> warningCodes = warnings.keySet();
            Set<String> allowedWarnings = Set.of("exists", "duplicateversions");
            return allowedWarnings.containsAll(warningCodes);
        }
    }

    /**
     * A file read one chunk at a time.
     */

    public static class ChunkedFile implements Closeable {

        protected FileInputStream stream;
        protected final int chunkSize = 10000000; // 10 MB
        protected File path;
        protected long bytesRead;
        protected int chunksRead;

        public ChunkedFile(File path) throws FileNotFoundException {
            this.path = path;
            stream = new FileInputStream(path);
            bytesRead = 0;
            chunksRead = 0;
        }

        /**
         * Read the next chunk of the file.
         *
         * @return {File} Contains a chunk of the original file. The length in bytes is chunkSize or however much
         *         remains of the file if the last chunk is read.
         * @throws IOException
         */
        public File readChunk() throws IOException {
            if (bytesRead >= path.length()) {
                return null;
            }

            String fileName = "chunk-" + chunksRead + "-";
            BoundedInputStream inStream = BoundedInputStream.builder()
                    .setInputStream(stream)
                    .setMaxCount(chunkSize)
                    .get();
            File chunk = Files.createTempFile(fileName, getExtension()).toFile();
            try (OutputStream outStream = new FileOutputStream(chunk)) {
                bytesRead += inStream.transferTo(outStream);
            }
            chunksRead++;

            return chunk;
        }

        /**
         * Get length of the file.
         * 
         * @see File#length() length
         * @return {long}
         */
        public long getLength() {
            return path.length();
        }

        /**
         * Get the extension from the filename.
         * 
         * @return {String} The file extensions, including the dot. If the file has no extensions, the empty string.
         */
        public String getExtension() {
            int lastDotIndex = path.getName().lastIndexOf(".");
            if (lastDotIndex == -1) {
                return "";
            }

            return path.getName().substring(lastDotIndex);
        }

        @Override
        public void close() throws IOException {
            stream.close();
        }
    }
}

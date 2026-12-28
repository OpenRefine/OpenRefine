/*******************************************************************************
 * MIT License
 * 
 * Copyright (c) 2018 Antonin Delpeuch
 * 
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 * 
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 * 
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 ******************************************************************************/

package org.openrefine.wikibase.editing;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNull;
import static org.testng.Assert.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.stream.Collectors;

import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;
import org.wikidata.wdtk.datamodel.helpers.Datamodel;
import org.wikidata.wdtk.datamodel.helpers.ItemDocumentBuilder;
import org.wikidata.wdtk.datamodel.interfaces.EntityDocument;
import org.wikidata.wdtk.datamodel.interfaces.ItemDocument;
import org.wikidata.wdtk.datamodel.interfaces.ItemIdValue;
import org.wikidata.wdtk.datamodel.interfaces.MediaInfoDocument;
import org.wikidata.wdtk.datamodel.interfaces.MediaInfoIdValue;
import org.wikidata.wdtk.datamodel.interfaces.MonolingualTextValue;
import org.wikidata.wdtk.datamodel.interfaces.StatementUpdate;
import org.wikidata.wdtk.datamodel.interfaces.TermUpdate;
import org.wikidata.wdtk.wikibaseapi.ApiConnection;
import org.wikidata.wdtk.wikibaseapi.EditingResult;
import org.wikidata.wdtk.wikibaseapi.WikibaseDataEditor;
import org.wikidata.wdtk.wikibaseapi.WikibaseDataFetcher;
import org.wikidata.wdtk.wikibaseapi.apierrors.MediaWikiApiErrorException;
import org.wikidata.wdtk.wikibaseapi.apierrors.MediaWikiErrorMessage;

import com.google.refine.model.Cell;
import com.google.refine.model.changes.CellAtRow;
import com.google.refine.util.ParsingUtilities;

import org.openrefine.wikibase.editing.EditBatchProcessor.EditResult;
import org.openrefine.wikibase.testing.TestingData;
import org.openrefine.wikibase.testing.WikidataRefineTest;
import org.openrefine.wikibase.updates.EntityEdit;
import org.openrefine.wikibase.updates.ItemEditBuilder;
import org.openrefine.wikibase.updates.MediaInfoEdit;
import org.openrefine.wikibase.updates.MediaInfoEditBuilder;
import org.openrefine.wikibase.updates.StatementEdit;

public class EditBatchProcessorTest extends WikidataRefineTest {

    private WikibaseDataFetcher fetcher = null;
    private WikibaseDataEditor editor = null;
    private ApiConnection connection = null;
    private NewEntityLibrary library = null;
    private String summary = "my fantastic edits";
    private int maxlag = 5;
    private List<String> tags = null;

    private static final String successfulEditResponse = "{\n"
            + "    \"edit\": {\n"
            + "        \"result\": \"Success\",\n"
            + "        \"pageid\": 94542,\n"
            + "        \"title\": \"File:My_test_file.png\",\n"
            + "        \"contentmodel\": \"wikitext\",\n"
            + "        \"oldrevid\": 371705,\n"
            + "        \"newrevid\": 371707,\n"
            + "        \"newtimestamp\": \"2018-12-18T16:59:42Z\"\n"
            + "    }\n"
            + "}";

    private static final String noChangeEditResponse = "{\n"
            + "    \"edit\": {\n"
            + "        \"result\": \"Success\",\n"
            + "        \"pageid\": 12345,\n"
            + "        \"title\": \"File:My_test_file.png\",\n"
            + "        \"contentmodel\": \"wikitext\",\n"
            + "        \"nochange\": \"\"\n"
            + "    }\n"
            + "}";

    @BeforeMethod
    public void setUp() {
        fetcher = mock(WikibaseDataFetcher.class);
        editor = mock(WikibaseDataEditor.class);
        connection = mock(ApiConnection.class);
        library = new NewEntityLibrary();// new entities created in the test
        tags = Arrays.asList("my-tag");
    }

    @Test
    public void testNewItem()
            throws InterruptedException, MediaWikiApiErrorException, IOException {
        List<EntityEdit> batch = new ArrayList<>();
        MonolingualTextValue alias = Datamodel.makeMonolingualTextValue("my new alias", "en");
        StatementEdit statement = TestingData.generateStatementAddition(TestingData.existingId, TestingData.newIdA);
        batch.add(new ItemEditBuilder(TestingData.existingId)
                .addAlias(alias)
                .addStatement(statement)
                .addContributingRowId(123).build());
        MonolingualTextValue label = Datamodel.makeMonolingualTextValue("better label", "en");
        batch.add(new ItemEditBuilder(TestingData.newIdA).addAlias(label).addContributingRowId(123).build());

        // Plan expected edits
        ItemDocument existingItem = ItemDocumentBuilder.forItemId(TestingData.existingId)
                .withLabel(Datamodel.makeMonolingualTextValue("pomme", "fr"))
                .withDescription(Datamodel.makeMonolingualTextValue("fruit délicieux", "fr"))
                .build();
        when(fetcher.getEntityDocuments(Collections.singletonList(TestingData.existingId.getId())))
                .thenReturn(Collections.singletonMap(TestingData.existingId.getId(), existingItem));

        ItemDocument expectedNewItem = ItemDocumentBuilder.forItemId(TestingData.newIdA).withLabel(label).build();
        ItemDocument createdNewItem = ItemDocumentBuilder.forItemId(Datamodel.makeWikidataItemIdValue("Q1234"))
                .withLabel(label).withRevisionId(37828L).build();
        when(editor.createEntityDocument(expectedNewItem, summary, tags)).thenReturn(createdNewItem);
        when(editor.editEntityDocument(any(), eq(false), eq(summary), eq(tags))).thenReturn(new EditingResult(18439L));

        EditBatchProcessor processor = new EditBatchProcessor(fetcher, editor, connection, batch, library, summary, maxlag, tags, 50, 60);
        assertEquals(2, processor.remainingEdits());
        assertEquals(0, processor.progress());
        processor.performEdit();
        assertEquals(1, processor.remainingEdits());
        assertEquals(50, processor.progress());
        processor.performEdit();
        assertEquals(0, processor.remainingEdits());
        assertEquals(100, processor.progress());

        NewEntityLibrary expectedLibrary = new NewEntityLibrary();
        expectedLibrary.setId(1234L, "Q1234");
        expectedLibrary.setName(1234L, "better label");
        assertEquals(expectedLibrary, library);
    }

    @Test
    public void testEmptyEdit()
            throws InterruptedException, MediaWikiApiErrorException, IOException {
        List<EntityEdit> batch = new ArrayList<>();
        batch.add(new ItemEditBuilder(TestingData.existingId).addContributingRowId(123).build());

        // Plan expected edits
        when(fetcher.getEntityDocuments(Collections.emptyList()))
                .thenReturn(Collections.emptyMap());

        EditBatchProcessor processor = new EditBatchProcessor(fetcher, editor, connection, batch, library, summary, maxlag, tags, 50, 60);
        assertEquals(1, processor.remainingEdits());
        assertEquals(0, processor.progress());
        processor.performEdit();
        assertEquals(0, processor.remainingEdits());
        assertEquals(100, processor.progress());
    }

    @Test
    public void testFallbackToSecondTag() throws Exception {
        List<EntityEdit> batch = new ArrayList<>();
        batch.add(new ItemEditBuilder(TestingData.existingId)
                .addAlias(Datamodel.makeMonolingualTextValue("my new alias", "en"))
                .addContributingRowId(123)
                .build());
        ItemDocument existingItem = ItemDocumentBuilder.forItemId(TestingData.existingId)
                .withLabel(Datamodel.makeMonolingualTextValue("pomme", "fr"))
                .withDescription(Datamodel.makeMonolingualTextValue("fruit délicieux", "fr")).build();
        when(fetcher.getEntityDocuments(Collections.singletonList(TestingData.existingId.getId())))
                .thenReturn(Collections.singletonMap(TestingData.existingId.getId(), existingItem));

        when(editor.editEntityDocument(any(), anyBoolean(), any(), eq(Collections.singletonList("first-tag"))))
                .thenThrow(new MediaWikiApiErrorException("badtags", "The tag 'first-tag' cannot be manually applied"));
        when(editor.editEntityDocument(any(), anyBoolean(), any(), eq(Collections.singletonList("second-tag"))))
                .thenReturn(new EditingResult(12345L));

        EditBatchProcessor processor = new EditBatchProcessor(fetcher, editor, connection, batch, library, summary, maxlag,
                Arrays.asList("first-tag", "second-tag"), 50, 60);
        assertEquals(1, processor.remainingEdits());
        processor.performEdit();
        assertEquals(0, processor.remainingEdits());

        verify(editor, times(1)).editEntityDocument(any(), anyBoolean(), any(), eq(Collections.singletonList("first-tag")));
        verify(editor, times(1)).editEntityDocument(any(), anyBoolean(), any(), eq(Collections.singletonList("second-tag")));
    }

    @Test
    public void testFallbackToNoTag() throws Exception {
        List<EntityEdit> batch = new ArrayList<>();
        batch.add(new ItemEditBuilder(TestingData.existingId)
                .addAlias(Datamodel.makeMonolingualTextValue("my new alias", "en"))
                .addContributingRowId(123)
                .build());
        ItemDocument existingItem = ItemDocumentBuilder.forItemId(TestingData.existingId)
                .withLabel(Datamodel.makeMonolingualTextValue("pomme", "fr"))
                .withDescription(Datamodel.makeMonolingualTextValue("fruit délicieux", "fr")).build();
        when(fetcher.getEntityDocuments(Collections.singletonList(TestingData.existingId.getId())))
                .thenReturn(Collections.singletonMap(TestingData.existingId.getId(), existingItem));

        when(editor.editEntityDocument(any(), anyBoolean(), any(), eq(Collections.singletonList("first-tag"))))
                .thenThrow(new MediaWikiApiErrorException("badtags", "The tag 'first-tag' cannot be manually applied"));
        when(editor.editEntityDocument(any(), anyBoolean(), any(), eq(Collections.emptyList())))
                .thenReturn(new EditingResult(12345L));

        EditBatchProcessor processor = new EditBatchProcessor(fetcher, editor, connection, batch, library, summary, maxlag,
                Arrays.asList("first-tag"), 50, 60);
        assertEquals(1, processor.remainingEdits());
        processor.performEdit();
        assertEquals(0, processor.remainingEdits());

        verify(editor, times(1)).editEntityDocument(any(), anyBoolean(), any(), eq(Collections.singletonList("first-tag")));
        verify(editor, times(1)).editEntityDocument(any(), anyBoolean(), any(), eq(Collections.emptyList()));
    }

    @Test
    public void testDeletedItem() throws IOException, MediaWikiApiErrorException, InterruptedException {
        String id = "Q389";
        ItemIdValue qid = Datamodel.makeWikidataItemIdValue(id);
        MonolingualTextValue description = Datamodel.makeMonolingualTextValue("village in Nepal", "en");
        EntityEdit edit = new ItemEditBuilder(qid)
                .addDescription(description, true)
                .addContributingRowId(123)
                .build();
        List<EntityEdit> batch = Collections.singletonList(edit);
        when(fetcher.getEntityDocuments(Collections.singletonList(id))).thenReturn(Collections.emptyMap());

        EditBatchProcessor processor = new EditBatchProcessor(fetcher, editor, connection, batch, library,
                summary, maxlag, tags, 10, 60);
        assertEquals(processor.progress(), 0);
        processor.performEdit();
        assertEquals(processor.progress(), 100);
        verify(editor, times(0)).editEntityDocument(any(), anyBoolean(), any(), any());
    }

    @Test
    public void testSaveHasFailedError() throws Exception {
        List<EntityEdit> batch = new ArrayList<>();
        batch.add(new ItemEditBuilder(TestingData.existingId)
                .addAlias(Datamodel.makeMonolingualTextValue("see https://tinyurl.com/some_url", "en"))
                .addContributingRowId(123)
                .build());
        ItemDocument existingItem = ItemDocumentBuilder.forItemId(TestingData.existingId)
                .withLabel(Datamodel.makeMonolingualTextValue("pomme", "fr"))
                .withDescription(Datamodel.makeMonolingualTextValue("fruit délicieux", "fr")).build();
        when(fetcher.getEntityDocuments(Collections.singletonList(TestingData.existingId.getId())))
                .thenReturn(Collections.singletonMap(TestingData.existingId.getId(), existingItem));

        when(editor.editEntityDocument(any(), anyBoolean(), any(), eq(Collections.singletonList("first-tag"))))
                .thenThrow(new MediaWikiApiErrorException("failed-save", "The save has failed.",
                        Arrays.asList(new MediaWikiErrorMessage("wikibase-api-failed-save", "The save has failed."),
                                new MediaWikiErrorMessage("spam-blacklisted-link",
                                        "The text you wanted to publish was blocked by the spam filter."))));

        EditBatchProcessor processor = new EditBatchProcessor(fetcher, editor, connection, batch, library, summary, maxlag,
                Arrays.asList("first-tag", "second-tag"), 50, 60);
        assertEquals(1, processor.remainingEdits());
        EditResult editResult = processor.performEdit();
        assertEquals(0, processor.remainingEdits());

        verify(editor, times(1)).editEntityDocument(any(), anyBoolean(), any(), eq(Collections.singletonList("first-tag")));
        verify(editor, times(0)).editEntityDocument(any(), anyBoolean(), any(), eq(Collections.singletonList("second-tag")));
        assertEquals(editResult.getErrorCode(), "spam-blacklisted-link");
        assertEquals(editResult.getErrorMessage(), "The text you wanted to publish was blocked by the spam filter.");
        assertEquals(editResult.getCorrespondingRowIds().size(), 1);
        assertTrue(editResult.getCorrespondingRowIds().contains(123));
    }

    @Test
    public void testGenericEditingError() throws Exception {
        List<EntityEdit> batch = new ArrayList<>();
        batch.add(new ItemEditBuilder(TestingData.existingId)
                .addAlias(Datamodel.makeMonolingualTextValue("see https://tinyurl.com/some_url", "en"))
                .addContributingRowId(123)
                .build());
        ItemDocument existingItem = ItemDocumentBuilder.forItemId(TestingData.existingId)
                .withLabel(Datamodel.makeMonolingualTextValue("pomme", "fr"))
                .withDescription(Datamodel.makeMonolingualTextValue("fruit délicieux", "fr")).build();
        when(fetcher.getEntityDocuments(Collections.singletonList(TestingData.existingId.getId())))
                .thenReturn(Collections.singletonMap(TestingData.existingId.getId(), existingItem));

        when(editor.editEntityDocument(any(), anyBoolean(), any(), eq(Collections.singletonList("first-tag"))))
                .thenThrow(new MediaWikiApiErrorException("some-mediawiki-error", "Something wrong, not sure what"));

        EditBatchProcessor processor = new EditBatchProcessor(fetcher, editor, connection, batch, library, summary, maxlag,
                Arrays.asList("first-tag", "second-tag"), 50, 60);
        assertEquals(1, processor.remainingEdits());
        EditResult editResult = processor.performEdit();
        assertEquals(0, processor.remainingEdits());

        verify(editor, times(1)).editEntityDocument(any(), anyBoolean(), any(), eq(Collections.singletonList("first-tag")));
        verify(editor, times(0)).editEntityDocument(any(), anyBoolean(), any(), eq(Collections.singletonList("second-tag")));
        assertEquals(editResult.getErrorCode(), "some-mediawiki-error");
        assertEquals(editResult.getErrorMessage(), "Something wrong, not sure what");
        assertEquals(editResult.getCorrespondingRowIds().size(), 1);
        assertTrue(editResult.getCorrespondingRowIds().contains(123));
    }

    @Test
    public void testIOException() throws Exception {
        List<EntityEdit> batch = new ArrayList<>();
        batch.add(new ItemEditBuilder(TestingData.existingId)
                .addAlias(Datamodel.makeMonolingualTextValue("see https://tinyurl.com/some_url", "en"))
                .addContributingRowId(123)
                .build());
        ItemDocument existingItem = ItemDocumentBuilder.forItemId(TestingData.existingId)
                .withLabel(Datamodel.makeMonolingualTextValue("pomme", "fr"))
                .withDescription(Datamodel.makeMonolingualTextValue("fruit délicieux", "fr")).build();
        when(fetcher.getEntityDocuments(Collections.singletonList(TestingData.existingId.getId())))
                .thenReturn(Collections.singletonMap(TestingData.existingId.getId(), existingItem));

        when(editor.editEntityDocument(any(), anyBoolean(), any(), eq(Collections.singletonList("first-tag"))))
                .thenThrow(new IOException("connection to Wikibase failed"));

        EditBatchProcessor processor = new EditBatchProcessor(fetcher, editor, connection, batch, library, summary, maxlag,
                Arrays.asList("first-tag", "second-tag"), 50, 60);
        assertEquals(1, processor.remainingEdits());
        EditResult editResult = processor.performEdit();
        assertEquals(0, processor.remainingEdits());

        verify(editor, times(1)).editEntityDocument(any(), anyBoolean(), any(), eq(Collections.singletonList("first-tag")));
        verify(editor, times(0)).editEntityDocument(any(), anyBoolean(), any(), eq(Collections.singletonList("second-tag")));
        assertEquals(editResult.getErrorCode(), "network-error");
        assertEquals(editResult.getErrorMessage(), "connection to Wikibase failed");
        assertEquals(editResult.getCorrespondingRowIds().size(), 1);
        assertTrue(editResult.getCorrespondingRowIds().contains(123));
    }

    @Test
    public void testMultipleBatches()
            throws MediaWikiApiErrorException, InterruptedException, IOException {
        // Prepare test data
        MonolingualTextValue description = Datamodel.makeMonolingualTextValue("village in Nepal", "en");
        List<String> ids = new ArrayList<>();
        for (int i = 124; i < 190; i++) {
            ids.add("Q" + String.valueOf(i));
        }
        List<ItemIdValue> qids = ids.stream().map(e -> Datamodel.makeWikidataItemIdValue(e))
                .collect(Collectors.toList());
        List<EntityEdit> batch = qids.stream()
                .map(qid -> new ItemEditBuilder(qid).addDescription(description, true).addContributingRowId(123).build())
                .collect(Collectors.toList());

        int batchSize = 50;
        List<ItemDocument> fullBatch = qids.stream()
                .map(qid -> ItemDocumentBuilder.forItemId(qid)
                        .withStatement(TestingData.generateStatement(qid, TestingData.existingId)).build())
                .collect(Collectors.toList());
        List<ItemDocument> firstBatch = fullBatch.subList(0, batchSize);
        List<ItemDocument> secondBatch = fullBatch.subList(batchSize, fullBatch.size());

        when(fetcher.getEntityDocuments(toQids(firstBatch))).thenReturn(toMap(firstBatch));
        when(fetcher.getEntityDocuments(toQids(secondBatch))).thenReturn(toMap(secondBatch));
        long revId = 1000L;
        for (ItemDocument doc : fullBatch) {
            when(editor.editEntityDocument(Datamodel.makeItemUpdate(doc.getEntityId(),
                    doc.getRevisionId(), Datamodel.makeTermUpdate(Collections.emptyList(), Collections.emptyList()),
                    Datamodel.makeTermUpdate(Collections.singletonList(description), Collections.emptyList()),
                    Collections.emptyMap(),
                    Datamodel.makeStatementUpdate(Collections.emptyList(), Collections.emptyList(), Collections.emptyList()),
                    Collections.emptyList(), Collections.emptyList()), false, summary, tags))
                    .thenReturn(new EditingResult(revId));
            revId++;
        }

        // Run edits
        EditBatchProcessor processor = new EditBatchProcessor(fetcher, editor, connection, batch, library, summary, maxlag, tags, batchSize,
                60);
        assertEquals(0, processor.progress());
        for (int i = 124; i < 190; i++) {
            assertEquals(processor.remainingEdits(), 190 - i);
            processor.performEdit();
        }
        assertEquals(0, processor.remainingEdits());
        assertEquals(100, processor.progress());

        // Check result
        assertEquals(new NewEntityLibrary(), library);
        verify(fetcher, times(1)).getEntityDocuments(toQids(firstBatch));
        verify(fetcher, times(1)).getEntityDocuments(toQids(secondBatch));
        for (ItemDocument doc : fullBatch) {
            verify(editor, times(1)).editEntityDocument(Datamodel.makeItemUpdate(doc.getEntityId(),
                    doc.getRevisionId(), Datamodel.makeTermUpdate(Collections.emptyList(), Collections.emptyList()),
                    Datamodel.makeTermUpdate(Collections.singletonList(description), Collections.emptyList()),
                    Collections.emptyMap(),
                    Datamodel.makeStatementUpdate(Collections.emptyList(), Collections.emptyList(), Collections.emptyList()),
                    Collections.emptyList(), Collections.emptyList()), false, summary, tags);
        }
    }

    @Test
    public void testMultipleBatchesMediaInfo()
            throws MediaWikiApiErrorException, InterruptedException, IOException {
        // Prepare test data
        MonolingualTextValue label = Datamodel.makeMonolingualTextValue("village in Nepal", "en");
        List<MonolingualTextValue> labels = Collections.singletonList(label);
        TermUpdate labelsUpdate = Datamodel.makeTermUpdate(labels, Collections.emptyList());
        List<String> ids = new ArrayList<>();
        for (int i = 124; i < 190; i++) {
            ids.add("M" + String.valueOf(i));
        }
        List<MediaInfoIdValue> mids = ids.stream().map(e -> Datamodel.makeWikimediaCommonsMediaInfoIdValue(e))
                .collect(Collectors.toList());
        List<EntityEdit> batch = mids.stream()
                .map(mid -> new MediaInfoEditBuilder(mid).addLabel(label, false).addContributingRowId(123).build())
                .collect(Collectors.toList());

        int batchSize = 50;
        List<MediaInfoDocument> fullBatch = mids.stream()
                .map(mid -> Datamodel.makeMediaInfoDocument(mid)).collect(Collectors.toList());
        List<MediaInfoDocument> firstBatch = fullBatch.subList(0, batchSize);
        List<MediaInfoDocument> secondBatch = fullBatch.subList(batchSize, fullBatch.size());

        when(fetcher.getEntityDocuments(toMids(firstBatch))).thenReturn(toMapMediaInfo(firstBatch));
        when(fetcher.getEntityDocuments(toMids(secondBatch))).thenReturn(toMapMediaInfo(secondBatch));
        long revId = 1000L;
        for (MediaInfoDocument doc : fullBatch) {
            StatementUpdate statementUpdate = Datamodel.makeStatementUpdate(Collections.emptyList(), Collections.emptyList(),
                    Collections.emptyList());
            when(editor.editEntityDocument(Datamodel.makeMediaInfoUpdate((MediaInfoIdValue) doc.getEntityId(),
                    doc.getRevisionId(), labelsUpdate, statementUpdate), false, summary, tags))
                    .thenReturn(new EditingResult(revId));
            revId++;
        }

        // Run edits
        EditBatchProcessor processor = new EditBatchProcessor(fetcher, editor, connection, batch, library, summary, maxlag, tags, batchSize,
                60);
        assertEquals(0, processor.progress());
        for (int i = 124; i < 190; i++) {
            assertEquals(processor.remainingEdits(), 190 - i);
            processor.performEdit();
        }
        assertEquals(0, processor.remainingEdits());
        assertEquals(100, processor.progress());

        // Check result
        assertEquals(new NewEntityLibrary(), library);
        verify(fetcher, times(1)).getEntityDocuments(toMids(firstBatch));
        verify(fetcher, times(1)).getEntityDocuments(toMids(secondBatch));
        for (MediaInfoDocument doc : fullBatch) {
            StatementUpdate statementUpdate = Datamodel.makeStatementUpdate(Collections.emptyList(), Collections.emptyList(),
                    Collections.emptyList());
            verify(editor, times(1)).editEntityDocument(Datamodel.makeMediaInfoUpdate((MediaInfoIdValue) doc.getEntityId(),
                    doc.getRevisionId(), labelsUpdate, statementUpdate), false, summary, tags);
        }
    }

    @Test
    public void testEditWikitext() throws MediaWikiApiErrorException, IOException, InterruptedException {
        MediaInfoIdValue mid = Datamodel.makeWikimediaCommonsMediaInfoIdValue("M12345");
        MediaInfoEdit edit = new MediaInfoEditBuilder(mid).addWikitext("my new wikitext").setOverrideWikitext(true)
                .addContributingRowId(123).build();
        List<EntityEdit> batch = Collections.singletonList(edit);
        List<MediaInfoDocument> existingDocuments = Collections.singletonList(Datamodel.makeMediaInfoDocument(mid));

        // mock CSRF token fetching
        String csrfToken = "9dd28471819";
        Map<String, String> params = new HashMap<>();
        params.put("action", "query");
        params.put("meta", "tokens");
        params.put("type", "csrf");
        when(connection.sendJsonRequest("POST", params))
                .thenReturn(ParsingUtilities.mapper.readTree("{\"batchcomplete\":\"\",\"query\":{\"tokens\":{"
                        + "\"csrftoken\":\"9dd28471819\"}}}"));

        // mock mediainfo document fetching
        when(fetcher.getEntityDocuments(toMids(existingDocuments))).thenReturn(toMapMediaInfo(existingDocuments));

        // mock page editing
        Map<String, String> editParams = new HashMap<>();
        editParams.put("action", "edit");
        editParams.put("tags", "my-tag");
        editParams.put("summary", summary);
        editParams.put("pageid", "12345");
        editParams.put("text", "my new wikitext");
        editParams.put("token", csrfToken);
        editParams.put("bot", "true");
        when(connection.sendJsonRequest("POST", editParams))
                .thenReturn(ParsingUtilities.mapper.readTree(successfulEditResponse));

        // Run the processor
        EditBatchProcessor processor = new EditBatchProcessor(fetcher, editor, connection, batch, library, summary, maxlag, tags, 50,
                60);
        assertEquals(0, processor.progress());
        processor.performEdit();

        // sadly we cannot directly verify a method on the editor here since the editing of pages is not supported
        // there, but rather in our own MediaInfoUtils, so we resort to checking that the corresponding API call was
        // made at the connection level
        verify(connection, times(1)).sendJsonRequest("POST", editParams);
    }

    @Test
    public void testEditWikitextWithoutChange() throws MediaWikiApiErrorException, IOException, InterruptedException {
        MediaInfoIdValue unchangedMid = Datamodel.makeWikimediaCommonsMediaInfoIdValue("M12345");
        MediaInfoIdValue changedMid = Datamodel.makeWikimediaCommonsMediaInfoIdValue("M67890");
        List<EntityEdit> batch = Arrays.asList(
                new MediaInfoEditBuilder(unchangedMid).addWikitext("my wikitext").setOverrideWikitext(true)
                        .addContributingRowId(123).build(),
                new MediaInfoEditBuilder(changedMid).addWikitext("my wikitext").setOverrideWikitext(true)
                        .addContributingRowId(124).build());
        List<MediaInfoDocument> existingDocuments = Arrays.asList(
                Datamodel.makeMediaInfoDocument(unchangedMid),
                Datamodel.makeMediaInfoDocument(changedMid));

        // mock CSRF token fetching
        String csrfToken = "9dd28471819";
        Map<String, String> params = new HashMap<>();
        params.put("action", "query");
        params.put("meta", "tokens");
        params.put("type", "csrf");
        when(connection.sendJsonRequest("POST", params))
                .thenReturn(ParsingUtilities.mapper.readTree("{\"batchcomplete\":\"\",\"query\":{\"tokens\":{"
                        + "\"csrftoken\":\"9dd28471819\"}}}"));

        // mock mediainfo document fetching
        when(fetcher.getEntityDocuments(toMids(existingDocuments))).thenReturn(toMapMediaInfo(existingDocuments));

        // mock page editing: the first page already has the submitted wikitext, the second one does not
        Map<String, String> editParams = new HashMap<>();
        editParams.put("action", "edit");
        editParams.put("tags", "my-tag");
        editParams.put("summary", summary);
        editParams.put("pageid", "12345");
        editParams.put("text", "my wikitext");
        editParams.put("token", csrfToken);
        editParams.put("bot", "true");
        when(connection.sendJsonRequest("POST", editParams))
                .thenReturn(ParsingUtilities.mapper.readTree(noChangeEditResponse));
        Map<String, String> secondEditParams = new HashMap<>(editParams);
        secondEditParams.put("pageid", "67890");
        when(connection.sendJsonRequest("POST", secondEditParams))
                .thenReturn(ParsingUtilities.mapper.readTree(successfulEditResponse));

        // Run the processor
        EditBatchProcessor processor = new EditBatchProcessor(fetcher, editor, connection, batch, library, summary, maxlag, tags, 50,
                60);
        EditResult unchangedResult = processor.performEdit();
        assertNull(unchangedResult.getErrorCode());
        assertNull(unchangedResult.getErrorMessage());
        assertEquals(unchangedResult.getLastRevisionId(), OptionalLong.empty());

        // the remaining edits are still made
        assertEquals(processor.remainingEdits(), 1);
        EditResult changedResult = processor.performEdit();
        assertNull(changedResult.getErrorCode());
        assertEquals(changedResult.getLastRevisionId(), OptionalLong.of(371707L));
        assertEquals(processor.remainingEdits(), 0);
    }

    @Test
    public void testEditStructuredDataWithUnchangedWikitext() throws Exception {
        MediaInfoIdValue mid = Datamodel.makeWikimediaCommonsMediaInfoIdValue("M12345");
        MediaInfoIdValue nextMid = Datamodel.makeWikimediaCommonsMediaInfoIdValue("M67890");
        MonolingualTextValue label = Datamodel.makeMonolingualTextValue("village in Nepal", "en");
        List<EntityEdit> batch = Arrays.asList(
                new MediaInfoEditBuilder(mid).addLabel(label, true).addWikitext("my wikitext").setOverrideWikitext(true)
                        .addContributingRowId(123).build(),
                new MediaInfoEditBuilder(nextMid).addLabel(label, true).addContributingRowId(124).build());
        mockMediaInfoDocuments(
                Datamodel.makeMediaInfoDocument(mid).withRevisionId(1000L),
                Datamodel.makeMediaInfoDocument(nextMid).withRevisionId(2000L));
        when(editor.editEntityDocument(any(), anyBoolean(), any(), any()))
                .thenReturn(new EditingResult(1001L))
                .thenReturn(new EditingResult(2001L));
        mockWikitextEdit("12345", noChangeEditResponse);

        EditBatchProcessor processor = new EditBatchProcessor(fetcher, editor, connection, batch, library, summary, maxlag, tags, 50,
                60);

        // the revision created by the structured data edit is still reported
        EditResult result = processor.performEdit();
        assertNull(result.getErrorCode());
        assertEquals(result.getBaseRevisionId(), 1000L);
        assertEquals(result.getLastRevisionId(), OptionalLong.of(1001L));
        assertEquals(formatResult(result), Collections.singletonList(
                new CellAtRow(123, new Cell("https://commons.wikimedia.org/w/index.php?diff=prev&oldid=1001", null))));

        // the remaining edits are still made
        EditResult nextResult = processor.performEdit();
        assertNull(nextResult.getErrorCode());
        assertEquals(nextResult.getLastRevisionId(), OptionalLong.of(2001L));
        assertEquals(processor.remainingEdits(), 0);
    }

    @Test
    public void testEditUnchangedStructuredDataAndWikitext() throws Exception {
        MediaInfoIdValue mid = Datamodel.makeWikimediaCommonsMediaInfoIdValue("M12345");
        MonolingualTextValue label = Datamodel.makeMonolingualTextValue("village in Nepal", "en");
        // the label is only added if there is none yet, so there is no structured data to change
        List<EntityEdit> batch = Collections.singletonList(
                new MediaInfoEditBuilder(mid).addLabel(label, false).addWikitext("my wikitext").setOverrideWikitext(true)
                        .addContributingRowId(123).build());
        mockMediaInfoDocuments(
                Datamodel.makeMediaInfoDocument(mid).withLabel(label).withRevisionId(1000L));
        mockWikitextEdit("12345", noChangeEditResponse);

        EditBatchProcessor processor = new EditBatchProcessor(fetcher, editor, connection, batch, library, summary, maxlag, tags, 50,
                60);
        EditResult result = processor.performEdit();

        verify(editor, times(0)).editEntityDocument(any(), anyBoolean(), any(), any());
        assertNull(result.getErrorCode());
        assertEquals(result.getLastRevisionId(), OptionalLong.empty());
        assertEquals(formatResult(result), Collections.emptyList());
    }

    @Test
    public void testEditStructuredDataAndWikitext() throws Exception {
        MediaInfoIdValue mid = Datamodel.makeWikimediaCommonsMediaInfoIdValue("M12345");
        MonolingualTextValue label = Datamodel.makeMonolingualTextValue("village in Nepal", "en");
        List<EntityEdit> batch = Collections.singletonList(
                new MediaInfoEditBuilder(mid).addLabel(label, true).addWikitext("my wikitext").setOverrideWikitext(true)
                        .addContributingRowId(123).build());
        mockMediaInfoDocuments(
                Datamodel.makeMediaInfoDocument(mid).withRevisionId(1000L));
        when(editor.editEntityDocument(any(), anyBoolean(), any(), any())).thenReturn(new EditingResult(1001L));
        mockWikitextEdit("12345", successfulEditResponse);

        EditBatchProcessor processor = new EditBatchProcessor(fetcher, editor, connection, batch, library, summary, maxlag, tags, 50,
                60);
        EditResult result = processor.performEdit();

        // the wikitext is edited last, so this is the latest revision
        assertNull(result.getErrorCode());
        assertEquals(result.getLastRevisionId(), OptionalLong.of(371707L));
    }

    @Test
    public void testNewFileVersion()
            throws InterruptedException, MediaWikiApiErrorException, IOException {
        MediaInfoIdValue mid = Datamodel.makeWikimediaCommonsMediaInfoIdValue("M12345");
        MediaInfoEdit edit = new MediaInfoEditBuilder(mid)
                .addWikitext("my new wikitext [[Category:Uploaded with OpenRefine]]")
                .addFileName("File:My_test_file.png")
                .addFilePath("https://my.site.com/file.png")
                .addContributingRowId(123)
                .build();
        List<EntityEdit> batch = Collections.singletonList(edit);

        // Plan expected edits
        ItemDocument existingItem = ItemDocumentBuilder
                .forItemId(TestingData.existingId)
                .build();
        when(fetcher.getEntityDocuments(Collections.singletonList(TestingData.existingId.getId())))
                .thenReturn(Collections.singletonMap(TestingData.existingId.getId(), existingItem));

        // mock CSRF token fetching
        String csrfToken = "9dd28471819";
        Map<String, String> params = new HashMap<>();
        params.put("action", "query");
        params.put("meta", "tokens");
        params.put("type", "csrf");
        when(connection.sendJsonRequest("POST", params))
                .thenReturn(ParsingUtilities.mapper.readTree("{\"batchcomplete\":\"\",\"query\":{\"tokens\":{"
                        + "\"csrftoken\":\"9dd28471819\"}}}"));

        Map<String, String> parameters = new HashMap<>();
        parameters.put("action", "upload");
        parameters.put("tags", "my-tag");
        parameters.put("comment", summary);
        parameters.put("filename", "File:My_test_file.png");
        parameters.put("text", "my new wikitext [[Category:Uploaded with OpenRefine]]");
        parameters.put("token", csrfToken);

        Map<String, String> uploadParameters = new HashMap<>();
        uploadParameters.putAll(parameters);
        uploadParameters.put("url", "https://my.site.com/file.png");
        String warningResponse = "{\"upload\":{\"result\":\"Warning\",\"warnings\":{\"exists\":\"My_test_file.png\"},\"filekey\": \"file.key.1.png\"}}";

        when(connection.sendJsonRequest("POST", uploadParameters, Collections.emptyMap()))
                .thenReturn(ParsingUtilities.mapper.readTree(warningResponse));

        Map<String, String> ignoreWarningParameters = new HashMap<>();
        ignoreWarningParameters.putAll(parameters);
        ignoreWarningParameters.put("ignorewarnings", "1");
        ignoreWarningParameters.put("filekey", "file.key.1.png");
        String successfulUploadResponse = "{\"upload\":{\"result\":\"Success\",\"filename\":\"My_test_file.png\",\"pageid\":12345}}";
        when(connection.sendJsonRequest("POST", ignoreWarningParameters, null))
                .thenReturn(ParsingUtilities.mapper.readTree(successfulUploadResponse));

        EditBatchProcessor processor = new EditBatchProcessor(fetcher, editor, connection, batch, library, summary, maxlag, tags, 50, 60);
        assertEquals(1, processor.remainingEdits());
        assertEquals(0, processor.progress());
        processor.performEdit();
        assertEquals(0, processor.remainingEdits());
        assertEquals(100, processor.progress());

        verify(connection).sendJsonRequest("POST", ignoreWarningParameters, null);
    }

    private Map<String, EntityDocument> toMap(List<ItemDocument> docs) {
        return docs.stream().collect(Collectors.toMap(doc -> doc.getEntityId().getId(), doc -> doc));
    }

    private List<String> toQids(List<ItemDocument> docs) {
        return docs.stream().map(doc -> doc.getEntityId().getId()).collect(Collectors.toList());
    }

    private Map<String, EntityDocument> toMapMediaInfo(List<MediaInfoDocument> docs) {
        return docs.stream().collect(Collectors.toMap(doc -> doc.getEntityId().getId(), doc -> doc));
    }

    private List<String> toMids(List<MediaInfoDocument> firstBatch) {
        return firstBatch.stream().map(doc -> doc.getEntityId().getId()).collect(Collectors.toList());
    }

    private void mockMediaInfoDocuments(MediaInfoDocument... documents) throws Exception {
        List<MediaInfoDocument> documentList = Arrays.asList(documents);
        when(fetcher.getEntityDocuments(toMids(documentList))).thenReturn(toMapMediaInfo(documentList));
    }

    private void mockWikitextEdit(String pageId, String response) throws Exception {
        when(connection.sendJsonRequest(eq("POST"), argThat(params -> params != null && "query".equals(params.get("action")))))
                .thenReturn(ParsingUtilities.mapper.readTree("{\"query\":{\"tokens\":{\"csrftoken\":\"9dd28471819\"}}}"));
        when(connection.sendJsonRequest(eq("POST"),
                argThat(params -> params != null && "edit".equals(params.get("action")) && pageId.equals(params.get("pageid")))))
                .thenReturn(ParsingUtilities.mapper.readTree(response));
    }

    private List<CellAtRow> formatResult(EditResult result) {
        EditResultsFormatter formatter = new EditResultsFormatter("https://commons.wikimedia.org/w/api.php");
        formatter.add(result);
        return formatter.toCells();
    }
}

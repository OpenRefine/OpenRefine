/*******************************************************************************
 * Copyright (C) 2018, OpenRefine contributors
 * All rights reserved.
 * 
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 * 
 * 1. Redistributions of source code must retain the above copyright notice,
 *    this list of conditions and the following disclaimer.
 * 
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 * 
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 ******************************************************************************/

package com.google.refine.operations.recon;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNotEquals;
import static org.testng.Assert.assertNull;

import java.io.IOException;
import java.io.Serializable;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import com.fasterxml.jackson.databind.node.TextNode;
import org.slf4j.LoggerFactory;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.BeforeTest;
import org.testng.annotations.Test;

import com.google.refine.RefineTest;
import com.google.refine.browsing.Engine.Mode;
import com.google.refine.browsing.EngineConfig;
import com.google.refine.model.AbstractOperation;
import com.google.refine.model.Cell;
import com.google.refine.model.Column;
import com.google.refine.model.ColumnsDiff;
import com.google.refine.model.Project;
import com.google.refine.model.Recon;
import com.google.refine.model.Recon.Judgment;
import com.google.refine.model.ReconCandidate;
import com.google.refine.model.recon.ReconConfig;
import com.google.refine.model.recon.StandardReconConfig;
import com.google.refine.operations.OperationDescription;
import com.google.refine.operations.OperationRegistry;
import com.google.refine.util.ParsingUtilities;
import com.google.refine.util.TestUtils;

public class ReconJudgeSimilarCellsOperationTests extends RefineTest {

    static final EngineConfig ENGINE_CONFIG = EngineConfig.defaultRowBased();

    Project project;
    ReconConfig reconConfig;
    String service = "http://my.service.com/api";
    String identifierSpace = "http://my.service.com/identifierSpace";
    String schemaSpace = "http://my.service.com/schemaSpace";

    @Override
    @BeforeTest
    public void init() {
        logger = LoggerFactory.getLogger(this.getClass());
        OperationRegistry.registerOperation(getCoreModule(), "recon-judge-similar-cells", ReconJudgeSimilarCellsOperation.class);
    }

    @BeforeMethod
    public void setupInitialState() throws Exception {
        reconConfig = new StandardReconConfig(service,
                identifierSpace,
                schemaSpace,
                null,
                true,
                Collections.emptyList(),
                5);
        project = createProject(
                new String[] { "foo", "bar" },
                new Serializable[][] {
                        { "a", new Cell("b", testRecon("e", "h", Recon.Judgment.Matched, 1L)) },
                        { "c", new Cell("b", testRecon("x", "p", Recon.Judgment.New, 2L)) },
                        { "c", new Cell("d", testRecon("b", "j", Recon.Judgment.None)) },
                        { "d", "b" }
                });
        project.columnModel.columns.get(1).setReconConfig(reconConfig);
    }

    @Test
    public void serializeReconJudgeSimilarCellsOperation() throws IOException {
        String json = "{\"op\":\"core/recon-judge-similar-cells\","
                + "\"description\":" + new TextNode(OperationDescription.recon_judge_similar_cells_new_share_brief("foo", "A")).toString()
                + ","
                + "\"engineConfig\":{\"mode\":\"row-based\",\"facets\":[]},"
                + "\"columnName\":\"A\","
                + "\"similarValue\":\"foo\","
                + "\"judgment\":\"new\","
                + "\"shareNewTopics\":true}";
        TestUtils.isSerializedTo(ParsingUtilities.mapper.readValue(json, ReconJudgeSimilarCellsOperation.class), json);
    }

    @Test
    public void serializeReconJudgeSimilarCellsOperationMatch() throws IOException {
        String json = "{\"op\":\"core/recon-judge-similar-cells\","
                + "\"description\":"
                + new TextNode(OperationDescription.recon_judge_similar_cells_matched_brief("Douglas Adams", "Q42", "foo", "A")).toString()
                + ","
                + "\"engineConfig\":{\"mode\":\"row-based\",\"facets\":[]},"
                + "\"columnName\":\"A\","
                + "\"similarValue\":\"foo\","
                + "\"judgment\":\"matched\","
                + "\"match\":{\"id\":\"Q42\",\"name\":\"Douglas Adams\",\"types\":[\"Q5\"],\"score\":85},"
                + "\"shareNewTopics\":false"
                + "}";
        TestUtils.isSerializedTo(ParsingUtilities.mapper.readValue(json, ReconJudgeSimilarCellsOperation.class), json);
    }

    @Test
    public void testColumnDependencies() throws Exception {
        AbstractOperation op = new ReconJudgeSimilarCellsOperation(
                ENGINE_CONFIG,
                "A",
                "foo",
                Recon.Judgment.New,
                null, true);
        assertEquals(op.getColumnsDiff(), Optional.of(ColumnsDiff.modifySingleColumn("A")));
        assertEquals(op.getColumnDependencies(), Optional.of(Set.of("A")));
    }

    @Test
    public void testRename() throws Exception {
        String json = "{\"op\":\"core/recon-judge-similar-cells\","
                + "\"description\":" + new TextNode(OperationDescription.recon_judge_similar_cells_new_share_brief("foo", "A")).toString()
                + ","
                + "\"engineConfig\":{\"mode\":\"row-based\",\"facets\":[]},"
                + "\"columnName\":\"A\","
                + "\"similarValue\":\"foo\","
                + "\"judgment\":\"new\","
                + "\"shareNewTopics\":true}";

        var SUT = ParsingUtilities.mapper.readValue(json, ReconJudgeSimilarCellsOperation.class);

        ReconJudgeSimilarCellsOperation renamed = SUT.renameColumns(Map.of("A", "B"));

        String expectedJson = "{\"op\":\"core/recon-judge-similar-cells\","
                + "\"description\":" + new TextNode(OperationDescription.recon_judge_similar_cells_new_share_brief("foo", "B")).toString()
                + ","
                + "\"engineConfig\":{\"mode\":\"row-based\",\"facets\":[]},"
                + "\"columnName\":\"B\","
                + "\"similarValue\":\"foo\","
                + "\"judgment\":\"new\","
                + "\"shareNewTopics\":true}";
        TestUtils.isSerializedTo(renamed, expectedJson);
    }

    @Test
    public void testMarkNewTopics() throws Exception {
        Project project = createProject(
                new String[] { "A", "B" },
                new Serializable[][] {
                        { "foo", "bar" },
                        { "alpha", "beta" }
                });

        Column column = project.columnModel.columns.get(0);
        ReconConfig config = new StandardReconConfig(
                "http://my.database/recon_service",
                "http://my.database/entity/",
                "http://my.database/schema/",
                null,
                null,
                true,
                Collections.emptyList());
        column.setReconConfig(config);

        AbstractOperation op = new ReconJudgeSimilarCellsOperation(
                ENGINE_CONFIG,
                "A",
                "foo",
                Recon.Judgment.New,
                null, true);

        runOperation(op, project);

        Cell cell = project.rows.get(0).cells.get(0);
        assertEquals(Recon.Judgment.New, cell.recon.judgment);
        assertEquals("http://my.database/entity/", cell.recon.identifierSpace);
        assertNull(project.rows.get(1).cells.get(0).recon);
    }

    private Recon newRecon(long historyEntryId, long id, int batchSize, List<ReconCandidate> candidates) {
        Recon recon = new Recon(id, historyEntryId, Judgment.New, null, null, null, candidates,
                service, identifierSpace, schemaSpace, "similar", batchSize, -1);
        if (candidates == null) {
            recon.candidates = null;
        }
        return recon;
    }

    @Test
    public void testReconJudgeSimilarCellsShareTopics() throws Exception {
        AbstractOperation operation = new ReconJudgeSimilarCellsOperation(
                new EngineConfig(Collections.emptyList(), Mode.RowBased), "bar", "b", Judgment.New, null, true);

        runOperation(operation, project);

        long historyEntryId = project.history.getLastPastEntries(1).get(0).id;
        long commonReconId = project.rows.get(0).getCell(1).recon.id;
        List<ReconCandidate> expectedCandidates = Arrays.asList(
                new ReconCandidate("h", "e 1", null, 98.0),
                new ReconCandidate("p", "x 1", null, 98.0),
                new ReconCandidate("h2", "e 2", null, 76.0),
                new ReconCandidate("p2", "x 2", null, 76.0));

        Project expected = createProject(
                new String[] { "foo", "bar" },
                new Serializable[][] {
                        { "a", new Cell("b", newRecon(historyEntryId, commonReconId, 3, expectedCandidates)) },
                        { "c", new Cell("b", newRecon(historyEntryId, commonReconId, 3, expectedCandidates)) },
                        { "c", new Cell("d", testRecon("b", "j", Recon.Judgment.None)) },
                        { "d", new Cell("b", newRecon(historyEntryId, commonReconId, 3, expectedCandidates)) }
                });
        assertProjectEquals(project, expected);
    }

    @Test
    public void testShareNewTopicsPreservesAndDeduplicatesCandidatesOnDiscard() throws Exception {
        ReconCandidate c1Lower = new ReconCandidate("Q1", "First item", new String[] { "Q5" }, 80.0);
        ReconCandidate c1Higher = new ReconCandidate("Q1", "First item", new String[] { "Q5" }, 95.0);
        ReconCandidate c2 = new ReconCandidate("Q2", "Second item", new String[] { "Q5" }, 60.0);
        ReconCandidate c3 = new ReconCandidate("Q3", "Third item", new String[] { "Q5" }, 85.0);

        Recon recon0 = new Recon(10L, 1L, Judgment.None, null, null, null, Arrays.asList(c1Lower, c2),
                service, identifierSpace, schemaSpace, "auto", 1, -1);
        Recon recon1 = new Recon(11L, 1L, Judgment.None, null, null, null, Arrays.asList(c3, c1Higher),
                service, identifierSpace, schemaSpace, "auto", 1, -1);

        Project proj = createProject(
                new String[] { "item" },
                new Serializable[][] {
                        { new Cell("alpha", recon0) },
                        { new Cell("alpha", recon1) },
                        { "alpha" }
                });
        proj.columnModel.columns.get(0).setReconConfig(reconConfig);

        runOperation(new ReconJudgeSimilarCellsOperation(ENGINE_CONFIG, "item", "alpha", Judgment.New, null, true), proj);

        Recon shared = proj.rows.get(0).getCell(0).recon;
        assertEquals(shared.id, proj.rows.get(1).getCell(0).recon.id);
        assertEquals(shared.id, proj.rows.get(2).getCell(0).recon.id);
        assertEquals(shared.judgment, Judgment.New);
        assertEquals(shared.judgmentBatchSize, 3);
        assertEquals(shared.candidates, Arrays.asList(c1Higher, c3, c2));

        // Discarding judgments afterwards recovers the preserved candidates.
        runOperation(new ReconJudgeSimilarCellsOperation(ENGINE_CONFIG, "item", "alpha", Judgment.None, null, false), proj);
        Recon discarded = proj.rows.get(0).getCell(0).recon;
        assertEquals(discarded.judgment, Judgment.None);
        assertEquals(discarded.candidates, Arrays.asList(c1Higher, c3, c2));
    }

    @Test
    public void testShareNewTopicsAdoptsServiceMetadataWhenReconConfigMissing() throws Exception {
        ReconCandidate c1 = new ReconCandidate("Q42", "Douglas Adams", null, 90.0);
        Recon placeholder = new Recon(9L, null, null);
        Recon recon0 = new Recon(10L, 1L, Judgment.None, null, null, null, Collections.singletonList(c1),
                service, identifierSpace, schemaSpace, "auto", 1, -1);

        Project proj = createProject(
                new String[] { "item" },
                new Serializable[][] {
                        { new Cell("doug", placeholder) },
                        { new Cell("doug", recon0) }
                });

        runOperation(new ReconJudgeSimilarCellsOperation(ENGINE_CONFIG, "item", "doug", Judgment.New, null, true), proj);

        Recon shared = proj.rows.get(0).getCell(0).recon;
        assertNotEquals(shared.id, recon0.id);
        assertEquals(shared.service, service);
        assertEquals(shared.identifierSpace, identifierSpace);
        assertEquals(shared.schemaSpace, schemaSpace);
        assertEquals(shared.candidates, Collections.singletonList(c1));
    }
}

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

package com.google.refine.browsing.facets;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertFalse;
import static org.testng.Assert.assertTrue;

import java.io.IOException;
import java.io.Serializable;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import com.fasterxml.jackson.core.JsonParseException;
import com.fasterxml.jackson.databind.JsonMappingException;
import org.testng.annotations.AfterMethod;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.Test;

import com.google.refine.RefineTest;
import com.google.refine.browsing.Engine;
import com.google.refine.browsing.RowFilter;
import com.google.refine.browsing.facets.ScatterplotFacet.ScatterplotFacetConfig;
import com.google.refine.expr.MetaParser;
import com.google.refine.grel.Parser;
import com.google.refine.model.Project;
import com.google.refine.util.ParsingUtilities;
import com.google.refine.util.TestUtils;

public class ScatterplotFacetTests extends RefineTest {

    public static String configJson = """
            {
                      "to_x": 1,
                      "to_y": 1,
                      "dot": 1,
                      "from_x": 0.21333333333333335,
                      "l": 150,
                      "type": "scatterplot",
                      "from_y": 0.26666666666666666,
                      "dim_y": "lin",
                      "ex": "value",
                      "dim_x": "lin",
                      "ey": "value",
                      "cx": "my column",
                      "cy": "e",
                      "name": "my column (x) vs. e (y)"
                    }""";

    public static String configJsonLog = """
            {
                      "to_x": 1,
                      "to_y": 1,
                      "dot": 1,
                      "from_x": 0.21333333333333335,
                      "l": 150,
                      "type": "scatterplot",
                      "from_y": 0.26666666666666666,
                      "dim_y": "log",
                      "ex": "value",
                      "dim_x": "log",
                      "r": "cw",
                      "ey": "value",
                      "cx": "my column",
                      "cy": "e",
                      "name": "my column (x) vs. e (y)"
                    }""";

    public static String configJsonRenamed = """
            {
                      "to_x": 1,
                      "to_y": 1,
                      "dot": 1,
                      "from_x": 0.21333333333333335,
                      "l": 150,
                      "type": "scatterplot",
                      "from_y": 0.26666666666666666,
                      "dim_y": "lin",
                      "ex": "grel:value",
                      "dim_x": "lin",
                      "ey": "grel:value",
                      "cx": "my column",
                      "cy": "f",
                      "name": "my column (x) vs. e (y)"
                    }""";

    public static String configJsonWithParseError = """
            {
                      "to_x": 1,
                      "to_y": 1,
                      "dot": 1,
                      "from_x": 0.21333333333333335,
                      "l": 150,
                      "type": "scatterplot",
                      "from_y": 0.26666666666666666,
                      "dim_y": "lin",
                      "ex": "value",
                      "dim_x": "lin",
                      "ey": "foo(",
                      "cx": "my column",
                      "cy": "e",
                      "name": "my column (x) vs. e (y)"
                    }""";

    public static String configJsonInverted = """
            {
                      "to_x": 1,
                      "to_y": 1,
                      "dot": 1,
                      "from_x": 0.21333333333333335,
                      "l": 150,
                      "type": "scatterplot",
                      "from_y": 0.26666666666666666,
                      "dim_y": "lin",
                      "ex": "value",
                      "dim_x": "lin",
                      "ey": "value",
                      "cx": "my column",
                      "cy": "e",
                      "name": "my column (x) vs. e (y)",
                      "invert": true
                    }""";

    public static String configJsonInvertedRenamed = """
            {
                      "to_x": 1,
                      "to_y": 1,
                      "dot": 1,
                      "from_x": 0.21333333333333335,
                      "l": 150,
                      "type": "scatterplot",
                      "from_y": 0.26666666666666666,
                      "dim_y": "lin",
                      "ex": "grel:value",
                      "dim_x": "lin",
                      "ey": "grel:value",
                      "cx": "my column",
                      "cy": "f",
                      "name": "my column (x) vs. e (y)",
                      "invert": true
                    }""";

    public static String facetJson = """
            {
                "name":"my column (x) vs. e (y)",
                "cx":"my column",
                "ex":"value",
                "cy":"e",
                "ey":"value",
                "l":150,
                "dot":1,
                "dim_x":"lin",
                "dim_y":"lin",
                "color":"000000",
                "from_x":0.21333333333333335,
                "to_x":1,
                "from_y":0.26666666666666666,
                "to_y":1
            }""";

    public static String facetJsonInverted = """
            {
                "name":"my column (x) vs. e (y)",
                "cx":"my column",
                "ex":"value",
                "cy":"e",
                "ey":"value",
                "l":150,
                "dot":1,
                "dim_x":"lin",
                "dim_y":"lin",
                "color":"000000",
                "from_x":0.21333333333333335,
                "to_x":1,
                "from_y":0.26666666666666666,
                "to_y":1,
                "invert":true
            }""";

    @BeforeMethod
    public void registerGRELParser() {
        MetaParser.registerLanguageParser("grel", "GREL", Parser.grelParser, "value");
    }

    @AfterMethod
    public void unregisterGRELParser() {
        MetaParser.unregisterLanguageParser("grel");
    }

    @Test
    public void serializeScatterplotFacetConfig() throws JsonParseException, JsonMappingException, IOException {
        ScatterplotFacetConfig config = ParsingUtilities.mapper.readValue(configJson, ScatterplotFacetConfig.class);
        TestUtils.isSerializedTo(config, configJson);
    }

    @Test
    public void deserializeLogAndRotationConfig() throws JsonParseException, JsonMappingException, IOException {
        ScatterplotFacetConfig config = ParsingUtilities.mapper.readValue(configJsonLog, ScatterplotFacetConfig.class);
        assertEquals(config.dim_x, ScatterplotFacet.LinLog.LOG);
        assertEquals(config.dim_y, ScatterplotFacet.LinLog.LOG);
        assertEquals(config.rotation, ScatterplotFacet.Rotation.ROTATE_CW);
        TestUtils.isSerializedTo(config, configJsonLog);
    }

    @Test
    public void serializeScatterplotFacet() throws JsonParseException, JsonMappingException, IOException {
        Project project = createProject(
                new String[] { "my column", "e" },
                new Serializable[][] {
                        { 89.2, 89.2 },
                        { -45.9, -45.9 },
                        { "blah", "blah" },
                        { 0.4, 0.4 }
                });
        Engine engine = new Engine(project);

        ScatterplotFacetConfig config = ParsingUtilities.mapper.readValue(configJson, ScatterplotFacetConfig.class);

        ScatterplotFacet facet = config.apply(project);
        facet.computeChoices(project, engine.getAllFilteredRows());
        TestUtils.isSerializedTo(facet, facetJson);

        RowFilter filter = facet.getRowFilter(project);
        assertTrue(filter.filterRow(project, 0, project.rows.get(0)));
        assertFalse(filter.filterRow(project, 1, project.rows.get(1)));
        assertTrue(filter.filterRow(project, 3, project.rows.get(3)));
    }

    @Test
    public void serializeInvertedScatterplotFacetConfig() throws JsonParseException, JsonMappingException, IOException {
        ScatterplotFacetConfig config = ParsingUtilities.mapper.readValue(configJsonInverted, ScatterplotFacetConfig.class);
        assertTrue(config.invert);
        TestUtils.isSerializedTo(config, configJsonInverted);
    }

    @Test
    public void invertIsFalseByDefault() throws JsonParseException, JsonMappingException, IOException {
        ScatterplotFacetConfig config = ParsingUtilities.mapper.readValue(configJson, ScatterplotFacetConfig.class);
        assertFalse(config.invert);
    }

    @Test
    public void serializeInvertedScatterplotFacet() throws JsonParseException, JsonMappingException, IOException {
        Project project = createProject(
                new String[] { "my column", "e" },
                new Serializable[][] {
                        { 89.2, 89.2 },
                        { -45.9, -45.9 },
                        { "blah", "blah" },
                        { 0.4, 0.4 }
                });
        Engine engine = new Engine(project);

        ScatterplotFacetConfig config = ParsingUtilities.mapper.readValue(configJsonInverted, ScatterplotFacetConfig.class);

        ScatterplotFacet facet = config.apply(project);
        facet.computeChoices(project, engine.getAllFilteredRows());
        TestUtils.isSerializedTo(facet, facetJsonInverted);

        // the rows inside the selection are excluded, the ones outside are included
        RowFilter filter = facet.getRowFilter(project);
        assertFalse(filter.filterRow(project, 0, project.rows.get(0)));
        assertTrue(filter.filterRow(project, 1, project.rows.get(1)));
        assertFalse(filter.filterRow(project, 3, project.rows.get(3)));
        // a row which isn't plotted doesn't match, whether the selection is inverted or not
        assertFalse(filter.filterRow(project, 2, project.rows.get(2)));
    }

    @Test
    public void testColumnDependencies() throws Exception {
        ScatterplotFacetConfig facetConfig = ParsingUtilities.mapper.readValue(configJson, ScatterplotFacetConfig.class);
        assertEquals(facetConfig.getColumnDependencies(), Optional.of(Set.of("my column", "e")));
    }

    @Test
    public void testColumnDependenciesWithError() throws Exception {
        ScatterplotFacetConfig facetConfig = ParsingUtilities.mapper.readValue(configJsonWithParseError, ScatterplotFacetConfig.class);
        assertEquals(facetConfig.getColumnDependencies(), Optional.of(Collections.emptySet()));
    }

    @Test
    public void testRenameColumnDependencies() throws Exception {
        ScatterplotFacetConfig facetConfig = ParsingUtilities.mapper.readValue(configJson, ScatterplotFacetConfig.class);
        FacetConfig renamed = facetConfig.renameColumnDependencies(Map.of("foo", "bar", "e", "f"));
        TestUtils.isSerializedTo(renamed, configJsonRenamed);
    }

    @Test
    public void testRenameColumnDependenciesKeepsInvert() throws Exception {
        ScatterplotFacetConfig facetConfig = ParsingUtilities.mapper.readValue(configJsonInverted, ScatterplotFacetConfig.class);
        FacetConfig renamed = facetConfig.renameColumnDependencies(Map.of("foo", "bar", "e", "f"));
        TestUtils.isSerializedTo(renamed, configJsonInvertedRenamed);
    }

}
